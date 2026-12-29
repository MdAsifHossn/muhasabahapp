package com.muhasabah.app.data.site

import android.content.Context
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.ContentApi
import com.muhasabah.app.data.QuranResponse
import com.muhasabah.app.data.SITE
import java.io.IOException
import java.net.URLEncoder
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// ═════════════════════════════════════════════════════════════════════════
// Hijri calendar (/calendar) — port of the website's src/lib/hijri.ts.
// Offline: ICU's Umm al-Qura calendar (same as the site's Intl calendar),
// shifted one day for the Bangladesh moon sighting.
// ═════════════════════════════════════════════════════════════════════════

data class HijriDate(val y: Int, val m: Int, val d: Int)

enum class HijriEvent(val label: String, val short: String, val description: String, val night: Boolean = false) {
    NEWYEAR("হিজরি নববর্ষ", "নববর্ষ", "নতুন হিজরি বছরের প্রথম দিন (১ মুহাররম)।"),
    ASHURA("আশুরা", "আশুরা", "মুহাররমের ৯ ও ১০ তারিখ — আশুরার রোজা সুন্নাত (৯–১০ অথবা ১০–১১)।"),
    MIRAJ("শবে মেরাজ", "মেরাজ", "২৭ রজবের রাত — নবীজি ﷺ-এর মেরাজের ঐতিহাসিক স্মরণ।", night = true),
    BARAT("শবে বরাত", "বরাত", "শাবানের মধ্যরাত (১৫ শাবানের রাত)।", night = true),
    RAMADAN("রমজান শুরু", "রমজান", "রহমত, মাগফিরাত ও নাজাতের মাস — ফরজ রোজা শুরু।"),
    QADR("লাইলাতুল কদরের সম্ভাব্য রাত", "কদর", "রমজানের শেষ দশকের বিজোড় রাত — হাজার মাসের চেয়ে উত্তম।", night = true),
    EID_FITR("ঈদুল ফিতর", "ঈদ", "১ শাওয়াল — ঈদুল ফিতর। এদিন রোজা রাখা নিষেধ।"),
    ARAFAH("আরাফার দিন", "আরাফা", "৯ জিলহজ — হাজী নন এমন ব্যক্তির জন্য আরাফার রোজা অত্যন্ত ফজিলতপূর্ণ।"),
    EID_ADHA("ঈদুল আযহা", "ঈদ", "১০ জিলহজ — কুরবানির ঈদ। এদিন রোজা রাখা নিষেধ।"),
    TASHRIQ("আইয়ামে তাশরিক", "তাশরিক", "১১–১৩ জিলহজ — তাকবীরে তাশরিকের দিন; রোজা রাখা নিষেধ।"),
    BID("আইয়ামে বীজ", "বীজ", "প্রতি হিজরি মাসের ১৩, ১৪, ১৫ তারিখ — সুন্নাত নফল রোজা।"),
    MON_THU("সোম ও বৃহস্পতিবার", "সুন্নাত রোজা", "সোমবার ও বৃহস্পতিবারের নফল রোজা সুন্নাত।"),
    ;

    val minor: Boolean get() = this == BID || this == MON_THU
}

/** New or full moon; [at] is the exact moment in Bangladesh time. Only the sky, no observances. */
data class MoonEvent(val full: Boolean, val at: java.time.LocalDateTime) {
    val label: String get() = if (full) "পূর্ণিমা" else "অমাবস্যা"
}

/** Moments of new and full moon: Meeus, Astronomical Algorithms ch. 49 (within a minute or so of the published tables). */
object MoonPhases {
    private val DHAKA = ZoneId.of("Asia/Dhaka")

