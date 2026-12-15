package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Callback bridge connecting lock-screen / notification shade media controls
 * directly to the active SanFlixPlaybackController.
 */
object SanFlixAudioBridge {
    interface Listener {
        fun onNotificationTogglePlayPause()
        fun onNotificationRewind10s()
        fun onNotificationStop()
    }

    @Volatile
    var listener: Listener? = null
}

/**
 * Play-policy compliant Foreground Service (foregroundServiceType="mediaPlayback")
 * that keeps SanFlix Audio Mode running smoothly in the background and with the
 * phone screen turned OFF, with lock-screen Play/Pause/Stop controls.
 */
class SanFlixAudioService : Service() {

    companion object {
        private const val TAG = "SanFlixAudioService"
        private const val CHANNEL_ID = "sanflix_background_audio_v1"
        private const val NOTIFICATION_ID = 4109

        const val ACTION_START_OR_UPDATE = "com.example.player.ACTION_START_OR_UPDATE"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.player.ACTION_TOGGLE_PLAY_PAUSE"
        const val ACTION_REWIND_10S = "com.example.player.ACTION_REWIND_10S"
        const val ACTION_STOP = "com.example.player.ACTION_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"
        private const val EXTRA_IS_LIVE = "extra_is_live"
        private const val EXTRA_SLEEP_LABEL = "extra_sleep_label"

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean,
            isLive: Boolean,
            sleepTimerLabel: String = ""
        ) {
            try {
                val appCtx = context.applicationContext
                val intent = Intent(appCtx, SanFlixAudioService::class.java).apply {
                    action = ACTION_START_OR_UPDATE
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_SUBTITLE, subtitle)
                    putExtra(EXTRA_IS_PLAYING, isPlaying)
                    putExtra(EXTRA_IS_LIVE, isLive)
                    putExtra(EXTRA_SLEEP_LABEL, sleepTimerLabel)
                }
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (err: Exception) {
                Log.w(TAG, "Unable to start foreground audio service: ${err.message}")
            }
        }

        fun stop(context: Context) {
            try {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, SanFlixAudioService::class.java)
                )
            } catch (_: Exception) {
            }
        }
    }

    private var currentTitle: String = "SanFlix Audio Mode"
    private var currentSubtitle: String = "Playing in background"
    private var currentIsPlaying: Boolean = true
    private var currentIsLive: Boolean = false
    private var currentSleepLabel: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                SanFlixAudioBridge.listener?.onNotificationTogglePlayPause()
                return START_NOT_STICKY
            }
            ACTION_REWIND_10S -> {
                SanFlixAudioBridge.listener?.onNotificationRewind10s()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                SanFlixAudioBridge.listener?.onNotificationStop()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                currentTitle = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { currentTitle }
                currentSubtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty()
                currentIsPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true
                currentIsLive = intent?.getBooleanExtra(EXTRA_IS_LIVE, false) ?: false
                currentSleepLabel = intent?.getStringExtra(EXTRA_SLEEP_LABEL).orEmpty()

                val notification = buildNotification()
                try {
                    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    } else {
                        0
                    }
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                } catch (err: Exception) {
                    Log.w(TAG, "startForeground failed: ${err.message}")
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing if Audio Mode is actively playing, otherwise clean up
        if (!currentIsPlaying) {
            stopForegroundCompat()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopForegroundCompat()
        super.onDestroy()
    }

    private fun stopForegroundCompat() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "SanFlix Background Audio",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controls for Audio-Only & screen-off background playback"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, SanFlixAudioService::class.java).setAction(ACTION_TOGGLE_PLAY_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val rewindIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, SanFlixAudioService::class.java).setAction(ACTION_REWIND_10S),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            103,
            Intent(this, SanFlixAudioService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = buildString {
            append(if (currentIsPlaying) "Audio Mode Active" else "Paused")
            if (currentSubtitle.isNotBlank()) {
                append(" • ")
                append(currentSubtitle)
            }
            if (currentSleepLabel.isNotBlank()) {
                append(" • Timer ")
                append(currentSleepLabel)
            }
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(currentTitle)
            .setContentText(statusText)
            .setSubText(if (currentIsLive) "LIVE AUDIO" else "BACKGROUND AUDIO")
            .setContentIntent(contentPendingIntent)
            .setOngoing(currentIsPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (!currentIsLive) {
            builder.addAction(
                android.R.drawable.ic_media_rew,
                "-10s",
                rewindIntent
            )
        }
        builder.addAction(
            if (currentIsPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (currentIsPlaying) "Pause" else "Play",
            playPauseIntent
        )
        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
            stopIntent
        )

        return builder.build()
    }
}
