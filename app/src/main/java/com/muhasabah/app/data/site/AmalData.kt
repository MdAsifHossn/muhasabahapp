package com.muhasabah.app.data.site

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// Reports of the member's own amalnama: history, grid, progress, leaderboard.
// All these website pages are server-rendered (no client props), so they are read from markup.

// ── Small helpers ────────────────────────────────────────────────────────

private const val AMAL_BN = "০১২৩৪৫৬৭৮৯"
private val AMAL_DATE_KEY = Regex("^\\d{4}-\\d{2}-\\d{2}$")
private val AMAL_OBJECT_ID = Regex("^[a-f\\d]{24}$", RegexOption.IGNORE_CASE)

/** "৯২" / "92" / "১৩ দিন" → 92 / 13 (first number in the text). */
fun amalNumber(text: String?): Int? {
    if (text == null) return null
    val latin = text.map { c -> AMAL_BN.indexOf(c).let { if (it >= 0) '0' + it else c } }.joinToString("")
    return Regex("\\d+").find(latin)?.value?.toIntOrNull()
}

/** Today's date in Bangladesh (the website's day boundary). */
fun amalToday(): LocalDate = LocalDate.now(ZoneId.of("Asia/Dhaka"))

/** How many days before today [key] (yyyy-MM-dd) is; null for a bad key. */
fun amalDaysAgo(key: String): Long? = runCatching { ChronoUnit.DAYS.between(LocalDate.parse(key), amalToday()) }.getOrNull()

/** A React element with its key. */
private class KElement(val type: String?, val key: String?, val props: JsonObject?) {
    val className: String get() = props?.str("className").orEmpty()
    val children: JsonElement? get() = props?.get("children")
    fun attr(name: String): String? = props?.str(name)
    fun style(name: String): String? = (props?.get("style") as? JsonObject)?.str(name)
}

private fun JsonElement.kElement(): KElement? {
    val a = this as? JsonArray ?: return null
    if (a.size < 4 || (a[0] as? JsonPrimitive)?.contentOrNull != "$") return null
    return KElement((a[1] as? JsonPrimitive)?.contentOrNull, (a[2] as? JsonPrimitive)?.contentOrNull, a[3] as? JsonObject)
}

private fun kWalk(node: JsonElement?, visit: (KElement) -> Unit) {
    when (node) {
        is JsonArray -> {
            val el = node.kElement()
            if (el != null) {
                visit(el)
                el.props?.values?.forEach { kWalk(it, visit) }
            } else node.forEach { kWalk(it, visit) }
        }
        is JsonObject -> node.values.forEach { kWalk(it, visit) }
        else -> Unit
    }
}

private fun kFind(node: JsonElement?, predicate: (KElement) -> Boolean): List<KElement> {
    val out = ArrayList<KElement>()
    kWalk(node) { if (predicate(it)) out += it }
    return out
}

/** The element children directly below [node] (through fragments / arrays, not into elements). */
private fun kChildren(node: JsonElement?): List<KElement> {
    val out = ArrayList<KElement>()
    fun go(n: JsonElement?) {
        when (n) {
            is JsonArray -> {
                val el = n.kElement()
                if (el != null) out += el else n.forEach { go(it) }
            }
            else -> Unit
        }
    }
    go(node)
    return out
}

private fun KElement.leaves(): List<String> = textLeaves(children)

// ── Prayer streak card (grid + progress) ─────────────────────────────────

data class AmalStreak(
    val label: String,
    val current: Int,
    val best: Int,
    val motivation: String,
    /** Last 14 days: true = every waqt, false = missed, null = not applicable / pending. */
    val recent: List<Boolean?>,
    val todayDone: Int?,
    val todayTotal: Int?,
)

