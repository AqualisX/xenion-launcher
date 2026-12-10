package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PacksTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun sha512(b: ByteArray) = MessageDigest.getInstance("SHA-512").digest(b).joinToString("") { "%02x".format(it) }

    @Test fun packPathsStayInsideTheGameFolder() {
        assertEquals("mods/sodium.jar", Packs.safePackPath("mods/sodium.jar"))
        assertEquals("config/a/b.json", Packs.safePackPath("config\\a\\b.json"))
        listOf("../x.jar", "/etc/passwd", "mods/../../x", "C:/x", "versions/1.21/x.json", "libraries/a.jar", ".hidden/x", "mods//x", "")
            .forEach { assertNull(it, Packs.safePackPath(it)) }
    }

    @Test fun packFileNames() {
        assertEquals("Faithful 32x.zip", Packs.safeName("Faithful 32x.zip", ".zip"))
        assertNull(Packs.safeName(".zip", ".zip"))
        assertNull(Packs.safeName("x.jar", ".zip"))
        assertNull(Packs.safeName("a:b.zip", ".zip"))
        assertEquals("b.zip", Packs.safeName("a/b.zip", ".zip"))
    }

    private fun index(files: String) = """{"formatVersion":1,"game":"minecraft","versionId":"1.0","name":"Test pack",
        "dependencies":{"minecraft":"1.21.11","fabric-loader":"0.17.2"},"files":[$files]}"""

    private fun file(path: String, sha: String, url: String = "https://cdn.modrinth.com/data/x/$path", client: String = "required") =
        """{"path":"$path","hashes":{"sha1":"0","sha512":"$sha"},"env":{"client":"$client","server":"required"},"downloads":["$url"],"fileSize":3}"""

    @Test fun indexIsReadAndCheckedStrictly() {
        val sha = "a".repeat(128)
        val idx = Packs.parseIndex(index(file("mods/a.jar", sha) + "," + file("mods/server.jar", sha, client = "unsupported")))
        assertEquals("Test pack", idx.name)
        assertEquals("1.21.11", idx.minecraft)
        assertEquals(1, idx.files.size)
        assertEquals(1, idx.skipped)
        for (bad in listOf(
            file("../evil.jar", sha),
            file("mods/a.jar", "nope"),
            file("mods/a.jar", sha, url = "http://cdn.modrinth.com/a.jar"),
            file("mods/a.jar", sha, url = "https://evil.example/a.jar"),
        )) try { Packs.parseIndex(index(bad)); fail("accepted $bad") } catch (_: IllegalStateException) {}
        try { Packs.parseIndex("""{"formatVersion":2,"game":"minecraft"}"""); fail() } catch (_: IllegalStateException) {}
    }

    @Test fun mrpackInstallsModsIntoItsSetAndKeepsPlayerOptions() {
        val game = tmp.newFolder("game")
        File(game, "options.txt").writeText("fov:0.5\n")
        val jar = "jar-bytes".toByteArray()
        val pack = File(tmp.root, "p.mrpack")
        ZipOutputStream(pack.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("modrinth.index.json")); z.write(index(file("mods/a.jar", sha512(jar))).toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("overrides/config/a.json")); z.write("{}".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("overrides/options.txt")); z.write("fov:1.0\n".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("overrides/../escape.txt")); z.write("x".toByteArray()); z.closeEntry()
        }
        val key = Packs.setKey("1.21.11", "test-pack")
        val modsDir = ModSets.dirFor(game, key)
        val urls = ArrayList<String>()
        Packs.installMrpack(pack, game, modsDir, "1.21.11", download = { u, sha, dest ->
            urls += u; assertEquals(sha512(jar), sha); dest.parentFile.mkdirs(); dest.writeBytes(jar)
        })
        assertEquals(1, urls.size)
        assertTrue(File(modsDir, "a.jar").isFile)
        assertFalse(File(game, "mods/a.jar").exists())
        assertTrue(File(game, "config/a.json").isFile)
        assertEquals("fov:0.5\n", File(game, "options.txt").readText())
        assertFalse(File(tmp.root, "escape.txt").exists())
        try { Packs.installMrpack(pack, game, modsDir, "1.20.1", download = { _, _, _ -> }); fail() } catch (_: IllegalStateException) {}
    }

    @Test fun modpackSetsSwapWithTheOwnMods() {
        val game = tmp.newFolder("game")
        val gv = "1.21.11"
        File(game, "mods").mkdirs(); File(game, "mods/mine.jar").writeText("m")
        val key = Packs.setKey(gv, "fo")
        assertEquals(gv, ModSets.activeKey(game, gv))
        val packDir = ModSets.dirFor(game, key)
        assertFalse(packDir == File(game, "mods"))
        packDir.mkdirs(); File(packDir, "pack.jar").writeText("p")
        ModSets.setActive(game, gv, key)
        assertEquals(key, ModSets.activeKey(game, gv))
        assertEquals(packDir, Mods.dir(game, gv))
        ModSets.activate(game, ModSets.activeKey(game, gv))
        assertTrue(File(game, "mods/pack.jar").isFile)
        assertFalse(File(game, "mods/mine.jar").exists())
        // removing the pack while it's live puts the player's mods back
        Packs.putModpack(game, Packs.Modpack(key, "FO", null, "1KVo5zza"))
        Packs.removeModpack(game, gv, key)
        assertEquals(gv, ModSets.activeKey(game, gv))
        assertTrue(File(game, "mods/mine.jar").isFile)
        assertFalse(File(game, "mods/pack.jar").exists())
        assertTrue(Packs.modpacks(game).isEmpty())
        // another game version's key is never taken as active
        File(game, "xenion-mods/.active-$gv").writeText("1.20.1+x")
        assertEquals(gv, ModSets.activeKey(game, gv))
    }

    @Test fun texturePacksAndShadersAreSwitched() {
        val game = tmp.newFolder("game")
        File(game, "options.txt").writeText("fov:0.5\nresourcePacks:[\"vanilla\"]\nincompatibleResourcePacks:[]\n")
        Packs.setResourcePack(game, "A.zip", true)
        Packs.setResourcePack(game, "B.zip", true)
        assertEquals(listOf("vanilla", "file/A.zip", "file/B.zip"), Packs.enabledResourcePacks(game))
        Packs.setResourcePack(game, "A.zip", false)
        assertEquals(listOf("vanilla", "file/B.zip"), Packs.enabledResourcePacks(game))
        val text = File(game, "options.txt").readText()
        assertTrue(text.startsWith("fov:0.5\n"))
        assertTrue(text.contains("incompatibleResourcePacks:[\"file/A.zip\",\"file/B.zip\"]"))

        File(game, "config").mkdirs(); File(game, "config/iris.properties").writeText("maxShadowRenderDistance=8\nenableShaders=false\n")
        Packs.setShader(game, "Complementary.zip")
        assertEquals("Complementary.zip", Packs.activeShader(game))
        assertTrue(File(game, "config/iris.properties").readText().contains("maxShadowRenderDistance=8"))
        Packs.setShader(game, null)
        assertNull(Packs.activeShader(game))

        File(game, "resourcepacks").mkdirs(); File(game, "resourcepacks/B.zip").writeText("z")
        Packs.putIndex(File(game, "resourcepacks"), "B.zip", "pid", "Bee", "https://cdn.modrinth.com/i.png")
        val list = Packs.list(game, PackKind.RESOURCE)
        assertEquals(1, list.size); assertEquals("Bee", list[0].title); assertTrue(list[0].active)
    }

    @Test fun searchUrlsUseTheRightFacets() {
        val r = java.net.URLDecoder.decode(Packs.searchUrl(PackKind.SHADER, "", "1.21.11"), "UTF-8")
        assertTrue(r, r.contains("project_type:shader") && r.contains("categories:iris"))
        val m = java.net.URLDecoder.decode(Packs.searchUrl(PackKind.MODPACK, "fo", "1.21.11"), "UTF-8")
        assertTrue(m, m.contains("project_type:modpack") && m.contains("categories:fabric") && m.contains("versions:1.21.11") && m.contains("query=fo"))
        assertFalse(Packs.versionsUrl(PackKind.SHADER, "x", "1.21.11").contains("game_versions"))
    }
}
