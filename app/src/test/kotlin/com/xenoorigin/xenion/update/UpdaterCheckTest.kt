package com.xenoorigin.xenion.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterCheckTest {
    private val h = "a".repeat(64)

    @Test fun matchingChecksumPasses() = assertTrue(Updater.verified(h, h))
    @Test fun differentChecksumFails() = assertFalse(Updater.verified(h, "b".repeat(64)))
    @Test fun noChecksumFails() = assertFalse(Updater.verified(null, h))
}
