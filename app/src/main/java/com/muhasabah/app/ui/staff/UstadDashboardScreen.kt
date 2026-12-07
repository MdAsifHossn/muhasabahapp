package com.muhasabah.app.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffBoardMember
import com.muhasabah.app.data.site.StaffUstadDashboard
import com.muhasabah.app.data.site.parseStaffUstadDashboard
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.HeroCard

/** /dashboard/ustad — সদস্যদের আজকের অবস্থা. */
@Composable
fun UstadDashboardScreen(asTab: Boolean = false) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("ustad") { parseStaffUstadDashboard(site.staffPage("/dashboard/ustad")) }
    // Ustadh gets every tool; a member with admin power (website admin patch) only the reviewer ones.
    val full = com.muhasabah.app.data.AppRole.ustadh || app().auth.cachedUser?.role == "USTADH"
    Scaffold(
        topBar = {
            AppTopBar(
                title = if (full) "উস্তাদ প্যানেল" else "অ্যাডমিন প্যানেল",
                subtitle = loader.value?.greeting,
                onBack = if (asTab) null else nav::back,
                actions = {
                    IconButton(onClick = { nav.openSite("/dashboard/ustad/messages") }) { Icon(Icons.Rounded.Chat, contentDescription = "সদস্যদের বার্তা") }
                    if (full) IconButton(onClick = { nav.openSite("/dashboard/admin") }) { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "সারসংক্ষেপ") }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { UstadBody(it, full) }
        }
    }
}

