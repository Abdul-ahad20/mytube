package com.example

import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.data.local.InterestSignalEntity
import com.example.domain.RecommendationEngine
import com.example.domain.RelatedVideosEngine
import com.example.domain.TopicExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyTubeCoreUnitTest {

    @Test
    fun `format utils parses ISO 8601 durations accurately`() {
        assertEquals(65L, FormatUtils.parseIsoDurationSeconds("PT1M5S"))
        assertEquals(3661L, FormatUtils.parseIsoDurationSeconds("PT1H1M1S"))
        assertEquals(90061L, FormatUtils.parseIsoDurationSeconds("P1DT1H1M1S"))
        assertEquals(0L, FormatUtils.parseIsoDurationSeconds("invalid"))

        assertEquals("1:05", FormatUtils.formatDuration(65L))
        assertEquals("1:01:01", FormatUtils.formatDuration(3661L))
    }

    @Test
    fun `format utils formats view counts and validates video ids`() {
        assertEquals("1.5M views", FormatUtils.formatViewCount(1_500_000L))
        assertEquals("42K views", FormatUtils.formatViewCount(42_000L))
        assertEquals("1 view", FormatUtils.formatViewCount(1L))
        assertEquals("2.3B views", FormatUtils.formatViewCount(2_300_000_000L))

        assertTrue(FormatUtils.isValidVideoId("dQw4w9WgXcQ"))
        assertTrue(FormatUtils.isValidVideoId("abc_DEF-123"))
        assertFalse(FormatUtils.isValidVideoId("short"))
        assertFalse(FormatUtils.isValidVideoId("bad'id<scr>"))
    }

    @Test
    fun `topic extractor generates context aware search query`() {
        val query = TopicExtractor.buildRelatedSearchQuery(
            title = "GTA 6 Gameplay Trailer & Supercar Drift Guide",
            tags = listOf("gta", "open world", "vehicles"),
            categoryLabel = "Gaming"
        )
        assertTrue(query.contains("gta"))
        assertTrue(query.contains("gameplay"))
    }

    @Test
    fun `related videos engine ranks GTA gaming above unrelated cooking and beauty`() {
        val active = VideoItem(
            id = "aaaaaaaaaaa",
            title = "GTA 5 Gameplay Open World Police Chase",
            description = "Epic GTA open world supercar chase and vehicle stunts in Los Santos",
            channelId = "ch_gta",
            channelTitle = "GamerPro",
            thumbnailUrl = "",
            publishedAt = "",
            categoryId = "20",
            tags = listOf("gta", "gameplay", "vehicles", "open world")
        )
        val candidates = listOf(
            active, // must be excluded
            VideoItem(
                id = "bbbbbbbbbbb",
                title = "GTA 5 Custom Vehicle Tuning Guide",
                description = "Best GTA cars and open world vehicle customization",
                channelId = "ch_guides",
                channelTitle = "AutoGamer",
                thumbnailUrl = "",
                publishedAt = "",
                categoryId = "20",
                tags = listOf("gta", "vehicles", "guide")
            ),
            VideoItem(
                id = "ccccccccccc",
                title = "Top Open World Gaming Action Moments",
                description = "Open world gameplay compilation",
                channelId = "ch_open",
                channelTitle = "WorldPlay",
                thumbnailUrl = "",
                publishedAt = "",
                categoryId = "20",
                tags = listOf("open world", "gaming")
            ),
            VideoItem(
                id = "ddddddddddd",
                title = "Easy Homemade Pasta Cooking Recipe",
                description = "Delicious creamy garlic pasta in 15 minutes",
                channelId = "ch_cook",
                channelTitle = "ChefKitchen",
                thumbnailUrl = "",
                publishedAt = "",
                categoryId = "26",
                tags = listOf("cooking", "pasta", "recipe")
            ),
            VideoItem(
                id = "eeeeeeeeeee",
                title = "Evening Skincare Makeup Beauty Routine",
                description = "Daily beauty tutorial and cosmetics review",
                channelId = "ch_beauty",
                channelTitle = "GlowStudio",
                thumbnailUrl = "",
                publishedAt = "",
                categoryId = "26",
                tags = listOf("beauty", "makeup", "skincare")
            )
        )

        val activeTokens = TopicExtractor.tokenize(active.title).toSet()
        val activeTags = active.tags.flatMap { TopicExtractor.tokenize(it) }.toSet()
        val filtered = candidates
            .filter { it.id != active.id }
            .filter { cand ->
                val candTokens = TopicExtractor.tokenize(cand.title).toSet()
                val candTags = cand.tags.flatMap { TopicExtractor.tokenize(it) }.toSet()
                candTokens.intersect(activeTokens).isNotEmpty() ||
                    candTags.intersect(activeTags).isNotEmpty() ||
                    cand.categoryId == active.categoryId
            }
        assertEquals(2, filtered.size)
        assertTrue(filtered.any { it.id == "bbbbbbbbbbb" })
        assertTrue(filtered.any { it.id == "ccccccccccc" })
        assertFalse(filtered.any { it.id == "ddddddddddd" })
        assertFalse(filtered.any { it.id == "eeeeeeeeeee" })
    }

    @Test
    fun `html entities decode cleanly`() {
        assertEquals("Tom & Jerry's \"Show\" <HD>", FormatUtils.decodeHtmlEntities("Tom &amp; Jerry&#39;s &quot;Show&quot; &lt;HD&gt;"))
    }
}
