package com.xenoorigin.xenion.ui

import android.app.Application
import com.xenoorigin.xenion.ui.world.PlanetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Picking, making and removing games, on a phone that has 1.21.11 with Fabric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GamesFlowTest {
    private lateinit var vm: LauncherViewModel
    private val a = GameVersions.ALL.first { it.id == "1.21.11" }
    private val fabricA = "fabric-loader-0.20.1-1.21.11"

    @Before fun phone() {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        File(app.filesDir, "games.json").delete()
        LauncherViewModel(app).gameDir.let { it.deleteRecursively(); FakeGame.install(it, a) }
        vm = LauncherViewModel(app)
    }

    private fun settle(done: () -> Boolean) { repeat(200) { ShadowLooper.idleMainLooper(); if (done()) return; Thread.sleep(10) }; throw AssertionError("never finished: ${vm.notice}") }

    @Test fun someoneUpdatingFindsTheirGame() {
        assertEquals("fenix:1.21.11", vm.game.id); assertTrue(vm.game.ready)
        assertEquals(fabricA, vm.selected.versionId); assertEquals(InstallState.INSTALLED, vm.selected.state)
    }

    @Test fun vanillaPlaysWithoutFabricAndIsRemembered() {
        vm.makeGame(a, GameKind.VANILLA, "Plain", "", listOf("Survival"), PlanetKind.FROST)
        assertEquals("Plain", vm.game.name); assertEquals(PlanetKind.FROST, vm.game.planet)
        assertEquals("1.21.11", vm.selected.versionId); assertEquals("1.21.11", vm.selectedVersion)
        val later = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        assertEquals("vanilla:1.21.11", later.game.id); assertEquals("1.21.11", later.selected.versionId)
        assertEquals("the version Play starts", "1.21.11", later.selectedVersion)
        later.showGame(later.games.first { it.kind == GameKind.FENIX })
        assertEquals(fabricA, later.selected.versionId); assertEquals(fabricA, later.selectedVersion)
    }

    @Test fun aSecondFenixGameHasItsOwnMods() {
        File(vm.dataDir, "mods").mkdirs(); File(vm.dataDir, "mods/sodium.jar").writeText("x")
        vm.makeGame(a, GameKind.FENIX, "Sky fights", "Duels only", listOf("PvP"), PlanetKind.EMBER)
        settle { vm.games.size == vm.games.count { it.ready } + 1 && vm.game.name == "Sky fights" }
        val g = vm.game
        assertEquals("1.21.11+Sky_fights", g.set); assertEquals(GameKind.FENIX, g.kind); assertNull(vm.newGame)
        assertEquals(g.set, ModSets.activeKey(vm.dataDir, "1.21.11"))
        assertEquals("no mods in it yet", 0, Mods.list(Mods.dir(vm.dataDir, "1.21.11")).size)
        // and the first game still has its own
        vm.showGame(vm.games.first { it.id == "fenix:1.21.11" })
        assertEquals("1.21.11", ModSets.activeKey(vm.dataDir, "1.21.11"))
        assertEquals(1, Mods.list(Mods.dir(vm.dataDir, "1.21.11")).size)
        assertTrue(vm.canRemove(g)); assertFalse(vm.canRemove(vm.game))
        vm.removeGame(g)
        settle { vm.games.none { it.id == g.id } }
        assertEquals("fenix:1.21.11", vm.game.id)
        assertTrue("the first game's mods are untouched", File(vm.dataDir, "mods/sodium.jar").isFile)
    }

    @Test fun lookingAtAGameThatIsNotDownloadedDoesNotPickIt() {
        val other = vm.games.first { !it.ready }
        vm.showGame(other)
        assertEquals(other.id, vm.shownGame.id); assertEquals("fenix:1.21.11", vm.game.id)
    }

    @Test fun aDownloadedVersionGoesStraightToWhatItShouldBe() {
        vm.addGame(a)
        assertEquals(NewGame(NewGame.Step.KIND, a), vm.newGame)
        vm.leaveNewGame(); assertNull(vm.newGame)
    }

    @Test fun modsOfAModpackPickedOnTheModsPageMovePlayToo() {
        Packs.putModpack(vm.dataDir, Packs.Modpack("1.21.11+fast", "Fast pack", null, "AbCd"))
        vm.packs.useSet("1.21.11+fast")
        settle { vm.game.name == "Fast pack" }
        assertEquals(GameKind.PACK, vm.game.kind); assertEquals(vm.game.id, vm.shownGame.id)
    }
}
