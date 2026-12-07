package com.muhasabah.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.SiteBridge
import com.muhasabah.app.data.site.parseAmalLeaderboard
import com.muhasabah.app.ui.common.AppCard
import com.muhasabah.app.ui.common.HeroCard
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.bounceClick
import com.muhasabah.app.ui.staff.StaffSearchField
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.theme.tuned
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * সদস্যরা tab before the website's "/dashboard/members" exists: built from the leaderboard, which every
 * member may already read (30-day score + prayer streak; hidden amalnamas never appear).
 */
internal data class LeaderMember(
    val id: String,
    val name: String,
    val rank: Int?,
    val score: String?,
    val bar: Float,
    val streak: String?,
    val best: String?,
    val self: Boolean,
)

internal suspend fun loadLeaders(site: SiteBridge): List<LeaderMember> = coroutineScope {
    val overall = async { parseAmalLeaderboard(site.page("/dashboard/leaderboard"), false).rows }
    val streak = async { runCatching { parseAmalLeaderboard(site.page("/dashboard/leaderboard?tab=streak"), true).rows }.getOrDefault(emptyList()) }
    val o = overall.await()
    val st = streak.await().associateBy { it.userId }
    o.map { r -> LeaderMember(r.userId, r.name, r.rank, r.value, r.bar, st[r.userId]?.value, st[r.userId]?.best, r.isSelf) } +
        st.values.filter { s -> o.none { it.userId == s.userId } }
            .map { s -> LeaderMember(s.userId, s.name, null, null, 0f, s.value, s.best, s.isSelf) }
}

@Composable
internal fun LeadersBody(members: List<LeaderMember>, onPick: (LeaderMember) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val list = members.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroCard(shape = RoundedCornerShape(14.dp), padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("শেষ ৩০ দিন", color = palette.onHeroMuted, style = MaterialTheme.typography.labelMedium)
                        Text("সবার আমলনামা", color = palette.onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("নিয়মিততা ও সম্পন্নতার স্কোর, নামাজের ধারাবাহিকতা", color = palette.onHeroMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(bn(members.size), color = palette.heroAccent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("জন", color = palette.onHeroMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        item { StaffSearchField(query, "সদস্যের নাম খুঁজুন", { query = it }) }
        item {
            SectionCard {
                Column {
                    if (list.isEmpty()) Text("এখনো কেউ নেই।", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
                    list.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        LeaderRow(m) { onPick(m) }
                    }
                }
            }
        }
        item {
            Text(
                "যারা আমলনামা গোপন রেখেছেন, তাঁদের নাম এখানে আসে না।",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun LeaderRow(m: LeaderMember, onClick: () -> Unit) {
    val gold = palette.gold.tuned()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).bounceClick(pressedScale = 0.98f, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text(m.rank?.let { bn(it) } ?: m.name.trim().take(1), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                m.name + if (m.self) " (আপনি)" else "",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { m.bar },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                drawStopIndicator = {},
            )
        }
        Spacer(Modifier.width(10.dp))
        m.streak?.takeIf { it.isNotBlank() && it != "০" }?.let {
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "টানা দিন", tint = gold, modifier = Modifier.size(16.dp))
            Text(it, style = MaterialTheme.typography.labelMedium, color = gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
        }
        Text(m.score ?: "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun LeaderSheet(m: LeaderMember, open: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(m.name, style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetStat("র‍্যাংক", m.rank?.let { bn(it) } ?: "—", Modifier.weight(1f))
            SheetStat("৩০ দিনের স্কোর", m.score ?: "—", Modifier.weight(1f))
            SheetStat("টানা দিন", m.streak?.ifBlank { null } ?: "০", Modifier.weight(1f), note = m.best?.let { "সর্বোচ্চ $it" })
        }
        if (m.self) {
            AppCard(Modifier.fillMaxWidth(), onClick = { open("/dashboard/amalnama/grid?days=30") }, padding = 12.dp, elevation = 3.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("আমার আমলের খাতা", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Text(
                "অন্যের দিনভিত্তিক খাতা ও আজকের জমা দেখা যাবে ওয়েবসাইটে আপডেট লাগানোর পর।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SheetStat(label: String, value: String, modifier: Modifier, note: String? = null) {
    Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
