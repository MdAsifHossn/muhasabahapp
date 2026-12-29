package com.muhasabah.app.ui.hadith

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.IconButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.HadithBook
import com.muhasabah.app.data.HadithEntry
import com.muhasabah.app.data.hadithNumberText
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.Load
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.quran.NumberBadge
import com.muhasabah.app.ui.theme.ArabicStyle
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.theme.AppPalette

@Composable
fun HadithBooksScreen(onOpen: (String) -> Unit) {
    val catalog = app().catalog
    val loader = rememberLoader(Unit) { catalog.hadithBooks() }
    Scaffold(topBar = { AppTopBar("হাদীস", subtitle = "কুতুবে সিত্তাহ ও অন্যান্য গ্রন্থ") }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { file ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    file.groups.forEach { group ->
                        item(key = "g-${group.id}") {
                            Column(Modifier.padding(top = 10.dp, bottom = 2.dp)) {
                                OwnText(group.title, style = MaterialTheme.typography.titleMedium)
                                group.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                        items(file.books.filter { it.group == group.id }, key = { it.id }) { book -> BookRow(book) { onOpen(book.id) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookRow(book: HadithBook, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OwnText(book.nameBn, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(book.nameAr, style = ArabicStyle.copy(fontSize = 18.sp, lineHeight = 28.sp), color = MaterialTheme.colorScheme.primary)
            }
            Text(book.compilerBn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(book.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun HadithSectionsScreen(bookId: String, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val catalog = app().catalog
    val bookLoader = rememberLoader(bookId) { catalog.hadithBooks().books.first { it.id == bookId } }
    val book = (bookLoader.state as? Load.Ready)?.value
    val loader = rememberLoader(bookId) { catalog.hadithSections(bookId) }
    var query by rememberSaveable { mutableStateOf("") }

    val allSections = (loader.state as? Load.Ready)?.value
    Scaffold(topBar = {
        AppTopBar(book?.nameBn ?: "হাদীস", subtitle = book?.compilerBn, onBack = onBack, actions = {
            if (allSections != null) HadithJumpBox { n ->
                allSections.firstOrNull { n >= it.first && n <= it.last }?.let { sec ->
                    HadithJump.book = bookId; HadithJump.pending = n
                    onOpen(sec.number); null
                } ?: "এই কিতাবে হাদীস নং ${bn(hadithNumberText(n))} পাওয়া যায়নি"
            }
        })
    }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { sections ->
                val q = query.trim().lowercase()
                val shown = if (q.isEmpty()) sections else sections.filter {
                    it.title.lowercase().contains(q) || it.nameEn.lowercase().contains(q) || bn(it.number) == q || it.number.toString() == q
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text("অধ্যায় খুঁজুন…") },
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                    items(shown, key = { it.number }) { section ->
                        SectionCard(onClick = { onOpen(section.number) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NumberBadge(section.number)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    OwnText(section.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "হাদীস ${bn(hadithNumberText(section.first))}–${bn(hadithNumberText(section.last))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HadithReaderScreen(bookId: String, section: Int, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val application = app()
    val meta = rememberLoader(bookId to section) {
        val book = application.catalog.hadithBooks().books.first { it.id == bookId }
        val sections = application.catalog.hadithSections(bookId)
        Triple(book, sections.firstOrNull { it.number == section }, sections)
    }
    val info = (meta.state as? Load.Ready)?.value
    val loader = rememberLoader(bookId to section) { application.api.hadith(bookId, section) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var highlight by rememberSaveable { mutableStateOf<Double?>(null) }

    Scaffold(
        topBar = {
            val ready = (loader.state as? Load.Ready)?.value
            AppTopBar(
                title = info?.second?.title?.let(com.muhasabah.app.ui.common.Lang::own) ?: "অধ্যায় ${bn(section)}",
                subtitle = info?.first?.nameBn,
                onBack = onBack,
                actions = {
                    if (ready != null) HadithJumpBox { n ->
                        val i = ready.hadiths.indexOfFirst { it.number == n }
                        when {
                            i >= 0 -> { highlight = n; scope.launch { listState.animateScrollToItem(i) }; null }
                            else -> info?.third.orEmpty().firstOrNull { n >= it.first && n <= it.last }?.let { other ->
                                HadithJump.book = bookId; HadithJump.pending = n
                                onOpen(other.number); null
                            } ?: "এই কিতাবে হাদীস নং ${bn(hadithNumberText(n))} পাওয়া যায়নি"
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { payload ->
                val sections = info?.third.orEmpty()
                val index = sections.indexOfFirst { it.number == section }
                // Arrived here from the number box (this chapter has that hadith): go straight to it.
                androidx.compose.runtime.LaunchedEffect(payload) {
                    val want = HadithJump.pending?.takeIf { HadithJump.book == bookId } ?: return@LaunchedEffect
                    HadithJump.pending = null
                    val i = payload.hadiths.indexOfFirst { it.number == want }
                    if (i >= 0) { highlight = want; listState.scrollToItem(i) }
                }
                LazyColumn(state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(payload.hadiths, key = { it.number }) { hadith ->
                        HadithCard(hadith, allSahih = info?.first?.allSahih == true, book = bookId, section = section, highlighted = hadith.number == highlight)
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            if (index > 0) {
                                OutlinedButton(onClick = { onOpen(sections[index - 1].number) }) {
                                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                                    Text("আগের অধ্যায়")
                                }
                            } else {
                                Spacer(Modifier)
                            }
                            if (index >= 0 && index < sections.size - 1) {
                                OutlinedButton(onClick = { onOpen(sections[index + 1].number) }) {
                                    Text("পরের অধ্যায়")
                                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Grade(val label: String, val color: Color)

private fun grade(entry: HadithEntry, allSahih: Boolean, p: AppPalette): Grade? {
    if (allSahih) return Grade("সহীহ", p.success)
    val text = entry.grades.joinToString(" ") { it.grade }.lowercase()
    return when {
        text.isBlank() -> null
        "maudu" in text || "fabricated" in text || "mawdu" in text -> Grade("জাল", p.danger)
        "da'if" in text || "daif" in text || "da`if" in text || "weak" in text -> Grade("দুর্বল", p.orange)
        "hasan" in text -> Grade("হাসান", p.warning)
        "sahih" in text -> Grade("সহীহ", p.success)
        else -> Grade(entry.grades.first().grade, p.neutral)
    }
}

@Composable
private fun HadithCard(hadith: HadithEntry, allSahih: Boolean, book: String, section: Int, highlighted: Boolean = false) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val saved by remember(book) { com.muhasabah.app.data.site.MeHadithBookmarks.all(context) }.collectAsState()
    val isSaved = saved.any { it.book == book && it.number == hadith.number }
    SectionCard(if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium) else Modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("হাদীস নং ${bn(hadithNumberText(hadith.number))}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                grade(hadith, allSahih, palette)?.let { g ->
                    Surface(shape = MaterialTheme.shapes.small, color = g.color.copy(alpha = 0.12f)) {
                        Text(g.label, color = g.color, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
                IconButton(onClick = { com.muhasabah.app.data.site.MeHadithBookmarks.toggle(context, book, section, hadith.number, hadith.text.take(140)) }) {
                    Icon(
                        if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isSaved) "বুকমার্ক সরান" else "বুকমার্ক করুন",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (hadith.arabic.isNotBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OwnText(hadith.arabic, style = ArabicStyle.copy(fontSize = 21.sp, lineHeight = 40.sp), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            hadith.narrator?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OwnText(hadith.text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** A hadith number typed in one screen, to be shown when its chapter opens. */
internal object HadithJump {
    var book: String? = null
    var pending: Double? = null
}

/** "১২৩" / "123" → 123. */
private fun hadithNumberOf(s: String): Double? =
    s.trim().map { ch -> if (ch in '০'..'৯') '0' + (ch - '০') else ch }.joinToString("").toDoubleOrNull()

/**
 * Small "হাদীস নং" box in the top bar (opposite the back button, so it stays while the hadiths scroll): type a
 * number and go straight to that hadith. [go] returns a message to show when the number is not there, else null.
 */
@Composable
private fun HadithJumpBox(go: (Double) -> String?) {
    var value by rememberSaveable { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val c = MaterialTheme.colorScheme
    fun submit() {
        val n = hadithNumberOf(value)
        val error = if (n == null) "সঠিক নম্বর লিখুন" else go(n)
        if (error == null) focus.clearFocus()
        else android.widget.Toast.makeText(context, com.muhasabah.app.ui.common.Lang.t(error), android.widget.Toast.LENGTH_SHORT).show()
    }
    Row(
        Modifier
            .padding(end = 10.dp)
            .height(42.dp)
            .width(128.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(c.surfaceContainerHigh)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = { v -> value = v.filter { it.isDigit() || it == '.' }.take(7) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                imeAction = androidx.compose.ui.text.input.ImeAction.Go,
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { submit() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text("হাদীস নং", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1)
                    inner()
                }
            },
        )
        androidx.compose.material3.IconButton(onClick = { submit() }, enabled = value.isNotBlank(), modifier = Modifier.size(42.dp)) {
            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "যান", tint = if (value.isNotBlank()) c.primary else c.onSurfaceVariant)
        }
    }
}
