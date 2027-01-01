package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.engine.ButtonPlan.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Moving the buttons on the game's screen: lining up, sizes, and what goes back into the layout file. */
@RunWith(RobolectricTestRunner::class)
class ButtonPlanTest {
    private val w = 2400f; private val h = 1080f; private val d = 2.75f
    private fun layout() = PadLayout.parse(RuntimeEnvironment.getApplication().assets.open("default.json").bufferedReader().use { it.readText() })!!

    @Test fun aButtonLinesUpWithTheEdgeAndItsNeighbours() {
        val jump = Box(2000f, 800f, 200f, 200f)
        fun at(x: Float, y: Float) = ButtonPlan.snap(Box(x, y, 100f, 100f), listOf(jump), w, h, 30f, 20f, 15f)
        assertEquals("same left edge", 2000f, at(2009f, 400f).box.x, 0.01f)
        assertEquals("same middle", 850f, at(500f, 857f).box.y, 0.01f)
        assertEquals("beside it, a gap away", 1880f, at(1888f, 400f).box.x, 0.01f)
        assertEquals("the screen's edge space", 30f, at(38f, 400f).box.x, 0.01f)
        val free = at(700f, 300f); assertEquals(Box(700f, 300f, 100f, 100f), free.box); assertNull(free.lineX); assertNull(free.lineY)
    }

    @Test fun sizesStayInRangeAndOnTheScreen() {
        val b = Box(2300f, 980f, 100f, 50f)
        val big = ButtonPlan.scale(b, 3f, 60f, 200f, w, h)
        assertEquals(200f, big.w, 0.01f); assertEquals("keeps its shape", 100f, big.h, 0.01f); assertTrue(big.right <= w && big.bottom <= h)
        assertEquals(60f, ButtonPlan.scale(b, 0.1f, 60f, 200f, w, h).w, 0.01f)
        assertEquals(b, ButtonPlan.mirror(ButtonPlan.mirror(b, w), w))
    }

    @Test fun readsPlacesTheWayTheEngineWritesThem() {
        val v = mapOf("screen_width" to w, "width" to 100f, "preferred_scale" to 100f)
        assertEquals(w - 100f - 32 * d, ButtonPlan.read("1 * \${screen_width} - \${width} - (px(32) / 100.0 * \${preferred_scale})", v, d)!!, 0.05f)
        assertEquals(-4f, ButtonPlan.read("2 - 2 * 3", v, d)!!, 0f)
        assertNull(ButtonPlan.read("\${nobody} + 1", v, d)); assertNull(ButtonPlan.read("", v, d)); assertNull(ButtonPlan.read("1 / 0", v, d))
        listOf(0f, 40f, 1100f, 1700f, 2300f).forEach { x ->
            assertEquals(x, ButtonPlan.read(ButtonPlan.place(x, 100f, w, "screen_width", "width"), v, d)!!, 0.05f)
        }
    }

    @Test fun theFenixButtonsStartClearOfTheGamesOwn() {
        // small, usual and long phones, in dp
        listOf(740f to 360f, 800f to 360f, 915f to 412f, 870f to 400f).forEach { (dw, dh) ->
            val dock = ButtonPlan.ofDock(DockLayout.KEYS.associateWith { DockLayout.default(it) }, dw * d, dh * d, d)
            val all = layout().items(dw * d, dh * d, d, 100f).associate { it.id to it.box } + dock
            assertEquals("$dw x $dh", emptySet<String>(), ButtonPlan.clashes(all).filter { it in dock.keys }.toSet())
            dock.values.forEach { assertTrue(it.x >= 0 && it.right <= dw * d && it.bottom <= dh * d) }
        }
    }

    @Test fun movedButtonsAreKeptAndTheRestIsLeftAlone() {
        val l = layout(); val before = l.items(w, h, d, 120f)
        val jump = before.first { it.name == "Jump" }; val sneak = before.first { it.name == "Sneak" }; val more = before.first { it.name == "More" }
        val to = before.associate { it.id to it.box } + mapOf(jump.id to jump.box.copy(x = 300f, y = 200f), sneak.id to Box(1000f, 500f, 220f, 220f), more.id to more.box.copy(y = 900f))
        val text = l.json.toString()
        l.put(to, w, h, d, 120f)
        val back = PadLayout.parse(l.json.toString())!!
        val after = back.items(w, h, d, 120f).associateBy { it.id }
        to.forEach { (id, b) -> val a = after.getValue(id).box; assertEquals(b.x, a.x, 1f); assertEquals(b.y, a.y, 1f); assertEquals(b.w, a.w, 1f); assertEquals(b.h, a.h, 1f) }
        // the same button in menus went along, and one that didn't move is written as it was
        val list = back.json.getJSONArray("mControlDataList"); val named = (0 until list.length()).map { list.getJSONObject(it) }.associateBy { it.getString("name") }
        assertEquals(named.getValue("Sneak").getString("dynamicX"), named.getValue("Shift").getString("dynamicX"))
        assertTrue(text.contains(named.getValue("Attack").getString("dynamicX").let { org.json.JSONObject.quote(it) }))
        assertEquals("its buttons open upwards down there", "UP", back.json.getJSONArray("mDrawerDataList").getJSONObject(0).getString("orientation"))
        // another screen: it keeps its part of the screen
        assertNotEquals(300f, back.items(1600f, 720f, 2f, 100f).first { it.name == "Jump" }.box.x)
    }

    @Test fun everyIconHasAShape() {
        (ClientTools.TOOLS.map { it.key } + MenuPage.entries.map { it.icon } + DockLayout.KEYS.map { if (it == "waypoint") "waypoints" else if (it == "emote") "emotes" else if (it == "menu") "home" else it }).forEach { assertTrue(it, Ph.has(it)) }
        layout().items(w, h, d, 100f).forEach { assertTrue("${it.name} has an icon", it.icon != null && Ph.has(it.icon!!)) }
    }
}
