package com.xenoorigin.xenion.engine

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

/**
 * The FPS / RAM / battery bar at the top of the game screen. A plain Android view refreshed by a
 * timer, so it keeps updating however the overlay above it is drawn. Sits just below any touch
 * button in the top-centre band.
 */
class StatsBar(private val host: GameHost, private val parent: FrameLayout, private val shown: () -> Boolean) {
    private val dp = parent.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val view = TextView(parent.context).apply {
        setTextColor(Color.argb(235, 255, 255, 255))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.MONOSPACE
        setPadding((12 * dp).toInt(), (6 * dp).toInt(), (12 * dp).toInt(), (6 * dp).toInt())
        background = GradientDrawable().apply { cornerRadius = 14 * dp; setColor(Color.argb(140, 0, 0, 0)) }
        visibility = View.GONE
        isClickable = false
        isFocusable = false
    }
    private var ticks = 0

    private val tick = object : Runnable {
        override fun run() {
            runCatching { refresh() }.onFailure { EngineLog.line("stats bar: $it") }
            handler.postDelayed(this, 1000)
        }
    }

    fun start() {
        parent.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        handler.post(tick)
    }

    private fun refresh() {
        val on = shown()
        view.visibility = if (on) View.VISIBLE else View.GONE
        if (!on) return
        view.text = host.statsLine()
        val w = parent.width
        val half = (view.width.coerceAtLeast((300 * dp).toInt())) / 2 + (8 * dp).toInt()
        val top = host.buttonsBottomIn(w / 2 - half, w / 2 + half) + (6 * dp).toInt()
        val lp = view.layoutParams as FrameLayout.LayoutParams
        if (lp.topMargin != top) { lp.topMargin = top; view.layoutParams = lp }
        if (++ticks == 5) EngineLog.line("stats bar ok: \"${view.text}\" at y=$top")
    }
}

/** Writes a line into the game log (latestlog.txt) so a shared log shows what Xenion's game screen did. */
object EngineLog {
    fun line(msg: String) {
        runCatching { net.kdt.pojavlaunch.Logger.appendToLog("[Xenion] $msg") }
        android.util.Log.i("Xenion", msg)
    }
}
