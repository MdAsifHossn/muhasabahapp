package com.muhasabah.app.ui.staff

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.site.StaffChat
import com.muhasabah.app.data.site.StaffChatMessage
import com.muhasabah.app.data.site.StaffChatReply
import com.muhasabah.app.data.site.StaffInbox
import com.muhasabah.app.data.site.deleteStaffMessage
import com.muhasabah.app.data.site.editStaffMessage
import com.muhasabah.app.data.site.fetchStaffThread
import com.muhasabah.app.data.site.parseStaffChat
import com.muhasabah.app.data.site.parseStaffInbox
import com.muhasabah.app.data.site.reactStaffMessage
import com.muhasabah.app.data.site.sendStaffMessage
import com.muhasabah.app.data.site.staffChatPath
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ── /dashboard/ustad/messages — member inbox ─────────────────────────────

@Composable
fun StaffInboxScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-inbox") { parseStaffInbox(site.staffPage("/dashboard/ustad/messages")) }
    val unread = loader.value?.threads?.sumOf { it.unread } ?: 0
    Scaffold(
        topBar = { AppTopBar(title = "সদস্যদের বার্তা", subtitle = loader.value?.let { if (unread > 0) "${bn(unread)}টি নতুন" else "সব পড়া হয়েছে" }, onBack = nav::back) },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { InboxBody(it) }
        }
    }
    // Coming back from a thread: show fresh unread counts.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (loader.value != null) loader.refresh()
        onPauseOrDispose { }
    }
}

