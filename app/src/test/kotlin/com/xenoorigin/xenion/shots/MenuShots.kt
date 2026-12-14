package com.xenoorigin.xenion.shots

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.xenoorigin.xenion.engine.CinemaStage
import com.xenoorigin.xenion.engine.ClientMenu
import com.xenoorigin.xenion.engine.EmoteBar
import com.xenoorigin.xenion.engine.GameMenu
import com.xenoorigin.xenion.engine.PanelState
import com.xenoorigin.xenion.engine.ToolSettings
import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Pictures of the in-game menus over a stand-in game scene (see [ScreenShots] for how to run). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class MenuShots {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = System.getenv("AQUALIS_SHOTS")

    private fun save(name: String) {
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            File(out).mkdirs()
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun menus() {
        assumeTrue(out != null)
        val state = PanelState(statsOn = false, reduceMotion = false)
        listOf("fps", "keystrokes", "coords", "zoom", "freelook").forEach { state.values[it] = "1" }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7EC8F2), Color(0xFF5E9E4A), Color(0xFF3F6B2E))))) {
                CinemaStage(state.open, onDismiss = { state.open = false }) { cine ->
                    GameMenu(state, cine, onClose = { state.open = false }) { tab -> BasicText("$tab section") }
                }
                CinemaStage(state.menuOpen, onDismiss = { state.menuOpen = false }) { cine -> ClientMenu(state, cine) }
                // the clip player needs a real GPU, so the picture shows its still and play button (the reduce-motion look)
                state.settingsFor?.let { androidx.compose.runtime.CompositionLocalProvider(com.xenoorigin.xenion.engine.LocalCineStill provides true) { ToolSettings(state, it) } }
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.runOnUiThread { state.open = true }
        rule.mainClock.advanceTimeBy(140); save("game_menu_opening")
        rule.mainClock.advanceTimeBy(2000); save("game_menu")
        rule.runOnUiThread { state.tab = "Controls" }
        rule.mainClock.advanceTimeBy(2000); save("game_menu_controls")
        rule.runOnUiThread { state.open = false; state.menuOpen = true }
        rule.mainClock.advanceTimeBy(260); save("client_mods_opening")
        rule.mainClock.advanceTimeBy(2500); save("client_mods")
        // two favourites, then the favourites filter (heart in the top right corner of the panel)
        rule.runOnUiThread { state.favorites = setOf("fps", "zoom") }
        rule.mainClock.advanceTimeBy(600); save("client_mods_hearts")
        rule.onNodeWithTag("fav_filter").performClick()
        rule.mainClock.advanceTimeBy(1500); save("client_mods_favs")
        rule.runOnUiThread { state.menuOpen = false; state.settingsFor = "shulker_preview" }
        rule.mainClock.advanceTimeBy(1500); save("mod_detail")
    }

    @Test fun bootCurtain() {
        assumeTrue(out != null)
        var stage by androidx.compose.runtime.mutableIntStateOf(1)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.engine.BootCurtain(stage, still = false) }
        rule.mainClock.advanceTimeBy(2000); save("boot_curtain")
        rule.runOnUiThread { stage = com.xenoorigin.xenion.engine.BootStages.DONE }
        rule.mainClock.advanceTimeBy(1000)
        // gone: nothing is drawn over the game any more
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Minecraft is starting")).fetchSemanticsNodes().let { org.junit.Assert.assertEquals(0, it.size) }
    }

    @Test fun emoteBar() {
        assumeTrue(out != null)
        var played = ""
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7EC8F2), Color(0xFF5E9E4A), Color(0xFF3F6B2E))))) {
                EmoteBar(close = {}, play = { played = it })
            }
        }
        rule.mainClock.advanceTimeBy(90); save("emote_bar_opening")
        rule.mainClock.advanceTimeBy(1500); save("emote_bar")
        // put a finger on slot 1 (Wave), slide along to slot 2 (Dance) and hold
        rule.onNodeWithTag("emote_bar").performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width * 0.05f, centerY)); moveTo(androidx.compose.ui.geometry.Offset(width * 0.11f, centerY))
            moveTo(androidx.compose.ui.geometry.Offset(width * 0.17f, centerY))
        }
        rule.mainClock.advanceTimeBy(600); save("emote_bar_slide")
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeBy(100)
        org.junit.Assert.assertEquals("dance", played)
    }
}
