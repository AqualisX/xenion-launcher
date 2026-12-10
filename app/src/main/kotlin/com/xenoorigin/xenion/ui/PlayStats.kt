package com.xenoorigin.xenion.ui

import java.io.File

/** เวลาเล่นของเวอร์ชันเดียว: เล่นล่าสุดเมื่อไร และเล่นไปกี่วินาที */
data class VersionPlay(val lastPlayedMs: Long, val seconds: Long)

/**
 * เวลาเล่นรวมและเล่นล่าสุด เก็บใน files/playstats.txt
 * หน้าเกม (อีก process) เป็นคนเขียนทุก 20 วิ ขณะเกมอยู่บนจอ; Launcher อ่านไปแสดงบนหน้า Home
 * แต่ละเวอร์ชันเก็บเป็นบรรทัด v:<versionId>=<lastMs>,<seconds> (ใช้กับรายการ "เล่นล่าสุด")
 */
data class PlayStats(
    val totalSeconds: Long = 0,
    val lastPlayedMs: Long = 0,
    val lastVersion: String? = null,
    val perVersion: Map<String, VersionPlay> = emptyMap(),
    /** seconds played per local day, keyed "yyyy-MM-dd" (only the last [KEEP_DAYS] days) */
    val days: Map<String, Long> = emptyMap(),
    /** how many times the game was started while play time was counted */
    val sessions: Int = 0,
) {
    /** เวอร์ชันที่เคยเล่น เรียงจากล่าสุด */
    fun recent(): List<Pair<String, VersionPlay>> = perVersion.entries.sortedByDescending { it.value.lastPlayedMs }.map { it.key to it.value }

    fun serialize(): String = buildString {
        append("total=$totalSeconds\nlast=$lastPlayedMs\nversion=${lastVersion.orEmpty()}\n")
        append("sessions=$sessions\n")
        perVersion.forEach { (id, p) -> append("v:$id=${p.lastPlayedMs},${p.seconds}\n") }
        days.toSortedMap().forEach { (d, secs) -> append("d:$d=$secs\n") }
    }

    /** Seconds played on [day]. */
    fun on(day: java.time.LocalDate): Long = days[day.toString()] ?: 0

    /** Seconds per day for the [n] days ending with [today], oldest first. */
    fun lastDays(today: java.time.LocalDate, n: Int): List<Pair<java.time.LocalDate, Long>> =
        (n - 1 downTo 0).map { today.minusDays(it.toLong()) }.map { it to on(it) }

    /** Days in a row with some play, ending today (or yesterday, so the streak isn't lost before you play today). */
    fun streak(today: java.time.LocalDate): Int {
        var d = if (on(today) > 0) today else today.minusDays(1)
        var n = 0
        while (on(d) > 0 && n < KEEP_DAYS) { n++; d = d.minusDays(1) }
        return n
    }

    companion object {
        const val KEEP_DAYS = 400
        private val DAY = Regex("""^\d{4}-\d{2}-\d{2}$""")

        fun file(dir: File) = File(dir, "playstats.txt")

        fun dayOf(ms: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): java.time.LocalDate =
            java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

        fun parse(text: String): PlayStats {
            val pairs = text.lines().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }
            val m = pairs.toMap()
            val per = pairs.filter { it.first.startsWith("v:") && it.first.length > 2 }.mapNotNull { (k, v) ->
                val parts = v.split(',')
                val last = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
                val secs = parts.getOrNull(1)?.toLongOrNull() ?: 0
                k.removePrefix("v:") to VersionPlay(last.coerceAtLeast(0), secs.coerceAtLeast(0))
            }.toMap()
            val days = pairs.filter { it.first.startsWith("d:") }.mapNotNull { (k, v) ->
                val d = k.removePrefix("d:")
                val secs = v.toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                if (DAY.matches(d)) d to secs else null
            }.toMap()
            val lastVersion = m["version"]?.takeIf { it.isNotEmpty() }
            val lastMs = m["last"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0
            // ไฟล์จากรุ่นก่อน 0.20 ยังไม่มีรายเวอร์ชัน: ใช้เวอร์ชันล่าสุดแทน
            val merged = if (per.isEmpty() && lastVersion != null && lastMs > 0)
                mapOf(lastVersion to VersionPlay(lastMs, m["total"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0)) else per
            return PlayStats(
                totalSeconds = m["total"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0,
                lastPlayedMs = lastMs,
                lastVersion = lastVersion,
                perVersion = merged,
                days = days,
                sessions = m["sessions"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            )
        }

        fun read(f: File): PlayStats = runCatching { if (f.isFile) parse(f.readText()) else PlayStats() }.getOrDefault(PlayStats())

        /** คำนวณค่าใหม่หลังเล่นไป seconds วินาที (แยกออกมาเพื่อทดสอบได้) */
        fun tick(old: PlayStats, seconds: Long, nowMs: Long, version: String?, newSession: Boolean = false,
                 zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): PlayStats {
            val add = seconds.coerceAtLeast(0)
            val per = if (version.isNullOrEmpty()) old.perVersion else {
                val p = old.perVersion[version]
                old.perVersion + (version to VersionPlay(nowMs, (p?.seconds ?: 0) + add))
            }
            val today = dayOf(nowMs, zone)
            val cutoff = today.minusDays(KEEP_DAYS.toLong() - 1).toString()
            val days = (if (add > 0) old.days + (today.toString() to (old.days[today.toString()] ?: 0) + add) else old.days)
                .filterKeys { it >= cutoff }
            return PlayStats(old.totalSeconds + add, nowMs, version ?: old.lastVersion, per, days, old.sessions + if (newSession) 1 else 0)
        }

        /** บวกเวลาเล่นแล้วบันทึกแบบเขียนไฟล์ชั่วคราวก่อนสลับ (ไฟล์ไม่พังถ้าเกมถูกปิดกลางคัน) */
        @Synchronized
        fun addTick(f: File, seconds: Long, nowMs: Long, version: String?, newSession: Boolean = false) {
            val s = tick(read(f), seconds, nowMs, version, newSession)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".part")
            tmp.writeText(s.serialize())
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
