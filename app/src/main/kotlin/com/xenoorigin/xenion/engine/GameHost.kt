package com.xenoorigin.xenion.engine

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.widget.Toast
import net.kdt.pojavlaunch.LwjglGlfwKeycode
import net.kdt.pojavlaunch.MainActivity
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.customcontrols.AqualisStyle
import net.kdt.pojavlaunch.customcontrols.ControlLayout
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import org.lwjgl.glfw.CallbackBridge
import net.kdt.pojavlaunch.R as EngineR

/**
 * What the Xenion in-game panel can ask the engine's game screen to do. Public engine APIs are
 * called directly; the few screens the engine keeps private (log, custom key, controls editor)
 * are reached by name, and a missing one shows a short message instead of crashing the game.
 */
class GameHost(val activity: MainActivity) {
    // ---------------------------------------------------------------- actions
    fun pressKey(glfwKey: Int) {
        CallbackBridge.sendKeyPress(glfwKey)
    }

    fun screenshot() = pressKey(LwjglGlfwKeycode.GLFW_KEY_F2.toInt())
    fun toggleHud() = pressKey(LwjglGlfwKeycode.GLFW_KEY_F1.toInt())
    fun toggleDebug() = pressKey(LwjglGlfwKeycode.GLFW_KEY_F3.toInt())
    fun openChat() = pressKey(LwjglGlfwKeycode.GLFW_KEY_T.toInt())
    fun toggleKeyboard() = MainActivity.switchKeyboardState()
    fun toggleMouse() = MainActivity.toggleMouse(activity)
    fun quit() = Tools.dialogForceClose(activity)
    fun openLog() = callPrivate("openLogOutput")
    fun sendCustomKey() = callPrivate("dialogSendCustomKey")
    fun editControls() = callPrivate("openCustomControls")

    // ---------------------------------------------------------------- settings (live)
    val resolution: Int get() = (LauncherPreferences.PREF_SCALE_FACTOR * 100).toInt()
    fun setResolution(percent: Int) {
        LauncherPreferences.PREF_SCALE_FACTOR = percent / 100f
        save { putInt("resolutionRatio", percent) }
        runCatching {
            field<Any>("minecraftGLView")?.javaClass?.getMethod("refreshSize")?.invoke(field<Any>("minecraftGLView"))
            field<Any>("mHotbarView")?.javaClass?.getMethod("onResolutionChanged")?.invoke(field<Any>("mHotbarView"))
        }.onFailure { Log.w(TAG, "resolution refresh", it) }
    }

    val sustained: Boolean get() = LauncherPreferences.PREF_SUSTAINED_PERFORMANCE
    fun setSustained(on: Boolean) {
        LauncherPreferences.PREF_SUSTAINED_PERFORMANCE = on
        save { putBoolean("sustainedPerformance", on) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) activity.window.setSustainedPerformanceMode(on)
    }

    fun applyPreset(p: Preset) {
        setResolution(p.resolution)
        setSustained(p.sustained)
    }

    val lookSpeed: Int get() = (LauncherPreferences.PREF_MOUSESPEED * 100).toInt()
    fun setLookSpeed(percent: Int) {
        LauncherPreferences.PREF_MOUSESPEED = percent / 100f
        save { putInt("mousespeed", percent) }
    }

    val buttonSize: Int get() = LauncherPreferences.PREF_BUTTONSIZE.toInt()
    /** Saved now; the buttons are rebuilt at the new size when [reloadButtons] runs. */
    fun setButtonSize(percent: Int) {
        LauncherPreferences.PREF_BUTTONSIZE = percent.toFloat()
        save { putInt("buttonscale", percent) }
    }
    fun reloadButtons() = runCatching { activity.exitEditor() }.onFailure { Log.w(TAG, "reload buttons", it) }

    /** Button look, picked by the player (Aqualis engine). Applies to the buttons on screen right away. */
    val buttonStyle: String get() = AqualisStyle.style
    val buttonColor: Int get() = AqualisStyle.color
    val buttonOpacity: Int get() = AqualisStyle.opacity
    val buttonRound: Int get() = AqualisStyle.round
    fun setButtonLook(style: String, color: Int, opacity: Int, round: Int) {
        AqualisStyle.save(style, color, opacity, round)
        runCatching { AqualisStyle.applyTo(activity.findViewById<ControlLayout>(EngineR.id.main_control_layout)) }
            .onFailure { Log.w(TAG, "button look", it) }
    }

    val longPressMs: Int get() = LauncherPreferences.PREF_LONGPRESS_TRIGGER
    fun setLongPressMs(ms: Int) {
        LauncherPreferences.PREF_LONGPRESS_TRIGGER = ms
        save { putInt("timeLongPressTrigger", ms) }
    }

