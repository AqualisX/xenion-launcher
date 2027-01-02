package com.xenoorigin.xenion.engine

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the buttons on the game's screen are while the player moves them around: the game's own
 * (from the button layout file) and the round Fenix ones, all as plain boxes in screen pixels.
 * No Android in here, so every rule can be tested.
 */
object ButtonPlan {
    data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
        val right get() = x + w
        val bottom get() = y + h
        val cx get() = x + w / 2
        val cy get() = y + h / 2
        fun hits(o: Box) = x < o.right - 1 && o.x < right - 1 && y < o.bottom - 1 && o.y < bottom - 1
    }

    /** One button. [id] is "dock:menu" or "pad:3"; [round] = a circle; [square] = keeps width and height the same. */
    data class Item(val id: String, val name: String, val icon: String?, val box: Box, val square: Boolean, val corner: Float)

    /** A box moved by the finger, and the lines it lined up with (px), for drawing. */
    data class Snap(val box: Box, val lineX: Float?, val lineY: Float?)

    fun keepIn(b: Box, w: Float, h: Float) = b.copy(x = b.x.coerceIn(0f, (w - b.w).coerceAtLeast(0f)), y = b.y.coerceIn(0f, (h - b.h).coerceAtLeast(0f)))

    /**
     * Pulls [b] the last few pixels ([reach]) so it lines up: with the edge space ([edge]) round the
     * screen, the middle of the screen, or another button's edge or middle. Else it stays where the finger has it.
     */
    fun snap(b: Box, others: List<Box>, w: Float, h: Float, edge: Float, gap: Float, reach: Float): Snap {
        // what may line up (the left, middle or right of the box) with what, and where its line is
        fun best(at: Float, size: Float, screen: Float, spans: List<Pair<Float, Float>>): Pair<Float, Float?> {
            var to = at; var line: Float? = null; var least = reach
            fun tryAt(target: Float, l: Float) { val d = abs(target - at); if (d < least) { least = d; to = target; line = l } }
            tryAt(edge, edge); tryAt(screen - edge - size, screen - edge); tryAt((screen - size) / 2, screen / 2)
            spans.forEach { (a, z) ->
                tryAt(a, a); tryAt(z - size, z); tryAt((a + z - size) / 2, (a + z) / 2)
                tryAt(z + gap, z + gap); tryAt(a - gap - size, a - gap)
            }
            return to to line
        }
        val (x, lx) = best(b.x, b.w, w, others.map { it.x to it.right })
        val (y, ly) = best(b.y, b.h, h, others.map { it.y to it.bottom })
        return Snap(keepIn(b.copy(x = x, y = y), w, h), lx, ly)
    }

    /** Grows or shrinks [b] round its middle, between [min] and [max] px wide, and keeps it on screen. */
    fun scale(b: Box, by: Float, min: Float, max: Float, w: Float, h: Float): Box {
        val k = (b.w * by).coerceIn(min, max) / b.w
        val nw = b.w * k; val nh = b.h * k
        return keepIn(Box(b.cx - nw / 2, b.cy - nh / 2, nw, nh), w, h)
    }

    /** The place nearest to [nearX], [nearY] (its middle, px) where a button of [size] px lies on nothing; that very place when the screen is full. */
    fun free(size: Float, others: Collection<Box>, w: Float, h: Float, gap: Float, nearX: Float, nearY: Float): Box {
        fun at(cx: Float, cy: Float) = keepIn(Box(cx - size / 2, cy - size / 2, size, size), w, h)
        val step = size / 4; var best: Box? = null; var least = Float.MAX_VALUE
        var y = gap + size / 2
        while (y <= h - gap - size / 2) {
            var x = gap + size / 2
            while (x <= w - gap - size / 2) {
                val b = at(x, y); val d = (x - nearX) * (x - nearX) + (y - nearY) * (y - nearY)
                if (d < least && others.none { o -> Box(b.x - gap, b.y - gap, size + 2 * gap, size + 2 * gap).hits(o) }) { least = d; best = b }
                x += step
            }
            y += step
        }
        return best ?: at(nearX, nearY)
    }

    /** Everything on the other side, for left-handed players. */
    fun mirror(b: Box, w: Float) = b.copy(x = w - b.right)

    /** The buttons lying on top of another one. */
    fun clashes(all: Map<String, Box>): Set<String> {
        val out = HashSet<String>(); val l = all.entries.toList()
        for (i in l.indices) for (j in i + 1 until l.size) if (l[i].value.hits(l[j].value)) { out += l[i].key; out += l[j].key }
        return out
    }

    /**
     * A place in the layout file's own words: measured from the nearer edge as a part of the
     * screen, so it fits another screen too. The same way the engine writes one.
     */
    fun place(at: Float, size: Float, screen: Float, axis: String, sizeName: String): String {
        fun n(v: Float) = String.format(java.util.Locale.ROOT, "%.6f", v)
        return if (at + size / 2 > screen / 2) "${n((at + size) / screen)} * \${$axis} - \${$sizeName}" else "${n(at / screen)} * \${$axis}"
    }

    /** Works out a place from a layout file: numbers, + - * / and brackets, px(…), dp(…) and \${names}. Null when it can't be read. */
    fun read(text: String, vars: Map<String, Float>, density: Float): Float? {
        var s = text
        vars.forEach { (k, v) -> s = s.replace("\${$k}", "($v)") }
        return runCatching { Reader(s.replace(" ", ""), density).all() }.getOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }
    }

    private class Reader(val s: String, val density: Float) {
        var i = 0
        fun all(): Float { val v = sum(); require(i == s.length); return v }
        fun sum(): Float { var v = product(); while (i < s.length && (s[i] == '+' || s[i] == '-')) { val add = s[i++] == '+'; val r = product(); v = if (add) v + r else v - r }; return v }
        fun product(): Float { var v = one(); while (i < s.length && (s[i] == '*' || s[i] == '/')) { val times = s[i++] == '*'; val r = one(); v = if (times) v * r else v / r }; return v }
        fun one(): Float {
            if (s[i] == '-') { i++; return -one() }
            if (s[i] == '+') { i++; return one() }
            if (s.startsWith("px(", i)) { i += 2; return bracket() * density }
            if (s.startsWith("dp(", i)) { i += 2; return bracket() / density }
            if (s[i] == '(') return bracket()
            val from = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'E' || (s[i] in "+-" && s[i - 1] == 'E'))) i++
            return s.substring(from, i).toFloat()
        }
        fun bracket(): Float { require(s[i] == '('); i++; val v = sum(); require(s[i] == ')'); i++; return v }
    }

    /** The round Fenix buttons as boxes on a screen of [w] x [h] px. */
    fun ofDock(dock: Map<String, DockLayout.Slot>, w: Float, h: Float, density: Float): Map<String, Box> = dock.mapValues { (_, s) ->
        val px = s.size * density
        Box(s.x * (w - px).coerceAtLeast(0f), s.y * (h - px).coerceAtLeast(0f), px, px)
    }

    fun toDock(b: Box, w: Float, h: Float, density: Float) =
        DockLayout.fromPx(b.x, b.y, w.roundToInt(), h.roundToInt(), b.w.roundToInt(), (b.w / density).roundToInt())
}
