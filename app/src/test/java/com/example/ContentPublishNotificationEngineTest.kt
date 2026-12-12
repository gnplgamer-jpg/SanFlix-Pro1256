package com.example

import com.example.data.local.LocalAppPreferences
import com.example.data.model.EpisodeItem
import com.example.notifications.ContentPublishNotificationEngine
import com.example.notifications.PublishNotificationType
import com.example.notifications.PublishableContentSnapshot
import com.example.notifications.SanFlixNotificationConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentPublishNotificationEngineTest {

    @Test
    fun `all 5 content types generate exact required titles messages topics and event keys`() {
        val movieAlert = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "movies",
            docId = "mov_kalki",
            before = null,
            after = PublishableContentSnapshot(title = "Kalki 2898 AD", published = true)
        )
        assertNotNull(movieAlert)
        assertEquals(PublishNotificationType.NEW_MOVIE, movieAlert!!.type)
        assertEquals("🎬 New Movie Added!", movieAlert.title)
        assertEquals("Kalki 2898 AD is now available on SanFlix Pro. Watch Now!", movieAlert.message)
        assertEquals(SanFlixNotificationConstants.TOPIC_NEW_MOVIES, movieAlert.type.topic)
        assertEquals("movie_mov_kalki", movieAlert.eventKey)

        val seriesAlert = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "web_series",
            docId = "ser_mirzapur",
            before = null,
            after = PublishableContentSnapshot(
                title = "Mirzapur",
                published = true,
                seasonsCount = 1,
                episodes = listOf(EpisodeItem(season = 1, number = 1, title = "Ep 1"))
            )
        )
        assertNotNull(seriesAlert)
        assertEquals(PublishNotificationType.NEW_SERIES, seriesAlert!!.type)
        assertEquals("🍿 New Series Released!", seriesAlert.title)
        assertEquals("Discover Mirzapur. Start watching today!", seriesAlert.message)
        assertEquals(SanFlixNotificationConstants.TOPIC_SERIES_EPISODES, seriesAlert.type.topic)
        assertEquals("series_ser_mirzapur", seriesAlert.eventKey)

        val episodeAlert = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "web_series",
            docId = "ser_mirzapur",
            before = PublishableContentSnapshot(
                title = "Mirzapur",
                published = true,
                seasonsCount = 1,
                episodes = listOf(EpisodeItem(season = 1, number = 1, title = "Ep 1"))
            ),
            after = PublishableContentSnapshot(
                title = "Mirzapur",
                published = true,
                seasonsCount = 1,
                episodes = listOf(
                    EpisodeItem(season = 1, number = 1, title = "Ep 1"),
                    EpisodeItem(season = 1, number = 2, title = "Ep 2")
                )
            )
        )
        assertNotNull(episodeAlert)
        assertEquals(PublishNotificationType.NEW_EPISODE, episodeAlert!!.type)
        assertEquals("🔥 New Episode Available!", episodeAlert.title)
        assertEquals("A new episode of Mirzapur is waiting for you!", episodeAlert.message)
        assertEquals(1, episodeAlert.seasonNumber)
        assertEquals(2, episodeAlert.episodeNumber)
        assertEquals("episode_ser_mirzapur_s1_e2", episodeAlert.eventKey)

        val seasonAlert = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "web_series",
            docId = "ser_mirzapur",
            before = PublishableContentSnapshot(
                title = "Mirzapur",
                published = true,
                seasonsCount = 1,
                episodes = listOf(EpisodeItem(season = 1, number = 1, title = "Ep 1"))
            ),
            after = PublishableContentSnapshot(
                title = "Mirzapur",
                published = true,
                seasonsCount = 2,
                episodes = listOf(
                    EpisodeItem(season = 1, number = 1, title = "Ep 1"),
                    EpisodeItem(season = 2, number = 1, title = "S2 Ep 1")
                )
            )
        )
        assertNotNull(seasonAlert)
        assertEquals(PublishNotificationType.NEW_SEASON, seasonAlert!!.type)
        assertEquals("✨ New Season Released!", seasonAlert.title)
        assertEquals("Mirzapur is back with a brand-new season!", seasonAlert.message)
        assertEquals(2, seasonAlert.seasonNumber)
        assertEquals("season_ser_mirzapur_s2", seasonAlert.eventKey)

        val liveAlert = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "live_tv",
            docId = "live_star_sports_1",
            before = null,
            after = PublishableContentSnapshot(title = "Star Sports 1", published = true)
        )
        assertNotNull(liveAlert)
        assertEquals(PublishNotificationType.NEW_LIVE_TV, liveAlert!!.type)
        assertEquals("📺 New Live TV Channel!", liveAlert.title)
        assertEquals("Star Sports 1 is now available on SanFlix Pro. Watch Live!", liveAlert.message)
        assertEquals(SanFlixNotificationConstants.TOPIC_LIVE_TV, liveAlert.type.topic)
        assertEquals("live_tv_live_star_sports_1", liveAlert.eventKey)
    }

    @Test
    fun `drafts and plain edits on existing published content never trigger notifications`() {
        assertNull(
            ContentPublishNotificationEngine.detectPublishEvent(
                collection = "movies",
                docId = "mov_draft",
                before = null,
                after = PublishableContentSnapshot(title = "Unpublished Draft", published = false)
            )
        )

        assertNull(
            ContentPublishNotificationEngine.detectPublishEvent(
                collection = "movies",
                docId = "mov_existing",
                before = PublishableContentSnapshot(title = "Old Title", published = true),
                after = PublishableContentSnapshot(title = "Updated Title", published = true)
            )
        )

        assertNull(
            ContentPublishNotificationEngine.detectPublishEvent(
                collection = "live_tv",
                docId = "live_existing",
                before = PublishableContentSnapshot(title = "9XM", published = true),
                after = PublishableContentSnapshot(title = "9XM HD", published = true)
            )
        )

        assertNull(
            ContentPublishNotificationEngine.detectPublishEvent(
                collection = "web_series",
                docId = "ser_existing",
                before = PublishableContentSnapshot(
                    title = "Panchayat",
                    published = true,
                    seasonsCount = 2,
                    episodes = listOf(EpisodeItem(season = 2, number = 1, title = "Ep 1"))
                ),
                after = PublishableContentSnapshot(
                    title = "Panchayat (4K)",
                    published = true,
                    seasonsCount = 2,
                    episodes = listOf(EpisodeItem(season = 2, number = 1, title = "Ep 1 Fixed URL"))
                )
            )
        )

        val promoted = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "movies",
            docId = "mov_draft",
            before = PublishableContentSnapshot(title = "Ready Movie", published = false),
            after = PublishableContentSnapshot(title = "Ready Movie", published = true)
        )
        assertNotNull(promoted)
        assertEquals("movie_mov_draft", promoted!!.eventKey)
    }

    @Test
    fun `user notification preferences and deep link type mapping work for all categories`() {
        val allOn = LocalAppPreferences(
            pushNotificationsEnabled = true,
            notifyNewMovies = true,
            notifySeriesAndEpisodes = true,
            notifyLiveTvUpdates = true,
            notifyAppUpdates = true
        )
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_MOVIE", allOn))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_SERIES", allOn))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_EPISODE", allOn))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_SEASON", allOn))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_LIVE_TV", allOn))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("APP_UPDATE", allOn))

        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_MOVIE", allOn.copy(notifyNewMovies = false)))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_EPISODE", allOn.copy(notifySeriesAndEpisodes = false)))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_SEASON", allOn.copy(notifySeriesAndEpisodes = false)))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_LIVE_TV", allOn.copy(notifyLiveTvUpdates = false)))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("APP_UPDATE", allOn.copy(notifyAppUpdates = false)))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_MOVIE", allOn.copy(pushNotificationsEnabled = false)))

        assertEquals(SanFlixNotificationConstants.TYPE_MOVIE, ContentPublishNotificationEngine.resolveDeepLinkType("NEW_MOVIE"))
        assertEquals(SanFlixNotificationConstants.TYPE_SERIES, ContentPublishNotificationEngine.resolveDeepLinkType("NEW_SERIES"))
        assertEquals(SanFlixNotificationConstants.TYPE_EPISODE, ContentPublishNotificationEngine.resolveDeepLinkType("NEW_EPISODE"))
        assertEquals(SanFlixNotificationConstants.TYPE_SEASON, ContentPublishNotificationEngine.resolveDeepLinkType("NEW_SEASON"))
        assertEquals(SanFlixNotificationConstants.TYPE_LIVE_TV, ContentPublishNotificationEngine.resolveDeepLinkType("NEW_LIVE_TV"))
        assertEquals(SanFlixNotificationConstants.TYPE_APP_UPDATE, ContentPublishNotificationEngine.resolveDeepLinkType("APP_UPDATE"))
    }
}
