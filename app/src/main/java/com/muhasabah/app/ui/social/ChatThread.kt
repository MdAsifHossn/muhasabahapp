package com.muhasabah.app.ui.social

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.site.LoggedOutException
import com.muhasabah.app.data.site.SOCIAL_REACTIONS
import com.muhasabah.app.data.site.SOCIAL_RETENTION_DAYS
import com.muhasabah.app.data.site.SocialMessage
import com.muhasabah.app.data.site.SocialReply
import com.muhasabah.app.data.site.applySocialReaction
import com.muhasabah.app.data.site.socialDelete
import com.muhasabah.app.data.site.socialDmThread
import com.muhasabah.app.data.site.socialEdit
import com.muhasabah.app.data.site.socialGroupThread
import com.muhasabah.app.data.site.socialPreview
import com.muhasabah.app.data.site.socialReact
import com.muhasabah.app.data.site.socialSendDm
import com.muhasabah.app.data.site.socialSendDirect
import com.muhasabah.app.data.site.socialChatWith
import com.muhasabah.app.data.site.socialChatPage
import com.muhasabah.app.data.site.socialSendGroup
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.rememberToast
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val POLL_MS = 4000L
private const val MAX_LEN = 2000

/** Website error text when there is one, else [fallback]. */
internal fun Throwable.socialMessage(fallback: String): String = when (this) {
    is ApiException -> message?.takeIf { it.isNotBlank() } ?: fallback
    is LoggedOutException -> "লগইন করা নেই — আবার প্রবেশ করুন।"
    else -> fallback
}

private sealed interface ChatRow {
    val key: String
    data class Day(val label: String, override val key: String) : ChatRow
    data class Msg(val m: SocialMessage, val showName: Boolean, val tail: Boolean, val spaced: Boolean) : ChatRow {
        override val key get() = m.id
    }
}

private fun buildRows(messages: List<SocialMessage>): List<ChatRow> {
    val out = ArrayList<ChatRow>()
    messages.forEachIndexed { i, m ->
        val prev = messages.getOrNull(i - 1)
        val next = messages.getOrNull(i + 1)
        val day = ChatFormat.dayKey(m.createdAt)
        val newDay = prev == null || ChatFormat.dayKey(prev.createdAt) != day
        val withPrev = !newDay && prev != null && prev.mine == m.mine && prev.senderId == m.senderId
        val withNext = next != null && ChatFormat.dayKey(next.createdAt) == day && next.mine == m.mine && next.senderId == m.senderId
        if (newDay) out += ChatRow.Day(ChatFormat.dayLabel(m.createdAt), "day-$day-${m.id}")
        out += ChatRow.Msg(m, showName = !m.mine && !withPrev, tail = !withNext, spaced = !withPrev)
    }
    return out
}

