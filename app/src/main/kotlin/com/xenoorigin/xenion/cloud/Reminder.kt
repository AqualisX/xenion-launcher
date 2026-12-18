package com.xenoorigin.xenion.cloud

import java.io.File

/** The gentle "save your coins to an account" banner: only while signed out, at most once every 3 days. */
object Reminder {
    const val EVERY_MS = 3 * 24 * 60 * 60 * 1000L
    private const val FILE = "account-reminder.txt"

    fun due(lastShownMs: Long?, nowMs: Long, signedIn: Boolean): Boolean {
        if (signedIn) return false
        if (lastShownMs == null) return true
        return nowMs - lastShownMs >= EVERY_MS // a clock set back gives a negative gap: not due
    }

    fun lastShown(filesDir: File): Long? =
        runCatching { File(filesDir, FILE).readText().trim().toLong() }.getOrNull()

    fun shown(filesDir: File, nowMs: Long) {
        runCatching { File(filesDir, FILE).writeText(nowMs.toString()) }
    }
}
