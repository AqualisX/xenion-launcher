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

class MainActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var statusFile: File
    private var installing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        statusFile = File(filesDir, "status.txt")
        val title = TextView(this).apply {
            text = "Xenion Launcher\ncore ${XenionCore.coreVersion()}"
            textSize = 24f
        }
        status = TextView(this).apply { textSize = 16f }
        val install = Button(this).apply {
            text = "ติดตั้ง Java 21"
            setOnClickListener { installJre() }
        }
        val game = Button(this).apply {
            text = "ดาวน์โหลดเกม (เวอร์ชันล่าสุด)"
            setOnClickListener { downloadGame() }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(title)
            addView(install)
            addView(game)
            addView(status)
        })
    }

    private fun installJre() {
        if (installing) return
        installing = true
        status.text = "เริ่มติดตั้ง..."
        val freeMb = StatFs(filesDir.path).availableBytes / 1_000_000
        val dest = File(filesDir, "runtimes/jre21").absolutePath
        Thread {
            val r = XenionCore.ensureJre(21, dest, freeMb, statusFile.absolutePath)
            ui.post {
                installing = false
                status.text = if (r.startsWith("OK:")) "ติดตั้ง Java แล้ว: ${r.removePrefix("OK:")}" else r.removePrefix("ERR:")
            }
        }.start()
        ui.postDelayed(pollStatus, 500)
    }

    private fun downloadGame() {
        if (installing) return
        installing = true
        status.text = "เริ่มดาวน์โหลดเกม..."
        val freeMb = StatFs(filesDir.path).availableBytes / 1_000_000
        val dir = File(filesDir, "game").absolutePath
        Thread {
            val r = XenionCore.downloadGame("latest", dir, freeMb, statusFile.absolutePath)
            ui.post {
                installing = false
                status.text = if (r.startsWith("OK:")) "ดาวน์โหลดเกมแล้ว (${r.removePrefix("OK:")})" else r.removePrefix("ERR:")
            }
        }.start()
        ui.postDelayed(pollStatus, 500)
    }

    private val pollStatus: Runnable = Runnable {
        if (installing) {
            runCatching { statusFile.readText() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { status.text = it }
            ui.postDelayed(pollRef(), 500)
        }
    }
    private fun pollRef() = pollStatus
}
