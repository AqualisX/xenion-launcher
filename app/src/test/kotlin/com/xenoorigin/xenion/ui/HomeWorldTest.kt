package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.skin.Action
import com.xenoorigin.xenion.ui.skin.PartName
import com.xenoorigin.xenion.ui.skin.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWorldTest {
    @Test fun stevePlaysEachIdleActionAndSettlesBack() {
        val look = Pose.at(10.0 + 0.8, Action.LOOK, 10.0).getValue(PartName.HEAD).y
        assertTrue("look=$look", look > 20f)
        assertTrue(Pose.lift(10.3, Action.HOP, 10.0) > 2f)
        assertEquals(0f, Pose.lift(10.0 + Action.HOP.seconds + 0.1, Action.HOP, 10.0))
        val after = Pose.at(10.0 + Action.LOOK.seconds + 0.5, Action.LOOK, 10.0, reduced = true).getValue(PartName.HEAD).y
        assertEquals(0f, after)
    }

    @Test fun idleMotionIsClearlyVisible() {
        // a stand that breathes swings its arms visibly (the main stand is held still on purpose)
        val zs = (0 until 40).map { Pose.at(it * 0.1, null, null, stand = Pose.STAND_2).getValue(PartName.LEFT_ARM).z }
        assertTrue((zs.max() - zs.min()) > 1.5f)
    }
}
