package com.muhasabah.app.data.site

import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.SITE
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request

// ── Staff (উস্তাদজি) pages: ustad panel, admin, amal items, member amalnama editing ──

/** Message shown when a non-staff account opens a staff page (the site redirects it to /dashboard). */
const val STAFF_ONLY_MESSAGE = "এই অংশটি শুধু উস্তাদজির জন্য।"

private fun staffDenied() = ApiException(STAFF_ONLY_MESSAGE, code = 403)

/** True when the page answered with a server-side redirect to /dashboard (role check failed). */
private fun Flight.redirectsAway(): Boolean {
    var found = false
    fun go(e: JsonElement) {
        if (found) return
        when (e) {
            is JsonObject -> {
                val digest = ((e["__error"] as? JsonObject)?.get("digest") as? JsonPrimitive)?.contentOrNull
                if (digest != null && digest.startsWith("NEXT_REDIRECT")) found = true
                else e.values.forEach(::go)
            }
            is JsonArray -> e.forEach(::go)
            else -> Unit
        }
    }
    go(root)
    return found
}

/** Reads a staff-only page; throws [STAFF_ONLY_MESSAGE] (code 403) for non-staff accounts. */
suspend fun SiteBridge.staffPage(path: String): Flight {
    val flight = try {
        page(path)
    } catch (e: ApiException) {
        if (e.code == 403 || e.code in 300..399) throw staffDenied() else throw e
    }
    if (flight.redirectsAway()) throw staffDenied()
    return flight
}

/** Actions that report failure as `{ success: false, message }` instead of throwing. */
private fun JsonElement.resultMessage(): String {
    val o = this as? JsonObject ?: return "কাজটি সম্পন্ন হয়েছে।"
    val ok = o.bool("success") ?: true
    val msg = o.str("message") ?: if (ok) "কাজটি সম্পন্ন হয়েছে।" else "কাজটি সম্পন্ন করা যায়নি।"
    if (!ok) throw ApiException(msg)
    return msg
}

private fun JsonElement?.staffArr(): List<JsonElement> = (this as? JsonArray)?.toList().orEmpty()

private inline fun <reified T> JsonElement?.staffList(): List<T> = staffArr().mapNotNull { runCatching { it.decode<T>() }.getOrNull() }

/** Today's date in Bangladesh (the website's day boundary). */
fun staffToday(): LocalDate = LocalDate.now(ZoneId.of("Asia/Dhaka"))

// ── /dashboard/ustad ─────────────────────────────────────────────────────

@Serializable
data class StaffStreak(val current: Int = 0, val best: Int = 0, val label: String = "")

@Serializable
data class StaffBoardMember(
    val id: String,
    val name: String = "",
    val gender: String = "OTHER",
    val hidden: Boolean = false,
    val todayStatus: String? = null,
    val todayPercent: Double? = null,
    val weekPercent: Double? = null,
    val lastSubmitted: String? = null,
    val needsAttention: Boolean = false,
    val spark: List<Double?> = emptyList(),
    val streak: StaffStreak? = null,
)

data class StaffRecentSubmission(val memberId: String, val name: String, val whenText: String, val percent: String, val periodDay: Boolean)

data class StaffUstadDashboard(
    val greeting: String,
    val dateLine: String,
    val members: List<StaffBoardMember>,
    val recent: List<StaffRecentSubmission>,
)

private val MEMBER_IN_HREF = Regex("member=([a-fA-F0-9]{24})")