@Composable
private fun InboxBody(data: StaffInbox) {
    val nav = nav()
    var query by rememberSaveable { mutableStateOf("") }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    val q = query.trim().lowercase()
    val threads = data.threads.filter { (q.isEmpty() || it.name.lowercase().contains(q)) && (!unreadOnly || it.unread > 0) }
    val withThread = data.threads.map { it.memberId }.toSet()
    val newMembers = if (q.isEmpty()) emptyList() else data.members.filter { it.id !in withThread && it.name.lowercase().contains(q) }.take(8)

    LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StaffStatTile("কথোপকথন", bn(data.threads.size), null, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StaffStatTile("নতুন বার্তা", bn(data.threads.sumOf { it.unread }), null, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StaffStatTile("সক্রিয় সদস্য", bn(data.members.size), null, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }
        item { StaffSearchField(query, "সদস্যের নাম খুঁজুন…", { query = it }) }
        item {
            StaffSegmented(
                unreadOnly,
                listOf(Triple(false, "সব কথোপকথন", data.threads.size), Triple(true, "নতুন বার্তা", data.threads.count { it.unread > 0 })),
            ) { unreadOnly = it }
        }
        item {
            Text(
                "নাম লিখে আগের কথোপকথন খুঁজুন, অথবা নতুন সদস্যের সঙ্গে আলাদা কথোপকথন শুরু করুন।",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (threads.isEmpty()) {
            item { StaffEmpty(if (q.isNotEmpty()) "এই নামে কোনো কথোপকথন নেই।" else "এখনো কোনো সদস্য বার্তা পাঠাননি। উপরে নাম খুঁজে নিজেই কথা শুরু করতে পারেন।") }
        }
        items(threads, key = { it.memberId }) { t ->
            Surface(
                onClick = { nav.openSite(staffChatPath(t.memberId)) },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    StaffAvatar(t.name, t.gender == "FEMALE", 44)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t.name, fontWeight = if (t.unread > 0) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            when (t.gender) {
                                "FEMALE" -> StaffPill("বোন", StaffFemale)
                                "MALE" -> StaffPill("ভাই")
                            }
                            if (!t.isActive) StaffPill("নিষ্ক্রিয়", MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            (if (t.lastFromStaff) "আপনি/উস্তাদজি: " else "") + (if (t.lastDeleted) "বার্তাটি মুছে ফেলা হয়েছে" else t.lastBody),
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = if (t.lastDeleted) FontStyle.Italic else FontStyle.Normal,
                            fontWeight = if (t.unread > 0) FontWeight.Medium else FontWeight.Normal,
                            color = if (t.unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(bnInboxStamp(t.lastAt), style = MaterialTheme.typography.labelSmall, color = if (t.unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (t.unread > 0) {
                            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                Text(bn(t.unread), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        if (newMembers.isNotEmpty()) {
            item { Text("নতুন কথোপকথন শুরু করুন", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(newMembers, key = { "new-" + it.id }) { m ->
                Surface(onClick = { nav.openSite(staffChatPath(m.id)) }, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AddComment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(m.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        when (m.gender) {
                            "FEMALE" -> StaffPill("বোন", StaffFemale)
                            "MALE" -> StaffPill("ভাই")
                        }
                    }
                }
            }
        }
    }
}

// ── /dashboard/ustad/messages?member=… — one conversation ────────────────

private val REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🤲")

private class LocalMsg(val msg: StaffChatMessage, val pending: Boolean = false, val failed: Boolean = false)

@Composable
fun StaffChatScreen(memberId: String) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-chat-$memberId") { parseStaffChat(site.staffPage(staffChatPath(memberId)), memberId) }
    Scaffold(
        topBar = { AppTopBar(title = loader.value?.title ?: "কথোপকথন", subtitle = loader.value?.subtitle, onBack = nav::back) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { ChatBody(it) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBody(chat: StaffChat) {
    val site = app().site
    val http = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val messages = remember(chat) { mutableStateListOf<LocalMsg>().apply { addAll(chat.messages.map { LocalMsg(it) }) } }
    var draft by rememberSaveable { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<StaffChatMessage?>(null) }
    var editing by remember { mutableStateOf<StaffChatMessage?>(null) }
    var sending by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<StaffChatMessage?>(null) }
    val listState = rememberLazyListState()

    // Poll every 4 seconds while open, like the website.
    LaunchedEffect(chat.memberId) {
        while (true) {
            delay(4000)
            runCatching { fetchStaffThread(http, chat.memberId) }.onSuccess { fresh ->
                val atBottom = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= messages.size - 2 } ?: true
                val local = messages.filter { it.pending || it.failed }
                messages.clear()
                messages.addAll(fresh.map { LocalMsg(it) } + local)
                if (atBottom && messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
            }
        }
    }
    LaunchedEffect(Unit) { if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1) }

    fun replace(id: String, block: (LocalMsg) -> LocalMsg?) {
        val i = messages.indexOfFirst { it.msg.id == id }
        if (i < 0) return
        val n = block(messages[i])
        if (n == null) messages.removeAt(i) else messages[i] = n
    }

    fun submit() {
        val body = draft.trim()
        if (body.isEmpty() || sending) return
        val target = editing
        if (target != null) {
            sending = true
            scope.launch {
                try {
                    site.editStaffMessage(chat.memberId, target.id, body)
                    replace(target.id) { LocalMsg(it.msg.copy(body = body, editedAt = java.time.Instant.now().toString())) }
                    editing = null
                    draft = ""
                } catch (e: ApiException) {
                    toast(e.message ?: "বার্তা সম্পাদনা করা যায়নি।")
                } catch (e: Exception) {
                    if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                    toast("বার্তা সম্পাদনা করা যায়নি।")
                } finally { sending = false }
            }
            return
        }
        val tempId = "temp-${System.currentTimeMillis()}"
        val quoted = replyTo
        val optimistic = StaffChatMessage(
            id = tempId, body = body, senderId = "me", fromStaff = true, mine = true,
            createdAt = java.time.Instant.now().toString(),
            replyTo = quoted?.let { StaffChatReply(it.id, it.senderName, it.body.take(80), false) },
        )
        replyTo = null
        messages.add(LocalMsg(optimistic, pending = true))
        draft = ""
        sending = true
        scope.launch {
            listState.animateScrollToItem(messages.size - 1)
            try {
                val saved = site.sendStaffMessage(chat.memberId, body, quoted?.id)
                messages.removeAll { saved != null && it.msg.id == saved.id }
                replace(tempId) { LocalMsg(saved ?: it.msg.copy(id = tempId)) }
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                replace(tempId) { LocalMsg(it.msg, failed = true) }
                toast((e as? ApiException)?.message ?: "বার্তা পাঠানো যায়নি।")
            } finally { sending = false }
        }
    }

    fun remove(m: LocalMsg) {
        if (m.failed) { messages.removeAll { it.msg.id == m.msg.id }; return }
        scope.launch {
            try {
                site.deleteStaffMessage(chat.memberId, m.msg.id)
                toast("বার্তাটি মুছে ফেলা হয়েছে")
                replace(m.msg.id) { LocalMsg(it.msg.copy(deleted = true, body = "")) }
                if (editing?.id == m.msg.id) { editing = null; draft = "" }
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                toast((e as? ApiException)?.message ?: "বার্তা মোছা যায়নি।")
            }
        }
    }

    fun react(m: LocalMsg, emoji: String) {
        if (m.pending || m.failed || m.msg.deleted) return
        scope.launch {
            try {
                val fresh = site.reactStaffMessage(chat.memberId, m.msg.id, emoji)
                if (fresh != null) replace(m.msg.id) { LocalMsg(it.msg.copy(reactions = fresh)) }
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                toast((e as? ApiException)?.message ?: "প্রতিক্রিয়া দেওয়া যায়নি।")
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.MarkChatRead, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                Spacer(Modifier.size(12.dp))
                Text("এখনো কোনো বার্তা নেই", style = MaterialTheme.typography.titleMedium)
                Text("নিচে লিখে কথোপকথন শুরু করুন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(messages.size, key = { messages[it].msg.id }) { i ->
                    val m = messages[i]
                    val prev = messages.getOrNull(i - 1)
                    val day = bnChatDay(m.msg.createdAt)
                    if (prev == null || bnChatDay(prev.msg.createdAt) != day) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Text(day, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    val showName = prev == null || prev.msg.senderId != m.msg.senderId
                    Bubble(
                        m, showName, chat.canModerate, context,
                        onReply = { editing = null; replyTo = m.msg },
                        onEdit = { replyTo = null; editing = m.msg; draft = m.msg.body },
                        onDelete = { if (m.failed) remove(m) else confirmDelete = m.msg },
                        onReact = { react(m, it) },
                    )
                }
            }
        }
        HorizontalDivider()
        if (chat.canPost) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(8.dp)) {
                val banner = editing?.let { "বার্তা সম্পাদনা" to it.body } ?: replyTo?.let { "${it.senderName.ifBlank { "বার্তা" }}-কে উত্তর" to it.body }
                if (banner != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (editing != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(banner.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(banner.second, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { if (editing != null) draft = ""; editing = null; replyTo = null }) { Icon(Icons.Rounded.Close, contentDescription = "বাতিল") }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 2000) draft = it },
                        placeholder = { Text("উত্তর লিখুন…") },
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { submit() }, enabled = draft.isNotBlank() && !sending, modifier = Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) {
                        if (sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Icon(if (editing != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send, contentDescription = "পাঠান", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        } else {
            Text(
                chat.disabledReason ?: "এই কথোপকথনে নতুন বার্তা পাঠানো যাবে না।",
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    confirmDelete?.let { target ->
        StaffConfirm("বার্তা মুছবেন?", "এই বার্তাটি মুছে ফেলা হবে।", "মুছুন", onConfirm = { messages.firstOrNull { it.msg.id == target.id }?.let(::remove) }, onDismiss = { confirmDelete = null })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(
    m: LocalMsg, showName: Boolean, canModerate: Boolean, context: Context,
    onReply: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onReact: (String) -> Unit,
) {
    val toast = rememberToast()
    val msg = m.msg
    val mine = msg.mine
    var menu by remember { mutableStateOf(false) }
    val canAct = !msg.deleted && !m.pending
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box {
            Column(
                Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            msg.deleted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            mine -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                    )
                    .combinedClickable(onClick = { if (canAct || m.failed) menu = true }, onLongClick = { if (canAct || m.failed) menu = true })
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                val reply = msg.replyTo
                if (reply != null && !msg.deleted) {
                    Column(Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)).padding(8.dp)) {
                        Text(reply.senderName.ifBlank { "বার্তা" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(if (reply.deleted) "বার্তাটি মুছে ফেলা হয়েছে" else reply.body, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.size(4.dp))
                }
                if (showName && !mine) {
                    Text(
                        if (msg.fromStaff) "উস্তাদজি — ${msg.senderName}" else msg.senderName,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        color = if (msg.fromStaff) StaffGold else MaterialTheme.colorScheme.primary,
                    )
                }
                if (msg.deleted) Text("বার্তাটি মুছে ফেলা হয়েছে", fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else OwnText(msg.body, style = MaterialTheme.typography.bodyLarge)
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (msg.editedAt != null && !msg.deleted) Text("সম্পাদিত •", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (m.failed) Text("পাঠানো যায়নি", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    else Text(bnChatTime(msg.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (mine && !msg.deleted && !m.failed) {
                        when {
                            m.pending -> CircularProgressIndicator(Modifier.size(10.dp), strokeWidth = 1.5.dp)
                            msg.readByOther -> Icon(Icons.Rounded.DoneAll, contentDescription = "পড়া হয়েছে", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            else -> Icon(Icons.Rounded.Check, contentDescription = "পাঠানো হয়েছে", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (msg.reactions.isNotEmpty() && !msg.deleted) {
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        msg.reactions.forEach { r ->
                            Surface(
                                onClick = { onReact(r.emoji) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (r.mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(if (r.count > 1) "${r.emoji} ${bn(r.count)}" else r.emoji, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (!m.failed && canAct) {
                    Row(Modifier.padding(horizontal = 6.dp)) {
                        REACTIONS.forEach { e ->
                            val chosen = msg.reactions.any { it.mine && it.emoji == e }
                            Box(
                                Modifier.size(40.dp).clip(CircleShape)
                                    .background(if (chosen) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                                    .combinedClickable(onClick = { menu = false; onReact(e) }),
                                contentAlignment = Alignment.Center,
                            ) { Text(e, style = MaterialTheme.typography.titleLarge) }
                        }
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("উত্তর দিন") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, null) }, onClick = { menu = false; onReply() })
                }
                if (!m.failed) {
                    DropdownMenuItem(text = { Text("কপি") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = {
                        menu = false
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("message", msg.body))
                        toast("কপি হয়েছে")
                    })
                }
                if (mine && !m.failed && canAct) {
                    DropdownMenuItem(text = { Text("সম্পাদনা") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
                }
                if (mine || m.failed || canModerate) {
                    DropdownMenuItem(
                        text = { Text("মুছুন", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}
