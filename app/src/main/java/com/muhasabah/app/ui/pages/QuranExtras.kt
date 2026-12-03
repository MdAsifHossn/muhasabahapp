package com.muhasabah.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.Surah
import com.muhasabah.app.data.site.LoggedOutException
import com.muhasabah.app.data.site.PagesAssets
import com.muhasabah.app.data.site.PagesQuran
import com.muhasabah.app.data.site.QURAN_RECITERS
import com.muhasabah.app.data.site.QuranBookmark
import com.muhasabah.app.data.site.QuranLastRead
import com.muhasabah.app.data.site.QuranLocalStore
import com.muhasabah.app.data.site.QuranPrefs
import com.muhasabah.app.data.site.QuranProgressRecord
import com.muhasabah.app.data.site.TAFSIR_OPTIONS
import com.muhasabah.app.data.site.TafsirText
import com.muhasabah.app.data.site.pagesAsciiDigits
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.toFailed
import com.muhasabah.app.ui.theme.ArabicStyle
import java.time.Instant
import java.time.ZoneId

// ═════════════════════════════════════════════════════════════════════════
// Shared Quran state and helpers (website components/quran/storage.ts, themes.ts, types.ts)
// ═════════════════════════════════════════════════════════════════════════

/** Per-device Quran state as Compose state (prefs, bookmarks, favourites, last read). */
class QuranState(private val store: QuranLocalStore) {
    var prefs by mutableStateOf(store.readerPrefs)
        private set
    var bookmarks by mutableStateOf(store.bookmarks)
        private set
    var favourites by mutableStateOf(store.favourites)
        private set
    var lastRead by mutableStateOf(store.lastRead)
        private set

    fun update(change: (QuranPrefs) -> QuranPrefs) {
        prefs = change(prefs)
        store.readerPrefs = prefs
    }

    fun toggleBookmark(surah: Int, ayah: Int): Boolean = store.toggleBookmark(surah, ayah).also { bookmarks = store.bookmarks }
    fun isBookmarked(surah: Int, ayah: Int) = bookmarks.any { it.surah == surah && it.ayah == ayah }
    fun toggleFavourite(surah: Int): Boolean = store.toggleFavourite(surah).also { favourites = store.favourites }
    fun saveLastRead(mode: String, id: Int, surah: Int, ayah: Int) {
        store.lastRead = QuranLastRead(mode, id, surah, ayah, System.currentTimeMillis())
        lastRead = store.lastRead
    }
}

@Composable
fun rememberQuranState(): QuranState {
    val context = LocalContext.current
    return remember { QuranState(QuranLocalStore(context.applicationContext)) }
}

fun Surah.shortName() = banglaName.removePrefix("সূরা ").trim()
fun Surah.arabicShort() = name.removePrefix("سُورَةُ").trim()

/** Reading themes (website READER_THEMES): page colour for the reader only. */
data class QuranReaderTheme(val id: String, val label: String, val dark: Boolean, val bg: Color, val card: Color, val ink: Color, val muted: Color, val line: Color, val accent: Color, val gold: Color)

val QURAN_THEMES = listOf(
    QuranReaderTheme("emerald", "সবুজ রাত", true, Color(0xFF13302A), Color(0xFF1B3832), Color(0xFFF3EFE2), Color(0xFFA7C2B5), Color(0x17FFFFFF), Color(0xFF3FCF95), Color(0xFFE3C27A)),
    QuranReaderTheme("night", "গভীর রাত", true, Color(0xFF0E1524), Color(0xFF171E2D), Color(0xFFE6E9EF), Color(0xFF98A3B8), Color(0x14FFFFFF), Color(0xFF5FD3A8), Color(0xFFD9B56A)),
    QuranReaderTheme("mint", "সবুজাভ", false, Color(0xFFEDF7EC), Color(0xFFF8FCF7), Color(0xFF1D2A22), Color(0xFF5D7064), Color(0x12000000), Color(0xFF0B7A55), Color(0xFF9B6D1C)),
    QuranReaderTheme("paper", "সাদা", false, Color(0xFFF8F9FA), Color(0xFFFFFFFF), Color(0xFF1A1F24), Color(0xFF5F6B76), Color(0x14000000), Color(0xFF0B6E4F), Color(0xFF9B6D1C)),
    QuranReaderTheme("cream", "সেপিয়া", false, Color(0xFFF6EAD4), Color(0xFFFDF7EA), Color(0xFF3A2E1C), Color(0xFF77664A), Color(0x1F5A3C14), Color(0xFF8A5A14), Color(0xFF8A5A14)),
)

