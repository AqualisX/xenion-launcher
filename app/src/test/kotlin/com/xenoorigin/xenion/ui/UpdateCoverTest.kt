package com.xenoorigin.xenion.ui

import android.app.Application
import com.xenoorigin.xenion.ui.skin.OfflineSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class UpdateCoverTest {
    @Test fun thePictureCarriesTheShortVersion() {
        assertEquals("3.0", coverVersion("3.0.0"))
        assertEquals("2.30.5", coverVersion("2.30.5: Smoother game"))
        assertEquals("3.1", coverVersion("Fenix 3.1"))
        assertNull(coverVersion("Build 130"))
    }

    @Test fun theNameLeavesOutTheVersion() {
        assertEquals("This is Fenix", updateName("3.0.0: This is Fenix"))
        assertEquals("Build 130", updateName("Build 130"))
    }

    @Test fun offlineAccountsCanWearTheFenixSkin() {
        val app = RuntimeEnvironment.getApplication() as Application
        assertFalse(OfflineSkin.has(app, "u-1"))
        assertNull(OfflineSkin.saveFenix(app, "u-1"))
        val s = OfflineSkin.load(app, "u-1")!!
        assertEquals(64, s.bitmap.height)
        assertTrue("our skin has the narrow arms", s.slim)
        assertTrue(s.bitmap.getPixel(10, 12) ushr 24 == 0xFF)
        OfflineSkin.remove(app, "u-1")
    }
}
