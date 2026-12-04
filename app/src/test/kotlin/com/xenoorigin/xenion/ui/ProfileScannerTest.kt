package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProfileScannerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun touch(root: File, path: String) = File(root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private val java21 = { major: Int -> major == 21 }
    private val noJava = { _: Int -> false }

    @Test fun nothingOnDiskIsNotInstalled() {
        assertEquals(InstallState.NOT_INSTALLED, ProfileScanner.vanillaState(tmp.root, "1.21.11", 21, java21))
    }

    @Test fun jarWithoutVersionJsonIsNotInstalled() {
        touch(tmp.root, "versions/1.21.11/1.21.11.jar")
        assertEquals(InstallState.NOT_INSTALLED, ProfileScanner.vanillaState(tmp.root, "1.21.11", 21, java21))
    }

    @Test fun gameAndJavaPresentIsInstalled() {
        touch(tmp.root, "versions/1.21.11/1.21.11.jar")
        touch(tmp.root, "versions/1.21.11/1.21.11.json")
        assertEquals(InstallState.INSTALLED, ProfileScanner.vanillaState(tmp.root, "1.21.11", 21, java21))
    }

    @Test fun gameWithoutJavaIsNotInstalled() {
        touch(tmp.root, "versions/1.21.11/1.21.11.jar")
        assertEquals(InstallState.NOT_INSTALLED, ProfileScanner.vanillaState(tmp.root, "1.21.11", 21, noJava))
    }
}

class LogTailTest {
    @Test fun keepsOnlyTheLastLines() {
        val text = (1..10).joinToString("\n") { "line $it" }
        assertEquals("line 9\nline 10", LogTail.last(text, 2))
    }

    @Test fun shortLogIsUnchanged() {
        assertEquals("a\nb", LogTail.last("a\nb\n", 50))
    }

    @Test fun emptyLogSaysSo() {
        assertEquals("", LogTail.last("", 5))
    }
}
