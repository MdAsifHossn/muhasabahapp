package com.muhasabah.app.data.quran

import android.content.Context
import android.util.LruCache
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.ContentApi
import com.muhasabah.app.data.site.QuranTafsir
import com.muhasabah.app.data.site.QuranTafsirOptions
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Tafsir on the phone, per book and surah:
 *  - bundled in the APK (assets/quran/tafsir/<id>/NNN.json) for [BUNDLED] books,
 *  - downloaded whole surahs (filesDir/quran-tafsir/<id>/NNN.json.gz),
 *  - every ayah viewed online (filesDir/quran-tafsir/<id>/NNN.v.json).
 * Each file is {"<ayah>": "<sanitised html>"}, the same text the site's /api/quran/tafsir returns.
 */
object QuranTafsirStore {
    /** Tafsir books shipped inside the APK (default book: ইবনে কাসীর). */
    val BUNDLED = setOf(164, 166)

    private val mapSerializer = MapSerializer(String.serializer(), String.serializer())
    private val memory = LruCache<String, Map<String, String>>(6)

    fun name(id: Int) = QuranTafsirOptions.firstOrNull { it.id == id }?.fullName ?: "তাফসীর"

    fun dir(context: Context, id: Int) = File(context.applicationContext.filesDir, "quran-tafsir/$id")
    private fun surahFile(context: Context, id: Int, n: Int) = File(dir(context, id), "%03d.json.gz".format(n))
    private fun viewedFile(context: Context, id: Int, n: Int) = File(dir(context, id), "%03d.v.json".format(n))

    fun isBundled(id: Int) = id in BUNDLED

    /** Surahs whose whole tafsir is on the phone (bundled → all 114). */
    fun completeSurahs(context: Context, id: Int): Set<Int> =
        if (isBundled(id)) (1..114).toSet()
        else dir(context, id).listFiles()?.mapNotNull { f -> f.name.removeSuffix(".json.gz").takeIf { f.name.endsWith(".json.gz") }?.toIntOrNull() }?.toSet().orEmpty()

    /** Bytes used on the phone for a book (downloads + viewed ayahs; bundled text not counted). */
    fun bytes(context: Context, id: Int): Long = dir(context, id).listFiles()?.sumOf { it.length() } ?: 0L

    /** The whole surah's tafsir when bundled or downloaded, else null. */
    private suspend fun complete(context: Context, id: Int, n: Int): Map<String, String>? = withContext(Dispatchers.IO) {
        val key = "$id:$n"
        memory.get(key)?.let { return@withContext it }
        val text = when {
            isBundled(id) -> runCatching { context.assets.open("quran/tafsir/$id/%03d.json".format(n)).bufferedReader().use { it.readText() } }.getOrNull()
            else -> surahFile(context, id, n).takeIf { it.exists() }?.let { f ->
                runCatching { GZIPInputStream(f.inputStream()).bufferedReader().use { it.readText() } }.getOrNull()
            }
        } ?: return@withContext null
        runCatching { AppJson.decodeFromString(mapSerializer, text) }.getOrNull()?.also { memory.put(key, it) }
    }

    private fun readViewed(context: Context, id: Int, n: Int): Map<String, String> {
        val f = viewedFile(context, id, n)
        if (!f.exists()) return emptyMap()
        return runCatching { AppJson.decodeFromString(mapSerializer, f.readText()) }.getOrNull().orEmpty()
    }

    /** Phone first (bundled / downloaded / viewed before), then the site's API; online results are kept. */
    suspend fun get(context: Context, api: ContentApi, surah: Int, ayah: Int, id: Int): QuranTafsir {
        complete(context, id, surah)?.let { map -> return QuranTafsir(surah, ayah, id, name(id), map[ayah.toString()].orEmpty()) }
        val viewed = withContext(Dispatchers.IO) { readViewed(context, id, surah) }
        viewed[ayah.toString()]?.let { return QuranTafsir(surah, ayah, id, name(id), it) }
        val online = api.quranTafsir(surah, ayah, id)
        withContext(Dispatchers.IO) {
            synchronized(this@QuranTafsirStore) {
                runCatching {
                    val f = viewedFile(context, id, surah)
                    f.parentFile?.mkdirs()
                    val merged = readViewed(context, id, surah) + (ayah.toString() to online.text)
                    f.writeText(AppJson.encodeToString(mapSerializer, merged))
                }
            }
        }
        return online
    }

    // ── Downloads (quran.com, the same source the site's tafsir route proxies) ──

    private val DROP_BLOCKS = Regex("<(script|style|iframe|object|embed|link|meta)\\b[\\s\\S]*?(</\\1>|\\z)", RegexOption.IGNORE_CASE)
    private val DROP_TAGS = Regex("</?(?!/?(?:p|br|b|strong|i|em|u|h[1-6]|ul|ol|li|span|div|blockquote|sup|sub)\\b)[a-z][^>]*>", RegexOption.IGNORE_CASE)
    private val STRIP_ATTRS = Regex("<([a-z][a-z0-9]*)\\b[^>]*>", RegexOption.IGNORE_CASE)

    /** Website src/app/api/quran/tafsir/route.ts sanitizeTafsirHtml. */
    fun sanitize(html: String): String = html
        .replace(DROP_BLOCKS, "")
        .replace(DROP_TAGS, "")
        .replace(STRIP_ATTRS, "<$1>")

    /** Downloads the whole surah [n] of book [id] (one request). Blocking; throws on failure. */
    fun downloadSurah(context: Context, client: OkHttpClient, id: Int, n: Int) {
        if (isBundled(id) || surahFile(context, id, n).exists()) return
        val request = Request.Builder()
            .url("https://api.quran.com/api/v4/tafsirs/$id/by_chapter/$n?per_page=300")
            .header("Accept", "application/json")
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ApiException("তাফসীর পাওয়া যায়নি (${response.code})", code = response.code)
            response.body.string()
        }
        val list = AppJson.parseToJsonElement(body).jsonObject["tafsirs"]?.jsonArray ?: throw IOException("no tafsirs")
        val map = LinkedHashMap<String, String>()
        for (item in list) {
            val obj = item.jsonObject
            val ayah = obj["verse_key"]?.jsonPrimitive?.content?.substringAfter(':') ?: continue
            map[ayah] = sanitize(obj["text"]?.jsonPrimitive?.content?.trim().orEmpty())
        }
        if (map.isEmpty()) throw IOException("empty tafsir")
        val dir = dir(context, id).apply { mkdirs() }
        val tmp = File(dir, "%03d.part".format(n))
        GZIPOutputStream(tmp.outputStream()).bufferedWriter().use { it.write(AppJson.encodeToString(mapSerializer, map)) }
        if (!tmp.renameTo(surahFile(context, id, n))) {
            tmp.delete()
            throw IOException("rename failed")
        }
        viewedFile(context, id, n).delete()
        memory.remove("$id:$n")
    }

    /** Deletes downloaded / viewed tafsir of a book ([surah] null = whole book). */
    fun delete(context: Context, id: Int, surah: Int? = null) {
        if (surah == null) {
            dir(context, id).deleteRecursively()
            memory.evictAll()
        } else {
            surahFile(context, id, surah).delete()
            viewedFile(context, id, surah).delete()
            memory.remove("$id:$surah")
        }
    }
}
