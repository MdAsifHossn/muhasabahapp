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
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/** https://amalnama.vercel.app — only the "localtest" build type points elsewhere. */
const val SITE = com.muhasabah.app.BuildConfig.SITE
const val SITE_HOST = com.muhasabah.app.BuildConfig.SITE_HOST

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

/**
 * A GET that fails is tried once more: on mobile data a connection often drops for a moment (changing towers, Wi-Fi ↔ data).
 * Not after a long wait, and never for saves (POST), which could run twice.
 * When the network is really down, GET requests are answered from the disk cache (offline reading).
 */
private class OfflineCacheInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val started = System.nanoTime()
        return try {
            chain.proceed(request)
        } catch (first: IOException) {
            if (request.method != "GET" || chain.call().isCanceled()) throw first
            val e = if (TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started) >= 12) first else try {
                Thread.sleep(700)
                return chain.proceed(request)
            } catch (again: IOException) {
                again
            } catch (stop: InterruptedException) {
                throw java.io.InterruptedIOException("cancelled")
            }
            val cached = chain.proceed(request.newBuilder().cacheControl(CacheControl.FORCE_CACHE).build())
            if (cached.code == 504) {
                cached.close()
                throw e
            }
            cached
        }
    }
}

/**
 * Finds a host's address. Some mobile networks fail to answer for the site (or answer with a wrong address)
 * while Wi-Fi works: then ask Cloudflare / Google directly over HTTPS instead of the operator's DNS.
 * Answers that worked are kept, so a later failure of both still finds the site.
 */
private class FallbackDns(bootstrap: OkHttpClient) : okhttp3.Dns {
    private val doh = listOf(
        okhttp3.dnsoverhttps.DnsOverHttps.Builder().client(bootstrap)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(listOf("1.1.1.1", "1.0.0.1").map { java.net.InetAddress.getByName(it) })
            .build(),
        okhttp3.dnsoverhttps.DnsOverHttps.Builder().client(bootstrap)
            .url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(listOf("8.8.8.8", "8.8.4.4").map { java.net.InetAddress.getByName(it) })
            .build(),
    )
    private val known = java.util.concurrent.ConcurrentHashMap<String, List<java.net.InetAddress>>()

    override fun lookup(hostname: String): List<java.net.InetAddress> {
        // Only the test build asks for this PC (a site address that is local otherwise means a broken operator DNS).
        if (hostname == "localhost") return okhttp3.Dns.SYSTEM.lookup(hostname)
        val system = runCatching { okhttp3.Dns.SYSTEM.lookup(hostname) }.getOrNull()
            ?.filterNot { it.isAnyLocalAddress || it.isLoopbackAddress || it.isSiteLocalAddress }
        if (!system.isNullOrEmpty()) return system.also { known[hostname] = it }
        for (resolver in doh) {
            val found = runCatching { resolver.lookup(hostname) }.getOrNull()
            if (!found.isNullOrEmpty()) return found.also { known[hostname] = it }
        }
        return known[hostname] ?: throw java.net.UnknownHostException(hostname)
    }
}

fun buildHttpClient(context: Context): OkHttpClient {
    val bootstrap = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
    return OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "http"), 50L * 1024 * 1024))
        .cookieJar(WebViewCookieJar())
        .addInterceptor(OfflineCacheInterceptor())
        .dns(FallbackDns(bootstrap))
        // Mobile data is often slow to connect and the site can take a while to wake up: wait longer before giving up.
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}

/** Thrown for any failed request; [offline] is true when there was no connection at all. */
class ApiException(message: String, val offline: Boolean = false, val code: Int = 0) : Exception(message)
