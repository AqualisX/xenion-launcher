package com.xenoorigin.xenion.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** อัปเดตในตัวแอป: เช็ก release ล่าสุด → ดาวน์โหลด APK → ส่งให้ตัวติดตั้งของระบบ (ผู้ใช้กด "ติดตั้ง" เอง 1 ครั้ง) */
object Updater {
    fun currentVersionCode(ctx: Context): Int {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else @Suppress("DEPRECATION") info.versionCode
    }

    /** เรียกจากเธรดพื้นหลัง; คืน null = ไม่มีอัปเดต; โยน exception = เช็กไม่ได้ (เน็ต/ repo ยังเป็น private) */
    fun check(ctx: Context): UpdateInfo? {
        val c = URL(UpdateInfo.LIST_URL).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "AqualisClient")
            when (c.responseCode) {
                200 -> {}
                403, 429 -> throw IllegalStateException("GitHub is busy, try again in a few minutes")
                else -> throw IllegalStateException("GitHub answered HTTP ${c.responseCode}")
            }
            val body = c.inputStream.bufferedReader().use { it.readText() }
            return UpdateInfo.pickNewest(body, currentVersionCode(ctx))
        } finally { c.disconnect() }
    }

    /** ดาวน์โหลดลง cache; onProgress(0..1) */
    fun download(ctx: Context, u: UpdateInfo, onProgress: (Float) -> Unit): File {
        val out = File(ctx.cacheDir, "update-${u.versionCode}.apk")
        val tmp = File(out.path + ".part")
        val c = URL(u.apkUrl).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000; c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "AqualisClient")
            if (c.responseCode != 200) throw IllegalStateException("Download failed: HTTP ${c.responseCode}")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: u.sizeBytes
            val md = java.security.MessageDigest.getInstance("SHA-256")
            c.inputStream.use { input -> tmp.outputStream().use { o ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) { val n = input.read(buf); if (n < 0) break; o.write(buf, 0, n); md.update(buf, 0, n); done += n
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f)) }
            } }
            if (u.sizeBytes > 0 && tmp.length() != u.sizeBytes) { tmp.delete(); throw IllegalStateException("Download was incomplete") }
            val got = md.digest().joinToString("") { "%02x".format(it) }
            if (!verified(u.sha256, got)) { tmp.delete(); throw IllegalStateException(if (u.sha256 == null) "This update has no checksum to check it against, so it wasn't installed" else "Download didn't match the release, so it wasn't installed") }
            tmp.renameTo(out)
            return out
        } finally { c.disconnect() }
    }

    /** An update installs only when the release gave a SHA-256 and the download matches it. */
    fun verified(expected: String?, got: String): Boolean = expected != null && expected.equals(got, ignoreCase = true)

    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    /** หน้าตั้งค่าของระบบ "อนุญาตให้ติดตั้งแอปจากแหล่งนี้" สำหรับ Xenion */
    fun permissionIntent(ctx: Context) =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** ส่ง APK ให้ PackageInstaller; ระบบจะเปิดหน้าต่างยืนยันให้ผู้ใช้กดติดตั้ง */
    fun install(ctx: Context, apk: File) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            s.openWrite("xenion.apk", 0, apk.length()).use { o -> apk.inputStream().use { it.copyTo(o) }; s.fsync(o) }
            val intent = Intent(ctx, InstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
        }
    }
}

/** รับผลจาก PackageInstaller: ถ้าต้องให้ผู้ใช้ยืนยัน ให้เปิดหน้าต่างยืนยันของระบบ */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            else -> UpdateEvents.lastError = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed"
        }
    }
}

object UpdateEvents { @Volatile var lastError: String? = null }
