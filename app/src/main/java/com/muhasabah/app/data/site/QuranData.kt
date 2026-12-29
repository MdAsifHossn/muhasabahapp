package com.muhasabah.app.data.site

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.SITE
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/*
 * Quran section data — mirrors the website's src/components/quran/{types,storage}.ts,
 * src/lib/quran.ts and src/lib/quran-progress.ts.
 */

const val QURAN_TOTAL_AYAHS = 6236

/** First ayah of every juz (para): surah to ayah. Same table as the website's JUZ_STARTS. */
val QuranJuzStarts: List<Pair<Int, Int>> = listOf(
    1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41,
    9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1, 18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56,
    29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
)

/** Juz (1..30) that contains surah:ayah. */
fun quranJuzOf(surah: Int, ayah: Int): Int {
    var juz = 1
    QuranJuzStarts.forEachIndexed { i, (s, a) -> if (surah > s || (surah == s && ayah >= a)) juz = i + 1 }
    return juz
}

data class QuranReciterInfo(val id: String, val name: String)

/** Reciters supported by /api/quran — ids match the route whitelist. */
val QuranReciters = listOf(
    QuranReciterInfo("ar.alafasy", "মিশারি রাশেদ আলাফাসি"),
    QuranReciterInfo("ar.abdurrahmaansudais", "আব্দুর রহমান আস-সুদাইস"),
    QuranReciterInfo("ar.abdulbasitmurattal", "আব্দুল বাসিত (মুরাত্তাল)"),
    QuranReciterInfo("ar.husary", "মাহমুদ খলীল আল-হুসারী"),
    QuranReciterInfo("ar.mahermuaiqly", "মাহির আল-মুআইকলি"),
    QuranReciterInfo("ar.minshawi", "মুহাম্মাদ সিদ্দীক আল-মিনশাভী"),
)

/** [grouped]: the book explains several ayahs together under the first one. [arabic]: the text is Arabic. */
data class QuranTafsirOption(
    val id: Int,
    val label: String,
    val fullName: String,
    val source: String = "সূত্র: Quran.com",
    /** One line about the book, shown in the list of books. */
    val about: String = "",
    val grouped: Boolean = false,
    val arabic: Boolean = false,
    /** Who wrote it, when the name of the book does not say so. */
    val by: String = "",
) {
    /** Book and writer, shown with the text. */
    val credit: String get() = if (by.isBlank()) fullName else "$fullName • $by"
}

val QuranTafsirOptions = listOf(
    QuranTafsirOption(267, "সংক্ষিপ্ত", "সংক্ষিপ্ত তাফসীর (আল-মুখতাসার)", about = "বাংলা, প্রতিটি আয়াতের", by = "মারকাযু তাফসীর, রিয়াদ", source = "সূত্র: QuranEnc.com, সংস্করণ ১.০.০"),
    QuranTafsirOption(164, "ইবনে কাসীর", "তাফসীর ইবনে কাসীর", about = "বাংলা, বিস্তারিত", by = "হাফেয ইবনে কাসীর (রহ.)", grouped = true),
    QuranTafsirOption(514, "নাসাফী (আরবি)", "তাফসীরে নাসাফী • ইমাম নাসাফী", about = "আরবি", source = "সূত্র: মাদারিকুত তানযীল, qul.tarteel.ai", arabic = true),
    QuranTafsirOption(168, "মাআরিফুল কুরআন (ইংরেজি)", "মাআরিফুল কুরআন • মুফতী শফী", about = "ইংরেজি, প্রথমবার নেট লাগবে", grouped = true),
    QuranTafsirOption(166, "আবু বকর জাকারিয়া", "তাফসীর আবু বকর জাকারিয়া", about = "বাংলা", by = "ড. আবু বকর মুহাম্মাদ যাকারিয়া"),
    QuranTafsirOption(165, "আহসানুল বায়ান", "তাফসীর আহসানুল বায়ান", about = "বাংলা, নেট লাগবে", by = "মাওলানা সালাহুদ্দীন ইউসুফ"),
)

/** GET /api/quran/tafsir?surah=&ayah=&id= */
@Serializable
data class QuranTafsir(val surah: Int = 0, val ayah: Int = 0, val tafsirId: Int = 0, val tafsirName: String = "", val text: String = "",
    /** Shown above the text, e.g. which ayahs it covers together. */
    val note: String = "",
    /** The short tafsir, added when the book itself has no commentary on this ayah. */
    val extra: String = "",
    /** The ayah of this surah the text is written under, when it covers several (0 = this ayah). */
    val from: Int = 0,
)

