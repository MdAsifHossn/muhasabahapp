package com.muhasabah.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.SessionUser
import com.muhasabah.app.data.site.DashboardHome
import com.muhasabah.app.data.site.StaffBoardMember
import com.muhasabah.app.data.site.parseDashboardHome
import com.muhasabah.app.data.site.parseStaffUstadDashboard
import com.muhasabah.app.ui.common.AppCard
import com.muhasabah.app.ui.common.HeroButton
import com.muhasabah.app.ui.common.HeroCard
import com.muhasabah.app.ui.common.HeroGlass
import com.muhasabah.app.ui.common.IconBadge
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.QuickTile
import com.muhasabah.app.ui.common.SectionTitle
import com.muhasabah.app.ui.common.StatPill
import com.muhasabah.app.ui.common.TileGrid
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.bounceClick
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.heroBrush
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.theme.tuned

/** Amalnama tab when logged in: today's form first, the khata one tap away, everything else in a menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardHomeScreen(user: SessionUser, onLogout: () -> Unit) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader(user.id) { parseDashboardHome(site.page("/dashboard")) }
    val staff = user.role == "USTADH"
    var menuOpen by remember { mutableStateOf(false) }
    var accountOpen by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(loader.value) {
        loader.value?.let { com.muhasabah.app.data.AppRole.set(ctx, ustadh = staff || it.isStaff, admin = it.isAmalAdmin) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HubTopBar(user, onBell = { nav.open("notifications") }, onMenu = { menuOpen = true }, onProfile = { accountOpen = true }, onMessages = { nav.open("social/messages") })
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { home ->
                val isStaff = staff || home.isStaff
                val isAdmin = !isStaff && home.isAmalAdmin
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item { Appear(0) { TodayHero(home, nav::open, nav::openSite) } }
                    if (home.stats.isNotEmpty()) item { Appear(1) { StatRow(home) } }
                    if (isStaff || isAdmin) item { Appear(2) { StaffTodayCard(full = true) } }
                    item { Appear(3) { SectionTitle("দ্রুত যান", action = "সব বিভাগ", onAction = { menuOpen = true }) } }
                    item { Appear(3) { Shortcuts(isStaff, isAdmin) { nav.openSite(it) } } }
                    item { Appear(4) { NoticeSection(home) { nav.openSite("/dashboard/notices") } } }
                    if (!isStaff) item { Appear(5) { ReviewSection(home) { nav.openSite("/dashboard/reviews") } } }
                }
            }
        }
    }

    if (accountOpen) {
        com.muhasabah.app.ui.common.AccountMenuSheet(
            user,
            staff = staff || loader.value?.isStaff == true,
            admin = loader.value?.isAmalAdmin == true,
            onDismiss = { accountOpen = false },
            onOpen = { path -> accountOpen = false; if (path != "/dashboard") nav.openSite(path) },
            onLogout = { accountOpen = false; onLogout() },
        )
    }
    if (menuOpen) {
        ModalBottomSheet(onDismissRequest = { menuOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            MenuSheet(user.role, onOpen = { menuOpen = false; nav.openSite(it) }, onLogout = { menuOpen = false; onLogout() })
        }
    }
}

/** Items slide up and fade in one after another on first show. */
@Composable
private fun Appear(index: Int, content: @Composable () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(350, delayMillis = index * 60)) + slideInVertically(tween(420, delayMillis = index * 60)) { it / 5 },
    ) { content() }
}

