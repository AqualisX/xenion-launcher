package com.xenoorigin.xenion.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** กฎการเข้าถึงที่ได้จากการตรวจหน้าแอปด้วยสกิล ui-ux-pro-max */
class A11yRulesTest {
    private fun lum(c: Color): Double {
        fun f(v: Float): Double { val x = v.toDouble(); return if (x <= 0.03928) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
    }
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending(); return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun secondaryTextOnCardHasComfortableContrast() {
        // กฎ WCAG ขั้นต่ำ 4.5:1 — ขอเผื่อให้ถึง 5.5:1 ไม่ให้เฉียดขีด
        // การ์ดเป็นขาวโปร่ง จึงวัดสีที่เห็นจริงหลังซ้อนบนพื้นแอป
        val card = com.xenoorigin.xenion.ui.pixel.Surf.Card.compositeOver(Xc.Ground)
        assertTrue("${ratio(Xc.Muted, card)}", ratio(Xc.Muted, card) >= 5.5)
    }

    @Test fun secondaryTextOnGroundIsReadable() {
        assertTrue(ratio(Xc.Muted, Xc.Ground) >= 5.5)
    }

    @Test fun primaryTextOnGroundIsStrong() {
        assertTrue(ratio(Xc.Text, Xc.Ground) >= 7.0)
    }

    @Test fun noTextStyleIsSmallerThan12sp() {
        listOf(Type.Small, Type.Body, Type.Label).forEach { assertTrue("${it.fontSize}", it.fontSize.value >= 12f) }
    }

    @Test fun playIsOnlyEnabledForAnInstalledProfile() {
        assertTrue(HomeRules.playEnabled(InstallState.INSTALLED))
        assertFalse(HomeRules.playEnabled(InstallState.NOT_INSTALLED))
        assertFalse(HomeRules.playEnabled(InstallState.INSTALLING))
        assertFalse(HomeRules.playEnabled(InstallState.UNAVAILABLE))
    }

    @Test fun playHintExplainsWhyItIsDisabled() {
        assertEquals("Install a version to play", HomeRules.playLabel(InstallState.NOT_INSTALLED))
        assertEquals("Play", HomeRules.playLabel(InstallState.INSTALLED))
    }
}
