package com.xenoorigin.xenion.ui

import android.graphics.RenderNode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class GlassTest {
    @get:Rule(order = 0) val heard = SnapshotsHeard()
    @get:Rule(order = 1) val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()

    /** The way the phone draws: only what changed is drawn again. */
    private fun frame() = rule.runOnUiThread {
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        val v = rule.activity.window.decorView; val n = RenderNode("frame").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(n.beginRecording()); n.endRecording()
    }

    /** The world behind has a new picture 30 to 60 times a second: the page on the glass must not be drawn again each time. */
    @Test fun aNewPictureOfTheWorldDrawsNothingOnThePageAgain() {
        glassBends = false
        Xc.glass = GlassKind.LIQUID
        val glass = GlassBackdrop()
        var world by mutableIntStateOf(0)
        var worldDrawn = 0; var pageDrawn = 0
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().graphicsLayer { }.glassBackdrop(glass).drawBehind { world.let { }; worldDrawn++ })
                Box(Modifier.size(80.dp).glass(glass).drawBehind { pageDrawn++ })
            }
        }
        rule.waitForIdle(); frame(); frame()
        val w = worldDrawn; val p = pageDrawn
        assertTrue("the page was drawn at all", p > 0)
        repeat(5) { rule.runOnUiThread { world++ }; frame() }
        assertEquals("the world was drawn each time", w + 5, worldDrawn)
        assertEquals("the page stayed as it was", p, pageDrawn)
    }

    /** Sharp glass keeps every pixel of the world; the softer it is, the smaller the copy it is blurred from. */
    @Test fun theSofterTheGlassTheSmallerTheCopy() {
        assertEquals(listOf(1, 1, 2, 2, 4, 4), listOf(0f, 7f, 8f, 19f, 20f, 100f).map(Softness::smaller))
    }
}