    /** [half] counts half lunations since the new moon of 6 January 2000: even = new moon, odd = full moon. */
    private fun moment(half: Int): MoonEvent {
        val full = half and 1 != 0
        val k = half / 2.0
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val t4 = t3 * t
        fun sin(degrees: Double) = kotlin.math.sin(Math.toRadians(degrees))
        val e = 1 - 0.002516 * t - 0.0000074 * t2
        val m = 2.5534 + 29.10535670 * k - 0.0000014 * t2 - 0.00000011 * t3
        val a = 201.5643 + 385.81693528 * k + 0.0107582 * t2 + 0.00001238 * t3 - 0.000000058 * t4
        val f = 160.7108 + 390.67050284 * k - 0.0016118 * t2 - 0.00000227 * t3 + 0.000000011 * t4
        val o = 124.7746 - 1.56375588 * k + 0.0020672 * t2 + 0.00000215 * t3
        val c = if (full) doubleArrayOf(-0.40614, 0.17302, 0.01614, 0.01043, 0.00734, -0.00515, 0.00209)
        else doubleArrayOf(-0.40720, 0.17241, 0.01608, 0.01039, 0.00739, -0.00514, 0.00208)
        val jd = 2451550.09766 + 29.530588861 * k + 0.00015437 * t2 - 0.000000150 * t3 + 0.00000000073 * t4 +
            c[0] * sin(a) + c[1] * e * sin(m) + c[2] * sin(2 * a) + c[3] * sin(2 * f) + c[4] * e * sin(a - m) + c[5] * e * sin(a + m) + c[6] * e * e * sin(2 * m) -
            0.00111 * sin(a - 2 * f) - 0.00057 * sin(a + 2 * f) + 0.00056 * e * sin(2 * a + m) - 0.00042 * sin(3 * a) + 0.00042 * e * sin(m + 2 * f) +
            0.00038 * e * sin(m - 2 * f) - 0.00024 * e * sin(2 * a - m) - 0.00017 * sin(o) +
            0.000325 * sin(299.77 + 0.107408 * k - 0.009173 * t2) + 0.000165 * sin(251.88 + 0.016321 * k) + 0.000164 * sin(251.83 + 26.651886 * k) +
            0.000126 * sin(349.42 + 36.412478 * k) + 0.000110 * sin(84.66 + 18.206239 * k)
        // 70 s: dynamical time → clock time in these decades.
        val ms = ((jd - 2440587.5) * 86_400_000.0).toLong() - 70_000L
        return MoonEvent(full, java.time.Instant.ofEpochMilli(ms).atZone(DHAKA).toLocalDateTime())
    }

    /** New and full moons by Bangladesh day, from [from] up to and including [to]. */
    fun between(from: LocalDate, to: LocalDate): Map<LocalDate, MoonEvent> {
        val epoch = LocalDate.of(2000, 1, 6).toEpochDay()
        val half = 29.530588861 / 2
        val first = Math.floor((from.toEpochDay() - epoch) / half).toInt() - 2
        val last = Math.ceil((to.toEpochDay() - epoch) / half).toInt() + 2
        return (first..last).map(::moment).filter { val d = it.at.toLocalDate(); d in from..to }.associateBy { it.at.toLocalDate() }
    }
}

data class HijriDay(
    val date: LocalDate,
    val h: HijriDate,
    /** JS weekday: 0 = Sunday … 6 = Saturday. */
    val weekday: Int,
    /** Column in a Saturday-first week (0 = Saturday … 6 = Friday). */
    val col: Int,
    val events: List<HijriEvent>,
    val bangla: BanglaDay,
    val moon: MoonEvent? = null,
) {
    val major: HijriEvent? get() = events.firstOrNull { !it.minor }
}

/** Bangla calendar day; [m] 0 = বৈশাখ. */
data class BanglaDay(val y: Int, val m: Int, val d: Int)

data class HijriMonth(val month: Int, val year: Int, val days: List<HijriDay>, val gregorianLabel: String, val banglaLabel: String = "")

data class UpcomingHijriEvent(val event: HijriEvent, val date: LocalDate, val daysLeft: Int, val h: HijriDate, val weekday: Int)

object HijriCalendar {
    /** Bangladesh usually sights the moon one day after Saudi Arabia. */
    const val OFFSET_DAYS = -1
    const val MIN_YEAR = 1400
    const val MAX_YEAR = 1500
    private const val DAY_MS = 86_400_000L

    val MONTHS_BN = listOf("মুহাররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি", "জুমাদাল উলা", "জুমাদাল উখরা", "রজব", "শাবান", "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ")
    val MONTHS_AR = listOf("مُحَرَّم", "صَفَر", "رَبِيع الأَوَّل", "رَبِيع الآخِر", "جُمَادَى الأُولَى", "جُمَادَى الآخِرَة", "رَجَب", "شَعْبَان", "رَمَضَان", "شَوَّال", "ذُو القَعْدَة", "ذُو الحِجَّة")
    val GREGORIAN_MONTHS_BN = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
    val BANGLA_MONTHS = listOf("বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন", "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র")
    /** Index = JS weekday (0 = Sunday). */
    val WEEKDAYS_BN = listOf("রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার")
    /** Column headers, week starting Saturday. */
    val WEEK_HEADERS_BN = listOf("শনি", "রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র")
    val LEGEND = HijriEvent.entries.toList()
    private val UPCOMING = listOf(
        HijriEvent.NEWYEAR, HijriEvent.ASHURA, HijriEvent.MIRAJ, HijriEvent.BARAT, HijriEvent.RAMADAN,
        HijriEvent.QADR, HijriEvent.EID_FITR, HijriEvent.ARAFAH, HijriEvent.EID_ADHA, HijriEvent.BID,
    )

