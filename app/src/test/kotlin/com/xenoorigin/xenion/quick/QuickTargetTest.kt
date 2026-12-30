package com.xenoorigin.xenion.quick

import android.app.Application
import com.xenoorigin.xenion.ui.LauncherViewModel
import com.xenoorigin.xenion.ui.ServerModes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuickTargetTest {
    private val w = QuickTarget.World("My World")
    private val s = QuickTarget.Server("a.b:25565")

    @Test fun encodes_and_decodes() {
        for (t in listOf(w, s)) assertEquals(t, QuickTarget.decode(t.encode()))
        assertNull(QuickTarget.MainMenu.encode())
        assertEquals(QuickTarget.MainMenu, QuickTarget.decode(null))
        assertEquals(QuickTarget.MainMenu, QuickTarget.decode("junk"))
        assertEquals(QuickTarget.MainMenu, QuickTarget.decode("world:../x"))
        assertEquals(QuickTarget.MainMenu, QuickTarget.decode("server:a b"))
    }

    @Test fun gone_places_fall_back_to_main_menu() {
        val worlds = listOf(WorldEntry("My World", "Shown Name", 5, "1.21.10"))
        val servers = listOf(ServerEntry("Home", "a.b:25565"))
        assertEquals(Resolved(QuickTarget.MainMenu, null, null), QuickTargets.resolve(QuickTarget.World("Old"), worlds, servers))
        assertEquals(Resolved(QuickTarget.MainMenu, null, null), QuickTargets.resolve(QuickTarget.Server("gone.example.org"), worlds, servers))
        assertEquals(Resolved(w, "Shown Name", "1.21.10"), QuickTargets.resolve(w, worlds, servers))
        assertEquals(Resolved(s, "Home", null), QuickTargets.resolve(s, worlds, servers))
        assertEquals(Resolved(QuickTarget.MainMenu, null, null), QuickTargets.resolve(QuickTarget.MainMenu, worlds, servers))
    }

    @Test fun recent_is_newest_first_without_repeats() {
        val a = QuickTarget.World("A"); val b = QuickTarget.World("B"); val c = QuickTarget.Server("c.org"); val d = QuickTarget.World("D")
        var r = emptyList<QuickTarget>()
        for (t in listOf(a, b, a, c, d)) r = QuickTargets.pushRecent(r, t)
        assertEquals(listOf(d, c, a), r)
        assertEquals(r, QuickTargets.pushRecent(r, QuickTarget.MainMenu))
    }

    @Test fun mode_server_wins() {
        assertEquals(null to "W", QuickTargets.extras(ServerModes.AQUALIS, QuickTarget.World("W")))
        assertEquals("a.b" to null, QuickTargets.extras(ServerModes.AQUALIS, QuickTarget.Server("a.b")))
        val smp = ServerModes.AQUALIS.copy(name = "Test SMP", address = "mc.example.org")
        assertEquals("mc.example.org" to null, QuickTargets.extras(smp, QuickTarget.World("W")))
        assertEquals(null to null, QuickTargets.extras(ServerModes.AQUALIS, QuickTarget.MainMenu))
    }

    @Test fun pick_is_kept_per_version() {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = LauncherViewModel(app)
        vm.selectQuickTarget(QuickTarget.World("W"))
        assertEquals("world:W", app.getSharedPreferences("xenion", 0).getString("quick_target.1.21.11", null))
        assertEquals(QuickTarget.World("W"), LauncherViewModel(app).quickTarget)
        vm.switchTestVersions(true)
        vm.selectGame(com.xenoorigin.xenion.ui.GameVersions.ALL.first { it.id == "26.3" })
        assertEquals(QuickTarget.MainMenu, vm.quickTarget)
        vm.selectQuickTarget(QuickTarget.MainMenu)
        assertNull(app.getSharedPreferences("xenion", 0).getString("quick_target.26.3", null))
        vm.selectGame(com.xenoorigin.xenion.ui.GameVersions.DEFAULT)
        assertEquals(QuickTarget.World("W"), vm.quickTarget)
    }
}
