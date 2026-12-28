package com.muhasabah.app.data.site

import com.muhasabah.app.data.AppJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

// ── Shared helpers for reading website pages ─────────────────────────────

/**
 * The page's own content, without the site header/menus. Next.js sends layouts and the page as
 * separate segments: `{"f":[[routeTree, seedData, …]]}` where seedData is
 * `[node, {children: childSeed, …}, …]`; the deepest `children` node is the page itself.
 */
fun Flight.main(): JsonElement {
    val f = ((root as? JsonObject)?.get("f") as? kotlinx.serialization.json.JsonArray)?.firstOrNull() as? kotlinx.serialization.json.JsonArray
    var seed = f?.firstOrNull { it is kotlinx.serialization.json.JsonArray && it.size >= 2 && it[1] is JsonObject && !(it[0] is JsonPrimitive && (it[0] as JsonPrimitive).isString) } as? kotlinx.serialization.json.JsonArray
    while (seed != null) {
        val child = (seed[1] as? JsonObject)?.get("children") as? kotlinx.serialization.json.JsonArray
        if (child == null || child.isEmpty()) return seed[0]
        seed = child
    }
    return root
}

/** Decodes client-component props into a model. */
inline fun <reified T> JsonElement.decode(): T = AppJson.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), this)

fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
fun JsonObject.num(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

// ── Dashboard home (/dashboard) ──────────────────────────────────────────

data class StatTile(val label: String, val value: String, val note: String?)

data class DashboardHome(
    val todayTitle: String,
    val todayNote: String,
    val todaySubmitted: Boolean,
    val todayStarted: Boolean,
    val streakLines: List<String>,
    val stats: List<StatTile>,
    val notices: List<String>,
    val review: String?,
    val reviewer: String?,
    val isStaff: Boolean,
    /** A member Ustadhji gave admin power (website admin patch): sees the reviewer panel. */
    val isAmalAdmin: Boolean = false,
)

private val STAT_LABELS = listOf("টানা জমা", "গড় সম্পন্নতা", "জমা দেওয়া দিন", "সম্পন্ন আমল")

fun parseDashboardHome(flight: Flight): DashboardHome {
    val t = textLeaves(flight.main())
    val title = t.firstOrNull { it.startsWith("আজকের আমলনামা") } ?: "আজকের আমলনামা বাকি"
    val titleAt = t.indexOf(title)
    val note = t.drop(titleAt + 1).firstOrNull { it.startsWith("প্রতিদিনের আমলনামা") }.orEmpty()
    val actionAt = t.indexOfFirst { it == "আমলনামা পূরণ করুন" || it.startsWith("দেখুন") }
    val statsAt = t.indexOf(STAT_LABELS[0])
    // Prayer streak card text sits between the action button and the stat tiles.
    val streak = if (actionAt >= 0 && statsAt > actionAt) t.subList(actionAt + 1, statsAt) else emptyList()
    val stats = STAT_LABELS.mapNotNull { label ->
        val i = t.indexOf(label)
        if (i < 0) return@mapNotNull null
        val value = t.getOrNull(i + 1) ?: return@mapNotNull null
        val next = t.getOrNull(i + 2)
        StatTile(label, value, next?.takeIf { it !in STAT_LABELS && it != "কুরআন পড়ুন" && it != "উস্তাদ প্যানেল" })
    }
    val noticeAt = t.indexOf("নোটিশ বোর্ড")
    val reviewAt = t.indexOf("সর্বশেষ উস্তাদের রিভিউ")
    val notices = if (noticeAt >= 0 && reviewAt > noticeAt) t.subList(noticeAt + 1, reviewAt).filter { it != "সব দেখুন" } else emptyList()
    val reviewTexts = if (reviewAt >= 0) t.drop(reviewAt + 1).takeWhile { it != "সব রিভিউ" && !it.startsWith("আজকের নামাজ") } else emptyList()
    val noReview = reviewTexts.firstOrNull()?.startsWith("এখনো কোনো রিভিউ") == true
    return DashboardHome(
        todayTitle = title,
        todayNote = note,
        todaySubmitted = title.contains("জমা হয়েছে"),
        todayStarted = title.contains("খসড়া"),
        streakLines = streak,
        stats = stats,
        notices = notices.filter { !it.startsWith("এখনো কোনো নোটিশ") },
        review = if (noReview) null else reviewTexts.firstOrNull(),
        reviewer = if (noReview) null else reviewTexts.firstOrNull { it.startsWith("—") }?.removePrefix("—")?.trim(),
        isStaff = "উস্তাদ প্যানেল" in t,
        isAmalAdmin = flight.firstProps("UserMenu")?.bool("amalAdmin") == true || "অ্যাডমিন প্যানেল" in t,
    )
}

// ── Daily amalnama (/dashboard/amalnama) ─────────────────────────────────

@Serializable
data class DailyFormItem(
    val id: String,
    val titleBn: String,
    val description: String? = null,
    val category: String = "OTHER",
    val categoryLabel: String = "",
    val inputType: String = "BOOLEAN",
    val targetValue: Double? = null,
    val unit: String? = null,
    val points: Double = 1.0,
    val genderScope: String = "ALL",
    val dayLabel: String? = null,
    val initial: JsonElement? = null,
    /** দ্বীনি বই পাঠ only (website sends it once it supports book names): the books read that day. */
    val books: List<String>? = null,
)

@Serializable
data class DailyFormMeta(
    val title: String = "",
    val weekdayLabel: String = "",
    val banglaDate: String = "",
    val hijriDate: String = "",
    val cycleLabel: String = "",
    val isFriday: Boolean = false,
    val isExcused: Boolean = false,
)

/** What the amalnama page shows for one day. */
data class AmalnamaDay(
    val day: String,
    val items: List<DailyFormItem>,
    val personalNote: String,
    val status: String?,
    val locked: Boolean,
    val meta: DailyFormMeta,
    /** Women only: শরয়ী ওজর switch (null when not shown). */
    val periodDay: Boolean?,
    /** Shown instead of the form (e.g. no amal for this day). */
    val emptyMessage: String?,
    val notices: List<String>,
    /** Set for one of the member's own earlier days (the website allows the last 7): "2026-12-10". */
    val dateKey: String? = null,
    /** The member's own book list, for the দ্বীনি বই পাঠ picker. */
    val bookOptions: List<String> = emptyList(),
)

/** Key in the form's value map that holds the picked book names of a PAGES amal. */
fun booksKey(itemId: String) = "books:" + itemId

/** Same book whatever the spaces or letter case (website: bookKey). */
fun bookKey(title: String) = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFC).replace(Regex("\\s+"), " ").trim().lowercase()

