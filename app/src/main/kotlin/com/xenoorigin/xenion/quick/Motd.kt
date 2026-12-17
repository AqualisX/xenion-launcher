package com.xenoorigin.xenion.quick

import org.json.JSONArray
import org.json.JSONObject

/** A piece of a server's message of the day with one look: [color] is 0xRRGGBB, null = the default text colour. */
data class Run(
    val text: String,
    val color: Int?,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: Boolean = false,
    val strikethrough: Boolean = false,
    val obfuscated: Boolean = false,
) {
    fun sameLook(o: Run) = color == o.color && bold == o.bold && italic == o.italic && underlined == o.underlined &&
        strikethrough == o.strikethrough && obfuscated == o.obfuscated
}

/**
 * Turns a status `description` into styled runs. Vanilla servers send a string with `§` codes; Spigot/Paper
 * and MOTD plugins send a text component (string, list or object with `text`, `color`, styles and `extra`),
 * often one colour per letter for gradients. Codes from minecraft.wiki's Formatting codes and Text component
 * format pages. Limits keep a hostile server from making the app do a lot of work.
 */
object Motd {
    const val MAX_CHARS = 4096
    const val MAX_RUNS = 2000
    const val MAX_DEPTH = 32
    /** More than a sheet row can show; keeps the per-frame work of an obfuscated line small. */
    const val MAX_LINE_CHARS = 120

    private val CODES = mapOf(
        '0' to 0x000000, '1' to 0x0000AA, '2' to 0x00AA00, '3' to 0x00AAAA, '4' to 0xAA0000, '5' to 0xAA00AA,
        '6' to 0xFFAA00, '7' to 0xAAAAAA, '8' to 0x555555, '9' to 0x5555FF, 'a' to 0x55FF55, 'b' to 0x55FFFF,
        'c' to 0xFF5555, 'd' to 0xFF55FF, 'e' to 0xFFFF55, 'f' to 0xFFFFFF,
    )
    private val NAMES = mapOf(
        "black" to '0', "dark_blue" to '1', "dark_green" to '2', "dark_aqua" to '3', "dark_red" to '4',
        "dark_purple" to '5', "gold" to '6', "gray" to '7', "dark_gray" to '8', "blue" to '9', "green" to 'a',
        "aqua" to 'b', "red" to 'c', "light_purple" to 'd', "yellow" to 'e', "white" to 'f',
    ).mapValues { CODES.getValue(it.value) }

    private class Out {
        val runs = ArrayList<Run>()
        var chars = 0
        val full get() = chars >= MAX_CHARS || runs.size >= MAX_RUNS

        fun add(text: String, look: Run) {
            if (text.isEmpty() || full) return
            val t = text.take(MAX_CHARS - chars)
            chars += t.length
            val last = runs.lastOrNull()
            if (last != null && last.sameLook(look)) runs[runs.size - 1] = last.copy(text = last.text + t)
            else runs += look.copy(text = t)
        }
    }

    /** A colour code drops the styles set by earlier codes, back to [base] (a component's own styles stay). */
    fun legacy(s: String, base: Run = Run("", null)): List<Run> = Out().also { legacy(s, base, it) }.runs

    private fun legacy(s: String, base: Run, out: Out) {
        var look = base
        val text = StringBuilder()
        fun flush() { out.add(text.toString(), look); text.clear() }
        var i = 0
        while (i < s.length && !out.full) {
            val c = s[i]
            if (c != '§') { text.append(c); i++; continue }
            if (i + 1 >= s.length) break
            val code = s[i + 1].lowercaseChar()
            when {
                code in CODES -> { flush(); look = base.copy(color = CODES[code]); i += 2 }
                code == 'x' -> {
                    val hex = hexAfter(s, i + 2)
                    flush()
                    if (hex != null) { look = base.copy(color = hex); i += 14 } else i += 2
                }
                code == 'k' -> { flush(); look = look.copy(obfuscated = true); i += 2 }
                code == 'l' -> { flush(); look = look.copy(bold = true); i += 2 }
                code == 'm' -> { flush(); look = look.copy(strikethrough = true); i += 2 }
                code == 'n' -> { flush(); look = look.copy(underlined = true); i += 2 }
                code == 'o' -> { flush(); look = look.copy(italic = true); i += 2 }
                code == 'r' -> { flush(); look = base; i += 2 }
                else -> i += 2
            }
        }
        flush()
    }

