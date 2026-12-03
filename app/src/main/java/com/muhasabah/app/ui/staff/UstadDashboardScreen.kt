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

/** /dashboard/ustad — সদস্যদের আজকের অবস্থা. */
@Composable
fun UstadDashboardScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("ustad") { parseStaffUstadDashboard(site.staffPage("/dashboard/ustad")) }
    Scaffold(
        topBar = {
            AppTopBar(
                title = "উস্তাদ প্যানেল",
                subtitle = loader.value?.greeting,
                onBack = nav::back,
                actions = {
                    IconButton(onClick = { nav.openSite("/dashboard/ustad/messages") }) { Icon(Icons.Rounded.Chat, contentDescription = "সদস্যদের বার্তা") }
                    IconButton(onClick = { nav.openSite("/dashboard/admin") }) { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "সারসংক্ষেপ") }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { UstadBody(it) }
        }
    }
}

private enum class BoardFilter { ALL, PENDING, ATTENTION, MALE, FEMALE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UstadBody(data: StaffUstadDashboard) {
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
    var filter by rememberSaveable { mutableStateOf(BoardFilter.ALL) }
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
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0F5257), Color(0xFF1B7A80)))).padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("প্রতিদিনের আমলনামা", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                        Text("আজকের জমার অবস্থা", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (data.dateLine.isNotBlank()) Text(data.dateLine, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${bn(submittedToday.size)}/${bn(visible.size)}", color = Color(0xFFEBE6DA), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("আজ জমা দিয়েছেন", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { share },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                    color = Color(0xFFEBE6DA),
                    trackColor = Color.White.copy(alpha = 0.15f),
                )
            }
        }
        item {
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
        item {
            val actions = listOf(
                Triple("সদস্যদের আমলনামা", Icons.Rounded.GridView, "/dashboard/amalnama/grid?days=7"),
                Triple("লিডারবোর্ড", Icons.Rounded.EmojiEvents, "/dashboard/leaderboard"),
                Triple("রিভিউ লিখুন", Icons.Rounded.RateReview, "/dashboard/ustad/reviews"),
                Triple("নোটিশ দিন", Icons.Rounded.Campaign, "/dashboard/ustad/notices"),
                Triple("আমল আইটেম", Icons.AutoMirrored.Rounded.ListAlt, "/dashboard/amal-items"),
                Triple("সদস্যদের বার্তা", Icons.Rounded.Chat, "/dashboard/ustad/messages"),
            )
            QuickGrid(actions.map { (l, i, h) -> QuickAction(l, i) { nav.openSite(h) } })
        }
        item { Text("সদস্যদের অবস্থা", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
        if (members.isEmpty()) {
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
            items(filtered, key = { it.id }) { MemberCard(it) }
        }
        item {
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
                            ) { Text(bn(i + 1), color = if (i == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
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
        item {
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
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("সাম্প্রতিক জমা", fontWeight = FontWeight.Bold)
                    if (data.recent.isEmpty()) Text("এখনও কোনো জমা নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    data.recent.forEach { r ->
                        val female = members.firstOrNull { it.id == r.memberId }?.gender == "FEMALE"
                        Surface(onClick = { nav.openSite("/dashboard/amalnama/grid?member=${r.memberId}&days=7") }, color = Color.Transparent, shape = RoundedCornerShape(12.dp)) {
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
                        shape = RoundedCornerShape(16.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberCard(m: StaffBoardMember) {
    val nav = nav()
    SectionCard {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                StaffAvatar(m.name, m.gender == "FEMALE", 36)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (m.needsAttention) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Warning, contentDescription = "মনোযোগ দরকার", tint = StaffWarning, modifier = Modifier.size(15.dp))
                        }
                    }
                    if (m.hidden) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text("সদস্য আমলনামা গোপন রেখেছেন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                            when (m.todayStatus) {
                                "submitted" -> StaffPill("আজ জমা • ${pct(m.todayPercent)}", MaterialTheme.colorScheme.primary)
                                "draft" -> StaffPill("আজ খসড়া", StaffWarning)
                                else -> StaffPill("আজ এখনও জমা নেই", MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            m.streak?.let { s ->
                                StaffPill("${bn(s.current)} দিন • সেরা ${bn(s.best)}", if (s.current > 0) StaffGold else MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.LocalFireDepartment)
                            }
                            Text("শেষ জমা: ${m.lastSubmitted ?: "কখনো নয়"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (!m.hidden && m.weekPercent != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(pct(m.weekPercent), color = percentColor(m.weekPercent), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("৭ দিনের গড়", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (!m.hidden) {
                Row(Modifier.fillMaxWidth().height(22.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    m.spark.forEach { v ->
                        val mod = Modifier.weight(1f).clip(RoundedCornerShape(2.dp))
                        if (v == null) Box(mod.height(3.dp).background(MaterialTheme.colorScheme.outlineVariant))
                        else Box(mod.fillMaxHeight(maxOf(12.0, v).toFloat() / 100f).background(percentColor(v)))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaffOutlinedAction("রিপোর্ট", Modifier.weight(1f), icon = Icons.Rounded.GridView) { nav.openSite("/dashboard/amalnama/grid?member=${m.id}&days=7") }
                    StaffOutlinedAction("আমলনামা", Modifier.weight(1f)) { nav.openSite("/dashboard/amalnama?member=${m.id}") }
                    StaffOutlinedAction("রিভিউ") { nav.openSite("/dashboard/ustad/reviews?member=${m.id}") }
                }
            }
        }
    }
}
