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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0F5257), Color(0xFF1B7A80)))).padding(18.dp),
            ) {
                Text("প্রতিদিনের আমলনামা", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("আজ জমা দিয়েছেন", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (d.dateLine.isNotBlank()) Text(d.dateLine, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${d.submitted}/${d.totalMembers}", color = Color(0xFFEBE6DA), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("সদস্যরা প্রতিদিন আমলনামা জমা দেন — কোনো মেয়াদ সেটআপের দরকার নেই।", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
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
                Surface(onClick = { nav.openSite("/dashboard/admin/members") }, color = StaffWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(16.dp)) {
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
    Triple(Icons.Rounded.Event, "আমলনামা সম্পাদনা" to "আজ ও গতকাল", "সদস্য আজকের ও গতকালের আমলনামা পূরণ/সংশোধন করতে পারেন। জমা দেওয়ার পরও সংশোধন করা যায়।"),
    Triple(Icons.Rounded.Lock, "গোপনীয়তা" to "সদস্য নিয়ন্ত্রিত", "সদস্য আমলনামা গোপন করলে উস্তাদজি কোনো তথ্য দেখতে, মন্তব্য বা রিভিউ করতে পারবেন না।"),
    Triple(Icons.Rounded.Key, "পাসওয়ার্ড" to "প্রোফাইল ও উস্তাদজি রিসেট", "সদস্য নিজে প্রোফাইল থেকে বদলাতে পারেন; উস্তাদজি রিসেট করলে সব ডিভাইস থেকে লগআউট হয়।"),
    Triple(Icons.Rounded.Storage, "ডাটাবেস" to "MongoDB Atlas", "পাসওয়ার্ড, secret ও ডাটাবেস URL কখনো UI-তে দেখানো হয় না।"),
)

@Composable
fun StaffSettingsScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-settings") { parseStaffAdminSettings(site.staffPage("/dashboard/admin/settings")) }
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
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
    }
}

// ── /dashboard/admin/appearance — সাইটের চেহারা ───────────────────────────

private class SiteTheme(val id: String, val name: String, val group: String, val swatch: List<Long>)

private fun t(id: String, name: String, group: String, bg: Long, card: Long, primary: Long, accent: Long) = SiteTheme(id, name, group, listOf(bg, card, primary, accent))

/** The website's 42 themes (lib/themes.ts) with their swatch colours. */
private val SITE_THEMES = listOf(
    t("mono-dark", "ব্ল্যাক — সম্পূর্ণ কালো", "mono", 0xFF000000, 0xFF050505, 0xFFFFFFFF, 0xFFBDBDBD),
    t("mono-light", "হোয়াইট — সম্পূর্ণ সাদা", "mono", 0xFFFFFFFF, 0xFFFFFFFF, 0xFF0A0A0A, 0xFF4A4A4A),
    t("noor-dark", "নূর (ডিফল্ট)", "dark", 0xFF0A1A1C, 0xFF102427, 0xFF5FC4C0, 0xFFF4F1EA),
    t("midnight-blue", "মধ্যরাতের নীল", "dark", 0xFF0B1020, 0xFF121A30, 0xFF6EA8FF, 0xFFF2C96B),
    t("emerald-night", "পান্না রাত", "dark", 0xFF07130F, 0xFF0D1F19, 0xFF3DDC97, 0xFFE8C468),
    t("royal-purple", "রাজকীয় বেগুনি", "dark", 0xFF120B1F, 0xFF1B1230, 0xFFB794F6, 0xFFF6C177),
    t("crimson-night", "রক্তিম রাত", "dark", 0xFF1A0B0F, 0xFF261319, 0xFFFF6B81, 0xFFF4C06A),
    t("amber-dusk", "সন্ধ্যার অ্যাম্বার", "dark", 0xFF17110A, 0xFF231A10, 0xFFFFB347, 0xFF7FD6C2),
    t("ocean-deep", "গভীর সাগর", "dark", 0xFF061A24, 0xFF0B2735, 0xFF38BDF8, 0xFFFBBF24),
    t("forest-night", "বনের রাত", "dark", 0xFF0A140B, 0xFF111F13, 0xFF7BD88F, 0xFFE6C86E),
    t("rose-noir", "গোলাপি নোয়ার", "dark", 0xFF1A0D17, 0xFF26141F, 0xFFF472B6, 0xFFFCD34D),
    t("slate-steel", "ইস্পাত ধূসর", "dark", 0xFF0F1216, 0xFF171C22, 0xFF8AA4C8, 0xFFE2B55A),
    t("copper-dark", "তামার আভা", "dark", 0xFF160E0A, 0xFF22150F, 0xFFE8946A, 0xFF8BD3C7),
    t("teal-coral", "টিল ও প্রবাল", "dark", 0xFF071A1A, 0xFF0D2A2A, 0xFF2DD4BF, 0xFFFF8F70),
    t("indigo-gold", "ইন্ডিগো ও সোনা", "dark", 0xFF0C0F26, 0xFF141A3A, 0xFF818CF8, 0xFFFBBF24),
    t("mocha", "মোকা", "dark", 0xFF14100D, 0xFF1F1813, 0xFFD4A373, 0xFFA3C9A8),
    t("aurora", "অরোরা", "dark", 0xFF08121C, 0xFF0F1D2B, 0xFF5EEAD4, 0xFFC084FC),
    t("noor-light", "নূর (ডিফল্ট)", "light", 0xFFEEF5F2, 0xFFFFFFFF, 0xFF0F5257, 0xFFA5761A),
    t("ivory-sand", "হাতির দাঁত ও বালি", "light", 0xFFF8F3E8, 0xFFFFFDF8, 0xFF7C4A12, 0xFF1F7A6D),
    t("sky-blue", "আকাশি", "light", 0xFFEEF5FC, 0xFFFFFFFF, 0xFF1D5FB8, 0xFFE0912F),
    t("rose-petal", "গোলাপ পাপড়ি", "light", 0xFFFDF0F3, 0xFFFFFFFF, 0xFFB8324F, 0xFF3A8F7E),
    t("lavender", "ল্যাভেন্ডার", "light", 0xFFF3EFFB, 0xFFFFFFFF, 0xFF6A44C2, 0xFFD89A2B),
    t("mint-fresh", "পুদিনা সতেজ", "light", 0xFFEAF7F0, 0xFFFFFFFF, 0xFF17795A, 0xFFD6862A),
    t("peach", "পীচ", "light", 0xFFFFF1E8, 0xFFFFFFFF, 0xFFC2562A, 0xFF2B7F8F),
    t("lemon-zest", "লেবুর রস", "light", 0xFFFBF9E6, 0xFFFFFEF5, 0xFF6D7A12, 0xFFB5562B),
    t("ocean-mist", "সাগর কুয়াশা", "light", 0xFFEAF3F6, 0xFFFFFFFF, 0xFF0E6B8A, 0xFFC25B3A),
    t("sunrise", "সূর্যোদয়", "light", 0xFFFFF4E0, 0xFFFFFAF0, 0xFFB8560F, 0xFF2A6F97),
    t("lilac-rose", "লিলাক গোলাপ", "light", 0xFFF8EEF7, 0xFFFFFFFF, 0xFF9D2F7F, 0xFF2F8F6F),
    t("pistachio", "পেস্তা", "light", 0xFFF1F6E4, 0xFFFDFFF6, 0xFF4F7A1F, 0xFFB8651F),
    t("denim", "ডেনিম", "light", 0xFFEEF1F7, 0xFFFFFFFF, 0xFF2F4A8A, 0xFFD18B2A),
    t("sand-dune", "বালিয়াড়ি", "light", 0xFFF6EFE4, 0xFFFFFBF3, 0xFF9A6B2F, 0xFF2A7A6A),
    t("cherry-blossom", "চেরি ফুল", "light", 0xFFFDF2F5, 0xFFFFFFFF, 0xFFC23A63, 0xFF5A7FB8),
    t("desert-gold", "মরুর সোনা", "special", 0xFF1A1408, 0xFF271D0C, 0xFFF5C04A, 0xFFE07B5A),
    t("neon-cyber", "নিয়ন সাইবার", "special", 0xFF070712, 0xFF101024, 0xFF00E5FF, 0xFFFF2BD6),
    t("oasis", "মরুদ্যান", "special", 0xFFF2EFE0, 0xFFFFFDF2, 0xFF1B6B4A, 0xFFD4932A),
    t("royal-navy", "রয়্যাল নেভি", "special", 0xFF060D1F, 0xFF0D1830, 0xFFD9B45A, 0xFF4AA3FF),
    t("dusk", "গোধূলি", "special", 0xFF140C1C, 0xFF20132B, 0xFFFF8A5C, 0xFFC77DFF),
    t("ice", "বরফ নীল", "special", 0xFFF0F8FF, 0xFFFFFFFF, 0xFF0B5FA5, 0xFF7B61FF),
    t("moonlight", "চন্দ্রালোক", "special", 0xFF0E1218, 0xFF171D26, 0xFFCBD5E1, 0xFFFCD34D),
    t("ink-paper", "কাঠ ও কালি", "special", 0xFFF4F1EA, 0xFFFFFDF8, 0xFF2B2B2B, 0xFFB3402A),
    t("lava", "লাভা", "special", 0xFF140808, 0xFF211010, 0xFFFF5A36, 0xFFFFC247),
    t("spring", "বসন্ত", "special", 0xFFF1FAF0, 0xFFFFFFFF, 0xFF2E8B3A, 0xFFE0689B),
)

private val RECOMMENDED = listOf(
    "noor-dark" to "ডিফল্ট — চোখে আরামদায়ক গাঢ় সবুজাভ নীল",
    "midnight-blue" to "রাতে পড়ার জন্য সেরা, নীল ও সোনালি বাটন",
    "emerald-night" to "পান্না সবুজ — ইসলামী পরিবেশের সাথে মানানসই",
    "noor-light" to "দিনের আলোয় পরিষ্কার ও পেশাদার চেহারা",
    "sky-blue" to "হালকা আকাশি — সতেজ ও আধুনিক",
    "ivory-sand" to "বইয়ের পাতার মতো উষ্ণ, দীর্ঘ পাঠে আরাম",
)

private val GROUPS = listOf(
    Triple("mono", "ব্ল্যাক অ্যান্ড হোয়াইট", "সম্পূর্ণ কালো ও সম্পূর্ণ সাদা — গ্রেডিয়েন্ট ছাড়া"),
    Triple("dark", "ডার্ক থিম", "রাতে পড়ার জন্য — ১৫টি"),
    Triple("light", "লাইট থিম", "দিনের আলোয় — ১৫টি"),
    Triple("special", "বিশেষ থিম", "আলাদা মেজাজের ১০টি"),
)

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
    var theme by remember { mutableStateOf(saved.theme) }
    var scene by remember { mutableStateOf(saved.background) }
    val dirty = theme != saved.theme || scene != saved.background
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(
                    "যারা নিজের ডিভাইসে আলাদা থিম বেছে নিয়েছেন, তাদের চেহারা বদলাবে না। প্রকাশ করলে যারা নিজে বাছেননি, তারা সবাই এটাই দেখবে।",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
            item { SectionTitle("প্রস্তাবিত থিম", "কম ঝুঁকির, সবচেয়ে ভারসাম্যপূর্ণ ছয়টি") }
            items(RECOMMENDED.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (id, why) ->
                        val th = SITE_THEMES.first { it.id == id }
                        ThemeCard(th, theme == id, why, Modifier.weight(1f)) { theme = id }
                    }
                }
            }
            GROUPS.forEach { (group, title, note) ->
                item { SectionTitle(title, note) }
                items(SITE_THEMES.filter { it.group == group }.chunked(2)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { th -> ThemeCard(th, theme == th.id, null, Modifier.weight(1f)) { theme = th.id } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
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
                        onClick = { runner.run("প্রকাশ হয়েছে — এখন থেকে সবাই এই চেহারা দেখবে।", "সংরক্ষণ করা যায়নি।") { site.saveStaffAppearance(theme, scene) } },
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
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) { Column(Modifier.padding(10.dp)) { content() } }
}

@Composable
private fun ThemeCard(th: SiteTheme, selected: Boolean, why: String?, modifier: Modifier, onClick: () -> Unit) {
    Choice(selected, modifier, onClick) {
        val (bg, card, primary, accent) = th.swatch.map { Color(it) }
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
