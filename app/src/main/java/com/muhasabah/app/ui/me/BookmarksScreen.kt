package com.muhasabah.app.ui.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.MeHadithBookmarks
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav

/** The website's /dashboard/hadith/bookmarks — সংরক্ষিত হাদীস (kept on this device, like the site). */
@Composable
fun MeBookmarksScreen() {
    val context = LocalContext.current
    val catalog = app().catalog
    val nav = nav()
    val bookmarks by remember { MeHadithBookmarks.all(context) }.collectAsState()
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) {
        names = runCatching { catalog.hadithBooks().books.associate { it.id to it.nameBn } }.getOrDefault(emptyMap())
    }

    Scaffold(topBar = { AppTopBar("সংরক্ষিত হাদীস", subtitle = "আপনার বুকমার্ক করা হাদীস — এই ডিভাইসে", onBack = nav::back) }) { padding ->
        if (bookmarks.isEmpty()) {
            Column(Modifier.padding(padding).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                MeEmpty(Icons.Rounded.Bookmark, "এখনও কোনো হাদীস সংরক্ষণ করেননি", "পড়ার সময় হাদীসের নিচে “বুকমার্ক” চাপুন — এখানে জমা থাকবে (এই ডিভাইসে)।") {
                    Button(onClick = { nav.openSite("/dashboard/hadith") }) { Text("লাইব্রেরিতে যান") }
                }
            }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(bookmarks, key = { "${it.book}-${it.number}" }) { item ->
                SectionCard(onClick = { nav.openSite("/dashboard/hadith/${item.book}/${item.section}") }) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MeBadge(bn(com.muhasabah.app.data.hadithNumberText(item.number)), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(names[item.book] ?: item.book, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                            if (item.preview.isNotBlank()) {
                                Text(item.preview, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                        IconButton(onClick = { MeHadithBookmarks.toggle(context, item.book, item.section, item.number, item.preview) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "বুকমার্ক সরান", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
