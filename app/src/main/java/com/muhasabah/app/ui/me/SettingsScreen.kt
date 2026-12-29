package com.muhasabah.app.ui.me

import androidx.compose.ui.graphics.Brush
import com.muhasabah.app.ui.common.bounceClick
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.SystemUpdate
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.muhasabah.app.ui.common.Lang
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.ME_RECOMMENDED_THEMES
import com.muhasabah.app.data.site.ME_THEMES
import com.muhasabah.app.data.site.ME_THEME_GROUPS
import com.muhasabah.app.data.site.MeSettings
import com.muhasabah.app.data.site.MeTheme
import com.muhasabah.app.data.site.main
import com.muhasabah.app.data.site.parseMeSiteTheme
import com.muhasabah.app.data.site.textLeaves
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader

private data class SiteSettingsInfo(val siteTheme: String?, val staff: Boolean)

/** The website's /dashboard/settings — সেটিংস ও থিম (theme is kept on this device only, like the site). */
/** Current version + "আপডেট দেখুন" (the same check the app runs on start, without the 6-hour pause). */
@Composable
private fun AppUpdateCard() {
    val context = LocalContext.current
    val http = com.muhasabah.app.ui.common.app().http
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<com.muhasabah.app.update.AppUpdater.Release?>(null) }
    MeCard("অ্যাপ আপডেট", Icons.Rounded.SystemUpdate, "এই ফোনে সংস্করণ ${com.muhasabah.app.update.AppUpdater.currentName}। নতুন সংস্করণ এলে অ্যাপ নিজে নিজেই আপডেট হয়ে যায়।") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            OutlinedButton(enabled = !checking, onClick = {
                checking = true; note = null
                scope.launch {
                    val r = runCatching { com.muhasabah.app.update.AppUpdater.check(context, http, force = true) }
                    checking = false
                    r.onSuccess { if (it == null) note = "আপনার অ্যাপ সর্বশেষ সংস্করণে আছে।" else found = it }
                    r.onFailure { note = "আপডেট দেখা যায়নি — ইন্টারনেট দেখে আবার চেষ্টা করুন।" }
                }
            }) { Text(if (checking) "দেখা হচ্ছে…" else "আপডেট দেখুন") }
        }
    }
    found?.let { com.muhasabah.app.update.UpdateDialog(it) { found = null } }
}

@Composable
fun MeSettingsScreen() {
    val site = app().site
    val nav = nav()
    val context = LocalContext.current
    // Site theme + staff links come from the page; the screen works without them (offline).
    val loader = rememberLoader(Unit, cacheFirst = false) {
        val flight = site.page("/dashboard/settings")
        SiteSettingsInfo(parseMeSiteTheme(flight), "সাইটের গ্লোবাল চেহারা" in textLeaves(flight.main()))
    }
    val info = loader.value
    val mode by remember { MeSettings.themeMode(context) }.collectAsState()
    val themeId by remember { MeSettings.themeId(context) }.collectAsState()
    val siteTheme = ME_THEMES.firstOrNull { it.id == info?.siteTheme }

    Scaffold(topBar = { AppTopBar("সেটিংস", subtitle = "থিম, প্রোফাইল ও রিমাইন্ডার", onBack = nav::back) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "সাইটের থিম উস্তাদজি ঠিক করেন। চাইলে আপনি শুধু নিজের ডিভাইসের জন্য আলাদা থিম বেছে নিতে পারেন।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LanguageCard()

            AppUpdateCard()

            MeCard("অ্যাপের আলো/অন্ধকার", Icons.Rounded.SettingsBrightness, "ডিফল্ট = উস্তাদজির বাছাই করা সাইটের থিম${siteTheme?.let { " (" + it.name + ")" } ?: " (না থাকলে ফোন অনুযায়ী)"}। চাইলে সবসময় লাইট বা ডার্ক রাখুন।") {
                val options = listOf(
                    Triple("system", "ডিফল্ট", Icons.Rounded.SettingsBrightness),
                    Triple("light", "লাইট", Icons.Rounded.LightMode),
                    Triple("dark", "ডার্ক", Icons.Rounded.DarkMode),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, (value, label, icon) ->
                        SegmentedButton(
                            selected = themeId == null && mode == value,
                            onClick = { MeSettings.setThemeId(context, null); MeSettings.setThemeMode(context, value) },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        ) { Text(label, maxLines = 1) }
                    }
                }
            }

            MeCard("আমার থিম (শুধু এই ডিভাইসে)", Icons.Rounded.Palette, "শুধু আপনি দেখবেন — অন্য কারও চেহারা বদলাবে না। না বাছলে উপরের লাইট/ডার্ক ডিফল্ট চলবে।") {
                val local = ME_THEMES.firstOrNull { it.id == themeId }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (local != null) "এই ডিভাইসে আপনার থিম:" else "ডিফল্ট থিম চলছে",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(local?.name ?: "অ্যাপের ডিফল্ট", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            MeSettings.setThemeId(context, null)
                        },
                        enabled = local != null,
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ডিফল্টে ফিরুন")
                    }
                }
                val selected = themeId
                fun choose(t: MeTheme) {
                    MeSettings.setThemeId(context, t.id)
                }
                ThemeGroup("প্রস্তাবিত", "সবচেয়ে সুন্দর ছয়টি", ME_RECOMMENDED_THEMES.mapNotNull { (id, why) -> ME_THEMES.firstOrNull { it.id == id }?.let { it to why } }, selected, ::choose)
                ME_THEME_GROUPS.forEach { (group, title, note) ->
                    ThemeGroup(title, note, ME_THEMES.filter { it.group == group }.map { it to null }, selected, ::choose)
                }
            }

            val links = buildList {
                add(Link(Icons.Rounded.Person, "প্রোফাইল", "নাম, ইমেইল, পাসওয়ার্ড ও আমলনামা প্রাইভেসি") { nav.open("me/profile") })
                add(Link(Icons.Rounded.NotificationsActive, "রিমাইন্ডার ও পুশ", "নামাজের সময় ও নিষিদ্ধ সময়ের নোটিফিকেশন") { nav.open("me/prayer") })
                if (info?.staff == true) {
                    add(Link(Icons.Rounded.Palette, "সাইটের গ্লোবাল চেহারা", "সবার ডিফল্ট থিম ও ব্যাকগ্রাউন্ড (উস্তাদজি)") { nav.openSite("/dashboard/admin/appearance") })
                    add(Link(Icons.Rounded.Shield, "সিস্টেম সেটিংস", "সিস্টেমের নীতি ও রক্ষণাবেক্ষণ (উস্তাদজি)") { nav.openSite("/dashboard/admin/settings") })
                }
            }
            links.forEach { link ->
                SectionCard(onClick = link.onClick) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                            Icon(link.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(link.title, fontWeight = FontWeight.SemiBold)
                            Text(link.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private class Link(val icon: ImageVector, val title: String, val note: String, val onClick: () -> Unit)

@Composable
internal fun ThemeGroup(title: String, note: String, items: List<Pair<MeTheme, String?>>, selected: String?, onChoose: (MeTheme) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items.size, key = { items[it].first.id }) { i ->
                val theme = items[i].first
                ThemeTile(theme, theme.id == selected) { onChoose(theme) }
            }
        }
    }
}

