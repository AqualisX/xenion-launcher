package com.xenoorigin.xenion.engine

import org.json.JSONArray
import org.json.JSONObject

/**
 * The game's own on-screen buttons (Jump, Attack, the stick…), read from and written to the engine's
 * layout file (version 8). [put] changes places and sizes, [edit] takes buttons away, gives them other
 * keys and puts new ones in; looks stay as they are.
 */
class PadLayout(val json: JSONObject) {
    private enum class Kind { BUTTON, DRAWER, STICK }
    private class Part(val id: String, val kind: Kind, val props: JSONObject, val holder: JSONObject) {
        val inGame get() = props.optBoolean("displayInGame", true)
    }

    private val parts: List<Part> = buildList {
        fun each(name: String, f: (Int, JSONObject) -> Unit) { val a = json.optJSONArray(name) ?: return; for (i in 0 until a.length()) a.optJSONObject(i)?.let { f(i, it) } }
        each("mJoystickDataList") { i, o -> add(Part("stick:$i", Kind.STICK, o, o)) }
        each("mControlDataList") { i, o -> add(Part("pad:$i", Kind.BUTTON, o, o)) }
        each("mDrawerDataList") { i, o -> o.optJSONObject("properties")?.let { add(Part("more:$i", Kind.DRAWER, it, o)) } }
    }

    private fun box(p: Part, w: Float, h: Float, density: Float, scale: Float): ButtonPlan.Box? {
        val grow = density * scale / json.optDouble("scaledAt", 100.0).toFloat().takeIf { it > 0f }.let { it ?: 100f }
        val bw = p.props.optDouble("width", 0.0).toFloat() * grow; val bh = p.props.optDouble("height", 0.0).toFloat() * grow
        if (!(bw > 0f) || !(bh > 0f)) return null
        val vars = mapOf(
            "top" to 0f, "left" to 0f, "right" to w - bw, "bottom" to h - bh, "width" to bw, "height" to bh,
            "screen_width" to w, "screen_height" to h, "margin" to (2 * density).toInt().toFloat(), "preferred_scale" to scale,
        )
        val x = ButtonPlan.read(p.props.optString("dynamicX"), vars, density) ?: return null
        val y = ButtonPlan.read(p.props.optString("dynamicY"), vars, density) ?: return null
        return ButtonPlan.Box(x, y, bw, bh)
    }

    /** The buttons you see while playing, in px on a screen of [w] x [h]; [scale] = the "Button size" setting. */
    fun items(w: Float, h: Float, density: Float, scale: Float): List<ButtonPlan.Item> = parts.filter { it.inGame }.mapNotNull { p ->
        val b = box(p, w, h, density, scale) ?: return@mapNotNull null
        ButtonPlan.Item(
            p.id, p.props.optString("name").ifBlank { if (p.kind == Kind.STICK) "Move" else "Button" },
            if (p.kind == Kind.STICK) "move" else PadIcons.of(keys(p.props), p.kind == Kind.DRAWER),
            b, square = p.kind == Kind.STICK, corner = if (p.kind == Kind.STICK) 100f else p.props.optDouble("cornerRadius", 0.0).toFloat(),
        )
    }

    private fun keys(o: JSONObject): List<Int> { val a = o.optJSONArray("keycodes") ?: JSONArray(); return (0 until a.length()).map { a.optInt(it) } }

