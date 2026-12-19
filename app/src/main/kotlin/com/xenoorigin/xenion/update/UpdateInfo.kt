package com.xenoorigin.xenion.update

import org.json.JSONArray
import org.json.JSONObject

/**
 * One Aqualis release on GitHub. Aqualis builds are published in the public XenoORIGIN/xenion-launcher
 * repo (the same place the website links to) with tags named build-<versionCode>.
 * sha256 comes from GitHub's own asset digest; the download is checked against it.
 */
data class UpdateInfo(
    val versionCode: Int,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String? = null,
    val publishedAt: String = "",
) {
    companion object {
        const val LIST_URL = "https://api.github.com/repos/XenoORIGIN/xenion-launcher/releases?per_page=30"
        /** Only APKs attached to this repo's own releases are downloaded. */
        const val DOWNLOAD_PREFIX = "https://github.com/XenoORIGIN/xenion-launcher/releases/download/"
        private val TAG = Regex("""^build-(\d+)$""")
        private val SHA = Regex("""^sha256:([0-9a-f]{64})$""")

        /** The newest Aqualis release in a GitHub release list, or null when nothing is newer. */
        fun pickNewest(json: String, currentVersionCode: Int): UpdateInfo? = runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { fromRelease(arr.getJSONObject(it), currentVersionCode) }
                .maxByOrNull { it.versionCode }
        }.getOrNull()

        /** One release object; null if it is not an Aqualis build, not newer, or not safe to use. */
        fun parse(json: String, currentVersionCode: Int): UpdateInfo? =
            runCatching { fromRelease(JSONObject(json), currentVersionCode) }.getOrNull()

        private fun fromRelease(o: JSONObject, current: Int): UpdateInfo? {
            if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
            val code = TAG.find(o.optString("tag_name"))?.groupValues?.get(1)?.toIntOrNull() ?: return null
            if (code <= current) return null
            val assets = o.optJSONArray("assets") ?: return null
            val all = (0 until assets.length()).map { assets.getJSONObject(it) }.filter { it.optString("name").endsWith(".apk") }
            val apk = all.firstOrNull { it.optString("name").startsWith("aqualis") } ?: all.firstOrNull() ?: return null
            val url = apk.optString("browser_download_url")
            if (!url.startsWith(DOWNLOAD_PREFIX)) return null
            val sha = SHA.find(apk.optString("digest"))?.groupValues?.get(1)
            val title = o.optString("name").takeIf { it.isNotBlank() } ?: "Aqualis build $code"
            return UpdateInfo(code, title, AppIntegrity.notesOnly(o.optString("body", "")), url, apk.optLong("size", 0), sha, o.optString("published_at", ""))
        }
    }
}