fun parseStaffUstadDashboard(flight: Flight): StaffUstadDashboard {
    val main = flight.main()
    val members = flight.firstProps("MemberBoard")?.get("members").staffList<StaffBoardMember>()
    val leaves = textLeaves(main)
    val recent = findElements(main) { it.href?.startsWith("/dashboard/amalnama/grid?member=") == true }.mapNotNull { link ->
        val t = textLeaves(link.children)
        if (t.size < 3) return@mapNotNull null // streak / attention links hold only a name or "দেখুন"
        val id = MEMBER_IN_HREF.find(link.href.orEmpty())?.groupValues?.get(1) ?: return@mapNotNull null
        var end = t.size
        val percent = if (t.last() == "%" && t.size >= 2) { end -= 2; t[t.size - 2] + "%" } else { end -= 1; t.last() }
        val period = t.subList(0, end).contains("ওজরের দিন")
        val whenText = t.subList(2, end).filter { it != "ওজরের দিন" }.joinToString(" ")
        StaffRecentSubmission(id, t[1], whenText, percent, period)
    }
    return StaffUstadDashboard(
        greeting = leaves.firstOrNull { it.startsWith("আসসালামু আলাইকুম") } ?: "উস্তাদ প্যানেল",
        dateLine = leaves.firstOrNull { it.contains("সদস্যদের আজকের আমলনামা") }?.substringBefore(" —")?.trim().orEmpty(),
        members = members,
        recent = recent,
    )
}

// ── Notices (/dashboard/ustad/notices) ───────────────────────────────────

@Serializable
data class StaffNotice(
    val id: String,
    val title: String = "",
    val body: String = "",
    val audience: String = "ALL",
    val pinned: Boolean = false,
    val authorName: String = "",
    val createdAt: String = "",
    val canManage: Boolean = false,
)

fun parseStaffNotices(flight: Flight): List<StaffNotice> =
    flight.propsOf("NoticeCard").mapNotNull { runCatching { it["notice"]?.decode<StaffNotice>() }.getOrNull() }

private const val NOTICES_PATH = "/dashboard/ustad/notices"

private fun noticeForm(title: String, body: String, audience: String, pinned: Boolean, id: String?) = Form()
    .add("noticeId", id)
    .add("title", title)
    .add("body", body)
    .add("audience", audience)
    .add("pinned", if (pinned) "on" else null)

suspend fun SiteBridge.createStaffNotice(title: String, body: String, audience: String, pinned: Boolean) {
    action("createNotice", NOTICES_PATH, noticeForm(title, body, audience, pinned, null))
}

suspend fun SiteBridge.updateStaffNotice(id: String, title: String, body: String, audience: String, pinned: Boolean) {
    action("updateNotice", NOTICES_PATH, noticeForm(title, body, audience, pinned, id))
}

suspend fun SiteBridge.toggleStaffNoticePin(id: String) { action("toggleNoticePin", NOTICES_PATH, id) }
suspend fun SiteBridge.deleteStaffNotice(id: String) { action("deleteNotice", NOTICES_PATH, id) }

// ── Reviews (/dashboard/ustad/reviews) ───────────────────────────────────

@Serializable
data class StaffOption(val id: String, val label: String = "")

@Serializable
data class StaffReview(
    val id: String,
    val memberId: String = "",
    val memberName: String = "",
    val cycleId: String = "",
    val cycleTitle: String = "",
    val reviewerName: String = "",
    val comment: String = "",
    val isVisibleToMember: Boolean = true,
    val updatedAt: String = "",
    val mine: Boolean = false,
)

data class StaffReviewCard(val review: StaffReview, val canDelete: Boolean)

data class StaffReviewsPage(
    val members: List<StaffOption>,
    val mine: List<StaffReview>,
    val initialMemberId: String?,
    val listTitle: String,
    val reviews: List<StaffReviewCard>,
)

fun parseStaffReviews(flight: Flight): StaffReviewsPage {
    val composer = flight.firstProps("ReviewComposer")
    val cards = flight.propsOf("ReviewCard").mapNotNull { p ->
        val r = runCatching { p["review"]?.decode<StaffReview>() }.getOrNull() ?: return@mapNotNull null
        StaffReviewCard(r, p.bool("canDelete") ?: r.mine)
    }
    val leaves = textLeaves(flight.main())
    return StaffReviewsPage(
        members = composer?.get("members").staffList(),
        mine = composer?.get("mine").staffList(),
        initialMemberId = composer?.str("initialMemberId"),
        listTitle = leaves.firstOrNull { it == "সব রিভিউ" || it == "আপনার লেখা রিভিউ" } ?: "রিভিউ",
        reviews = cards,
    )
}

private const val REVIEWS_PATH = "/dashboard/ustad/reviews"

