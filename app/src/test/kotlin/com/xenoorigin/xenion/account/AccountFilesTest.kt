package com.xenoorigin.xenion.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AccountFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun scrubRemovesTheGameAccountFilesOnly() {
        val dir = tmp.newFolder("accounts")
        File(dir, "Steve.json").writeText("""{"accessToken":"secret"}""")
        File(dir, "Alex.json").writeText("{}")
        File(dir, "readme.txt").writeText("keep")
        assertEquals(2, AccountFiles.scrub(dir))
        assertFalse(File(dir, "Steve.json").exists())
        assertTrue(File(dir, "readme.txt").exists())
    }

    @Test fun missingFolderIsFine() {
        assertEquals(0, AccountFiles.scrub(File(tmp.root, "nope")))
    }
}
