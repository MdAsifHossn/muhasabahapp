package com.muhasabah.app.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.SocialContact
import com.muhasabah.app.data.site.SocialConversation
import com.muhasabah.app.data.site.SocialInbox
import com.muhasabah.app.data.site.socialChatWith
import com.muhasabah.app.data.site.socialContacts
import com.muhasabah.app.data.site.socialInbox
import com.muhasabah.app.ui.common.AppCard
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import kotlinx.coroutines.delay

// ── /dashboard/messages — the signed-in user's own two-person conversations ──

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen() {
    val http = app().http
    val nav = nav()
    val loader = rememberLoader("inbox") { socialInbox(http) }
    var picking by remember { mutableStateOf(false) }
    RefreshOnResume(loader, everyMs = 15_000)

    Scaffold(
        topBar = {
            val unread = loader.value?.unread ?: 0
            AppTopBar("বার্তা", subtitle = if (unread > 0) bn(unread) + "টি অপঠিত" else "শুধু আপনি আর যাকে লিখছেন, সেই দুজন দেখতে পান", onBack = nav::back)
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { picking = true },
                icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                text = { Text("নতুন বার্তা") },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { inbox: SocialInbox ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (inbox.conversations.isEmpty()) item {
                        EmptyState(Icons.Rounded.Forum, "এখনো কোনো বার্তা নেই", "নিচের \"নতুন বার্তা\" চেপে কাউকে লিখুন। বার্তা ৭ দিন পর নিজে থেকে মুছে যায়।")
                    }
                    items(inbox.conversations, key = { it.userId }) { c ->
                        ConversationRow(c) { nav.open("social/chat/${c.userId}") }
                    }
                }
            }
        }
    }

    if (picking) {
        ModalBottomSheet(onDismissRequest = { picking = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            ContactPicker { contact -> picking = false; nav.open("social/chat/${contact.userId}") }
        }
    }
}

@Composable
private fun ConversationRow(c: SocialConversation, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val unread = c.unread > 0
    AppCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(c.name, c.gender)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.name, fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (c.roleLabel.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(c.roleLabel, style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1)
                    }
                }
                val preview = when {
                    c.lastDeleted -> "বার্তাটি মুছে ফেলা হয়েছে"
                    c.lastMine -> "আপনি: " + c.lastBody
                    else -> c.lastBody
                }
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unread) scheme.onSurface else scheme.onSurfaceVariant,
                    fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(ChatFormat.ago(c.lastAt), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                if (unread) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        bn(c.unread),
                        color = scheme.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.defaultMinSize(minWidth = 20.dp).clip(CircleShape).background(scheme.primary).padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String, gender: String?) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (gender == "FEMALE") scheme.tertiaryContainer else scheme.primaryContainer
    val fg = if (gender == "FEMALE") scheme.onTertiaryContainer else scheme.onPrimaryContainer
    Box(Modifier.size(44.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).ifBlank { "?" }, color = fg, fontWeight = FontWeight.Bold)
    }
}

/** Only the people the server says this user may write to (members see Ustadhji and the admins). */
@Composable
private fun ContactPicker(onPick: (SocialContact) -> Unit) {
    val http = app().http
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SocialContact>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        delay(if (query.isBlank()) 0 else 300)
        runCatching { socialContacts(http, query) }
            .onSuccess { results = it; error = null }
            .onFailure { error = it.socialMessage("তালিকা আনা যায়নি।") }
    }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
        Text("কাকে লিখবেন?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("শুধু যাদের লেখার অনুমতি আছে, তারাই এখানে আছেন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(60) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("নাম খুঁজুন") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        val list = results
        when {
            error != null && list == null -> Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 16.dp))
            list == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { com.muhasabah.app.ui.common.BrandLoader(size = 52.dp, label = null) }
            list.isEmpty() -> Text("কাউকে পাওয়া যায়নি।", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(list, key = { it.userId }) { c ->
                    AppCard(Modifier.fillMaxWidth(), onClick = { onPick(c) }, padding = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.name, c.gender)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (c.roleLabel.isNotBlank()) Text(c.roleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── /dashboard/messages/<userId> — you and one other person ──

@Composable
fun DirectChatScreen(userId: String) {
    val http = app().http
    val nav = nav()
    val loader = rememberLoader("dm-$userId") { socialChatWith(http, userId) }
    when (val v = loader.value) {
        null -> Scaffold(topBar = { AppTopBar("কথোপকথন", onBack = nav::back) }) { p ->
            Box(Modifier.padding(p)) { LoadContent(loader) {} }
        }
        else -> ChatThread(
            groupId = null,
            peerId = userId,
            initialMessages = v.messages,
            title = v.peer.name.ifBlank { "কথোপকথন" },
            subtitle = listOf(v.peer.roleLabel, "শুধু আপনারা দুজন দেখেন").filter { it.isNotBlank() }.joinToString(" • "),
            canModerate = false,
            canPost = v.canSend && v.peer.isActive,
            disabledReason = v.disabledReason,
            onBack = nav::back,
        )
    }
}
