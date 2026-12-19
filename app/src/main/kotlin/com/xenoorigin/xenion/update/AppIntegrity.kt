package com.xenoorigin.xenion.update

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * "Is this Aqualis real?": hashes the APK this app runs from and reads who signed it, then
 * compares both with the official build on GitHub (the same release the website links to).
 * Only the public release list is fetched; nothing about the phone is sent.
 */
object AppIntegrity {
    /** SHA-256 of the certificate every official Aqualis APK is signed with (checked again in release.yml). */
    const val CERT_SHA256 = "5d5c4f8d647596d104e6d968d814287b353b1c3700f78eaec233b336f2d1794d"
    private const val CHECKS = "### Check your download"

    enum class Verdict {
        /** Signed by Aqualis and byte-for-byte the APK published on GitHub. */
        OFFICIAL,
        /** Signed by Aqualis, but not a published build (a test build, or GitHub couldn't be reached). */
        OUR_KEY_NOT_PUBLISHED,
        /** Signed by someone else: not an Aqualis build. */
        NOT_OURS,
    }

    data class Result(val verdict: Verdict, val apkSha: String, val certSha: String, val versionCode: Int)

    fun verdict(apkSha: String, certSha: String, releaseSha: String?): Verdict = when {
        !certSha.equals(CERT_SHA256, ignoreCase = true) -> Verdict.NOT_OURS
        releaseSha != null && apkSha.equals(releaseSha, ignoreCase = true) -> Verdict.OFFICIAL
        else -> Verdict.OUR_KEY_NOT_PUBLISHED
    }

    /** The SHA-256 GitHub reports for the APK of release build-[versionCode], from a release list. */
    fun releaseSha(json: String, versionCode: Int): String? = runCatching {
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optBoolean("draft") || o.optString("tag_name") != "build-$versionCode") continue
            val assets = o.optJSONArray("assets") ?: return@runCatching null
            for (j in 0 until assets.length()) {
                val a = assets.getJSONObject(j)
                if (!a.optString("name").endsWith(".apk")) continue
                return@runCatching Regex("^sha256:([0-9a-f]{64})$").find(a.optString("digest"))?.groupValues?.get(1)
            }
        }
        null
    }.getOrNull()

    /** Release notes without the hash lines added for checking downloads. */
    fun notesOnly(body: String): String = body.substringBefore(CHECKS).trim()

    /** Background thread: hashes this app's APK, reads its signer and asks GitHub for the official hash. */
    fun check(ctx: Context): Result {
        val pm = ctx.packageManager
        val info = pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val signers = info.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }.orEmpty()
        val cert = signers.firstOrNull()?.toByteArray()?.let { hex(MessageDigest.getInstance("SHA-256").digest(it)) }.orEmpty()
        val apk = File(ctx.applicationInfo.sourceDir)
        val md = MessageDigest.getInstance("SHA-256")
        apk.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        val sha = hex(md.digest())
        val code = info.longVersionCode.toInt()
        val official = runCatching {
            val c = URL(UpdateInfo.LIST_URL).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.inputStream.bufferedReader().use { it.readText() }.let { releaseSha(it, code) }
        }.getOrNull()
        return Result(verdict(sha, cert, official), sha, cert, code)
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
