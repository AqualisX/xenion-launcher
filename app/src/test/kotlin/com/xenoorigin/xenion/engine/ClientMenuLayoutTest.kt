package com.xenoorigin.xenion.engine

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The menu in the game on a narrow phone with big system text, and what its pages do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w520dp-h300dp-land-xhdpi")
class ClientMenuLayoutTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @get:Rule val heard = com.xenoorigin.xenion.ui.SnapshotsHeard()
    private val state = PanelState(statsOn = false, reduceMotion = false).apply { open = true; page = MenuPage.MODS }

    private fun show(font: Float) {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = font), LocalCineStill provides true) {
                Box(Modifier.fillMaxSize()) {
                    CinemaStage(state.open, onDismiss = { state.open = false }) { cine ->
                        FenixMenu(state, cine, onClose = { state.open = false }) { if (it == MenuPage.MODS) ModsPage(state) }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(2000)
    }

    @Test fun backToGameStaysOnScreenWithBigText() {
        show(2f)
        rule.onNodeWithContentDescription("Back to game").assertIsDisplayed().assertWidthIsAtLeast(40.dp)
        rule.onNodeWithContentDescription("Back to game").performClick()
        assertEquals(false, state.open)
    }

    @Test fun aModsSwitchTurnsItOnAndItsNameOpensItsSettings() {
        show(1f)
        rule.onNodeWithText("FPS").performClick()
        rule.mainClock.advanceTimeBy(1000)
        assertEquals("fps", state.tool)
        rule.onNodeWithContentDescription("Favourite FPS").performClick()
        assertEquals(setOf("fps"), state.favorites)
        rule.onNodeWithContentDescription("Back to the mod list").performClick()
        assertEquals(null, state.tool)
        rule.onNodeWithText("Buttons").performClick()
        assertEquals(MenuPage.BUTTONS, state.page)
    }
}
