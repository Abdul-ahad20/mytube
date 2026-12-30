package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.VideoItem
import com.example.data.local.InterestSignalEntity
import com.example.data.local.MyTubeDatabase
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.WatchHistoryEntity
import com.example.domain.RecommendationEngine
import com.example.domain.RelatedVideosEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: MyTubeDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MyTubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name resource is MyTube`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("MyTube", context.getString(R.string.app_name))
    }

    @Test
    fun `search history persists and deletes individual entries`() = runTest {
        val dao = database.searchHistoryDao()
        dao.upsert(SearchHistoryEntity("kotlin", "Kotlin", 100L))
        dao.upsert(SearchHistoryEntity("gta 6", "GTA 6", 200L))

        val list = dao.observeRecent(10).first()
        assertEquals(2, list.size)
        assertEquals("GTA 6", list[0].query)

        dao.deleteByNormalizedQuery("gta 6")
        val afterDelete = dao.observeRecent(10).first()
        assertEquals(1, afterDelete.size)
        assertEquals("Kotlin", afterDelete[0].query)

        dao.clearAll()
        assertTrue(dao.observeRecent(10).first().isEmpty())
    }

    @Test
    fun `watch history updates continue watching position cleanly`() = runTest {
        val dao = database.watchHistoryDao()
        dao.upsert(
            WatchHistoryEntity(
                videoId = "dQw4w9WgXcQ",
                title = "Sample Video",
                description = "Desc",
                channelId = "ch1",
                channelTitle = "Channel",
                thumbnailUrl = "",
                publishedAt = "",
                viewCount = 1000L,
                durationSeconds = 600L,
                categoryId = "28",
                tagsJoined = "tech",
                positionSeconds = 180L,
                watchCount = 1,
                lastWatchedAt = 1000L
            )
        )
        dao.updatePosition("dQw4w9WgXcQ", 240L, 2000L)
        val entry = dao.getEntry("dQw4w9WgXcQ")
        assertEquals(240L, entry?.positionSeconds)
    }

    @Test
    fun `recommendation engine boosts preferred category and respects not interested`() {
        val engine = RecommendationEngine(
            personalizationDao = database.personalizationDao(),
            watchHistoryDao = database.watchHistoryDao()
        )
        val now = System.currentTimeMillis()
        val signals = listOf(
            InterestSignalEntity("cat:20", "category", "Gaming", 10.0, now),
            InterestSignalEntity("topic:gta", "topic", "gta", 6.0, now)
        )
        val candidates = listOf(
            VideoItem("v1aaaaaaaaa", "GTA Gameplay Review", "", "ch1", "G1", "", "", 1000, categoryId = "20"),
            VideoItem("v2bbbbbbbbb", "Cooking Soup Recipe", "", "ch2", "C1", "", "", 50000, categoryId = "26"),
            VideoItem("v3ccccccccc", "Blocked Gaming Clip", "", "ch3", "G2", "", "", 99999, categoryId = "20")
        )
        val ranked = engine.rankCandidates(
            candidates = candidates,
            signals = signals,
            blockedIds = setOf("v3ccccccccc"),
            recentlyWatchedIds = emptySet(),
            maxItems = 10,
            nowMillis = now
        )
        assertEquals("v1aaaaaaaaa", ranked.first().id)
        assertFalse(ranked.any { it.id == "v3ccccccccc" })
    }

    @Test
    fun `recommendation engine boosts explicitly selected interests`() {
        val engine = RecommendationEngine(
            personalizationDao = database.personalizationDao(),
            watchHistoryDao = database.watchHistoryDao()
        )
        val candidates = listOf(
            VideoItem("news1111111", "Global Headlines Today", "", "ch1", "NewsNet", "", "", 5000, categoryId = "25"),
            VideoItem("music222222", "Top Chart Song", "", "ch2", "MusicHub", "", "", 500000, categoryId = "10")
        )
        val ranked = engine.rankCandidates(
            candidates = candidates,
            signals = emptyList(),
            blockedIds = emptySet(),
            recentlyWatchedIds = emptySet(),
            selectedInterestIds = setOf("news")
        )
        assertEquals("news1111111", ranked.first().id)
    }

    @Test
    fun `related videos engine uses real scoring and filters unrelated items`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = (context.applicationContext as MyTubeApplication).container
        val engine = RelatedVideosEngine(container.youTubeRepository, database.personalizationDao())
        val active = VideoItem(
            id = "aaaaaaaaaaa",
            title = "GTA 5 Gameplay Police Chase",
            description = "Open world vehicles",
            channelId = "ch_gta",
            channelTitle = "GamerPro",
            thumbnailUrl = "",
            publishedAt = "",
            categoryId = "20",
            tags = listOf("gta", "gameplay", "vehicles")
        )
        val candidates = listOf(
            active,
            VideoItem("bbbbbbbbbbb", "GTA 5 Supercar Vehicle Stunts", "", "ch_2", "Stunt", "", "", 10000, categoryId = "20", tags = listOf("gta", "vehicles")),
            VideoItem("ccccccccccc", "Easy Cake Baking Tutorial", "", "ch_cook", "Baker", "", "", 500000, categoryId = "26", tags = listOf("baking", "cake"))
        )
        val result = engine.rankRelated(active, candidates)
        assertEquals(1, result.size)
        assertEquals("bbbbbbbbbbb", result.first().id)
    }

    @Test
    fun `video item classifies under 5 minutes as short form`() {
        val shortVideo = VideoItem("s1111111111", "Quick Tip", "", "c1", "Ch", "", "", durationSeconds = 59L)
        val fourMinVideo = VideoItem("s2222222222", "Mini Clip", "", "c1", "Ch", "", "", durationSeconds = 299L)
        val fiveMinVideo = VideoItem("l1111111111", "Full Video", "", "c1", "Ch", "", "", durationSeconds = 300L)
        val liveStream = VideoItem("live1111111", "Live Now", "", "c1", "Ch", "", "", durationSeconds = 0L, isLive = true)

        assertTrue(shortVideo.isShortForm)
        assertFalse(shortVideo.isLongForm)
        assertTrue(fourMinVideo.isShortForm)
        assertFalse(fourMinVideo.isLongForm)
        assertFalse(fiveMinVideo.isShortForm)
        assertTrue(fiveMinVideo.isLongForm)
        assertFalse(liveStream.isShortForm)
        assertTrue(liveStream.isLongForm)
    }

    @Test
    fun `recommendation and related engines exclude under 5 minute videos from normal feeds`() {
        val recEngine = RecommendationEngine(database.personalizationDao(), database.watchHistoryDao())
        val shortClip = VideoItem("short111111", "GTA 5 Short Clip", "", "ch1", "Gamer", "", "", 500000, durationSeconds = 45L, categoryId = "20", tags = listOf("gta"))
        val longVideo = VideoItem("long1111111", "GTA 5 Full Gameplay", "", "ch2", "Gamer2", "", "", 10000, durationSeconds = 900L, categoryId = "20", tags = listOf("gta"))
        val recRanked = recEngine.rankCandidates(
            candidates = listOf(shortClip, longVideo),
            signals = emptyList(),
            blockedIds = emptySet(),
            recentlyWatchedIds = emptySet()
        )
        assertEquals(listOf("long1111111"), recRanked.map { it.id })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = (context.applicationContext as MyTubeApplication).container
        val relatedEngine = RelatedVideosEngine(container.youTubeRepository, database.personalizationDao())
        val activeLong = VideoItem("active11111", "GTA 5 Long Walkthrough", "", "ch3", "Gamer3", "", "", 20000, durationSeconds = 1200L, categoryId = "20", tags = listOf("gta"))
        val relRanked = relatedEngine.rankRelated(activeLong, listOf(activeLong, shortClip, longVideo))
        assertEquals(listOf("long1111111"), relRanked.map { it.id })
    }

    @Test
    fun `shorts ranking boosts user interests avoids repeats and excludes long videos`() {
        val recEngine = RecommendationEngine(database.personalizationDao(), database.watchHistoryDao())
        val now = System.currentTimeMillis()
        val signals = listOf(
            InterestSignalEntity("cat:20", "category", "Gaming", 8.0, now),
            InterestSignalEntity("ch:fav_ch", "channel", "FavGamer", 6.0, now)
        )
        val seenFavShort = VideoItem("short_seen1", "GTA Trick Shot", "", "fav_ch", "FavGamer", "", "", 50000, durationSeconds = 40L, categoryId = "20")
        val freshFavShort = VideoItem("short_fresh", "GTA Speedrun Clip", "", "fav_ch", "FavGamer", "", "", 12000, durationSeconds = 55L, categoryId = "20")
        val otherShort = VideoItem("short_other", "Random Cooking Tip", "", "ch_cook", "Cook", "", "", 900000, durationSeconds = 30L, categoryId = "26")
        val longGaming = VideoItem("long_gaming", "Full GTA Walkthrough", "", "fav_ch", "FavGamer", "", "", 100000, durationSeconds = 600L, categoryId = "20")
        val nonEmbeddable = VideoItem("short_block", "Blocked Short", "", "fav_ch", "FavGamer", "", "", 90000, durationSeconds = 30L, categoryId = "20", isEmbeddable = false)

        val ranked = recEngine.rankShortsCandidates(
            candidates = listOf(seenFavShort, freshFavShort, otherShort, longGaming, nonEmbeddable),
            signals = signals,
            blockedIds = emptySet(),
            seenShortIds = setOf("short_seen1"),
            recentlyWatchedIds = emptySet(),
            nowMillis = now
        )

        assertFalse(ranked.any { it.id == "long_gaming" })
        assertFalse(ranked.any { it.id == "short_block" })
        assertEquals("short_fresh", ranked.first().id)
        assertTrue(ranked.indexOfFirst { it.id == "short_fresh" } < ranked.indexOfFirst { it.id == "short_seen1" })
    }
}
