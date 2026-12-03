package com.muhasabah.app.data.site

import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.SITE
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// ── Chat models (same shape as the website's ChatMessage) ────────────────

@Serializable
data class SocialReaction(val emoji: String, val count: Int = 0, val mine: Boolean = false)

@Serializable
data class SocialReply(val id: String = "", val senderName: String = "", val body: String = "", val deleted: Boolean = false)

@Serializable
data class SocialMessage(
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
    val replyTo: SocialReply? = null,
    val reactions: List<SocialReaction> = emptyList(),
    /** App-only: optimistic message still being sent / failed to send. */
    @Transient val pending: Boolean = false,
    @Transient val failed: Boolean = false,
)

/** Reactions offered in the picker (website's REACTION_EMOJIS). */
val SOCIAL_REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🤲")

/** Website's CHAT_RETENTION_DAYS. */
const val SOCIAL_RETENTION_DAYS = 7

fun socialPreview(body: String, max: Int = 80) = if (body.length > max) body.take(max).trimEnd() + "…" else body

/** Same toggle rule as the website (same emoji removes, another replaces). */
fun applySocialReaction(current: List<SocialReaction>, emoji: String): List<SocialReaction> {
    val mine = current.firstOrNull { it.mine }
    var next = current.toMutableList()
    if (mine != null) {
        next = next.map { if (it.mine) it.copy(count = it.count - 1, mine = false) else it }.filter { it.count > 0 }.toMutableList()
        if (mine.emoji == emoji) return next
    }
    val i = next.indexOfFirst { it.emoji == emoji }
    if (i >= 0) next[i] = next[i].copy(count = next[i].count + 1, mine = true) else next += SocialReaction(emoji, 1, true)
    return next.sortedByDescending { it.count }
}

// ── JSON APIs (/api/messages, /api/groups/<id>, /api/notifications) ─────

private fun OkHttpClient.socialJson(path: String, body: String? = null): JsonElement {
    val builder = Request.Builder().url(SITE + path).cacheControl(CacheControl.FORCE_NETWORK)
    if (body != null) builder.header("Origin", SITE).post(body.toRequestBody("application/json".toMediaType()))
    try {
        newCall(builder.build()).execute().use { r ->
            if (r.code == 401) throw LoggedOutException()
            if (r.code == 403) throw ApiException("এই কথোপকথন দেখার অনুমতি নেই।", code = 403)
            if (!r.isSuccessful) throw ApiException("সার্ভার থেকে তথ্য পাওয়া যায়নি (${r.code})", code = r.code)
            return AppJson.parseToJsonElement(r.body.string())
        }
    } catch (e: IOException) {
        throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
    }
}

private fun JsonElement.messages(): List<SocialMessage> =
    ((this as? JsonObject)?.get("messages") as? JsonArray)?.map { it.decode<SocialMessage>() }.orEmpty()

/** The member's own thread with the Ustadh team (also marks it read, like the website). */
suspend fun socialDmThread(http: OkHttpClient): List<SocialMessage> = withContext(Dispatchers.IO) { http.socialJson("/api/messages").messages() }

/** A group's messages (members only; marks the group read). */
suspend fun socialGroupThread(http: OkHttpClient, groupId: String): List<SocialMessage> =
    withContext(Dispatchers.IO) { http.socialJson("/api/groups/$groupId").messages() }

@Serializable
data class SocialNotification(
    val id: String,
    val kind: String = "NOTICE",
    val title: String = "",
    val body: String = "",
    val href: String = "",
    val readAt: String? = null,
    val createdAt: String = "",
)

data class SocialNotifications(val items: List<SocialNotification>, val unread: Int)

suspend fun socialNotifications(http: OkHttpClient): SocialNotifications = withContext(Dispatchers.IO) {
    val o = http.socialJson("/api/notifications") as? JsonObject ?: JsonObject(emptyMap())
    SocialNotifications(
        items = (o["items"] as? JsonArray)?.map { it.decode<SocialNotification>() }.orEmpty(),
        unread = o.num("unread")?.toInt() ?: 0,
    )
}

