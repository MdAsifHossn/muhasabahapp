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
    /** The two privacy switches; null when the page does not show them (Ustadhji). */
    val hideFromOthers: Boolean?,
    val hideFromUstadh: Boolean?,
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
    val privacy = flight.firstProps("AmalPrivacyToggle")
    return MeProfile(
        name = name,
        email = flight.firstProps("ChangeEmailForm")?.str("currentEmail").orEmpty(),
        roleLabel = if (at >= 0) t.getOrNull(at + 1).orEmpty() else "",
        genderLabel = gender,
        joined = joined,
        needsGender = genderAction != null || "আপনি ভাই নাকি বোন?" in t,
        hideFromOthers = privacy?.bool("initialHideOthers"),
        hideFromUstadh = privacy?.bool("initialHideUstadh"),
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

/** setAmalPrivacy("others" | "ustadh", hidden) — AmalPrivacyToggle. "others" = everyone except Ustadhji. */
suspend fun SiteBridge.meSetAmalPrivacy(from: String, hidden: Boolean) {
    action("setAmalPrivacy", ME_PROFILE_PATH, from, hidden)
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
data class MeTheme(
    val id: String, val name: String, val dark: Boolean, val group: String, val bg: Long, val card: Long, val primary: Long, val accent: Long,
    /** Optional overrides (themes.ts `fg`, `onPrimary`, `mono`). */
    val fg: Long? = null, val onPrimary: Long? = null, val mono: Boolean = false,
    /** "Cute 3D soft" look: rounder corners, candy gradient hero, puffier shadows. */
    val soft: Boolean = false,
)

private fun th(id: String, name: String, mode: String, group: String, bg: Long, card: Long, primary: Long, accent: Long) =
    MeTheme(id, name, mode == "dark", group, bg or 0xFF000000, card or 0xFF000000, primary or 0xFF000000, accent or 0xFF000000)

private fun cute(id: String, name: String, mode: String, bg: Long, card: Long, primary: Long, accent: Long) =
    th(id, name, mode, "cute", bg, card, primary, accent).copy(soft = true)

/**
 * Theme ids match the website's (lib/themes.ts) so a site theme id still resolves, but the app's
 * colours are its own: dark themes sit on a near-black background, and accents are no longer gold
 * (only the themes named after gold/sand keep it).
 */
val ME_THEMES: List<MeTheme> = listOf(
    th("mono-dark", "ব্ল্যাক — সম্পূর্ণ কালো", "dark", "mono", 0x000000, 0x0a0a0a, 0xffffff, 0xbdbdbd).copy(fg = 0xFFF5F5F5, onPrimary = 0xFF000000, mono = true),
    th("mono-light", "হোয়াইট — সম্পূর্ণ সাদা", "light", "mono", 0xffffff, 0xffffff, 0x0a0a0a, 0x4a4a4a).copy(fg = 0xFF0A0A0A, onPrimary = 0xFFFFFFFF, mono = true),

    // The brand theme, from the logo: deep logo blue with its cyan glow (site default).
    cute("amalnama", "আমলনামা", "light", 0xedf4fc, 0xffffff, 0x1b5a96, 0x22b8dc),
    cute("amalnama-night", "আমলনামা রাত", "dark", 0x07122a, 0x0f2140, 0x7cc4ff, 0x5ee0ef),
    cute("cotton-candy", "কটন ক্যান্ডি", "light", 0xfdf2f8, 0xffffff, 0xec4899, 0x8b5cf6),
    cute("bubble-mint", "বাবল মিন্ট", "light", 0xecfdf5, 0xffffff, 0x10b981, 0x38bdf8),
    cute("sky-candy", "আকাশ ক্যান্ডি", "light", 0xeef2ff, 0xffffff, 0x6366f1, 0x22d3ee),
    cute("peach-puff", "পীচ পাফ", "light", 0xfff4ed, 0xffffff, 0xf97362, 0xf472b6),
    cute("lilac-dream", "লাইলাক স্বপ্ন", "light", 0xf5f3ff, 0xffffff, 0x8b5cf6, 0xf472b6),
    cute("galaxy", "গ্যালাক্সি", "dark", 0x06051a, 0x100e28, 0xa78bfa, 0x22d3ee),
    cute("night-sakura", "রাতের সাকুরা", "dark", 0x0d0610, 0x1a0e1d, 0xf9a8d4, 0xa78bfa),
    cute("jelly-ocean", "জেলি সাগর", "dark", 0x03101a, 0x0a1c2b, 0x2dd4bf, 0xf472b6),

    th("noor-dark", "নূর", "dark", "dark", 0x060a0b, 0x0e1516, 0x5fc4c0, 0xa78bfa),
    th("midnight-blue", "মধ্যরাতের নীল", "dark", "dark", 0x05080f, 0x0d1322, 0x6ea8ff, 0xf472b6),
    th("emerald-night", "পান্না রাত", "dark", "dark", 0x040a07, 0x0b1611, 0x3ddc97, 0x67e8f9),
    th("royal-purple", "রাজকীয় বেগুনি", "dark", "dark", 0x0a0612, 0x140d22, 0xb794f6, 0xf9a8d4),
    th("crimson-night", "রক্তিম রাত", "dark", "dark", 0x0d0608, 0x190d11, 0xff6b81, 0x93c5fd),
    th("amber-dusk", "সন্ধ্যার কমলা", "dark", "dark", 0x0d0906, 0x18120c, 0xff9f5a, 0x7fd6c2),
    th("ocean-deep", "গভীর সাগর", "dark", "dark", 0x031017, 0x0a1c27, 0x38bdf8, 0x34d399),
    th("forest-night", "বনের রাত", "dark", "dark", 0x050b06, 0x0d180f, 0x7bd88f, 0x93c5fd),
    th("rose-noir", "গোলাপি নোয়ার", "dark", "dark", 0x0e070c, 0x1a0e17, 0xf472b6, 0xc4b5fd),
    th("slate-steel", "ইস্পাত ধূসর", "dark", "dark", 0x08090b, 0x121519, 0x8aa4c8, 0x5eead4),
    th("copper-dark", "তামার আভা", "dark", "dark", 0x0d0806, 0x19110c, 0xe8946a, 0x8bd3c7),
    th("teal-coral", "টিল ও প্রবাল", "dark", "dark", 0x041010, 0x0a1e1e, 0x2dd4bf, 0xff8f70),
    th("indigo-gold", "ইন্ডিগো ও গোলাপি", "dark", "dark", 0x070917, 0x10142c, 0x818cf8, 0xf0abfc),
    th("mocha", "মোকা", "dark", "dark", 0x0c0a08, 0x18130f, 0xd4a373, 0xa3c9a8),
    th("aurora", "অরোরা", "dark", "dark", 0x040a10, 0x0c1520, 0x5eead4, 0xc084fc),

    th("noor-light", "নূর", "light", "light", 0xeef5f2, 0xffffff, 0x0f5257, 0xe0607e),
    th("ivory-sand", "হাতির দাঁত", "light", "light", 0xf8f5ee, 0xfffdf8, 0x7c4a12, 0x1f7a6d),
    th("sky-blue", "আকাশি", "light", "light", 0xeef5fc, 0xffffff, 0x1d5fb8, 0x8b5cf6),
    th("rose-petal", "গোলাপ পাপড়ি", "light", "light", 0xfdf0f3, 0xffffff, 0xb8324f, 0x3a8f7e),
    th("lavender", "ল্যাভেন্ডার", "light", "light", 0xf3effb, 0xffffff, 0x6a44c2, 0xec4899),
    th("mint-fresh", "পুদিনা সতেজ", "light", "light", 0xeaf7f0, 0xffffff, 0x17795a, 0x0ea5e9),
    th("peach", "পীচ", "light", "light", 0xfff1e8, 0xffffff, 0xc2562a, 0x2b7f8f),
    th("lemon-zest", "লেবুর রস", "light", "light", 0xf6f9e6, 0xfdfff5, 0x5f7a12, 0xe0607e),
    th("ocean-mist", "সাগর কুয়াশা", "light", "light", 0xeaf3f6, 0xffffff, 0x0e6b8a, 0xe0607e),
    th("sunrise", "সূর্যোদয়", "light", "light", 0xfff4ec, 0xfffaf6, 0xc2410c, 0x2a6f97),
    th("lilac-rose", "লিলাক গোলাপ", "light", "light", 0xf8eef7, 0xffffff, 0x9d2f7f, 0x2f8f6f),
    th("pistachio", "পেস্তা", "light", "light", 0xf1f6e4, 0xfdfff6, 0x4f7a1f, 0x0ea5e9),
    th("denim", "ডেনিম", "light", "light", 0xeef1f7, 0xffffff, 0x2f4a8a, 0xf97362),
    th("sand-dune", "বালিয়াড়ি", "light", "light", 0xf6efe4, 0xfffbf3, 0x9a6b2f, 0x2a7a6a),
    th("cherry-blossom", "চেরি ফুল", "light", "light", 0xfdf2f5, 0xffffff, 0xc23a63, 0x5a7fb8),

    th("desert-gold", "মরুর সোনা", "dark", "special", 0x0d0a04, 0x1a1409, 0xf5c04a, 0xe07b5a),
    th("neon-cyber", "নিয়ন সাইবার", "dark", "special", 0x04040c, 0x0c0c1e, 0x00e5ff, 0xff2bd6),
    th("oasis", "মরুদ্যান", "light", "special", 0xeef5ea, 0xfdfff8, 0x1b6b4a, 0xe07a5f),
    th("royal-navy", "রয়্যাল নেভি", "dark", "special", 0x040916, 0x0b142a, 0x7dd3fc, 0xf0abfc),
    th("dusk", "গোধূলি", "dark", "special", 0x0d0812, 0x190f22, 0xff8a5c, 0xc77dff),
    th("ice", "বরফ নীল", "light", "special", 0xf0f8ff, 0xffffff, 0x0b5fa5, 0x7b61ff),
    th("moonlight", "চন্দ্রালোক", "dark", "special", 0x090c11, 0x131820, 0xcbd5e1, 0xa5b4fc).copy(onPrimary = 0xFF0B1016),
    th("ink-paper", "কাঠ ও কালি", "light", "special", 0xf4f1ea, 0xfffdf8, 0x2b2b2b, 0xb3402a),
    th("lava", "লাভা", "dark", "special", 0x0d0505, 0x1a0c0c, 0xff5a36, 0xff8fab),
    th("spring", "বসন্ত", "light", "special", 0xf1faf0, 0xffffff, 0x2e8b3a, 0xe0689b),
)

val ME_THEME_GROUPS = listOf(
    Triple("cute", "কিউট ৩ডি থিম", "নরম রং, গোল কোণা"),
    Triple("dark", "ডার্ক থিম", "আসল কালো পটভূমি"),
    Triple("light", "লাইট থিম", "দিনের আলোয়"),
    Triple("special", "বিশেষ থিম", "আলাদা মেজাজের"),
    Triple("mono", "সাদা-কালো", "গ্রেডিয়েন্ট ছাড়া"),
)

val ME_RECOMMENDED_THEMES = listOf(
    "amalnama" to "লোগোর নীল — অ্যাপের নিজের থিম (ডিফল্ট)",
    "amalnama-night" to "একই নীল, রাতের জন্য",
    "galaxy" to "রাতে সুন্দর, বেগুনি ও নীল",
    "noor-dark" to "ব্র্যান্ডের সবুজাভ নীল, আসল কালো",
    "midnight-blue" to "রাতে পড়ার জন্য আরামদায়ক",
    "sky-blue" to "দিনের আলোয় পরিষ্কার",
)

/** The site-wide theme Ustadhji set (MyTheme's `siteTheme` prop). */
fun parseMeSiteTheme(flight: Flight): String? = flight.firstProps("MyTheme")?.str("siteTheme")

/**
 * App appearance, stored on this device only (SharedPreferences "settings"):
 * - "themeMode": "system" | "light" | "dark" — what the app theme should follow.
 * - "themeId": a website theme id chosen on this device (null = follow the site theme).
 * - "siteThemeId": the site-wide theme Ustadhji published (last seen), used when themeMode is "system" and no themeId.
 */
object MeSettings {
    private const val FILE = "settings"
    private var flow: MutableStateFlow<String>? = null
    private var idFlow: MutableStateFlow<String?>? = null
    private var siteFlow: MutableStateFlow<String?>? = null

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** "system" / "light" / "dark"; updates live when changed from the settings screen. */
    @Synchronized
    fun themeMode(context: Context): StateFlow<String> =
        (flow ?: MutableStateFlow(prefs(context).getString("themeMode", "system") ?: "system").also { flow = it }).asStateFlow()

    @Synchronized
    fun themeId(context: Context): StateFlow<String?> =
        (idFlow ?: MutableStateFlow(prefs(context).getString("themeId", null)).also { idFlow = it }).asStateFlow()

    @Synchronized
    fun siteThemeId(context: Context): StateFlow<String?> =
        (siteFlow ?: MutableStateFlow(prefs(context).getString("siteThemeId", null)).also { siteFlow = it }).asStateFlow()

    fun setSiteThemeId(context: Context, id: String?) {
        if (siteThemeId(context).value == id) return
        prefs(context).edit().putString("siteThemeId", id).apply()
        siteFlow?.value = id
    }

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
data class MeHadithBookmark(val book: String, val section: Int, val number: Double, val preview: String = "", val savedAt: Long = 0)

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

    fun isSaved(context: Context, book: String, number: Double) = all(context).value.any { it.book == book && it.number == number }

    /** Adds or removes; returns true when it is now saved. */
    @Synchronized
    fun toggle(context: Context, book: String, section: Int, number: Double, preview: String): Boolean {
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

data class MeReminderSettings(val waqt: Boolean = true, val forbidden: Boolean = true, val notify: Boolean = true, val pushMessages: Boolean = true, val special: Boolean = true, val daily: Boolean = true)

/** SharedPreferences "prayer_reminders": waqt / forbidden / notify / pushMessages (defaults all true, as on the site). */
object MePrayerReminders {
    private var state: MutableStateFlow<MeReminderSettings>? = null
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("prayer_reminders", Context.MODE_PRIVATE)

    @Synchronized
    fun settings(context: Context): StateFlow<MeReminderSettings> {
        val s = state ?: prefs(context).let {
            MutableStateFlow(MeReminderSettings(it.getBoolean("waqt", true), it.getBoolean("forbidden", true), it.getBoolean("notify", true), it.getBoolean("pushMessages", true), it.getBoolean("special", true), it.getBoolean("daily", true)))
        }.also { state = it }
        return s.asStateFlow()
    }

    fun update(context: Context, value: MeReminderSettings) {
        prefs(context).edit()
            .putBoolean("waqt", value.waqt)
            .putBoolean("forbidden", value.forbidden)
            .putBoolean("notify", value.notify)
            .putBoolean("pushMessages", value.pushMessages)
            .putBoolean("special", value.special)
            .putBoolean("daily", value.daily)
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
