package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AqualisForgetTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun deletesTheServerEntryThenTheLocalKey() {
        val d = tmp.newFolder("files")
        AqualisList.secret(d); File(d, "aqualis-list.name").writeText("Xeno_F1")
        var asked: String? = null
        assertEquals(AqualisList.Deleted.DONE, AqualisList.deleteMyData(d) { name, _ -> asked = name; true })
        assertEquals("Xeno_F1", asked)
        assertFalse(File(d, "aqualis-list.key").exists()); assertFalse(File(d, "aqualis-list.name").exists())
    }

    @Test fun nothingSharedMeansNothingToDelete() {
        val d = tmp.newFolder("files")
        var asked = false
        assertEquals(AqualisList.Deleted.NOTHING, AqualisList.deleteMyData(d) { _, _ -> asked = true; true })
        assertFalse(asked)
    }

    @Test fun offlineKeepsTheKeySoItCanBeTriedAgain() {
        val d = tmp.newFolder("files")
        AqualisList.secret(d); File(d, "aqualis-list.name").writeText("Xeno_F1")
        assertEquals(AqualisList.Deleted.OFFLINE, AqualisList.deleteMyData(d) { _, _ -> null })
        assertTrue(File(d, "aqualis-list.key").exists())
    }
}