fun parseAmalnama(flight: Flight, day: String, dateKey: String? = null): AmalnamaDay {
    val props = flight.firstProps("DailyForm")
    if (props == null) {
        val t = textLeaves(flight.main()).filter { it != "আজ" && it != "গতকাল" }
        return AmalnamaDay(day, emptyList(), "", null, false, DailyFormMeta(), null, t.joinToString("\n").ifBlank { "এই দিনের জন্য কোনো আমল নেই" }, emptyList(), dateKey)
    }
    val items = (props["items"] as? kotlinx.serialization.json.JsonArray)?.map { it.decode<DailyFormItem>() }.orEmpty()
    val period = flight.firstProps("PeriodToggle")?.bool("isPeriod")
    val info = textLeaves(flight.main()).filter { it.startsWith("উস্তাদজি মোড") || it.startsWith("এই দিনের আমলনামা লক") }
    return AmalnamaDay(
        day = props.str("day") ?: day,
        items = items,
        personalNote = props.str("personalNote").orEmpty(),
        status = props.str("status"),
        locked = props.bool("locked") ?: false,
        meta = props["meta"]?.jsonObject?.decode<DailyFormMeta>() ?: DailyFormMeta(),
        periodDay = period,
        emptyMessage = null,
        notices = info,
        dateKey = props.str("dateKey") ?: dateKey,
        bookOptions = (props["bookOptions"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
    )
}

/**
 * মিসওয়াক-type amal (website: src/lib/amal-tick.ts): a count amal with target 1 that can also just be ticked.
 * A tick is the value true; otherwise the value is the count.
 */
val DailyFormItem.tickOrCount: Boolean get() = inputType == "COUNT" && targetValue == 1.0

/** শুক্রবারের সূরা কাহাফ: "পুরো সূরা পড়েছি" in one tap (all 110 ayats), or the number of ayats read. */
val DailyFormItem.wholeOrAyat: Boolean get() = inputType == "AYAT" && targetValue == 110.0

/** Same rule as the website's calculateAmalItemScore. */
fun amalScore(item: DailyFormItem, value: Any?): Double = when (item.inputType) {
    "BOOLEAN" -> if (value == true) item.points else 0.0
    "TEXT" -> if ((value as? String)?.isNotBlank() == true) item.points else 0.0
    // A ticked count amal (মিসওয়াক) is done.
    else -> if (value == true) item.points else countScore(item, value)
}

private fun countScore(item: DailyFormItem, value: Any?): Double = when {
    else -> {
        val n = ((value as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
        val target = item.targetValue
        if (target == null || target <= 0) (if (n > 0) item.points else 0.0)
        else Math.round(minOf(n / target, 1.0) * item.points * 100) / 100.0
    }
}

fun DailyFormItem.initialValue(): Any = when (inputType) {
    "BOOLEAN" -> (initial as? JsonPrimitive)?.booleanOrNull ?: false
    "TEXT" -> (initial as? JsonPrimitive)?.contentOrNull.orEmpty()
    else -> if (tickOrCount && (initial as? JsonPrimitive)?.booleanOrNull == true) true else (initial as? JsonPrimitive)?.doubleOrNull ?: 0.0
}

/** Calls the website's saveDailyAmalnama with the same form fields its page sends. */
suspend fun SiteBridge.saveAmalnama(day: String, intent: String, note: String, items: List<DailyFormItem>, values: Map<String, Any>, dateKey: String? = null) {
    val f = Form()
        .add("intent", intent)
        .add("day", if (dateKey != null) "today" else day)
        .add("date", dateKey)
        .add("personalNote", note)
    for (item in items) {
        val v = values[item.id]
        if (item.inputType == "BOOLEAN") {
            if (v == true) f.add("item_${item.id}", "on")
        } else {
            val text = when (v) {
                true -> if (item.tickOrCount) "tick" else ""
                is Double -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
                null -> ""
                else -> v.toString()
            }
            f.add("item_${item.id}", text)
            // দ্বীনি বই পাঠ: the picked books, one per line (only when the website knows about books).
            if (item.inputType == "PAGES" && item.books != null) {
                @Suppress("UNCHECKED_CAST")
                f.add("books_${item.id}", (values[booksKey(item.id)] as? List<String> ?: item.books).joinToString("\n"))
            }
        }
    }
    action("saveDailyAmalnama", "/dashboard/amalnama", f)
}

suspend fun SiteBridge.setPeriodDay(day: String) {
    action("setPeriodDay", "/dashboard/amalnama", day)
}
