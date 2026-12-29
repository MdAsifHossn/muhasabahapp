package com.muhasabah.app.ui.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material3.ExperimentalMaterial3Api
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muhasabah.app.data.site.SocialNotice
import com.muhasabah.app.data.site.SocialNotification
import com.muhasabah.app.data.site.SocialNotifications
import com.muhasabah.app.data.site.parseSocialNotices
import com.muhasabah.app.data.site.parseSocialReviews
import com.muhasabah.app.data.site.socialDmThread
import com.muhasabah.app.data.site.socialMarkNotificationRead
import com.muhasabah.app.data.site.socialDeleteNotification
import com.muhasabah.app.data.site.socialNotifications
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.Loader
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.AppCard

/** Quietly reloads [loader] whenever the screen comes back into view (after the first time). */
@Composable
internal fun RefreshOnResume(loader: Loader<*>, everyMs: Long? = null) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        var first = true
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!first) loader.refresh()
            first = false
            if (everyMs != null) while (true) { delay(everyMs); loader.refresh() }
        }
    }
}

@Composable
internal fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// ── /dashboard/notices ───────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticesScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("notices") { parseSocialNotices(site.page("/dashboard/notices")) }
    var open by remember { mutableStateOf<SocialNotice?>(null) }
    Scaffold(topBar = { AppTopBar("নোটিশ বোর্ড", subtitle = "উস্তাদজির ঘোষণা, দিকনির্দেশনা ও খবর।", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { notices ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (notices.isEmpty()) item {
                        EmptyState(Icons.Rounded.Campaign, "এখনো কোনো নোটিশ নেই", "নতুন ঘোষণা এলে এখানে দেখা যাবে।")
                    }
                    items(notices) { n -> NoticeCard(n, compact = true) { open = n } }
                }
            }
        }
    }
    open?.let { n ->
        ModalBottomSheet(onDismissRequest = { open = null }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
                NoticeBadges(n)
                Spacer(Modifier.height(8.dp))
                OwnText(n.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                SelectionContainer {
                    OwnText(n.body, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp))
                }
                Spacer(Modifier.height(14.dp))
                Text("— ${n.author}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NoticeBadges(n: SocialNotice) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (n.pinned) Pill("পিন করা", scheme.tertiary, Icons.Rounded.PushPin)
        n.audience?.let { Pill(it, if (it.startsWith("বোন")) palette.female else palette.info) }
        Spacer(Modifier.weight(1f))
        Text(n.ago, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun Pill(text: String, color: Color, icon: ImageVector? = null) {
    Row(
        Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(3.dp)) }
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NoticeCard(n: SocialNotice, compact: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    AppCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 0.dp) {
        Column(Modifier.fillMaxWidth().background(if (n.pinned) scheme.tertiary.copy(alpha = 0.10f) else Color.Transparent).padding(16.dp)) {
            NoticeBadges(n)
            Spacer(Modifier.height(8.dp))
            OwnText(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                n.body,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                color = scheme.onSurfaceVariant,
                maxLines = if (compact) 4 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text("— ${n.author}", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}

// ── /dashboard/reviews ───────────────────────────────────────────────────

@Composable
fun ReviewsScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("reviews") { parseSocialReviews(site.page("/dashboard/reviews")) }
    Scaffold(topBar = { AppTopBar("উস্তাদের রিভিউ", subtitle = "উস্তাদজি আপনার আমলনামা দেখে যে পরামর্শ দিয়েছেন।", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { reviews ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (reviews.isEmpty()) item {
                        EmptyState(Icons.Rounded.RateReview, "এখনো কোনো রিভিউ নেই", "উস্তাদজি রিভিউ প্রকাশ করলে এখানে দেখা যাবে।")
                    }
                    items(reviews) { r ->
                        val scheme = MaterialTheme.colorScheme
                        SectionCard {
                            Column {
                                Text(r.date, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                Spacer(Modifier.height(10.dp))
                                SelectionContainer {
                                    OwnText(r.comment, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 30.sp))
                                }
                                Spacer(Modifier.height(14.dp))
                                Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(34.dp).background(scheme.tertiary.copy(alpha = 0.18f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Text(r.reviewer.take(1), color = scheme.tertiary, fontWeight = FontWeight.Bold) }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(r.reviewer, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        if (r.role.isNotBlank()) Text(r.role, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Notifications (header bell) ──────────────────────────────────────────

@Composable
fun NotificationsScreen() {
    val http = app().http
    val nav = nav()
    val scope = rememberCoroutineScope()
    val loader = rememberLoader("notifications") { socialNotifications(http) }
    // Local read marks so taps show at once (the website updates optimistically too).
    var readIds by remember { mutableStateOf(emptySet<String>()) }
    var allRead by remember { mutableStateOf(false) }
    var removed by remember { mutableStateOf(emptySet<String>()) }
    var confirmClear by remember { mutableStateOf(false) }
    val toast = com.muhasabah.app.ui.common.rememberToast()
    RefreshOnResume(loader, everyMs = 60_000)
    LaunchedEffect(loader.value) { readIds = emptySet(); allRead = false; removed = emptySet() }

    fun isRead(n: SocialNotification) = allRead || n.readAt != null || n.id in readIds
    val unread = loader.value?.let { v -> if (allRead) 0 else maxOf(0, v.unread - v.items.count { it.readAt == null && (it.id in readIds || it.id in removed) }) } ?: 0
    // Keep the header bell's count in step with what this screen shows.
    LaunchedEffect(loader.value, unread) {
        val v = loader.value ?: return@LaunchedEffect
        val bell = if (allRead) 0 else v.bellUnread - v.items.count { it.readAt == null && (it.id in readIds || it.id in removed) && it.kind != "MESSAGE" }
        com.muhasabah.app.data.site.UnreadNotifications.set(bell)
    }

    Scaffold(
        topBar = {
            AppTopBar(
                "নোটিফিকেশন",
                subtitle = if (unread > 0) bn(unread) + "টি অপঠিত" else null,
                onBack = nav::back,
                actions = {
                    TextButton(
                        enabled = unread > 0,
                        onClick = {
                            allRead = true
                            scope.launch { runCatching { socialMarkNotificationRead(http, null) }; loader.refresh() }
                        },
                    ) {
                        Icon(Icons.Rounded.DoneAll, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("সব পড়া হয়েছে")
                    }
                    androidx.compose.material3.IconButton(
                        enabled = loader.value?.items?.any { it.id !in removed } == true,
                        onClick = { confirmClear = true },
                    ) { Icon(Icons.Rounded.DeleteSweep, contentDescription = "সব নোটিফিকেশন মুছুন") }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { data: SocialNotifications ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (data.items.none { it.id !in removed }) item {
                        EmptyState(Icons.Rounded.NotificationsNone, "কোনো নোটিফিকেশন নেই", "নতুন বার্তা, নোটিশ বা খবর এলে এখানে দেখা যাবে।")
                    }
                    items(data.items.filter { it.id !in removed }, key = { it.id }) { n ->
                        NotificationRow(n, read = isRead(n), onDelete = {
                            removed = removed + n.id
                            scope.launch {
                                runCatching { socialDeleteNotification(http, n.id) }
                                    .onFailure { removed = removed - n.id; toast(it.socialMessage("নোটিফিকেশন মোছা যায়নি।")) }
                            }
                        }) {
                            if (!isRead(n)) {
                                readIds = readIds + n.id
                                scope.launch { runCatching { socialMarkNotificationRead(http, n.id) } }
                            }
                            if (n.href.isNotBlank()) nav.openSite(n.href)
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("সব নোটিফিকেশন মুছবেন?") },
            text = { Text("আপনার সব নোটিফিকেশন মুছে যাবে, ফেরত আনা যাবে না। বার্তাগুলো মুছবে না।") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    val before = removed
                    removed = removed + loader.value?.items.orEmpty().map { it.id }
                    scope.launch {
                        runCatching { socialDeleteNotification(http, null) }
                            .onSuccess { loader.refresh() }
                            .onFailure { removed = before; toast(it.socialMessage("নোটিফিকেশন মোছা যায়নি।")) }
                    }
                }) { Text("সব মুছুন", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("বাতিল") } },
        )
    }
}

@Composable
private fun NotificationRow(n: SocialNotification, read: Boolean, onDelete: () -> Unit, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (icon, tone) = when (n.kind) {
        "MESSAGE" -> Icons.Rounded.ChatBubbleOutline to palette.info
        "STREAK" -> Icons.Rounded.LocalFireDepartment to palette.orange
        else -> Icons.Rounded.Campaign to palette.warning
    }
    AppCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 0.dp) {
        Row(Modifier.fillMaxWidth().background(if (read) Color.Transparent else scheme.primaryContainer.copy(alpha = 0.6f)).padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(38.dp).background(tone.copy(alpha = 0.15f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tone, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        n.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (read) FontWeight.Medium else FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!read) Box(Modifier.padding(start = 8.dp, top = 6.dp).size(8.dp).background(scheme.error, CircleShape))
                }
                if (n.body.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    OwnText(n.body, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                Text(ChatFormat.ago(n.createdAt), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            androidx.compose.material3.IconButton(onClick = onDelete, modifier = Modifier.padding(start = 4.dp).size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "নোটিফিকেশনটি মুছুন", tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
