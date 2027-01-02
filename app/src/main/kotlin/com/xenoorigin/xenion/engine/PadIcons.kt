package com.xenoorigin.xenion.engine

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.text.method.TransformationMethod
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import net.kdt.pojavlaunch.customcontrols.AqualisStyle
import net.kdt.pojavlaunch.customcontrols.ControlLayout
import net.kdt.pojavlaunch.customcontrols.buttons.ControlButton
import net.kdt.pojavlaunch.customcontrols.buttons.ControlDrawer

/** Icons on the game's own on-screen buttons, in place of their names. Buttons with a key of the player's own choosing keep the name. */
object PadIcons {
    /** Engine preference: "0" = names instead of icons. */
    const val PREF = "fenix_btn_icons"

    // GLFW key or the engine's own action (negative) : icon
    private val BY_KEY = mapOf(
        32 to "jump", 340 to "sneak", 344 to "sneak", 341 to "toggle_sprint", -3 to "attack", -4 to "use", 69 to "bag", 81 to "drop",
        -9 to "controls", 84 to "chat", 256 to "pause_menu", -2 to "hide_scoreboard", 294 to "view", 70 to "swap", 258 to "players",
        -1 to "keystrokes", -5 to "pointer", 292 to "debug", 290 to "hide_hud", 291 to "camera", -7 to "next", -8 to "back", -6 to "pick", 47 to "command", 76 to "trophy",
        87 to "up", 83 to "down", 65 to "back", 68 to "next",
    )

    private val DROP_ALL = listOf(341, 81)

    fun of(keys: List<Int>, more: Boolean): String? = if (more) "more" else keys.filter { it != 0 }.let { k -> if (k == DROP_ALL) "drop" else k.singleOrNull()?.let { BY_KEY[it] } }

    /** Keeps every button of [layout] in step: those there now and those made later. */
    fun watch(layout: ControlLayout, on: () -> Boolean) {
        for (i in 0 until layout.childCount) dress(layout.getChildAt(i), on())
        layout.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
            override fun onChildViewAdded(parent: View?, child: View?) { child?.let { dress(it, on()) } }
            override fun onChildViewRemoved(parent: View?, child: View?) {}
        })
    }

    fun apply(layout: ControlLayout, on: Boolean) { for (i in 0 until layout.childCount) dress(layout.getChildAt(i), on) }

    private fun dress(v: View, on: Boolean) {
        val b = v as? ControlButton ?: return
        val icon = of(b.properties.keycodes.toList(), b is ControlDrawer)
        if (!on || icon == null) { if (b.transformationMethod === Blank) { b.transformationMethod = null; b.foreground = null }; return }
        b.contentDescription = b.properties.name
        b.transformationMethod = Blank // the engine sets the name again now and then; this keeps it from showing
        b.foreground = Icon(icon)
    }

    private object Blank : TransformationMethod {
        override fun getTransformation(source: CharSequence?, view: View?): CharSequence = " ".repeat(source?.length ?: 0) // as long as the name: Android counts on it
        override fun onFocusChanged(v: View?, s: CharSequence?, f: Boolean, d: Int, r: android.graphics.Rect?) {}
    }

    private class Icon(key: String) : Drawable() {
        private val soft: android.graphics.Path?
        private val clear: android.graphics.Path
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var alpha = 255
        init { val (s, c) = Ph.shape(key); soft = s.takeIf { it.isNotEmpty() }?.let(::path); clear = path(c) }
        private fun path(d: String) = PathParser().parsePathString(d).toPath().asAndroidPath()
        override fun draw(c: Canvas) {
            val side = minOf(bounds.width(), bounds.height()); val s = side * (if (side < bounds.width()) 0.62f else 0.5f) / 256f
            val col = AqualisStyle.textColor()
            c.save(); c.translate(bounds.exactCenterX() - 128 * s, bounds.exactCenterY() - 128 * s); c.scale(s, s)
            soft?.let { paint.color = col; paint.alpha = alpha * 70 / 255; c.drawPath(it, paint) }
            paint.color = col; paint.alpha = alpha; c.drawPath(clear, paint)
            c.restore()
        }
        override fun setAlpha(a: Int) { alpha = a; invalidateSelf() }
        override fun setColorFilter(f: android.graphics.ColorFilter?) { paint.colorFilter = f; invalidateSelf() }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