@Composable
private fun HubTopBar(user: SessionUser, onBell: () -> Unit, onMenu: () -> Unit, onProfile: () -> Unit, onMessages: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(heroBrush).bounceClick(onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) {
            Text(user.name.trim().take(1).ifBlank { "?" }, color = palette.onHero, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("আমলনামা", style = MaterialTheme.typography.titleLarge)
            Text(user.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        com.muhasabah.app.ui.common.MessagesButton(onMessages)
        Spacer(Modifier.width(8.dp))
        com.muhasabah.app.ui.common.BellButton(onBell)
        Spacer(Modifier.width(8.dp))
        BarIcon(Icons.Rounded.Apps, "সব বিভাগ", onMenu)
    }
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    AppCard(Modifier.size(44.dp), onClick = onClick, shape = CircleShape, padding = 0.dp, elevation = 4.dp) {
        Icon(icon, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(22.dp))
    }
}

@Composable
private fun TodayHero(home: DashboardHome, open: (String) -> Unit, openSite: (String) -> Unit) {
    val p = palette
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(if (home.todaySubmitted) p.success else p.heroCta),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (home.todaySubmitted) Icons.Rounded.CheckCircle else Icons.Rounded.TaskAlt, contentDescription = null, tint = if (home.todaySubmitted) Color.White else p.onHeroCta, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(home.todayTitle, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(home.todayNote.ifBlank { "প্রতিদিনের আমলনামা" }, color = p.onHeroMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(16.dp))
        HeroButton(
            when {
                home.todaySubmitted -> "আজকের আমলনামা দেখুন"
                home.todayStarted -> "খসড়া শেষ করুন"
                else -> "আজকের আমলনামা পূরণ করুন"
            },
            Icons.Rounded.EditNote,
            Modifier.fillMaxWidth(),
        ) { open("amalnama/today") }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroMini("গতকাল", Icons.Rounded.Today, Modifier.weight(1f)) { open("amalnama/yesterday") }
            HeroMini("আমলের খাতা", Icons.Rounded.GridView, Modifier.weight(1f)) { openSite("/dashboard/amalnama/grid") }
            HeroMini("ইতিহাস", Icons.Rounded.History, Modifier.weight(1f)) { openSite("/dashboard/amalnama/history") }
        }
        val streak = streakSummary(home.streakLines)
        if (streak != null) {
            Spacer(Modifier.height(12.dp))
            HeroGlass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = p.heroAccent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(streak, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun HeroMini(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    HeroGlass(modifier.bounceClick(onClick = onClick), shape = RoundedCornerShape(10.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = p.heroAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/** "পাঁচ ওয়াক্তে তাকবীরে উলা টানা ৩ দিন · সর্বোচ্চ ৯ · আজ ০/৫" from the streak card's text pieces. */
private fun streakSummary(lines: List<String>): String? {
    if (lines.isEmpty()) return null
    val text = lines.joinToString(" ").replace(" / ", "/").replace(Regex("\\s+"), " ").trim()
    val head = text.substringBefore("সর্বোচ্চ").trim()
    val best = Regex("সর্বোচ্চ ([০-৯0-9]+)").find(text)?.groupValues?.get(1)
    val todayPart = Regex("আজ ([০-৯0-9]+/[০-৯0-9]+)").find(text)?.groupValues?.get(1)
    return listOfNotNull(head.ifBlank { null }, best?.let { "সর্বোচ্চ $it" }, todayPart?.let { "আজ $it ওয়াক্ত" }).joinToString(" · ")
}

private val SHORT_LABELS = mapOf("টানা জমা" to "টানা জমা", "গড় সম্পন্নতা" to "গড়", "জমা দেওয়া দিন" to "জমা দিন", "সম্পন্ন আমল" to "সম্পন্ন")

/** "টানা ৪ দিন" from the takbir-e-ula streak card, as a stat. */
private fun takbirStreak(lines: List<String>): String? {
    val text = lines.joinToString(" ").replace(Regex("\\s+"), " ")
    return Regex("টানা ([০-৯0-9]+) দিন").find(text)?.groupValues?.get(1)?.let { "$it দিন" }
}

@Composable
private fun StatRow(home: DashboardHome) {
    val p = palette
    val accents = listOf(p.orange.tuned(), MaterialTheme.colorScheme.primary, p.info.tuned(), p.success.tuned())
    val pills = buildList {
        home.stats.take(4).forEachIndexed { i, s -> add(Triple(s.value, SHORT_LABELS[s.label] ?: s.label, accents[i % accents.size])) }
        takbirStreak(home.streakLines)?.let { add(1.coerceAtMost(size), Triple(it, "টানা তাকবীর", p.violet.tuned())) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pills.forEach { (value, label, accent) -> StatPill(value, label, Modifier.weight(1f), accent) }
    }
}

private data class Shortcut(val label: String, val href: String, val icon: ImageVector, val tint: @Composable () -> Color)

@Composable
private fun Shortcuts(staff: Boolean, admin: Boolean, open: (String) -> Unit) {
    val p = palette
    val items = if (staff) listOf(
        Shortcut("সদস্যরা", "/dashboard/ustad", Icons.Rounded.SupervisorAccount) { MaterialTheme.colorScheme.primary },
        Shortcut("বার্তা", "/dashboard/messages", Icons.Rounded.Forum) { p.info.tuned() },
        Shortcut("রিভিউ", "/dashboard/ustad/reviews", Icons.Rounded.RateReview) { p.violet.tuned() },
        Shortcut("নোটিশ", "/dashboard/ustad/notices", Icons.Rounded.Campaign) { p.warning.tuned() },
        Shortcut("উন্নতি", "/dashboard/progress", Icons.Rounded.BarChart) { p.success.tuned() },
        Shortcut("লিডারবোর্ড", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents) { p.orange.tuned() },
        Shortcut("আমল তালিকা", "/dashboard/amal-items", Icons.Rounded.TaskAlt) { p.female.tuned() },
        Shortcut("সারসংক্ষেপ", "/dashboard/admin", Icons.Rounded.DateRange) { p.neutral.tuned() },
    ) else if (admin) listOf(
        Shortcut("সদস্যরা", "/dashboard/ustad", Icons.Rounded.SupervisorAccount) { MaterialTheme.colorScheme.primary },
        Shortcut("রিভিউ", "/dashboard/ustad/reviews", Icons.Rounded.RateReview) { p.violet.tuned() },
        Shortcut("সবার খাতা", "/dashboard/amalnama/grid?days=7", Icons.Rounded.DateRange) { p.neutral.tuned() },
        Shortcut("উন্নতি", "/dashboard/progress", Icons.Rounded.BarChart) { p.success.tuned() },
        Shortcut("লিডারবোর্ড", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents) { p.orange.tuned() },
        Shortcut("বার্তা", "/dashboard/messages", Icons.AutoMirrored.Rounded.Message) { p.info.tuned() },
        Shortcut("গ্রুপ", "/dashboard/groups", Icons.Rounded.Forum) { p.female.tuned() },
    ) else listOf(
        Shortcut("উন্নতি", "/dashboard/progress", Icons.Rounded.BarChart) { p.success.tuned() },
        Shortcut("লিডারবোর্ড", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents) { p.orange.tuned() },
        Shortcut("বার্তা", "/dashboard/messages", Icons.AutoMirrored.Rounded.Message) { p.info.tuned() },
        Shortcut("গ্রুপ", "/dashboard/groups", Icons.Rounded.Forum) { p.violet.tuned() },
    )
    TileGrid(items, columns = 4) { s, m -> QuickTile(s.label, s.icon, s.tint(), m) { open(s.href) } }
}

// ── Ustad: who submitted today, one tap to a member's amalnama / khata ──

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffTodayCard(full: Boolean) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("ustad-board") { parseStaffUstadDashboard(site.page("/dashboard/ustad")) }
    var picked by remember { mutableStateOf<StaffBoardMember?>(null) }
    var searching by remember { mutableStateOf(false) }
    val p = palette

    AppCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.SupervisorAccount, MaterialTheme.colorScheme.primary, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("সদস্যদের আজকের আমলনামা", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("নাম চাপুন — আমলনামা বা খাতা দেখুন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AppCard(Modifier.size(40.dp), onClick = { searching = true }, shape = CircleShape, padding = 0.dp, elevation = 3.dp) {
                    Icon(Icons.Rounded.Search, contentDescription = "সদস্য খুঁজুন", modifier = Modifier.align(Alignment.Center).size(20.dp))
                }
            }
            val board = loader.value
            if (board == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                return@Column
            }
            val visible = board.members.filter { !it.hidden }
            val done = visible.filter { it.todayStatus == "submitted" }
            val share = if (visible.isEmpty()) 0f else done.size.toFloat() / visible.size
            val animated by animateFloatAsState(share, tween(900), label = "share")
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${bn(done.size)}/${bn(visible.size)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("জন আজ জমা দিয়েছেন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            LinearProgressIndicator(
                progress = { animated },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = p.success.tuned(),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                drawStopIndicator = {},
            )
            // Pending first: those are the ones the ustad usually wants to check.
            val ordered = board.members.sortedWith(compareBy<StaffBoardMember> { it.todayStatus == "submitted" }.thenBy { it.name })
            ordered.take(6).forEach { m -> MemberRow(m) { picked = m } }
            if (board.members.size > 6) {
                Text(
                    "সব ${bn(board.members.size)} জন সদস্য দেখুন",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).bounceClick { searching = true }.padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }

    if (searching) {
        ModalBottomSheet(onDismissRequest = { searching = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            MemberSearch(loader.value?.members.orEmpty()) { searching = false; picked = it }
        }
    }
    picked?.let { m ->
        ModalBottomSheet(onDismissRequest = { picked = null }) {
            MemberActions(m, full) { href -> picked = null; nav.openSite(href) }
        }
    }
}

@Composable
internal fun MemberRow(m: StaffBoardMember, onClick: () -> Unit) {
    val p = palette
    val (label, color) = when {
        m.hidden -> "গোপন" to p.neutral
        m.todayStatus == "submitted" -> (m.todayPercent?.let { "${bn(Math.round(it))}%" } ?: "জমা") to p.success
        m.todayStatus == "draft" -> "খসড়া" to p.warning
        else -> "বাকি" to p.danger
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).bounceClick(pressedScale = 0.98f, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background((if (m.gender == "FEMALE") p.female else MaterialTheme.colorScheme.primary).tuned().copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(m.name.trim().take(1), fontWeight = FontWeight.Bold, color = (if (m.gender == "FEMALE") p.female else MaterialTheme.colorScheme.primary).tuned())
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!m.hidden && m.spark.isNotEmpty()) {
                // Last 7 days, oldest first: filled = submitted (colour by %), hollow ring = missed.
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    m.spark.forEach { v ->
                        val dot = Modifier.size(9.dp).clip(CircleShape)
                        if (v == null) Box(dot.border(1.5.dp, p.danger.tuned().copy(alpha = 0.55f), CircleShape))
                        else Box(dot.background((if (v >= 75) p.success else if (v >= 40) p.warning else p.danger).tuned()))
                    }
                    val missed = m.spark.count { it == null }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (missed == 0) "৭/৭" else "${bn(m.spark.size - missed)}/${bn(m.spark.size)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    m.streak?.current?.takeIf { it > 0 }?.let {
                        Text(" · টানা ${bn(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else m.streak?.current?.takeIf { it > 0 }?.let {
                Text("টানা ${bn(it)} দিন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val c = color.tuned()
        Text(
            label,
            color = c,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MemberSearch(members: List<StaffBoardMember>, onPick: (StaffBoardMember) -> Unit) {
    var query by remember { mutableStateOf("") }
    val list = members.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }.sortedBy { it.name }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        Text("সদস্য খুঁজুন", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("নাম লিখুন…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.heightIn(max = 520.dp)) {
            items(list, key = { it.id }) { m -> MemberRow(m) { onPick(m) } }
            if (list.isEmpty()) item {
                Text("কোনো সদস্য পাওয়া যায়নি", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun MemberActions(m: StaffBoardMember, full: Boolean, reviewer: Boolean = true, open: (String) -> Unit) {
    val p = palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(m.name, style = MaterialTheme.typography.titleLarge)
        Text(
            listOfNotNull(
                m.weekPercent?.let { "৭ দিনের গড় ${bn(Math.round(it))}%" },
                "শেষ জমা: ${m.lastSubmitted ?: "কখনো নয়"}",
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        val actions = listOf(
            Triple("আমলের খাতা (৭ দিন)", "/dashboard/amalnama/grid?member=${m.id}&days=7", Icons.Rounded.GridView) to MaterialTheme.colorScheme.primary,
            Triple("আমলের খাতা (৩০ দিন)", "/dashboard/amalnama/grid?member=${m.id}&days=30", Icons.Rounded.Today) to p.success.tuned(),
            Triple("বার্তা পাঠান", "/dashboard/messages/${m.id}", Icons.Rounded.Forum) to p.violet.tuned(),
            Triple("রিভিউ লিখুন", "/dashboard/ustad/reviews?member=${m.id}", Icons.Rounded.RateReview) to p.orange.tuned(),
        ).filter { reviewer || !(it.first.second.startsWith("/dashboard/ustad/") || it.first.second.startsWith("/dashboard/messages/")) }
        actions.forEach { (a, tint) ->
            AppCard(Modifier.fillMaxWidth(), onClick = { open(a.second) }, padding = 12.dp, elevation = 3.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(a.third, tint, size = 38.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(a.first, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

// ── Notices & review ─────────────────────────────────────────────────────

@Composable
private fun NoticeSection(home: DashboardHome, onAll: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onAll) {
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(Icons.Rounded.Campaign, palette.warning.tuned(), size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("নোটিশ বোর্ড", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    if (home.notices.isEmpty()) "এখনো কোনো নোটিশ নেই।" else home.notices.take(4).joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReviewSection(home: DashboardHome, onAll: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onAll) {
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(Icons.Rounded.RateReview, palette.violet.tuned(), size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("উস্তাদজির সর্বশেষ রিভিউ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    home.review ?: "এখনো কোনো রিভিউ প্রকাশ হয়নি। নিয়মিত আমলনামা জমা দিতে থাকুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (home.review == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                home.reviewer?.let { Text("— $it", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium) }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ── "সব বিভাগ" sheet (replaces the long link list) ───────────────────────

@Composable
private fun MenuSheet(role: String, onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val p = palette
    val tints = listOf(MaterialTheme.colorScheme.primary, p.info.tuned(), p.violet.tuned(), p.success.tuned(), p.orange.tuned(), p.female.tuned(), p.warning.tuned(), p.neutral.tuned())
    LazyColumn(
        Modifier.fillMaxWidth().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("সব বিভাগ", style = MaterialTheme.typography.titleLarge) }
        menuGroups(role).forEach { group ->
            item(key = group.title) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    TileGrid(group.items, columns = 4) { item, m ->
                        val i = group.items.indexOf(item)
                        QuickTile(item.short, item.icon, tints[i % tints.size], m) { onOpen(item.href) }
                    }
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth(), onClick = onLogout, padding = 14.dp, elevation = 2.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.AutoMirrored.Rounded.Logout, MaterialTheme.colorScheme.error, size = 36.dp, iconSize = 19.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("লগআউট", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
