package com.muhasabah.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.SessionUser
import com.muhasabah.app.data.site.DashboardHome
import com.muhasabah.app.data.site.parseDashboardHome
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader

/** Amalnama tab when logged in: the website's /dashboard, as a native screen. */
@Composable
fun DashboardHomeScreen(user: SessionUser, onLogout: () -> Unit) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader(user.id) { parseDashboardHome(site.page("/dashboard")) }
    val staff = user.role == "USTADH"

    Scaffold(
        topBar = {
            AppTopBar(
                title = "আমলনামা",
                subtitle = user.name.takeIf { it.isNotBlank() },
                actions = {
                    IconButton(onClick = { nav.open("notifications") }) { Icon(Icons.Rounded.Notifications, contentDescription = "নোটিফিকেশন") }
                    IconButton(onClick = { nav.open("me/profile") }) { Icon(Icons.Rounded.Person, contentDescription = "প্রোফাইল") }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { home ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { TodayHero(user, home) { nav.open("amalnama/today") } }
                    if (home.stats.isNotEmpty()) item { StatGrid(home) }
                    if (staff || home.isStaff) item {
                        LinkCard("উস্তাদ প্যানেল", "সদস্যদের আজকের অবস্থা, মন্তব্য, রিভিউ ও নোটিশ", Icons.Rounded.SupervisorAccount, highlight = true) { nav.openSite("/dashboard/ustad") }
                    }
                    item { NoticeSection(home) { nav.openSite("/dashboard/notices") } }
                    item { ReviewSection(home) { nav.openSite("/dashboard/reviews") } }
                    item { Text("সব বিভাগ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                    menuGroups(user.role).forEach { group ->
                        item(key = "g-" + group.title) { MenuGroupCard(group) { nav.openSite(it) } }
                    }
                    item {
                        Button(
                            onClick = onLogout,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("লগআউট")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHero(user: SessionUser, home: DashboardHome, onOpen: () -> Unit) {
    val gradient = Brush.linearGradient(listOf(Color(0xFF0F5257), Color(0xFF1B7A80)))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(gradient).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("আসসালামু আলাইকুম, ${user.name}", color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Surface(color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (home.todaySubmitted) Color(0xFF5EEAD4) else Color(0xFFEBE6DA)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (home.todaySubmitted) Icons.Rounded.CheckCircle else Icons.Rounded.TaskAlt, contentDescription = null, tint = Color(0xFF0B3B40))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(home.todayTitle, color = Color.White, fontWeight = FontWeight.Bold)
                        if (home.todayNote.isNotBlank()) Text(home.todayNote, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Button(
                    onClick = onOpen,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (home.todaySubmitted) Color.White.copy(alpha = 0.2f) else Color(0xFFD9B45A),
                        contentColor = if (home.todaySubmitted) Color.White else Color(0xFF1F1A0E),
                    ),
                ) {
                    Text(if (home.todaySubmitted) "দেখুন / সংশোধন" else "আমলনামা পূরণ করুন")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (home.streakLines.isNotEmpty()) {
            Surface(color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(18.dp)) {
                Text(
                    streakText(home.streakLines),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                )
            }
        }
    }
}

/** The streak card's text pieces joined back into readable lines. */
private fun streakText(lines: List<String>): String {
    val joined = lines.joinToString(" ")
        .replace(" / ", "/")
        .replace("সর্বোচ্চ", "\nসর্বোচ্চ")
        .replace("আজ থেকে", "\nআজ থেকে")
        .replace(Regex(" আজ (?=[০-৯])"), "\nআজ ")
    return joined.trim()
}

@Composable
private fun StatGrid(home: DashboardHome) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        home.stats.chunked(2).forEach { row ->
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { s ->
                    SectionCard(Modifier.weight(1f).fillMaxHeight()) {
                        Column {
                            Text(s.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(s.value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            s.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NoticeSection(home: DashboardHome, onAll: () -> Unit) {
    SectionCard(onClick = onAll) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = Color(0xFFB7791F))
                Spacer(Modifier.width(8.dp))
                Text("নোটিশ বোর্ড", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("সব দেখুন", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
            if (home.notices.isEmpty()) {
                Text("এখনো কোনো নোটিশ নেই।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(home.notices.take(6).joinToString("\n"), style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ReviewSection(home: DashboardHome, onAll: () -> Unit) {
    SectionCard(onClick = onAll) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RateReview, contentDescription = null, tint = Color(0xFFB4482F))
                Spacer(Modifier.width(8.dp))
                Text("সর্বশেষ উস্তাদের রিভিউ", style = MaterialTheme.typography.titleSmall)
            }
            Text(
                home.review ?: "এখনো কোনো রিভিউ প্রকাশ হয়নি। নিয়মিত আমলনামা জমা দিতে থাকুন।",
                style = MaterialTheme.typography.bodyMedium,
                color = if (home.review == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
            home.reviewer?.let { Text("— $it", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
fun LinkCard(title: String, note: String, icon: androidx.compose.ui.graphics.vector.ImageVector, highlight: Boolean = false, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (highlight) Color(0xFFD9B45A) else MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = if (highlight) Color.White else MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MenuGroupCard(group: MenuGroup, onOpen: (String) -> Unit) {
    SectionCard {
        Column {
            Text(group.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 4.dp))
            group.items.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .then(Modifier)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.TextButton(onClick = { onOpen(item.href) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(item.label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

