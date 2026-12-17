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

    @Test fun eachThemeBringsItsOwnHighlightOnTheSameBlackGround() {
        assertEquals(1, XTheme.entries.map { it.bg }.toSet().size)
        assertEquals(XTheme.entries.size, XTheme.entries.map { it.accent to it.wall }.toSet().size)
        assertEquals(setOf(R.drawable.wall_aqua, R.drawable.wall_crimson), XTheme.entries.map { it.wall }.filter { it != 0 }.toSet())
    }
}