private fun parseAmalStreak(main: JsonElement): AmalStreak? {
    val section = kFind(main) { it.type == "section" && it.attr("aria-label")?.endsWith("ধারাবাহিকতা") == true }.firstOrNull() ?: return null
    val t = section.leaves()
    val bestAt = t.indexOf("সর্বোচ্চ")
    val todayAt = t.lastIndexOf("আজ")
    val recent = kFind(section.children) { it.type == "span" && it.attr("title") != null }.map {
        when (it.attr("title")) {
            "সব ওয়াক্ত" -> true
            "মিস হয়েছে" -> false
            else -> null
        }
    }
    return AmalStreak(
        label = section.attr("aria-label")!!.removeSuffix("ধারাবাহিকতা").trim(),
        current = amalNumber(t.after("টানা")) ?: 0,
        best = amalNumber(t.getOrNull(bestAt + 1)) ?: 0,
        motivation = if (bestAt >= 0) t.getOrNull(bestAt + 2)?.takeIf { it != "আজ" }.orEmpty() else "",
        recent = recent,
        todayDone = if (todayAt > bestAt && bestAt >= 0) amalNumber(t.getOrNull(todayAt + 1)) else null,
        todayTotal = if (todayAt > bestAt && bestAt >= 0) amalNumber(t.getOrNull(todayAt + 3)) else null,
    )
}

// ── History (/dashboard/amalnama/history) ────────────────────────────────

data class AmalHistoryDay(
    val key: String,
    val dayNumber: String,
    val weekday: String,
    val dateLabel: String,
    val isPeriodDay: Boolean,
    /** "SUBMITTED", "DRAFT" or null (no entry). */
    val status: String?,
    val percent: Int?,
    val missed: List<String>,
) {
    val isFriday: Boolean get() = weekday.startsWith("শুক্র")
}

data class AmalHistory(
    val average: Int?,
    val entered: String,
    val streak: String,
    val days: List<AmalHistoryDay>,
)

fun parseAmalHistory(flight: Flight): AmalHistory {
    val main = flight.main()
    val t = textLeaves(main)
    val enteredAt = t.indexOf("এন্ট্রি")
    val entered = if (enteredAt >= 0) t.subList(enteredAt + 1, minOf(t.size, enteredAt + 4)).joinToString("") else "—"
    val days = kFind(main) { it.type == "li" && it.key?.matches(AMAL_DATE_KEY) == true }.map { li ->
        val leaves = li.leaves()
        val missAt = leaves.indexOf("মিস:")
        val head = if (missAt >= 0) leaves.subList(0, missAt) else leaves
        val status = when {
            "খসড়া" in head -> "DRAFT"
            "জমা" in head -> "SUBMITTED"
            else -> null
        }
        val pct = head.lastOrNull()?.takeIf { it.endsWith("%") }
        AmalHistoryDay(
            key = li.key!!,
            dayNumber = head.getOrNull(0).orEmpty(),
            weekday = head.getOrNull(1).orEmpty(),
            dateLabel = head.getOrNull(2).orEmpty(),
            isPeriodDay = "মাসিক" in head,
            status = status,
            percent = amalNumber(pct),
            missed = if (missAt >= 0) leaves.drop(missAt + 1).joinToString(", ").split(", ").filter { it.isNotBlank() } else emptyList(),
        )
    }
    return AmalHistory(
        average = amalNumber(t.after("গড়")),
        entered = entered,
        streak = t.after("টানা")?.let { "$it দিন" } ?: "—",
        days = days,
    )
}

// ── Grid (/dashboard/amalnama/grid) ──────────────────────────────────────

/** Grid windows the app offers. "14" is not a website window: it loads "30" and keeps the last 14 days. */
val AMAL_GRID_RANGES = listOf("7" to "৭ দিন", "14" to "১৪ দিন", "30" to "৩০ দিন", "40" to "৪০ দিন", "all" to "সব সময়")

/** The website window to load for an app window. */
fun amalSiteRange(days: String): String = if (days == "14") "30" else days

enum class AmalCellState { DONE, PARTIAL, MISSED, NO_ENTRY, EXEMPT, OFF_DAY }

/** [books]: দ্বীনি বই পাঠ — the books read that day (website attribute data-books, one per line). */
data class AmalGridCell(val state: AmalCellState, val value: String, val unit: String?, val books: List<String> = emptyList())