    /** Puts the moved buttons where [boxes] says. A button only shown in menus that lies exactly on a moved one goes along. */
    fun put(boxes: Map<String, ButtonPlan.Box>, w: Float, h: Float, density: Float, scale: Float) {
        val before = parts.associateWith { box(it, w, h, density, scale) }
        val to = HashMap<Part, ButtonPlan.Box>()
        parts.forEach { p -> boxes[p.id]?.let { to[p] = it } }
        parts.filter { !it.inGame && it.kind == Kind.BUTTON }.forEach { twin ->
            val at = before[twin] ?: return@forEach
            to.entries.firstOrNull { (p, _) -> p.inGame && before[p]?.let { same(it, at) } == true }?.let { to[twin] = it.value }
        }
        val grow = density * scale / json.optDouble("scaledAt", 100.0).toFloat()
        to.forEach { (p, b) ->
            if (before[p]?.let { same(it, b) } == true) return@forEach
            p.props.put("dynamicX", ButtonPlan.place(b.x, b.w, w, "screen_width", "width"))
            p.props.put("dynamicY", ButtonPlan.place(b.y, b.h, h, "screen_height", "height"))
            p.props.put("width", (b.w / grow).toDouble()); p.props.put("height", (b.h / grow).toDouble())
            // its buttons drop down, or up when it sits in the lower half
            if (p.kind == Kind.DRAWER && p.holder.optString("orientation") in setOf("UP", "DOWN")) p.holder.put("orientation", if (b.cy > h / 2) "UP" else "DOWN")
        }
    }

    /** What button [id] does; null for the stick, a drawer and anything else that isn't one plain button. */
    fun action(id: String): PadAction? = parts.firstOrNull { it.id == id && it.kind == Kind.BUTTON }?.props?.let { o ->
        val k = keys(o).filter { it != 0 }
        PadAction(o.optString("name"), PadIcons.of(k, false), k, o.optBoolean("isToggle"), o.optBoolean("displayInMenu", true))
    }

    /**
     * Takes the buttons in [gone] away, makes those in [changed] do something else and puts the [added] ones in.
     * After [put]: the ids only hold until now.
     */
    fun edit(gone: Set<String>, changed: Map<String, PadAction>, added: List<Pair<PadAction, ButtonPlan.Box>>, w: Float, h: Float, density: Float, scale: Float) {
        fun JSONObject.does(a: PadAction) {
            put("name", a.name); put("keycodes", JSONArray((a.keys + List(PadActions.MOST) { 0 }).take(PadActions.MOST)))
            put("isToggle", a.hold); put("displayInGame", true); put("displayInMenu", a.menus)
        }
        parts.forEach { p -> if (p.kind == Kind.BUTTON) changed[p.id]?.let { p.props.does(it) } }
        val grow = density * scale / json.optDouble("scaledAt", 100.0).toFloat()
        val left = parts.filter { it.kind == Kind.BUTTON && it.id !in gone }.map { it.props } + added.map { (a, b) ->
            JSONObject().apply {
                does(a)
                put("dynamicX", ButtonPlan.place(b.x, b.w, w, "screen_width", "width")); put("dynamicY", ButtonPlan.place(b.y, b.h, h, "screen_height", "height"))
                put("width", (b.w / grow).toDouble()); put("height", (b.h / grow).toDouble())
                put("opacity", 1); put("bgColor", -1509025232); put("strokeColor", -1719675649); put("strokeWidth", 1); put("cornerRadius", NEW_CORNER.toDouble())
                put("isSwipeable", false); put("passThruEnabled", false)
            }
        }
        json.put("mControlDataList", JSONArray(left))
    }

    private fun same(a: ButtonPlan.Box, b: ButtonPlan.Box) = kotlin.math.abs(a.x - b.x) < 1.5f && kotlin.math.abs(a.y - b.y) < 1.5f && kotlin.math.abs(a.w - b.w) < 1.5f && kotlin.math.abs(a.h - b.h) < 1.5f

    companion object {
        /** New buttons are round and this big (dp at 100 %). */
        const val NEW_CORNER = 100f
        const val NEW_SIZE = 56f
        fun parse(text: String): PadLayout? = runCatching { JSONObject(text) }.getOrNull()?.takeIf { it.optInt("version") == 8 }?.let(::PadLayout)
    }
}

/** What the button editor needs from the running game. */
interface PadHost {
    /** The "Button size" setting, in percent. */
    val scale: Float
    /** The buttons as they are, and as Fenix ships them; null when the layout can't be read. */
    fun current(): PadLayout?
    fun fresh(): PadLayout?
    /** Saves the layout and rebuilds the buttons on screen. */
    fun save(layout: PadLayout)
}
