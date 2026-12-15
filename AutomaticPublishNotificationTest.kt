package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalAppPreferences
import com.example.data.local.LocalPreferencesStore
import com.example.data.model.EpisodeItem
import com.example.notifications.ContentPublishNotificationEngine
import com.example.notifications.NotificationActionReceiver
import com.example.notifications.NotificationTopicManager
import com.example.notifications.PublishNotificationType
import com.example.notifications.PublishableContentSnapshot
import com.example.notifications.SanFlixNotificationConstants
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutomaticPublishNotificationTest {

    private lateinit var app: Application
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
    }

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
        val draftMovie = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "movies",
            docId = "mov_draft",
            before = null,
            after = PublishableContentSnapshot(title = "Unpublished Draft", published = false)
        )
        assertNull(draftMovie)

        val editedMovie = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "movies",
            docId = "mov_existing",
            before = PublishableContentSnapshot(title = "Old Title", published = true),
            after = PublishableContentSnapshot(title = "Updated Title", published = true)
        )
        assertNull(editedMovie)

        val editedLive = ContentPublishNotificationEngine.detectPublishEvent(
            collection = "live_tv",
            docId = "live_existing",
            before = PublishableContentSnapshot(title = "9XM", published = true),
            after = PublishableContentSnapshot(title = "9XM HD", published = true)
        )
        assertNull(editedLive)

        val editedSeriesMeta = ContentPublishNotificationEngine.detectPublishEvent(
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
        assertNull(editedSeriesMeta)

        // Promoting draft -> published triggers once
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
    fun `native notification uses original launcher icon has WATCH NOW deep link and LATER dismisses cleanly`() {
        val launcherBitmap = NotificationTopicManager.loadOriginalLauncherIconBitmap(app)
        assertNotNull("Original SanFlix Pro launcher icon bitmap must load", launcherBitmap)

        val notifId = "episode_ser_42_s2_e5".hashCode()
        val posted = NotificationTopicManager.showSystemAlert(
            context = app,
            notificationId = notifId,
            title = "🔥 New Episode Available!",
            body = "A new episode of Kota Factory is waiting for you!",
            posterBitmap = null,
            deepLinkType = SanFlixNotificationConstants.TYPE_EPISODE,
            targetId = "ser_42",
            seasonNumber = 2,
            episodeNumber = 5,
            eventKey = "episode_ser_42_s2_e5"
        )
        assertTrue(posted)

        val shadowNm = Shadows.shadowOf(notificationManager)
        assertEquals(1, shadowNm.allNotifications.size)
        val notification = shadowNm.getNotification(notifId)
        assertNotNull(notification)

        assertEquals("🔥 New Episode Available!", notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(
            "A new episode of Kota Factory is waiting for you!",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        )
        assertEquals("SanFlix Pro", notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString())
        assertNotNull("Large icon must use existing original launcher icon", notification.getLargeIcon())

        val actions = notification.actions ?: emptyArray()
        assertEquals(2, actions.size)
        assertEquals("WATCH NOW", actions[0].title.toString())
        assertEquals("LATER", actions[1].title.toString())

        // Verify WATCH NOW deep link routes directly to exact series + season + episode
        val watchIntent = Shadows.shadowOf(actions[0].actionIntent).savedIntent
        assertEquals(SanFlixNotificationConstants.TYPE_EPISODE, watchIntent.getStringExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_TYPE))
        assertEquals("ser_42", watchIntent.getStringExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_ID))
        assertEquals(2, watchIntent.getIntExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_SEASON, 0))
        assertEquals(5, watchIntent.getIntExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_EPISODE, 0))
        assertEquals("episode_ser_42_s2_e5", watchIntent.getStringExtra(SanFlixNotificationConstants.EXTRA_EVENT_KEY))

        // Verify LATER action broadcast cleanly dismisses notification
        val laterIntent: Intent = Shadows.shadowOf(actions[1].actionIntent).savedIntent
        assertEquals(NotificationActionReceiver.ACTION_DISMISS_LATER, laterIntent.action)
        assertEquals(notifId, laterIntent.getIntExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, -1))

        NotificationActionReceiver().onReceive(app, laterIntent)
        assertNull("LATER action must cancel the posted notification", shadowNm.getNotification(notifId))
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun `duplicate event keys are atomically blocked by LocalPreferencesStore`() = runBlocking {
        val store = LocalPreferencesStore(app)
        val uniqueKey = "movie_dedupe_test_${System.nanoTime()}"
        val firstClaim = store.tryClaimNotifiedEventKey(uniqueKey)
        val secondClaim = store.tryClaimNotifiedEventKey(uniqueKey)
        assertTrue("First claim must succeed", firstClaim)
        assertFalse("Duplicate / retried claim must be rejected", secondClaim)
    }

    @Test
    fun `user notification category preferences strictly filter all 4 alert categories`() {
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

        val moviesOff = allOn.copy(notifyNewMovies = false)
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_MOVIE", moviesOff))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_EPISODE", moviesOff))

        val seriesOff = allOn.copy(notifySeriesAndEpisodes = false)
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_SERIES", seriesOff))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_EPISODE", seriesOff))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_SEASON", seriesOff))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_LIVE_TV", seriesOff))

        val liveOff = allOn.copy(notifyLiveTvUpdates = false)
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_LIVE_TV", liveOff))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("APP_UPDATE", liveOff))

        val updatesOff = allOn.copy(notifyAppUpdates = false)
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("APP_UPDATE", updatesOff))
        assertTrue(ContentPublishNotificationEngine.isCategoryAllowed("NEW_MOVIE", updatesOff))

        val masterOff = allOn.copy(pushNotificationsEnabled = false)
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_MOVIE", masterOff))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_SERIES", masterOff))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("NEW_LIVE_TV", masterOff))
        assertFalse(ContentPublishNotificationEngine.isCategoryAllowed("APP_UPDATE", masterOff))
    }
}
