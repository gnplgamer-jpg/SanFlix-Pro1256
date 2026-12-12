package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalAppPreferences
import com.example.data.local.LocalPreferencesStore
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object SanFlixNotificationConstants {
    const val GLOBAL_TOPIC = "sanflix_all_users"
    const val TOPIC_NEW_MOVIES = "sanflix_new_movies"
    const val TOPIC_SERIES_EPISODES = "sanflix_series_episodes"
    const val TOPIC_LIVE_TV = "sanflix_live_tv"
    const val TOPIC_APP_UPDATES = "sanflix_app_updates"

    const val CHANNEL_ID = "sanflix_youtube_alerts_v2"
    const val CHANNEL_NAME = "SanFlix Pro Alerts & Releases"
    const val CHANNEL_DESC = "Automatic notifications for new movies, web series, episodes, seasons, Live TV, and app updates"

    const val EXTRA_DEEP_LINK_TYPE = "sanflix_deep_link_type"
    const val EXTRA_DEEP_LINK_ID = "sanflix_deep_link_id"
    const val EXTRA_DEEP_LINK_SEASON = "sanflix_deep_link_season"
    const val EXTRA_DEEP_LINK_EPISODE = "sanflix_deep_link_episode"
    const val EXTRA_EVENT_KEY = "sanflix_event_key"

    const val TYPE_MOVIE = "movie"
    const val TYPE_SERIES = "series"
    const val TYPE_EPISODE = "episode"
    const val TYPE_SEASON = "season"
    const val TYPE_LIVE_TV = "live_tv"
    const val TYPE_APP_UPDATE = "app_update"
}

object NotificationTopicManager {
    private const val TAG = "SanFlixFCM"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(SanFlixNotificationConstants.CHANNEL_ID)
            if (existing == null) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val channel = NotificationChannel(
                    SanFlixNotificationConstants.CHANNEL_ID,
                    SanFlixNotificationConstants.CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = SanFlixNotificationConstants.CHANNEL_DESC
                    enableLights(true)
                    lightColor = android.graphics.Color.RED
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(true)
                    setSound(soundUri, audioAttributes)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncGlobalTopicSubscription(enabled: Boolean) {
        syncTopic(SanFlixNotificationConstants.GLOBAL_TOPIC, enabled)
    }

    /**
     * Keeps all 4 category FCM topics + global topic strictly synchronized with user settings.
     */
    fun syncPreferenceTopics(prefs: LocalAppPreferences) {
        val master = prefs.pushNotificationsEnabled
        syncTopic(SanFlixNotificationConstants.GLOBAL_TOPIC, master)
        syncTopic(SanFlixNotificationConstants.TOPIC_NEW_MOVIES, master && prefs.notifyNewMovies)
        syncTopic(SanFlixNotificationConstants.TOPIC_SERIES_EPISODES, master && prefs.notifySeriesAndEpisodes)
        syncTopic(SanFlixNotificationConstants.TOPIC_LIVE_TV, master && prefs.notifyLiveTvUpdates)
        syncTopic(SanFlixNotificationConstants.TOPIC_APP_UPDATES, master && prefs.notifyAppUpdates)
    }

    private fun syncTopic(topic: String, subscribe: Boolean) {
        val firebaseInitialized = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!firebaseInitialized) {
            Log.d(TAG, "FCM topic sync skipped ($topic): FirebaseApp not initialized")
            return
        }
        try {
            val messaging = FirebaseMessaging.getInstance()
            if (subscribe) {
                messaging.subscribeToTopic(topic)
                    .addOnSuccessListener { Log.i(TAG, "Subscribed to FCM topic: $topic") }
                    .addOnFailureListener { err -> Log.w(TAG, "Subscribe notice ($topic): ${err.message}") }
            } else {
                messaging.unsubscribeFromTopic(topic)
                    .addOnSuccessListener { Log.i(TAG, "Unsubscribed from FCM topic: $topic") }
                    .addOnFailureListener { err -> Log.w(TAG, "Unsubscribe notice ($topic): ${err.message}") }
            }
        } catch (e: Exception) {
            Log.w(TAG, "FCM topic sync skipped ($topic): ${e.message}")
        }
    }

    /**
     * Renders the existing original SanFlix Pro launcher icon (`R.mipmap.ic_launcher`)
     * into a crisp bitmap for native Android notification branding without creating any new logo.
     */
    internal fun loadOriginalLauncherIconBitmap(context: Context): Bitmap? {
        return try {
            val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher) ?: return null
            val sizePx = 192
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (e: Exception) {
            Log.w(TAG, "Could not render launcher icon bitmap: ${e.message}")
            null
        }
    }

    suspend fun showYouTubeStyleAlert(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        posterUrl: String,
        deepLinkType: String,
        targetId: String,
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        eventKey: String = "",
        categoryLabel: String = ""
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        val bitmap = withContext(Dispatchers.IO) {
            if (posterUrl.startsWith("http://") || posterUrl.startsWith("https://")) {
                downloadBitmapSafely(posterUrl)
            } else {
                null
            }
        }
        return showSystemAlert(
            context = context,
            notificationId = notificationId,
            title = title,
            body = body,
            posterBitmap = bitmap,
            deepLinkType = deepLinkType,
            targetId = targetId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            eventKey = eventKey,
            categoryLabel = categoryLabel
        )
    }

