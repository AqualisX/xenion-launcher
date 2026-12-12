package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.DataOutputStream
import java.io.File

class PvpToolsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun pvpGroupAndMovableBlocks() {
        val pvp = ClientTools.TOOLS.filter { it.group == ClientTools.Group.PVP }.map { it.key }
        assertEquals(listOf("combo", "auto_gg", "reach", "hitbox", "wtap", "target_hud", "trajectory", "low_hp"), pvp)
        // blocks the HUD editor can move, wherever their card sits
        listOf("combo", "reach", "wtap", "target_hud", "pack_display", "music_hud").forEach { assertTrue(it, it in ClientTools.HUD_KEYS) }
        listOf("auto_gg", "hitbox", "trajectory", "low_hp", "aura").forEach { assertFalse(it, it in ClientTools.HUD_KEYS) }
        assertTrue(ClientTools.save(tmp.root, "hud.combo", ClientTools.place(0.4f, 0.3f, 1.2f)))
    }

    @Test fun riskyToolsStartOffAndSayWhy() {
        val v = ClientTools.read(tmp.root)
        listOf("trajectory", "auto_gg", "music_hud", "fight_replay").forEach { assertFalse(it, ClientTools.isOn(v, it)) }
        assertTrue(ClientTools.tool("trajectory")!!.note!!.contains("ban"))
        assertTrue(ClientTools.tool("auto_gg")!!.note!!.contains("spam"))
        assertEquals("players", v["gg_who"])
        assertEquals("gg", v["gg_text"])
    }

    @Test fun weatherChangerKeepsItsOldKey() {
        val t = ClientTools.tool("clear_weather")!!
        assertEquals("Weather changer", t.title)
        assertEquals("clear", ClientTools.read(tmp.root)["weather_mode"])
        assertTrue(ClientTools.valid("weather_mode", "thunder"))
        assertFalse(ClientTools.valid("weather_mode", "snow"))
    }

    @Test fun replayNamesAreChecked() {
        assertTrue(ReplayEncoder.validName("fight-20261212-183005.aqr"))
        assertFalse(ReplayEncoder.validName("../fight-20261212-183005.aqr"))
        assertFalse(ReplayEncoder.validName("fight-20261212-183005.aqr.part"))
        assertFalse(ReplayEncoder.validName("/sdcard/x.aqr"))
    }

    @Test fun readsAqrAndMakesI420() {
        val w = 20; val h = 16
        val f = File(tmp.root, "fight-20261212-183005.aqr")
        DataOutputStream(f.outputStream()).use { o ->
            o.writeInt(0x41515231); o.writeInt(w); o.writeInt(h); o.writeInt(10); o.writeInt(2)
            repeat(2) { o.write(ByteArray(w * h * 3) { 255.toByte() }) } // white
        }
        val clip = ReplayEncoder.read(f)!!
        assertEquals(2, clip.frames.size)
        assertEquals(10, clip.fps)
        val (ow, oh) = ReplayEncoder.outSize(448, 180)
        assertEquals(896, ow); assertEquals(352, oh)
        val (sw, sh) = 32 to 16
        val yuv = ReplayEncoder.toI420(clip.frames[0], w, h, sw, sh)
        assertEquals(sw * sh * 3 / 2, yuv.size)
        assertEquals(235, yuv[0].toInt() and 0xFF) // white is Y 235 in limited range
        assertEquals(128, yuv[sw * sh].toInt() and 0xFF) // and has no colour
        // a bad header is refused
        val bad = File(tmp.root, "bad.aqr").apply { writeBytes(ByteArray(40)) }
        assertEquals(null, ReplayEncoder.read(bad))
    }

    @Test fun beatLevelsStayInRange() {
        val l = MusicBeat.Levels()
        val quiet = ByteArray(1024)
        val loud = ByteArray(1024) { i -> if (i in 2..20) 100.toByte() else 3.toByte() }
        repeat(30) { l.next(quiet) }
        val hit = l.next(loud)
        assertEquals(9, hit.size)
        assertTrue(hit.all { it in 0..100 })
        assertTrue("bass jumps", hit[0] > 50)
        assertTrue("low band up", hit[1] > hit[8])
    }
}
