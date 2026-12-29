package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ModrinthPagingTest {
    @Test fun pageTwoAsksForTheNextThirty() {
        val url = Modrinth.searchUrl("sodium", "1.21.11", page = 1)
        assertTrue(url, url.contains("offset=30"))
        assertTrue(Modrinth.searchUrl("", "1.21.11").contains("offset=0"))
    }

    @Test fun packsHavePagesToo() {
        for (k in PackKind.entries) {
            assertTrue(Packs.searchUrl(k, "", "1.21.11", page = 2).contains("offset=60"))
            assertTrue(Packs.searchUrl(k, "", "1.21.11").contains("offset=0"))
        }
    }

    @Test fun totalHitsBecomesAPageCount() {
        assertEquals(1234, Modrinth.totalHits("""{"hits":[],"offset":0,"limit":30,"total_hits":1234}"""))
        assertEquals(0, Modrinth.totalHits("""{"hits":[]}"""))
        assertEquals(42, Modrinth.pageCount(1234))
        assertEquals(1, Modrinth.pageCount(0))
        assertEquals(1, Modrinth.pageCount(30))
        assertEquals(2, Modrinth.pageCount(31))
    }
}