suspend fun SiteBridge.saveStaffReview(memberId: String, comment: String, visible: Boolean) {
    action(
        "saveReview", REVIEWS_PATH,
        form("memberId" to memberId, "comment" to comment, "isVisibleToMember" to (if (visible) "on" else null)),
    )
}

suspend fun SiteBridge.deleteStaffReview(id: String) { action("deleteReview", REVIEWS_PATH, id) }

// ── Messages (/dashboard/ustad/messages) ─────────────────────────────────

@Serializable
data class StaffInboxThread(
    val memberId: String,
    val name: String = "",
    val gender: String = "OTHER",
    val role: String = "MEMBER",
    val isActive: Boolean = true,
    val lastBody: String = "",
    val lastAt: String = "",
    val lastFromStaff: Boolean = false,
    val lastDeleted: Boolean = false,
    val unread: Int = 0,
)

@Serializable
data class StaffInboxMember(val id: String, val name: String = "", val gender: String = "OTHER")

data class StaffInbox(val threads: List<StaffInboxThread>, val members: List<StaffInboxMember>)

fun parseStaffInbox(flight: Flight): StaffInbox {
    val p = flight.firstProps("InboxList")
    return StaffInbox(p?.get("threads").staffList(), p?.get("members").staffList())
}

@Serializable
data class StaffChatReply(val id: String = "", val senderName: String = "", val body: String = "", val deleted: Boolean = false)

@Serializable
data class StaffChatReaction(val emoji: String, val count: Int = 1, val mine: Boolean = false)

@Serializable
data class StaffChatMessage(
    val id: String,
    val body: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val fromStaff: Boolean = false,
    val mine: Boolean = false,
    val createdAt: String = "",
    val editedAt: String? = null,
    val deleted: Boolean = false,
    val readByOther: Boolean = false,
    val replyTo: StaffChatReply? = null,
    val reactions: List<StaffChatReaction> = emptyList(),
)

data class StaffChat(
    val memberId: String,
    val title: String,
    val subtitle: String,
    val canPost: Boolean,
    val canModerate: Boolean,
    val disabledReason: String?,
    val messages: List<StaffChatMessage>,
)

fun staffChatPath(memberId: String) = "/dashboard/ustad/messages?member=$memberId"

fun parseStaffChat(flight: Flight, memberId: String): StaffChat {
    val p = flight.firstProps("ChatThread") ?: throw ApiException("সদস্যটি পাওয়া যায়নি।", code = 404)
    return StaffChat(
        memberId = p.str("memberId") ?: memberId,
        title = p.str("title").orEmpty(),
        subtitle = p.str("subtitle").orEmpty(),
        canPost = p.bool("canPost") ?: true,
        canModerate = p.bool("canModerate") ?: false,
        disabledReason = p.str("disabledReason"),
        messages = p["initialMessages"].staffList(),
    )
}

/** GET /api/messages?member=… — the thread (marks it read), like the website's 4-second poll. */
suspend fun fetchStaffThread(http: OkHttpClient, memberId: String): List<StaffChatMessage> = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url("$SITE/api/messages?member=$memberId")
        .cacheControl(CacheControl.FORCE_NETWORK)
        .build()
    try {
        http.newCall(request).execute().use { r ->
            if (r.code == 401) throw LoggedOutException()
            if (r.code == 403) throw staffDenied()
            if (!r.isSuccessful) throw ApiException("বার্তা আনা যায়নি (${r.code})", code = r.code)
            val o = AppJson.parseToJsonElement(r.body.string()) as? JsonObject
            o?.get("messages").staffList()
        }
    } catch (e: IOException) {
        throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
    }
}

suspend fun SiteBridge.sendStaffMessage(memberId: String, body: String, replyToId: String?): StaffChatMessage? {
    val res = action("sendMessage", staffChatPath(memberId), mapOf("memberId" to memberId, "body" to body, "replyToId" to replyToId))
    return runCatching { res.decode<StaffChatMessage>() }.getOrNull()
}

suspend fun SiteBridge.editStaffMessage(memberId: String, id: String, body: String) {
    action("editMessage", staffChatPath(memberId), mapOf("id" to id, "body" to body))
}

suspend fun SiteBridge.deleteStaffMessage(memberId: String, id: String) {
    action("deleteMessage", staffChatPath(memberId), id)
}