    val gestures: Boolean get() = !LauncherPreferences.PREF_DISABLE_GESTURES
    fun setGestures(on: Boolean) {
        LauncherPreferences.PREF_DISABLE_GESTURES = !on
        save { putBoolean("disableGestures", !on) }
    }

    val gyro: Boolean get() = LauncherPreferences.PREF_ENABLE_GYRO
    fun setGyro(on: Boolean) {
        LauncherPreferences.PREF_ENABLE_GYRO = on
        save { putBoolean("enableGyro", on) }
        runCatching {
            val g = field<Any>("mGyroControl") ?: return@runCatching
            g.javaClass.getMethod("updateOrientation").invoke(g)
            g.javaClass.getMethod(if (on) "enable" else "disable").invoke(g)
        }.onFailure { Log.w(TAG, "gyro", it) }
    }

    val gyroSpeed: Int get() = (LauncherPreferences.PREF_GYRO_SENSITIVITY * 100).toInt()
    fun setGyroSpeed(percent: Int) {
        LauncherPreferences.PREF_GYRO_SENSITIVITY = percent / 100f
        save { putInt("gyroSensitivity", percent) }
    }

    // ---------------------------------------------------------------- device state
    val renderer: String get() = when (Tools.LOCAL_RENDERER) {
        "opengles2" -> "GL4ES"
        "opengles_mobileglues" -> "MobileGlues"
        "opengles3_desktopgl_zink_kopper", "vulkan_zink" -> "Zink (Vulkan)"
        "opengles3_ltw" -> "LTW"
        null -> "Auto"
        else -> Tools.LOCAL_RENDERER
    }

    fun thermalStatus(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) (activity.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus else -1

    fun statsLine(): String {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val usedMb = (mi.totalMem - mi.availMem) / 1_048_576
        val battery = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.let { it / 10f }
        val level = battery?.let {
            val l = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val s = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (l >= 0 && s > 0) l * 100 / s else null
        }
        return Stats.line(usedMb, mi.totalMem / 1_048_576, temp, level, FpsListener.latest())
    }

    /**
     * Lowest bottom edge (px, in the game screen) of the on-screen buttons in the top third that
     * overlap the horizontal band [left, right]: the status bar sits below them, not on top.
     */
    fun buttonsBottomIn(left: Int, right: Int): Int {
        val layout = activity.findViewById<android.view.ViewGroup>(EngineR.id.main_control_layout) ?: return 0
        val h = layout.height
        if (h <= 0) return 0
        var bottom = 0
        for (i in 0 until layout.childCount) {
            val v = layout.getChildAt(i)
            // only real buttons: shown, not see-through, not a big touch area spanning the screen
            if (v.visibility != android.view.View.VISIBLE || v.alpha < 0.05f || v.height <= 0 || v.height > h / 4) continue
            val l = v.x.toInt(); val t = v.y.toInt(); val r = l + v.width; val b = t + v.height
            if (t >= 0 && t < h / 3 && r > left && l < right) bottom = maxOf(bottom, b)
        }
        // never push the bar further than a third of the screen down
        return bottom.coerceAtMost(h / 3)
    }

    /**
     * Fades the engine's on-screen buttons out while a menu covers the game, and back in after.
     * Only the layout's own alpha changes: each button keeps its look and Hide GUI keeps working.
     * The menus cover the whole screen, so the faded buttons can't be pressed by mistake.
     */
    fun fadeControls(hidden: Boolean, ms: Long) {
        listOf(EngineR.id.main_control_layout, EngineR.id.drawer_button).forEach { id ->
            val v = activity.findViewById<android.view.View>(id) ?: return@forEach
            v.animate().cancel()
            v.animate().alpha(if (hidden) 0f else 1f).setDuration(ms).start()
        }
    }

    // ---------------------------------------------------------------- helpers
    private fun save(edit: android.content.SharedPreferences.Editor.() -> Unit) {
        LauncherPreferences.DEFAULT_PREF?.edit()?.apply(edit)?.apply()
    }

    private fun callPrivate(name: String) {
        runCatching {
            MainActivity::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(activity)
        }.onFailure {
            Log.w(TAG, "engine screen $name", it)
            Toast.makeText(activity, "This option isn't available in this engine version.", Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> field(name: String): T? = runCatching {
        MainActivity::class.java.getDeclaredField(name).apply { isAccessible = true }.get(activity) as T?
    }.getOrNull()

    companion object { private const val TAG = "XenionGameHost" }
}
