package com.muhasabah.app.ui.me

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.ME_BOOKS_PATH
import com.muhasabah.app.data.site.ME_BOOK_STATUSES
import com.muhasabah.app.data.site.MeBook
import com.muhasabah.app.data.site.MeBooks
import com.muhasabah.app.data.site.meAddReadingLog
import com.muhasabah.app.data.site.meBookStatusLabel
import com.muhasabah.app.data.site.meCreateBook
import com.muhasabah.app.data.site.meDeleteBook
import com.muhasabah.app.data.site.meUpdateBookStatus
import com.muhasabah.app.data.site.parseMeBooks
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import kotlinx.coroutines.launch
import com.muhasabah.app.ui.theme.palette

/** The website's /dashboard/books — দ্বীনি বই (reading tracker). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeBooksScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader(Unit) { parseMeBooks(site.page(ME_BOOKS_PATH)) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { AppTopBar("দ্বীনি বই", subtitle = "পাঠরত বই ও প্রতিদিনের পড়ার অগ্রগতি", onBack = nav::back) },
        floatingActionButton = {
            // The empty list has its own button in the middle.
            if (loader.value?.books?.isNotEmpty() == true) {
                ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("নতুন বই") })
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { data ->
                PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.fillMaxSize()) {
                    LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MeStat("মোট বই", bn(data.totalBooks), Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.MenuBook)
                                MeStat("পড়ছি", bn(data.reading), Modifier.weight(1f))
                                MeStat("মোট পৃষ্ঠা", bn(data.totalPages), Modifier.weight(1f))
                            }
                        }
                        if (data.books.isEmpty()) {
                            item {
                                MeEmpty(Icons.Rounded.Bookmarks, "এখনো কোনো বই যোগ করা হয়নি", "নতুন বই ফর্ম থেকে প্রথম বইটি যোগ করুন।") {
                                    Button(onClick = { adding = true }) { Text("নতুন বই") }
                                }
                            }
                        }
                        items(data.books, key = { it.id }) { book -> BookCard(book, data, loader.refresh) }
                    }
                }
                if (adding) NewBookSheet(data, onDismiss = { adding = false }, onSaved = { adding = false; loader.refresh() })
            }
        }
    }
}

@Composable
private fun statusColors(status: String): Pair<Color, Color> = when (status) {
    "READING" -> palette.info.copy(alpha = 0.16f) to palette.info
    "COMPLETED" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    "PAUSED" -> palette.warning.copy(alpha = 0.16f) to palette.warning
    else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookCard(book: MeBook, data: MeBooks, onChanged: () -> Unit) {
    val client = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var pages by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun run(key: String, success: String, block: suspend () -> Unit) {
        busy = key
        scope.launch {
            try {
                block()
                toast(success)
                onChanged()
            } catch (e: Exception) {
                toast(e.meMessage("দুঃখিত, কোনো একটি সমস্যা হয়েছে।"))
            } finally { busy = null }
        }
    }

    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    OwnText(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        (book.author ?: "লেখক উল্লেখ নেই") + (book.publisher?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val (bg, fg) = statusColors(book.status)
                MeBadge(meBookStatusLabel(book.status), bg, fg)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "পড়া হয়েছে ${bn(book.pagesRead)}" + (book.totalPages?.let { " / ${bn(it)}" } ?: "") + " পৃষ্ঠা",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    book.percent?.let { Text("${bn(it)}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                }
                book.percent?.let { p ->
                    LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)))
                }
            }
            // addReadingLog
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pages,
                        onValueChange = { pages = it.filter(Char::isDigit).take(5) },
                        placeholder = { Text("পৃষ্ঠা") },
                        label = { Text("আজ পড়া পৃষ্ঠা") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if ((pages.toIntOrNull() ?: 0) < 1) { toast("পাঠের তথ্য সঠিক নয়।"); return@Button }
                            run("log", "পাঠ যোগ হয়েছে।") {
                                meAddReadingLog(client, data, book.id, pages, note.trim())
                                pages = ""; note = ""
                            }
                        },
                        enabled = busy == null,
                        modifier = Modifier.heightIn(min = 52.dp),
                    ) { if (busy == "log") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text("যোগ") }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    placeholder = { Text("নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            book.lastRead?.let {
                Text("শেষ পাঠ: " + it.map { c -> if (c in '0'..'9') "০১২৩৪৫৬৭৮৯"[c - '0'] else c }.joinToString(""), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ME_BOOK_STATUSES.filter { it.first != book.status }.forEach { (status, label) ->
                        OutlinedButton(
                            onClick = { run("status-$status", "অবস্থা পরিবর্তন হয়েছে।") { meUpdateBookStatus(client, data, book.id, status) } },
                            enabled = busy == null,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 36.dp),
                        ) {
                            if (busy == "status-$status") CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp) else Text(label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                IconButton(onClick = { confirmDelete = true }, enabled = busy == null) {
                    if (busy == "delete") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.Delete, contentDescription = "বই মুছুন", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("বই মুছবেন?") },
            text = { Text("“${book.title}” ও এর সব পাঠের হিসাব মুছে যাবে। এটি ফেরানো যাবে না।") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    run("delete", "বই মুছে ফেলা হয়েছে।") { meDeleteBook(client, data, book.id) }
                }) { Text("মুছুন", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("বাতিল") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewBookSheet(data: MeBooks, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val client = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var publisher by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("READING") }
    var busy by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).imePadding().navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("নতুন বই", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(title, { title = it.take(180) }, label = { Text("বইয়ের নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(author, { author = it.take(120) }, label = { Text("লেখক") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(publisher, { publisher = it.take(120) }, label = { Text("প্রকাশনী") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    total, { total = it.filter(Char::isDigit).take(6) },
                    label = { Text("মোট পৃষ্ঠা") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = it }, modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = com.muhasabah.app.ui.common.Lang.t(meBookStatusLabel(status)),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("অবস্থা") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menu) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        ME_BOOK_STATUSES.forEach { (value, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { status = value; menu = false })
                        }
                    }
                }
            }
            Button(
                onClick = {
                    if (title.trim().length < 2) { toast("বইয়ের তথ্য সঠিক নয়।"); return@Button }
                    busy = true
                    scope.launch {
                        try {
                            meCreateBook(client, data, title.trim(), author.trim(), publisher.trim(), total, status)
                            toast("বই যোগ হয়েছে।")
                            onSaved()
                        } catch (e: Exception) {
                            toast(e.meMessage("দুঃখিত, কোনো একটি সমস্যা হয়েছে।"))
                        } finally { busy = false }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) { if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text("বই যোগ করুন") }
        }
    }
}
