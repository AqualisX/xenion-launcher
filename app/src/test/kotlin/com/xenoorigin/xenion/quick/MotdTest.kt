package com.xenoorigin.xenion.quick

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotdTest {
    @Test fun legacy_colours_and_styles() {
        assertEquals(listOf(
            Run("Gold ", 0xFFAA00), Run("Bold", 0xFFAA00, bold = true), Run(" plain", null),
        ), Motd.legacy("§6Gold §lBold§r plain"))
    }

    @Test fun a_colour_code_clears_the_styles() {
        assertEquals(listOf(Run("A", null, bold = true), Run("B", 0x55FF55)), Motd.legacy("§lA§aB"))
    }

    @Test fun hex_legacy_form() {
        assertEquals(listOf(Run("Red", 0xFF0000)), Motd.legacy("§x§F§F§0§0§0§0Red"))
        assertEquals(listOf(Run("Lower", 0x12AB34)), Motd.legacy("§x§1§2§a§b§3§4Lower"))
    }

    @Test fun unknown_and_dangling_codes_are_dropped() {
        assertEquals(listOf(Run("ab", null)), Motd.legacy("a§zb§"))
    }

    @Test fun component_with_extra_inherits() {
        val c = JSONObject("""{"text":"A","color":"red","extra":[{"text":"B","bold":true},{"text":"C","color":"#123456"}]}""")
        assertEquals(listOf(Run("A", 0xFF5555), Run("B", 0xFF5555, bold = true), Run("C", 0x123456)), Motd.fromDescription(c))
    }

    @Test fun plugin_gradient_keeps_one_colour_per_letter() {
        val c = JSONObject("""{"text":"","extra":[{"text":"H","color":"#FF0000"},{"text":"i","color":"#00FF00"},{"text":"!","color":"#0000FF"}]}""")
        assertEquals(listOf(Run("H", 0xFF0000), Run("i", 0x00FF00), Run("!", 0x0000FF)), Motd.fromDescription(c))
    }

    @Test fun list_form_and_plain_string_and_legacy_inside_a_component() {
        assertEquals(listOf(Run("A", 0x55FFFF), Run("B", 0x55FFFF, italic = true)),
            Motd.fromDescription(JSONArray("""[{"text":"A","color":"aqua"},{"text":"B","italic":true}]""")))
        assertEquals(listOf(Run("Hi", 0xFFFF55)), Motd.fromDescription("§eHi"))
        assertEquals(listOf(Run("x", 0x55FF55, underlined = true)), Motd.fromDescription(JSONObject("""{"text":"§ax","underlined":true}""")))
        assertEquals(listOf(Run("??", null, obfuscated = true), Run("s", null, strikethrough = true)), Motd.fromDescription("§k??§r§ms"))
    }

    @Test fun lines_split_on_newlines_and_keep_two() {
        val l = Motd.lines(Motd.legacy("§aOne\n§bTwo\nThree"))
        assertEquals(2, l.size)
        assertEquals(listOf(Run("One", 0x55FF55)), l[0])
        assertEquals(listOf(Run("Two", 0x55FFFF)), l[1])
    }

    @Test fun huge_or_deep_descriptions_stop_quietly() {
        var deep = JSONObject().put("text", "x")
        repeat(200) { deep = JSONObject().put("text", "y").put("extra", JSONArray().put(deep)) }
        val r = Motd.fromDescription(deep)
        assertTrue(r.sumOf { it.text.length } <= 40)
        val long = Motd.fromDescription("a".repeat(100_000))
        assertTrue(long.sumOf { it.text.length } <= Motd.MAX_CHARS)
        assertEquals(emptyList<Run>(), Motd.fromDescription(null))
    }
    /** A line holds at most [Motd.MAX_LINE_CHARS] characters, so a huge obfuscated MOTD costs little per tick. */
    @Test fun lines_are_cut_to_what_fits_on_screen() {
        val l = Motd.lines(listOf(Run("x".repeat(4000), null, obfuscated = true), Run("y", 0xFF0000), Run("\nnext", null)))
        assertEquals(Motd.MAX_LINE_CHARS, l[0].sumOf { it.text.length })
        assertEquals(listOf(Run("next", null)), l[1])
        assertEquals(listOf(Run("ab", null), Run("c", 0xFF0000)), Motd.lines(listOf(Run("ab", null), Run("cd", 0xFF0000)), maxChars = 3)[0])
    }
}