    private val calendar: android.icu.util.IslamicCalendar by lazy {
        android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), android.icu.util.ULocale.ROOT).apply {
            calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        }
    }

    fun todayInDhaka(): LocalDate = LocalDate.now(ZoneId.of("Asia/Dhaka"))

    fun weekday(date: LocalDate): Int = if (date.dayOfWeek == DayOfWeek.SUNDAY) 0 else date.dayOfWeek.value

    /** Hijri date (Bangladesh) of a Gregorian calendar day. */
    fun toHijri(date: LocalDate): HijriDate = synchronized(calendar) {
        calendar.timeInMillis = date.toEpochDay() * DAY_MS + OFFSET_DAYS * DAY_MS + DAY_MS / 2
        HijriDate(
            calendar.get(android.icu.util.Calendar.YEAR),
            calendar.get(android.icu.util.Calendar.MONTH) + 1,
            calendar.get(android.icu.util.Calendar.DAY_OF_MONTH),
        )
    }

    /** Gregorian day on which `1 Muharram` of Hijri year [year] falls (Bangladesh). */
    fun yearStart(year: Int): LocalDate {
        val estimateMs = LocalDate.of(622, 7, 19).toEpochDay() * DAY_MS + ((year - 1) * 354.36667 * DAY_MS).toLong()
        val base = LocalDate.ofEpochDay(Math.floorDiv(estimateMs - 25 * DAY_MS, DAY_MS))
        for (i in 0 until 60) {
            val day = base.plusDays(i.toLong())
            val h = toHijri(day)
            if (h.y == year && h.m == 1 && h.d == 1) return day
        }
        return base
    }

    private fun forbiddenFast(h: HijriDate) = (h.m == 10 && h.d == 1) || (h.m == 12 && h.d in 10..13)

    fun eventsFor(h: HijriDate, weekday: Int): List<HijriEvent> {
        val e = ArrayList<HijriEvent>()
        if (h.m == 1 && h.d == 1) e += HijriEvent.NEWYEAR
        if (h.m == 1 && (h.d == 9 || h.d == 10)) e += HijriEvent.ASHURA
        if (h.m == 7 && h.d == 27) e += HijriEvent.MIRAJ
        if (h.m == 8 && h.d == 15) e += HijriEvent.BARAT
        if (h.m == 9 && h.d == 1) e += HijriEvent.RAMADAN
        if (h.m == 9 && h.d >= 21 && h.d % 2 == 1) e += HijriEvent.QADR
        if (h.m == 10 && h.d == 1) e += HijriEvent.EID_FITR
        if (h.m == 12 && h.d == 9) e += HijriEvent.ARAFAH
        if (h.m == 12 && h.d == 10) e += HijriEvent.EID_ADHA
        if (h.m == 12 && h.d in 11..13) e += HijriEvent.TASHRIQ
        if (h.d in 13..15 && h.m != 9 && !forbiddenFast(h)) e += HijriEvent.BID
        if ((weekday == 1 || weekday == 4) && h.m != 9 && !forbiddenFast(h)) e += HijriEvent.MON_THU
        return e
    }

    /** Plain-language fasting / worship notes for the day sheet. */
    fun dayNotes(h: HijriDate, weekday: Int): List<String> {
        val notes = ArrayList<String>()
        if (h.m == 9) notes += "রমজানের ফরজ রোজা।"
        if (forbiddenFast(h)) notes += "এ দিনে রোজা রাখা নিষেধ।"
        if (h.m == 10 && h.d >= 2) notes += "শাওয়ালের ছয়টি নফল রোজা রাখার সুযোগ।"
        if (h.m == 12 && h.d <= 9) notes += "জিলহজের প্রথম দশক — বছরের শ্রেষ্ঠ দিনগুলো; বেশি বেশি তাকবীর, তাহলীল ও নেক আমল।"
        if (weekday == 5) notes += "জুমার দিন — সূরা কাহাফ, বেশি বেশি দরূদ ও আসরের পর দোয়া।"
        return notes
    }

    private fun day(date: LocalDate, moon: MoonEvent? = null): HijriDay {
        val h = toHijri(date)
        val w = weekday(date)
        return HijriDay(date, h, w, (w + 1) % 7, eventsFor(h, w), banglaDay(date), moon)
    }

    fun buildYear(year: Int): List<HijriMonth> {
        val start = yearStart(year)
        val byMonth = sortedMapOf<Int, MutableList<HijriDay>>()
        val moons = MoonPhases.between(start, start.plusDays(360))
        for (i in 0 until 360) {
            val date = start.plusDays(i.toLong())
            val d = day(date, moons[date])
            if (d.h.y != year) break
            byMonth.getOrPut(d.h.m) { ArrayList() } += d
        }
        return byMonth.map { (m, days) -> HijriMonth(m, year, days, gregorianSpan(days.first().date, days.last().date), banglaSpan(days.first().bangla, days.last().bangla)) }
    }

    private fun gregorianSpan(first: LocalDate, last: LocalDate): String {
        val a = GREGORIAN_MONTHS_BN[first.monthValue - 1]
        val b = GREGORIAN_MONTHS_BN[last.monthValue - 1]
        return if (first.year == last.year) {
            if (first.monthValue == last.monthValue) "$a ${bnDigits(first.year)}" else "$a – $b ${bnDigits(last.year)}"
        } else "$a ${bnDigits(first.year)} – $b ${bnDigits(last.year)}"
    }

    private fun banglaSpan(first: BanglaDay, last: BanglaDay): String {
        val a = BANGLA_MONTHS[first.m]
        val b = BANGLA_MONTHS[last.m]
        return when {
            first.y != last.y -> "$a ${bnDigits(first.y)} – $b ${bnDigits(last.y)}"
            first.m != last.m -> "$a – $b ${bnDigits(last.y)}"
            else -> "$a ${bnDigits(first.y)}"
        }
    }

    /** First occurrence (from today) of each major event, nearest first. */
    fun upcomingEvents(today: LocalDate, horizon: Int = 400): List<UpcomingHijriEvent> {
        val found = LinkedHashMap<HijriEvent, UpcomingHijriEvent>()
        var i = 0
        while (i <= horizon && found.size < UPCOMING.size) {
            val d = day(today.plusDays(i.toLong()))
            for (e in d.events) if (e in UPCOMING && e !in found) found[e] = UpcomingHijriEvent(e, d.date, i, d.h, d.weekday)
            i++
        }
        return found.values.sortedBy { it.daysLeft }
    }

    /** Bangladesh revised (2019) Bangla calendar. */
    fun banglaDay(date: LocalDate): BanglaDay {
        val boishakh = LocalDate.of(date.year, 4, 14)
        val startYear = if (!date.isBefore(boishakh)) date.year else date.year - 1
        var offset = (date.toEpochDay() - LocalDate.of(startYear, 4, 14).toEpochDay()).toInt()
        val leap = java.time.Year.isLeap((startYear + 1).toLong())
        val lengths = listOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, if (leap) 30 else 29, 30)
        var month = 0
        while (month < 11 && offset >= lengths[month]) {
            offset -= lengths[month]
            month++
        }
        return BanglaDay(startYear - 593, month, offset + 1)
    }

    /** e.g. "১৯ অগ্রহায়ণ ১৪৩৩". */
    fun banglaDate(date: LocalDate): String = banglaDay(date).let { "${bnDigits(it.d)} ${BANGLA_MONTHS[it.m]} ${bnDigits(it.y)}" }

    /** "রাত ৪:০৭". */
    fun clock(t: java.time.LocalDateTime): String {
        val part = when (t.hour) { in 4..5 -> "ভোর"; in 6..11 -> "সকাল"; in 12..14 -> "দুপুর"; in 15..17 -> "বিকাল"; in 18..19 -> "সন্ধ্যা"; else -> "রাত" }
        return "$part ${bnDigits((t.hour + 11) % 12 + 1)}:${bnDigits("%02d".format(java.util.Locale.ROOT, t.minute))}"
    }

    fun formatHijri(h: HijriDate) = "${bnDigits(h.d)} ${MONTHS_BN[h.m - 1]} ${bnDigits(h.y)} হিজরি"
    fun formatGregorian(g: LocalDate) = "${bnDigits(g.dayOfMonth)} ${GREGORIAN_MONTHS_BN[g.monthValue - 1]} ${bnDigits(g.year)}"
    fun daysLeftLabel(days: Int) = when (days) {
        0 -> "আজ"
        1 -> "আগামীকাল"
        else -> "${bnDigits(days)} দিন বাকি"
    }

    /** Arabic-Indic digits for the Arabic month heading. */
    fun arabicDigits(n: Int) = n.toString().map { c -> if (c in '0'..'9') "٠١٢٣٤٥٦٧٨٩"[c - '0'] else c }.joinToString("")
}

