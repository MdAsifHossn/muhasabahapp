package com.muhasabah.app.data.site

import android.content.Context
import android.util.Log
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.QuranResponse
import com.muhasabah.app.data.SITE
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// ═════════════════════════════════════════════════════════════════════════
//  Server actions passed as props (ToastForm action={…})
// ═════════════════════════════════════════════════════════════════════════
//
// Actions that a server component hands to `<ToastForm action={updateProfile}>` never appear in
// the client JS chunks (only as a `$h<row>` server reference in the page payload), so they can't be
// found by name. Their id is read from the page's own payload (always fresh) and called directly.

/** Server-action id behind a `"$h<row>"` prop value. */
internal fun Flight.meActionId(ref: String?): String? {
    if (ref == null || !ref.startsWith("\$h")) return null
    return (row(ref.substring(2)) as? JsonObject)?.str("id")
}

/** Action ids of every ToastForm on the page, keyed by its success message. */
internal fun Flight.meToastActions(): Map<String, String> {
    val out = HashMap<String, String>()
    for (p in propsOf("ToastForm")) {
        val id = meActionId(p.str("action")) ?: continue
        out[p.str("successMessage").orEmpty()] = id
    }
    return out
}

/** Calls the server action [id] (as the page at [pagePath] would) with one FormData argument. */
internal suspend fun meCallFormAction(client: OkHttpClient, id: String, pagePath: String, form: Form): JsonElement = withContext(Dispatchers.IO) {
    val body = MultipartBody.Builder().setType(MultipartBody.FORM)
    form.fields.forEach { (k, v) -> body.addFormDataPart("_1_$k", v) }
    body.addFormDataPart("0", "[\"\$K1\"]")
    val request = Request.Builder()
        .url(SITE + pagePath)
        .header("Next-Action", id)
        .header("Accept", "text/x-component")
        .header("Origin", SITE)
        .post(body.build())
        .build()
    try {
        client.newBuilder().followRedirects(false).build().newCall(request).execute().use { r ->
            val bytes = r.body.bytes()
            if (r.header("x-action-redirect")?.contains("/login") == true) throw LoggedOutException()
            if (r.code == 404) throw ApiException("পাতাটি পুরনো হয়ে গেছে — রিফ্রেশ করে আবার চেষ্টা করুন।", code = 404)
            val flight = runCatching { Flight.parse(bytes) }.getOrNull()
            val value = (flight?.root as? JsonObject)?.get("a") ?: JsonNull
            meErrorMessage(value)?.let { throw ApiException(it, code = r.code) }
            if (!r.isSuccessful) {
                Log.w("MeData", "action ${r.code}: ${String(bytes, Charsets.UTF_8).take(300)}")
                throw ApiException(if (r.code == 403) "এই কাজের অনুমতি নেই।" else "দুঃখিত, কোনো একটি সমস্যা হয়েছে।", code = r.code)
            }
            value
        }
    } catch (e: IOException) {
        throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
    }
}

