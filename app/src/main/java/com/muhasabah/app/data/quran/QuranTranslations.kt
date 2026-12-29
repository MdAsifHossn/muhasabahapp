package com.muhasabah.app.data.quran

import android.content.Context
import com.muhasabah.app.data.AppJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** A Bangla translation of the Quran the reader can show. */
data class QuranTranslation(val id: String, val name: String, val by: String, val url: String?)

/**
 * Bangla translations. মুহিউদ্দীন খান (the most widely read in Bangladesh) is bundled in the APK; the others are
 * downloaded once (whole Quran, ~0.5 MB each) and kept on the phone.
 */
object QuranTranslations {
    const val DEFAULT = "bn.bengali"

    val all = listOf(
        QuranTranslation(DEFAULT, "মুহিউদ্দীন খান", "মাআরেফুল কুরআন (সবচেয়ে প্রচলিত)", null),
        QuranTranslation("qc.213", "ড. আবু বকর মুহাম্মাদ যাকারিয়া", "বাদশাহ ফাহাদ কুরআন মুদ্রণ কমপ্লেক্স", "https://api.quran.com/api/v4/quran/translations/213"),
        QuranTranslation("qc.161", "তাইসীরুল কুরআন", "তাওহীদ পাবলিকেশন্স", "https://api.quran.com/api/v4/quran/translations/161"),
        QuranTranslation("qc.163", "শাইখ মুজিবুর রহমান", "দারুস সালাম", "https://api.quran.com/api/v4/quran/translations/163"),
        QuranTranslation("qc.162", "রাওয়াইউল বায়ান", "বায়ান ফাউন্ডেশন", "https://api.quran.com/api/v4/quran/translations/162"),
        QuranTranslation("bn.hoque", "জহুরুল হক", "", "https://api.alquran.cloud/v1/quran/bn.hoque"),
    )

    /** The name shown under the translated text. */
    fun credit(id: String): String = option(id).let { if (it.id == "qc.161" || it.id == "qc.162") "${it.name} • ${it.by}" else it.name }

    fun option(id: String) = all.firstOrNull { it.id == id } ?: all[0]

    private val mutex = Mutex()
    private var cached: Pair<String, List<String>>? = null

    private fun file(context: Context, id: String) = File(context.applicationContext.filesDir, "quran-translation/$id.json.gz")

    fun isOnPhone(context: Context, id: String) = id == DEFAULT || file(context, id).isFile

    /**
     * The 6236 ayah texts (index = global ayah number - 1) of [id], downloading it first if needed.
     * Null for the bundled default, or when it is not on the phone and cannot be downloaded now.
     */
    suspend fun texts(context: Context, client: OkHttpClient, id: String): List<String>? = mutex.withLock {
        if (id == DEFAULT || all.none { it.id == id }) return@withLock null
        cached?.takeIf { it.first == id }?.let { return@withLock it.second }
        withContext(Dispatchers.IO) {
            val f = file(context, id)
            if (!f.isFile) runCatching { download(context, client, id) }
            runCatching {
                GZIPInputStream(f.inputStream()).bufferedReader().use { AppJson.decodeFromString(ListSerializer(String.serializer()), it.readText()) }
            }.getOrNull()?.takeIf { it.size == 6236 }
        }?.also { cached = id to it }
    }

    /** Downloads [id] (blocking; call off the main thread). Throws on failure. */
    fun download(context: Context, client: OkHttpClient, id: String) {
        val option = all.first { it.id == id }
        val url = option.url ?: return
        val body = client.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute().use { r ->
            check(r.isSuccessful) { "HTTP ${r.code}" }
            r.body.string()
        }
        val root = AppJson.parseToJsonElement(body).jsonObject
        val texts: List<String> = if (id.startsWith("qc.")) {
            root["translations"]!!.jsonArray.map { clean(it.jsonObject["text"]!!.jsonPrimitive.content) }
        } else {
            (root["data"] as JsonObject)["surahs"]!!.jsonArray.flatMap { s ->
                s.jsonObject["ayahs"]!!.jsonArray.map { clean(it.jsonObject["text"]!!.jsonPrimitive.content) }
            }
        }
        check(texts.size == 6236) { "expected 6236 ayahs, got ${texts.size}" }
        val f = file(context, id)
        f.parentFile?.mkdirs()
        val tmp = File(f.path + ".tmp")
        GZIPOutputStream(tmp.outputStream()).bufferedWriter().use { it.write(AppJson.encodeToString(ListSerializer(String.serializer()), texts)) }
        check(tmp.renameTo(f) || (f.delete() && tmp.renameTo(f))) { "rename failed" }
    }

    /** quran.com puts footnote numbers in <sup> tags: drop them, keep the text. */
    private fun clean(s: String) = s
        .replace(Regex("<sup[^>]*>.*?</sup>"), "")
        .replace(Regex("<[^>]+>"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun delete(context: Context, id: String) {
        file(context, id).delete()
        if (cached?.first == id) cached = null
    }
}
