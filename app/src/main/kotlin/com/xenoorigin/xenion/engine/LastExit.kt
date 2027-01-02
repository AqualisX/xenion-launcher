package com.xenoorigin.xenion.engine

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File

/** Why the game ended last time, as Android (11 and newer) and the game's own log tell it. */
object LastExit {
    const val EXITED = 1; const val LOW_MEMORY = 3; const val ASKED = 10
    private const val SEEN = "last_exit_seen"

    /** What to tell the player; null when it ended as it should, or nobody knows. [log] is the end of the game's log. */
    fun words(reason: Int, log: String): String? = when {
        "java.lang.OutOfMemoryError" in log -> "Minecraft ran out of its own memory. Give it more in Settings > Java, or a shorter view distance."
        reason == LOW_MEMORY -> "Your phone ran out of memory, so Android closed Minecraft. Close other apps first, and keep FPS Boost on."
        else -> null
    }

    private val NAMES = mapOf(1 to "it ended by itself", 2 to "a signal", 3 to "the phone ran out of memory", 4 to "a crash", 5 to "a native crash", 6 to "it stopped answering",
        9 to "it used too much", 10 to "the player closed it", 11 to "the player stopped it", 13 to "other")

    /** Once for each time the game ended: a line in its log for whoever helps, and [words] for the player. Background thread. */
    fun look(ctx: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val last: ApplicationExitInfo = am.getHistoricalProcessExitReasons(ctx.packageName, 0, 16).filter { it.processName.endsWith(":game") }.maxByOrNull { it.timestamp } ?: return null
        val prefs = ctx.getSharedPreferences("xenion", 0)
        if (last.timestamp <= prefs.getLong(SEEN, 0L)) return null
        prefs.edit().putLong(SEEN, last.timestamp).apply()
        val f = File(ctx.getExternalFilesDir(null), "latestlog.txt").takeIf { it.isFile } ?: return words(last.reason, "")
        val end = f.inputStream().use { s -> s.skip(maxOf(0L, f.length() - 200_000)); s.readBytes().toString(Charsets.UTF_8) }
        runCatching { f.appendText("\n[Xenion] how the game ended, says Android: ${NAMES[last.reason] ?: last.reason} (status ${last.status}, memory ${last.pss / 1024} MB)\n") }
        return words(last.reason, end)
    }
}