suspend fun SiteBridge.reactStaffMessage(memberId: String, id: String, emoji: String): List<StaffChatReaction>? {
    val res = action("toggleReaction", staffChatPath(memberId), mapOf("kind" to "DM", "messageId" to id, "emoji" to emoji))
    return if (res is JsonArray) res.staffList() else null
}

// ── Admin overview (/dashboard/admin) ────────────────────────────────────

data class StaffAdminStat(val label: String, val value: String, val note: String?)
data class StaffNewUser(val name: String, val date: String, val role: String)

data class StaffAdminOverview(
    val dateLine: String,
    val submitted: String,
    val totalMembers: String,
    val stats: List<StaffAdminStat>,
    val unsetGenderNote: String?,
    val newest: List<StaffNewUser>,
)

private val ADMIN_STAT_LABELS = listOf("সক্রিয় সদস্য", "উস্তাদজি (সিস্টেম অ্যাডমিন)", "আজ জমা", "চালু আমল / নোটিশ")

fun parseStaffAdminOverview(flight: Flight): StaffAdminOverview {
    val main = flight.main()
    val t = textLeaves(main)
    val heroAt = t.indexOf("আজ জমা দিয়েছেন")
    val hero = if (heroAt >= 0) t.drop(heroAt + 1).take(4) else emptyList()
    val totalAt = hero.indexOfFirst { it.startsWith("/") }
    val stats = ADMIN_STAT_LABELS.mapNotNull { label ->
        val i = t.indexOf(label)
        if (i < 0) return@mapNotNull null
        val value = t.getOrNull(i + 1) ?: return@mapNotNull null
        val note = t.getOrNull(i + 2)?.takeIf { it !in ADMIN_STAT_LABELS }
        StaffAdminStat(label, value, note)
    }
    val unsetAt = t.indexOfFirst { it.startsWith("জন সক্রিয় ব্যবহারকারীর লিঙ্গ") }
    val unset = if (unsetAt > 0) t[unsetAt - 1] + " " + t[unsetAt].removeSuffix("→").trim() else null
    val newest = findElements(main) { it.type == "li" && it.className.contains("py-2.5") }.mapNotNull { li ->
        val l = textLeaves(li.children)
        if (l.size < 3) null else StaffNewUser(l[l.size - 3], l[l.size - 2], l[l.size - 1])
    }
    return StaffAdminOverview(
        dateLine = t.firstOrNull { it.contains("ব্যবহারকারী ও আজকের আমলনামার সারসংক্ষেপ") }?.substringBefore(" —")?.trim().orEmpty(),
        submitted = if (totalAt > 0) hero[totalAt - 1] else stats.firstOrNull { it.label == "আজ জমা" }?.value ?: "০",
        // The site sends "/" and the number as two texts.
        totalMembers = if (totalAt >= 0) hero[totalAt].removePrefix("/").ifBlank { hero.getOrNull(totalAt + 1).orEmpty() } else stats.firstOrNull()?.value ?: "০",
        stats = stats,
        unsetGenderNote = unset,
        newest = newest,
    )
}

// ── Users (/dashboard/admin/members) ─────────────────────────────────────

@Serializable
data class StaffUser(
    val id: String,
    val name: String = "",
    val email: String = "",
    val role: String = "MEMBER",
    val gender: String = "OTHER",
    val isActive: Boolean = true,
    val joinedAt: String = "",
    val entryCount: Int = 0,
    val bookCount: Int = 0,
    val hideAmalnama: Boolean = false,
    val groupCreator: Boolean = false,
    /** "Admin power" (website patch docs/website-admin): null when the website does not have it yet. */
    val amalAdmin: Boolean? = null,
)

data class StaffUsers(val users: List<StaffUser>, val currentUserId: String)

fun parseStaffUsers(flight: Flight): StaffUsers {
    val p = flight.firstProps("UserManager") ?: throw ApiException("ব্যবহারকারীর তালিকা পাওয়া যায়নি।")
    return StaffUsers(p["users"].staffList(), p.str("currentUserId").orEmpty())
}

private const val MEMBERS_PATH = "/dashboard/admin/members"

