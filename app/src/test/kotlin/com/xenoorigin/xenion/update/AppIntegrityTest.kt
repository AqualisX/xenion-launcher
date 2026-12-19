package com.xenoorigin.xenion.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppIntegrityTest {
    private val sha = "a".repeat(64)
    private val list = """[
      {"tag_name":"build-122","draft":false,"assets":[
        {"name":"aqualis-2.29.0-build-122.apk","digest":"sha256:$sha","browser_download_url":"https://github.com/XenoORIGIN/xenion-launcher/releases/download/build-122/aqualis-2.29.0-build-122.apk"},
        {"name":"SHA256SUMS.txt","digest":"sha256:${"b".repeat(64)}"}]},
      {"tag_name":"build-121","draft":false,"assets":[{"name":"aqualis-2.28.0-build-121.apk","digest":"sha256:${"c".repeat(64)}"}]}
    ]"""

    @Test fun findsTheOfficialHashForThisBuild() {
        assertEquals(sha, AppIntegrity.releaseSha(list, 122))
        assertEquals("c".repeat(64), AppIntegrity.releaseSha(list, 121))
        assertNull(AppIntegrity.releaseSha(list, 999))
        assertNull(AppIntegrity.releaseSha("not json", 122))
    }

    @Test fun verdicts() {
        val cert = AppIntegrity.CERT_SHA256
        assertEquals(AppIntegrity.Verdict.OFFICIAL, AppIntegrity.verdict(sha, cert, sha))
        assertEquals(AppIntegrity.Verdict.OFFICIAL, AppIntegrity.verdict(sha.uppercase(), cert.uppercase(), sha))
        assertEquals(AppIntegrity.Verdict.OUR_KEY_NOT_PUBLISHED, AppIntegrity.verdict(sha, cert, null))
        assertEquals(AppIntegrity.Verdict.OUR_KEY_NOT_PUBLISHED, AppIntegrity.verdict(sha, cert, "d".repeat(64)))
        assertEquals(AppIntegrity.Verdict.NOT_OURS, AppIntegrity.verdict(sha, "e".repeat(64), sha))
    }

    @Test fun updateNotesLeaveOutTheChecksSection() {
        assertEquals("- New stuff", AppIntegrity.notesOnly("- New stuff\n\n### Check your download\n\nSHA-256: x"))
    }
}
