package com.xenoorigin.xenion.engine

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** If the game never gets going (an error dialog, a stuck start), the player can still get past the boot screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class BootCurtainTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun hideAppearsAfterAWhileAndLetsThePlayerOut() {
        var hidden = false
        rule.mainClock.autoAdvance = false
        rule.setContent { BootCurtain(1, still = true, onHide = { hidden = true }) }
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(0, rule.onAllNodesWithText("Hide").fetchSemanticsNodes().size)
        rule.mainClock.advanceTimeBy(20_000)
        rule.onNodeWithText("Hide").performClick()
        assertTrue(hidden)
    }
}
