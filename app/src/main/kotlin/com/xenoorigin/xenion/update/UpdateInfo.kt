package com.xenoorigin.xenion.update

import org.json.JSONObject

/** ข้อมูลอัปเดตจาก GitHub Releases (release ล่าสุด, tag แบบ build-<versionCode>) */
data class UpdateInfo(val versionCode: Int, val title: String, val notes: String, val apkUrl: String, val sizeBytes: Long) {
    companion object {
        const val LATEST_URL = "https://api.github.com/repos/XenoORIGIN/xenion-launcher/releases/latest"
        private val BUILD = Regex("""^build-(\d+)$""")

        /** คืน null ถ้าไม่ใช่เวอร์ชันที่ใหม่กว่า หรือข้อมูลไม่ครบ/ไม่ปลอดภัย */
        fun parse(json: String, currentVersionCode: Int): UpdateInfo? = runCatching {
            val o = JSONObject(json)
            val code = BUILD.find(o.getString("tag_name"))?.groupValues?.get(1)?.toInt() ?: return null
            if (code <= currentVersionCode) return null
            val assets = o.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
            val url = apk.getString("browser_download_url")
            if (!url.startsWith("https://")) return null
            UpdateInfo(code, o.optString("name", "build $code"), o.optString("body", ""), url, apk.optLong("size", 0))
        }.getOrNull()
    }
}
