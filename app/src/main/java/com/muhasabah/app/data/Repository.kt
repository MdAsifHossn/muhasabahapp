package com.muhasabah.app.data

import android.content.Context
import android.webkit.CookieManager
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

val AppJson = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

/** Static catalogs bundled in assets/data (exported from the website by tools/export-data.ts). */
class CatalogRepository(private val context: Context) {
    private val mutex = Mutex()
    private var surahs: List<Surah>? = null
    private var hadithBooks: HadithBooksFile? = null
    private var hadithSections: Map<String, List<HadithSection>>? = null
    private var duas: DuaCatalog? = null
    private var names: List<AllahName>? = null

    private suspend fun <T> asset(name: String, serializer: KSerializer<T>): T = withContext(Dispatchers.IO) {
        context.assets.open("data/$name").bufferedReader().use { AppJson.decodeFromString(serializer, it.readText()) }
    }

    suspend fun surahs(): List<Surah> = mutex.withLock {
        surahs ?: asset("surahs.json", ListSerializer(Surah.serializer())).also { surahs = it }
    }

    suspend fun hadithBooks(): HadithBooksFile = mutex.withLock {
        hadithBooks ?: asset("hadith-books.json", HadithBooksFile.serializer()).also { hadithBooks = it }
    }

    suspend fun hadithSections(book: String): List<HadithSection> = mutex.withLock {
        val all = hadithSections
            ?: asset("hadith-sections.json", MapSerializer(String.serializer(), ListSerializer(HadithSection.serializer()))).also { hadithSections = it }
        all[book].orEmpty()
    }

    suspend fun duas(): DuaCatalog = mutex.withLock {
        duas ?: asset("duas.json", DuaCatalog.serializer()).also { duas = it }
    }

    suspend fun names(): List<AllahName> = mutex.withLock {
        names ?: asset("names.json", ListSerializer(AllahName.serializer())).also { names = it }
    }
}

/** Calls the website's public JSON API. */
class ContentApi(private val client: OkHttpClient) {

    suspend fun <T> get(path: String, serializer: KSerializer<T>): T = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(SITE + path).build()
        val result = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ApiException("সার্ভার থেকে তথ্য পাওয়া যায়নি (${response.code})", code = response.code)
                }
                response.body.string()
            }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
        }
        AppJson.decodeFromString(serializer, result)
    }

    suspend fun surah(number: Int): QuranResponse = get("/api/quran/surah/$number", QuranResponse.serializer())

    /**
     * A surah or juz ([mode] "surah"/"juz") for a reciter and script. The site's defaults
     * (Alafasy, Indo-Pak) use the bare path, so they share the cache with [surah] / offline copies;
     * when offline, any other choice falls back to that cached default copy.
     */
    suspend fun quran(mode: String, id: Int, reciter: String = "ar.alafasy", script: String = "indopak"): QuranResponse {
        if (mode == "surah" && reciter == "ar.alafasy" && script == "indopak") return surah(id)
        val path = "/api/quran/$mode/$id"
        if (reciter == "ar.alafasy" && script == "indopak") return get(path, QuranResponse.serializer())
        return try {
            get("$path?reciter=${enc(reciter)}&script=${enc(script)}", QuranResponse.serializer())
        } catch (e: ApiException) {
            if (!e.offline) throw e
            if (mode == "surah") surah(id) else get(path, QuranResponse.serializer())
        }
    }

    suspend fun quranTafsir(surah: Int, ayah: Int, id: Int): com.muhasabah.app.data.site.QuranTafsir =
        get("/api/quran/tafsir?surah=$surah&ayah=$ayah&id=$id", com.muhasabah.app.data.site.QuranTafsir.serializer())

    /** A hadith kitab: from the phone when saved (works offline), else from the site — and then saved. */
    suspend fun hadith(book: String, section: Int): HadithPayload = withContext(Dispatchers.IO) {
        HadithOffline.read(book, section)?.let { saved ->
            runCatching { AppJson.decodeFromString(HadithPayload.serializer(), saved) }.getOrNull()?.let { return@withContext it }
        }
        val raw = get("/api/hadith/$book/$section", kotlinx.serialization.json.JsonElement.serializer())
        val text = raw.toString()
        AppJson.decodeFromString(HadithPayload.serializer(), text).also { HadithOffline.write(book, section, text) }
    }

    suspend fun prayerTimes(lat: Double, lon: Double, tz: String, name: String): PrayerTiming {
        val query = String.format(Locale.ROOT, "lat=%.2f&lon=%.2f&tz=%s&name=%s", lat, lon, enc(tz), enc(name))
        return get("/api/prayer-times?$query", PrayerTiming.serializer())
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}

