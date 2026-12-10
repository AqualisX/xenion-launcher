package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HomeDataTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun eachVersionKeepsItsOwnLastPlayedAndTime() {
        val f = PlayStats.file(tmp.root)
        PlayStats.addTick(f, 0, 1_000, "1.21.11")
        PlayStats.addTick(f, 20, 21_000, "1.21.11")
        PlayStats.addTick(f, 0, 50_000, "fabric-loader-0.16.14-1.21.11")
        PlayStats.addTick(f, 40, 90_000, "fabric-loader-0.16.14-1.21.11")
        val s = PlayStats.read(f)
        assertEquals(60, s.totalSeconds)
        assertEquals(VersionPlay(21_000, 20), s.perVersion["1.21.11"])
        assertEquals(VersionPlay(90_000, 40), s.perVersion["fabric-loader-0.16.14-1.21.11"])
        assertEquals(listOf("fabric-loader-0.16.14-1.21.11", "1.21.11"), s.recent().map { it.first })
    }

    @Test fun oldStatsFileStillShowsTheLastVersion() {
        val s = PlayStats.parse("total=600\nlast=5000\nversion=1.21.11\n")
        assertEquals(VersionPlay(5000, 600), s.perVersion["1.21.11"])
    }

    @Test fun lastPlayedListsPlayedFirstThenInstalledAndSkipsRemoved() {
        val s = PlayStats(perVersion = mapOf("a" to VersionPlay(10, 60), "gone" to VersionPlay(99, 5), "b" to VersionPlay(50, 0)))
        val rows = lastPlayedRows(s, listOf("a", "b", "c", "d"))
        assertEquals(listOf("b", "a", "c"), rows.map { it.first })
        assertEquals(null, rows[2].second)
        assertTrue(lastPlayedRows(PlayStats(), emptyList()).isEmpty())
    }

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
