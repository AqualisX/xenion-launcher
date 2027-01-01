package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ModrinthTest {
    @Test fun fpsPackIsAddedOnceOnLighterPhonesForFabric() {
        assertTrue(Modrinth.autoAddFpsPack(Tier.LOW, 0, fabric = true))
        assertTrue(Modrinth.autoAddFpsPack(Tier.MID, 1, fabric = true))
        assertFalse(Modrinth.autoAddFpsPack(Tier.LOW, Modrinth.FPS_PACK_VERSION, fabric = true))
        assertFalse(Modrinth.autoAddFpsPack(Tier.HIGH, 0, fabric = true))
        assertFalse(Modrinth.autoAddFpsPack(Tier.LOW, 0, fabric = false))
    }

    @Test fun fpsPackHasTheCullingModsAndNoHeavyExtras() {
        assertTrue(Modrinth.FPS_PACK.containsAll(listOf("sodium", "lithium", "entityculling", "moreculling", "immediatelyfast")))
        assertFalse("Particle Core pulls in Kotlin and a config library", "particle-core" in Modrinth.FPS_PACK)
    }

    @get:Rule val tmp = TemporaryFolder()

    private val h = "a".repeat(128)

    private fun version(pid: String, file: String, type: String = "release", deps: String = "[]", url: String? = null) = """
        {"id":"v-$file","project_id":"$pid","version_number":"1","version_type":"$type","dependencies":$deps,
         "files":[{"url":"${url ?: "https://cdn.modrinth.com/data/$pid/$file"}","filename":"$file","primary":true,"size":3,"hashes":{"sha512":"$h","sha1":"x"}}]}
    """

    @Test fun parsesSearchAndSkipsServerOnlyMods() {
        val json = """{"hits":[
            {"project_id":"A","slug":"a","title":"Mod A","author":"me","description":"d","downloads":5,"client_side":"required"},
            {"project_id":"B","slug":"b","title":"Server","author":"x","description":"","downloads":1,"client_side":"unsupported"}]}"""
        val hits = Modrinth.parseSearch(json)
        assertEquals(listOf("A"), hits.map { it.id })
        assertEquals("Mod A", hits[0].title)
    }

    @Test fun picksNewestReleaseOverBeta() {
        val list = Modrinth.parseVersions("[${version("P", "new-beta.jar", "beta")},${version("P", "rel.jar")}]")
        assertEquals("rel.jar", Modrinth.pick(list)!!.file.filename)
        val onlyBeta = Modrinth.parseVersions("[${version("P", "b.jar", "beta")}]")
        assertEquals("b.jar", Modrinth.pick(onlyBeta)!!.file.filename)
    }

    @Test fun keepsOnlyRequiredDependencies() {
        val deps = """[{"project_id":"API","dependency_type":"required"},{"project_id":"OPT","dependency_type":"optional"},
            {"project_id":null,"version_id":"z","dependency_type":"required"}]"""
        val v = Modrinth.parseVersions("[${version("P", "p.jar", deps = deps)}]")[0]
        assertEquals(listOf("API"), v.requires)
    }

    @Test fun onlyDownloadsJarsFromModrinthCdnWithHash() {
        assertTrue(Modrinth.isSafe(ModDownload("https://cdn.modrinth.com/data/x/a.jar", "a.jar", h, 1)))
        assertFalse(Modrinth.isSafe(ModDownload("http://cdn.modrinth.com/data/x/a.jar", "a.jar", h, 1)))
        assertFalse(Modrinth.isSafe(ModDownload("https://evil.example/a.jar", "a.jar", h, 1)))
        assertFalse(Modrinth.isSafe(ModDownload("https://cdn.modrinth.com/a.zip", "a.zip", h, 1)))
        assertFalse(Modrinth.isSafe(ModDownload("https://cdn.modrinth.com/a.jar", "../a.jar", h, 1)))
        assertFalse(Modrinth.isSafe(ModDownload("https://cdn.modrinth.com/a.jar", "a.jar", "", 1)))
    }

    @Test fun searchUrlFiltersByFabricAndVersion() {
        val popular = Modrinth.searchUrl("", "1.21.11")
        assertTrue(popular.contains("index=downloads") && !popular.contains("query="))
        assertTrue(java.net.URLDecoder.decode(popular, "UTF-8").contains("versions:1.21.11"))
        assertTrue(Modrinth.searchUrl("sodium", "1.21.11").contains("index=relevance&"))
    }

    private fun fakeDownload(log: MutableList<String>): (ModDownload, File) -> File = { d, dir ->
        log += d.filename
        File(dir.apply { mkdirs() }, "${d.filename}.part").apply { writeText("jar") }
    }

    @Test fun installsDependenciesOnceAndRemembersThem() {
        val api = version("API", "fabric-api.jar")
        val responses = mapOf(
            "sodium" to version("SOD", "sodium.jar", deps = """[{"project_id":"API","dependency_type":"required"}]"""),
            "lithium" to version("LIT", "lithium.jar", deps = """[{"project_id":"API","dependency_type":"required"}]"""),
            "API" to api, "fabric-api" to api,
        )
        val fetch: (String) -> String = { url -> "[" + responses.entries.first { url.contains("/project/${it.key}/") }.value + "]" }
        val mods = File(tmp.root, "mods")
        val got = mutableListOf<String>()
        val r = ModInstaller.install(listOf("fabric-api", "sodium", "lithium"), "1.21.11", mods, fetch, fakeDownload(got))
        assertEquals(listOf("fabric-api.jar", "sodium.jar", "lithium.jar"), got)
        assertEquals(3, r.added.size)
        assertTrue(File(mods, "sodium.jar").isFile)
        assertTrue(ModIndex(mods).isInstalled("SOD"))
        // ลงซ้ำ: ไม่โหลดอะไรใหม่
        got.clear()
        val again = ModInstaller.install(listOf("sodium"), "1.21.11", mods, fetch, fakeDownload(got))
        assertTrue(got.isEmpty()); assertTrue(again.added.isEmpty())
    }

    @Test fun replacesTheOldFileOfTheSameMod() {
        val mods = File(tmp.root, "mods").apply { mkdirs() }
        File(mods, "sodium-old.jar.disabled").writeText("old")
        ModIndex(mods).put("SOD", "sodium-old.jar")
        ModInstaller.install(listOf("sodium"), "1.21.11", mods, { "[" + version("SOD", "sodium-new.jar") + "]" }, fakeDownload(mutableListOf()))
        assertFalse(File(mods, "sodium-old.jar.disabled").exists())
        assertTrue(File(mods, "sodium-new.jar").isFile)
    }

    @Test fun installsNothingWhenADependencyIsMissing() {
        val mods = File(tmp.root, "mods")
        val fetch: (String) -> String = { url ->
            if (url.contains("/project/a/")) "[" + version("A", "a.jar", deps = """[{"project_id":"GONE","dependency_type":"required"}]""") + "]" else "[]"
        }
        try {
            ModInstaller.install(listOf("a"), "1.21.11", mods, fetch, fakeDownload(mutableListOf())); fail()
        } catch (e: IllegalStateException) { assertTrue(e.message!!.contains("GONE")) }
        assertFalse(File(mods, "a.jar").exists())
    }

    @Test fun refusesFilesOutsideModrinth() {
        try {
            ModInstaller.install(listOf("a"), "1.21.11", File(tmp.root, "m"), { "[" + version("A", "a.jar", url = "https://evil.example/a.jar") + "]" }, fakeDownload(mutableListOf()))
            fail()
        } catch (e: IllegalStateException) { }
    }

    @Test fun searchReadsIconCategoriesAndLicense() {
        val json = """{"hits":[{"project_id":"A","slug":"a","title":"A","author":"me","description":"d","downloads":5,
            "icon_url":"https://cdn.modrinth.com/data/A/icon.png","display_categories":["fabric","optimization"],"license":"MIT","follows":7}]}"""
        val a = Modrinth.parseSearch(json)[0]
        assertEquals("https://cdn.modrinth.com/data/A/icon.png", a.iconUrl)
        assertEquals(listOf("optimization"), a.categories)
        assertEquals("MIT", a.license); assertEquals(7L, a.follows)
        assertEquals("https://modrinth.com/mod/a", a.pageUrl)
    }

    @Test fun parsesProjectForInstalledModInfo() {
        val p = Modrinth.parseProject("""{"id":"SOD","slug":"sodium","title":"Sodium","description":"Fast","downloads":10,"followers":3,
            "icon_url":"https://cdn.modrinth.com/i.png","categories":["fabric","optimization"],"license":{"id":"LGPL-3.0-only"}}""")
        assertEquals("Sodium", p.title); assertEquals("LGPL-3.0-only", p.license); assertEquals(listOf("optimization"), p.categories)
    }

    @Test fun installsTheVersionThePlayerPicked() {
        val mods = File(tmp.root, "mods-pin")
        val got = mutableListOf<String>()
        val old = Modrinth.parseVersions("[${version("SOD", "sodium-old.jar")}]")[0]
        ModInstaller.install(listOf("SOD"), "1.21.11", mods, pinned = old, fetch = { "[" + version("SOD", "sodium-new.jar") + "]" }, download = fakeDownload(got))
        assertEquals(listOf("sodium-old.jar"), got)
        assertEquals("sodium-old.jar", ModIndex(mods).filenameOf("SOD"))
        assertEquals("SOD", ModIndex(mods).projectOf("sodium-old.jar.disabled"))
    }

    @Test fun remembersModTitleAndIcon() {
        val mods = File(tmp.root, "mods-meta")
        ModIndex(mods).putMeta("SOD", "Sodium\tX", "https://cdn.modrinth.com/i.png")
        val again = ModIndex(mods)
        assertEquals("Sodium X", again.titleOf("SOD"))
        assertEquals("https://cdn.modrinth.com/i.png", again.iconOf("SOD"))
        assertEquals(null, again.titleOf("nope"))
        assertTrue(ModIcons.isAllowed("https://cdn.modrinth.com/data/a/icon.png"))
        assertFalse(ModIcons.isAllowed("https://evil.example/icon.png"))
        assertFalse(ModIcons.isAllowed("http://cdn.modrinth.com/a.png"))
        GameVersions.ALL.forEach { assertTrue(it.id, ModIcons.isAllowed(it.art!!.url)) } // every version has its picture from Mojang
        assertFalse(ModIcons.isAllowed("https://www.minecraft.net/en-us/login"))
        assertFalse(ModIcons.isAllowed("https://www.minecraft.net.evil.example/content/dam/a.jpg"))
    }

    private fun project(url: String) = url.substringAfter("/project/").substringBefore("/")

    @Test fun aBundleLeavesOutWhatHasNoVersionYet() {
        val need = """[{"project_id":"GONE","dependency_type":"required"}]"""
        val fetch: (String) -> String = { url -> when (val p = project(url)) { "krypton", "GONE" -> "[]"; "menu" -> "[" + version("menu", "menu.jar", deps = need) + "]"; else -> "[" + version(p, "$p.jar") + "]" } }
        val mods = File(tmp.root, "mods"); val got = mutableListOf<String>()
        val r = ModInstaller.install(listOf("sodium", "krypton", "menu", "lithium"), "26.4.1", mods, fetch, fakeDownload(got), skipMissing = true)
        assertEquals(listOf("sodium.jar", "lithium.jar"), got)
        assertEquals(listOf("krypton", "menu"), r.skipped)
    }

    @Test fun aBundleIsNotCutShortByABadConnection() {
        val fetch: (String) -> String = { url -> if (project(url) == "lithium") throw java.io.IOException("reset") else "[" + version("S", "s.jar") + "]" }
        try { ModInstaller.install(listOf("sodium", "lithium"), "26.4.1", File(tmp.root, "mods"), fetch, fakeDownload(mutableListOf()), skipMissing = true); fail() } catch (_: java.io.IOException) { }
        assertFalse(File(tmp.root, "mods/s.jar").exists())
    }

    @Test fun aBundleWithNothingForTheGameSaysSo() {
        try { ModInstaller.install(listOf("sodium"), "26.4.1", File(tmp.root, "mods"), { "[]" }, fakeDownload(mutableListOf()), skipMissing = true); fail() } catch (e: IllegalStateException) { assertTrue(e.message!!.contains("26.4.1")) }
    }

    @Test fun searchReadsThePictureAndColour() {
        fun hit(more: String) = Modrinth.parseSearch("""{"hits":[{"project_id":"A","title":"A"$more}]}""")[0]
        val cdn = "https://cdn.modrinth.com/data/A/images"
        assertEquals("$cdn/f.webp", hit(""","featured_gallery":"$cdn/f.webp","gallery":["$cdn/1.webp"]""").picture)
        assertEquals("$cdn/1.webp", hit(""","featured_gallery":null,"gallery":["$cdn/1.webp"]""").picture)
        assertEquals(null, hit(""","featured_gallery":null,"gallery":[]""").picture)
        assertEquals(0xFF84CCAC.toInt(), hit(""","color":8703148""").colour); assertEquals(null, hit(""","color":null""").colour)
    }

    @Test fun namesOfWhatCameAlongAreAskedForTogether() {
        val url = java.net.URLDecoder.decode(Modrinth.projectsUrl(listOf("A", "B")), "UTF-8")
        assertTrue(url, url.endsWith("""/projects?ids=["A","B"]"""))
        val l = Modrinth.parseProjects("""[{"id":"A","title":"Fabric API","icon_url":"https://cdn.modrinth.com/a.png"},{"id":"B","title":"Sodium"}]""")
        assertEquals(listOf("Fabric API", "Sodium"), l.map { it.title }); assertEquals("https://cdn.modrinth.com/a.png", l[0].iconUrl)
    }

    @Test fun shortCounts() {
        assertEquals("950", shortCount(950)); assertEquals("1.5K", shortCount(1500)); assertEquals("12M", shortCount(12_000_000))
    }

    /** Mods with what they say about each other inside, as in 26.2: the newest Sodium doesn't start with Iris, and Sodium Extra wants one exact Sodium. */
    private class Clashing(val version: (String, String) -> String) {
        private val rules = mapOf(
            "sodium-4.jar" to """"id":"sodium","version":"0.9.4+mc26.2","breaks":{"iris":"<=1.11.4"}""",
            "sodium-2.jar" to """"id":"sodium","version":"0.9.2+mc26.2","breaks":{"iris":"<=1.11.2"}""",
            "iris-1.jar" to """"id":"iris","version":"1.11.4+mc26.2","depends":{"sodium":["0.9.x"]}""",
            "extra-6.jar" to """"id":"sodium-extra","version":"0.9.6","depends":{"sodium":"0.9.4+mc26.2"}""",
            "extra-5.jar" to """"id":"sodium-extra","version":"0.9.5","depends":{"sodium":"0.9.2+mc26.2"}""",
            "other-1.jar" to """"id":"other","version":"1","depends":{"sodium":"*"}""",
        )
        val fetch = { u: String ->
            val p = u.substringAfter("/project/").substringBefore('/')
            "[" + rules.keys.filter { it.startsWith("$p-") || p == it.substringBefore('-').uppercase() }.joinToString(",") { version(it.substringBefore('-').uppercase(), it) } + "]"
        }
        val download = { d: ModDownload, dir: File ->
            dir.mkdirs()
            File(dir, d.filename + ".part").also { f -> java.util.zip.ZipOutputStream(f.outputStream()).use { z -> z.putNextEntry(java.util.zip.ZipEntry("fabric.mod.json")); z.write("{${rules[d.filename]}}".toByteArray()) } }
        }
    }

    private fun jars(d: File) = d.list()!!.filter { it.endsWith(".jar") }.sorted()

    @Test fun modsThatDoNotGoTogetherStepBackToOnesThatDo() {
        val c = Clashing { p, f -> version(p, f) }
        fun put(d: File, vararg m: String, pin: ModVersion? = null) = ModInstaller.install(m.toList(), "26.2", d, c.fetch, c.download, pinned = pin)
        // nobody minds: the newest of everything
        val a = tmp.newFolder("a"); put(a, "sodium", "extra", "other")
        assertEquals(listOf("extra-6.jar", "other-1.jar", "sodium-4.jar"), jars(a))
        // Iris comes along: Sodium follows it, and Sodium Extra follows Sodium
        val r = put(a, "iris")
        assertEquals(listOf("extra-5.jar", "iris-1.jar", "other-1.jar", "sodium-2.jar"), jars(a))
        assertEquals(listOf("iris-1"), r.added)
        // the pack once more, and all at once in another game
        put(a, "sodium", "extra"); assertEquals(listOf("extra-5.jar", "iris-1.jar", "other-1.jar", "sodium-2.jar"), jars(a))
        val b = tmp.newFolder("b"); assertEquals(setOf("sodium-2", "extra-5", "iris-1"), put(b, "sodium", "extra", "iris").added.toSet())
        assertEquals(listOf("extra-5.jar", "iris-1.jar", "sodium-2.jar"), jars(b))
        assertTrue("nothing half-done is left", b.list()!!.none { it.endsWith(".part") })
        // the player's own pick is left alone
        put(b, "SODIUM", pin = Modrinth.parseVersions(c.fetch("/project/sodium/"))[0]); assertTrue("sodium-4.jar" in jars(b))
    }

    @Test fun beforeAStartOneOfTwoThatClashIsTurnedOffAndComesBack() {
        val c = Clashing { p, f -> version(p, f) }; val d = tmp.newFolder("m")
        fun add(n: String) = c.download(ModDownload("", n, "", 0), d).renameTo(File(d, n))
        add("sodium-4.jar"); add("iris-1.jar"); add("other-1.jar")
        assertEquals(listOf("iris-1"), ModCompat.reconcile(d, "26.2", 25).turnedOff)
        assertEquals(listOf("other-1.jar", "sodium-4.jar"), jars(d))
        assertTrue(ModCompat.reconcile(d, "26.2", 25).turnedOn.isEmpty())
        File(d, "sodium-4.jar").delete(); add("sodium-2.jar")
        assertEquals(listOf("iris-1"), ModCompat.reconcile(d, "26.2", 25).turnedOn)
    }
}
