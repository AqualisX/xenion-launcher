package com.xenoorigin.xenion.ui

import android.app.Application
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Installing, switching and removing from the Mods page; Modrinth is played by the test, nothing goes online. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HallsFlowTest {
    @get:Rule(order = -1) val apps = TestApps()
    private lateinit var vm: LauncherViewModel
    private val app get() = RuntimeEnvironment.getApplication() as Application
    private val a = GameVersions.ALL.first { it.id == "1.21.11" }
    private val b = GameVersions.ALL.first { it.id == "26.3" }
    private val sodium = Piece.of(ModHit("SOD", "sodium", "Sodium", "me", "Fast", 5))
    private val asked = mutableListOf<String>()

    /** Every project has one version, "<project>.<ext>", for every game. */
    private inner class FakeStore : Store {
        override fun get(url: String): String {
            asked += java.net.URLDecoder.decode(url, "UTF-8")
            if (!url.contains("/project/")) return if (url.contains("/projects?")) "[]" else """{"total_hits":0,"hits":[]}"""
            val p = url.substringAfter("/project/").substringBefore("/")
            val ext = when { url.contains("iris%22%5D") || url.contains("%22minecraft%22") -> "zip"; else -> "jar" }
            return """[{"id":"v","project_id":"$p","version_number":"1","version_type":"release","dependencies":[],
                "files":[{"url":"https://cdn.modrinth.com/data/$p/$p.$ext","filename":"$p.$ext","primary":true,"size":3,"hashes":{"sha512":"${"a".repeat(128)}"}}]}]"""
        }
        override fun download(d: ModDownload, dir: File, ext: String) = File(dir.apply { mkdirs() }, "${d.filename}.part").apply { writeText("x") }
    }

    private fun phone(vararg games: GameVersion) {
        apps.stop()
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        File(app.filesDir, "games.json").delete()
        val dir = apps.start().gameDir
        for (v in GameVersions.ALL) GameVersions.dataDir(dir.parentFile!!, v).deleteRecursively()
        dir.deleteRecursively()
        for (g in games) FakeGame.install(dir, g)
        vm = apps.start().also { it.store = FakeStore() }
    }

    private fun settle(done: () -> Boolean) { repeat(300) { ShadowLooper.idleMainLooper(); if (done()) return; Thread.sleep(10) }; throw AssertionError("never finished: ${vm.working} ${vm.workStatus} ${vm.notice}") }
    private fun own(h: Hall): List<Piece> { runBlocking { vm.readOwn(h, check = false) }; return vm.room.own(h)!! }

    @Before fun two() = phone(a, b)

    @Test fun withTwoGamesItAsksWhichOne() {
        vm.install(sodium)
        assertEquals(Showroom.Step.GAMES, vm.room.step); assertNull("nothing starts before the answer", vm.working)
        assertEquals(listOf("1.21.11", "26.3"), vm.targets(Hall.MODS).map { it.version.id }.sorted())
        val to = vm.targets(Hall.MODS).first { it.version == b }
        vm.install(sodium, to)
        assertEquals("SOD", vm.workedOn); assertEquals(Showroom.Step.LIST, vm.room.step)
        settle { vm.working == null }
        assertTrue(File(Mods.dir(vm.dataDir, "26.3"), "SOD.jar").isFile)
        assertEquals("26.3", vm.game.version.id); assertEquals(1, vm.room.cheers)
        assertTrue(asked.any { "game_versions=[\"26.3\"]" in it } && asked.none { "game_versions=[\"1.21.11\"]" in it })
        assertTrue(own(Hall.MODS).any { it.title == "Sodium" && it.own!!.on }); assertTrue(vm.room.has(Hall.MODS, "SOD"))
    }

    @Test fun withOneGameItGoesStraightIn() {
        phone(a)
        vm.install(sodium); assertEquals("SOD", vm.workedOn) // (it may already be done)
        settle { vm.working == null }
        assertTrue(File(Mods.dir(vm.dataDir, "1.21.11"), "SOD.jar").isFile)
    }

    @Test fun withNoGameItLeadsToMakingOne() {
        phone()
        vm.tab = Tab.MODS; vm.install(sodium)
        assertNull(vm.working); assertEquals(Tab.GAMES, vm.tab); assertNotNull(vm.notice)
        assertEquals("there is still something to look at", GameVersions.offered().first().id, vm.hallVersion())
    }

    @Test fun aShaderBringsIris() {
        phone(a)
        vm.room.open(Hall.SHADERS)
        vm.install(Piece.of(ModHit("SHADE", "shade", "Shade", "me", "", 5)))
        settle { vm.working == null }
        assertEquals("SHADE.zip", Packs.activeShader(vm.dataDir))
        assertTrue(ModIndex(Mods.dir(vm.dataDir, "1.21.11")).isInstalled(PackInstaller.IRIS))
        val s = own(Hall.SHADERS).single(); assertTrue(s.own!!.on)
        vm.switchOwn(Hall.SHADERS, s, false); settle { Packs.activeShader(vm.dataDir) == null }
    }

    @Test fun modsSwitchOffAndGoAway() {
        phone(a)
        val dir = Mods.dir(vm.dataDir, "1.21.11").apply { mkdirs() }
        File(dir, "map.jar").writeText("x"); File(dir, com.xenoorigin.xenion.engine.ClientMod.FILE).writeText("x")
        var l = own(Hall.MODS)
        assertTrue("ours first", l[0].own!!.builtIn); assertEquals("Fenix Client", l[0].title)
        vm.switchOwn(Hall.MODS, l[1], false); settle { File(dir, "map.jar.disabled").isFile }
        l = own(Hall.MODS); assertFalse(l[1].own!!.on)
        vm.removeOwn(Hall.MODS, l[1]); settle { dir.list()!!.none { it.startsWith("map") } }
        vm.removeOwn(Hall.MODS, l[0]); ShadowLooper.idleMainLooper(); Thread.sleep(60)
        assertTrue("ours can't be taken away", File(dir, com.xenoorigin.xenion.engine.ClientMod.FILE).isFile)
    }

    @Test fun aModpackBecomesAGameOfItsOwnAndPlayFollows() {
        phone(a)
        vm.store = object : Store by FakeStore() {
            override fun get(url: String) = FakeStore().get(url).replace(".jar", ".mrpack")
            override fun download(d: ModDownload, dir: File, ext: String) = File(dir.apply { mkdirs() }, "${d.filename}.part").apply {
                java.util.zip.ZipOutputStream(outputStream()).use { z ->
                    z.putNextEntry(java.util.zip.ZipEntry("modrinth.index.json"))
                    z.write("""{"formatVersion":1,"game":"minecraft","versionId":"1","name":"Fast pack","files":[],"dependencies":{"minecraft":"1.21.11","fabric-loader":"0.20.1"}}""".toByteArray())
                }
            }
        }
        vm.room.open(Hall.PACKS)
        vm.install(Piece.of(ModHit("FAST", "fast", "Fast pack", "me", "", 5)))
        settle { vm.working == null }
        assertEquals(vm.workStatus, "Fast pack", vm.game.name); assertEquals(GameKind.PACK, vm.game.kind); assertEquals(vm.game.id, vm.shownGame.id)
        val p = own(Hall.PACKS).single(); assertTrue(vm.room.has(Hall.PACKS, "FAST"))
        vm.removeOwn(Hall.PACKS, p); settle { vm.games.none { it.kind == GameKind.PACK } }
        assertEquals("fenix:1.21.11", vm.game.id)
    }

    @Test fun packsAreOnePerMinecraftVersion() {
        val mine = GameVersions.dataDir(vm.gameDir.parentFile!!, a)
        Packs.putModpack(mine, Packs.Modpack("1.21.11+own", "Mine", null, GameShelf.OWN))
        phoneAgain()
        assertEquals(3, vm.targets(Hall.MODS).size)
        assertEquals(listOf("fenix:1.21.11", "fenix:26.3"), vm.targets(Hall.PACKS).map { it.id }.sorted())
    }

    private fun phoneAgain() { vm = apps.start().also { it.store = FakeStore() } }
}
