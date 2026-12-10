package com.xenoorigin.xenion.engine

import net.kdt.pojavlaunch.LwjglGlfwKeycode
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Turns button layouts from other launchers into the engine's own layout file
 * (PojavLauncher "CustomControls" JSON, version 8).
 *
 * - PojavLauncher, Amethyst, MojoLauncher and other Pojav-based launchers already use this format:
 *   the file is checked and kept as it is (the engine upgrades older versions itself).
 * - ZalithLauncher 2 ("editorVersion" layouts, LayerController module): converted.
 * - Fold Craft Launcher ("controllerVersion" controllers): converted.
 *
 * Formats were read from each project's source code. Buttons in hidden layers or groups are left out,
 * because the engine has no layers; d-pads and joysticks become the engine's WASD joystick.
 */
object ControlImport {
    enum class Format(val label: String) { POJAV("PojavLauncher / Amethyst / Mojo"), ZALITH("Zalith Launcher 2"), FCL("Fold Craft Launcher") }

    /** Screen size in dp, landscape (width >= height). Percent sizes become dp with it. */
    data class Screen(val widthDp: Float, val heightDp: Float)

    data class Result(val format: Format, val name: String, val json: String, val buttons: Int, val joysticks: Int, val skipped: Int)

    class ImportException(message: String) : Exception(message)

    // engine special "keys" (ControlData.SPECIALBTN_*)
    private const val KEYBOARD = -1
    private const val MOUSE_LEFT = -3
    private const val MOUSE_RIGHT = -4
    private const val VIRTUAL_MOUSE = -5
    private const val MOUSE_MIDDLE = -6
    private const val SCROLL_UP = -7
    private const val SCROLL_DOWN = -8
    private const val MENU = -9

    fun detect(o: JSONObject): Format? = when {
        o.has("mControlDataList") || o.has("mJoystickDataList") || o.has("mDrawerDataList") -> Format.POJAV
        o.has("editorVersion") && o.has("layers") -> Format.ZALITH
        o.has("controllerVersion") && o.has("viewGroups") -> Format.FCL
        else -> null
    }

    fun convert(text: String, fileName: String, screen: Screen): Result {
        if (text.length > 4_000_000) throw ImportException("That file is too big to be a button layout.")
        val o = runCatching { JSONObject(text) }.getOrNull() ?: throw ImportException("That file isn't a button layout (not JSON).")
        val fallback = fileName.substringBeforeLast('.').ifBlank { "Imported" }
        return when (detect(o)) {
            Format.POJAV -> pojav(o, fallback)
            Format.ZALITH -> zalith(o, fallback, screen)
            Format.FCL -> fcl(o, fallback, screen)
            null -> throw ImportException("Aqualis doesn't know this layout format. It reads PojavLauncher, Amethyst, Mojo, Zalith 2 and FCL layouts.")
        }
    }

    // ------------------------------------------------------------------ Pojav family

    private fun pojav(o: JSONObject, name: String): Result {
        val buttons = o.optJSONArray("mControlDataList")?.length() ?: 0
        val sticks = o.optJSONArray("mJoystickDataList")?.length() ?: 0
        val drawers = o.optJSONArray("mDrawerDataList")?.length() ?: 0
        if (buttons + sticks + drawers == 0) throw ImportException("This layout has no buttons.")
        return Result(Format.POJAV, name, o.toString(), buttons + drawers, sticks, 0)
    }

    // ------------------------------------------------------------------ shared output

    private class Out {
        val buttons = JSONArray()
        val sticks = JSONArray()
        var skipped = 0

        fun json() = JSONObject()
            .put("version", 8).put("scaledAt", 100)
            .put("mControlDataList", buttons).put("mDrawerDataList", JSONArray()).put("mJoystickDataList", sticks)
            .toString()
    }

    /** x, y: 0..1 of the free space (screen minus the button), top-left anchored. Both FCL and Zalith place buttons this way. */
    private fun pos(fx: Double, fy: Double) = Pair(
        String.format(Locale.US, "(\${screen_width} - \${width}) * %.4f", fx.coerceIn(0.0, 1.0)),
        String.format(Locale.US, "(\${screen_height} - \${height}) * %.4f", fy.coerceIn(0.0, 1.0)),
    )

