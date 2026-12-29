package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Rework221Test {
    @Test fun hatPixelsCoverTheFaceByTheirAlpha() {
        val base = 0xFF102030.toInt()
        assertEquals(base, SkinFace.over(0x00FFFFFF, base))
        assertEquals(0xFFFF0000.toInt(), SkinFace.over(0xFFFF0000.toInt(), base))
        val half = SkinFace.over(0x80FFFFFF.toInt(), 0xFF000000.toInt())
        assertEquals(0xFF, half ushr 24)
        assertTrue((half and 0xFF) in 0x7E..0x82)
    }

    @Test fun everySettingHasASectionAndUpdatesLiveInAbout() {
        Setting.all.forEach { SettingsSection.of(it) }
        assertEquals(SettingsSection.ABOUT, SettingsSection.of(Setting.AutoUpdate))
        assertEquals(SettingsSection.APPEARANCE, SettingsSection.of(Setting.PlayerGlow))
        assertEquals(SettingsSection.GRAPHICS, SettingsSection.of(Setting.Renderer))
    }

    @Test fun eachThemeIsAWholeSetOfItsOwn() {
        assertEquals(XTheme.FENIX, XTheme.entries.first())
        assertEquals(XTheme.entries.size, XTheme.entries.map { it.ground }.toSet().size)
        assertEquals(XTheme.entries.size, XTheme.entries.map { it.accent }.toSet().size)
        assertEquals(XTheme.FENIX, XTheme.of("a theme from an older version"))
    }

    /** Text on a filled button and small text on the ground must stay readable in every theme (WCAG AA). */
    @Test fun everyThemeIsReadable() {
        fun lum(c: androidx.compose.ui.graphics.Color): Double {
            fun ch(v: Float) = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        fun ratio(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
            val x = lum(a); val y = lum(b); return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
        }
        for (a in Accent.entries) {
            assertTrue("${a.label} button ${ratio(a.ink, a.base)}", ratio(a.ink, a.base) >= 4.5)
            for (t in XTheme.entries) {
                assertTrue("${a.label} on ${t.label} ${ratio(a.link, t.panel)}", ratio(a.link, t.panel) >= 4.5)
                assertTrue("${a.label} on ${t.label} paper ${ratio(a.onPaper, t.paper)}", ratio(a.onPaper, t.paper) >= 4.5)
            }
        }
        for (t in XTheme.entries) assertTrue("${t.label} small text", ratio(t.muted, t.panel) >= 4.5)
    }
}
