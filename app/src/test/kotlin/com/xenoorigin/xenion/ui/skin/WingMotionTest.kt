package com.xenoorigin.xenion.ui.skin

import com.xenoorigin.xenion.ui.skin.WingMotion.Mode
import com.xenoorigin.xenion.ui.skin.WingMotion.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WingMotionTest {
    private fun run(m: Move, seconds: Float, s: WingMotion.State = WingMotion.State()): WingMotion.State {
        var t = 0f
        while (t < seconds) { WingMotion.step(s, m, 1f / 60f); t += 1f / 60f }
        return s
    }

    /** Lowest and highest (sweep, lift) of the left wing over [seconds]. */
    private fun range(m: Move, seconds: Float, s: WingMotion.State = run(m, 2f)): List<Float> {
        val sw = ArrayList<Float>(); val li = ArrayList<Float>()
        var t = 0f
        while (t < seconds) { WingMotion.step(s, m, 1f / 60f); t += 1f / 60f; val (a, b) = WingMotion.pose(s, true); sw += a; li += b }
        return listOf(sw.min(), sw.max(), li.min(), li.max())
    }

    @Test fun picksWhatThePlayerIsDoing() {
        assertEquals(Mode.REST, WingMotion.mode(Move()))
        assertEquals(Mode.WALK, WingMotion.mode(Move(walkAmount = 0.6f)))
        assertEquals(Mode.SPRINT, WingMotion.mode(Move(sprinting = true, walkAmount = 1f)))
        assertEquals(Mode.SNEAK, WingMotion.mode(Move(sneaking = true, walkAmount = 1f)))
        assertEquals(Mode.SWIM, WingMotion.mode(Move(swimming = true, flying = true)))
        assertEquals(Mode.GLIDE, WingMotion.mode(Move(gliding = true, onGround = false, dy = -0.5f)))
        assertEquals(Mode.FLY_UP, WingMotion.mode(Move(flying = true, onGround = false, dy = 0.09f)))
        assertEquals(Mode.FLY_DOWN, WingMotion.mode(Move(flying = true, onGround = false, dy = -0.09f, sneaking = true)))
        assertEquals(Mode.FLY_FAST, WingMotion.mode(Move(flying = true, onGround = false, speed = 0.5f)))
        assertEquals(Mode.HOVER, WingMotion.mode(Move(flying = true, onGround = false)))
        assertEquals(Mode.FALL, WingMotion.mode(Move(onGround = false, dy = -0.5f)))
        assertEquals("a small hop isn't a fall", Mode.REST, WingMotion.mode(Move(onGround = false, dy = -0.2f)))
    }

    @Test fun flyingUpBeatsHarderThanResting() {
        val rest = range(Move(), 3f)
        val up = range(Move(flying = true, onGround = false, dy = 0.09f), 3f)
        assertTrue("rest beats a little", rest[3] - rest[2] in 8f..16f)
        assertTrue("flying up beats hard", up[3] - up[2] > 60f)
    }

    @Test fun sneakingAndSwimmingFoldTheWingsBackAndDown() {
        for (m in listOf(Move(sneaking = true), Move(swimming = true), Move(sprinting = true, walkAmount = 1f))) {
            val (sMin, _, _, lMax) = range(m, 2f)
            assertTrue("swept back", sMin > 40f)
            assertTrue("tips down", lMax < -10f)
        }
        val (sMin, sMax) = range(Move(gliding = true, onGround = false), 2f)
        assertTrue("an elytra spreads them wide", sMax < 8f && sMin > -10f)
    }

    @Test fun aJumpGivesOneFlapThatFades() {
        val s = run(Move(), 2f)
        val before = WingMotion.pose(s, true).second
        WingMotion.step(s, Move(onGround = false, dy = 0.42f), 1f / 60f)
        val after = WingMotion.pose(s, true).second
        assertTrue("tips kick up on the jump", after - before > 20f)
        run(Move(), 2f, s)
        assertTrue("and settle back", s.kick < 1f)
    }

    @Test fun aHitFlaresThem() {
        val s = run(Move(), 2f)
        val before = WingMotion.pose(s, true).first
        WingMotion.step(s, Move(hurt = true), 1f / 60f)
        assertTrue(before - WingMotion.pose(s, true).first > 15f)
    }

    @Test fun turningMakesThemTrailOneSideMore() {
        val s = WingMotion.State()
        var yaw = 0f
        repeat(60) { yaw += 4f; WingMotion.step(s, Move(yaw = yaw), 1f / 60f) }   // 240 degrees a second
        val l = WingMotion.pose(s, true).first; val r = WingMotion.pose(s, false).first
        assertTrue("the wings differ while turning", kotlin.math.abs(l - r) > 10f)
        // turning across 180/-180 isn't a huge spin
        val w = WingMotion.State()
        WingMotion.step(w, Move(yaw = 179f), 1f / 60f); WingMotion.step(w, Move(yaw = -179f), 1f / 60f)
        assertTrue(kotlin.math.abs(w.turn) < 14.01f)
    }

    @Test fun anglesStayInRange() {
        val s = WingMotion.State()
        repeat(600) { i ->
            WingMotion.step(s, Move(flying = true, onGround = i % 7 == 0, dy = 0.09f, hurt = i % 5 == 0, yaw = i * 40f), 1f / 60f)
            for (left in listOf(true, false)) {
                val (sw, li) = WingMotion.pose(s, left)
                assertTrue(sw in -10f..85f && li in -35f..45f)
            }
        }
    }

    @Test fun theLauncherPlayersMovesMoveTheWings() {
        assertEquals(Move(sneaking = true, yaw = 5f), WingMotion.launcherMove(1.0, Action.SIT, 0.0, 0f, 0f, 0.016f, 5f))
        assertTrue(WingMotion.launcherMove(0.5, Action.STRETCH, 0.0, 0f, 0f, 0.016f, 0f).flying)
        assertTrue(WingMotion.launcherMove(0.3, Action.SWORD, 0.0, 0f, 0f, 0.016f, 0f).hurt)
        val hop = WingMotion.launcherMove(0.2, Action.HOP, 0.0, 3f, 2f, 0.016f, 0f)
        assertTrue(!hop.onGround && hop.dy > 0f)
        assertEquals(1f, WingMotion.launcherMove(1.0, Action.DANCE, 0.0, 0f, 0f, 0.016f, 0f).walkAmount)
        // standing about: a short stretch every 12 seconds, otherwise resting
        assertEquals(Mode.REST, WingMotion.mode(WingMotion.launcherMove(3.0, null, null, 0f, 0f, 0.016f, 0f)))
        assertEquals(Mode.FLY_UP, WingMotion.mode(WingMotion.launcherMove(9.5, null, null, 0f, 0f, 0.016f, 0f)))
        // a finished move is standing about again
        assertEquals(Mode.REST, WingMotion.mode(WingMotion.launcherMove(20.0, Action.SIT, 0.0, 0f, 0f, 0.016f, 0f)))
    }
}
