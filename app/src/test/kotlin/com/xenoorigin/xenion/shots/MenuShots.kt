package com.xenoorigin.xenion.shots

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.xenoorigin.xenion.engine.CinemaStage
import com.xenoorigin.xenion.engine.EmoteBar
import com.xenoorigin.xenion.engine.FenixMenu
import com.xenoorigin.xenion.engine.MenuPage
import com.xenoorigin.xenion.engine.ModsPage
import com.xenoorigin.xenion.engine.Quick
import com.xenoorigin.xenion.engine.QuickTiles
import com.xenoorigin.xenion.engine.PanelState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.ui.glassPanel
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
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(200); rule.waitForIdle()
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
        val state = PanelState(statsOn = false, reduceMotion = true).apply { clientOn = true }
        listOf("fps", "keystrokes", "coords", "zoom", "freelook", "waypoints", "emotes").forEach { state.values[it] = "1" }
        state.favorites = setOf("fps")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(com.xenoorigin.xenion.engine.LocalCineStill provides true) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7EC8F2), Color(0xFF5E9E4A), Color(0xFF3F6B2E))))) {
                    CinemaStage(state.open, onDismiss = { state.open = false }) { cine ->
                        FenixMenu(state, cine, onClose = { state.open = false }) { p ->
                            when (p) {
                                MenuPage.QUICK -> QuickTiles("60 FPS · RAM 3.1 / 7.6 GB · 34.2 °C · 78%", listOf("Screenshot" to "camera", "Chat" to "chat", "Keyboard" to "keystrokes", "Emotes" to "emotes", "Waypoints" to "waypoints",
                                    "Add a button" to "plus", "Move buttons" to "move", "Move HUD" to "hitbox", "Hide HUD" to "hide_scoreboard", "Mouse pointer" to "pointer", "Debug screen" to "debug", "Game log" to "log").map { Quick(it.first, it.second) {} }) {}
                                MenuPage.MODS -> ModsPage(state)
                                MenuPage.BUTTONS -> com.xenoorigin.xenion.engine.Page {
                                    com.xenoorigin.xenion.engine.BigRow("plus", "Add a button", "Jump, a hotbar slot, a mod's key or any other: pick it, then put it where you like.", lit = true) {}
                                    com.xenoorigin.xenion.engine.BigRow("move", "Move, change or remove buttons", "Drag them to where your thumbs are. Tap one to change what it does.") {}
                                    com.xenoorigin.xenion.engine.Section("view", "Looking around") { com.xenoorigin.xenion.engine.SliderRow("Look speed", "How fast the view turns when you drag", 100, 25, 300, 5, "%") {}; com.xenoorigin.xenion.engine.SwitchRow("Turn with the phone", "Tilt the phone to aim (gyro)", true) {} }
                                }
                                else -> com.xenoorigin.xenion.engine.Page { com.xenoorigin.xenion.engine.Presets(com.xenoorigin.xenion.engine.Preset.BALANCED) {}; com.xenoorigin.xenion.engine.Section("screen", "Picture") { com.xenoorigin.xenion.engine.SliderRow("Sharpness", "Lower runs faster and cooler. You see it right away.", 75, 25, 100, 5, "%") {} } }
                            }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.runOnUiThread { state.open = true }
        MenuPage.entries.forEach { p -> rule.runOnUiThread { state.page = p }; rule.mainClock.advanceTimeBy(1500); save("menu_${p.name.lowercase()}") }
        rule.runOnUiThread { state.page = MenuPage.MODS; state.tool = "crosshair" }
        rule.mainClock.advanceTimeBy(1500); save("menu_mod")
        rule.runOnUiThread { state.values["boost"] = "1"; state.tool = "boost" }
        rule.mainClock.advanceTimeBy(1500); save("menu_boost")
    }

    @Test fun waypoints() {
        assumeTrue(out != null)
        val state = PanelState(statsOn = false, reduceMotion = true).apply { clientOn = true }
        state.values["waypoints"] = "1"
        val r = com.xenoorigin.xenion.engine.WaypointLink.parse("wps My+World minecraft:overworld -24 111 -27 -20\n" +
            "1 Home -28 111 -20 3aa8ff 1 0 minecraft:overworld 9 home\n2 Loot -12 111 -60 facc15 1 0 minecraft:overworld 35 chest\n3 Village -10 112 90 4ade80 1 0 minecraft:overworld 118 castle\n" +
            "4 Farm 160 100 30 f472b6 0 0 minecraft:overworld 193 farm\n5 Death -420 30 -300 ff5555 1 1 minecraft:overworld 486 death\n6 Fortress 40 70 12 a78bfa 1 0 minecraft:the_nether -1 battle")
        var shown by androidx.compose.runtime.mutableStateOf(r)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7EC8F2), Color(0xFF5E9E4A), Color(0xFF3F6B2E))))) { com.xenoorigin.xenion.engine.WaypointPanel(state, shown) }
        }
        save("waypoints")
        shown = com.xenoorigin.xenion.engine.WaypointLink.parse("wps My+World minecraft:overworld -24 111 -27 -20"); save("waypoints_empty")
    }

    @Test fun waypointForm() {
        assumeTrue(out != null)
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFF3F6B2E)), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.foundation.layout.Column(Modifier.width(420.dp).glassPanel(22.dp, 0.96f).padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    com.xenoorigin.xenion.engine.WaypointForm("Home", {}, "home", {}, 0x3AA8FF, {}, "-28  111  -20  ·  Overworld")
                }
            }
        }
        save("waypoint_form")
    }

    @Test fun buttonEditor() {
        assumeTrue(out != null)
        val state = PanelState(statsOn = false, reduceMotion = true).apply { clientOn = true; buttonsEdit = true }
        listOf("zoom", "freelook", "waypoints", "emotes").forEach { state.values[it] = "1" }
        fun layout() = com.xenoorigin.xenion.engine.PadLayout.parse(rule.activity.assets.open("default.json").bufferedReader().readText())
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF7EC8F2), Color(0xFF5E9E4A), Color(0xFF3F6B2E))))) {
                com.xenoorigin.xenion.engine.ButtonEditor(state, object : com.xenoorigin.xenion.engine.PadHost {
                    override val scale = 100f
                    override fun current() = layout(); override fun fresh() = layout(); override fun save(layout: com.xenoorigin.xenion.engine.PadLayout) {}
                })
            }
        }
        rule.mainClock.advanceTimeBy(800); save("button_editor")
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Jump button. Drag to move.")).performClick()
        rule.mainClock.advanceTimeBy(500); save("button_editor_picked")
        rule.onNode(androidx.compose.ui.test.hasText("Change")).performClick(); rule.mainClock.advanceTimeBy(1500); save("button_picker")
        rule.onNode(androidx.compose.ui.test.hasText("Any key")).performClick(); rule.mainClock.advanceTimeBy(1500); save("button_picker_keys")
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
                // AQUALIS_GAME = a picture of the game, to see what the row covers
                System.getenv("AQUALIS_GAME")?.let { g -> androidx.compose.foundation.Image(androidx.compose.runtime.remember { android.graphics.BitmapFactory.decodeFile(g).asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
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
