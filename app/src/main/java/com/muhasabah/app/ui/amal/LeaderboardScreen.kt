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
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.muhasabah.app.data.site.amalNumber
import com.muhasabah.app.data.site.parseAmalLeaderboard
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette

/**
 * লিডারবোর্ড: only the five-waqt takbir-e-ula (sisters: awwal waqt) streak, ranked. Tapping a name opens
 * that member's sheet (streaks, khata; message / review for Ustadhji and admins).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AmalLeaderboardScreen(@Suppress("UNUSED_PARAMETER") initialStreak: Boolean) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("leaderboard-streak") { parseAmalLeaderboard(site.page("/dashboard/leaderboard?tab=streak"), true) }
    // Everyone's board (submission streak, last entry) for the sheet; quiet if it fails.
    val board = rememberLoader("leaderboard-board") {
        runCatching { com.muhasabah.app.data.site.parseStaffUstadDashboard(site.page(com.muhasabah.app.ui.dashboard.MEMBERS_PATH)).members }.getOrDefault(emptyList())
    }
    var picked by remember { mutableStateOf<AmalLeader?>(null) }
    Scaffold(topBar = { AppTopBar(title = "লিডারবোর্ড", subtitle = "তাকবীরে উলা — টানা কত দিন", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { data -> BoardContent(data) { picked = it } }
        }
    }
    picked?.let { row ->
        val m = board.value.orEmpty().firstOrNull { it.id == row.userId }
        val info = m?.let { com.muhasabah.app.ui.dashboard.MemberInfo.of(it).copy(takbirCurrent = amalNumber(row.value) ?: it.streak?.current ?: 0) }
            ?: com.muhasabah.app.ui.dashboard.MemberInfo(row.userId, row.name, "OTHER", amalNumber(row.value), amalNumber(row.best), null, null)
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { picked = null }) {
            com.muhasabah.app.ui.dashboard.MemberDetail(info, reviewer = com.muhasabah.app.data.AppRole.reviewer) { href -> picked = null; nav.openSite(href) }
        }
    }
}

@Composable
private fun BoardContent(data: AmalLeaderboard, onPick: (AmalLeader) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { AmalIntro("পাঁচ ওয়াক্তেই তাকবীরে উলা (ভাই) বা আউয়াল ওয়াক্ত (বোন) — টানা কত দিন। প্রতিযোগিতা নয়, পরস্পরকে উৎসাহ দেওয়াই উদ্দেশ্য। নাম চাপলে বিস্তারিত।") }
        if (data.empty != null) {
            item { AmalEmpty(data.empty.first, data.empty.second) }
            return@LazyColumn
        }
        items(data.rows, key = { it.userId }) { row -> LeaderRow(row) { onPick(row) } }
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
private fun LeaderRow(row: AmalLeader, onClick: () -> Unit) {
    val accent = palette.orange
    com.muhasabah.app.ui.common.AppCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 14.dp, elevation = if (row.rank <= 3) 6.dp else 3.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val medal = medals().getOrNull(row.rank - 1)
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(medal?.first ?: MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (row.rank == 1) Icon(Icons.Rounded.WorkspacePremium, contentDescription = "১", tint = medal!!.second, modifier = Modifier.size(22.dp))
                else Text(bn(row.rank), fontWeight = FontWeight.Bold, color = medal?.second ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (row.isSelf) {
                        Spacer(Modifier.width(6.dp))
                        AmalBadge("আপনি", MaterialTheme.colorScheme.primary)
                    }
                }
                Text(
                    listOfNotNull(rankWord(row.rank), row.best?.let { "সর্বোচ্চ $it দিন" }).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(row.value, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                Text(" দিন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun rankWord(rank: Int): String? = listOf("প্রথম", "দ্বিতীয়", "তৃতীয়", "চতুর্থ", "পঞ্চম", "ষষ্ঠ", "সপ্তম", "অষ্টম", "নবম", "দশম").getOrNull(rank - 1)
