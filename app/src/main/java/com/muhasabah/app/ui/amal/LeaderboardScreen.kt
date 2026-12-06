package com.muhasabah.app.ui.amal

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.AmalLeader
import com.muhasabah.app.data.site.AmalLeaderboard
import com.muhasabah.app.data.site.parseAmalLeaderboard
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette

/** সবার অবস্থান — the website's /dashboard/leaderboard (overall score / prayer streak tabs). */
@Composable
fun AmalLeaderboardScreen(initialStreak: Boolean) {
    val site = app().site
    val nav = nav()
    var streak by rememberSaveable { mutableStateOf(initialStreak) }
    val loader = rememberLoader(streak) {
        parseAmalLeaderboard(site.page(if (streak) "/dashboard/leaderboard?tab=streak" else "/dashboard/leaderboard"), streak)
    }
    Scaffold(topBar = { AppTopBar(title = "লিডারবোর্ড", subtitle = if (streak) "সেরা আমল" else "শেষ ৩০ দিন", onBack = nav::back) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SecondaryTabRow(selectedTabIndex = if (streak) 1 else 0) {
                Tab(selected = !streak, onClick = { streak = false }, icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }, text = { Text("সামগ্রিক স্কোর") })
                Tab(selected = streak, onClick = { streak = true }, icon = { Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AmalGold) }, text = { Text("তাকবীরে উলা ধারাবাহিকতা", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
            PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.fillMaxSize()) {
                LoadContent(loader) { data -> BoardContent(data) }
            }
        }
    }
}

@Composable
private fun BoardContent(data: AmalLeaderboard) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { AmalIntro("প্রতিযোগিতা নয়, পরস্পরকে উৎসাহ দেওয়াই উদ্দেশ্য — কারো আমলের বিস্তারিত এখানে দেখানো হয় না।") }
        if (data.empty != null) {
            item { AmalEmpty(data.empty.first, data.empty.second) }
            return@LazyColumn
        }
        data.note?.let { item { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        items(data.rows, key = { it.userId }) { row -> LeaderRow(row, data.streakTab) }
    }
}

/** Gold / silver / bronze medal (background to content), from the theme palette. */
@Composable
private fun medals(): List<Pair<Color, Color>> {
    val p = palette
    val on = MaterialTheme.colorScheme.onSurface
    return listOf(p.gold to p.onGold, p.neutral.copy(alpha = 0.35f) to on, p.orange.copy(alpha = 0.35f) to on)
}

@Composable
private fun LeaderRow(row: AmalLeader, streakTab: Boolean) {
    val accent = if (streakTab) AmalGold else MaterialTheme.colorScheme.primary
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val medal = medals().getOrNull(row.rank - 1)
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(medal?.first ?: MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (row.rank == 1) Icon(Icons.Rounded.WorkspacePremium, contentDescription = "১", tint = medal!!.second, modifier = Modifier.size(20.dp))
                else Text(bn(row.rank), fontWeight = FontWeight.Bold, color = medal?.second ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (row.isSelf) {
                        Spacer(Modifier.width(6.dp))
                        AmalBadge("আপনি", accent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AmalProgressBar(row.bar, accent, Modifier.weight(1f), height = 6.dp)
                    if (row.best != null) {
                        Spacer(Modifier.width(8.dp))
                        Text("সর্বোচ্চ ${row.best}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            if (streakTab) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AmalGold, modifier = Modifier.size(18.dp))
                    Text(row.value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(" দিন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text(row.value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
