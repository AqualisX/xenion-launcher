package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressParserTest {
    @Test fun parsesFileCountIntoFraction() {
        val p = ProgressParser.parse("Downloading game files 50/200")!!
        assertEquals(0.25f, p.fraction!!, 0.0001f)
        assertEquals("Downloading game files 50/200", p.label)
    }

    @Test fun parsesPercent() {
        assertEquals(0.45f, ProgressParser.parse("Downloading Java 45%")!!.fraction!!, 0.0001f)
    }

    @Test fun textWithoutNumbersIsIndeterminate() {
        val p = ProgressParser.parse("Extracting Java...")!!
        assertNull(p.fraction)
    }

    @Test fun zeroTotalIsIndeterminateNotACrash() {
        assertNull(ProgressParser.parse("Downloading game files 0/0")!!.fraction)
    }

    @Test fun fractionIsClampedToOne() {
        assertEquals(1f, ProgressParser.parse("Downloading Java 140%")!!.fraction!!, 0.0001f)
    }

    @Test fun blankStatusGivesNull() {
        assertNull(ProgressParser.parse("   "))
    }
}
