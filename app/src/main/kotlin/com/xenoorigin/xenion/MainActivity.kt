package com.xenoorigin.xenion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.xenoorigin.xenion.ui.LauncherViewModel
import com.xenoorigin.xenion.ui.XenionApp

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // เต็มจอแบบเกม: ซ่อนแถบระบบ ปัดขอบจอเพื่อเรียกกลับชั่วคราว
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (savedInstanceState == null) vm.checkForUpdate(silent = true)
        setContent { XenionApp(vm) }
    }

    override fun onResume() {
        super.onResume()
        // the game's token file is only needed while a game starts: remove it once no game is running
        val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
        val gameRunning = am.runningAppProcesses.orEmpty().any { it.processName.endsWith(":game") }
        if (!gameRunning) {
            val dir = com.xenoorigin.xenion.account.AccountFiles.dir(filesDir.parentFile ?: return)
            Thread { com.xenoorigin.xenion.account.AccountFiles.scrub(dir) }.apply { isDaemon = true }.start()
            // and if the game didn't end by itself, say why
            Thread { runCatching { com.xenoorigin.xenion.engine.LastExit.look(this) }.getOrNull()?.let { runOnUiThread { vm.notice = it } } }.apply { isDaemon = true }.start()
        }
    }
}
