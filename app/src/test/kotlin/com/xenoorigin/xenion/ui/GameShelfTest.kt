package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.world.PlanetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameShelfTest {
    @get:Rule val tmp = TemporaryFolder()
    private val a = GameVersion("1.21.11", 21, ".minecraft", "Mounts of Mayhem", "", test = false, vulkan = false)
    private val b = GameVersion("26.3", 25, "aqualis-26.3", "Wilderness Bound", "", test = true, vulkan = true)
    private val file get() = File(tmp.root, "games.json")
    private fun shelf() = GameShelf(file)

    private fun list(s: GameShelf, fabric: Set<String> = setOf("1.21.11"), packs: List<Packs.Modpack> = emptyList()) =
        s.list(listOf(a, b), { it.id in fabric }, { it.id in fabric }, { v -> packs.filter { it.key.startsWith(v.id + "+") } })

    @Test fun aNewPhoneShowsEveryVersionReadyToInstall() {
        val l = list(shelf(), fabric = emptySet())
        assertEquals(listOf("fenix:1.21.11", "fenix:26.3"), l.map { it.id })
        assertTrue(l.none { it.ready })
        assertEquals("Mounts of Mayhem", l[0].name)
        assertEquals("1.21.11", l[0].set)
    }

    @Test fun packsImportsAndVanillaAreGamesToo() {
        val s = shelf(); s.addVanilla(a)
        val l = list(s, packs = listOf(
            Packs.Modpack("1.21.11+fast", "Fast pack", "https://x/y.png", "AbCd1234"), Packs.Modpack("1.21.11+old", "My old game", null, "import"), Packs.Modpack("1.21.11+pvp", "PvP", null, "fenix")))
        assertEquals(listOf(GameKind.FENIX, GameKind.VANILLA, GameKind.PACK, GameKind.IMPORTED, GameKind.FENIX, GameKind.FENIX), l.map { it.kind })
        assertEquals("vanilla:1.21.11", l[1].id); assertEquals("Vanilla 1.21.11", l[1].name)
        assertEquals("Fast pack", l[2].name); assertEquals("1.21.11+fast", l[2].set)
        assertFalse("26.3 isn't installed", l.last().ready)
    }

    @Test fun onlyVanillaMeansNoExtraFenixPlanet() {
        val s = shelf(); s.addVanilla(a)
        val l = s.list(listOf(a), { false }, { true }, { emptyList() })
        assertEquals(listOf("vanilla:1.21.11"), l.map { it.id }); assertTrue(l[0].ready)
    }

    @Test fun nameTextTagsAndPlanetStay() {
        val s = shelf(); val g = list(s)[0]
        s.edit(g, "  Sky   fights ", "Only duels.\nNo lag.", listOf("PvP", "pvp", " Bedwars ", "", "a", "b", "c"), PlanetKind.EMBER)
        val again = list(shelf())[0]
        assertEquals("Sky fights", again.name); assertEquals("Only duels. No lag.", again.about)
        assertEquals(listOf("PvP", "Bedwars", "a", "b"), again.tags); assertEquals(PlanetKind.EMBER, again.planet)
        s.edit(again, "", "", emptyList(), PlanetKind.EMBER)
        assertEquals("an empty name is the game's own again", "Mounts of Mayhem", list(shelf())[0].name)
    }

    @Test fun longTextIsCut() {
        val s = shelf(); s.edit(list(s)[0], "x".repeat(200), "y".repeat(2000), listOf("z".repeat(90)), PlanetKind.GREEN)
        val g = list(s)[0]
        assertEquals(GameShelf.NAME_MAX, g.name.length); assertEquals(GameShelf.ABOUT_MAX, g.about.length); assertEquals(GameShelf.TAG_MAX, g.tags[0].length)
    }

    /** A planet belongs to its game: adding or removing others never swaps it, and new ones look different. */
    @Test fun planetsKeepTheirPlaceAndLook() {
        val s = shelf(); val before = list(s)
        s.addVanilla(a)
        val after = list(s, packs = listOf(Packs.Modpack("1.21.11+p", "P", null, "x")))
        assertEquals(before.map { it.id to it.planet }, after.take(2).map { it.id to it.planet })
        assertEquals("new games go to the end", listOf("vanilla:1.21.11", "pack:1.21.11+p"), after.drop(2).map { it.id })
        assertEquals(4, after.map { it.planet }.toSet().size)
        assertEquals(after.map { it.id to it.planet }, list(shelf(), packs = listOf(Packs.Modpack("1.21.11+p", "P", null, "x"))).map { it.id to it.planet })
    }

    @Test fun rememberWhichOneIsPicked() {
        val s = shelf(); s.addVanilla(a); val l = list(s)
        assertEquals("the version last played, for people updating", "fenix:26.3", s.picked(l, b).id)
        s.pick(l.first { it.kind == GameKind.VANILLA })
        assertEquals("vanilla:1.21.11", shelf().picked(l, b).id)
        s.removeVanilla(a)
        assertEquals("a removed game is never the picked one", "fenix:1.21.11", shelf().picked(list(s), a).id)
    }

    @Test fun aBrokenFileStartsOver() {
        for (bad in listOf("", "{", "[]", """{"games":[1]}""", """{"games":{"fenix:1.21.11":{"name":5,"tags":"x","planet":"MOON"}},"vanilla":"no"}""")) {
            file.writeText(bad)
            assertEquals(2, list(shelf()).size)
        }
    }

    @Test fun aNewGameGetsAFreeSet() {
        val used = setOf("1.21.11+PvP")
        assertEquals("1.21.11+PvP-2", GameShelf.freeSet("1.21.11", "PvP") { it in used })
        assertEquals("1.21.11+Sky_fights", GameShelf.freeSet("1.21.11", "Sky fights") { false })
        assertEquals("1.21.11+game", GameShelf.freeSet("1.21.11", "  ") { false })
        val thai = GameShelf.freeSet("1.21.11", "เกมของฉัน") { false }
        assertTrue(thai, thai.matches(Regex("""1\.21\.11\+[A-Za-z0-9._-]+""")))
    }
}