/** Every book read on the given days (column indexes), once each, in the order first read. */
fun AmalGrid.booksOn(columns: Iterable<Int>): List<String> {
    val seen = LinkedHashMap<String, String>()
    for (i in columns) for (row in rows) for (b in row.cells.getOrNull(i)?.books.orEmpty()) seen.putIfAbsent(bookKey(b), b)
    return seen.values.toList()
}

data class AmalGridColumn(
    val key: String,
    val dayNumber: String,
    val weekday: String,
    val fullLabel: String,
    val isPeriodDay: Boolean,
    val isToday: Boolean,
    val isFriday: Boolean,
    /** Day completion; null = no entry. */
    val percent: Int?,
    /** Staff only: the day's entry id (delete) — present when the website shows the edit/delete buttons. */
    val entryId: String?,
    val canManage: Boolean,
)

data class AmalGridRow(
    val id: String,
    val title: String,
    val note: String,
    val cells: List<AmalGridCell>,
    val missedCount: Int,
    val anyDone: Boolean,
    /** What is counted (মিনিট, পৃষ্ঠা, আয়াত, বার); null for a plain tick. */
    val unit: String? = null,
)

data class AmalSummaryStat(val label: String, val value: String, val note: String?)

data class AmalComment(val id: String?, val text: String, val meta: String)

data class AmalPickMember(val id: String, val name: String, val gender: String)

data class AmalGrid(
    val title: String,
    val eyebrow: String,
    val badges: List<String>,
    val warning: String?,
    val members: List<AmalPickMember>,
    val selectedMemberId: String?,
    val memberId: String?,
    val memberName: String,
    val streak: AmalStreak?,
    val windowLabel: String,
    val stats: List<AmalSummaryStat>,
    val topMissed: List<Pair<String, String>>,
    val columns: List<AmalGridColumn>,
    val rows: List<AmalGridRow>,
    val totalPercent: String,
    val truncatedNote: String?,
    val comments: List<AmalComment>,
    val showComments: Boolean,
    /** Staff only: add-comment box target (member id, name). */
    val commentTarget: Pair<String, String>?,
    val isSelf: Boolean,
    /** Shown instead of the grid (hidden amalnama / no days). */
    val message: String?,
)

fun amalGridPath(days: String, member: String?): String =
    "/dashboard/amalnama/grid?days=$days" + (member?.let { "&member=$it" } ?: "")

private fun cellState(className: String): AmalCellState = when {
    "bg-success-soft" in className -> AmalCellState.DONE
    "bg-warning-soft" in className -> AmalCellState.PARTIAL
    "bg-danger-soft" in className -> AmalCellState.MISSED
    "bg-female-soft" in className -> AmalCellState.EXEMPT
    "bg-surface-sunken" in className -> AmalCellState.NO_ENTRY
    else -> AmalCellState.OFF_DAY
}

