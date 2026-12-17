package com.xenoorigin.xenion.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateInfoTest {
    private val sha = "a".repeat(64)
    private fun release(tag: String, apk: String = "aqualis.apk", url: String = "https://github.com/XenoORIGIN/xenion-launcher/releases/download/$tag/$apk", extra: String = "") = """
        {"tag_name":"$tag","name":"Aqualis $tag","body":"## What's new\n- Smoother menus",$extra
         "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/x/notes.txt","size":10},
                   {"name":"$apk","browser_download_url":"$url","size":9000000,"digest":"sha256:$sha"}]}
    """.trimIndent()

    @Test fun newerAqualisBuildIsOffered() {
        val u = UpdateInfo.parse(release("build-68"), currentVersionCode = 67)!!
        assertEquals(68, u.versionCode)
        assertEquals("Aqualis build-68", u.title)
        assertEquals("https://github.com/XenoORIGIN/xenion-launcher/releases/download/build-68/aqualis.apk", u.apkUrl)
        assertEquals(9_000_000L, u.sizeBytes)
        assertEquals(sha, u.sha256)
    }

    @Test fun sameOrOlderBuildIsNotOffered() {
        assertNull(UpdateInfo.parse(release("build-67"), 67))
        assertNull(UpdateInfo.parse(release("build-60"), 67))
    }

    @Test fun otherTagsAreIgnored() {
        assertNull(UpdateInfo.parse(release("v3.0.0", apk = "xe-launcher.apk"), 1))
        // the old place's tag style: the new app only reads build-N
        assertNull(UpdateInfo.parse(release("aqualis-build-99"), 1))
    }

    @Test fun onlyThisRepoDownloadsAreAccepted() {
        assertNull(UpdateInfo.parse(release("build-99", url = "https://github.com/XenoORIGIN/xenion-launcher-evil/releases/download/build-99/a.apk"), 1))
        assertNull(UpdateInfo.parse(release("build-99", url = "https://github.com/XenoORIGIN/xe-launcher/releases/download/build-99/a.apk"), 1))
        assertEquals(99, UpdateInfo.parse(release("build-99"), 1)!!.versionCode)
    }

    @Test fun listComesFromTheAppRepo() {
        assertEquals("https://api.github.com/repos/XenoORIGIN/xenion-launcher/releases?per_page=30", UpdateInfo.LIST_URL)
    }

    @Test fun newestOfTheListWinsAndOthersAreSkipped() {
        val list = "[" + listOf(
            release("v3.0.0", apk = "xe-launcher.apk"),
            release("build-69", extra = "\"prerelease\":true,"),
            release("build-70", extra = "\"draft\":true,"),
            release("build-68"),
            release("build-66"),
        ).joinToString(",") + "]"
        assertEquals(68, UpdateInfo.pickNewest(list, 67)!!.versionCode)
        assertNull(UpdateInfo.pickNewest(list, 68))
    }

    @Test fun releaseWithoutApkIsIgnored() {
        assertNull(UpdateInfo.parse("""{"tag_name":"build-90","name":"x","assets":[]}""", 1))
    }

    @Test fun garbageIsIgnoredNotACrash() {
        assertNull(UpdateInfo.parse("<html>rate limited</html>", 1))
        assertNull(UpdateInfo.pickNewest("{\"message\":\"API rate limit exceeded\"}", 1))
    }

    @Test fun onlyGithubHttpsDownloadsAreAccepted() {
        assertNull(UpdateInfo.parse(release("build-80", url = "http://github.com/a.apk"), 1))
        assertNull(UpdateInfo.parse(release("build-80", url = "https://evil.example/a.apk"), 1))
    }

    @Test fun badDigestIsDroppedNotTrusted() {
        val u = UpdateInfo.parse(release("build-80").replace("sha256:$sha", "md5:123"), 1)!!
        assertNull(u.sha256)
    }
}
