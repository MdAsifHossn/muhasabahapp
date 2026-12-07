package com.muhasabah.app.ui.quran

import com.muhasabah.app.ui.common.appear
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.Surah
import com.muhasabah.app.data.site.QURAN_TOTAL_AYAHS
import com.muhasabah.app.data.site.QuranJuzStarts
import com.muhasabah.app.data.site.QuranStore
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Surahs people open most — quick chips under the hero. */
private val POPULAR = listOf(18, 36, 55, 56, 67)

private fun normalizeQuery(value: String) = value.trim().lowercase()
    .map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")
    .replace(Regex("[-'’\\s]"), "")

private fun matches(surah: Surah, query: String): Boolean {
    if (query.isEmpty()) return true
    if (query.all { it.isDigit() }) return surah.number.toString().startsWith(query)
    return normalizeQuery("${surah.banglaName} ${surah.englishName} ${surah.englishMeaning} ${surah.banglaMeaning}").contains(query)
}

/** Medallion with a number (8-point star outline); also used by Hadith, Dua and Names lists. */
@Composable
fun NumberBadge(number: Int) {
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val outer = size.minDimension / 2f - 1.dp.toPx()
            val inner = outer * 0.84f
            val path = Path()
            for (i in 0 until 16) {
                val r = if (i % 2 == 0) outer else inner
                val a = Math.toRadians(i * 22.5 - 90.0)
                val x = c.x + (r * cos(a)).toFloat()
                val y = c.y + (r * sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color.copy(alpha = 0.08f))
            drawPath(path, color.copy(alpha = 0.4f), style = Stroke(width = 1.4.dp.toPx()))
        }
        Text(bn(number), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
    }
}