/** createManagedUser / updateManagedUser — returns the website's message. */
suspend fun SiteBridge.saveStaffUser(
    userId: String?, name: String, email: String, password: String?, role: String, gender: String, isActive: Boolean,
): String {
    val f = Form()
        .add("userId", userId)
        .add("name", name)
        .add("email", email)
        .add("password", password)
        .add("role", role)
        .add("gender", gender)
        .add("isActive", if (isActive) "on" else null)
    return action(if (userId == null) "createManagedUser" else "updateManagedUser", MEMBERS_PATH, f).resultMessage()
}

suspend fun SiteBridge.resetStaffUserPassword(userId: String, password: String): String =
    action("resetManagedUserPassword", MEMBERS_PATH, form("userId" to userId, "password" to password)).resultMessage()

suspend fun SiteBridge.setStaffGroupCreator(userId: String, allowed: Boolean): String =
    action("setGroupCreator", MEMBERS_PATH, userId, allowed).resultMessage()

/** setAmalAdmin(userId, allowed) — only after the website admin patch is deployed. */
suspend fun SiteBridge.setStaffAmalAdmin(userId: String, allowed: Boolean): String =
    action("setAmalAdmin", MEMBERS_PATH, userId, allowed).resultMessage()

suspend fun SiteBridge.deleteStaffUser(userId: String): String =
    action("deleteManagedUser", MEMBERS_PATH, userId).resultMessage()

// ── Appearance (/dashboard/admin/appearance) ─────────────────────────────

data class StaffAppearance(val theme: String, val background: String)

fun parseStaffAppearance(flight: Flight): StaffAppearance {
    val p = flight.firstProps("AppearanceEditor") ?: throw ApiException("সাইটের চেহারার তথ্য পাওয়া যায়নি।")
    return StaffAppearance(p.str("savedTheme") ?: "noor-dark", p.str("savedBackground") ?: "soft")
}

suspend fun SiteBridge.saveStaffAppearance(theme: String, heroScene: String) {
    action("saveSiteAppearance", "/dashboard/admin/appearance", mapOf("theme" to theme, "heroScene" to heroScene))
}

// ── Settings (/dashboard/admin/settings) ─────────────────────────────────

data class StaffAdminSettings(val catalogNote: String)

fun parseStaffAdminSettings(flight: Flight): StaffAdminSettings {
    val main = flight.main()
    val p = findElements(main) { it.type == "p" && textOf(it.children).contains("টি মূল ও") }.firstOrNull()
    return StaffAdminSettings(p?.let { textOf(it.children).replace(Regex("\\s+"), " ").trim() }.orEmpty())
}

/** Returns the website's success text: "সম্পন্ন: …টি আপডেট, …টি নতুন, …টি ডুপ্লিকেট সরানো হয়েছে।" */
suspend fun SiteBridge.resyncStaffCatalog(): String {
    val r = action("resyncAmalCatalog", "/dashboard/admin/settings") as? JsonObject
    fun n(k: String) = r?.num(k)?.toInt() ?: 0
    return "সম্পন্ন: ${bnDigits(n("updated"))}টি আপডেট, ${bnDigits(n("created"))}টি নতুন, ${bnDigits(n("removed"))}টি ডুপ্লিকেট সরানো হয়েছে।"
}

private fun bnDigits(v: Any): String = v.toString().map { c -> if (c in '0'..'9') "০১২৩৪৫৬৭৮৯"[c - '0'] else c }.joinToString("")

// ── Amal items (/dashboard/amal-items[/men|/women]) ──────────────────────

@Serializable
data class StaffAmalItem(
    val id: String,
    val titleBn: String = "",
    val titleEn: String? = null,
    val description: String? = null,
    val category: String = "OTHER",
    val inputType: String = "BOOLEAN",
    val targetValue: Double? = null,
    val unit: String? = null,
    val points: Double = 1.0,
    val order: Double = 0.0,
    val isActive: Boolean = true,
    val isRequired: Boolean = false,
    val exemptOnPeriod: Boolean = false,
    val genderScope: String = "ALL",
    val specificDay: String? = null,
    val createdById: String? = null,
    val creatorName: String? = null,
)