private enum class BoardFilter { ALL, PENDING, ATTENTION, MALE, FEMALE }

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun UstadBody(data: StaffUstadDashboard, full: Boolean) {
    val nav = nav()
    val members = data.members
    val visible = members.filter { !it.hidden }
    val submittedToday = visible.filter { it.todayStatus == "submitted" }
    fun avg(v: List<Double>) = if (v.isEmpty()) 0.0 else Math.round(v.sum() / v.size).toDouble()
    val todayAvg = avg(submittedToday.map { it.todayPercent ?: 0.0 })
    val weekAvg = avg(visible.mapNotNull { it.weekPercent })
    val attention = members.filter { it.needsAttention }
    val share = if (visible.isEmpty()) 0f else submittedToday.size.toFloat() / visible.size
    val brothers = members.count { it.gender == "MALE" }
    val sisters = members.count { it.gender == "FEMALE" }
    val topStreaks = members.filter { (it.streak?.current ?: 0) > 0 }.sortedByDescending { it.streak?.current ?: 0 }.take(5)

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(BoardFilter.PENDING) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var picked by androidx.compose.runtime.remember { mutableStateOf<StaffBoardMember?>(null) }
    picked?.let { m ->
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { picked = null }) {
            com.muhasabah.app.ui.dashboard.MemberActions(m, true) { href -> picked = null; nav.openSite(href) }
        }
    }
    val filtered = members.filter { m ->
        (query.isBlank() || m.name.lowercase().contains(query.trim().lowercase())) && when (filter) {
            BoardFilter.ALL -> true
            BoardFilter.PENDING -> !m.hidden && m.todayStatus != "submitted"
            BoardFilter.ATTENTION -> m.needsAttention
            BoardFilter.MALE -> m.gender == "MALE"
            BoardFilter.FEMALE -> m.gender == "FEMALE"
        }
    }

    LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroCard(shape = RoundedCornerShape(14.dp), padding = 18.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("প্রতিদিনের আমলনামা", color = palette.onHeroMuted, style = MaterialTheme.typography.labelMedium)
                        Text("আজকের জমার অবস্থা", color = palette.onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (data.dateLine.isNotBlank()) Text(data.dateLine, color = palette.onHeroMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${bn(submittedToday.size)}/${bn(visible.size)}", color = palette.heroAccent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("আজ জমা দিয়েছেন", color = palette.onHeroMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { share },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                    color = palette.heroAccent,
                    trackColor = palette.onHero.copy(alpha = 0.15f),
                )
            }
        }
        stickyHeader(key = "tabs") {
            androidx.compose.material3.PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                listOf("সদস্যরা", "সারসংক্ষেপ", "টুলস").forEachIndexed { i, label ->
                    androidx.compose.material3.Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium) })
                }
            }
        }
        if (tab == 1) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StaffStatTile("সদস্য", bn(members.size), "ভাই ${bn(brothers)} • বোন ${bn(sisters)}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    StaffStatTile("আজকের গড়", pct(todayAvg), "যারা জমা দিয়েছেন", MaterialTheme.colorScheme.primary, Modifier.weight(1f), progress = todayAvg)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StaffStatTile("৭ দিনের গড়", pct(weekAvg), "না জমা দেওয়া দিন ০% ধরে", StaffGold, Modifier.weight(1f))
                    StaffStatTile("মনোযোগ দরকার", bn(attention.size), "৩ দিন জমা নেই বা গড় ৪০%-এর নিচে", StaffDanger, Modifier.weight(1f))
                }
            }
        }
        if (tab == 2) item {
            val actions = listOf(
                Triple("সদস্যদের আমলনামা", Icons.Rounded.GridView, "/dashboard/amalnama/grid?days=7"),
                Triple("লিডারবোর্ড", Icons.Rounded.EmojiEvents, "/dashboard/leaderboard"),
                Triple("রিভিউ লিখুন", Icons.Rounded.RateReview, "/dashboard/ustad/reviews"),
                Triple("নোটিশ দিন", Icons.Rounded.Campaign, "/dashboard/ustad/notices"),
                Triple("আমল আইটেম", Icons.AutoMirrored.Rounded.ListAlt, "/dashboard/amal-items"),
                Triple("সদস্যদের বার্তা", Icons.Rounded.Chat, "/dashboard/ustad/messages"),
                Triple("অ্যাডমিন বানান", Icons.Rounded.AdminPanelSettings, "app:staff/admins"),
                Triple("ব্যবহারকারী ও অনুমতি", Icons.Rounded.Groups, "/dashboard/admin/members"),
                Triple("সাইট সেটিংস", Icons.Rounded.Settings, "/dashboard/admin/settings"),
            )
            val reviewerOnly = setOf("/dashboard/amalnama/grid?days=7", "/dashboard/leaderboard", "/dashboard/ustad/reviews", "/dashboard/ustad/messages", "/dashboard/ustad/notices")
            QuickGrid(actions.filter { full || it.third in reviewerOnly }.map { (l, i, h) -> QuickAction(l, i) { if (h.startsWith("app:")) nav.open(h.removePrefix("app:")) else nav.openSite(h) } })
        }
        if (tab == 0) if (members.isEmpty()) {
            item { StaffEmpty("এখনও কোনো সদস্য নেই", "সদস্যরা নিবন্ধন করলে এখানে দেখা যাবে।") }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StaffSearchField(query, "সদস্যের নাম খুঁজুন", { query = it })
                    StaffSegmented(
                        filter,
                        listOf(
                            Triple(BoardFilter.ALL, "সবাই", members.size),
                            Triple(BoardFilter.PENDING, "আজ বাকি", members.count { !it.hidden && it.todayStatus != "submitted" }),
                            Triple(BoardFilter.ATTENTION, "মনোযোগ দরকার", attention.size),
                            Triple(BoardFilter.MALE, "ভাইয়েরা", brothers),
                            Triple(BoardFilter.FEMALE, "বোনেরা", sisters),
                        ),
                    ) { filter = it }
                }
            }
            if (filtered.isEmpty()) item { StaffEmpty("এই তালিকায় কোনো সদস্য নেই।") }
            if (filtered.isNotEmpty()) item {
                SectionCard {
                    Column {
                        filtered.forEachIndexed { i, m ->
                            if (i > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            com.muhasabah.app.ui.dashboard.MemberRow(m) { picked = m }
                        }
                    }
                }
            }
        }
        if (tab == 1) item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = StaffGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("সেরা ধারাবাহিকতা", fontWeight = FontWeight.Bold)
                    }
                    Text("পাঁচ ওয়াক্তে তাকবীরে উলা (ভাই) / আউয়াল ওয়াক্ত (বোন) — টানা দিন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (topStreaks.isEmpty()) Text("এখনো কারো চলমান ধারাবাহিকতা নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    topStreaks.forEachIndexed { i, m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(if (i == 0) StaffGold else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) { Text(bn(i + 1), color = if (i == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.width(10.dp))
                            TextButton(onClick = { nav.openSite("/dashboard/amalnama/grid?member=${m.id}&days=7") }, modifier = Modifier.weight(1f)) {
                                Text(m.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.SemiBold)
                            }
                            StaffPill("${bn(m.streak?.current ?: 0)} দিন", StaffGold)
                        }
                    }
                }
            }
        }
        if (tab == 1) item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StaffWarning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("মনোযোগ দরকার", fontWeight = FontWeight.Bold)
                    }
                    if (attention.isEmpty()) Text("আলহামদুলিল্লাহ, সবাই নিয়মিত আছেন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    attention.take(8).forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("শেষ জমা: ${m.lastSubmitted ?: "কখনো নয়"} • ৭ দিন ${pct(m.weekPercent)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { nav.openSite("/dashboard/amalnama/grid?member=${m.id}&days=7") }) { Text("দেখুন") }
                        }
                    }
                }
            }
        }
        if (tab == 1) item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("সাম্প্রতিক জমা", fontWeight = FontWeight.Bold)
                    if (data.recent.isEmpty()) Text("এখনও কোনো জমা নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    data.recent.forEach { r ->
                        val female = members.firstOrNull { it.id == r.memberId }?.gender == "FEMALE"
                        Surface(onClick = { nav.openSite("/dashboard/amalnama/grid?member=${r.memberId}&days=7") }, color = Color.Transparent, shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                StaffAvatar(r.name, female, 36)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(r.whenText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (r.periodDay) { StaffPill("ওজরের দিন", StaffFemale); Spacer(Modifier.width(6.dp)) }
                                Text(r.percent, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal class QuickAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickGrid(actions: List<QuickAction>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { a ->
                    Surface(
                        onClick = a.onClick,
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                Icon(a.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(a.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
