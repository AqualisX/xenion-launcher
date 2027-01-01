package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JavaFlagsTest {
    private val flag = "-Dorg.lwjgl.util.NoFunctionChecks=true"

    /** 26.4.1 died on start: our shader library lacks functions the game never calls, and LWJGL refuses to load without them. */
    @Test fun minecraft264LoadsTheShaderLibraryWeHave() {
        assertEquals(flag, JavaFlags.forGame("26.4.1", ""))
        assertEquals(flag, JavaFlags.forGame("26.4", null))
        assertEquals(flag, JavaFlags.forGame("26.10", ""))
        assertEquals(flag, JavaFlags.forGame("27.1", ""))
    }

    @Test fun whatThePlayerSetStaysInFront() = assertEquals("-Dfoo=1 $flag", JavaFlags.forGame("26.4.1", " -Dfoo=1 "))

    /** null: the engine then uses the player's own Java arguments, as before. */
    @Test fun otherVersionsAreLeftAlone() {
        assertNull(JavaFlags.forGame("26.3", "")); assertNull(JavaFlags.forGame("1.21.11", "-Dfoo=1")); assertNull(JavaFlags.forGame("", ""))
    }
}
