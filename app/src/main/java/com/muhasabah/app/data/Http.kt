package com.muhasabah.app.data

import android.content.Context
import android.webkit.CookieManager
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

const val SITE = "https://amalnama.vercel.app"
const val SITE_HOST = "amalnama.vercel.app"

/**
 * Shares cookies with the WebView, so logging in natively also logs in the website screens
 * (and a login done inside the WebView is seen by the native code).
 */
class WebViewCookieJar : CookieJar {
    private val manager get() = CookieManager.getInstance()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { manager.setCookie(url.toString(), it.toString()) }
        memory.remove(url.host)
        // Writing to disk is slow; do it off the request.
        flusher.execute { runCatching { manager.flush() } }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val list = memory[url.host]?.takeIf { cached -> cached.all { it.expiresAt > now } }
            ?: (manager.getCookie(url.toString())?.split(';')?.mapNotNull { Cookie.parse(url, it.trim()) } ?: emptyList())
                .also { memory[url.host] = it }
        return list
    }

    companion object {
        /** Cookies per host, read once from the cookie store (each read is a slow call into WebView). */
        private val memory = java.util.concurrent.ConcurrentHashMap<String, List<Cookie>>()
        private val flusher = java.util.concurrent.Executors.newSingleThreadExecutor()

        /** Call after clearing the cookie store (logout). */
        fun forget() = memory.clear()
    }
}

/** When the network is down, answer GET requests from the disk cache (offline reading). */
private class OfflineCacheInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        return try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (request.method != "GET") throw e
            val cached = chain.proceed(request.newBuilder().cacheControl(CacheControl.FORCE_CACHE).build())
            if (cached.code == 504) {
                cached.close()
                throw e
            }
            cached
        }
    }
}

fun buildHttpClient(context: Context): OkHttpClient =
    OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "http"), 50L * 1024 * 1024))
        .cookieJar(WebViewCookieJar())
        .addInterceptor(OfflineCacheInterceptor())
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

/** Thrown for any failed request; [offline] is true when there was no connection at all. */
class ApiException(message: String, val offline: Boolean = false, val code: Int = 0) : Exception(message)
