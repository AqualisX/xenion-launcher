package com.xenoorigin.xenion.shots

import android.graphics.Bitmap
import android.graphics.Color
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import net.kdt.pojavlaunch.customcontrols.AqualisStyle
import net.kdt.pojavlaunch.customcontrols.keyboard.KeyboardPicker
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Pictures of the on-screen glass buttons and the keyboard key picker (see [ScreenShots] for how to run). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class ControlShots {
    private val out = System.getenv("AQUALIS_SHOTS")

    @Test fun controls() {
        assumeTrue(out != null)
        val act = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        net.kdt.pojavlaunch.Tools.currentDisplayMetrics = act.resources.displayMetrics
        val root = FrameLayout(act)
        root.background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF7EC8F2.toInt(), 0xFF5E9E4A.toInt(), 0xFF3F6B2E.toInt()))
        act.setContentView(root)
        val d = act.resources.displayMetrics.density
        listOf("W", "SHIFT", "JUMP", "INV", "E").forEachIndexed { i, s ->
            val t = TextView(act).apply {
                text = s; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 14f
                background = AqualisStyle.Glass(AqualisStyle.DEFAULT_COLOR, 12 * d, d)
                if (i == 2) { scaleX = 0.93f; scaleY = 0.93f }
            }
            root.addView(t, FrameLayout.LayoutParams((56 * d).toInt(), (56 * d).toInt()).apply { leftMargin = ((20 + i * 70) * d).toInt(); topMargin = (280 * d).toInt() })
        }
        fun save(name: String) {
            ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
            val v = act.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            File(out).mkdirs()
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        save("glass_buttons")
        KeyboardPicker.show(root, intArrayOf(87, 340, -3, 0)) {}
        save("key_picker")
    }
}