    private fun button(
        name: String, keys: List<Int>, fx: Double, fy: Double, wDp: Float, hDp: Float,
        bg: Int, stroke: Int, strokeDp: Float, radiusDp: Float,
        toggle: Boolean = false, swipe: Boolean = false, passThru: Boolean = false, inGame: Boolean = true, inMenu: Boolean = true,
    ): JSONObject {
        val (x, y) = pos(fx, fy)
        val w = wDp.coerceIn(16f, 400f); val h = hDp.coerceIn(16f, 400f)
        val corner = if (radiusDp <= 0f) 0f else (radiusDp / (minOf(w, h) / 2f) * 100f).coerceIn(0f, 100f)
        val k = keys.filter { it != 0 }.distinct().take(4)
        return JSONObject()
            .put("name", name.take(40)).put("keycodes", JSONArray(k + List(4 - k.size) { 0 }))
            .put("dynamicX", x).put("dynamicY", y)
            .put("width", w.toDouble()).put("height", h.toDouble())
            .put("opacity", 1).put("bgColor", bg).put("strokeColor", stroke)
            .put("strokeWidth", strokeDp.coerceIn(0f, 10f).toDouble()).put("cornerRadius", corner.toDouble())
            .put("isToggle", toggle).put("isSwipeable", swipe).put("passThruEnabled", passThru)
            .put("displayInGame", inGame).put("displayInMenu", inMenu)
    }

    private fun joystick(fx: Double, fy: Double, sizeDp: Float, inGame: Boolean, inMenu: Boolean): JSONObject =
        button("Move", emptyList(), fx, fy, sizeDp, sizeDp, 0x4D000000, 0x99FFFFFF.toInt(), 1f, 1000f, inGame = inGame, inMenu = inMenu)
            .put("forwardLock", true).put("absolute", false)

    // ------------------------------------------------------------------ Fold Craft Launcher

    /** FCL keycode (Linux input codes) -> GLFW, from FCL's LwjglKeycodeMap. */
    private val FCL_KEYS: Map<Int, Int> = mapOf(
        102 to 268, 1 to 256, 11 to 48, 2 to 49, 3 to 50, 4 to 51, 5 to 52, 6 to 53, 7 to 54, 8 to 55, 9 to 56, 10 to 57,
        103 to 265, 108 to 264, 105 to 263, 106 to 262,
        30 to 65, 48 to 66, 46 to 67, 32 to 68, 18 to 69, 33 to 70, 34 to 71, 35 to 72, 23 to 73, 36 to 74, 37 to 75, 38 to 76, 50 to 77,
        49 to 78, 24 to 79, 25 to 80, 16 to 81, 19 to 82, 31 to 83, 20 to 84, 22 to 85, 47 to 86, 17 to 87, 45 to 88, 21 to 89, 44 to 90,
        51 to 44, 52 to 46, 56 to 342, 100 to 346, 42 to 340, 54 to 344, 15 to 258, 57 to 32, 28 to 257, 14 to 259, 41 to 96, 12 to 45,
        13 to 61, 26 to 91, 27 to 93, 43 to 92, 39 to 59, 40 to 39, 53 to 47, 104 to 266, 109 to 267, 29 to 341, 97 to 345, 58 to 280,
        119 to 284, 107 to 269, 110 to 260,
        59 to 290, 60 to 291, 61 to 292, 62 to 293, 63 to 294, 64 to 295, 65 to 296, 66 to 297, 67 to 298, 68 to 299, 87 to 300, 88 to 301,
        69 to 282, 83 to 330, 74 to 333, 55 to 332, 78 to 334, 98 to 331, 96 to 335, 117 to 336,
        82 to 320, 79 to 321, 80 to 322, 81 to 323, 75 to 324, 76 to 325, 77 to 326, 71 to 327, 72 to 328, 73 to 329, 111 to 261,
        // FCLInput mouse codes
        1000 to MOUSE_LEFT, 1001 to MOUSE_MIDDLE, 1002 to MOUSE_RIGHT, 1003 to SCROLL_UP, 1004 to SCROLL_DOWN,
    )

    private fun JSONArray?.ints(): List<Int> = if (this == null) emptyList() else (0 until length()).map { optInt(it) }

    private fun fcl(o: JSONObject, fallback: String, screen: Screen): Result {
        val out = Out()
        val styles = HashMap<String, JSONObject>()
        o.optJSONArray("buttonStyles")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { styles[it.optString("name")] = it } }

        fun size(base: JSONObject, key: String, abs: String): Float {
            if (base.optString("sizeType", "PERCENTAGE") == "ABSOLUTE") return base.optDouble(abs, 50.0).toFloat()
            val p = base.optJSONObject(key) ?: return 50f
            val ref = if (p.optString("reference", "SCREEN_WIDTH") == "SCREEN_HEIGHT") screen.heightDp else screen.widthDp
            return ref * p.optInt("size", 50) / 1000f
        }
        fun visible(base: JSONObject) = when (base.optString("visibilityType", "ALWAYS")) {
            "IN_GAME" -> true to false
            "MENU" -> false to true
            else -> true to true
        }