/** Email/password auth against the website's better-auth endpoints. Cookies are shared with the WebView. */
class AuthRepository(private val client: OkHttpClient, private val context: Context) {
    private val jsonType = "application/json".toMediaType()

    private val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)

    /**
     * Last user seen (kept across app starts), so the Amalnama tab and home open at once while the
     * session is re-checked in the background. Cleared on logout.
     */
    @Volatile
    var cachedUser: SessionUser? = runCatching {
        prefs.getString("user", null)?.let { AppJson.decodeFromString(SessionUser.serializer(), it) }
    }.getOrNull()
        set(value) {
            field = value
            prefs.edit().apply { if (value == null) remove("user") else putString("user", AppJson.encodeToString(SessionUser.serializer(), value)) }.apply()
        }

    private suspend fun post(path: String, body: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(SITE + path)
            .header("Origin", SITE)
            .post(body.toRequestBody(jsonType))
            .build()
        try {
            client.newCall(request).execute().use { it.code to it.body.string() }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
        }
    }

    suspend fun signIn(email: String, password: String) {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
            put("rememberMe", true)
        }
        val (code, _) = post("/api/auth/sign-in/email", body.toString())
        if (code !in 200..299) {
            val message = if (code == 401 || code == 400) "ইমেইল বা পাসওয়ার্ড সঠিক নয়।" else "প্রবেশ করা যায়নি, আবার চেষ্টা করুন।"
            throw ApiException(message, code = code)
        }
        clearSavedPages()
        com.muhasabah.app.push.PushSetup.register(context)
    }

    suspend fun signUp(name: String, email: String, password: String, gender: String) {
        val body = buildJsonObject {
            put("name", name)
            put("email", email)
            put("password", password)
            put("gender", gender)
        }
        val (code, text) = post("/api/auth/sign-up/email", body.toString())
        if (code !in 200..299) {
            val message = if (text.contains("USER_ALREADY_EXISTS")) "এই ইমেইলে ইতিমধ্যে অ্যাকাউন্ট আছে।" else "নিবন্ধন সম্পন্ন হয়নি, আবার চেষ্টা করুন।"
            throw ApiException(message, code = code)
        }
        clearSavedPages()
        com.muhasabah.app.push.PushSetup.register(context)
    }

    /** Current user, or null when logged out. Throws [ApiException] (offline) when it cannot tell. */
    suspend fun session(): SessionUser? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$SITE/api/auth/get-session").cacheControl(CacheControl.FORCE_NETWORK).build()
        val text = try {
            client.newCall(request).execute().use { response -> if (response.isSuccessful) response.body.string().trim() else "" }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
        }
        if (text.isEmpty() || text == "null") null
        else AppJson.decodeFromString(SessionResponse.serializer(), text).user?.takeIf { it.isActive }
    }

    /** Saved pages belong to the account that was signed in. */
    private fun clearSavedPages() {
        (context.applicationContext as? com.muhasabah.app.MuhasabahApplication)?.site?.store?.clear()
    }

    suspend fun signOut() {
        clearSavedPages()
        com.muhasabah.app.push.PushSetup.unregister(context)
        runCatching { post("/api/auth/sign-out", "{}") }
        withContext(Dispatchers.Main) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        WebViewCookieJar.forget()
        cachedUser = null
    }
}

/** Saved prayer-time location and the last fetched timing (shown when offline). */
class PrayerStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("prayer", Context.MODE_PRIVATE)

    data class Place(val lat: Double, val lon: Double, val tz: String, val name: String)

    var place: Place
        get() = Place(
            prefs.getFloat("lat", 23.81f).toDouble(),
            prefs.getFloat("lon", 90.41f).toDouble(),
            prefs.getString("tz", null) ?: defaultZone(),
            prefs.getString("name", null) ?: "ঢাকা",
        )
        set(value) {
            prefs.edit()
                .putFloat("lat", value.lat.toFloat())
                .putFloat("lon", value.lon.toFloat())
                .putString("tz", value.tz)
                .putString("name", value.name)
                .apply()
        }

    var lastTiming: PrayerTiming?
        get() = prefs.getString("timing", null)?.let { runCatching { AppJson.decodeFromString(PrayerTiming.serializer(), it) }.getOrNull() }
        set(value) {
            prefs.edit()
                .putString("timing", value?.let { AppJson.encodeToString(PrayerTiming.serializer(), it) })
                .putString("timingDay", LocalDate.now().toString())
                .apply()
            com.muhasabah.app.push.PrayerAlarms.schedule(context)
        }

    val lastTimingIsToday: Boolean get() = prefs.getString("timingDay", null) == LocalDate.now().toString()

    private fun defaultZone(): String = TimeZone.getDefault().id.takeIf { it.isNotBlank() } ?: "Asia/Dhaka"
}