/** Reading preferences (website: quran.prefs.v4). */
@Serializable
data class QuranReadPrefs(
    /** "both" | "arabic" | "bangla" | "mushaf". Default: Arabic with Bangla (people asked for it). */
    val view: String = "both",
    val arabicPx: Int = 30,
    val banglaPx: Int = 17,
    /** "indopak" | "uthmani" */
    val script: String = "indopak",
    /** emerald | night | mint | paper | cream | app */
    val theme: String = "app",
    val reciter: String = "ar.alafasy",
    val speed: Float = 1f,
    /** Repeat each ayah this many times before moving on. */
    val repeat: Int = 1,
    /** Colour the tajweed rules (Uthmani script). */
    val tajweed: Boolean = true,
    /** Bangla translation id (QuranTranslations). */
    val translation: String = "bn.bengali",
    /** Show the tafsir under every ayah instead of only in the sheet. */
    val inlineTafsir: Boolean = false,
) {
    val validReciter: String get() = if (QuranReciters.any { it.id == reciter }) reciter else QuranReciters[0].id

    /** Coarse size stored with the server-side progress record. */
    val fontSizeName: String get() = if (arabicPx <= 26) "small" else if (arabicPx >= 36) "large" else "medium"

    companion object {
        const val ARABIC_MIN = 22
        const val ARABIC_MAX = 54
        const val BANGLA_MIN = 14
        const val BANGLA_MAX = 26
        val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)
        val REPEATS = listOf(1, 2, 3, 5)
    }
}

@Serializable
data class QuranReadPosition(val mode: String, val id: Int, val surah: Int, val ayah: Int, val at: Long)

@Serializable
data class QuranAyahBookmark(val surah: Int, val ayah: Int, val at: Long)

/** GET/POST /api/quran/progress record (null when nothing is saved). */
@Serializable
data class QuranProgress(
    val mode: String = "surah",
    val surah: Int = 1,
    val juz: Int? = null,
    val ayahInSurah: Int = 1,
    val globalAyah: Int = 1,
    val viewMode: String? = null,
    val fontSize: String? = null,
    val reciter: String? = null,
    val readAyahs: List<Int> = emptyList(),
    val updatedAt: String? = null,
) {
    val updatedMillis: Long get() = updatedAt?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
}

/**
 * Per-device Quran state (works for guests too): preferences, last-read position, ayah bookmarks
 * and favourite surahs — the website keeps the same in localStorage. Observable from Compose.
 */
class QuranStore private constructor(context: Context) {
    private val sp = context.getSharedPreferences("quran", Context.MODE_PRIVATE)

    var prefs by mutableStateOf(read("prefs", QuranReadPrefs.serializer()) ?: QuranReadPrefs())
        private set

    init {
        // Once: the old default was Mushaf; everyone starts on Arabic + Bangla now (they can switch back in settings).
        if (!sp.getBoolean("viewBothV1", false)) {
            if (prefs.view == "mushaf") updatePrefs { it.copy(view = "both") }
            sp.edit().putBoolean("viewBothV1", true).apply()
        }
    }
    var lastRead by mutableStateOf(read("lastRead", QuranReadPosition.serializer()))
        private set
    var bookmarks by mutableStateOf(read("bookmarks", ListSerializer(QuranAyahBookmark.serializer())) ?: emptyList())
        private set
    var favourites by mutableStateOf(read("favourites", ListSerializer(Int.serializer())) ?: emptyList())
        private set

    /** Account progress (logged-in members); null when unknown / guest. */
    var serverProgress by mutableStateOf<QuranProgress?>(null)
        private set

    /** null = not checked yet; false = the server said 401 (guest). */
    var loggedIn by mutableStateOf<Boolean?>(null)
        private set

