package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JavaFlagsTest {
    private val small = "-XX:+IgnoreUnrecognizedVMOptions -XX:+UseCompactObjectHeaders"
    private val flag = "$small -Dorg.lwjgl.util.NoFunctionChecks=true"

    /** 26.4.1 died on start: our shader library lacks functions the game never calls, and LWJGL refuses to load without them. */
    @Test fun minecraft264LoadsTheShaderLibraryWeHave() {
        assertEquals(flag, JavaFlags.forGame("26.4.1", ""))
        assertEquals(flag, JavaFlags.forGame("26.4", null))
        assertEquals(flag, JavaFlags.forGame("26.10", ""))
        assertEquals(flag, JavaFlags.forGame("27.1", ""))
    }

    @Test fun whatThePlayerSetStaysInFront() = assertEquals("-Dfoo=1 $flag", JavaFlags.forGame("26.4.1", " -Dfoo=1 "))

    /** Java 25 (all the 26 versions) can keep its objects smaller, so more of the game fits in the same memory. */
    @Test fun java25KeepsItsObjectsSmall() {
        assertEquals(small, JavaFlags.forGame("26.3", "")); assertEquals("-Dfoo=1 $small", JavaFlags.forGame("26.1.2", "-Dfoo=1"))
        assertEquals("the player's own word counts", "-XX:-UseCompactObjectHeaders", JavaFlags.forGame("26.3", "-XX:-UseCompactObjectHeaders"))
    }

    /** null: the engine then uses the player's own Java arguments, as before. */
    @Test fun olderVersionsAreLeftAlone() { assertNull(JavaFlags.forGame("1.21.11", "-Dfoo=1")); assertNull(JavaFlags.forGame("", "")) }
}
