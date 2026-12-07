package com.muhasabah.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffBoardMember
import com.muhasabah.app.data.site.StaffUstadDashboard
import com.muhasabah.app.data.site.parseStaffUstadDashboard
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.HeroCard
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.staff.StaffSearchField
import com.muhasabah.app.ui.theme.palette

const val MEMBERS_PATH = "/dashboard/members"

/** Result of `/dashboard/members`; `supported = false` until the website update is deployed. */
private class MembersPage(val supported: Boolean, val board: StaffUstadDashboard, val leaders: List<LeaderMember> = emptyList())

private enum class Show { ALL, PENDING, DONE }

/**
 * সদস্যরা tab for every member: everyone's today status and khata (read-only), from the website's
 * "সবার আমলনামা" page. Members who hid their amalnama show as গোপন.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("members-all") {
        try {
            val flight = site.page(MEMBERS_PATH)
            MembersPage(flight.firstProps("MemberBoard") != null, parseStaffUstadDashboard(flight))
        } catch (e: com.muhasabah.app.data.ApiException) {
            // 404 / redirect: the website does not have the page yet.
            if (e.offline || e.code !in 300..499) throw e
            MembersPage(false, StaffUstadDashboard("", "", emptyList(), emptyList()), loadLeaders(site))
        }
    }
    var picked by remember { mutableStateOf<StaffBoardMember?>(null) }
    var leader by remember { mutableStateOf<LeaderMember?>(null) }
    Scaffold(topBar = { AppTopBar("সবার আমলনামা", subtitle = if (loader.value?.supported == false) "শেষ ৩০ দিনের স্কোর ও ধারাবাহিকতা" else "কে আজ জমা দিয়েছেন — নাম চাপলে খাতা") }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { page ->
                if (!page.supported) LeadersBody(page.leaders) { leader = it }
                else MembersBody(page.board.members) { picked = it }
            }
        }
    }
    leader?.let { m ->
        ModalBottomSheet(onDismissRequest = { leader = null }) {
            LeaderSheet(m) { href -> leader = null; nav.openSite(href) }
        }
    }
    picked?.let { m ->
        ModalBottomSheet(onDismissRequest = { picked = null }) {
            MemberActions(m, full = false, reviewer = false) { href -> picked = null; nav.openSite(href) }
        }
    }
}

@Composable
private fun MembersBody(members: List<StaffBoardMember>, onPick: (StaffBoardMember) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(Show.ALL) }
    val visible = members.filter { !it.hidden }
    val done = visible.count { it.todayStatus == "submitted" }
    val list = members
        .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
        .filter {
            when (show) {
                Show.ALL -> true
                Show.PENDING -> !it.hidden && it.todayStatus != "submitted"
                Show.DONE -> it.todayStatus == "submitted"
            }
        }
        .sortedWith(compareBy<StaffBoardMember> { it.hidden }.thenBy { it.todayStatus != "submitted" }.thenBy { it.name })

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroCard(shape = RoundedCornerShape(14.dp), padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("আজকের জমা", color = palette.onHeroMuted, style = MaterialTheme.typography.labelMedium)
                        Text("সদস্যদের আমলনামা", color = palette.onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Text("${bn(done)}/${bn(visible.size)}", color = palette.heroAccent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { if (visible.isEmpty()) 0f else done.toFloat() / visible.size },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = palette.heroAccent,
                    trackColor = palette.onHero.copy(alpha = 0.15f),
                    drawStopIndicator = {},
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StaffSearchField(query, "সদস্যের নাম খুঁজুন", { query = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Show.ALL to "সবাই", Show.PENDING to "আজ বাকি", Show.DONE to "জমা দিয়েছেন").forEach { (k, label) ->
                        FilterChip(selected = show == k, onClick = { show = k }, label = { Text(label) })
                    }
                }
            }
        }
        item {
            SectionCard {
                Column {
                    if (list.isEmpty()) Text("এই তালিকায় কেউ নেই।", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
                    list.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        MemberRow(m) { if (!m.hidden) onPick(m) }
                    }
                }
            }
        }
    }
}

@Suppress("unused")
@Composable
private fun UpdateNeeded(onLeaderboard: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("শিগগিরই আসছে", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(
                "সবার আমলনামা দেখার সুবিধা ওয়েবসাইটের আপডেট লাগানোর পর চালু হবে। ততক্ষণ লিডারবোর্ডে সবার অবস্থান দেখুন।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onLeaderboard) { Text("লিডারবোর্ড দেখুন") }
    }
}