    private fun <T> read(key: String, serializer: kotlinx.serialization.KSerializer<T>): T? =
        sp.getString(key, null)?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() }

    private fun <T> write(key: String, serializer: kotlinx.serialization.KSerializer<T>, value: T) {
        sp.edit().putString(key, AppJson.encodeToString(serializer, value)).apply()
    }

    fun updatePrefs(transform: (QuranReadPrefs) -> QuranReadPrefs) {
        prefs = transform(prefs)
        write("prefs", QuranReadPrefs.serializer(), prefs)
    }

    fun saveLastRead(mode: String, id: Int, surah: Int, ayah: Int) {
        val value = QuranReadPosition(mode, id, surah, ayah, System.currentTimeMillis())
        lastRead = value
        write("lastRead", QuranReadPosition.serializer(), value)
    }

    fun isBookmarked(surah: Int, ayah: Int) = bookmarks.any { it.surah == surah && it.ayah == ayah }

    /** Toggles a bookmark; true when it is now bookmarked. */
    fun toggleBookmark(surah: Int, ayah: Int): Boolean {
        val exists = isBookmarked(surah, ayah)
        bookmarks = if (exists) bookmarks.filterNot { it.surah == surah && it.ayah == ayah }
        else (listOf(QuranAyahBookmark(surah, ayah, System.currentTimeMillis())) + bookmarks).take(200)
        write("bookmarks", ListSerializer(QuranAyahBookmark.serializer()), bookmarks)
        return !exists
    }

    /** Toggles a favourite surah; true when it is now a favourite. */
    fun toggleFavourite(surah: Int): Boolean {
        val exists = surah in favourites
        favourites = if (exists) favourites - surah else listOf(surah) + favourites
        write("favourites", ListSerializer(Int.serializer()), favourites)
        return !exists
    }

    /** GET /api/quran/progress (logged-in only; 401 marks the user as a guest). */
    suspend fun loadProgress(client: OkHttpClient) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$SITE/api/quran/progress").cacheControl(CacheControl.FORCE_NETWORK).build()
        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 401 -> {
                        loggedIn = false
                        serverProgress = null
                    }
                    response.isSuccessful -> {
                        loggedIn = true
                        val text = response.body.string().trim()
                        serverProgress = if (text.isEmpty() || text == "null") null
                        else runCatching { AppJson.decodeFromString(QuranProgress.serializer(), text) }.getOrNull()
                    }
                }
            }
        } catch (_: IOException) {
            // Offline: keep what we had.
        }
    }

    /**
     * POST /api/quran/progress — same body as the website's reader. [newRead] are only the newly
     * seen global ayah numbers (the server unions them). Returns true when saved.
     */
    suspend fun postProgress(
        client: OkHttpClient,
        mode: String,
        juz: Int?,
        surah: Int,
        ayahInSurah: Int,
        globalAyah: Int,
        newRead: Collection<Int>,
    ): Boolean = withContext(Dispatchers.IO) {
        if (loggedIn == false) return@withContext false
        val p = prefs
        val body = buildJsonObject {
            put("mode", mode)
            put("surah", surah)
            if (mode == "juz" && juz != null) put("juz", juz) else put("juz", JsonNull)
            put("ayahInSurah", ayahInSurah)
            put("globalAyah", globalAyah)
            put("viewMode", p.view)
            put("fontSize", p.fontSizeName)
            put("reciter", p.validReciter)
            putJsonArray("newRead") { newRead.sorted().forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }
        }
        val request = Request.Builder()
            .url("$SITE/api/quran/progress")
            .header("Origin", SITE)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 401) loggedIn = false
                if (response.isSuccessful) {
                    loggedIn = true
                    val text = response.body.string().trim()
                    runCatching { AppJson.decodeFromString(QuranProgress.serializer(), text) }.getOrNull()?.let { serverProgress = it }
                }
                response.isSuccessful
            }
        } catch (_: IOException) {
            false
        }
    }

    companion object {
        @Volatile
        private var instance: QuranStore? = null

        fun get(context: Context): QuranStore =
            instance ?: synchronized(this) { instance ?: QuranStore(context.applicationContext).also { instance = it } }
    }
}

// ── Text helpers (website: src/lib/quran.ts) ─────────────────────────────

private val PLAIN_MARKS = Regex("[\\uFEFF\\u0640\\u064B-\\u0670\\u065F\\u06D6-\\u06ED]")
private const val BISMILLAH_PLAIN = "بسم الله الرحمن الرحيم"

/** Arabic letters only: harakat, Quranic marks, tatweel and BOM removed; ٱ → ا. */
fun quranPlainArabic(text: String): String =
    text.replace(PLAIN_MARKS, "").replace('ٱ', 'ا').replace(Regex("\\s+"), " ").trim()

/** Surah 1's ayah 1 IS the bismillah; surah 9 has none; all others get one header. */
fun quranHasBismillahHeader(surah: Int) = surah != 1 && surah != 9

/** Removes a leading bismillah from ayah 1 (safe on already-clean text). */
fun quranStripBismillah(text: String, surah: Int, numberInSurah: Int): String {
    val clean = text.removePrefix("﻿")
    if (numberInSurah != 1 || !quranHasBismillahHeader(surah)) return clean
    val words = clean.trim().split(Regex("\\s+"))
    if (words.size < 4 || quranPlainArabic(words.take(4).joinToString(" ")) != BISMILLAH_PLAIN) return clean
    return words.drop(4).joinToString(" ")
}

private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

fun quranArabicDigits(value: Int): String = value.toString().map { ARABIC_DIGITS[it - '0'] }.joinToString("")