private const val BN = "০১২৩৪৫৬৭৮৯"
private fun bnDigits(v: Any): String = v.toString().map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("")

/** Bangla digits → ASCII. */
fun pagesAsciiDigits(s: String): String = s.map { c -> val i = BN.indexOf(c); if (i >= 0) '0' + i else c }.joinToString("")

/** The website's normalizeIslamicSearch(): Bengali variants, Bengali digits, Arabic without vowel marks. */
fun pagesNormalizeSearch(value: String): String =
    pagesAsciiDigits(
        Normalizer.normalize(value, Normalizer.Form.NFKD).lowercase()
            .replace(Regex("[\\u064b-\\u065f\\u0670\\u06d6-\\u06ed\\u0640\\u200c\\u200d]"), "")
            .replace(Regex("[أإآٱ]"), "ا"),
    ).replace(Regex("\\s+"), " ").trim()

// ═════════════════════════════════════════════════════════════════════════
// Static page data bundled in assets/data by tools/export-pages-data.ts
// (/mahram, /prayer/duas, Quran para starts).
// ═════════════════════════════════════════════════════════════════════════

@Serializable
data class MahramSource(val id: String, val label: String)

@Serializable
data class MahramRelation(
    val id: String,
    val audience: String,
    val name: String,
    val status: String,
    val category: String,
    val note: String = "",
    val source: String = "nisa",
)

