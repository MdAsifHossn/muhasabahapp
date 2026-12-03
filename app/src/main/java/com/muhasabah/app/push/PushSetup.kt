package com.muhasabah.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.muhasabah.app.R

/**
 * Firebase Cloud Messaging setup.
 *
 * Active only when app/google-services.json was present at build time; otherwise Firebase is
 * not initialised and everything here is a no-op (the app still runs).
 *
 * Every install subscribes to topic [TOPIC_ALL]: send from the Firebase console with target
 * Topic "all". The device token is logged (tag [TAG]) for test messages to one device.
 */
object PushSetup {
    const val TAG = "MuhasabahPush"
    const val TOPIC_ALL = "all"
    const val CHANNEL_ID = "general"

    fun isConfigured(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun start(context: Context) {
        if (!isConfigured(context)) {
            Log.i(TAG, "google-services.json not bundled: push notifications disabled")
            return
        }
        val messaging = FirebaseMessaging.getInstance()
        messaging.subscribeToTopic(TOPIC_ALL).addOnCompleteListener {
            Log.i(TAG, "subscribe to topic '$TOPIC_ALL': " + if (it.isSuccessful) "ok" else it.exception)
        }
        messaging.token.addOnCompleteListener {
            if (it.isSuccessful) Log.i(TAG, "FCM token: ${it.result}") else Log.w(TAG, "FCM token failed", it.exception)
        }
    }

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_HIGH)
        channel.description = context.getString(R.string.notification_channel_description)
        nm.createNotificationChannel(channel)
    }
}
