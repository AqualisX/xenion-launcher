package com.xenoorigin.xenion.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.engine.GlovesGate
import com.xenoorigin.xenion.engine.WingsGate
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.Sky
import com.xenoorigin.xenion.ui.world.WorldArt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What keeps the app from stopping for a moment: pictures read ahead, long pages made a piece at a time, tabs that slide without being made again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class SmoothTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule(order = 0) val heard = SnapshotsHeard()
    @get:Rule(order = 1) val rule = createComposeRule()

    @Test fun picturesAreReadOffTheMainThreadAndKept() = runBlocking {
        Art.forget()
        val c = RuntimeEnvironment.getApplication()
        assertNull("nothing is read where it is only asked for", Art.ready(R.drawable.planet_green))
        val p = Art.read(c, R.drawable.planet_green)
        assertNotNull(p)
        assertTrue("read on ${Art.lastReadOn}", Art.lastReadOn != Thread.currentThread())
        assertSame(p, Art.ready(R.drawable.planet_green))
        assertSame(p, Art.read(c, R.drawable.planet_green))
    }

    /** Every picture a page can open with is read ahead, so none pops in later. */
    @Test fun allPagePicturesAreReadAhead() {
        val pages = Island.entries.flatMap { i -> Sky.entries.map { WorldArt.of(i, it, dark = true) } } + com.xenoorigin.xenion.ui.world.PlanetKind.entries.map { WorldArt.of(it) } +
            LookCode.READY.map { lookArt(it.name) } + listOfNotNull(itemArt(WingsGate.ITEM), itemArt(GlovesGate.ITEM)) + CapeArt.PRESETS.map { it.art }
        assertEquals(emptySet<Int>(), pages.toSet() - Art.PAGES.toSet())
    }

    @Test fun aLongPageIsMadeOnePieceAFrame() {
        val made = mutableListOf<Int>()
        rule.mainClock.autoAdvance = false
        rule.setContent { val upTo = inSteps(5); Column { for (i in 0 until upTo) Box(Modifier.size(4.dp)) { SideEffect { if (i !in made) made += i } } } }
        val each = mutableListOf(made.size)
        repeat(8) { rule.mainClock.advanceTimeByFrame(); each += made.size }
        assertEquals("all of it is there in the end", 5, made.size)
        assertTrue("one more at most each frame: $each", each.zipWithNext { a, b -> b - a }.all { it <= 1 } && each.first() <= 1)
    }

    /** Pressing makes a button dip; it still does what it does, once. */
    @Test fun aPressedThingStillWorks() {
        var pressed = 0
        rule.setContent { Box(Modifier.testTag("it").size(40.dp).pressable { pressed++ }) }
        rule.onNodeWithTag("it").performClick()
        rule.runOnIdle { assertEquals(1, pressed) }
    }

    /** The light under the open tab slides over many frames; that must not make the tabs again in each of them. */
    @OptIn(androidx.compose.runtime.InternalComposeTracingApi::class)
    @Test fun theTabsAreNotMadeAgainWhileTheLightSlides() {
        val vm = apps.start()
        vm.settings.set(Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(9_000)
        var strips = 0; var icons = 0; var on = true
        androidx.compose.runtime.Composer.setTracer(object : androidx.compose.runtime.CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { if (".ui.TabStrip (" in info) strips++; if (".ui.TabButton (" in info) icons++ }
            override fun traceEventEnd() {}
            override fun isTraceInProgress() = on
        })
        try {
            rule.runOnUiThread { vm.tab = Tab.NEWS }
            repeat(60) { rule.mainClock.advanceTimeByFrame(); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        } finally { on = false }
        assertTrue("the strip was made $strips times", strips <= 2)
        assertTrue("its buttons were made $icons times", icons in 2..9)
    }
}
