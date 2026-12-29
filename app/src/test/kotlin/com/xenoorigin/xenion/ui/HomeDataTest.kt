package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDataTest {
    @Test fun newsReadsGithubReleasesAndTagsTheCurrentOneNew() {
        val json = """[
          {"tag_name":"build-900","name":"1.1.0: Shaders","body":"- Shader packs from Modrinth\n- fixes","published_at":"2027-01-03T10:00:00Z","draft":false},
          {"tag_name":"v-weird","name":"skip me","body":"","published_at":"2027-01-01T00:00:00Z"},
          {"tag_name":"build-39","name":"draft","body":"x","published_at":"2027-01-02T00:00:00Z","draft":true}
        ]"""
        val r = News.parseReleases(json)
        assertEquals(1, r.size)
        assertEquals(NewsItem(900, "1.1.0", "Shaders", "Shader packs from Modrinth", "Jan 2027"), r[0])
        val all = News.merge(r)
        assertEquals(900, all.first().build)
        assertEquals(NewsTag.NEW, News.tag(all.first(), 38))
        assertEquals(NewsTag.UPDATE, News.tag(all.first { it.build == 35 }, 38))
        assertTrue(News.parseReleases("not json").isEmpty())
        assertEquals(News.BUILT_IN.map { it.build }, News.BUILT_IN.map { it.build }.sortedDescending())
    }

    @Test fun pickedPicturesAreShrunkBeforeSaving() {
        assertEquals(1, BannerArt.sampleSize(1200, 800, 1600))
        assertEquals(2, BannerArt.sampleSize(4000, 3000, 1600))
        assertEquals(4, BannerArt.sampleSize(8000, 6000, 1600))
    }
}
