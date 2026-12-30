package com.xenoorigin.xenion.ui

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenoorigin.xenion.cloud.Cards
import com.xenoorigin.xenion.cloud.Look
import com.xenoorigin.xenion.cloud.Profiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * You, as others see you: how your profile looks and what you have achieved. All of it works on the phone
 * alone; signed in, the Fenix ID keeps it and friends can see it.
 */
class Me(
    private val scope: CoroutineScope, private val files: File, private val prefs: SharedPreferences,
    /** The signed-in user, or null. */
    private val user: () -> String?,
    /** Sends the banner's name with the rest of the profile (it lives beside the friends' name). */
    private val sendBanner: suspend (String) -> String,
) {
    var look by mutableStateOf(Look.of(prefs.getString(LOOK, null))); private set
    /** Goes up when a picture of your own changes. */
    var pictures by mutableStateOf(0); private set
    /** This sign-in's profile has been compared with the account's. */
    var synced by mutableStateOf(false); private set
    private val lock = Mutex()

    /** Your own pictures, already cut to size. */
    val avatarFile = File(files, "profile/avatar.webp")
    val bannerFile = File(files, "profile/banner.webp")

    // ---- how it looks ----

    /** Takes [l] and sends it when signed in; [done] gets what went wrong, or null. It is kept here either way. */
    fun save(l: Look, done: (String?) -> Unit) {
        if (l != look) { keep(l); prefs.edit().putBoolean(DIRTY, true).apply() }
        if (user() == null) return done(null)
        scope.launch { done(message(lock.withLock { send() })) }
    }

    /** A picture of your own, as it was picked: cut, made small enough and kept on the phone. */
    suspend fun picture(bmp: Bitmap, banner: Boolean) = withContext(Dispatchers.IO) {
        val f = if (banner) bannerFile else avatarFile
        f.parentFile?.mkdirs(); f.writeBytes(if (banner) Profiles.bannerBytes(bmp) else Profiles.avatarBytes(bmp))
    }.also { pictures++; prefs.edit().putBoolean(if (banner) NEW_BANNER else NEW_AVATAR, true).putBoolean(DIRTY, true).apply() }

    private fun keep(l: Look) { look = l; prefs.edit().putString(LOOK, l.text()).apply() }

    /** Signed in (or back online): one look on both sides. The account's wins, unless this phone changed its own since, or the account has none yet. */
    suspend fun sync() = lock.withLock {
        val u = user() ?: return@withLock
        val card = withContext(Dispatchers.IO) { Cards.get(files) } ?: return@withLock
        val owner = prefs.getString(OWNER, null)
        val blank = card.look == Look(banner = card.look.banner) && card.look.banner == "tide"
        val mine = prefs.getBoolean(DIRTY, false) && (owner == u || owner == null && blank)
        prefs.edit().putString(OWNER, u).apply()
        if (mine) send() else {
            keep(card.look); prefs.edit().putBoolean(DIRTY, false).putBoolean(NEW_AVATAR, false).putBoolean(NEW_BANNER, false).apply()
            withContext(Dispatchers.IO) {
                for ((want, f, p) in listOf(Triple(look.avatar == Look.CUSTOM, avatarFile, Profiles.AVATAR), Triple(look.banner == Profiles.CUSTOM, bannerFile, Profiles.BANNER)))
                    if (want) Profiles.fetch(files, p, u)?.let { f.parentFile?.mkdirs(); f.writeBytes(it) }
            }
            pictures++
        }
        badges()
        synced = true
    }

    private suspend fun send(): String {
        val l = look; val u = user() ?: return "refused"
        for ((flag, on, f, p) in listOf(Send(NEW_AVATAR, l.avatar == Look.CUSTOM, avatarFile, Profiles.AVATAR), Send(NEW_BANNER, l.banner == Profiles.CUSTOM, bannerFile, Profiles.BANNER)))
            if (on && prefs.getBoolean(flag, false)) {
                if (!withContext(Dispatchers.IO) { f.isFile && Profiles.put(files, p, f.readBytes()) }) return "offline"
                prefs.edit().putBoolean(flag, false).apply()
            }
        badges() // a shown one has to be there first
        val r = withContext(Dispatchers.IO) { Cards.style(files, l) }
        if (r != "ok") return r
        val b = sendBanner(l.banner)
        if (b != "ok") return b
        prefs.edit().putString(OWNER, u).putBoolean(DIRTY, look != l).apply()
        return "ok"
    }
    private data class Send(val flag: String, val on: Boolean, val file: File, val place: String)

    fun signedOut() { synced = false }

    private fun message(r: String): String? = when (r) {
        "ok" -> null
        "offline" -> "Saved on this phone. It goes to your friends when there is a connection."
        "slow_down" -> "Saved on this phone. That's a lot of changes, so friends see it a little later."
        else -> "Saved on this phone, but the server didn't take it."
    }

    // ---- what you achieved ----
    private val log by lazy { QuestLog(File(files, "quests.json")) }
    /** Goes up when something counted, so the page reads it again. */
    var rev by mutableStateOf(0); private set
    /** Just earned, waiting for their moment on the screen. */
    val fresh = mutableStateListOf<Quest>()

    fun count(id: String): Int { rev.let { }; return log.count(id) }
    fun has(id: String): Boolean { rev.let { }; return log.has(id) }
    fun earned(): List<String> { rev.let { }; return log.earned() }

    fun did(id: String, what: String = "") = counting { log.note(id, what) }
    fun reached(id: String, n: Int) = counting { log.reach(id, n) }
    /** The button layout is not what it was the last time. */
    fun layoutIs(now: String) = counting { if (log.changed("layout", now)) log.note("steady_hand") else null }

    private fun counting(what: () -> Quest?) {
        scope.launch {
            val q = withContext(Dispatchers.IO) { what() }
            rev++
            if (q != null) { fresh += q; if (synced) badges() }
        }
    }

    /** Sends what this phone saw and takes what the server saw (friends, the lobby, the Shop). */
    suspend fun badges() {
        if (user() == null) return
        val new = withContext(Dispatchers.IO) {
            val server = Cards.badges(files, log.mine())?.let(QuestLog::parse) ?: return@withContext emptyList()
            val today = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()
            log.merge(server).filter { server[it.id] == today }
        }
        rev++; fresh += new.filter { it !in fresh }
    }

    companion object {
        private const val LOOK = "profile_look"; private const val DIRTY = "profile_look_changed"; private const val OWNER = "profile_look_owner"
        private const val NEW_AVATAR = "profile_avatar_new"; private const val NEW_BANNER = "profile_banner_new"

        /** A picked picture, no bigger than it has to be. */
        fun read(ctx: android.content.Context, uri: android.net.Uri, max: Int): Bitmap? = runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = BannerArt.sampleSize(o.outWidth, o.outHeight, max) })
            }
        }.getOrNull()
    }
}
