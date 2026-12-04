package com.xenoorigin.xenion.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateInfoTest {
    private val release = """
        {"tag_name":"build-9","name":"Xenion 0.7.1","body":"Smoother menus",
         "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt","size":10},
                   {"name":"xenion-0.7.1.apk","browser_download_url":"https://x/xenion-0.7.1.apk","size":9000000}]}
    """.trimIndent()

    @Test fun newerBuildIsOffered() {
        val u = UpdateInfo.parse(release, currentVersionCode = 8)!!
        assertEquals(9, u.versionCode)
        assertEquals("Xenion 0.7.1", u.title)
        assertEquals("https://x/xenion-0.7.1.apk", u.apkUrl)
        assertEquals(9_000_000L, u.sizeBytes)
        assertEquals("Smoother menus", u.notes)
    }

    @Test fun sameOrOlderBuildIsNotOffered() {
        assertNull(UpdateInfo.parse(release, currentVersionCode = 9))
        assertNull(UpdateInfo.parse(release, currentVersionCode = 12))
    }

    @Test fun releaseWithoutApkIsIgnored() {
        assertNull(UpdateInfo.parse("""{"tag_name":"build-20","name":"x","assets":[]}""", 1))
    }

    @Test fun tagWithoutBuildNumberIsIgnored() {
        assertNull(UpdateInfo.parse("""{"tag_name":"latest","name":"x","assets":[{"name":"a.apk","browser_download_url":"u","size":1}]}""", 1))
    }

    @Test fun garbageIsIgnoredNotACrash() {
        assertNull(UpdateInfo.parse("<html>rate limited</html>", 1))
    }

    @Test fun onlyHttpsDownloadsAreAccepted() {
        val http = release.replace("https://x/xenion-0.7.1.apk", "http://x/xenion-0.7.1.apk")
        assertNull(UpdateInfo.parse(http, 8))
    }
}
