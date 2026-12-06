package com.muhasabah.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.muhasabah.app.MuhasabahApplication
import com.muhasabah.app.R
import com.muhasabah.app.data.SITE
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.coroutines.resume

/**
 * Firebase Cloud Messaging setup.
 *
 * Active only when app/google-services.json was present at build time; otherwise Firebase is
 * not initialised and everything here is a no-op (the app still runs).
 *
 * - Every install subscribes to topic [TOPIC_ALL] (Firebase console → target Topic "all").
 * - The device token is sent to the website (`POST /api/push/fcm`) so the site can push messages,
 *   notices and reviews to the signed-in user's phones; logout removes it (`DELETE`).
 */
object PushSetup {
    const val TAG = "MuhasabahPush"
    const val TOPIC_ALL = "all"
    const val CHANNEL_ID = "general"

    private const val ENDPOINT = "$SITE/api/push/fcm"
    private val jsonType = "application/json".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isConfigured(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun start(context: Context) {
        if (!isConfigured(context)) {
            Log.i(TAG, "google-services.json not bundled: push notifications disabled")
            return
        }
        FirebaseMessaging.getInstance().subscribeToTopic(TOPIC_ALL).addOnCompleteListener {
            Log.i(TAG, "subscribe to topic '$TOPIC_ALL': " + if (it.isSuccessful) "ok" else it.exception)
        }
        register(context)
    }

    /** Tells the website this phone belongs to the signed-in user. Logged out → the site answers 401, ignored. */
    fun register(context: Context, token: String? = null) {
        if (!isConfigured(context)) return
        val client = (context.applicationContext as MuhasabahApplication).http
        scope.launch {
            val t = token ?: currentToken() ?: return@launch
            val code = runCatching { send(client, "POST", t, withPlatform = true) }.getOrNull()
            Log.i(TAG, "device register → $code")
        }
    }

    /** Logout: stop pushes to this phone. Waits at most a few seconds so logout never hangs. */
    suspend fun unregister(context: Context) {
        if (!isConfigured(context)) return
        val client = (context.applicationContext as MuhasabahApplication).http
        withTimeoutOrNull(6_000) {
            withContext(Dispatchers.IO) {
                val t = currentToken() ?: return@withContext
                val code = runCatching { send(client, "DELETE", t, withPlatform = false) }.getOrNull()
                Log.i(TAG, "device unregister → $code")
            }
        }
    }

    private suspend fun currentToken(): String? = runCatching {
        suspendCancellableCoroutine { cont ->
            FirebaseMessaging.getInstance().token.addOnCompleteListener { cont.resume(if (it.isSuccessful) it.result else null) }
        }
    }.getOrNull()

    private fun send(client: OkHttpClient, method: String, token: String, withPlatform: Boolean): Int {
        val body = buildJsonObject {
            put("token", token)
            if (withPlatform) put("platform", "android")
        }.toString().toRequestBody(jsonType)
        val request = Request.Builder().url(ENDPOINT).header("Origin", SITE).method(method, body).build()
        return client.newCall(request).execute().use { it.code }
    }

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_HIGH)
        channel.description = context.getString(R.string.notification_channel_description)
        nm.createNotificationChannel(channel)
    }
}
