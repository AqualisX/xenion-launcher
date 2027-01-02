package com.xenoorigin.xenion.engine

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dragging buttons on the game's screen: Done keeps what was moved, Cancel keeps nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land-xhdpi")
class ButtonEditorTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val heard = com.xenoorigin.xenion.ui.SnapshotsHeard()
    private val w = 1600f; private val h = 720f
    private val state = PanelState(statsOn = false, reduceMotion = true).apply { buttonsEdit = true }
    private var saved: PadLayout? = null
    private var dock: Map<String, DockLayout.Slot>? = null
    private fun layout() = PadLayout.parse(org.robolectric.RuntimeEnvironment.getApplication().assets.open("default.json").bufferedReader().use { it.readText() })!!

    private fun show() {
        state.saveDock = { dock = it }
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                if (state.buttonsEdit) ButtonEditor(state, object : PadHost {
                    override val scale = 100f
                    override fun current() = layout()
                    override fun fresh() = layout()
                    override fun save(layout: PadLayout) { saved = layout }
                })
            }
        }
        rule.waitForIdle()
    }
    private fun drag(name: String, by: Offset) = rule.onNodeWithContentDescription("$name button. Drag to move.").performTouchInput { down(center); repeat(10) { moveBy(by / 10f) }; up() }
    private fun box(l: PadLayout, name: String) = l.items(w, h, 2f, 100f).first { it.name == name }.box

    @Test fun doneKeepsWhatYouMoved() {
        show()
        drag("Jump", Offset(-500f, -300f)); drag("Fenix menu", Offset(-300f, 200f))
        rule.onNodeWithText("Done").performClick(); rule.waitForIdle()
        val was = box(layout(), "Jump"); val now = box(saved!!, "Jump")
        assertTrue("moved left and up: $was to $now", now.x < was.x - 400 && now.y < was.y - 200)
        assertEquals(box(layout(), "Attack"), box(saved!!, "Attack"))
        assertTrue(dock!!.getValue("menu").x < DockLayout.default("menu").x - 0.1f)
        assertFalse(state.buttonsEdit)
    }

    @Test fun undoAndCancelKeepNothing() {
        show()
        drag("Jump", Offset(-500f, -300f))
        rule.onNodeWithText("Undo").performClick()
        rule.onNodeWithText("Done").performClick(); rule.waitForIdle()
        assertEquals(box(layout(), "Jump"), box(saved!!, "Jump"))
        saved = null; rule.runOnUiThread { state.buttonsEdit = true }; rule.waitForIdle()
        drag("Jump", Offset(-500f, -300f))
        rule.onNodeWithText("Cancel").performClick(); rule.waitForIdle()
        assertNull(saved); assertFalse(state.buttonsEdit)
    }

    private fun named(l: PadLayout, name: String) = l.items(w, h, 2f, 100f).filter { it.name == name }

    @Test fun addsAButtonThatDoesWhatYouPicked() {
        show()
        rule.onNodeWithText("Add a button").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Hotbar").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Slot 3").performClick(); rule.waitForIdle()
        drag("Slot 3", Offset(60f, 0f))
        rule.onNodeWithText("Done").performClick(); rule.waitForIdle()
        val l = PadLayout.parse(saved!!.json.toString())!!
        val it = named(l, "Slot 3").single()
        assertEquals(listOf(51), l.action(it.id)!!.keys)
        assertFalse("lies on nothing", l.items(w, h, 2f, 100f).any { o -> o.id != it.id && o.box.hits(it.box) })
        assertEquals("all the others are still there", layout().items(w, h, 2f, 100f).map { o -> o.name to o.box }, l.items(w, h, 2f, 100f).filter { o -> o.id != it.id }.map { o -> o.name to o.box })
        assertFalse(state.buttonsEdit); assertFalse(state.buttonsAdd)
    }

    @Test fun changesAndRemoves() {
        show()
        rule.onNodeWithContentDescription("Drop button. Drag to move.").performClick()
        rule.onNodeWithText("Remove").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Chat button. Drag to move.").performClick()
        rule.onNodeWithText("Change").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Any key").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Ctrl key").performClick(); rule.onNodeWithContentDescription("B key").performClick()
        rule.onNodeWithText("Use").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Stays pressed").performClick()
        rule.onNodeWithText("Done").performClick(); rule.waitForIdle()
        val l = PadLayout.parse(saved!!.json.toString())!!
        assertTrue(named(l, "Drop").isEmpty()); assertTrue(named(l, "Chat").isEmpty())
        val now = named(l, "Ctrl+B").single()
        assertEquals(listOf(341, 66), l.action(now.id)!!.keys); assertTrue(l.action(now.id)!!.hold)
        assertEquals(box(layout(), "Chat"), now.box)
    }

    @Test fun undoBringsARemovedButtonBack() {
        show()
        rule.onNodeWithContentDescription("Jump button. Drag to move.").performClick()
        rule.onNodeWithText("Remove").performClick(); rule.onNodeWithText("Undo").performClick()
        rule.onNodeWithText("Done").performClick(); rule.waitForIdle()
        assertEquals(box(layout(), "Jump"), box(PadLayout.parse(saved!!.json.toString())!!, "Jump"))
    }

    @Test fun theStickAndTheFenixButtonsCantBeRemoved() {
        show()
        rule.onNodeWithContentDescription("Move button. Drag to move.").performClick(); rule.onNodeWithText("Remove").assertDoesNotExist()
        rule.onNodeWithContentDescription("Fenix menu button. Drag to move.").performClick(); rule.onNodeWithText("Remove").assertDoesNotExist()
    }

    @Test fun startsWithTheListWhenAskedTo() {
        state.buttonsAdd = true; show()
        rule.onNodeWithText("What should it do?").assertExists()
        rule.onNodeWithContentDescription("Close").performClick(); rule.waitForIdle()
        rule.onNodeWithText("What should it do?").assertDoesNotExist(); assertTrue(state.buttonsEdit)
    }
}