/** POST {id} marks one read; null marks everything read. */
suspend fun socialMarkNotificationRead(http: OkHttpClient, id: String?) = withContext(Dispatchers.IO) {
    http.socialJson("/api/notifications", if (id == null) """{"all":true}""" else """{"id":${JsonPrimitive(id)}}""")
    Unit
}

// ── Chat actions (src/lib/actions/messages.ts, groups.ts) ────────────────

/** Page whose ChatThread imports all the chat actions (DM and group). */
private const val CHAT_PAGE = "/dashboard/messages"
private const val GROUPS_PAGE = "/dashboard/groups"

suspend fun SiteBridge.socialSendDm(body: String, replyToId: String?): SocialMessage =
    action("sendMessage", CHAT_PAGE, mapOf("memberId" to null, "body" to body, "replyToId" to replyToId)).decode()

suspend fun SiteBridge.socialSendGroup(groupId: String, body: String, replyToId: String?): SocialMessage =
    action("sendGroupMessage", CHAT_PAGE, mapOf("groupId" to groupId, "body" to body, "replyToId" to replyToId)).decode()

suspend fun SiteBridge.socialEdit(group: Boolean, id: String, body: String) {
    action(if (group) "editGroupMessage" else "editMessage", CHAT_PAGE, mapOf("id" to id, "body" to body))
}

suspend fun SiteBridge.socialDelete(group: Boolean, id: String) {
    action(if (group) "deleteGroupMessage" else "deleteMessage", CHAT_PAGE, id)
}

suspend fun SiteBridge.socialReact(group: Boolean, messageId: String, emoji: String): List<SocialReaction> {
    val result = action("toggleReaction", CHAT_PAGE, mapOf("kind" to if (group) "GROUP" else "DM", "messageId" to messageId, "emoji" to emoji))
    return (result as? JsonArray)?.map { it.decode<SocialReaction>() }.orEmpty()
}

// ── Groups (/dashboard/groups) ───────────────────────────────────────────

@Serializable
data class SocialGroupSummary(
    val id: String,
    val name: String = "",
    val memberCount: Int = 0,
    val lastBody: String = "",
    val lastSender: String = "",
    val lastAt: String = "",
    val lastDeleted: Boolean = false,
    val unread: Int = 0,
    val isAdmin: Boolean = false,
)

data class SocialGroupList(val groups: List<SocialGroupSummary>, val canCreate: Boolean)

fun parseSocialGroups(flight: Flight): SocialGroupList {
    val props = flight.firstProps("GroupList") ?: throw ApiException("গ্রুপের তালিকা পাওয়া যায়নি")
    return SocialGroupList(
        groups = (props["groups"] as? JsonArray)?.map { it.decode<SocialGroupSummary>() }.orEmpty(),
        canCreate = props.bool("canCreate") ?: false,
    )
}

@Serializable
data class SocialGroupMember(
    val userId: String,
    val name: String = "",
    val gender: String? = null,
    val role: String? = null,
    val isAdmin: Boolean = false,
    val isCreator: Boolean = false,
)

@Serializable
data class SocialGroupInfo(
    val id: String,
    val name: String = "",
    val createdById: String = "",
    val isAdmin: Boolean = false,
    val members: List<SocialGroupMember> = emptyList(),
)

data class SocialGroupDetail(
    val info: SocialGroupInfo,
    val subtitle: String,
    val canModerate: Boolean,
    val currentUserId: String,
    val canAdd: Boolean,
    val messages: List<SocialMessage>,
)

/** null = not a member / group gone (the website then shows no thread). */
fun parseSocialGroupDetail(flight: Flight): SocialGroupDetail? {
    val thread = flight.firstProps("ChatThread") ?: return null
    val infoProps = flight.firstProps("GroupInfoButton") ?: return null
    val info = infoProps["group"]?.jsonObject?.decode<SocialGroupInfo>() ?: return null
    return SocialGroupDetail(
        info = info,
        subtitle = thread.str("subtitle").orEmpty(),
        canModerate = thread.bool("canModerate") ?: false,
        currentUserId = infoProps.str("currentUserId").orEmpty(),
        canAdd = infoProps.bool("canAdd") ?: false,
        messages = (thread["initialMessages"] as? JsonArray)?.map { it.decode<SocialMessage>() }.orEmpty(),
    )
}

