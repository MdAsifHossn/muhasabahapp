package com.muhasabah.app.data.quran

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/** Downloaded / played recitation of one reciter. */
class ReciterAudioStats(val reciter: String, val ayahs: Set<Int>, val bytes: Long)

/**
 * Recitation kept on the phone: one media3 [SimpleCache] (filesDir/quran-audio, never evicted)
 * used both by the player (every ayah played once stays) and by explicit downloads. Keys are the
 * ayah MP3 URLs, so playback finds downloaded files with or without internet.
 */
@OptIn(UnstableApi::class)
object QuranAudioCache {
    private const val DIR = "quran-audio"
    private val KEY = Regex("/(ar\\.[a-z]+)/(\\d+)\\.mp3$")

    @Volatile
    private var cache: SimpleCache? = null

    fun cache(context: Context): SimpleCache = cache ?: synchronized(this) {
        cache ?: SimpleCache(
            File(context.applicationContext.filesDir, DIR),
            NoOpCacheEvictor(),
            StandaloneDatabaseProvider(context.applicationContext),
        ).also { cache = it }
    }

    private fun upstream() = DefaultHttpDataSource.Factory()
        .setUserAgent("Muhasabah-Android")
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(30_000)

    /** Data source for ExoPlayer: cache first, then the network (and writes what it reads). */
    fun dataSourceFactory(context: Context): CacheDataSource.Factory =
        CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(upstream())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    /** True when the whole file for [url] is on the phone. */
    fun isCached(context: Context, url: String): Boolean {
        val c = cache(context)
        val length = ContentMetadata.getContentLength(c.getContentMetadata(url))
        return length > 0 && c.isCached(url, 0, length)
    }

    /** Downloads one ayah into the cache (skips it when already complete). Blocking; throws IOException. */
    fun download(context: Context, url: String) {
        if (isCached(context, url)) return
        val source = dataSourceFactory(context).createDataSource()
        CacheWriter(source, DataSpec(Uri.parse(url)), null, null).cache()
    }

    /** Fully cached ayahs and bytes per reciter (reciters with nothing cached are absent). */
    fun stats(context: Context): Map<String, ReciterAudioStats> {
        val c = cache(context)
        val ayahs = HashMap<String, MutableSet<Int>>()
        val bytes = HashMap<String, Long>()
        for (key in c.keys) {
            val m = KEY.find(key) ?: continue
            val reciter = m.groupValues[1]
            val number = m.groupValues[2].toInt()
            bytes[reciter] = (bytes[reciter] ?: 0L) + c.getCachedSpans(key).sumOf { it.length }
            val length = ContentMetadata.getContentLength(c.getContentMetadata(key))
            if (length > 0 && c.isCached(key, 0, length)) ayahs.getOrPut(reciter) { HashSet() }.add(number)
        }
        return bytes.keys.associateWith { ReciterAudioStats(it, ayahs[it].orEmpty(), bytes[it] ?: 0L) }
    }

    /** Removes a reciter's files ([ayahs] null = all of them). */
    fun delete(context: Context, reciter: String, ayahs: IntRange? = null) {
        val c = cache(context)
        for (key in c.keys.toList()) {
            val m = KEY.find(key) ?: continue
            if (m.groupValues[1] != reciter) continue
            if (ayahs != null && m.groupValues[2].toInt() !in ayahs) continue
            runCatching { c.removeResource(key) }
        }
    }

    fun totalBytes(context: Context): Long = cache(context).cacheSpace
}
