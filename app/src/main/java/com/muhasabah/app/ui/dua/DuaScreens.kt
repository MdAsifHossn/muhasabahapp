package com.muhasabah.app.ui.dua

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.Dua
import com.muhasabah.app.data.DuaChapter
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.Load
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.quran.NumberBadge
import com.muhasabah.app.ui.theme.ArabicStyle

private fun searchText(chapter: DuaChapter) = buildString {
    append(chapter.title)
    chapter.duas.forEach { d -> append(' ').append(d.title).append(' ').append(d.tags) }
}.lowercase()

@Composable
fun DuaBooksScreen(onOpen: (Int) -> Unit, onOpenChapter: (String) -> Unit) {
    val catalog = app().catalog
    val loader = rememberLoader(Unit) { catalog.duas() }
    var query by rememberSaveable { mutableStateOf("") }

    Scaffold(topBar = { AppTopBar("দোয়া ও যিকির", subtitle = "হিসনুল মুসলিম ও কুরআনের দোয়া") }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { catalog ->
                val q = query.trim().lowercase()
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text("দোয়া খুঁজুন… (যেমন: ঘুম, সফর)") },
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                    if (q.isEmpty()) {
                        items(catalog.books, key = { it.id }) { book ->
                            SectionCard(onClick = { onOpen(book.id) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(book.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${bn(book.chapterCount)} পরিচ্ছেদ · ${bn(book.duaCount)} দোয়া",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val found = catalog.chapters.filter { searchText(it).contains(q) }
                        if (found.isEmpty()) {
                            item { Text("কিছু পাওয়া যায়নি", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
                        }
                        items(found, key = { it.id }) { chapter -> ChapterRow(chapter) { onOpenChapter(chapter.id) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterRow(chapter: DuaChapter, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(chapter.number.coerceAtLeast(0))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(chapter.title, style = MaterialTheme.typography.titleSmall)
                Text("${bn(chapter.duas.size)}টি দোয়া", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DuaChaptersScreen(bookId: Int, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val catalog = app().catalog
    val loader = rememberLoader(bookId) { catalog.duas().let { c -> c.books.first { it.id == bookId } to c.chapters.filter { it.bookId == bookId } } }
    val title = (loader.state as? Load.Ready)?.value?.first?.title ?: "দোয়া"
    Scaffold(topBar = { AppTopBar(title, onBack = onBack) }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { (_, chapters) ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chapters, key = { it.id }) { chapter -> ChapterRow(chapter) { onOpen(chapter.id) } }
                }
            }
        }
    }
}

@Composable
fun DuaChapterScreen(chapterId: String, onBack: () -> Unit) {
    val catalog = app().catalog
    val loader = rememberLoader(chapterId) { catalog.duas().let { c -> c.chapters.first { it.id == chapterId } to c.books.firstOrNull { b -> b.id == c.chapters.first { it.id == chapterId }.bookId } } }
    val ready = (loader.state as? Load.Ready)?.value
    Scaffold(topBar = { AppTopBar(ready?.first?.title ?: "দোয়া", subtitle = ready?.second?.title, onBack = onBack) }) { padding ->
        Box(Modifier.padding(padding)) {
            LoadContent(loader) { (chapter, _) ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(chapter.duas, key = { it.id }) { dua -> DuaCard(dua) }
                }
            }
        }
    }
}

@Composable
private fun DuaCard(dua: Dua) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (dua.title.isNotBlank()) Text(dua.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            dua.segments.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (s.introduction.isNotBlank()) Text(s.introduction, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (s.arabic.isNotBlank()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(s.arabic, style = ArabicStyle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
                    }
                }
                if (s.pronunciation.isNotBlank()) {
                    Text("উচ্চারণ: ${s.pronunciation}", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                }
                if (s.meaning.isNotBlank()) Text(s.meaning, style = MaterialTheme.typography.bodyLarge)
                if (s.note.isNotBlank()) Text(s.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (s.reference.isNotBlank()) Text(s.reference, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