/**
 * Full-screen chat (website's ChatThread): bubbles, replies, reactions, edit/delete, polling every
 * 4 s while the screen is open. [groupId] = a group; [peerId] = the two-person conversation with that user;
 * both null = the old single thread (kept for safety).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatThread(
    groupId: String?,
    initialMessages: List<SocialMessage>,
    title: String,
    subtitle: String?,
    canModerate: Boolean,
    onBack: () -> Unit,
    headerActions: @Composable RowScope.() -> Unit = {},
    peerId: String? = null,
    canPost: Boolean = true,
    disabledReason: String? = null,
) {
    val isGroup = groupId != null
    val page = socialChatPage(groupId, peerId)
    val site = app().site
    val http = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var messages by remember(groupId, peerId) { mutableStateOf(initialMessages) }
    var draft by rememberSaveable(groupId, peerId) { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<SocialMessage?>(null) }
    var editing by remember { mutableStateOf<SocialMessage?>(null) }
    var sending by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<SocialMessage?>(null) }
    val stick = remember { booleanArrayOf(true) }
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }

    // reverseLayout: index 0 is the newest message at the bottom.
    val rows = remember(messages) { buildRows(messages).asReversed() }
    fun nearBottom() = listState.firstVisibleItemIndex <= 1

    LaunchedEffect(messages.size) {
        if (stick[0] && rows.isNotEmpty()) listState.animateScrollToItem(0)
    }

    // Poll while the screen is visible (like the website's visibility-aware interval).
    LaunchedEffect(groupId, peerId) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                try {
                    val fresh = when {
                        groupId != null -> socialGroupThread(http, groupId)
                        peerId != null -> socialChatWith(http, peerId).messages
                        else -> socialDmThread(http)
                    }
                    stick[0] = nearBottom()
                    messages = fresh + messages.filter { it.pending || it.failed }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // offline — try again on the next tick
                }
                delay(POLL_MS)
            }
        }
    }

    fun cancelEdit() { editing = null; draft = "" }

    fun submit() {
        val body = draft.trim()
        if (body.isEmpty() || sending) return
        val target = editing
        if (target != null) {
            sending = true
            scope.launch {
                try {
                    site.socialEdit(isGroup, target.id, body, page)
                    messages = messages.map { if (it.id == target.id) it.copy(body = body, editedAt = java.time.Instant.now().toString()) else it }
                    editing = null
                    draft = ""
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    toast(e.socialMessage("বার্তা সম্পাদনা করা যায়নি।"))
                } finally { sending = false }
            }
            return
        }
        val tempId = "temp-${System.currentTimeMillis()}"
        val reply = replyingTo
        val optimistic = SocialMessage(
            id = tempId, body = body, senderId = "me", mine = true, createdAt = java.time.Instant.now().toString(),
            replyTo = reply?.let { SocialReply(it.id, it.senderName, socialPreview(it.body), false) }, pending = true,
        )
        val replyToId = reply?.takeIf { !it.pending }?.id
        replyingTo = null
        stick[0] = true
        messages = messages + optimistic
        draft = ""
        sending = true
        scope.launch {
            try {
                val saved = when {
                    groupId != null -> site.socialSendGroup(groupId, body, replyToId)
                    peerId != null -> site.socialSendDirect(peerId, body, replyToId)
                    else -> site.socialSendDm(body, replyToId)
                }
                // A poll may already have delivered the saved copy — keep exactly one.
                messages = messages.filter { it.id != saved.id }.map { if (it.id == tempId) saved else it }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                messages = messages.map { if (it.id == tempId) it.copy(pending = false, failed = true) else it }
                toast(e.socialMessage("বার্তা পাঠানো যায়নি।"))
            } finally { sending = false }
        }
    }

    fun remove(m: SocialMessage) {
        if (m.failed) { messages = messages.filter { it.id != m.id }; return }
        scope.launch {
            try {
                site.socialDelete(isGroup, m.id, page)
                toast("বার্তাটি মুছে ফেলা হয়েছে")
                messages = messages.map { if (it.id == m.id) it.copy(deleted = true, body = "") else it }
                if (editing?.id == m.id) cancelEdit()
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                toast(e.socialMessage("বার্তা মোছা যায়নি।"))
            }
        }
    }

    fun react(m: SocialMessage, emoji: String) {
        if (m.pending || m.failed || m.deleted) return
        val before = m.reactions
        messages = messages.map { if (it.id == m.id) it.copy(reactions = applySocialReaction(it.reactions, emoji)) else it }
        scope.launch {
            try {
                val fresh = site.socialReact(isGroup, m.id, emoji, page)
                messages = messages.map { if (it.id == m.id) it.copy(reactions = fresh) else it }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                messages = messages.map { if (it.id == m.id) it.copy(reactions = before) else it }
                toast(e.socialMessage("প্রতিক্রিয়া দেওয়া যায়নি।"))
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = title, subtitle = subtitle, onBack = onBack, actions = { Row(content = headerActions) }) },
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize(),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (messages.isEmpty()) {
                    ChatEmpty(if (isGroup) "গ্রুপে প্রথম বার্তাটি লিখুন।" else if (peerId != null) "প্রথম বার্তাটি লিখুন — শুধু আপনারা দুজন এটা দেখতে পাবেন।" else "আমল, পড়াশোনা বা যেকোনো বিষয়ে উস্তাদজিকে প্রশ্ন করুন — উত্তর এখানেই পাবেন।")
                } else {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        items(rows, key = { it.key }) { row ->
                            when (row) {
                                is ChatRow.Day -> DayChip(row.label)
                                is ChatRow.Msg -> Bubble(
                                    row = row,
                                    onMenu = { menuFor = row.m },
                                    onReact = { react(row.m, it) },
                                )
                            }
                        }
                    }
                }
            }
            if (!canPost) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                    Text(
                        disabledReason ?: "এখানে বার্তা পাঠানো যাবে না।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else Composer(
                draft = draft,
                onDraft = { if (it.length <= MAX_LEN) draft = it },
                replyingTo = replyingTo?.takeIf { editing == null },
                editing = editing,
                sending = sending,
                placeholder = if (isGroup || peerId != null) "বার্তা লিখুন…" else "উস্তাদজিকে লিখুন…",
                focus = focus,
                onCancelReply = { replyingTo = null },
                onCancelEdit = ::cancelEdit,
                onSend = ::submit,
            )
        }
    }

    menuFor?.let { m ->
        MessageMenu(
            message = m,
            canModerate = canModerate,
            onDismiss = { menuFor = null },
            onReact = { menuFor = null; react(m, it) },
            onReply = {
                menuFor = null
                editing = null
                replyingTo = m
                runCatching { focus.requestFocus() }
            },
            onCopy = {
                menuFor = null
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("বার্তা", m.body))
                toast("কপি হয়েছে")
            },
            onEdit = {
                menuFor = null
                replyingTo = null
                editing = m
                draft = m.body
                runCatching { focus.requestFocus() }
            },
            onDelete = { menuFor = null; remove(m) },
        )
    }
}

@Composable
private fun ChatEmpty(hint: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("আসসালামু আলাইকুম", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DayChip(label: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(label, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(row: ChatRow.Msg, onMenu: () -> Unit, onReact: (String) -> Unit) {
    val m = row.m
    val mine = m.mine
    val scheme = MaterialTheme.colorScheme
    val big = 20.dp
    val small = 6.dp
    val shape = if (mine) RoundedCornerShape(big, big, if (row.tail) small else big, big)
    else RoundedCornerShape(big, big, big, if (row.tail) small else big)
    val canAct = !m.deleted && !m.pending
    Column(
        Modifier.fillMaxWidth().padding(top = if (row.spaced) 8.dp else 2.dp),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = shape,
            color = when {
                m.deleted -> scheme.background
                mine -> scheme.primaryContainer
                else -> scheme.surface
            },
            border = when {
                m.failed -> BorderStroke(2.dp, scheme.error)
                m.deleted -> BorderStroke(1.dp, scheme.outline)
                mine -> BorderStroke(1.dp, scheme.primary.copy(alpha = 0.2f))
                else -> BorderStroke(1.dp, scheme.outlineVariant)
            },
            modifier = Modifier
                .widthIn(max = 300.dp)
                .alpha(if (m.pending) 0.7f else 1f)
                .clip(shape)
                .combinedClickable(enabled = canAct || m.failed, onClick = onMenu, onLongClick = onMenu),
        ) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp)) {
                val reply = m.replyTo
                if (reply != null && !m.deleted) {
                    Row(
                        Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(8.dp)).background(scheme.onSurface.copy(alpha = 0.05f)),
                    ) {
                        Box(Modifier.width(4.dp).height(40.dp).background(scheme.primary.copy(alpha = 0.7f)))
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(reply.senderName.ifBlank { "বার্তা" }, style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (reply.deleted) "বার্তাটি মুছে ফেলা হয়েছে" else reply.body, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (row.showName && !mine) {
                    Text(
                        if (m.fromStaff) "উস্তাদজি — ${m.senderName}" else m.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (m.fromStaff) scheme.tertiary else scheme.primary,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                if (m.deleted) {
                    Text("বার্তাটি মুছে ফেলা হয়েছে", fontStyle = FontStyle.Italic, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                } else {
                    OwnText(m.body, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 24.sp), color = scheme.onSurface)
                }
                Row(
                    Modifier.align(Alignment.End).padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val meta = MaterialTheme.typography.labelSmall
                    if (m.editedAt != null && !m.deleted) Text("সম্পাদিত •", style = meta, color = scheme.onSurfaceVariant)
                    if (m.failed) Text("পাঠানো যায়নি", style = meta, color = scheme.error, fontWeight = FontWeight.SemiBold)
                    else Text(ChatFormat.time(m.createdAt), style = meta, color = scheme.onSurfaceVariant)
                    if (mine && !m.deleted && !m.failed) {
                        val icon: ImageVector = when {
                            m.pending -> Icons.Rounded.Schedule
                            m.readByOther -> Icons.Rounded.DoneAll
                            else -> Icons.Rounded.Check
                        }
                        Icon(icon, contentDescription = if (m.readByOther) "পড়া হয়েছে" else "পাঠানো হয়েছে", modifier = Modifier.size(14.dp), tint = if (m.readByOther) scheme.primary else scheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (m.reactions.isNotEmpty() && !m.deleted) {
            Row(Modifier.padding(top = 3.dp, start = 6.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                m.reactions.forEach { r ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (r.mine) scheme.primaryContainer else scheme.surface,
                        border = BorderStroke(1.dp, if (r.mine) scheme.primary.copy(alpha = 0.6f) else scheme.outlineVariant),
                        onClick = { onReact(r.emoji) },
                    ) {
                        Row(Modifier.padding(horizontal = 7.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(r.emoji, fontSize = 13.sp)
                            if (r.count > 1) Text(" " + bn(r.count), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    onDraft: (String) -> Unit,
    replyingTo: SocialMessage?,
    editing: SocialMessage?,
    sending: Boolean,
    placeholder: String,
    focus: FocusRequester,
    onCancelReply: () -> Unit,
    onCancelEdit: () -> Unit,
    onSend: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surface, tonalElevation = 0.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (replyingTo != null) {
                Banner(Icons.AutoMirrored.Rounded.Reply, if (replyingTo.mine) "নিজের বার্তা" else replyingTo.senderName, replyingTo.body.ifBlank { "বার্তা" }, "উত্তর বাতিল", onCancelReply)
            }
            if (editing != null) {
                Banner(Icons.Rounded.Edit, null, "সম্পাদনা: ${editing.body}", "সম্পাদনা বাতিল", onCancelEdit)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraft,
                    placeholder = { Text(placeholder) },
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = scheme.background, focusedContainerColor = scheme.background),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                FilledIconButton(
                    onClick = onSend,
                    enabled = draft.isNotBlank() && !sending,
                    modifier = Modifier.size(52.dp),
                ) {
                    when {
                        sending -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = scheme.onPrimary)
                        editing != null -> Icon(Icons.Rounded.Check, contentDescription = "সংরক্ষণ করুন")
                        else -> Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "পাঠান")
                    }
                }
            }
            Text(
                bn("বার্তা $SOCIAL_RETENTION_DAYS দিন পর স্বয়ংক্রিয়ভাবে মুছে যায়।"),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun Banner(icon: ImageVector, heading: String?, text: String, cancelLabel: String, onCancel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(10.dp)).background(scheme.primaryContainer).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
        Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 6.dp)) {
            if (heading != null) Text(heading, style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, contentDescription = cancelLabel, modifier = Modifier.size(18.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageMenu(
    message: SocialMessage,
    canModerate: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val canAct = !message.deleted && !message.pending
    val itemColors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        com.muhasabah.app.ui.common.SheetColumn(Modifier.padding(bottom = 16.dp)) {
            if (!message.failed && canAct) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SOCIAL_REACTIONS.forEach { emoji ->
                        val chosen = message.reactions.any { it.mine && it.emoji == emoji }
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(if (chosen) scheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent).clickable { onReact(emoji) },
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji, fontSize = 24.sp) }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = scheme.outlineVariant)
                MenuRow(Icons.AutoMirrored.Rounded.Reply, "উত্তর দিন", itemColors, onReply)
            }
            if (!message.failed) MenuRow(Icons.Rounded.ContentCopy, "কপি", itemColors, onCopy)
            if (message.mine && !message.failed && canAct) MenuRow(Icons.Rounded.Edit, "সম্পাদনা", itemColors, onEdit)
            if (message.mine || message.failed || canModerate) {
                MenuRow(Icons.Rounded.DeleteOutline, "মুছুন", itemColors, onDelete, danger = true)
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, colors: androidx.compose.material3.ListItemColors, onClick: () -> Unit, danger: Boolean = false) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    ListItem(
        headlineContent = { Text(label, color = tint) },
        leadingContent = { Icon(icon, contentDescription = null, tint = tint) },
        colors = colors,
        modifier = Modifier.clickable(onClick = onClick),
    )
}
