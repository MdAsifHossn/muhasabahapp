package com.muhasabah.app.ui.pages

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.LibraryBookDetail
import com.muhasabah.app.data.site.LibraryBookSummary
import com.muhasabah.app.data.site.LibrarySavedStore
import com.muhasabah.app.data.site.PagesLibrary
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import com.muhasabah.app.ui.common.toFailed
import com.muhasabah.app.ui.dashboard.categoryColor
import com.muhasabah.app.ui.siteUrl
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.muhasabah.app.ui.theme.palette

private val COVER_HUES = listOf("SALAH", "QURAN", "DHIKR", "SUNNAH", "CHARACTER", "SERVICE", "SELF_DISCIPLINE", "READING", "JUMUAH")

/** "পরে পড়ব" ids as Compose state, shared by the list and the book page. */
@Composable
private fun rememberSavedBooks(): Pair<List<Int>, (Int) -> Boolean> {
    val context = LocalContext.current
    val store = remember { LibrarySavedStore(context) }
    var saved by remember { mutableStateOf(store.saved) }
    return saved to { id: Int -> store.toggle(id).also { saved = store.saved } }
}

/** Website /library — কিতাবখানা: all books, search, sort, "পরে পড়ব" shelf. */
@Composable
fun LibraryScreen(initialQuery: String, initialSortByName: Boolean, initialSaved: Boolean) {
    val site = app().site
    val nav = nav()
    val toast = rememberToast()
    val focus = LocalFocusManager.current
    var input by rememberSaveable { mutableStateOf(initialQuery) }
    var query by rememberSaveable { mutableStateOf(initialQuery.trim().take(80)) }
    var sortByName by rememberSaveable { mutableStateOf(initialSortByName) }
    var savedView by rememberSaveable { mutableStateOf(initialSaved) }
    val (saved, toggleSaved) = rememberSavedBooks()

    val catalogue = rememberLoader(Unit) { PagesLibrary.catalogue(site) }

    // Search results come from the website (same matching as the site), page by page.
    val results = remember(query, sortByName) { mutableStateListOf<LibraryBookSummary>() }
    var total by remember(query, sortByName) { mutableIntStateOf(0) }
    var pages by remember(query, sortByName) { mutableIntStateOf(0) }
    var loaded by remember(query, sortByName) { mutableIntStateOf(0) }
    var searching by remember(query, sortByName) { mutableStateOf(false) }
    var searchError by remember(query, sortByName) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun loadMore() {
        if (query.isEmpty() || searching || (pages in 1..loaded)) return
        searching = true
        searchError = null
        scope.launch {
            try {
                val page = PagesLibrary.search(site, query, sortByName, loaded + 1)
                results += page.books.filter { b -> results.none { it.id == b.id } }
                total = page.total
                pages = page.pages
                loaded += 1
            } catch (e: Exception) {
                searchError = e.toFailed().message
            } finally {
                searching = false
            }
        }
    }
    LaunchedEffect(query, sortByName) { if (query.isNotEmpty()) loadMore() }

    val submit = {
        query = input.trim().take(80)
        savedView = false
        focus.clearFocus()
    }

    Scaffold(topBar = { AppTopBar("কিতাবখানা", subtitle = "বাংলা ইসলামি পাঠাগার", onBack = { nav.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(catalogue) { all ->
                val gridState = rememberLazyGridState()
                val shown: List<LibraryBookSummary> = when {
                    savedView -> all.associateBy { it.id }.let { byId -> saved.mapNotNull { byId[it] } }
                    query.isNotEmpty() -> results
                    sortByName -> remember(all) { val c = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("bn")); all.sortedWith { a, b -> c.compare(a.title, b.title) } }
                    else -> all
                }
                // Infinite scroll for search results.
                LaunchedEffect(gridState, query) {
                    snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                        .distinctUntilChanged()
                        .collect { last -> if (query.isNotEmpty() && !savedView && last >= gridState.layoutInfo.totalItemsCount - 4) loadMore() }
                }
                PullToRefreshBox(isRefreshing = catalogue.refreshing, onRefresh = { catalogue.refresh() }, modifier = Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        state = gridState,
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        full {
                            LibraryHero(all.size, input, { input = it }, onSearch = submit)
                        }
                        full {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    SegmentedButton(selected = !savedView, onClick = { savedView = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("সব বই") }
                                    SegmentedButton(selected = savedView, onClick = { savedView = true }, shape = SegmentedButtonDefaults.itemShape(1, 2), icon = {
                                        Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }) { Text("পরে পড়ব") }
                                }
                                if (!savedView) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("সাজান:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        FilterChip(selected = !sortByName, onClick = { sortByName = false }, label = { Text("নতুন") })
                                        FilterChip(selected = sortByName, onClick = { sortByName = true }, label = { Text("নাম") })
                                    }
                                }
                            }
                        }
                        if (!savedView && query.isNotEmpty()) {
                            full {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (loaded > 0) "“$query” — ${bn(total)}টি বই" else "“$query” খোঁজা হচ্ছে…",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = { input = ""; query = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("মুছুন")
                                    }
                                }
                            }
                        }
                        items(shown, key = { it.id }) { book ->
                            BookCard(book, book.id in saved, onToggleSave = {
                                toast(if (toggleSaved(book.id)) "পরে পড়ার তালিকায় রাখা হয়েছে" else "তালিকা থেকে সরানো হয়েছে")
                            }) { nav.open("pages/library/${book.id}") }
                        }
                        when {
                            savedView && shown.isEmpty() -> full {
                                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(48.dp).background(PagesGold.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = PagesGold)
                                    }
                                    PagesEmpty("এখনো কোনো বই রাখা হয়নি", "বইয়ের কোণার বুকমার্ক চিহ্নে চাপ দিন — বইটি এখানে জমা থাকবে।")
                                    Button(onClick = { savedView = false }) { Text("সব বই দেখুন") }
                                }
                            }
                            query.isNotEmpty() && searching -> full { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { com.muhasabah.app.ui.common.BrandLoader(size = 52.dp, label = null) } }
                            query.isNotEmpty() && searchError != null -> full {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Text(searchError.orEmpty(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                                    TextButton(onClick = { loadMore() }) { Text("আবার চেষ্টা করুন") }
                                }
                            }
                            !savedView && shown.isEmpty() && (query.isEmpty() || loaded > 0) -> full {
                                PagesEmpty("কোনো বই পাওয়া যায়নি", "অন্য শব্দ লিখে খুঁজে দেখুন — যেমন “নামাজ”, “তাফসীর”, “সীরাত”।")
                            }
                        }
                        full { SourceNote() }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.full(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun LibraryHero(count: Int, input: String, onInput: (String) -> Unit, onSearch: () -> Unit) {
    PagesHero {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalLibrary, contentDescription = null, tint = PagesHeroMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("বাংলা ইসলামি পাঠাগার", style = MaterialTheme.typography.labelMedium, color = PagesHeroMuted, fontWeight = FontWeight.Bold)
            }
            Text("কিতাবখানা", style = MaterialTheme.typography.headlineMedium, color = palette.onHero)
            Text("তাফসীর, হাদীস, আকীদা, ফিকহ ও সীরাতের ${bn(count)}টি বই — পড়ুন ও ডাউনলোড করুন।", style = MaterialTheme.typography.bodySmall, color = PagesHeroMuted)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                        PagesSearchField(input, onInput, "বইয়ের নাম বা লেখক…", onSearch = onSearch)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSearch,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = palette.gold, contentColor = palette.onGold),
                ) { Text("খুঁজুন", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SourceNote() {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text("উৎস: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "IslamHouse.com",
            Modifier.clickable { pagesOpenExternal(context, PagesLibrary.SOURCE_URL) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BookCard(book: LibraryBookSummary, isSaved: Boolean, onToggleSave: () -> Unit, onClick: () -> Unit) {
    Column(Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Box {
            BookCover(book.id, book.title, book.cover, large = false)
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(36.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                    .clickable(onClick = onToggleSave),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (isSaved) "পরে পড়ার তালিকা থেকে সরান" else "পরে পড়ব",
                    tint = if (isSaved) PagesGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        OwnText(book.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (book.authors.isNotEmpty()) {
            Text(book.authors.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (book.size.isNotEmpty()) Text("PDF • ${bn(book.size)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Publisher cover, or a generated cloth-bound cover (category hue, spine, gilt frame, title) like the website. */
@Composable
private fun BookCover(id: Int, title: String, cover: String?, large: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    val hue = categoryColor(COVER_HUES[id % COVER_HUES.size])
    val generated: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(lerpColor(hue, Color.White, 0.08f), hue, lerpColor(hue, Color.Black, 0.45f))),
            ),
        ) {
            Box(Modifier.fillMaxSize().padding(start = 16.dp, top = 10.dp, end = 10.dp, bottom = 10.dp).border(1.dp, PagesGoldSoft.copy(alpha = 0.55f), RoundedCornerShape(6.dp)))
            Box(Modifier.fillMaxSize().width(10.dp).background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent))))
            Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(0.25f))
                Text("✦", color = PagesGoldSoft.copy(alpha = 0.9f), fontSize = if (large) 28.sp else 16.sp)
                Text(
                    title,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth(0.33f).height(1.dp).background(PagesGoldSoft.copy(alpha = 0.6f)))
            }
        }
    }
    Box(modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
        if (cover != null) PagesRemoteImage(cover, Modifier.fillMaxSize(), maxWidthPx = if (large) 900 else 420, placeholder = generated) else generated()
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** Website /library/[id] — one book: read / download / save / share, files, description, more books. */
@Composable
fun LibraryBookScreen(id: Int) {
    val site = app().site
    val nav = nav()
    val context = LocalContext.current
    val toast = rememberToast()
    val loader = rememberLoader(id) { PagesLibrary.book(site, id) }
    val (saved, toggleSaved) = rememberSavedBooks()

    Scaffold(topBar = { AppTopBar("কিতাবখানা", onBack = { nav.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { book ->
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    full { BookHeader(book, isSaved = book.id in saved, onToggleSave = {
                        toast(if (toggleSaved(book.id)) "পরে পড়ার তালিকায় রাখা হয়েছে" else "তালিকা থেকে সরানো হয়েছে")
                    }, onShare = {
                        pagesShare(context, book.title, "${book.title} — কিতাবখানা\n${siteUrl("/library/${book.id}")}")
                    }) }
                    if (book.more.isNotEmpty()) {
                        full { Text("আরও বই", style = MaterialTheme.typography.titleLarge) }
                        items(book.more, key = { it.id }) { b ->
                            BookCard(b, b.id in saved, onToggleSave = {
                                toast(if (toggleSaved(b.id)) "পরে পড়ার তালিকায় রাখা হয়েছে" else "তালিকা থেকে সরানো হয়েছে")
                            }) { nav.open("pages/library/${b.id}") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookHeader(book: LibraryBookDetail, isSaved: Boolean, onToggleSave: () -> Unit, onShare: () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BookCover(book.id, book.title, book.cover, large = true, modifier = Modifier.width(180.dp))
        }
        OwnText(book.title, style = MaterialTheme.typography.headlineSmall)
        if (book.contributors.isNotEmpty()) {
            Column { book.contributors.forEach { (label, names) -> PagesLabelValue(label, names) } }
        }
        val read = book.readUrl
        if (read != null) {
            Button(onClick = { pagesOpenExternal(context, read) }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("পড়ুন", fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pagesDownload(context, read, book.title) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ডাউনলোড")
                }
                OutlinedButton(onClick = onToggleSave, modifier = Modifier.weight(1f)) {
                    Icon(if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (isSaved) PagesGold else androidx.compose.material3.LocalContentColor.current)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isSaved) "তালিকায় আছে" else "পরে পড়ব")
                }
            }
        } else {
            OutlinedButton(onClick = onToggleSave, modifier = Modifier.fillMaxWidth()) { Text(if (isSaved) "তালিকায় আছে" else "পরে পড়ব") }
        }
        TextButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("শেয়ার")
        }
        if (book.files.isNotEmpty()) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                book.files.forEach { f ->
                    AssistChip(
                        onClick = { pagesOpenExternal(context, f.url) },
                        label = { Text(f.ext + if (f.size.isNotEmpty()) " • ${bn(f.size)}" else "") },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
        if (book.description.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("বইটি সম্পর্কে", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                Text(book.description, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 30.sp))
            }
        }
        SourceNote()
    }
}
