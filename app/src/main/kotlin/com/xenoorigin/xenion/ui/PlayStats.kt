package com.xenoorigin.xenion.ui

import java.io.File

/**
 * เวลาเล่นรวมและเล่นล่าสุด เก็บใน files/playstats.txt
 * หน้าเกม (อีก process) เป็นคนเขียนทุก 20 วิ ขณะเกมอยู่บนจอ; Launcher อ่านไปแสดงบนหน้า Home
 */
data class PlayStats(val totalSeconds: Long = 0, val lastPlayedMs: Long = 0, val lastVersion: String? = null) {
    companion object {
        fun file(dir: File) = File(dir, "playstats.txt")

        fun parse(text: String): PlayStats {
            val m = text.lines().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
            return PlayStats(
                totalSeconds = m["total"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0,
                lastPlayedMs = m["last"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0,
                lastVersion = m["version"]?.takeIf { it.isNotEmpty() },
            )
        }

        fun read(f: File): PlayStats = runCatching { if (f.isFile) parse(f.readText()) else PlayStats() }.getOrDefault(PlayStats())

        /** บวกเวลาเล่นแล้วบันทึกแบบเขียนไฟล์ชั่วคราวก่อนสลับ (ไฟล์ไม่พังถ้าเกมถูกปิดกลางคัน) */
        @Synchronized
        fun addTick(f: File, seconds: Long, nowMs: Long, version: String?) {
            val old = read(f)
            val s = PlayStats(old.totalSeconds + seconds.coerceAtLeast(0), nowMs, version ?: old.lastVersion)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".part")
            tmp.writeText("total=${s.totalSeconds}\nlast=${s.lastPlayedMs}\nversion=${s.lastVersion.orEmpty()}\n")
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }

        fun formatDuration(seconds: Long): String {
            val m = seconds / 60
            return when {
                m < 1 -> "0m"
                m < 60 -> "${m}m"
                else -> "${m / 60}h ${m % 60}m"
            }
        }

        fun formatAgo(lastMs: Long, nowMs: Long): String {
            if (lastMs <= 0) return "Never"
            val s = ((nowMs - lastMs) / 1000).coerceAtLeast(0)
            return when {
                s < 120 -> "Just now"
                s < 3600 -> "${s / 60}m ago"
                s < 86_400 -> "${s / 3600}h ago"
                s < 86_400 * 30 -> "${s / 86_400}d ago"
                else -> "${s / (86_400 * 30)}mo ago"
            }
        }
    }
}
