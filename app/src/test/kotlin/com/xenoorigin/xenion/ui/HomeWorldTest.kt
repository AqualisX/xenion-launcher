package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.skin.Action
import com.xenoorigin.xenion.ui.skin.PartName
import com.xenoorigin.xenion.ui.skin.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HomeWorldTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun playTimeAddsUpAndRemembersTheVersion() {
        val f = PlayStats.file(tmp.root)
        assertEquals(PlayStats(), PlayStats.read(f))
        PlayStats.addTick(f, 0, 1_000, "1.21.11-fabric")
        PlayStats.addTick(f, 20, 21_000, null)
        PlayStats.addTick(f, 20, 41_000, null)
        val s = PlayStats.read(f)
        assertEquals(40, s.totalSeconds)
        assertEquals(41_000, s.lastPlayedMs)
        assertEquals("1.21.11-fabric", s.lastVersion)
    }

    @Test fun brokenStatsFileReadsAsEmpty() {
        assertEquals(PlayStats(), PlayStats.parse("garbage\ntotal=abc"))
    }

    @Test fun durationsAndAgoReadNaturally() {
        assertEquals("0m", PlayStats.formatDuration(30))
        assertEquals("35m", PlayStats.formatDuration(35 * 60))
        assertEquals("14h 20m", PlayStats.formatDuration(14 * 3600 + 20 * 60))
        assertEquals("Never", PlayStats.formatAgo(0, 5_000))
        assertEquals("Just now", PlayStats.formatAgo(1_000, 61_000))
        assertEquals("2h ago", PlayStats.formatAgo(0 + 1, 2 * 3600_000L + 1))
        assertEquals("3d ago", PlayStats.formatAgo(1, 3 * 86_400_000L + 1))
    }

    @Test fun skyFollowsTheClock() {
        assertEquals(SkyTime.DAY, skyTimeFor(12))
        assertEquals(SkyTime.DUSK, skyTimeFor(18))
        assertEquals(SkyTime.DUSK, skyTimeFor(6))
        assertEquals(SkyTime.NIGHT, skyTimeFor(23))
        assertEquals(SkyTime.NIGHT, skyTimeFor(2))
    }

    @Test fun skyIsSolidStepsWithoutPurple() {
        // spec: ห้ามไล่สีน้ำเงิน→ม่วง; ท้องฟ้าเป็นแถบสีทึบ 10 ขั้น ไม่มีสีที่แดง+น้ำเงินสูงกว่าเขียวมากๆ
        SkyTime.values().forEach { t ->
            val sky = ScenePalette.of(t).sky
            assertEquals(10, sky.size)
            sky.forEach { c -> assertTrue("$t $c", !(c.red > c.green + 0.12f && c.blue > c.green + 0.12f)) }
        }
    }

    @Test fun stevePlaysEachIdleActionAndSettlesBack() {
        val look = Pose.at(10.0 + 0.8, Action.LOOK, 10.0).getValue(PartName.HEAD).y
        assertTrue("look=$look", look > 20f)
        assertTrue(Pose.lift(10.3, Action.HOP, 10.0) > 2f)
        assertEquals(0f, Pose.lift(10.0 + Action.HOP.seconds + 0.1, Action.HOP, 10.0))
        val after = Pose.at(10.0 + Action.LOOK.seconds + 0.5, Action.LOOK, 10.0, reduced = true).getValue(PartName.HEAD).y
        assertEquals(0f, after)
    }

    @Test fun idleMotionIsClearlyVisible() {
        // แขนต้องแกว่งให้เห็นได้ ไม่ใช่นิ่งสนิท
        val zs = (0 until 40).map { Pose.at(it * 0.1, null, null).getValue(PartName.LEFT_ARM).z }
        assertTrue((zs.max() - zs.min()) > 3f)
    }
}
