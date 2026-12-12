package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

/**
 * Handles native Android notification secondary actions (e.g., "LATER")
 * by cleanly dismissing the notification without forcing the app open.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DISMISS_LATER = "com.example.notifications.ACTION_DISMISS_LATER"
        const val EXTRA_NOTIFICATION_ID = "sanflix_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_DISMISS_LATER) return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }
}