@Serializable
data class MahramData(val sources: List<MahramSource>, val relations: List<MahramRelation>)

@Serializable
data class SalatDua(
    val step: Int,
    val title: String,
    val stage: String,
    val location: String,
    val arabic: String,
    val meaning: String,
    val reference: String,
    val note: String? = null,
)

@Serializable
data class SalatDuaData(val stages: List<String>, val duas: List<SalatDua>)

object PagesAssets {
    private val mutex = Mutex()
    private var mahrams: MahramData? = null
    private var salat: SalatDuaData? = null
    private var juz: List<Pair<Int, Int>>? = null

    private suspend fun text(context: Context, name: String): String = withContext(Dispatchers.IO) {
        context.assets.open("data/$name").bufferedReader().use { it.readText() }
    }

    suspend fun mahrams(context: Context): MahramData = mutex.withLock {
        mahrams ?: AppJson.decodeFromString(MahramData.serializer(), text(context, "mahrams.json")).also { mahrams = it }
    }

    suspend fun salatDuas(context: Context): SalatDuaData = mutex.withLock {
        salat ?: AppJson.decodeFromString(SalatDuaData.serializer(), text(context, "salat-duas.json")).also { salat = it }
    }

    /** Para (juz) starts as (surah, ayah), index 0 = para 1. */
    suspend fun juzStarts(context: Context): List<Pair<Int, Int>> = mutex.withLock {
        juz ?: AppJson.decodeFromString(ListSerializer(ListSerializer(Int.serializer())), text(context, "juz-starts.json"))
            .map { it[0] to it[1] }.also { juz = it }
    }
}

// ═════════════════════════════════════════════════════════════════════════
// কিতাবখানা (/library, /library/[id]) — read from the website's pages.
// ═════════════════════════════════════════════════════════════════════════

@Serializable
data class LibraryBookSummary(
    val id: Int,
    val title: String,
    val cover: String? = null,
    val authors: List<String> = emptyList(),
    val size: String = "",
)

data class LibraryFile(val url: String, val ext: String, val size: String)

data class LibraryBookDetail(
    val id: Int,
    val title: String,
    val cover: String?,
    /** Label (লেখক / অনুবাদক …) → names, in page order. */
    val contributors: List<Pair<String, String>>,
    val readUrl: String?,
    val files: List<LibraryFile>,
    val description: String,
    val more: List<LibraryBookSummary>,
)

data class LibrarySearchPage(val books: List<LibraryBookSummary>, val total: Int, val pages: Int)

object PagesLibrary {
    const val SOURCE_URL = "https://islamhouse.com/bn/books/"
    private val mutex = Mutex()
    private var catalogue: List<LibraryBookSummary>? = null
    private var catalogueAt = 0L