    /** `§R§R§G§G§B§B` starting at [from] (the part after `§x`), or null. */
    private fun hexAfter(s: String, from: Int): Int? {
        if (from + 12 > s.length) return null
        val digits = StringBuilder()
        for (k in 0 until 6) {
            if (s[from + 2 * k] != '§') return null
            val d = s[from + 2 * k + 1]
            if (d.digitToIntOrNull(16) == null) return null
            digits.append(d)
        }
        return digits.toString().toInt(16)
    }

    private fun color(v: String?): Int? = when {
        v == null -> null
        v.length == 7 && v[0] == '#' -> v.substring(1).toIntOrNull(16)
        else -> NAMES[v]
    }

    fun fromDescription(d: Any?): List<Run> = Out().also { component(d, Run("", null), 0, it) }.runs

    private fun component(d: Any?, parent: Run, depth: Int, out: Out) {
        if (depth > MAX_DEPTH || out.full || d == null || d == JSONObject.NULL) return
        when (d) {
            is String -> legacy(d, parent, out)
            is JSONArray -> {
                if (d.length() == 0) return
                // a list is its first element with the rest as that element's extra
                val first = d.opt(0)
                val look = if (first is JSONObject) style(first, parent) else parent
                component(first, parent, depth + 1, out)
                for (k in 1 until d.length()) { if (out.full) break; component(d.opt(k), look, depth + 1, out) }
            }
            is JSONObject -> {
                val look = style(d, parent)
                val text = when {
                    d.has("text") -> d.optString("text")
                    d.has("translate") -> d.optString("fallback", "")
                    else -> ""
                }
                legacy(text, look, out)
                val extra = d.optJSONArray("extra") ?: return
                for (k in 0 until extra.length()) { if (out.full) break; component(extra.opt(k), look, depth + 1, out) }
            }
            is Number, is Boolean -> out.add(d.toString(), parent)
        }
    }

    private fun style(o: JSONObject, parent: Run): Run {
        fun flag(name: String, inherited: Boolean) = if (o.has(name)) o.optBoolean(name, inherited) else inherited
        return Run(
            "", if (o.has("color")) color(o.optString("color")) ?: parent.color else parent.color,
            flag("bold", parent.bold), flag("italic", parent.italic), flag("underlined", parent.underlined),
            flag("strikethrough", parent.strikethrough), flag("obfuscated", parent.obfuscated),
        )
    }

    /** The runs cut into lines at `\n`, at most [max] lines (the game's server list shows two), each at most [maxChars] long. */
    fun lines(runs: List<Run>, max: Int = 2, maxChars: Int = MAX_LINE_CHARS): List<List<Run>> {
        val lines = ArrayList<MutableList<Run>>().apply { add(ArrayList()) }
        for (r in runs) {
            val parts = r.text.split('\n')
            parts.forEachIndexed { k, p ->
                if (k > 0) lines += ArrayList<Run>()
                if (p.isNotEmpty()) lines.last() += r.copy(text = p)
            }
        }
        return lines.take(max).map { clip(it, maxChars) }
    }

    private fun clip(line: List<Run>, maxChars: Int): List<Run> {
        var left = maxChars
        val out = ArrayList<Run>()
        for (r in line) {
            if (left <= 0) break
            out += if (r.text.length <= left) r else r.copy(text = r.text.take(left))
            left -= r.text.length
        }
        return out
    }
}