fun parseAmalGrid(flight: Flight): AmalGrid {
    val main = flight.main()
    val t = textLeaves(main)
    val picker = flight.firstProps("MemberPicker")
    val members = (picker?.get("members") as? JsonArray)?.mapNotNull { m ->
        val o = m as? JsonObject ?: return@mapNotNull null
        AmalPickMember(o.str("id") ?: return@mapNotNull null, o.str("name").orEmpty(), o.str("gender").orEmpty())
    }.orEmpty()

    // Columns (day headers) and their completion footer.
    val footer = kFind(main) { it.type == "td" && it.key?.startsWith("foot-") == true }
        .associate { it.key!!.removePrefix("foot-") to it }
    val columns = kFind(main) { it.type == "th" && it.attr("scope") == "col" && it.key?.matches(AMAL_DATE_KEY) == true }.map { th ->
        val leaves = th.leaves()
        val actions = kFind(th.children) { it.type == "\$C:DailyEntryActions" }.firstOrNull()
        val foot = footer[th.key]
        val cls = th.className
        AmalGridColumn(
            key = th.key!!,
            dayNumber = leaves.getOrNull(0).orEmpty(),
            weekday = leaves.getOrNull(1).orEmpty(),
            fullLabel = th.attr("title").orEmpty().trim(),
            isPeriodDay = "bg-female-soft" in cls,
            isToday = "bg-gold-soft" in cls,
            isFriday = leaves.getOrNull(1)?.startsWith("শুক্র") == true,
            percent = foot?.leaves()?.firstOrNull()?.takeIf { it.endsWith("%") }?.let(::amalNumber),
            entryId = actions?.props?.str("entryId"),
            canManage = actions != null,
        )
    }
    val memberId = kFind(main) { it.type == "\$C:DailyEntryActions" }.firstOrNull()?.props?.str("memberId")

    // Rows: one per amal.
    val tbody = kFind(main) { it.type == "tbody" }.firstOrNull()
    val rows = kChildren(tbody?.children).filter { it.type == "tr" }.mapNotNull { tr ->
        val cells = kChildren(tr.children)
        val head = cells.firstOrNull { it.type == "th" } ?: return@mapNotNull null
        val headLeaves = head.leaves()
        val dayCells = cells.filter { it.type == "td" && it.key != null }
        val total = cells.lastOrNull { it.type == "td" && it.key == null }?.leaves().orEmpty()
        AmalGridRow(
            id = tr.key.orEmpty(),
            title = headLeaves.firstOrNull().orEmpty(),
            unit = head.attr("data-unit")?.trim()?.takeIf(String::isNotEmpty),
            note = headLeaves.drop(1).joinToString(" ").replace(" • ", " • ").replace(Regex("\\s+"), " ").trim(),
            cells = dayCells.map { td ->
                val leaves = td.leaves()
                AmalGridCell(
                    cellState(td.className), leaves.getOrNull(0).orEmpty(), leaves.getOrNull(1),
                    td.attr("data-books")?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
                )
            },
            missedCount = total.firstOrNull()?.let(::amalNumber) ?: 0,
            anyDone = total.firstOrNull() == "✓",
        )
    }

    // Summary.
    val summary = kFind(main) { it.type == "section" && it.attr("aria-label") == "সারসংক্ষেপ" }.firstOrNull()
    val stats = kFind(summary?.children) { it.type == "div" && it.className.startsWith("min-w-0 rounded-2xl") }.map { d ->
        val l = d.leaves()
        AmalSummaryStat(l.getOrNull(0).orEmpty(), l.getOrNull(1).orEmpty(), l.getOrNull(2))
    }
    val topMissed = kFind(summary?.children) { it.type == "li" }.map { li ->
        val l = li.leaves()
        l.firstOrNull().orEmpty() to l.drop(1).joinToString(" ")
    }
    val summaryLeaves = summary?.leaves().orEmpty()
    val windowLabel = summaryLeaves.after("•") ?: ""

    // Comments.
    val commentBlocks = kFind(main) { it.type == "div" && "rounded-xl bg-gold-soft px-3" in it.className }
    val comments = commentBlocks.map { block ->
        val ps = kFind(block.children) { it.type == "p" }
        AmalComment(
            id = kFind(block.children) { it.type == "\$C:CommentDeleteButton" }.firstOrNull()?.props?.str("commentId"),
            text = textOf(ps.getOrNull(0)?.children),
            meta = textOf(ps.getOrNull(1)?.children),
        )
    }
    val form = flight.firstProps("CommentForm")
    val hasTable = kFind(main) { it.type == "table" }.isNotEmpty()
    val headerTitle = t.getOrNull(1).orEmpty()
    val message = when {
        hasTable -> null
        "এই সময়ে কোনো দিন নেই" in t -> "এই সময়ে কোনো দিন নেই\nসদস্য যোগ দেওয়ার পরের দিনগুলো এখানে দেখা যাবে।"
        "সদস্য পাওয়া যায়নি" in t -> "সদস্য পাওয়া যায়নি\nঅন্য সদস্য বেছে আবার চেষ্টা করুন।"
        else -> t.filter { it.startsWith("উস্তাদজির আমলনামা ব্যক্তিগত") || it.startsWith("সদস্যটি তার আমলনামা গোপন") }
            .firstOrNull() ?: "এই আমলনামা দেখা যাচ্ছে না।"
    }
    val caption = kFind(main) { it.type == "caption" }.firstOrNull()?.let { textOf(it.children) }.orEmpty()
    return AmalGrid(
        title = headerTitle,
        eyebrow = t.getOrNull(0).orEmpty(),
        badges = t.drop(3).takeWhile { it != "১ দিন" }.filter { it.length < 30 && !it.startsWith("আপনি শুধুমাত্র") },
        warning = t.firstOrNull { it.startsWith("আপনি শুধুমাত্র নিজের আমলনামা") },
        members = members,
        selectedMemberId = picker?.str("selectedId"),
        memberId = memberId ?: form?.str("memberId") ?: picker?.str("selectedId"),
        memberName = form?.str("memberName") ?: caption.substringBefore(" — ").ifBlank { headerTitle },
        streak = parseAmalStreak(main),
        windowLabel = windowLabel,
        stats = stats,
        topMissed = topMissed,
        columns = columns,
        rows = rows,
        totalPercent = kFind(kFind(main) { it.type == "tfoot" }.firstOrNull()?.children) { it.type == "td" && it.key == null }
            .lastOrNull()?.leaves()?.joinToString("").orEmpty(),
        truncatedNote = t.firstOrNull { it.startsWith("সর্বশেষ") && it.endsWith("দিন দেখানো হচ্ছে।") },
        comments = comments,
        showComments = comments.isNotEmpty() || form != null,
        commentTarget = form?.let { (it.str("memberId") ?: return@let null) to it.str("memberName").orEmpty() },
        isSelf = "আজকের আমলনামা" in t && "আজকের আমল সম্পাদনা" !in t,
        message = message,
    )
}

