package com.xenoorigin.xenion.engine

import java.io.File
import java.security.MessageDigest

/**
 * The Java runtimes Aqualis installs (Android arm64 builds from AngelAuraMC's openjdk-build releases),
 * each pinned to the SHA-256 of the file we checked. If the published file changes, the install stops
 * with a clear message instead of running something we haven't seen; then the pin is updated here.
 */
object JavaRuntimes {
    private const val BASE = "https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download"

    // checked 2026-12-14: jre21 28,675,516 bytes; jre25 38,031,580 bytes (165 MB unpacked)
    private val DOWNLOAD_MB = mapOf(21 to 29, 25 to 39)
    private const val UNPACKED_MB = 170
    private val PINS = mapOf(
        21 to "8d41ec401ee59f7722df60ed991f81ad146e130452804bfdd8a05d3436f7bbfe",
        25 to "d3eb7afe2240c26728a1bb440502c5f18ac3883e932d202dd7f0c9bcbbce4c37",
    )

    fun url(major: Int): String? = if (major in PINS) "$BASE/download_jre$major/jre$major-android-arm64.tar.xz" else null
    fun sha256(major: Int): String? = PINS[major]

    /** Free space needed to download and unpack Java [major], in MB (with some room to spare). */
    fun neededMb(major: Int): Long? = DOWNLOAD_MB[major]?.let { (it + UNPACKED_MB) * 5L / 4 }

    fun hasRoom(freeMb: Long, major: Int): Boolean = neededMb(major)?.let { freeMb >= it } ?: false

    fun verify(file: File, major: Int): Boolean = sha256(major)?.let { verify(file, it) } ?: false

    fun verify(file: File, expectedSha256: String): Boolean {
        if (!file.isFile) return false
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }.equals(expectedSha256, ignoreCase = true)
    }
}
