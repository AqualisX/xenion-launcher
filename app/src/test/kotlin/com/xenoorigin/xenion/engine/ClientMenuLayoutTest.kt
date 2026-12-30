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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Client menu on a narrow phone with big system text: Close must stay on screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w520dp-h300dp-land-xhdpi")
class ClientMenuLayoutTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @get:Rule val heard = com.xenoorigin.xenion.ui.SnapshotsHeard()

    @Test fun closeStaysOnScreenWithBigText() {
        val state = PanelState(statsOn = false, reduceMotion = false).apply { menuOpen = true }
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f), LocalCineStill provides true) {
                Box(Modifier.fillMaxSize()) {
                    CinemaStage(state.menuOpen, onDismiss = { state.menuOpen = false }) { cine -> ClientMenu(state, cine) }
                }
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithContentDescription("Close").assertIsDisplayed().assertWidthIsAtLeast(40.dp)
    }
}