/** Applies the reader theme (or the app theme for "app") to [content]. */
@Composable
fun QuranThemed(themeId: String, content: @Composable () -> Unit) {
    val t = QURAN_THEMES.firstOrNull { it.id == themeId }
    if (t == null) {
        content()
        return
    }
    val base: ColorScheme = if (t.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = t.accent,
        onPrimary = if (t.dark) Color(0xFF06140F) else Color.White,
        primaryContainer = t.accent.copy(alpha = 0.16f).compositeOver(t.card),
        onPrimaryContainer = t.accent,
        secondaryContainer = t.accent.copy(alpha = 0.16f).compositeOver(t.card),
        onSecondaryContainer = t.ink,
        tertiary = t.gold,
        background = t.bg,
        onBackground = t.ink,
        surface = t.card,
        onSurface = t.ink,
        surfaceVariant = t.line.compositeOver(t.card),
        onSurfaceVariant = t.muted,
        surfaceContainer = t.card,
        surfaceContainerHigh = t.card,
        surfaceContainerLow = t.card,
        surfaceContainerLowest = t.card,
        surfaceContainerHighest = t.card,
        outline = t.line.copy(alpha = 0.3f).compositeOver(t.card),
        outlineVariant = t.line.compositeOver(t.card),
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

private fun Color.compositeOver(bg: Color) = androidx.compose.ui.graphics.Color(
    red = red * alpha + bg.red * (1 - alpha),
    green = green * alpha + bg.green * (1 - alpha),
    blue = blue * alpha + bg.blue * (1 - alpha),
    alpha = 1f,
)

private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"
fun arabicNumber(n: Int) = n.toString().map { ARABIC_DIGITS[it - '0'] }.joinToString("")

/** Website link of a reading position. */
fun quranHref(mode: String, id: Int, surah: Int, ayah: Int): String =
    if (mode == "juz") "/quran?juz=$id&s=$surah&ayah=$ayah" else "/quran?surah=$surah&ayah=$ayah"

// ═════════════════════════════════════════════════════════════════════════
// Quran home (website /quran): continue reading + account progress,
// popular surahs, tabs সূরা / পারা / প্রিয় (favourite surahs + bookmarks).
// ═════════════════════════════════════════════════════════════════════════

private class QuranHomeData(val surahs: List<Surah>, val juz: List<Pair<Int, Int>>)

private val POPULAR = listOf(18, 36, 55, 56, 67)

@Composable
fun QuranHomeScreen(initialTab: String = "surah") {
    val application = app()
    val context = LocalContext.current
    val nav = nav()
    val state = rememberQuranState()
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var query by rememberSaveable { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    val loader = rememberLoader(Unit) { QuranHomeData(application.catalog.surahs(), PagesAssets.juzStarts(context)) }
    // Account progress (members only; guests just see the device position).
    var progress by remember { mutableStateOf<QuranProgressRecord?>(null) }
    LaunchedEffect(Unit) { progress = runCatching { PagesQuran.progress(application.http) }.getOrNull() }

    QuranThemed(state.prefs.theme) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                AppTopBar("আল-কুরআনুল কারীম", onBack = { nav.back() }, actions = {
                    IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Rounded.Tune, contentDescription = "পড়ার সেটিংস") }
                })
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                LoadContent(loader) { data ->
                    val q = pagesAsciiDigits(query).trim().lowercase().replace(Regex("[-'’\\s]"), "")
                    val surahs = data.surahs.filter { s ->
                        q.isEmpty() || (if (q.all { it.isDigit() }) s.number.toString().startsWith(q)
                        else "${s.banglaName} ${s.englishName} ${s.englishMeaning} ${s.banglaMeaning}".lowercase().replace(Regex("[-'’\\s]"), "").contains(q))
                    }
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item { ResumeHero(data.surahs, state.lastRead, progress) { href -> nav.openSite(href) } }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(POPULAR) { n ->
                                    val s = data.surahs[n - 1]
                                    Row(
                                        Modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                            .clickable { nav.open(QuranRoutes.reader("surah", n)) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(s.shortName(), style = MaterialTheme.typography.titleSmall)
                                            Text("${bn(s.numberOfAyahs)} আয়াত", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        item {
                            val savedCount = state.favourites.size + state.bookmarks.size
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf("surah" to "সূরা", "juz" to "পারা", "saved" to "প্রিয়" + if (savedCount > 0) " (${bn(savedCount)})" else "").forEachIndexed { i, (v, label) ->
                                    SegmentedButton(selected = tab == v, onClick = { tab = v }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                                }
                            }
                        }
                        when (tab) {
                            "surah" -> {
                                item { PagesSearchField(query, { query = it }, "সূরার নাম বা নম্বর লিখুন… (যেমন: ইয়াসীন, 36)") }
                                items(surahs, key = { "s${it.number}" }) { s ->
                                    SurahRow(s, s.number in state.favourites, onFavourite = { state.toggleFavourite(s.number) }) { nav.open(QuranRoutes.reader("surah", s.number)) }
                                }
                                if (surahs.isEmpty()) item { PagesEmpty("“$query” নামে কোনো সূরা পাওয়া যায়নি।", "") }
                            }
                            "juz" -> items(data.juz.withIndex().toList().chunked(2), key = { "j${it.first().index}" }) { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { (i, start) ->
                                        val s = data.surahs[start.first - 1]
                                        Box(Modifier.weight(1f)) {
                                            SectionCard(onClick = { nav.open(QuranRoutes.reader("juz", i + 1)) }) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    StarBadge(i + 1)
                                                    Spacer(Modifier.width(10.dp))
                                                    Column {
                                                        Text("পারা ${bn(i + 1)}", style = MaterialTheme.typography.titleSmall)
                                                        Text("${s.shortName()} ${bn(start.first)}:${bn(start.second)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                            else -> savedTab(data.surahs, state, onOpen = { nav.open(it) })
                        }
                    }
                }
            }
        }
        if (settingsOpen) QuranSettingsSheet(state) { settingsOpen = false }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.savedTab(surahs: List<Surah>, state: QuranState, onOpen: (String) -> Unit) {
    if (state.favourites.isNotEmpty()) {
        item { Text("প্রিয় সূরা", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold) }
        items(state.favourites, key = { "f$it" }) { n ->
            surahs.getOrNull(n - 1)?.let { s ->
                SurahRow(s, true, onFavourite = { state.toggleFavourite(n) }) { onOpen(QuranRoutes.reader("surah", n)) }
            }
        }
    }
    if (state.bookmarks.isNotEmpty()) {
        item { Text("বুকমার্ক করা আয়াত", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold) }
        items(state.bookmarks, key = { "b${it.surah}:${it.ayah}" }) { b -> BookmarkRow(b, surahs.getOrNull(b.surah - 1)) { onOpen(QuranRoutes.reader("surah", b.surah, ayah = b.ayah)) } }
    }
    if (state.favourites.isEmpty() && state.bookmarks.isEmpty()) {
        item {
            Column(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large).padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                PagesEmpty("এখনো কিছু রাখা হয়নি", "সূরার পাশের ♡ চাপুন, বা পড়ার সময় আয়াত বুকমার্ক করুন — এখানে জমা থাকবে।")
            }
        }
    }
}

@Composable
private fun BookmarkRow(b: QuranBookmark, surah: Surah?, onClick: () -> Unit) {
    val date = remember(b.at) {
        val d = Instant.ofEpochMilli(b.at).atZone(ZoneId.systemDefault()).toLocalDate()
        "${bn(d.dayOfMonth)} ${com.muhasabah.app.data.site.HijriCalendar.GREGORIAN_MONTHS_BN[d.monthValue - 1]}"
    }
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(PagesGold.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = PagesGold, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(surah?.shortName() ?: "সূরা ${bn(b.surah)}", style = MaterialTheme.typography.titleSmall)
                Text("আয়াত ${bn(b.ayah)} • $date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StarBadge(n: Int) {
    Box(Modifier.size(40.dp).border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Text(bn(n), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SurahRow(s: Surah, favourite: Boolean, onFavourite: () -> Unit, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarBadge(s.number)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.shortName(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${s.banglaMeaning} • ${bn(s.numberOfAyahs)} আয়াত • ${if (s.revelationType == "Meccan") "মাক্কী" else "মাদানী"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(s.arabicShort(), style = ArabicStyle.copy(fontSize = 20.sp, lineHeight = 30.sp), color = MaterialTheme.colorScheme.primary)
            IconButton(onClick = onFavourite) {
                Icon(
                    if (favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (favourite) "প্রিয় থেকে সরান" else "প্রিয়তে রাখুন",
                    tint = if (favourite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ResumeHero(surahs: List<Surah>, lastRead: QuranLastRead?, progress: QuranProgressRecord?, onOpen: (String) -> Unit) {
    // Most recent of the device position and the account position.
    val server = progress?.let {
        QuranLastRead(it.mode, if (it.mode == "juz") it.juz ?: 1 else it.surah, it.surah, it.ayahInSurah, it.updatedAt?.let { t -> runCatching { Instant.parse(t).toEpochMilli() }.getOrNull() } ?: 0L)
    }
    val resume = if (lastRead != null && (server == null || lastRead.at >= server.at)) lastRead else server
    val surah = resume?.let { surahs.getOrNull(it.surah - 1) }
    val readCount = progress?.readAyahs?.size
    PagesHero {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PagesGoldSoft, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (resume != null) "যেখানে থেমেছিলেন" else "পড়া শুরু করুন", style = MaterialTheme.typography.labelMedium, color = PagesHeroMuted)
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(surah?.shortName() ?: "সূরা আল-ফাতিহা", style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (resume != null && surah != null) (if (resume.mode == "juz") "পারা ${bn(resume.id)} • " else "") + "আয়াত ${bn(resume.ayah)} / ${bn(surah.numberOfAyahs)}" else "কুরআনের সূচনা — ৭ আয়াত",
                        style = MaterialTheme.typography.bodySmall,
                        color = PagesHeroMuted,
                    )
                }
                Text(surah?.arabicShort() ?: "ٱلْفَاتِحَة", style = ArabicStyle.copy(fontSize = 28.sp, lineHeight = 40.sp), color = PagesGoldSoft)
            }
            if (readCount != null) {
                val percent = Math.round(readCount * 1000.0 / PagesQuran.TOTAL_AYAHS) / 10.0
                Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Text("মোট পড়া হয়েছে", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = PagesHeroMuted)
                    Text("${bn(readCount)} / ${bn(PagesQuran.TOTAL_AYAHS)} আয়াত (${bn(percent)}%)", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { (percent / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(CircleShape),
                    color = PagesGoldSoft,
                    trackColor = Color.White.copy(alpha = 0.15f),
                    drawStopIndicator = {},
                )
            }
            Button(
                onClick = { onOpen(resume?.let { quranHref(it.mode, it.id, it.surah, it.ayah) } ?: "/quran?surah=1&ayah=1") },
                modifier = Modifier.padding(top = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PagesGoldSoft, contentColor = Color(0xFF0B3B40)),
            ) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (resume != null) "পড়া চালিয়ে যান" else "পড়া শুরু করুন", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
// Settings sheet (website settings-sheet.tsx)
// ═════════════════════════════════════════════════════════════════════════

private val VIEW_MODES = listOf(
    Triple("both", "আরবি ও বাংলা", "আরবি তিলাওয়াত ও বাংলা অর্থ"),
    Triple("bangla", "শুধু বাংলা", "আয়াত ধরে শুধু বাংলা অনুবাদ"),
    Triple("mushaf", "মুসহাফ", "কুরআনের পাতার মতো টানা আরবি"),
    Triple("arabic", "শুধু আরবি", "আয়াত ধরে শুধু আরবি তিলাওয়াত"),
)
private val SCRIPTS = listOf(Triple("indopak", "ইন্দো-পাক", "আমাদের দেশের কুরআনের লিপি"), Triple("uthmani", "উসমানী", "মদীনার মুসহাফের লিপি"))
val QURAN_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)
val QURAN_REPEATS = listOf(1, 2, 3, 5)

fun speedLabel(s: Float) = bn(if (s == s.toInt().toFloat()) s.toInt().toString() else s.toString())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranSettingsSheet(state: QuranState, onDismiss: () -> Unit) {
    val p = state.prefs
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("কুরআন পড়ার সেটিংস", style = MaterialTheme.typography.titleLarge)
            // Live preview
            SectionCard {
                Column {
                    if (p.view != "bangla") {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text("بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِیْمِ ۝١", style = ArabicStyle.copy(fontSize = p.arabicPx.sp, lineHeight = (p.arabicPx * 1.9f).sp), modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (p.view == "both" || p.view == "bangla") {
                        Text("পরম করুণাময় অতি দয়ালু আল্লাহর নামে।", fontSize = p.banglaPx.sp, lineHeight = (p.banglaPx * 1.9f).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SettingsSection("পড়ার ধরন") {
                VIEW_MODES.forEach { (v, label, hint) -> OptionRow(label, hint, p.view == v) { state.update { it.copy(view = v) } } }
            }
            SettingsSection("অক্ষরের আকার") {
                SizeSlider("আরবি", p.arabicPx, 22f..54f, 15) { v -> state.update { it.copy(arabicPx = v) } }
                SizeSlider("অনুবাদ", p.banglaPx, 14f..26f, 11) { v -> state.update { it.copy(banglaPx = v) } }
            }
            SettingsSection("পাতার রং") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    (QURAN_THEMES.map { Triple(it.id, it.label, it.bg) } + Triple("app", "সাইটের মতো", Color(0xFF0F5257))).forEach { (id, label, color) ->
                        Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { state.update { it.copy(theme = id) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(36.dp).background(color, CircleShape)
                                    .border(if (p.theme == id) 3.dp else 1.dp, if (p.theme == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { if (p.theme == id) Icon(Icons.Rounded.Check, contentDescription = null, tint = if (id == "paper" || id == "mint" || id == "cream") Color.Black else Color.White, modifier = Modifier.size(16.dp)) }
                            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            SettingsSection("কুরআনের লিপি") {
                SCRIPTS.forEach { (v, label, hint) -> OptionRow(label, hint, p.script == v) { state.update { it.copy(script = v) } } }
            }
            SettingsSection("তিলাওয়াত") {
                QURAN_RECITERS.forEach { r -> OptionRow(r.name, null, p.reciter == r.id) { state.update { it.copy(reciter = r.id) } } }
                Text("গতি", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    QURAN_SPEEDS.forEachIndexed { i, s ->
                        SegmentedButton(selected = p.speed == s, onClick = { state.update { it.copy(speed = s) } }, shape = SegmentedButtonDefaults.itemShape(i, QURAN_SPEEDS.size)) { Text("${speedLabel(s)}x") }
                    }
                }
                Text("প্রতি আয়াত পুনরাবৃত্তি", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    QURAN_REPEATS.forEachIndexed { i, r ->
                        SegmentedButton(selected = p.repeat == r, onClick = { state.update { it.copy(repeat = r) } }, shape = SegmentedButtonDefaults.itemShape(i, QURAN_REPEATS.size)) { Text(bn(r)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun OptionRow(label: String, hint: String?, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SizeSlider(label: String, value: Int, range: ClosedFloatingPointRange<Float>, steps: Int, onChange: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(56.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Slider(value = local, onValueChange = { local = it }, onValueChangeFinished = { onChange(local.toInt()) }, valueRange = range, steps = steps, modifier = Modifier.weight(1f))
        Text(bn(local.toInt()), Modifier.width(32.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium)
    }
}

// ═════════════════════════════════════════════════════════════════════════
// Tafsir (website tafsir-sheet.tsx, /api/quran/tafsir)
// ═════════════════════════════════════════════════════════════════════════

private val tafsirCache = HashMap<String, TafsirText>()

/** Tafsir body: book tabs, font size, copy. Used by the sheet and the stand-alone screen. */
@Composable
fun TafsirContent(surah: Int, ayah: Int, arabic: String?, bangla: String?, title: String) {
    val application = app()
    val context = LocalContext.current
    var selected by rememberSaveable { mutableIntStateOf(TAFSIR_OPTIONS.first().id) }
    var fontSize by rememberSaveable { mutableFloatStateOf(17f) }
    var attempt by remember { mutableIntStateOf(0) }
    var data by remember(surah, ayah, selected) { mutableStateOf(tafsirCache["$surah:$ayah:$selected"]) }
    var error by remember(surah, ayah, selected) { mutableStateOf<String?>(null) }
    LaunchedEffect(surah, ayah, selected, attempt) {
        if (data != null) return@LaunchedEffect
        error = null
        try {
            val t = PagesQuran.tafsir(application.api, surah, ayah, selected)
            tafsirCache["$surah:$ayah:$selected"] = t
            data = t
        } catch (e: Exception) {
            error = e.toFailed().message.ifBlank { "তাফসীর লোড করা যায়নি" }
        }
    }
    val plain = remember(data) { data?.text?.takeIf { it.isNotBlank() }?.let { PagesQuran.tafsirPlain(it) } }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (arabic != null) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large).padding(14.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(arabic, style = ArabicStyle.copy(fontSize = 22.sp, lineHeight = 42.sp), modifier = Modifier.fillMaxWidth())
                }
                if (!bangla.isNullOrBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text(bangla, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TAFSIR_OPTIONS) { o -> FilterChip(selected = selected == o.id, onClick = { selected = o.id }, label = { Text(o.label) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(data?.tafsirName?.ifBlank { null } ?: TAFSIR_OPTIONS.first { it.id == selected }.fullName, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            IconButton(onClick = { fontSize = (fontSize - 1.5f).coerceAtLeast(14f) }, enabled = fontSize > 14f) { Icon(Icons.Rounded.ZoomOut, contentDescription = "ফন্টের আকার কমান") }
            Text(bn(fontSize.toInt()), style = MaterialTheme.typography.labelMedium)
            IconButton(onClick = { fontSize = (fontSize + 1.5f).coerceAtMost(26f) }, enabled = fontSize < 26f) { Icon(Icons.Rounded.ZoomIn, contentDescription = "ফন্টের আকার বাড়ান") }
            IconButton(onClick = {
                plain?.let { pagesCopy(context, "$title\n${data?.tafsirName.orEmpty()}\n\n$it", "তাফসীর কপি করা হয়েছে") }
            }, enabled = plain != null) { Icon(Icons.Rounded.ContentCopy, contentDescription = "তাফসীর কপি করুন") }
        }
        when {
            error != null -> Column(
                Modifier.fillMaxWidth().background(Color(0xFFB45309).copy(alpha = 0.1f), MaterialTheme.shapes.large).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(error.orEmpty(), color = Color(0xFFB45309), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                OutlinedButton(onClick = { attempt++ }, modifier = Modifier.padding(top = 8.dp)) { Text("আবার চেষ্টা করুন") }
            }
            data == null -> Row(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("তাফসীর লোড হচ্ছে…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            plain != null -> Text(plain, fontSize = fontSize.sp, lineHeight = (fontSize * 2.0f).sp)
            else -> Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
                Text("এই আয়াতের জন্য আলাদা কোনো তাফসীর পাওয়া যায়নি।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text("অন্য তাফসীর গ্রন্থ নির্বাচন করে দেখতে পারেন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun tafsirTitle(surah: Surah?, surahNumber: Int, ayah: Int) = "${surah?.shortName() ?: "সূরা ${bn(surahNumber)}"} • আয়াত ${bn(ayah)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafsirSheet(ayah: Ayah, surah: Surah?, onDismiss: () -> Unit) {
    val title = tafsirTitle(surah, ayah.surahNumber, ayah.numberInSurah)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text("পারা ${bn(if (ayah.page > 0) (ayah.page + 19) / 20 else 1)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            TafsirContent(ayah.surahNumber, ayah.numberInSurah, ayah.arabic, ayah.bangla, title)
        }
    }
}

/** Stand-alone tafsir for one ayah (route for the existing surah reader's tafsir button). */
@Composable
fun TafsirScreen(surah: Int, ayah: Int) {
    val navigator = nav()
    val application = app()
    val loader = rememberLoader("$surah:$ayah") {
        val meta = application.catalog.surahs().getOrNull(surah - 1)
        val a = runCatching { PagesQuran.ayah(application.api, surah, ayah) }.getOrNull()
        meta to a
    }
    Scaffold(topBar = { AppTopBar("তাফসীর", subtitle = (loader.value?.first?.shortName() ?: "সূরা ${bn(surah)}") + " • আয়াত ${bn(ayah)}", onBack = { navigator.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { (meta, a) ->
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    TafsirContent(surah, ayah, a?.arabic, a?.bangla, tafsirTitle(meta, surah, ayah))
                }
            }
        }
    }
}

/**
 * Route names for the Quran screens in this file. NOT registered in pagesGraph (Quran work was
 * handed to another feature) — whoever adopts this file registers them.
 */
object QuranRoutes {
    fun reader(mode: String, id: Int, surah: Int? = null, ayah: Int? = null): String =
        "quranx/read/$mode/$id" + listOfNotNull(surah?.let { "s=$it" }, ayah?.let { "ayah=$it" }).joinToString("&").let { if (it.isEmpty()) "" else "?$it" }
}
