package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class JavaRuntimesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun knownRuntimesHaveAPinnedDownload() {
        assertTrue(JavaRuntimes.url(25)!!.endsWith("/download_jre25/jre25-android-arm64.tar.xz"))
        assertTrue(JavaRuntimes.url(21)!!.endsWith("/download_jre21/jre21-android-arm64.tar.xz"))
        assertEquals(64, JavaRuntimes.sha256(25)!!.length); assertEquals(64, JavaRuntimes.sha256(21)!!.length)
    }

    @Test fun otherRuntimesAreNotOffered() {
        assertNull(JavaRuntimes.url(17)); assertNull(JavaRuntimes.sha256(8))
    }

    @Test fun aFileThatDoesNotMatchIsRefused() {
        val f = tmp.newFile("jre.tar.xz").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        assertFalse(JavaRuntimes.verify(f, 25))
        assertFalse(JavaRuntimes.verify(f, 17))
    }

    @Test fun aMatchingFileIsAccepted() {
        val f = tmp.newFile("jre.tar.xz").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val h = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        assertTrue(JavaRuntimes.verify(f, h))
    }

    @Test fun roomForJavaIsTheDownloadPlusItsUnpackedSize() {
        assertTrue(JavaRuntimes.neededMb(25)!! >= 150)
        assertFalse(JavaRuntimes.hasRoom(freeMb = 100, major = 25))
        assertTrue(JavaRuntimes.hasRoom(freeMb = 2_000, major = 25))
    }
}