@Serializable
data class StaffAmalPreviewCount(val today: Int = 0, val friday: Int = 0, val points: Double = 0.0)

@Serializable
data class StaffAmalPreview(
    val todayLabel: String = "",
    val isFriday: Boolean = false,
    val male: StaffAmalPreviewCount = StaffAmalPreviewCount(),
    val female: StaffAmalPreviewCount = StaffAmalPreviewCount(),
)

data class StaffAmalItems(
    val initialTab: String,
    val items: List<StaffAmalItem>,
    val preview: StaffAmalPreview,
    val currentUserId: String,
    val isAdmin: Boolean,
)

fun parseStaffAmalItems(flight: Flight): StaffAmalItems {
    val p = flight.firstProps("AmalItemsManager") ?: throw ApiException("আমলের তালিকা পাওয়া যায়নি।")
    return StaffAmalItems(
        initialTab = p.str("initialTab") ?: "all",
        items = p["items"].staffList(),
        preview = runCatching { p["preview"]?.decode<StaffAmalPreview>() }.getOrNull() ?: StaffAmalPreview(),
        currentUserId = p.str("currentUserId").orEmpty(),
        isAdmin = p.bool("isAdmin") ?: false,
    )
}

private const val AMAL_ITEMS_PATH = "/dashboard/amal-items"

data class StaffAmalItemInput(
    val titleBn: String,
    val description: String,
    val category: String,
    val genderScope: String,
    val inputType: String,
    val points: String,
    val targetValue: String,
    val unit: String,
    val specificDay: String,
    val isActive: Boolean,
    val exemptOnPeriod: Boolean,
    val isRequired: Boolean,
)

/** createAmalItem / updateAmalItem with the same fields the website's item form posts. */
suspend fun SiteBridge.saveStaffAmalItem(itemId: String?, input: StaffAmalItemInput) {
    val numeric = input.inputType != "BOOLEAN" && input.inputType != "TEXT"
    val f = Form()
        .add("itemId", itemId)
        .add("titleBn", input.titleBn)
        .add("description", input.description)
        .add("category", input.category)
        .add("genderScope", input.genderScope)
        .add("inputType", input.inputType)
        .add("points", input.points)
    if (numeric) {
        f.add("targetValue", input.targetValue)
        f.add("unit", input.unit)
    }
    f.add("specificDay", input.specificDay)
    if (input.isActive) f.add("isActive", "on")
    if (input.exemptOnPeriod) f.add("exemptOnPeriod", "on")
    if (input.isRequired) f.add("isRequired", "on")
    action(if (itemId == null) "createAmalItem" else "updateAmalItem", AMAL_ITEMS_PATH, f)
}

suspend fun SiteBridge.toggleStaffAmalItem(id: String) { action("toggleAmalItem", AMAL_ITEMS_PATH, id) }
suspend fun SiteBridge.moveStaffAmalItem(id: String, up: Boolean) { action("moveAmalItem", AMAL_ITEMS_PATH, id, if (up) "up" else "down") }

/** true = it had history, so the website switched it off instead of deleting. */
suspend fun SiteBridge.deleteStaffAmalItem(id: String): Boolean =
    (action("deleteAmalItem", AMAL_ITEMS_PATH, id) as? JsonObject)?.bool("archived") ?: false

// ── Member amalnama editing (/dashboard/amalnama?member=…[&date=…]) ──────

data class StaffAmalnama(
    val memberId: String,
    /** "today" / "yesterday" (the tab), ignored when [dateKey] is set. */
    val day: String,
    val dateKey: String?,
    val items: List<DailyFormItem>,
    val personalNote: String,
    val status: String?,
    val locked: Boolean,
    val meta: DailyFormMeta,
    val periodDay: Boolean?,
    val periodDisabled: Boolean,
    /** Shown instead of the form (member hidden / not found / no amal / future day). */
    val emptyMessage: String?,
    val notices: List<String>,
)

fun staffAmalnamaPath(memberId: String, day: String, dateKey: String?): String = buildString {
    append("/dashboard/amalnama?")
    if (dateKey == null && day == "yesterday") append("day=yesterday&")
    append("member=").append(memberId)
    if (dateKey != null) append("&date=").append(dateKey)
}

