package com.xenoorigin.xenion.ui

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * A look someone made in Appearance, as a short text to copy, post and load:
 * `FENIX1-` and then the changed values, packed. Reading one only ever takes the values listed in
 * [PARTS] and only ones those settings accept, so a code can't change anything else.
 */
object LookCode {
    /** A look that comes with the app; [values] are the settings that differ from the default. */
    class Ready(val name: String, val values: Map<String, String>)

    /** What a look is made of. Size, motion and sounds stay out: they belong to the phone and the player. */
    val PARTS: List<Setting> by lazy {
        listOf(Setting.AppTheme, Setting.AccentColor, Setting.UiMode, Setting.GlassStyle, Setting.BlurStrength, Setting.GlassTint, Setting.Corners,
            Setting.ButtonLook, Setting.FontSet, Setting.TabsPlace, Setting.PanelSide, Setting.PanelWidth, Setting.ShowCoins, Setting.PlayerGlow,
            Setting.WorldPlace, Setting.WorldTime, Setting.WorldBlocks)
    }

    val READY = listOf(
        Ready("Fenix", emptyMap()),
        Ready("Tide", mapOf("theme" to "Ocean", "glass_style" to "Clear", "glass_blur" to "8", "corners" to "Round", "btn_style" to "Glass", "font_set" to "Clean", "world_place" to "Oasis", "world_time" to "Day")),
        Ready("Grove", mapOf("theme" to "Forest", "glass_style" to "Frosted", "glass_tint" to "50", "nav_place" to "Side", "world_place" to "Snowy pines", "world_time" to "Morning")),
        Ready("Paper", mapOf("theme" to "Sakura", "ui_mode" to "Light", "corners" to "Round", "font_set" to "Clean", "glass_tint" to "71")),
        Ready("Blocks", mapOf("theme" to "Steel", "glass_style" to "Solid", "corners" to "Sharp", "btn_style" to "Outline", "font_set" to "Pixel", "nav_place" to "Bottom", "world_place" to "Autumn woods", "world_time" to "Day")),
        Ready("Dusk", mapOf("theme" to "Midnight", "accent" to "Pink", "panel_side" to "Left", "font_set" to "Wide", "world_place" to "Flower meadow", "world_time" to "Night")),
    )

    private const val MARK = "FENIX1-"
    private const val MAX_CODE = 2_000
    private const val MAX_TEXT = 8_192
    private val FIND = Regex("""FENIX1-([A-Za-z0-9_-]+)""")

    /** [s]'s look as a code. */
    fun write(s: Settings): String = pack(JSONObject().apply { changed(s).forEach { (k, v) -> put(k, v) } }.toString())

    /** The values of [s] that differ from the default look. */
    fun changed(s: Settings): Map<String, String> = buildMap {
        for (p in PARTS) { val v = value(s, p); if (v != default(p)) put(p.key, v) }
    }

    /** The look in [text] (a code, or a message with one in it); null when there is none. */
    fun read(text: String): Map<String, String>? {
        if (text.length > 20_000) return null
        val body = FIND.find(text)?.groupValues?.get(1)?.takeIf { it.length <= MAX_CODE } ?: return null
        val json = runCatching { unpack(Base64.getUrlDecoder().decode(body)) }.getOrNull() ?: return null
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return buildMap { for (p in PARTS) o.opt(p.key)?.toString()?.takeIf { SettingsBundle.valid(p, it) }?.let { put(p.key, it) } }
    }

    /** Makes [s] look like [look]: what it doesn't mention goes back to the default. */
    fun use(look: Map<String, String>, s: Settings) {
        for (p in PARTS) {
            val v = look[p.key]?.takeIf { SettingsBundle.valid(p, it) } ?: default(p)
            when (p) {
                is Setting.Toggle -> s.set(p, v == "true")
                is Setting.Slider -> s.set(p, v.toInt())
                is Setting.Choice -> s.set(p, v)
            }
        }
    }

    internal fun pack(json: String): String {
        val d = Deflater(Deflater.BEST_COMPRESSION, true)
        d.setInput(json.toByteArray()); d.finish()
        val out = ByteArrayOutputStream(); val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return MARK + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** null when it isn't complete or unpacks to more than a look could ever be. */
    private fun unpack(b: ByteArray): String? {
        val i = Inflater(true)
        try {
            i.setInput(b)
            val out = ByteArrayOutputStream(); val buf = ByteArray(1024)
            while (!i.finished()) {
                val n = i.inflate(buf)
                if (n == 0 && (i.needsInput() || i.needsDictionary())) return null
                out.write(buf, 0, n)
                if (out.size() > MAX_TEXT) return null
            }
            return out.toString("UTF-8")
        } finally { i.end() }
    }

    private fun value(s: Settings, p: Setting): String = when (p) {
        is Setting.Toggle -> s.bool(p).toString(); is Setting.Slider -> s.int(p).toString(); is Setting.Choice -> s.choice(p)
    }
    private fun default(p: Setting): String = when (p) {
        is Setting.Toggle -> p.default.toString(); is Setting.Slider -> p.default.toString(); is Setting.Choice -> p.defaultChoice
    }
}
