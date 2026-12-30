package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.engine.AqualisList.Deleted
import org.junit.Assert.assertTrue
import org.junit.Test

class MyDataStatusTest {
    @Test fun accountDeletedSaysSo() {
        val s = myDataStatus(Deleted.NOTHING, Deleted.NOTHING, account = Deleted.DONE)
        assertTrue(s, s.contains("Your Fenix ID") && s.contains("signed out"))
    }

    @Test fun accountOfflineDeletesNothing() {
        val s = myDataStatus(Deleted.NOTHING, Deleted.NOTHING, account = Deleted.OFFLINE)
        assertTrue(s, s.startsWith("Couldn't reach"))
    }

    @Test fun accountRefusedIsReported() {
        val s = myDataStatus(Deleted.NOTHING, Deleted.NOTHING, account = Deleted.REFUSED)
        assertTrue(s, s.contains("Your Fenix ID wasn't deleted"))
    }

    @Test fun signedOutReadsAsBefore() {
        val s = myDataStatus(Deleted.DONE, Deleted.DONE)
        assertTrue(s, s.startsWith("Deleted.") && !s.contains("Fenix ID"))
    }
}
