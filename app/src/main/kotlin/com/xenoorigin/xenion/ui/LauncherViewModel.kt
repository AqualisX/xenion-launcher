package com.xenoorigin.xenion.ui

import android.app.Application
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xenoorigin.xenion.core.XenionCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class Tab { HOME, PROFILES, MODS, SKINS, SETTINGS }

data class Profile(
    val id: String,
    val title: String,
    val loader: String,
    val versionId: String,
    val javaMajor: Int,
    val state: InstallState,
)

/** สถานะของหน้าแอปอยู่ใน ViewModel จึงรอดเมื่อหน้าจอถูกสร้างใหม่ */
class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val files = app.filesDir
    private val statusFile = File(files, "status.txt")

    var tab by mutableStateOf(Tab.HOME)

    // ---- ตั้งค่า (SharedPreferences) ----
    private val prefs = app.getSharedPreferences("xenion", 0)
    val settings = Settings(ObservableKeyValue(object : KeyValue {
        override fun get(key: String) = prefs.getString(key, null)
        override fun put(key: String, value: String) { prefs.edit().putString(key, value).apply(); settingsRev++ }
    }))
    var settingsRev by mutableStateOf(0)
        private set

    // ---- รายชื่อเวอร์ชันจาก Mojang ----
    var versions by mutableStateOf<VersionList?>(null)
        private set
    var versionsLoading by mutableStateOf(false)
        private set
    var installingId by mutableStateOf<String?>(null)
        private set
    var installedRev by mutableStateOf(0)
        private set

    fun loadVersions() {
        if (versionsLoading) return
        versionsLoading = true
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { XenionCore.listVersions() }
            versions = VersionList.parse(text)
            versionsLoading = false
        }
    }

    fun isInstalled(id: String): Boolean {
        installedRev.let { } // อ่านค่าเพื่อให้หน้าจออัปเดตเมื่อสถานะเปลี่ยน
        return InstalledVersions.isInstalled(files, id) ||
            (id == M1_VERSION && ProfileScanner.vanillaState(files, M1_VERSION, 21) == InstallState.INSTALLED)
    }

    fun selectVersion(id: String) { selectedVersion = id; prefs.edit().putString("selected_version", id).apply() }
    var selectedVersion by mutableStateOf(prefs.getString("selected_version", null) ?: M1_VERSION)
        private set

    fun installVersion(id: String) {
        if (installingId != null) return
        installingId = id
        statusFile.delete()
        progress = InstallProgress("Starting…", null)
        val poll = viewModelScope.launch {
            while (isActive) {
                val text = withContext(Dispatchers.IO) { runCatching { statusFile.readText() }.getOrDefault("") }
                ProgressParser.parse(text)?.let { progress = it }
                delay(300)
            }
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                fun free() = StatFs(files.path).availableBytes / 1_000_000
                val g = XenionCore.downloadGame(id, File(files, "game").absolutePath, free(), statusFile.absolutePath)
                if (!g.startsWith("OK:")) return@withContext g
                val major = g.substringAfterLast(':').toIntOrNull() ?: 21
                val j = XenionCore.ensureJre(major, File(files, "runtimes/jre$major").absolutePath, free(), statusFile.absolutePath)
                if (j.startsWith("OK:")) InstalledVersions.markInstalled(files, id, major)
                j
            }
            poll.cancel()
            progress = null
            installingId = null
            installedRev++
            profiles = scanProfiles()
            notice = if (result.startsWith("OK:")) "$id is installed." else result.removePrefix("ERR:")
            if (result.startsWith("OK:")) selectVersion(id)
        }
    }

    var launching by mutableStateOf(false)
    var profiles by mutableStateOf(scanProfiles())
        private set
    var selectedId by mutableStateOf(profiles.first().id)
    var progress by mutableStateOf<InstallProgress?>(null)
        private set
    var notice by mutableStateOf<String?>(null)

    // ---- อัปเดตในตัวแอป ----
    var update by mutableStateOf<com.xenoorigin.xenion.update.UpdateInfo?>(null)
        private set
    var updateStatus by mutableStateOf("")
        private set
    var updateBusy by mutableStateOf(false)
        private set

    fun checkForUpdate(silent: Boolean) {
        if (updateBusy) return
        updateBusy = true
        if (!silent) updateStatus = "Checking…"
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.update.Updater.check(getApplication()) } }
            updateBusy = false
            r.onSuccess { u ->
                update = u
                updateStatus = if (u != null) "${u.title} is available" else "You're on the latest version"
                if (u != null && silent) notice = "${u.title} is available — open Settings to update."
            }.onFailure { e -> if (!silent) updateStatus = "Couldn't check: ${e.message}" }
        }
    }

    fun installUpdate(): Boolean {
        val u = update ?: return false
        val app = getApplication<Application>()
        if (!com.xenoorigin.xenion.update.Updater.canInstall(app)) {
            app.startActivity(com.xenoorigin.xenion.update.Updater.permissionIntent(app))
            updateStatus = "Allow Xenion to install apps, then tap Update again."
            return false
        }
        if (updateBusy) return false
        updateBusy = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val apk = com.xenoorigin.xenion.update.Updater.download(app, u) { f -> updateStatus = "Downloading ${(f * 100).toInt()}%" }
                    updateStatus = "Opening installer…"
                    com.xenoorigin.xenion.update.Updater.install(app, apk)
                }
            }
            updateBusy = false
            r.onFailure { e -> updateStatus = "Update failed: ${e.message}" }
        }
        return true
    }

    val selected: Profile get() {
        val id = selectedVersion
        val state = when {
            installingId == id -> InstallState.INSTALLING
            isInstalled(id) -> InstallState.INSTALLED
            else -> InstallState.NOT_INSTALLED
        }
        return Profile(id, id, "Vanilla", id, InstalledVersions.javaFor(files, id) ?: 21, state)
    }
    val installing: Boolean get() = profiles.any { it.state == InstallState.INSTALLING }

    private fun scanProfiles() = listOf(
        Profile("vanilla-1.21.11", "1.21.11", "Vanilla", M1_VERSION, 21, ProfileScanner.vanillaState(files, M1_VERSION, 21)),
        Profile("fabric-1.21.11", "1.21.11 Fabric", "Fabric", M1_VERSION, 21, InstallState.UNAVAILABLE),
    )

    private fun setState(id: String, s: InstallState) {
        profiles = profiles.map { if (it.id == id) it.copy(state = s) else it }
    }

    fun play(p: Profile = selected) {
        notice = when (p.state) {
            InstallState.INSTALLED -> { launching = true; return }
            InstallState.INSTALLING -> "Still installing — hang on."
            InstallState.UNAVAILABLE -> "${p.loader} profiles are coming with the mods update."
            InstallState.NOT_INSTALLED -> { tab = Tab.PROFILES; "Install ${p.title} first." }
        }
    }

    fun install(p: Profile) {
        if (installing || p.state != InstallState.NOT_INSTALLED) return
        setState(p.id, InstallState.INSTALLING)
        statusFile.delete()
        progress = InstallProgress("Starting…", null)
        val poll = viewModelScope.launch {
            while (isActive) {
                val text = withContext(Dispatchers.IO) { runCatching { statusFile.readText() }.getOrDefault("") }
                ProgressParser.parse(text)?.let { progress = it }
                delay(300)
            }
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                fun free() = StatFs(files.path).availableBytes / 1_000_000
                val g = XenionCore.downloadGame(p.versionId, File(files, "game").absolutePath, free(), statusFile.absolutePath)
                if (!g.startsWith("OK:")) return@withContext g
                val major = g.substringAfterLast(':').toIntOrNull() ?: p.javaMajor
                XenionCore.ensureJre(major, File(files, "runtimes/jre$major").absolutePath, free(), statusFile.absolutePath)
            }
            poll.cancel()
            progress = null
            profiles = scanProfiles()
            notice = if (result.startsWith("OK:")) "${p.title} is installed." else result.removePrefix("ERR:")
        }
    }

    companion object {
        /** เวอร์ชันที่ผู้ใช้ยืนยันว่าเล่นได้บนเครื่อง (ผ่าน launcher อื่น): Java 21, LWJGL 3.3.3 */
        const val M1_VERSION = "1.21.11"
    }
}
