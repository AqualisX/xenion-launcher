package com.xenoorigin.xenion.ui

import java.io.File

/** ความคืบหน้าที่อ่านจากไฟล์สถานะของ Rust core; fraction = null คือไม่รู้สัดส่วน */
data class InstallProgress(val label: String, val fraction: Float?)

object ProgressParser {
    private val count = Regex("""(\d+)\s*/\s*(\d+)""")
    private val percent = Regex("""(\d+)\s*%""")

    fun parse(status: String): InstallProgress? {
        val text = status.trim()
        if (text.isEmpty()) return null
        count.find(text)?.let { m ->
            val done = m.groupValues[1].toFloat()
            val total = m.groupValues[2].toFloat()
            return InstallProgress(text, if (total > 0f) (done / total).coerceIn(0f, 1f) else null)
        }
        percent.find(text)?.let { m ->
            return InstallProgress(text, (m.groupValues[1].toFloat() / 100f).coerceIn(0f, 1f))
        }
        return InstallProgress(text, null)
    }
}

enum class InstallState { NOT_INSTALLED, INSTALLING, INSTALLED, UNAVAILABLE }

object ProfileScanner {
    /** ติดตั้งแล้ว = มี client jar ของเวอร์ชันนี้ใน .minecraft และเครื่องยนต์มี Java รุ่นที่ต้องใช้แล้ว */
    fun vanillaState(gameDir: File, versionId: String, javaMajor: Int, javaOk: (Int) -> Boolean): InstallState {
        val jar = File(gameDir, "versions/$versionId/$versionId.jar")
        val json = File(gameDir, "versions/$versionId/$versionId.json")
        return if (jar.isFile && json.isFile && javaOk(javaMajor)) InstallState.INSTALLED else InstallState.NOT_INSTALLED
    }
}

object HomeRules {
    fun playEnabled(state: InstallState) = state == InstallState.INSTALLED
    fun playLabel(state: InstallState) = if (playEnabled(state)) "Play" else "Install a version to play"
}

/** ส่วนท้ายของ log เกม (error ส่วนใหญ่อยู่ท้ายไฟล์) */
object LogTail {
    fun last(text: String, lines: Int): String = text.trimEnd('\n').lines().takeLast(lines).joinToString("\n").trim('\n')
}
