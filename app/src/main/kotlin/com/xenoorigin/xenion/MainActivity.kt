package com.xenoorigin.xenion

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.xenoorigin.xenion.core.XenionCore
import java.io.File

/** สถานะงานติดตั้งอยู่ระดับแอป (ไม่ผูกกับ Activity) เพื่อให้รอดเมื่อ Activity ถูกสร้างใหม่ */
private object InstallState {
    @Volatile var running = false
    @Volatile var message = ""
}

class MainActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var button: Button
    private lateinit var statusFile: File

    private val refresh = object : Runnable {
        override fun run() {
            val live = runCatching { statusFile.readText() }.getOrNull()?.takeIf { it.isNotEmpty() }
            status.text = if (InstallState.running) (live ?: InstallState.message) else InstallState.message
            button.isEnabled = !InstallState.running
            if (InstallState.running) ui.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        statusFile = File(filesDir, "status.txt")
        val title = TextView(this).apply {
            text = "Xenion Launcher\ncore ${XenionCore.coreVersion()}\nเวอร์ชันทดสอบ M1: $M1_TEST_VERSION"
            textSize = 24f
        }
        status = TextView(this).apply { textSize = 16f }
        button = Button(this).apply {
            text = "ดาวน์โหลดเกม $M1_TEST_VERSION + Java ที่เกมต้องการ"
            setOnClickListener { startInstall() }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(title)
            addView(button)
            addView(status)
        })
        ui.post(refresh)
    }

    private fun startInstall() {
        if (InstallState.running) return
        InstallState.running = true
        InstallState.message = "เริ่มทำงาน..."
        statusFile.delete()
        val freeMb = { StatFs(filesDir.path).availableBytes / 1_000_000 }
        val gameDir = File(filesDir, "game").absolutePath
        val statusPath = statusFile.absolutePath
        Thread {
            // 1) ดาวน์โหลดเกม แล้วอ่านว่าเกมต้องใช้ Java รุ่นไหนจากข้อมูลของ Mojang
            val g = XenionCore.downloadGame(M1_TEST_VERSION, gameDir, freeMb(), statusPath)
            if (!g.startsWith("OK:")) {
                InstallState.message = g.removePrefix("ERR:")
                InstallState.running = false
                return@Thread
            }
            val javaMajor = g.removePrefix("OK:").substringAfterLast(':').toIntOrNull() ?: 21
            // 2) ติดตั้ง Java ตามรุ่นที่เกมต้องการ
            val j = XenionCore.ensureJre(javaMajor, File(filesDir, "runtimes/jre$javaMajor").absolutePath, freeMb(), statusPath)
            InstallState.message =
                if (j.startsWith("OK:")) "พร้อมแล้ว: เกม ${g.removePrefix("OK:")} และ Java $javaMajor"
                else j.removePrefix("ERR:")
            InstallState.running = false
        }.start()
        ui.post(refresh)
    }

    companion object {
        /** เวอร์ชันที่ใช้ทดสอบด่านกราฟิก (Java 21) — รุ่นล่าสุดต้องใช้ Java 25 และ LWJGL ที่ซับซ้อนกว่า */
        const val M1_TEST_VERSION = "1.21.11"
    }
}
