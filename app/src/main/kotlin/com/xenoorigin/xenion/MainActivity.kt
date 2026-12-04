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
        getSharedPreferences("xenion", 0).getString("theme", null)
            ?.let { n -> com.xenoorigin.xenion.ui.XTheme.values().firstOrNull { it.name == n } }
            ?.let { com.xenoorigin.xenion.ui.Xc.theme = it }
        setContent { XenionApp(vm) }
    }
}