/** The smallest grid window that still contains the day [key]. */
fun amalRangeFor(key: String): String {
    val ago = amalDaysAgo(key) ?: return "30"
    return when {
        ago < 7 -> "7"
        ago < 30 -> "30"
        ago < 40 -> "40"
        else -> "all"
    }
}

suspend fun SiteBridge.amalAddComment(memberId: String, comment: String) {
    action("addAmalComment", "/dashboard/amalnama/grid", form("memberId" to memberId, "comment" to comment))
}

suspend fun SiteBridge.amalDeleteComment(commentId: String) {
    action("deleteAmalComment", "/dashboard/amalnama/grid", commentId)
}

/** Staff only: removes a member's whole day entry. */
suspend fun SiteBridge.amalDeleteEntry(entryId: String) {
    action("deleteDailyAmalnama", "/dashboard/amalnama/grid", entryId)
}

// ── Progress (/dashboard/progress) ───────────────────────────────────────

data class AmalBar(val key: String, val percent: Int?, val weekday: String, val isFriday: Boolean)

data class AmalCategoryStat(val key: String, val label: String, val percent: Int)

data class AmalProgress(
    val streak: AmalStreak?,
    val stats: List<AmalSummaryStat>,
    val average: Int,
    val bars: List<AmalBar>,
    val categories: List<AmalCategoryStat>,
    val topMissed: List<Pair<String, Int>>,
)

private val AMAL_PROGRESS_LABELS = listOf("টানা জমা", "জমা দেওয়া দিন", "এন্ট্রি নেই", "গড় সম্পন্নতা")