    /**
     * The whole catalogue (newest first) as card summaries — the website hands every summary to its
     * "পরে পড়ব" shelf (client component SavedList), so one read gives all books.
     */
    suspend fun catalogue(site: SiteBridge, force: Boolean = false): List<LibraryBookSummary> {
        mutex.withLock {
            val cached = catalogue
            if (!force && cached != null && System.currentTimeMillis() - catalogueAt < 6 * 3600_000L) return cached
        }
        val flight = site.page("/library?view=saved")
        val books = flight.firstProps("SavedList")?.get("books")?.decode<List<LibraryBookSummary>>()
            ?: throw ApiException("বইয়ের তালিকা পাওয়া যায়নি")
        mutex.withLock {
            catalogue = books
            catalogueAt = System.currentTimeMillis()
        }
        return books
    }

    /** One result page of the website's search (same matching as the site: spelling variants, synonyms, description). */
    suspend fun search(site: SiteBridge, query: String, sortByName: Boolean, page: Int): LibrarySearchPage {
        val params = buildList {
            add("q=" + URLEncoder.encode(query, "UTF-8"))
            if (sortByName) add("sort=name")
            if (page > 1) add("page=$page")
        }.joinToString("&")
        val flight = site.page("/library?$params")
        val main = flight.main()
        val ids = bookIds(main)
        val byId = catalogue(site).associateBy { it.id }
        val texts = textLeaves(main)
        val countAt = texts.indexOf("টি বই")
        val total = if (countAt > 0) pagesAsciiDigits(texts[countAt - 1]).trim().toIntOrNull() ?: ids.size else ids.size
        val pages = findElements(main) { it.href?.startsWith("/library?") == true }
            .mapNotNull { Regex("[?&]page=(\\d+)").find(it.href!!)?.groupValues?.get(1)?.toIntOrNull() }
            .maxOrNull()?.coerceAtLeast(page) ?: page
        return LibrarySearchPage(ids.mapNotNull { byId[it] }, total, pages)
    }

    private fun bookIds(node: kotlinx.serialization.json.JsonElement): List<Int> =
        findElements(node) { it.href?.matches(Regex("/library/\\d+")) == true }
            .mapNotNull { it.href!!.removePrefix("/library/").toIntOrNull() }
            .distinct()

    suspend fun book(site: SiteBridge, id: Int): LibraryBookDetail {
        val flight = try {
            site.page("/library/$id")
        } catch (e: ApiException) {
            if (e.code == 404) throw ApiException("বইটি পাওয়া যায়নি") else throw e
        }
        val main = flight.main()
        val article: kotlinx.serialization.json.JsonElement = findElements(main) { it.type == "article" }.firstOrNull()?.props
            ?: throw ApiException("বইটি পাওয়া যায়নি")
        val title = findElements(article) { it.type == "h1" }.firstOrNull()?.let { textOf(it.children).trim() }.orEmpty()
        val cover = findElements(article) { it.type == "img" }.firstOrNull()?.props?.str("src")
        val dts = findElements(article) { it.type == "dt" }.map { textOf(it.children).trim() }
        val dds = findElements(article) { it.type == "dd" }.map { textOf(it.children).trim() }
        val links = findElements(article) { it.type == "a" && it.href?.startsWith("http") == true }
        val readUrl = links.firstOrNull { "পড়ুন" in textLeaves(it.children) }?.href
        val files = links.filter { "bg-muted" in it.className }.map { a ->
            val leaves = textLeaves(a.children)
            LibraryFile(a.href!!, leaves.firstOrNull().orEmpty(), leaves.drop(1).joinToString(" ").removePrefix("•").trim())
        }.distinctBy { it.url }
        val description = findElements(article) { it.type == "p" && "whitespace-pre-line" in it.className }
            .firstOrNull()?.let { textOf(it.children).trim() }.orEmpty()
        val byId = runCatching { catalogue(site).associateBy { it.id } }.getOrDefault(emptyMap())
        val more = bookIds(main).filter { it != id }.mapNotNull { byId[it] }
        return LibraryBookDetail(id, title, cover, dts.zip(dds), readUrl ?: files.firstOrNull()?.url, files, description, more)
    }
}