@Serializable
data class SocialPickUser(val id: String, val name: String = "", val gender: String? = null, val isUstadh: Boolean = false)

suspend fun SiteBridge.socialSearchUsers(query: String): List<SocialPickUser> =
    (action("searchChatUsers", GROUPS_PAGE, query) as? JsonArray)?.map { it.decode<SocialPickUser>() }.orEmpty()

suspend fun SiteBridge.socialCreateGroup(name: String, memberIds: List<String>): String {
    val r = action("createGroup", GROUPS_PAGE, mapOf("name" to name, "memberIds" to memberIds))
    return (r as? JsonObject)?.str("id") ?: throw ApiException("গ্রুপ তৈরি করা যায়নি।")
}

private fun groupPage(groupId: String) = "$GROUPS_PAGE?group=$groupId"

suspend fun SiteBridge.socialAddMembers(groupId: String, userIds: List<String>) {
    action("addGroupMembers", groupPage(groupId), mapOf("groupId" to groupId, "userIds" to userIds))
}

suspend fun SiteBridge.socialRemoveMember(groupId: String, userId: String) {
    action("removeGroupMember", groupPage(groupId), mapOf("groupId" to groupId, "userId" to userId))
}

suspend fun SiteBridge.socialLeaveGroup(groupId: String) {
    action("leaveGroup", groupPage(groupId), groupId)
}

suspend fun SiteBridge.socialRenameGroup(groupId: String, name: String) {
    action("renameGroup", groupPage(groupId), mapOf("groupId" to groupId, "name" to name))
}

suspend fun SiteBridge.socialDeleteGroup(groupId: String) {
    action("deleteGroup", groupPage(groupId), groupId)
}

// ── Notices (/dashboard/notices) and reviews (/dashboard/reviews) ────────

data class SocialNotice(
    val title: String,
    val body: String,
    val pinned: Boolean,
    /** "ভাইদের জন্য" / "বোনদের জন্য" or null for everyone. */
    val audience: String?,
    val ago: String,
    val author: String,
)

private fun FlightElement.firstText(predicate: (FlightElement) -> Boolean): String? {
    val node = props ?: return null
    return findElements(node, predicate).firstOrNull()?.let { textOf(it.children).trim() }
}

fun parseSocialNotices(flight: Flight): List<SocialNotice> =
    findElements(flight.main()) { it.type == "article" }.map { card ->
        val leaves = textLeaves(card.children)
        SocialNotice(
            title = card.firstText { it.type == "h3" }.orEmpty(),
            body = card.firstText { it.type == "p" && "whitespace-pre-wrap" in it.className }.orEmpty(),
            pinned = "পিন করা" in leaves,
            audience = leaves.firstOrNull { it == "ভাইদের জন্য" || it == "বোনদের জন্য" },
            ago = card.firstText { it.type == "span" && "ml-auto" in it.className }.orEmpty(),
            author = card.firstText { it.type == "p" && "text-subtle-foreground" in it.className }.orEmpty().removePrefix("—").trim(),
        )
    }

data class SocialReview(val date: String, val comment: String, val reviewer: String, val role: String)

fun parseSocialReviews(flight: Flight): List<SocialReview> =
    findElements(flight.main()) { (it.props?.get("data-slot") as? JsonPrimitive)?.contentOrNull == "card" }.map { card ->
        SocialReview(
            date = card.firstText { it.type == "span" && "text-xs" in it.className }.orEmpty(),
            comment = card.firstText { it.type == "p" && "whitespace-pre-wrap" in it.className }.orEmpty(),
            reviewer = card.firstText { it.type == "p" && "font-semibold" in it.className }.orEmpty(),
            role = card.firstText { it.type == "p" && it.className.trim() == "text-muted-foreground" }.orEmpty(),
        )
    }.filter { it.comment.isNotBlank() || it.reviewer.isNotBlank() }