/** Small tile: a mini page in the theme's colours + its name. */
@Composable
internal fun ThemeTile(theme: MeTheme, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(if (theme.soft) 16.dp else 12.dp)
    val ring = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier.width(84.dp).bounceClick(pressedScale = 0.92f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp, 64.dp).clip(shape).border(if (active) 2.5.dp else 1.dp, ring, shape)) {
            Swatch(theme)
            if (active) {
                Box(
                    Modifier.align(Alignment.Center).size(26.dp).clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, contentDescription = "নির্বাচিত", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp)) }
            }
        }
        Text(
            theme.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** A tiny page mock: background, a hero strip in the theme's gradient, a card and the accent button. */
@Composable
private fun Swatch(theme: MeTheme) {
    val bg = Color(theme.bg)
    val card = Color(theme.card)
    val primary = Color(theme.primary)
    val accent = Color(theme.accent)
    val hero = if (theme.dark && !theme.soft) {
        listOf(androidx.compose.ui.graphics.lerp(card, primary, 0.22f), androidx.compose.ui.graphics.lerp(card, accent, 0.22f))
    } else listOf(primary, accent)
    Box(Modifier.fillMaxSize().background(bg)) {
        Box(Modifier.padding(6.dp).fillMaxWidth().height(26.dp).clip(RoundedCornerShape(7.dp)).background(Brush.linearGradient(hero))) {
            Box(Modifier.align(Alignment.BottomStart).padding(5.dp).width(26.dp).height(7.dp).clip(RoundedCornerShape(4.dp)).background(if (theme.dark && !theme.soft) primary else Color.White))
        }
        Row(Modifier.align(Alignment.BottomStart).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(30.dp).height(16.dp).clip(RoundedCornerShape(5.dp)).background(card))
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(primary))
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(accent))
        }
    }
}

/** বাংলা (default) or English, for this phone only; both names are always shown in their own language. */
@Composable
private fun LanguageCard() {
    val context = LocalContext.current
    MeCard("ভাষা", Icons.Rounded.Language, "অ্যাপের লেখা কোন ভাষায় দেখবেন। শুধু এই ফোনে বদলাবে।") {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(false to "বাংলা", true to "English").forEachIndexed { index, (en, label) ->
                SegmentedButton(
                    selected = Lang.english == en,
                    onClick = { Lang.choose(context, en) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                ) { OwnText(label, maxLines = 1) }
            }
        }
    }
}