    fun showSystemAlert(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        posterBitmap: Bitmap?,
        deepLinkType: String,
        targetId: String,
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        eventKey: String = "",
        categoryLabel: String = ""
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val normalizedType = deepLinkType.lowercase()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_TYPE, normalizedType)
            putExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_ID, targetId)
            if (seasonNumber > 0) {
                putExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_SEASON, seasonNumber)
            }
            if (episodeNumber > 0) {
                putExtra(SanFlixNotificationConstants.EXTRA_DEEP_LINK_EPISODE, episodeNumber)
            }
            if (eventKey.isNotBlank()) {
                putExtra(SanFlixNotificationConstants.EXTRA_EVENT_KEY, eventKey)
            }
        }

        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val laterIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DISMISS_LATER
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val laterPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 10_000,
            laterIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subBadge = categoryLabel.ifBlank { "SanFlix Pro" }
        val isAppUpdate = normalizedType.contains("update")
        val primaryActionLabel = if (isAppUpdate) "UPDATE NOW" else "WATCH NOW"
        val originalAppIconBitmap = loadOriginalLauncherIconBitmap(context)

        val builder = NotificationCompat.Builder(context, SanFlixNotificationConstants.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setLargeIcon(originalAppIconBitmap ?: posterBitmap)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(subBadge)
            .setColor(0xFFE50914.toInt())
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, primaryActionLabel, openPendingIntent)

        if (!isAppUpdate) {
            builder.addAction(0, "LATER", laterPendingIntent)
        }

        if (posterBitmap != null) {
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(posterBitmap)
                    .bigLargeIcon(originalAppIconBitmap)
                    .setBigContentTitle(title)
                    .setSummaryText(body)
            )
        } else {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission missing: ${se.message}")
            false
        }
    }

    internal fun downloadBitmapSafely(urlString: String): Bitmap? {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
                doInput = true
                setRequestProperty("User-Agent", BROWSER_UA)
                setRequestProperty("Accept", "image/*,*/*;q=0.8")
                connect()
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val raw = conn.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
            conn.disconnect()
            if (raw == null) return null
            val maxDim = 1024
            if (raw.width > maxDim || raw.height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
                val scaledW = (raw.width * scale).toInt().coerceAtLeast(1)
                val scaledH = (raw.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, scaledW, scaledH, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not load notification poster bitmap: ${e.message}")
            null
        }
    }
}

class SanFlixMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "SanFlixFCM"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "FCM token refreshed")
        val prefs = runCatching {
            runBlocking { LocalPreferencesStore(applicationContext).preferencesFlow.first() }
        }.getOrDefault(LocalAppPreferences())
        NotificationTopicManager.syncPreferenceTopics(prefs)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val title = data["title"]
            ?: remoteMessage.notification?.title
            ?: "SanFlix Pro"
        val body = data["body"]
            ?: data["message"]
            ?: remoteMessage.notification?.body
            ?: "New content is now available on SanFlix Pro."
        val posterUrl = data["poster_url"]
            ?: data["image_url"]
            ?: remoteMessage.notification?.imageUrl?.toString()
            ?: ""
        val rawType = data["type"]
            ?: data["category"]
            ?: SanFlixNotificationConstants.TYPE_MOVIE
        val targetId = data["target_id"]
            ?: data["movie_id"]
            ?: ""
        val seasonNumber = data["season_number"]?.toIntOrNull() ?: 0
        val episodeNumber = data["episode_number"]?.toIntOrNull() ?: 0
        val eventKey = data["event_key"]?.trim().orEmpty()
            .ifBlank { "${rawType.lowercase()}_${targetId.ifBlank { title }}_s${seasonNumber}_e${episodeNumber}" }

        // Respect user notification category preferences & prevent duplicate delivery
        val prefsStore = LocalPreferencesStore(applicationContext)
        val shouldDeliver = runBlocking {
            val prefs = prefsStore.preferencesFlow.first()
            if (!ContentPublishNotificationEngine.isCategoryAllowed(rawType, prefs)) {
                Log.i(TAG, "Suppressed FCM alert ($rawType) due to user preference")
                false
            } else {
                prefsStore.tryClaimNotifiedEventKey(eventKey)
            }
        }
        if (!shouldDeliver) return

        val bitmap = if (posterUrl.startsWith("http://") || posterUrl.startsWith("https://")) {
            NotificationTopicManager.downloadBitmapSafely(posterUrl)
        } else {
            null
        }

        val notifId = eventKey.hashCode()
        val resolvedDeepLinkType = ContentPublishNotificationEngine.resolveDeepLinkType(rawType)
        NotificationTopicManager.showSystemAlert(
            context = applicationContext,
            notificationId = notifId,
            title = title,
            body = body,
            posterBitmap = bitmap,
            deepLinkType = resolvedDeepLinkType,
            targetId = targetId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            eventKey = eventKey
        )
    }
}