        val groups = o.optJSONArray("viewGroups") ?: JSONArray()
        for (g in 0 until groups.length()) {
            val group = groups.optJSONObject(g) ?: continue
            val data = group.optJSONObject("viewData") ?: continue
            val hidden = group.optString("visibility", "VISIBLE") != "VISIBLE"
            val btns = data.optJSONArray("buttonList") ?: JSONArray()
            val dirs = data.optJSONArray("directionList") ?: JSONArray()
            if (hidden) { out.skipped += btns.length() + dirs.length(); continue }

            for (i in 0 until btns.length()) {
                val b = btns.optJSONObject(i) ?: continue
                val base = b.optJSONObject("baseInfo") ?: JSONObject()
                val ev = b.optJSONObject("event") ?: JSONObject()
                val press = ev.optJSONObject("pressEvent") ?: JSONObject()
                val click = ev.optJSONObject("clickEvent") ?: JSONObject()
                // a toggle in FCL is a click that keeps the key down (autoKeep)
                val toggle = press.optBoolean("autoKeep") || (click.optBoolean("autoKeep") && press.optJSONArray("outputKeycodes").ints().isEmpty())
                val main = if (press.optJSONArray("outputKeycodes").ints().isNotEmpty() || !toggle) press else click
                val keys = main.optJSONArray("outputKeycodes").ints().mapNotNull { FCL_KEYS[it] }.toMutableList()
                if (press.optBoolean("openMenu") || click.optBoolean("openMenu")) keys += MENU
                if (press.optBoolean("input") || click.optBoolean("input")) keys += KEYBOARD
                if (press.optBoolean("switchMouseMode") || click.optBoolean("switchMouseMode")) keys += VIRTUAL_MOUSE
                if (keys.isEmpty()) { out.skipped++; continue }
                val st = styles[b.optString("style")]
                val (inGame, inMenu) = visible(base)
                out.buttons.put(button(
                    b.optString("text").ifBlank { "Button" }, keys,
                    base.optInt("xPosition") / 1000.0, base.optInt("yPosition") / 1000.0,
                    size(base, "percentageWidth", "absoluteWidth"), size(base, "percentageHeight", "absoluteHeight"),
                    bg = st?.optInt("fillColor", 0x4D000000) ?: 0x4D000000,
                    stroke = st?.optInt("strokeColor", -1) ?: -1,
                    strokeDp = (st?.optInt("strokeWidth", 10) ?: 10) / 10f,
                    radiusDp = (st?.optInt("cornerRadius", 100) ?: 100) / 10f,
                    toggle = toggle, swipe = ev.optBoolean("swipable"), passThru = ev.optBoolean("pointerFollow"),
                    inGame = inGame, inMenu = inMenu,
                ))
            }
            for (i in 0 until dirs.length()) {
                val d = dirs.optJSONObject(i) ?: continue
                val base = d.optJSONObject("baseInfo") ?: JSONObject()
                val s = size(base, "percentageWidth", "absoluteWidth")
                val (inGame, inMenu) = visible(base)
                out.sticks.put(joystick(base.optInt("xPosition") / 1000.0, base.optInt("yPosition") / 1000.0, s, inGame, inMenu))
            }
        }
        val name = o.optString("name").ifBlank { fallback }
        if (out.buttons.length() + out.sticks.length() == 0) throw ImportException("No buttons in this layout could be used.")
        return Result(Format.FCL, name, out.json(), out.buttons.length(), out.sticks.length(), out.skipped)
    }

    // ------------------------------------------------------------------ Zalith Launcher 2

    /** "GLFW_KEY_W" -> 87, from the engine's own GLFW table. */
    private val GLFW: Map<String, Int> by lazy {
        LwjglGlfwKeycode::class.java.fields
            .filter { it.name.startsWith("GLFW_KEY_") && java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .associate { it.name to (it.get(null) as Number).toInt() }
    }

    private fun zalithKey(name: String): Int? = when (name) {
        "GLFW_MOUSE_BUTTON_LEFT", "GLFW_MOUSE_BUTTON_1" -> MOUSE_LEFT
        "GLFW_MOUSE_BUTTON_RIGHT", "GLFW_MOUSE_BUTTON_2" -> MOUSE_RIGHT
        "GLFW_MOUSE_BUTTON_MIDDLE", "GLFW_MOUSE_BUTTON_3" -> MOUSE_MIDDLE
        else -> GLFW[name]?.takeIf { it > 0 }
    }

    /** Zalith colours are numbers: unsigned ARGB, or (older files) ARGB in the high 32 bits. */
    private fun zColor(v: Any?, def: Int): Int {
        val l = (v as? Number)?.toLong() ?: return def
        return if (l ushr 32 != 0L) (l ushr 32).toInt() else l.toInt()
    }

    private fun zalith(o: JSONObject, fallback: String, screen: Screen): Result {
        val out = Out()
        val styles = HashMap<String, JSONObject>()
        o.optJSONArray("styles")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { s ->
                val cfg = s.optJSONObject("lightStyle") ?: s.optJSONObject("darkStyle") ?: return@let
                styles[s.optString("uuid")] = cfg; styles[s.optString("name")] = cfg
            }
        }
        fun dim(size: JSONObject?, horizontal: Boolean): Float {
            if (size == null) return 50f
            val w = if (horizontal) "width" else "height"
            return when (size.optString("type", "percentage")) {
                "dp" -> size.optDouble("${w}Dp", 50.0).toFloat()
                "wrap_content" -> 50f
                else -> {
                    val ref = if (size.optString("${w}Reference", "screen_height") == "screen_width") screen.widthDp else screen.heightDp
                    ref * size.optInt("${w}Percentage", 1400) / 10000f
                }
            }
        }
        fun visible(type: String) = when (type) { "in_game" -> true to false; "in_menu" -> false to true; else -> true to true }

        val layers = o.optJSONArray("layers") ?: JSONArray()
        for (l in 0 until layers.length()) {
            val layer = layers.optJSONObject(l) ?: continue
            val normal = layer.optJSONArray("normalButtons") ?: JSONArray()
            val sticks = layer.optJSONArray("joystickButtons") ?: JSONArray()
            if (layer.optBoolean("hide")) { out.skipped += normal.length() + sticks.length(); continue }
            val layerVis = layer.optString("visibilityType", "always")
            for (i in 0 until normal.length()) {
                val b = normal.optJSONObject(i) ?: continue
                val events = b.optJSONArray("clickEvents") ?: JSONArray()
                val keys = (0 until events.length()).mapNotNull { events.optJSONObject(it) }
                    .filter { it.optString("type") == "key" }.mapNotNull { zalithKey(it.optString("key")) }
                if (keys.isEmpty()) { out.skipped++; continue }
                val p = b.optJSONObject("position") ?: JSONObject()
                val size = b.optJSONObject("buttonSize")
                val st = styles[b.optString("buttonStyle")]
                val shape = st?.optJSONObject("borderRadius")
                val alpha = st?.optDouble("alpha", 1.0)?.toFloat() ?: 1f
                val bgRaw = zColor(st?.opt("backgroundColor"), 0x4D000000)
                val bg = (((bgRaw ushr 24) * alpha).toInt().coerceIn(0, 255) shl 24) or (bgRaw and 0xFFFFFF)
                val vis = b.optString("visibilityType", "always").let { if (it == "always") layerVis else it }
                val (inGame, inMenu) = visible(vis)
                out.buttons.put(button(
                    b.optJSONObject("text")?.optString("default").orEmpty().ifBlank { "Button" }, keys,
                    p.optInt("x") / 10000.0, p.optInt("y") / 10000.0, dim(size, true), dim(size, false),
                    bg = bg, stroke = zColor(st?.opt("borderColor"), -1),
                    strokeDp = st?.optInt("borderWidth", 1)?.toFloat() ?: 1f,
                    radiusDp = shape?.optDouble("topStart", 12.0)?.toFloat() ?: 12f,
                    toggle = b.optBoolean("isToggleable"), swipe = b.optBoolean("isSwipple"), passThru = b.optBoolean("isPenetrable"),
                    inGame = inGame, inMenu = inMenu,
                ))
            }
            for (i in 0 until sticks.length()) {
                val s = sticks.optJSONObject(i) ?: continue
                val p = s.optJSONObject("position") ?: JSONObject()
                val sizeDp = if (s.optString("sizeType", "percentage") == "dp") s.optDouble("sizeDp", 200.0).toFloat()
                    else screen.heightDp * s.optInt("sizePercentage", 2500) / 10000f
                val (inGame, inMenu) = visible(s.optString("visibilityType", "always").let { if (it == "always") layerVis else it })
                out.sticks.put(joystick(p.optInt("x") / 10000.0, p.optInt("y") / 10000.0, sizeDp, inGame, inMenu))
            }
        }
        val name = o.optJSONObject("info")?.optJSONObject("name")?.optString("default").orEmpty()
            .ifBlank { o.optJSONObject("info")?.optString("name").orEmpty() }.ifBlank { fallback }
        if (out.buttons.length() + out.sticks.length() == 0) throw ImportException("No buttons in this layout could be used.")
        return Result(Format.ZALITH, name, out.json(), out.buttons.length(), out.sticks.length(), out.skipped)
    }

    /** A file name that is safe in controlmap/. */
    fun fileName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9 _.-]"), "").trim().trimStart('.').replace(' ', '_').take(40).ifBlank { "imported" } + ".json"
}
