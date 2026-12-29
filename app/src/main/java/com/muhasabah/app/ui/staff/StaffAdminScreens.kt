package com.muhasabah.app.ui.staff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffAdminOverview
import com.muhasabah.app.data.site.StaffAppearance
import com.muhasabah.app.data.site.parseStaffAdminOverview
import com.muhasabah.app.data.site.parseStaffAdminSettings
import com.muhasabah.app.data.site.parseStaffAppearance
import com.muhasabah.app.data.site.resyncStaffCatalog
import com.muhasabah.app.data.site.saveStaffAppearance
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.HeroCard

// ── /dashboard/admin — সারসংক্ষেপ ─────────────────────────────────────────

@Composable
fun StaffAdminScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-admin") { parseStaffAdminOverview(site.staffPage("/dashboard/admin")) }
    Scaffold(topBar = { AppTopBar(title = "সারসংক্ষেপ", subtitle = "উস্তাদ প্যানেল", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { AdminBody(it) }
        }
    }
}

@Composable
private fun AdminBody(d: StaffAdminOverview) {
    val nav = nav()
    LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroCard(shape = RoundedCornerShape(14.dp), padding = 18.dp) {
                Text("প্রতিদিনের আমলনামা", color = palette.onHeroMuted, style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("আজ জমা দিয়েছেন", color = palette.onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (d.dateLine.isNotBlank()) Text(d.dateLine, color = palette.onHeroMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${d.submitted}/${d.totalMembers}", color = palette.heroAccent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("সদস্যরা প্রতিদিন আমলনামা জমা দেন — কোনো মেয়াদ সেটআপের দরকার নেই।", color = palette.onHeroMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            val colors = listOf(MaterialTheme.colorScheme.primary, StaffGold, MaterialTheme.colorScheme.primary, StaffInfo)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                d.stats.chunked(2).forEachIndexed { r, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEachIndexed { c, s -> StaffStatTile(s.label, s.value, s.note, colors[(r * 2 + c) % colors.size], Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        d.unsetGenderNote?.let { note ->
            item {
                Surface(onClick = { nav.openSite("/dashboard/admin/members") }, color = StaffWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
                    Text("$note →", Modifier.padding(14.dp), color = StaffWarning, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            QuickGrid(
                listOf(
                    QuickAction("নতুন ব্যবহারকারী", Icons.Rounded.PersonAdd) { nav.openSite("/dashboard/admin/members") },
                    QuickAction("সদস্যদের আমলনামা", Icons.Rounded.GridView) { nav.openSite("/dashboard/ustad") },
                    QuickAction("রিভিউ", Icons.Rounded.RateReview) { nav.openSite("/dashboard/ustad/reviews") },
                    QuickAction("আমল আইটেম", Icons.AutoMirrored.Rounded.ListAlt) { nav.openSite("/dashboard/amal-items") },
                    QuickAction("নোটিশ", Icons.Rounded.Campaign) { nav.openSite("/dashboard/ustad/notices") },
                    QuickAction("সাইটের চেহারা", Icons.Rounded.Palette) { nav.openSite("/dashboard/admin/appearance") },
                    QuickAction("সেটিংস", Icons.Rounded.Settings) { nav.openSite("/dashboard/admin/settings") },
                ),
            )
        }
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("নতুন যোগ দেওয়া", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = { nav.openSite("/dashboard/admin/members") }) { Text("সবাই →") }
                    }
                    if (d.newest.isEmpty()) Text("কেউ নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    d.newest.forEach { u ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StaffAvatar(u.name, false, 36)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(u.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(u.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StaffPill(u.role, if (u.role == STAFF_ROLE_LABELS["USTADH"]) StaffGold else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ── /dashboard/admin/settings — সিস্টেম সেটিংস ────────────────────────────

private val SETTINGS = listOf(
    Triple(Icons.Rounded.Place, "সময় অঞ্চল" to "বাংলাদেশ (Asia/Dhaka)", "দিনের শুরু-শেষ, সপ্তাহের দিন (জুমা) এই সময় অনুযায়ী গণনা হয়।"),
    Triple(Icons.Rounded.Group, "নিবন্ধন" to "সবার জন্য খোলা", "নতুন নিবন্ধন সাধারণ সদস্য (MEMBER) হিসেবে শুরু হয়। একমাত্র উস্তাদজি রোল থেকে পূর্ণ নিয়ন্ত্রণ করা যায়।"),
    Triple(Icons.Rounded.Event, "আমলনামা সম্পাদনা" to "আজ ও গত ৭ দিন", "সদস্য আজকের ও গত ৭ দিনের আমলনামা পূরণ বা সংশোধন করতে পারেন। নতুন সদস্যও যোগদানের আগের ৭ দিন পূরণ করতে পারেন।"),
    Triple(Icons.Rounded.Lock, "গোপনীয়তা" to "সদস্য নিয়ন্ত্রিত", "সদস্যের দুটি সুইচ: “সবার কাছে গোপন” (উস্তাদজি ছাড়া কেউ দেখবেন না) ও “উস্তাদজির কাছে গোপন” (উস্তাদজি দেখতে, মন্তব্য বা রিভিউ করতে পারবেন না)।"),
    Triple(Icons.Rounded.Key, "পাসওয়ার্ড" to "প্রোফাইল ও উস্তাদজি রিসেট", "সদস্য নিজে প্রোফাইল থেকে বদলাতে পারেন; উস্তাদজি রিসেট করলে সব ডিভাইস থেকে লগআউট হয়।"),
    Triple(Icons.Rounded.Storage, "ডাটাবেস" to "MongoDB Atlas", "পাসওয়ার্ড, secret ও ডাটাবেস URL কখনো UI-তে দেখানো হয় না।"),
)

@Composable
fun StaffSettingsScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-settings", cacheFirst = false) { parseStaffAdminSettings(site.staffPage("/dashboard/admin/settings")) }
    val runner = rememberStaffRunner(loader.refresh)
    var confirm by remember { mutableStateOf(false) }
    Scaffold(topBar = { AppTopBar(title = "সিস্টেম সেটিংস", subtitle = "সিস্টেমের বর্তমান নীতি ও রক্ষণাবেক্ষণ", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { s ->
                LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    IconBox(Icons.AutoMirrored.Rounded.ListAlt)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("মূল আমল তালিকা", fontWeight = FontWeight.Bold)
                                        Text(
                                            s.catalogNote.ifBlank { "ভাইদের জন্য তাকবীরে উলা, বোনদের জন্য আউয়াল ওয়াক্ত এবং শুক্রবারের জুমার আমলসহ ডিফল্ট তালিকা।" },
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                OutlinedButton(onClick = { confirm = true }, enabled = !runner.busy, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (runner.busy) "সিঙ্ক হচ্ছে…" else "মূল আমল তালিকা সিঙ্ক করুন")
                                }
                            }
                        }
                    }
                    items(SETTINGS) { (icon, tv, note) ->
                        SectionCard {
                            Row(verticalAlignment = Alignment.Top) {
                                IconBox(icon)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(tv.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(tv.second, fontWeight = FontWeight.Bold)
                                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        StaffConfirm(
            "মূল আমল তালিকা সিঙ্ক",
            "মূল আমল তালিকা (ভাই/বোন/জুমা) পুনরায় প্রয়োগ করবেন? মূল আমলগুলোর নাম, পয়েন্ট ও ক্রম ডিফল্টে ফিরবে; উস্তাদদের যোগ করা আমল অপরিবর্তিত থাকবে।",
            "সিঙ্ক করুন",
            onConfirm = { runner.run(null, "সিঙ্ক করা যায়নি।") { site.resyncStaffCatalog() } },
            onDismiss = { confirm = false },
            danger = false,
        )
    }
}

@Composable
private fun IconBox(icon: ImageVector) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
    }
}

// ── /dashboard/admin/appearance — সাইটের চেহারা ───────────────────────────

// The same theme set members pick for themselves (Settings → আমার থিম); the published one is everyone's default.
private val SITE_THEMES get() = com.muhasabah.app.data.site.ME_THEMES

private val BACKGROUNDS = listOf(
    Triple("soft", "নরম আভা", "থিমের রঙের নরম আলো ধীরে ভেসে বেড়ায়"),
    Triple("aurora", "রঙের ঢেউ", "থিমের দুই-তিনটি রঙ মিশে ধীরে বদলায়"),
    Triple("stars", "তারা", "নরম আভার সাথে মিটমিট করা কয়েকটি তারা"),
    Triple("particles", "আলোর কণা", "কয়েকটি ভাসমান আলো, মাউসের দিকে আসে"),
    Triple("none", "স্থির গ্রেডিয়েন্ট", "কোনো নড়াচড়া নেই"),
)

@Composable
fun StaffAppearanceScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-appearance") { parseStaffAppearance(site.staffPage("/dashboard/admin/appearance")) }
    Scaffold(topBar = { AppTopBar(title = "সাইটের চেহারা", subtitle = "সবার জন্য ডিফল্ট থিম ও ব্যাকগ্রাউন্ড", onBack = nav::back) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { saved -> androidx.compose.runtime.key(saved) { AppearanceBody(saved, loader.refresh) } }
        }
    }
}

@Composable
private fun AppearanceBody(saved: StaffAppearance, onSaved: () -> Unit) {
    val site = app().site
    val runner = rememberStaffRunner(onSaved)
    val context = androidx.compose.ui.platform.LocalContext.current
    var theme by remember { mutableStateOf(saved.theme) }
    var scene by remember { mutableStateOf(saved.background) }
    val dirty = theme != saved.theme || scene != saved.background
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(
                    "এখানে সেই থিমগুলোই আছে, যা সবাই নিজের জন্য বাছতে পারে। প্রকাশ করলে যারা নিজে থিম বাছেননি (সেটিংসে \"ডিফল্ট\"), তারা সবাই এটাই দেখবে। যারা নিজের থিম বেছেছেন, তাদের চেহারা বদলাবে না।",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Same picker as Settings → আমার থিম (same themes, same tiles), only here it sets everyone's default.
            item {
                com.muhasabah.app.ui.me.MeCard("সবার ডিফল্ট থিম", androidx.compose.material.icons.Icons.Rounded.Palette, "যে থিম বাছবেন, নিজে থিম না বাছা সবাই সেটাই দেখবে।") {
                    val pick: (com.muhasabah.app.data.site.MeTheme) -> Unit = { theme = it.id }
                    com.muhasabah.app.ui.me.ThemeGroup("প্রস্তাবিত", "সবচেয়ে সুন্দর ছয়টি", com.muhasabah.app.data.site.ME_RECOMMENDED_THEMES.mapNotNull { (id, why) -> SITE_THEMES.firstOrNull { it.id == id }?.let { it to why } }, theme, pick)
                    com.muhasabah.app.data.site.ME_THEME_GROUPS.forEach { (group, title, note) ->
                        com.muhasabah.app.ui.me.ThemeGroup(title, note, SITE_THEMES.filter { it.group == group }.map { it to null }, theme, pick)
                    }
                }
            }
            item { SectionTitle("পেজের ব্যাকগ্রাউন্ড", "সব পেজের পেছনে থিমের রঙে দেখাবে।") }
            items(BACKGROUNDS.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (id, name, note) ->
                        Choice(scene == id, Modifier.weight(1f), { scene = id }) {
                            Text(name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "নির্বাচিত: ${SITE_THEMES.firstOrNull { it.id == theme }?.name ?: theme} • ${BACKGROUNDS.firstOrNull { it.first == scene }?.second ?: scene}",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 2,
                    )
                    if (dirty) StaffPill("প্রকাশ হয়নি", StaffWarning)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { theme = saved.theme; scene = saved.background }, enabled = dirty && !runner.busy, modifier = Modifier.weight(1f)) { Text("বাতিল") }
                    Button(
                        onClick = {
                            runner.run("প্রকাশ হয়েছে — এখন থেকে সবাই এই চেহারা দেখবে।", "সংরক্ষণ করা যায়নি। এই থিমটি ওয়েবসাইট এখনো চেনে না — ওয়েবসাইট আপডেট হলে কাজ করবে।") {
                                site.saveStaffAppearance(theme, scene)
                                com.muhasabah.app.data.site.MeSettings.setSiteThemeId(context, theme)
                            }
                        },
                        enabled = dirty && !runner.busy,
                        modifier = Modifier.weight(1.6f),
                    ) { Text(if (runner.busy) "প্রকাশ হচ্ছে…" else "সবার জন্য প্রকাশ করুন") }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, note: String) {
    Column(Modifier.padding(top = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Choice(selected: Boolean, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) { Column(Modifier.padding(10.dp)) { content() } }
}

@Composable
private fun ThemeCard(th: com.muhasabah.app.data.site.MeTheme, selected: Boolean, why: String?, modifier: Modifier, onClick: () -> Unit) {
    Choice(selected, modifier, onClick) {
        val (bg, card, primary, accent) = listOf(th.bg, th.card, th.primary, th.accent).map { Color(it) }
        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(10.dp)).background(bg)) {
            Box(Modifier.padding(6.dp).fillMaxWidth().height(16.dp).clip(RoundedCornerShape(5.dp)).background(card)) {
                Box(Modifier.padding(start = 6.dp, top = 5.dp).width(28.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(primary))
            }
            Row(Modifier.align(Alignment.BottomStart).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.width(34.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(accent))
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(7.dp)).background(primary))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(th.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }
        if (why != null) Text(why, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