fun parseAmalProgress(flight: Flight): AmalProgress {
    val main = flight.main()
    val t = textLeaves(main)
    val bars = kFind(main) { it.type == "div" && it.key?.matches(AMAL_DATE_KEY) == true }.map { col ->
        val parts = kChildren(col.children)
        val bar = parts.firstOrNull { it.type == "div" }
        val label = parts.lastOrNull { it.type == "span" }
        val pctSpan = parts.firstOrNull { it.type == "span" }?.takeIf { it !== label }
        AmalBar(
            key = col.key!!,
            percent = if (bar?.className?.contains("bg-surface-sunken") == true) null else amalNumber(pctSpan?.leaves()?.firstOrNull()),
            weekday = label?.leaves()?.firstOrNull().orEmpty(),
            isFriday = label?.className?.contains("text-gold") == true,
        )
    }
    val categories = kFind(main) { it.type == "li" && it.key != null && it.key.matches(Regex("^[A-Z_]+$")) }.map { li ->
        val l = li.leaves()
        AmalCategoryStat(li.key!!, l.firstOrNull().orEmpty(), amalNumber(l.getOrNull(1)) ?: 0)
    }
    val topMissed = kFind(main) { it.type == "li" && it.className.startsWith("flex items-center justify-between gap-3 rounded-xl") }.map { li ->
        val l = li.leaves()
        l.firstOrNull().orEmpty() to (amalNumber(l.getOrNull(1)) ?: 0)
    }
    return AmalProgress(
        streak = parseAmalStreak(main),
        stats = AMAL_PROGRESS_LABELS.mapNotNull { label -> t.after(label)?.let { AmalSummaryStat(label, it, null) } },
        average = amalNumber(t.after("গড় সম্পন্নতা")) ?: 0,
        bars = bars,
        categories = categories,
        topMissed = topMissed,
    )
}

// ── Leaderboard (/dashboard/leaderboard) ─────────────────────────────────

data class AmalLeader(
    val userId: String,
    val rank: Int,
    val name: String,
    val isSelf: Boolean,
    /** 0..1 bar length. */
    val bar: Float,
    /** Overall: "৪৩%"; streak: current days. */
    val value: String,
    /** Streak tab: best days. */
    val best: String?,
)

data class AmalLeaderboard(val streakTab: Boolean, val note: String?, val rows: List<AmalLeader>, val empty: Pair<String, String>?)

fun parseAmalLeaderboard(flight: Flight, streakTab: Boolean): AmalLeaderboard {
    val main = flight.main()
    val t = textLeaves(main)
    val rows = kFind(main) { it.type == "div" && it.key?.matches(AMAL_OBJECT_ID) == true && "items-center gap-3" in it.className }.mapIndexed { index, row ->
        val parts = kChildren(row.children)
        val badge = parts.getOrNull(0)
        val body = parts.getOrNull(1)
        val end = parts.getOrNull(2)
        val nameP = kFind(body?.children) { it.type == "p" }.firstOrNull()
        val width = kFind(body?.children) { it.style("width") != null }.firstOrNull()?.style("width")
        val bodyLeaves = body?.leaves().orEmpty()
        AmalLeader(
            userId = row.key!!,
            rank = amalNumber(badge?.leaves()?.firstOrNull()) ?: if (index == 0) 1 else index + 1,
            name = nameP?.leaves()?.firstOrNull().orEmpty(),
            isSelf = "bg-primary-soft" in row.className || "bg-gold-soft" in row.className,
            bar = ((amalNumber(width) ?: 0) / 100f).coerceIn(0f, 1f),
            value = end?.leaves()?.let { l -> if (streakTab) l.firstOrNull().orEmpty() else l.joinToString("") }.orEmpty(),
            best = if (streakTab) bodyLeaves.after("সর্বোচ্চ") else null,
        )
    }
    val note = t.firstOrNull { it.startsWith("নিয়মিততা ও সম্পন্নতা") || it.startsWith("পাঁচ ওয়াক্তেই") }
    val empty = when {
        rows.isNotEmpty() -> null
        streakTab -> "এখনো কারো ধারাবাহিকতা নেই" to "পাঁচ ওয়াক্তে তাকবীরে উলা (ভাই) বা আউয়াল ওয়াক্তে (বোন) নামাজ টানা হলে এখানে দেখা যাবে।"
        else -> "এখনো র‍্যাংকিং নেই" to "সদস্যরা আমলনামা জমা দিলে এখানে দেখা যাবে।"
    }
    return AmalLeaderboard(streakTab, note, rows, empty)
}
