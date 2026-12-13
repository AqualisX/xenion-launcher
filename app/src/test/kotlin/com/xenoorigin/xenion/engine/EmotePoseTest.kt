package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.PartName
import com.xenoorigin.xenion.ui.skin.SkinModel
import com.xenoorigin.xenion.ui.skin.Vec3
import com.xenoorigin.xenion.ui.skin.partMatrix
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The 3D players in the emote bar: no arm ever goes straight up in front, and the poses read as meant. */
class EmotePoseTest {
    private val model = SkinModel.classic()
    private val phases = (0 until 24).map { it / 24f }

    /** Where the right hand ends up (the bottom middle of the right arm), in model pixels. */
    private fun hand(id: String, phase: Float, name: PartName = PartName.RIGHT_ARM): FloatArray {
        val part = model.parts.first { it.name == name }
        val x = if (name == PartName.RIGHT_ARM) -6f else 6f
        return partMatrix(Mat4(), part, EmotePose.at(id, phase).parts.getValue(name)).transform(Vec3(x, 12f, 0f))
    }

    @Test fun noArmRaisedStraightUpInFront() {
        EMOTE_LIST.map { it.first }.filter { it != "facepalm" }.forEach { id ->
            phases.forEach { t ->
                listOf(PartName.RIGHT_ARM, PartName.LEFT_ARM).forEach { arm ->
                    val h = hand(id, t, arm)
                    val salute = h[1] > 27f && h[2] > 5f && abs(h[0]) < 8f
                    assertFalse("$id $arm at $t: up=${h[1]} forward=${h[2]} side=${h[0]}", salute)
                }
            }
        }
    }

    @Test fun waveIsOutToTheSide() {
        phases.forEach { t -> val h = hand("wave", t); assertTrue("above the shoulder ${h[1]}", h[1] > 24f); assertTrue("to the side ${h[0]}", h[0] < -10f) }
    }

    @Test fun pointStaysAtShoulderHeight() {
        phases.forEach { t -> assertTrue(hand("point", t)[1] <= 24f) }
    }

    @Test fun facepalmHandIsAtTheHead() {
        val h = hand("facepalm", 0.25f)
        assertTrue("hand at head height ${h[1]}", h[1] in 24f..33f)
        assertTrue("in front of the face ${h[2]}", h[2] > 2f)
        assertTrue("near the middle ${h[0]}", abs(h[0]) < 5f)
    }
}
