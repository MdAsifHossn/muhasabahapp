package com.muhasabah.app.push

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.muhasabah.app.MainActivity
import com.muhasabah.app.R

/**
 * Receives FCM messages.
 *
 * - App in background/closed and the message has a "notification" part: Android shows it itself
 *   (icon, colour and channel from the manifest). Tapping it opens MainActivity with the
 *   message's data as intent extras, so a data key "url" opens that page.
 * - App in foreground, or data-only messages: shown here.
 *
 * Fields used: notification title/body (or data "title"/"body"), data "url"
 * ("/dashboard", or a full https://amalnama.vercel.app/... link).
 */
class MuhasabahMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        Log.i(PushSetup.TAG, "FCM token refreshed")
        FirebaseMessaging.getInstance().subscribeToTopic(PushSetup.TOPIC_ALL)
        PushSetup.register(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val n = message.notification
        val title = n?.title ?: data["title"] ?: getString(R.string.app_name)
        val body = n?.body ?: data["body"]
        if (n == null && data["title"] == null && body == null) return // silent data message
        // A push usually means a new in-app notification too: update the header bell's count now.
        runCatching { kotlinx.coroutines.runBlocking { com.muhasabah.app.data.site.UnreadNotifications.refresh((application as com.muhasabah.app.MuhasabahApplication).http) } }

        val url = data[MainActivity.EXTRA_URL] ?: n?.link?.toString()
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (url != null) putExtra(MainActivity.EXTRA_URL, url) }
        val id = (System.currentTimeMillis() and 0x7fffffff).toInt()
        val tap = PendingIntent.getActivity(this, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        PushSetup.createChannel(this)
        val notification = NotificationCompat.Builder(this, PushSetup.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(ContextCompat.getColor(this, R.color.brand_teal))
            .setContentTitle(com.muhasabah.app.ui.common.Lang.t(title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        if (nm != null && nm.areNotificationsEnabled()) nm.notify(id, notification)
    }
}