/**
 * Quran home (website /quran): continue reading, popular surahs, and tabs for surahs (search,
 * favourites), paras, and saved items (favourite surahs + bookmarked ayahs).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SurahListScreen(onOpen: (Int) -> Unit) {
    val application = app()
    val store = quranStore()
    val navigator = nav()
    val toast = rememberToast()
    val loader = rememberLoader(Unit) { application.catalog.surahs() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    EnsureQuranFonts()

    LaunchedEffect(Unit) { store.loadProgress(application.http) }

    fun openSurah(n: Int, ayah: Int) {
        if (ayah <= 1) onOpen(n) else navigator.open(QuranRoutes.surah(n, ayah))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("আল-কুরআনুল কারীম", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Text("১১৪টি সূরা • ৩০ পারা • বাংলা অর্থসহ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { navigator.open(QuranRoutes.downloads) }) { Icon(Icons.Rounded.DownloadForOffline, contentDescription = "ডাউনলোড ও অফলাইন") }
                    IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Rounded.Tune, contentDescription = "পড়ার সেটিংস") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { surahs ->
                val q = normalizeQuery(query)
                val shown = remember(surahs, q) { surahs.filter { matches(it, q) } }
                val favourites = store.favourites
                val bookmarks = store.bookmarks
                LazyColumn(state = rememberLazyListState(), contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
                    item { ResumeHero(surahs, store, onOpenSurah = ::openSurah) }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                            items(POPULAR) { n ->
                                val s = surahs.getOrNull(n - 1) ?: return@items
                                Surface(onClick = { onOpen(n) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text(s.shortBangla(), style = MaterialTheme.typography.titleSmall)
                                            Text("${bn(s.numberOfAyahs)} আয়াত", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    stickyHeader {
                        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(top = 12.dp)) {
                            val savedCount = favourites.size + bookmarks.size
                            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                                listOf("সূরা", "পারা", if (savedCount > 0) "প্রিয় (${bn(savedCount)})" else "প্রিয়").forEachIndexed { i, label ->
                                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) })
                                }
                            }
                        }
                    }
                    when (tab) {
                        0 -> {
                            item {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "মুছুন") } },
                                    placeholder = { Text("সূরার নাম বা নম্বর", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                    shape = MaterialTheme.shapes.medium,
                                )
                            }
                            items(shown, key = { it.number }) { s ->
                                SurahRow(s, s.number in favourites, onFavourite = {
                                    val added = store.toggleFavourite(s.number)
                                    toast(if (added) "প্রিয়তে রাখা হয়েছে" else "প্রিয় থেকে সরানো হয়েছে")
                                }) { onOpen(s.number) }
                            }
                            if (shown.isEmpty()) {
                                item { EmptyNote(Icons.Rounded.Search, "“$query” নামে কোনো সূরা পাওয়া যায়নি।", null) }
                            }
                        }
                        1 -> {
                            items(QuranJuzStarts.withIndex().toList().chunked(2)) { pair ->
                                Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    pair.forEach { (i, start) ->
                                        JuzCard(i + 1, surahs.getOrNull(start.first - 1), start, Modifier.weight(1f)) { navigator.open(QuranRoutes.juz(i + 1)) }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        else -> {
                            if (favourites.isEmpty() && bookmarks.isEmpty()) {
                                item {
                                    EmptyNote(
                                        Icons.Rounded.BookmarkBorder,
                                        "এখনো কিছু রাখা হয়নি",
                                        "সূরার পাশের ♡ চাপুন, বা পড়ার সময় আয়াত বুকমার্ক করুন — এখানে জমা থাকবে।",
                                    )
                                }
                            }
                            if (favourites.isNotEmpty()) {
                                item { SectionLabel("প্রিয় সূরা") }
                                items(favourites.mapNotNull { surahs.getOrNull(it - 1) }.chunked(2)) { pair ->
                                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { s -> FavouriteCard(s, Modifier.weight(1f)) { onOpen(s.number) } }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            if (bookmarks.isNotEmpty()) {
                                item { SectionLabel("বুকমার্ক করা আয়াত") }
                                items(bookmarks, key = { "b${it.surah}:${it.ayah}" }) { b ->
                                    BookmarkRow(surahs.getOrNull(b.surah - 1), b.surah, b.ayah, b.at, onRemove = {
                                        store.toggleBookmark(b.surah, b.ayah)
                                        toast("বুকমার্ক সরানো হয়েছে")
                                    }) { openSurah(b.surah, b.ayah) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (settingsOpen) {
        QuranSettingsSheet(store.prefs, onChange = { p -> store.updatePrefs { p } }, onDismiss = { settingsOpen = false })
    }
}

private data class Resume(val mode: String, val id: Int, val surah: Int, val ayah: Int)

@Composable
private fun ResumeHero(surahs: List<Surah>, store: QuranStore, onOpenSurah: (Int, Int) -> Unit) {
    val navigator = nav()
    val progress = store.serverProgress
    val local = store.lastRead
    // Most recent of the device position and the account position.
    val resume = when {
        local != null && (progress == null || local.at >= progress.updatedMillis) -> Resume(local.mode, local.id, local.surah, local.ayah)
        progress != null -> Resume(progress.mode, if (progress.mode == "juz") progress.juz ?: 1 else progress.surah, progress.surah, progress.ayahInSurah)
        else -> null
    }
    val surah = resume?.let { surahs.getOrNull(it.surah - 1) }
    val read = progress?.readAyahs?.size

    Column(
        Modifier.padding(horizontal = 16.dp).padding(top = 4.dp).fillMaxWidth().appear(rise = 26.dp).clip(MaterialTheme.shapes.extraLarge).background(HeroBrush).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = HeroGold, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (resume != null) "যেখানে থেমেছিলেন" else "পড়া শুরু করুন", style = MaterialTheme.typography.labelMedium, color = HeroMuted)
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(surah?.shortBangla() ?: "আল-ফাতিহা", style = MaterialTheme.typography.headlineSmall, color = HeroInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (resume != null && surah != null) "${if (resume.mode == "juz") "পারা ${bn(resume.id)} • " else ""}আয়াত ${bn(resume.ayah)} / ${bn(surah.numberOfAyahs)}"
                    else "কুরআনের সূচনা — ৭ আয়াত",
                    style = MaterialTheme.typography.bodySmall,
                    color = HeroMuted,
                )
            }
            Text(
                surah?.arabicShort() ?: "ٱلْفَاتِحَة",
                style = quranTextStyle("uthmani", 28).copy(lineHeight = TextUnit.Unspecified),
                color = HeroGold.copy(alpha = 0.9f),
            )
        }
        if (read != null) {
            val percent = read * 100f / QURAN_TOTAL_AYAHS
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Text("মোট পড়া হয়েছে", style = MaterialTheme.typography.labelSmall, color = HeroMuted, modifier = Modifier.weight(1f))
                Text("${bn(read)} / ${bn(QURAN_TOTAL_AYAHS)} আয়াত (${bn("%.1f".format(Locale.ROOT, percent))}%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = HeroInk)
            }
            LinearProgressIndicator(
                progress = { (percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(CircleShape),
                color = HeroGold,
                trackColor = Color.White.copy(alpha = 0.15f),
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
        }
        Button(
            onClick = {
                when {
                    resume == null -> onOpenSurah(1, 0)
                    resume.mode == "juz" -> navigator.open(QuranRoutes.juz(resume.id, resume.surah, resume.ayah))
                    else -> onOpenSurah(resume.surah, resume.ayah)
                }
            },
            modifier = Modifier.padding(top = 18.dp).height(46.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = com.muhasabah.app.ui.theme.palette.heroCta, contentColor = com.muhasabah.app.ui.theme.palette.onHeroCta),
        ) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (resume != null) "পড়া চালিয়ে যান" else "পড়া শুরু করুন", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SurahRow(surah: Surah, favourite: Boolean, onFavourite: () -> Unit, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(surah.number)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(surah.shortBangla(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${surah.banglaMeaning} • ${bn(surah.numberOfAyahs)} আয়াত • ${if (surah.revelationType == "Meccan") "মাক্কী" else "মাদানী"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                surah.arabicShort(),
                style = quranTextStyle("uthmani", 22).copy(lineHeight = TextUnit.Unspecified),
                color = MaterialTheme.colorScheme.primary,
            )
            IconButton(onClick = onFavourite) {
                Icon(
                    if (favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (favourite) "প্রিয় থেকে সরান" else "প্রিয়তে রাখুন",
                    tint = if (favourite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun JuzCard(juz: Int, surah: Surah?, start: Pair<Int, Int>, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(juz)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("পারা ${bn(juz)}", style = MaterialTheme.typography.titleSmall)
                Text("${surah?.shortBangla() ?: ""} ${bn(start.first)}:${bn(start.second)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FavouriteCard(surah: Surah, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(surah.number)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(surah.shortBangla(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${bn(surah.numberOfAyahs)} আয়াত", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private val bookmarkDate = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("bn-BD"))

@Composable
private fun BookmarkRow(surah: Surah?, surahNumber: Int, ayah: Int, at: Long, onRemove: () -> Unit, onClick: () -> Unit) {
    val gold = MaterialTheme.colorScheme.tertiary
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(gold.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = gold, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(surah?.shortBangla() ?: "সূরা ${bn(surahNumber)}", style = MaterialTheme.typography.titleSmall)
                val date = runCatching { bn(bookmarkDate.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))) }.getOrDefault("")
                Text("আয়াত ${bn(ayah)} • $date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, contentDescription = "বুকমার্ক সরান", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp))
}

@Composable
private fun EmptyNote(icon: ImageVector, title: String, body: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}