private fun meErrorMessage(value: JsonElement): String? {
    val err = (value as? JsonObject)?.get("__error") as? JsonObject ?: return null
    val digest = err["digest"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val parts = digest.split(';')
    if (parts.size >= 3) runCatching { return URLDecoder.decode(parts[2], "UTF-8") }
    return "দুঃখিত, কোনো একটি সমস্যা হয়েছে।"
}

// ═════════════════════════════════════════════════════════════════════════
//  Profile (/dashboard/profile)
// ═════════════════════════════════════════════════════════════════════════

const val ME_PROFILE_PATH = "/dashboard/profile"

data class MeProfile(
    val name: String,
    val email: String,
    val roleLabel: String,
    val genderLabel: String,
    val joined: String,
    /** Gender never set (OTHER) — the page asks "ভাই নাকি বোন?" once. */
    val needsGender: Boolean,
    val hideAmalnama: Boolean,
    val updateNameAction: String?,
    val setGenderAction: String?,
)

fun parseMeProfile(flight: Flight): MeProfile {
    val main = flight.main()
    val t = textLeaves(main)
    val nameInput = findElements(main) { it.type == "input" && it.props?.str("name") == "name" }.firstOrNull()
    val heading = findElements(main) { it.type == "h2" && it.className.contains("text-xl") }.firstOrNull()
    val name = heading?.let { textOf(it.children).trim() }?.ifBlank { null }
        ?: nameInput?.props?.str("defaultValue").orEmpty()
    val at = t.indexOf(name)
    val joined = t.after("যোগদান:").orEmpty()
    val actions = flight.meToastActions()
    val genderAction = actions.entries.firstOrNull { it.key.startsWith("সংরক্ষিত হয়েছে") }?.value
    val gender = if (at >= 0) t.getOrNull(at + 2).orEmpty() else ""
    return MeProfile(
        name = name,
        email = flight.firstProps("ChangeEmailForm")?.str("currentEmail").orEmpty(),
        roleLabel = if (at >= 0) t.getOrNull(at + 1).orEmpty() else "",
        genderLabel = gender,
        joined = joined,
        needsGender = genderAction != null || "আপনি ভাই নাকি বোন?" in t,
        hideAmalnama = flight.firstProps("AmalPrivacyToggle")?.bool("initialHidden") ?: false,
        updateNameAction = actions["নাম আপডেট হয়েছে।"],
        setGenderAction = genderAction,
    )
}

/** updateProfile(formData{name}) — the website's "নাম পরিবর্তন" form. */
suspend fun meUpdateName(client: OkHttpClient, profile: MeProfile, name: String) {
    val id = profile.updateNameAction ?: throw ApiException("এই কাজটি এখন করা যাচ্ছে না।")
    meCallFormAction(client, id, ME_PROFILE_PATH, form("name" to name))
}

/** setOwnGender(formData{gender: MALE|FEMALE}). */
suspend fun meSetGender(client: OkHttpClient, profile: MeProfile, gender: String) {
    val id = profile.setGenderAction ?: throw ApiException("এই কাজটি এখন করা যাচ্ছে না।")
    meCallFormAction(client, id, ME_PROFILE_PATH, form("gender" to gender))
}

/** setHideAmalnama(hidden) — AmalPrivacyToggle. */
suspend fun SiteBridge.meSetHideAmalnama(hidden: Boolean) {
    action("setHideAmalnama", ME_PROFILE_PATH, hidden)
}

/** changeOwnEmail({email, currentPassword}) → (success, message). */
suspend fun SiteBridge.meChangeEmail(email: String, currentPassword: String): Pair<Boolean, String> {
    val r = action("changeOwnEmail", ME_PROFILE_PATH, mapOf("email" to email, "currentPassword" to currentPassword)) as? JsonObject
    return (r?.bool("success") ?: false) to (r?.str("message") ?: "ইমেইল পরিবর্তন করা যায়নি। আবার চেষ্টা করুন।")
}

/**
 * better-auth `authClient.changePassword({currentPassword, newPassword, revokeOtherSessions: true})`.
 * Returns null on success, else the website's error text.
 */
suspend fun meChangePassword(client: OkHttpClient, currentPassword: String, newPassword: String): String? = withContext(Dispatchers.IO) {
    val body = buildJsonObject {
        put("currentPassword", currentPassword)
        put("newPassword", newPassword)
        put("revokeOtherSessions", true)
    }.toString()
    val request = Request.Builder()
        .url("$SITE/api/auth/change-password")
        .header("Origin", SITE)
        .post(body.toRequestBody("application/json".toMediaType()))
        .build()
    val (code, text) = try {
        client.newCall(request).execute().use { it.code to it.body.string() }
    } catch (e: IOException) {
        throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
    }
    when {
        code in 200..299 -> null
        text.contains("INVALID_PASSWORD") -> "বর্তমান পাসওয়ার্ড সঠিক নয়।"
        code == 401 -> throw LoggedOutException()
        else -> "পাসওয়ার্ড পরিবর্তন করা যায়নি। আবার চেষ্টা করুন।"
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Books (/dashboard/books)
// ═════════════════════════════════════════════════════════════════════════

const val ME_BOOKS_PATH = "/dashboard/books"

val ME_BOOK_STATUSES = listOf("PLANNED" to "পরিকল্পিত", "READING" to "পড়ছি", "COMPLETED" to "সম্পন্ন", "PAUSED" to "স্থগিত")

fun meBookStatusLabel(status: String) = ME_BOOK_STATUSES.firstOrNull { it.first == status }?.second ?: status

data class MeBook(
    val id: String,
    val title: String,
    val author: String?,
    val publisher: String?,
    val status: String,
    val pagesRead: Int,
    val totalPages: Int?,
    val lastRead: String?,
) {
    val percent: Int? get() = totalPages?.takeIf { it > 0 }?.let { minOf(Math.round(pagesRead * 100f / it), 100) }
}

data class MeBooks(
    val books: List<MeBook>,
    val totalBooks: Int,
    val reading: Int,
    val totalPages: Int,
    val createAction: String?,
    val logAction: String?,
    val statusAction: String?,
    val deleteAction: String?,
)

private val READ_RE = Regex("পড়া হয়েছে\\s*(\\d+)(?:\\s*/\\s*(\\d+))?\\s*পৃষ্ঠা")

fun parseMeBooks(flight: Flight): MeBooks {
    val main = flight.main()
    val t = textLeaves(main)
    val cards = findElements(main) { el ->
        el.props?.str("data-slot") == "card" && findElements(el.children ?: JsonNull) { it.type == "input" && it.props?.str("name") == "bookId" }.isNotEmpty()
    }
    val books = cards.mapNotNull { card ->
        val body = card.children ?: return@mapNotNull null
        val id = findElements(body) { it.type == "input" && it.props?.str("name") == "bookId" }.firstOrNull()?.props?.str("value") ?: return@mapNotNull null
        val title = findElements(body) { it.type == "h2" }.firstOrNull()?.let { textOf(it.children).trim() }.orEmpty()
        val byline = findElements(body) { it.type == "p" && it.className.contains("mt-0.5") }.firstOrNull()?.let { textOf(it.children).trim() }.orEmpty()
        val parts = byline.split(" • ", limit = 2)
        val author = parts.getOrNull(0)?.takeIf { it.isNotBlank() && it != "লেখক উল্লেখ নেই" }
        val publisher = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
        val leaves = textLeaves(body)
        // Badge = current status; status buttons list every OTHER status.
        val buttons = findElements(body) { it.props?.str("name") == "status" }.mapNotNull { it.props?.str("value") }
        val status = ME_BOOK_STATUSES.map { it.first }.firstOrNull { it !in buttons && buttons.isNotEmpty() }
            ?: ME_BOOK_STATUSES.firstOrNull { it.second in leaves }?.first ?: "READING"
        val allText = textOf(body)
        val m = READ_RE.find(allText)
        val last = Regex("শেষ পাঠ:\\s*([^\\n]+?পৃষ্ঠা)").find(allText)?.groupValues?.get(1)
        MeBook(
            id = id,
            title = title,
            author = author,
            publisher = publisher,
            status = status,
            pagesRead = m?.groupValues?.get(1)?.toIntOrNull() ?: 0,
            totalPages = m?.groupValues?.get(2)?.toIntOrNull(),
            lastRead = last,
        )
    }
    val actions = flight.meToastActions()
    fun stat(label: String) = t.after(label)?.filter { it.isDigit() }?.toIntOrNull()
    return MeBooks(
        books = books,
        totalBooks = stat("মোট বই") ?: books.size,
        reading = stat("পড়ছি") ?: books.count { it.status == "READING" },
        totalPages = stat("মোট পৃষ্ঠা") ?: books.sumOf { it.pagesRead },
        createAction = actions["বই যোগ হয়েছে।"],
        logAction = actions["পাঠ যোগ হয়েছে।"],
        statusAction = actions["অবস্থা পরিবর্তন হয়েছে।"],
        deleteAction = actions["বই মুছে ফেলা হয়েছে।"],
    )
}

private fun need(id: String?) = id ?: throw ApiException("এই কাজটি এখন করা যাচ্ছে না।")

/** createBook(formData{title, author, publisher, totalPages, status}). */
suspend fun meCreateBook(client: OkHttpClient, data: MeBooks, title: String, author: String, publisher: String, totalPages: String, status: String) {
    meCallFormAction(client, need(data.createAction), ME_BOOKS_PATH, form("title" to title, "author" to author, "publisher" to publisher, "totalPages" to totalPages, "status" to status))
}

/** addReadingLog(formData{bookId, pagesRead, note}). */
suspend fun meAddReadingLog(client: OkHttpClient, data: MeBooks, bookId: String, pagesRead: String, note: String) {
    meCallFormAction(client, need(data.logAction), ME_BOOKS_PATH, form("bookId" to bookId, "pagesRead" to pagesRead, "note" to note))
}

/** updateBookStatus(formData{bookId, status}). */
suspend fun meUpdateBookStatus(client: OkHttpClient, data: MeBooks, bookId: String, status: String) {
    meCallFormAction(client, need(data.statusAction), ME_BOOKS_PATH, form("bookId" to bookId, "status" to status))
}

/** deleteBook(formData{bookId}). */
suspend fun meDeleteBook(client: OkHttpClient, data: MeBooks, bookId: String) {
    meCallFormAction(client, need(data.deleteAction), ME_BOOKS_PATH, form("bookId" to bookId))
}

// ═════════════════════════════════════════════════════════════════════════
//  Settings / theme (/dashboard/settings) — device-only, like the website's MyTheme
// ═════════════════════════════════════════════════════════════════════════

/** A website theme (lib/themes.ts): id, name, mode, group and its four swatch colours. */
data class MeTheme(val id: String, val name: String, val dark: Boolean, val group: String, val bg: Long, val card: Long, val primary: Long, val accent: Long)

private fun th(id: String, name: String, mode: String, group: String, bg: Long, card: Long, primary: Long, accent: Long) =
    MeTheme(id, name, mode == "dark", group, bg or 0xFF000000, card or 0xFF000000, primary or 0xFF000000, accent or 0xFF000000)

val ME_THEMES: List<MeTheme> = listOf(
    th("mono-dark", "ব্ল্যাক — সম্পূর্ণ কালো", "dark", "mono", 0x000000, 0x050505, 0xffffff, 0xbdbdbd),
    th("mono-light", "হোয়াইট — সম্পূর্ণ সাদা", "light", "mono", 0xffffff, 0xffffff, 0x0a0a0a, 0x4a4a4a),
    th("noor-dark", "নূর (ডিফল্ট)", "dark", "dark", 0x0a1a1c, 0x102427, 0x5fc4c0, 0xf4f1ea),
    th("midnight-blue", "মধ্যরাতের নীল", "dark", "dark", 0x0b1020, 0x121a30, 0x6ea8ff, 0xf2c96b),
    th("emerald-night", "পান্না রাত", "dark", "dark", 0x07130f, 0x0d1f19, 0x3ddc97, 0xe8c468),
    th("royal-purple", "রাজকীয় বেগুনি", "dark", "dark", 0x120b1f, 0x1b1230, 0xb794f6, 0xf6c177),
    th("crimson-night", "রক্তিম রাত", "dark", "dark", 0x1a0b0f, 0x261319, 0xff6b81, 0xf4c06a),
    th("amber-dusk", "সন্ধ্যার অ্যাম্বার", "dark", "dark", 0x17110a, 0x231a10, 0xffb347, 0x7fd6c2),
    th("ocean-deep", "গভীর সাগর", "dark", "dark", 0x061a24, 0x0b2735, 0x38bdf8, 0xfbbf24),
    th("forest-night", "বনের রাত", "dark", "dark", 0x0a140b, 0x111f13, 0x7bd88f, 0xe6c86e),
    th("rose-noir", "গোলাপি নোয়ার", "dark", "dark", 0x1a0d17, 0x26141f, 0xf472b6, 0xfcd34d),
    th("slate-steel", "ইস্পাত ধূসর", "dark", "dark", 0x0f1216, 0x171c22, 0x8aa4c8, 0xe2b55a),
    th("copper-dark", "তামার আভা", "dark", "dark", 0x160e0a, 0x22150f, 0xe8946a, 0x8bd3c7),
    th("teal-coral", "টিল ও প্রবাল", "dark", "dark", 0x071a1a, 0x0d2a2a, 0x2dd4bf, 0xff8f70),
    th("indigo-gold", "ইন্ডিগো ও সোনা", "dark", "dark", 0x0c0f26, 0x141a3a, 0x818cf8, 0xfbbf24),
    th("mocha", "মোকা", "dark", "dark", 0x14100d, 0x1f1813, 0xd4a373, 0xa3c9a8),
    th("aurora", "অরোরা", "dark", "dark", 0x08121c, 0x0f1d2b, 0x5eead4, 0xc084fc),
    th("noor-light", "নূর (ডিফল্ট)", "light", "light", 0xeef5f2, 0xffffff, 0x0f5257, 0xa5761a),
    th("ivory-sand", "হাতির দাঁত ও বালি", "light", "light", 0xf8f3e8, 0xfffdf8, 0x7c4a12, 0x1f7a6d),
    th("sky-blue", "আকাশি", "light", "light", 0xeef5fc, 0xffffff, 0x1d5fb8, 0xe0912f),
    th("rose-petal", "গোলাপ পাপড়ি", "light", "light", 0xfdf0f3, 0xffffff, 0xb8324f, 0x3a8f7e),
    th("lavender", "ল্যাভেন্ডার", "light", "light", 0xf3effb, 0xffffff, 0x6a44c2, 0xd89a2b),
    th("mint-fresh", "পুদিনা সতেজ", "light", "light", 0xeaf7f0, 0xffffff, 0x17795a, 0xd6862a),
    th("peach", "পীচ", "light", "light", 0xfff1e8, 0xffffff, 0xc2562a, 0x2b7f8f),
    th("lemon-zest", "লেবুর রস", "light", "light", 0xfbf9e6, 0xfffef5, 0x6d7a12, 0xb5562b),
    th("ocean-mist", "সাগর কুয়াশা", "light", "light", 0xeaf3f6, 0xffffff, 0x0e6b8a, 0xc25b3a),
    th("sunrise", "সূর্যোদয়", "light", "light", 0xfff4e0, 0xfffaf0, 0xb8560f, 0x2a6f97),
    th("lilac-rose", "লিলাক গোলাপ", "light", "light", 0xf8eef7, 0xffffff, 0x9d2f7f, 0x2f8f6f),
    th("pistachio", "পেস্তা", "light", "light", 0xf1f6e4, 0xfdfff6, 0x4f7a1f, 0xb8651f),
    th("denim", "ডেনিম", "light", "light", 0xeef1f7, 0xffffff, 0x2f4a8a, 0xd18b2a),
    th("sand-dune", "বালিয়াড়ি", "light", "light", 0xf6efe4, 0xfffbf3, 0x9a6b2f, 0x2a7a6a),
    th("cherry-blossom", "চেরি ফুল", "light", "light", 0xfdf2f5, 0xffffff, 0xc23a63, 0x5a7fb8),
    th("desert-gold", "মরুর সোনা", "dark", "special", 0x1a1408, 0x271d0c, 0xf5c04a, 0xe07b5a),
    th("neon-cyber", "নিয়ন সাইবার", "dark", "special", 0x070712, 0x101024, 0x00e5ff, 0xff2bd6),
    th("oasis", "মরুদ্যান", "light", "special", 0xf2efe0, 0xfffdf2, 0x1b6b4a, 0xd4932a),
    th("royal-navy", "রয়্যাল নেভি", "dark", "special", 0x060d1f, 0x0d1830, 0xd9b45a, 0x4aa3ff),
    th("dusk", "গোধূলি", "dark", "special", 0x140c1c, 0x20132b, 0xff8a5c, 0xc77dff),
    th("ice", "বরফ নীল", "light", "special", 0xf0f8ff, 0xffffff, 0x0b5fa5, 0x7b61ff),
    th("moonlight", "চন্দ্রালোক", "dark", "special", 0x0e1218, 0x171d26, 0xcbd5e1, 0xfcd34d),
    th("ink-paper", "কাঠ ও কালি", "light", "special", 0xf4f1ea, 0xfffdf8, 0x2b2b2b, 0xb3402a),
    th("lava", "লাভা", "dark", "special", 0x140808, 0x211010, 0xff5a36, 0xffc247),
    th("spring", "বসন্ত", "light", "special", 0xf1faf0, 0xffffff, 0x2e8b3a, 0xe0689b),
)

val ME_THEME_GROUPS = listOf(
    Triple("mono", "ব্ল্যাক অ্যান্ড হোয়াইট", "সম্পূর্ণ কালো ও সম্পূর্ণ সাদা — গ্রেডিয়েন্ট ছাড়া"),
    Triple("dark", "ডার্ক থিম", "রাতে পড়ার জন্য — ১৫টি"),
    Triple("light", "লাইট থিম", "দিনের আলোয় — ১৫টি"),
    Triple("special", "বিশেষ থিম", "আলাদা মেজাজের ১০টি"),
)

val ME_RECOMMENDED_THEMES = listOf(
    "noor-dark" to "ডিফল্ট — চোখে আরামদায়ক গাঢ় সবুজাভ নীল",
    "midnight-blue" to "রাতে পড়ার জন্য সেরা, নীল ও সোনালি বাটন",
    "emerald-night" to "পান্না সবুজ — ইসলামী পরিবেশের সাথে মানানসই",
    "noor-light" to "দিনের আলোয় পরিষ্কার ও পেশাদার চেহারা",
    "sky-blue" to "হালকা আকাশি — সতেজ ও আধুনিক",
    "ivory-sand" to "বইয়ের পাতার মতো উষ্ণ, দীর্ঘ পাঠে আরাম",
)

/** The site-wide theme Ustadhji set (MyTheme's `siteTheme` prop). */
fun parseMeSiteTheme(flight: Flight): String? = flight.firstProps("MyTheme")?.str("siteTheme")

/**
 * App appearance, stored on this device only (SharedPreferences "settings"):
 * - "themeMode": "system" | "light" | "dark" — what the app theme should follow.
 * - "themeId": a website theme id chosen on this device (null = follow the site theme).
 */
object MeSettings {
    private const val FILE = "settings"
    private var flow: MutableStateFlow<String>? = null
    private var idFlow: MutableStateFlow<String?>? = null

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** "system" / "light" / "dark"; updates live when changed from the settings screen. */
    @Synchronized
    fun themeMode(context: Context): StateFlow<String> =
        (flow ?: MutableStateFlow(prefs(context).getString("themeMode", "system") ?: "system").also { flow = it }).asStateFlow()

    @Synchronized
    fun themeId(context: Context): StateFlow<String?> =
        (idFlow ?: MutableStateFlow(prefs(context).getString("themeId", null)).also { idFlow = it }).asStateFlow()

    fun setThemeMode(context: Context, mode: String) {
        prefs(context).edit().putString("themeMode", mode).apply()
        themeMode(context)
        flow?.value = mode
    }

    fun setThemeId(context: Context, id: String?) {
        prefs(context).edit().putString("themeId", id).apply()
        themeId(context)
        idFlow?.value = id
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Hadith bookmarks (/dashboard/hadith/bookmarks) — device-only, like the website's localStorage
// ═════════════════════════════════════════════════════════════════════════

/** Same shape as the website's HadithBookmark. */
@Serializable
data class MeHadithBookmark(val book: String, val section: Int, val number: Int, val preview: String = "", val savedAt: Long = 0)

/**
 * Bookmarked hadiths, SharedPreferences "hadith" key "bookmarks" (JSON list, newest first, max 500).
 * The hadith reader should call [toggle]/[isSaved] for its "বুকমার্ক" button.
 */
object MeHadithBookmarks {
    private var state: MutableStateFlow<List<MeHadithBookmark>>? = null
    private val serializer = ListSerializer(MeHadithBookmark.serializer())

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("hadith", Context.MODE_PRIVATE)

    @Synchronized
    fun all(context: Context): StateFlow<List<MeHadithBookmark>> {
        val s = state ?: MutableStateFlow(
            prefs(context).getString("bookmarks", null)?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() } ?: emptyList(),
        ).also { state = it }
        return s.asStateFlow()
    }

    fun isSaved(context: Context, book: String, number: Int) = all(context).value.any { it.book == book && it.number == number }

    /** Adds or removes; returns true when it is now saved. */
    @Synchronized
    fun toggle(context: Context, book: String, section: Int, number: Int, preview: String): Boolean {
        val current = all(context).value
        val exists = current.any { it.book == book && it.number == number }
        val next = if (exists) current.filterNot { it.book == book && it.number == number }
        else (listOf(MeHadithBookmark(book, section, number, preview.take(300), System.currentTimeMillis())) + current).take(500)
        prefs(context).edit().putString("bookmarks", AppJson.encodeToString(serializer, next)).apply()
        state?.value = next
        return !exists
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Prayer reminders (/dashboard/prayer) — device-only, like the website's ReminderSettings
// ═════════════════════════════════════════════════════════════════════════

data class MeReminderSettings(val waqt: Boolean = true, val forbidden: Boolean = true, val notify: Boolean = true, val pushMessages: Boolean = true)

/** SharedPreferences "prayer_reminders": waqt / forbidden / notify / pushMessages (defaults all true, as on the site). */
object MePrayerReminders {
    private var state: MutableStateFlow<MeReminderSettings>? = null
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("prayer_reminders", Context.MODE_PRIVATE)

    @Synchronized
    fun settings(context: Context): StateFlow<MeReminderSettings> {
        val s = state ?: prefs(context).let {
            MutableStateFlow(MeReminderSettings(it.getBoolean("waqt", true), it.getBoolean("forbidden", true), it.getBoolean("notify", true), it.getBoolean("pushMessages", true)))
        }.also { state = it }
        return s.asStateFlow()
    }

    fun update(context: Context, value: MeReminderSettings) {
        prefs(context).edit()
            .putBoolean("waqt", value.waqt)
            .putBoolean("forbidden", value.forbidden)
            .putBoolean("notify", value.notify)
            .putBoolean("pushMessages", value.pushMessages)
            .apply()
        settings(context)
        state?.value = value
        com.muhasabah.app.push.PrayerAlarms.schedule(context)
    }
}

/** Header texts of the website's prayer page ("ঢাকা • হিজরি তারিখ", Bangla date line). */
data class MePrayerHeader(val eyebrow: String, val description: String)

fun parseMePrayerHeader(flight: Flight): MePrayerHeader {
    val t = textLeaves(flight.main())
    val title = t.indexOf("নামাজের সময়")
    return MePrayerHeader(
        eyebrow = if (title > 0) t[title - 1] else "",
        description = if (title >= 0) t.getOrNull(title + 1).orEmpty() else "",
    )
}

/** Same rules as the website's lib/forbidden-times.ts. */
object MeForbidden {
    const val SUNRISE = 15
    const val ZAWAL = 8
    const val SUNSET = 15
    const val NOTE = "সময়গুলো আনুমানিক — সতর্কতার জন্য দুই পাশে কয়েক মিনিট বেশি সময় হাতে রাখুন।"
}

// ═════════════════════════════════════════════════════════════════════════
//  Offline Quran (/dashboard/offline)
// ═════════════════════════════════════════════════════════════════════════

data class MeDownloadState(
    val total: Int = 0,
    val completed: Int = 0,
    val saved: Int = 0,
    val failed: Int = 0,
    val failures: List<Int> = emptyList(),
    val running: Boolean = false,
)

/**
 * Surahs saved for offline reading as the raw `/api/quran/surah/{n}` JSON in
 * `filesDir/quran/{n}.json` (never evicted, unlike the HTTP cache).
 *
 * Quran reader: `MeQuranOffline.read(context, n) ?: app().api.surah(n)` (or try the network first and
 * fall back to [read] when offline).
 */
object MeQuranOffline {
    const val TOTAL = 114
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var cancelled = false

    private val _saved = MutableStateFlow<Set<Int>>(emptySet())
    private val _state = MutableStateFlow<MeDownloadState?>(null)
    private var loaded = false

    /** Saved surah numbers. */
    val saved: StateFlow<Set<Int>> = _saved.asStateFlow()
    /** Current / last batch (null before any). */
    val state: StateFlow<MeDownloadState?> = _state.asStateFlow()

    fun dir(context: Context) = File(context.applicationContext.filesDir, "quran").apply { mkdirs() }
    fun file(context: Context, n: Int) = File(dir(context), "$n.json")

    @Synchronized
    fun refresh(context: Context) {
        val found = dir(context).listFiles()?.mapNotNull { f -> f.name.removeSuffix(".json").toIntOrNull()?.takeIf { f.length() > 0 } }?.toSet().orEmpty()
        _saved.value = found
        loaded = true
    }

    fun ensureLoaded(context: Context) { if (!loaded) refresh(context) }

    fun isSaved(context: Context, n: Int): Boolean = file(context, n).let { it.exists() && it.length() > 0 }

    /** The saved surah, or null when not downloaded. */
    suspend fun read(context: Context, n: Int): QuranResponse? = withContext(Dispatchers.IO) {
        val f = file(context, n)
        if (!f.exists()) return@withContext null
        runCatching { AppJson.decodeFromString(QuranResponse.serializer(), f.readText()) }.getOrNull()
    }

    fun bytesUsed(context: Context): Long = dir(context).listFiles()?.sumOf { it.length() } ?: 0L

    val running: Boolean get() = job?.isActive == true

    /** Downloads [targets] (already-saved ones skipped), 4 at a time; keeps running if the screen closes. */
    fun download(context: Context, client: OkHttpClient, targets: List<Int>): Boolean {
        if (running) return false
        val app = context.applicationContext
        ensureLoaded(app)
        val pending = targets.filter { !isSaved(app, it) }
        if (pending.isEmpty()) return false
        cancelled = false
        _state.value = MeDownloadState(total = pending.size, running = true)
        job = scope.launch {
            val done = AtomicInteger(0)
            val ok = AtomicInteger(0)
            val failures = java.util.Collections.synchronizedList(ArrayList<Int>())
            val gate = Semaphore(4)
            val jobs = pending.map { n ->
                launch {
                    gate.withPermit {
                        if (cancelled || !isActive) return@withPermit
                        val success = runCatching { fetchOne(app, client, n) }.getOrDefault(false)
                        if (success) ok.incrementAndGet() else failures += n
                        done.incrementAndGet()
                        if (success) _saved.value = _saved.value + n
                        _state.value = MeDownloadState(pending.size, done.get(), ok.get(), failures.size, failures.toList().sorted(), true)
                    }
                }
            }
            jobs.forEach { it.join() }
            _state.value = MeDownloadState(pending.size, done.get(), ok.get(), failures.size, failures.toList().sorted(), false)
            refresh(app)
        }
        return true
    }

    fun cancel() { cancelled = true }

    private fun fetchOne(context: Context, client: OkHttpClient, n: Int): Boolean {
        val request = Request.Builder().url("$SITE/api/quran/surah/$n").cacheControl(CacheControl.FORCE_NETWORK).build()
        val text = client.newCall(request).execute().use { if (it.isSuccessful) it.body.string() else return false }
        // Only keep a payload the reader can actually parse.
        val parsed = runCatching { AppJson.decodeFromString(QuranResponse.serializer(), text) }.getOrNull() ?: return false
        if (parsed.ayahs.isEmpty()) return false
        val target = file(context, n)
        val tmp = File(target.parentFile, "$n.json.tmp")
        tmp.writeText(text)
        return tmp.renameTo(target) || run { target.writeText(text); tmp.delete(); true }
    }

    fun clear(context: Context) {
        if (running) return
        dir(context).listFiles()?.forEach { it.delete() }
        _state.value = null
        refresh(context)
    }
}