/** "পরে পড়ব" — saved book ids on this device (like the website's localStorage list). */
class LibrarySavedStore(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    val saved: List<Int>
        get() = prefs.getString("saved", null)?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList()

    /** Returns true when the book is now saved. */
    fun toggle(id: Int): Boolean {
        val current = saved
        val added = id !in current
        val next = if (added) listOf(id) + current else current - id
        prefs.edit().putString("saved", next.joinToString(",")).apply()
        return added
    }
}

// ═════════════════════════════════════════════════════════════════════════
// Quran extras: para (juz) reader, reciter/script, tafsir, reading progress,
// bookmarks / favourites / last read (website: /quran, /api/quran/*).
// ═════════════════════════════════════════════════════════════════════════

data class QuranReciter(val id: String, val name: String)

val QURAN_RECITERS = listOf(
    QuranReciter("ar.alafasy", "মিশারি রাশেদ আলাফাসি"),
    QuranReciter("ar.abdurrahmaansudais", "আব্দুর রহমান আস-সুদাইস"),
    QuranReciter("ar.abdulbasitmurattal", "আব্দুল বাসিত (মুরাত্তাল)"),
    QuranReciter("ar.husary", "মাহমুদ খলীল আল-হুসারী"),
    QuranReciter("ar.mahermuaiqly", "মাহির আল-মুআইকলি"),
    QuranReciter("ar.minshawi", "মুহাম্মাদ সিদ্দীক আল-মিনশাভী"),
)

data class TafsirOption(val id: Int, val label: String, val fullName: String)

val TAFSIR_OPTIONS = listOf(
    TafsirOption(164, "ইবনে কাসীর", "তাফসীর ইবনে কাসীর"),
    TafsirOption(166, "আবু বকর জাকারিয়া", "তাফসীর আবু বকর জাকারিয়া"),
    TafsirOption(165, "আহসানুল বায়ান", "তাফসীর আহসানুল বায়ান"),
)

@Serializable
data class TafsirText(val surah: Int, val ayah: Int, val tafsirId: Int, val tafsirName: String = "", val text: String = "")

@Serializable
data class QuranProgressRecord(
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
)

@Serializable
data class QuranPrefs(
    /** "both" | "arabic" | "bangla" | "mushaf" (website default: mushaf). */
    val view: String = "mushaf",
    val arabicPx: Int = 30,
    val banglaPx: Int = 17,
    /** "indopak" | "uthmani". */
    val script: String = "indopak",
    /** emerald | night | mint | paper | cream | app. */
    val theme: String = "emerald",
    val reciter: String = "ar.alafasy",
    val speed: Float = 1f,
    val repeat: Int = 1,
)

@Serializable
data class QuranLastRead(val mode: String, val id: Int, val surah: Int, val ayah: Int, val at: Long)

@Serializable
data class QuranBookmark(val surah: Int, val ayah: Int, val at: Long)

/** Per-device Quran state (like the website's localStorage): prefs, last read, bookmarks, favourites. */
class QuranLocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("quran_reader", Context.MODE_PRIVATE)

    var readerPrefs: QuranPrefs
        get() = prefs.getString("prefs", null)?.let { runCatching { AppJson.decodeFromString(QuranPrefs.serializer(), it) }.getOrNull() } ?: QuranPrefs()
        set(value) = prefs.edit().putString("prefs", AppJson.encodeToString(QuranPrefs.serializer(), value)).apply()

    var lastRead: QuranLastRead?
        get() = prefs.getString("last", null)?.let { runCatching { AppJson.decodeFromString(QuranLastRead.serializer(), it) }.getOrNull() }
        set(value) = prefs.edit().putString("last", value?.let { AppJson.encodeToString(QuranLastRead.serializer(), it) }).apply()

    val bookmarks: List<QuranBookmark>
        get() = prefs.getString("bookmarks", null)?.let {
            runCatching { AppJson.decodeFromString(ListSerializer(QuranBookmark.serializer()), it) }.getOrNull()
        } ?: emptyList()

    /** Toggles an ayah bookmark; true when it is now bookmarked. */
    fun toggleBookmark(surah: Int, ayah: Int): Boolean {
        val current = bookmarks
        val exists = current.any { it.surah == surah && it.ayah == ayah }
        val next = if (exists) current.filterNot { it.surah == surah && it.ayah == ayah }
        else (listOf(QuranBookmark(surah, ayah, System.currentTimeMillis())) + current).take(200)
        prefs.edit().putString("bookmarks", AppJson.encodeToString(ListSerializer(QuranBookmark.serializer()), next)).apply()
        return !exists
    }

    val favourites: List<Int>
        get() = prefs.getString("favourites", null)?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList()

    fun toggleFavourite(surah: Int): Boolean {
        val current = favourites
        val added = surah !in current
        prefs.edit().putString("favourites", (if (added) listOf(surah) + current else current - surah).joinToString(",")).apply()
        return added
    }
}