fun parseStaffAmalnama(flight: Flight, memberId: String, day: String, dateKey: String?): StaffAmalnama {
    val props = flight.firstProps("DailyForm")
    if (props == null) {
        val t = textLeaves(flight.main()).filter { it != "আজ" && it != "গতকাল" }
        return StaffAmalnama(memberId, day, dateKey, emptyList(), "", null, false, DailyFormMeta(), null, false,
            t.joinToString("\n").ifBlank { "এই দিনের জন্য কোনো আমল নেই" }, emptyList())
    }
    // A member opening this link sees their own form (no staff mode) — this screen is staff only.
    if (props.bool("staffEditor") != true) throw staffDenied()
    val period = flight.firstProps("PeriodToggle")
    val info = textLeaves(flight.main()).filter { it.startsWith("উস্তাদজি মোড") || it.startsWith("এই দিনের আমলনামা লক") }
    return StaffAmalnama(
        memberId = props.str("memberId") ?: memberId,
        day = props.str("day") ?: day,
        dateKey = props.str("dateKey") ?: dateKey,
        items = props["items"].staffList(),
        personalNote = props.str("personalNote").orEmpty(),
        status = props.str("status"),
        locked = props.bool("locked") ?: false,
        meta = runCatching { props["meta"]?.decode<DailyFormMeta>() }.getOrNull() ?: DailyFormMeta(),
        periodDay = period?.bool("isPeriod"),
        periodDisabled = period?.bool("disabled") ?: false,
        emptyMessage = null,
        notices = info,
    )
}

/** saveDailyAmalnama as the website's DailyForm sends it in staff mode (with memberId / date). */
suspend fun SiteBridge.saveStaffAmalnama(data: StaffAmalnama, intent: String, note: String, values: Map<String, Any>) {
    val f = Form()
        .add("intent", intent)
        .add("day", if (data.dateKey != null) "today" else data.day)
        .add("memberId", data.memberId)
        .add("date", data.dateKey)
        .add("personalNote", note)
    for (item in data.items) {
        val v = values[item.id]
        if (item.inputType == "BOOLEAN") {
            if (v == true) f.add("item_${item.id}", "on")
        } else {
            val text = when (v) {
                is Double -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
                null -> ""
                else -> v.toString()
            }
            f.add("item_${item.id}", text)
        }
    }
    action("saveDailyAmalnama", staffAmalnamaPath(data.memberId, data.day, data.dateKey), f)
}

suspend fun SiteBridge.setPeriodDayForStaff(data: StaffAmalnama) {
    action("setPeriodDayForMember", staffAmalnamaPath(data.memberId, data.day, data.dateKey), data.day, data.memberId)
}

/** The calendar date ("yyyy-MM-dd") this form is for. */
fun StaffAmalnama.dateKeyOrToday(): String = dateKey ?: (if (day == "yesterday") staffToday().minusDays(1) else staffToday()).toString()

/**
 * deleteDailyAmalnama needs the entry id, which the website only gives on the member's grid page
 * (the same page whose delete button calls it). Looks it up there, then deletes.
 */
suspend fun SiteBridge.deleteStaffAmalnamaDay(memberId: String, dateKey: String) {
    val date = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: throw ApiException("তারিখটি সঠিক নয়।")
    val back = ChronoUnit.DAYS.between(date, staffToday())
    val days = when {
        back <= 0 -> "1"
        back < 7 -> "7"
        back < 30 -> "30"
        back < 40 -> "40"
        else -> "all"
    }
    val gridPath = "/dashboard/amalnama/grid?member=$memberId&days=$days"
    val grid = staffPage(gridPath)
    val columns = grid.firstProps("GridView")?.get("columns").staffArr()
    val column = columns.firstOrNull { (it as? JsonObject)?.str("key") == dateKey } as? JsonObject
    val entryId = column?.get("entryId")?.let { if (it is JsonNull) null else it.jsonPrimitive.contentOrNull }
        ?: throw ApiException("এই দিনের আমলনামা পাওয়া যায়নি।")
    action("deleteDailyAmalnama", gridPath, entryId)
}