object PagesQuran {
    const val TOTAL_AYAHS = 6236

    /** Surah or para ayahs, with the chosen reciter's audio and script (website /api/quran/[mode]/[id]). */
    suspend fun load(api: ContentApi, mode: String, id: Int, reciter: String, script: String): QuranResponse {
        val r = api.get("/api/quran/$mode/$id?reciter=${URLEncoder.encode(reciter, "UTF-8")}&script=$script", QuranResponse.serializer())
        if (r.ayahs.isEmpty()) throw ApiException("আয়াত লোড করা যায়নি")
        return r.copy(ayahs = r.ayahs.map { it.copy(arabic = stripBismillah(it.arabic, it.surahNumber, it.numberInSurah)) })
    }

    suspend fun tafsir(api: ContentApi, surah: Int, ayah: Int, tafsirId: Int): TafsirText =
        api.get("/api/quran/tafsir?surah=$surah&ayah=$ayah&id=$tafsirId", TafsirText.serializer())

    /** One ayah with its translation (for the stand-alone tafsir screen). */
    suspend fun ayah(api: ContentApi, surah: Int, ayah: Int): Ayah? =
        api.get("/api/quran/surah/$surah", QuranResponse.serializer()).ayahs.firstOrNull { it.numberInSurah == ayah }

    /** The account's reading progress; null when none saved. Throws [LoggedOutException] for guests. */
    suspend fun progress(client: OkHttpClient): QuranProgressRecord? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$SITE/api/quran/progress").cacheControl(CacheControl.FORCE_NETWORK).build()
        try {
            client.newCall(request).execute().use { r ->
                if (r.code == 401) throw LoggedOutException()
                if (!r.isSuccessful) throw ApiException("অগ্রগতি পাওয়া যায়নি (${r.code})", code = r.code)
                val text = r.body.string().trim()
                if (text.isEmpty() || text == "null") null else AppJson.decodeFromString(QuranProgressRecord.serializer(), text)
            }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
        }
    }

    /** Same body as the website reader's POST /api/quran/progress (newRead = only newly seen global ayahs). */
    suspend fun saveProgress(
        client: OkHttpClient,
        mode: String,
        surah: Int,
        juz: Int?,
        ayahInSurah: Int,
        globalAyah: Int,
        prefs: QuranPrefs,
        newRead: Collection<Int>,
    ): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("mode", mode)
            put("surah", surah)
            if (juz != null) put("juz", juz) else put("juz", JsonNull)
            put("ayahInSurah", ayahInSurah)
            put("globalAyah", globalAyah)
            put("viewMode", prefs.view)
            put("fontSize", if (prefs.arabicPx <= 26) "small" else if (prefs.arabicPx >= 36) "large" else "medium")
            put("reciter", prefs.reciter)
            put("newRead", buildJsonArray { newRead.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        }
        val request = Request.Builder()
            .url("$SITE/api/quran/progress")
            .header("Origin", SITE)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        runCatching { client.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
    }

    private const val BISMILLAH_PLAIN = "بسم الله الرحمن الرحيم"

    private fun plainArabic(s: String) = Normalizer.normalize(s, Normalizer.Form.NFKD)
        .replace(Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]"), "")
        .replace(Regex("[ٱأإآ]"), "ا")
        .replace("ی", "ي")
        .replace(Regex("\\s+"), " ").trim()

    fun hasBismillahHeader(surah: Int) = surah != 1 && surah != 9

    /** Ayah 1 never repeats the bismillah — the reader shows it once as a header. */
    fun stripBismillah(text: String, surah: Int, numberInSurah: Int): String {
        val clean = text.removePrefix("﻿")
        if (numberInSurah != 1 || !hasBismillahHeader(surah)) return clean
        val words = clean.trim().split(Regex("\\s+"))
        if (words.size < 4 || plainArabic(words.take(4).joinToString(" ")) != BISMILLAH_PLAIN) return clean
        return words.drop(4).joinToString(" ")
    }

    /** Tafsir HTML → readable plain paragraphs (headings kept as their own lines). */
    fun tafsirPlain(html: String): String =
        androidx.core.text.HtmlCompat.fromHtml(html, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
}
