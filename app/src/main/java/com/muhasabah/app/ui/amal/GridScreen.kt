package com.muhasabah.app.ui.amal

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.AMAL_GRID_RANGES
import com.muhasabah.app.data.site.AmalCellState
import com.muhasabah.app.data.site.AmalComment
import com.muhasabah.app.data.site.AmalGrid
import com.muhasabah.app.data.site.booksOn
import com.muhasabah.app.data.site.AmalGridCell
import com.muhasabah.app.data.site.AmalGridColumn
import com.muhasabah.app.data.site.AmalGridRow
import com.muhasabah.app.data.site.amalAddComment
import com.muhasabah.app.data.site.amalDeleteComment
import com.muhasabah.app.data.site.amalGridPath
import com.muhasabah.app.data.site.parseAmalGrid
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import kotlinx.coroutines.launch

/** আমলের খাতা — the website's /dashboard/amalnama/grid (day × amal report). */
@Composable
fun AmalGridScreen(initialDays: String, initialMember: String?) {
    val site = app().site
    val nav = nav()
    var days by rememberSaveable { mutableStateOf(initialDays) }
    var member by rememberSaveable { mutableStateOf(initialMember) }
    var table by rememberSaveable { mutableStateOf(true) }
    var month by rememberSaveable { mutableStateOf<String?>(null) }
    val loader = rememberLoader(days to member) { parseAmalGrid(site.page(amalGridPath(if (days == MONTH) "all" else com.muhasabah.app.data.site.amalSiteRange(days), member))) }
    val full = loader.value
    val months = remember(full) { full?.months().orEmpty() }
    val activeMonth = if (days == MONTH) month?.takeIf { it in months } ?: months.lastOrNull() else null
    val shown = remember(full, days, activeMonth) { full?.view(if (days == MONTH) activeMonth else null, last = if (days == "14") 14 else null) }
    val rangeLabel = if (days == MONTH) bn(activeMonth ?: "মাস") else AMAL_GRID_RANGES.firstOrNull { it.first == days }?.second ?: "৭ দিন"
    var printing by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            AppTopBar(
                title = loader.value?.title?.ifBlank { null } ?: "আমার আমলনামা",
                subtitle = "আমলনামা রিপোর্ট",
                onBack = nav::back,
                actions = {
                    RangePicker(days, rangeLabel) { days = it }
                    if (shown != null && shown.message == null && shown.columns.isNotEmpty()) IconButton(onClick = { printing = true }) {
                        Icon(Icons.Rounded.Print, contentDescription = "প্রিন্ট / PDF")
                    }
                    IconButton(onClick = { table = !table }) {
                        Icon(if (table) Icons.Rounded.ViewAgenda else Icons.Rounded.TableChart, contentDescription = if (table) "দিনভিত্তিক কার্ড" else "খাতা (টেবিল)")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                LoadContent(loader) { _ ->
                    if (days == MONTH) MonthChips(months, activeMonth) { month = it }
                    shown?.let { GridContent(it, table, onMember = { m -> member = m }, onChanged = loader.refresh) }
                }
            }
        }
    }
    if (printing && shown != null) PrintSheet(shown, member) { printing = false }
}

/** প্রিন্ট / PDF: A4 portrait amal khata — 7 / 14 / 30 days from any start date (empty days to fill by hand). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrintSheet(grid: AmalGrid, member: String?, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val site = app().site
    val scope = rememberCoroutineScope()
    val toast = rememberToast()
    var busy by remember { mutableStateOf(false) }
    var days by rememberSaveable { mutableStateOf(7) }
    val today = com.muhasabah.app.data.site.amalToday()
    // Opens on the last Friday, so nobody has to pick a date for the weekly khata. A longer sheet goes back whole
    // weeks from it, so this week is always on it.
    val friday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.FRIDAY))
    fun fridayStart(n: Int) = friday.minusDays(if (n <= 7) 0 else if (n <= 14) 7 else 21).toString()
    fun untilToday(n: Int) = today.minusDays(n - 1L).toString()
    var start by rememberSaveable { mutableStateOf(fridayStart(7)) }
    var picking by remember { mutableStateOf(false) }
    val startDate = java.time.LocalDate.parse(start)
    // Every saved day of this member (the shown window may not cover the chosen dates).
    val all = rememberLoader(member) { parseAmalGrid(site.page(amalGridPath("all", member))) }.value
    // Father's name, or for sisters the husband's (their choice); remembered per member on this phone.
    val female = grid.members.firstOrNull { it.id == grid.memberId }?.gender == "FEMALE" || grid.badges.any { it == "নারী" || it == "বোন" }
    val prefs = remember { context.getSharedPreferences("print_sheet", android.content.Context.MODE_PRIVATE) }
    val who = grid.memberId ?: "self"
    // ফাঁকা ছক: nothing filled in, everything is written by pen.
    var blank by rememberSaveable { mutableStateOf(false) }
    var husband by rememberSaveable { mutableStateOf(prefs.getBoolean("husband_$who", female)) }
    var relName by rememberSaveable { mutableStateOf(prefs.getString("rel_$who", "").orEmpty()) }
    val relLabel = if (female && husband) "স্বামীর নাম" else "পিতার নাম"
    fun make(image: Boolean = false, then: (java.io.File) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val source = all?.takeIf { it.rows.isNotEmpty() } ?: grid
                if (!blank) prefs.edit().putBoolean("husband_$who", husband).putString("rel_$who", relName.trim()).apply()
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { if (blank) AmalSheetPdf.buildBlank(context, source, if (female) "পিতা / স্বামীর নাম" else "পিতার নাম", image) else if (image) AmalSheetPdf.buildImage(context, source, startDate, days, relLabel to relName.trim()) else AmalSheetPdf.build(context, source, startDate, days, relLabel to relName.trim()) }
                then(file)
                onDismiss()
            } catch (e: Exception) {
                toast(if (image) "ছবি তৈরি করা যায়নি।" else "PDF তৈরি করা যায়নি।")
            } finally { busy = false }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        com.muhasabah.app.ui.common.SheetColumn(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp), spacing = 12.dp) {
            Text("আমলনামা PDF ও ছবি (A4)", style = MaterialTheme.typography.titleLarge)
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(false to "আমার আমল সহ", true to "ফাঁকা (কলমে পূরণ)").forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = blank == value,
                        onClick = { blank = value },
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, 2),
                        icon = {},
                    ) {
                        Text(
                            label,
                            maxLines = 1,
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp),
                        )
                    }
                }
            }
            if (blank) Text(
                "৭ দিনের ফাঁকা ছক, শুক্রবার থেকে বৃহস্পতিবার। তারিখ, নিজের নাম, ${if (female) "পিতা বা স্বামীর" else "পিতার"} নাম, আমল ও বইয়ের নাম — সব খালি থাকবে। প্রিন্ট করে কলম দিয়ে পূরণ করে উস্তাদজিকে দেখানো যাবে।",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            ) else {
            if (female) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !husband, onClick = { husband = false }, label = { Text("পিতার নাম") })
                FilterChip(selected = husband, onClick = { husband = true }, label = { Text("স্বামীর নাম") })
            }
            androidx.compose.material3.OutlinedTextField(
                value = relName,
                onValueChange = { relName = it.take(60) },
                label = { Text(relLabel) },
                supportingText = { Text("খালি রাখলে PDF-এ হাতে লেখার দাগ থাকবে") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("কত দিনের ছক?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(7, 14, 30).forEachIndexed { i, n ->
                    SegmentedButton(
                        selected = days == n,
                        // Keep "from Friday" / "until today" when the length changes; a hand-picked date stays.
                        onClick = {
                            if (start == fridayStart(days)) start = fridayStart(n) else if (start == untilToday(days)) start = untilToday(n)
                            days = n
                        },
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, 3),
                    ) { Text("${bn(n)} দিন") }
                }
            }
            Text("কোন দিন থেকে শুরু?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("${AmalSheetPdf.dateLabel(startDate)} — ${AmalSheetPdf.dateLabel(startDate.plusDays(days - 1L))}")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = start == fridayStart(days), onClick = { start = fridayStart(days) }, label = { Text("শুক্রবার থেকে") })
                FilterChip(selected = start == untilToday(days), onClick = { start = untilToday(days) }, label = { Text("আজ পর্যন্ত") })
                FilterChip(selected = start == today.toString(), onClick = { start = today.toString() }, label = { Text("আজ থেকে (খালি ছক)") })
            }
            Text(
                "যে দিনগুলোর আমল লেখা আছে সেগুলোতে ✓/✗ বসবে; বাকি ঘর খালি থাকবে — প্রিন্ট করে হাতে পূরণ করা যাবে। সাদা-কালো, প্রিন্টে কালি কম লাগে। উপরে তাকবীরে উলার আসল টানা দিন থাকবে।",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
            Button(onClick = { make { AmalPrint.print(context, it, if (blank) "ফাঁকা আমলনামা" else "আমলনামা ${grid.memberName}", landscape = false) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Print, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("প্রিন্ট বা PDF সেভ")
            }
            androidx.compose.material3.OutlinedButton(onClick = { make { AmalPrint.share(context, it) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("PDF শেয়ার / ডাউনলোড")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { make(image = true) { f -> if (AmalPrint.saveImageToGallery(context, f)) toast("ছবি গ্যালারিতে সেভ হয়েছে (Pictures/আমলনামা)") else AmalPrint.shareImage(context, f) } },
                    enabled = !busy, modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("ছবি সেভ")
                }
                androidx.compose.material3.OutlinedButton(onClick = { make(image = true) { AmalPrint.shareImage(context, it) } }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("ছবি শেয়ার")
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    if (picking) {
        val zone = java.time.ZoneOffset.UTC
        val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli())
        // The material date picker is always 360 dp wide: on a narrower phone it is drawn a little smaller, not cut off.
        val density = androidx.compose.ui.platform.LocalDensity.current
        val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
        val full = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics.density
        val fitted = androidx.compose.ui.unit.Density(full * (widthDp / 384f).coerceIn(0.7f, 1f), density.fontScale.coerceAtMost(1.15f))
        androidx.compose.ui.window.Dialog({ picking = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides fitted) {
                val colors = androidx.compose.material3.DatePickerDefaults.colors()
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.containerColor, modifier = Modifier.width(360.dp).padding(vertical = 8.dp)) {
                    Column {
                        androidx.compose.material3.DatePicker(state, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), colors = colors)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                            TextButton(onClick = { picking = false }) { Text("বাতিল") }
                            TextButton(onClick = {
                                state.selectedDateMillis?.let { start = java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString() }
                                picking = false
                            }) { Text("ঠিক আছে") }
                        }
                    }
                }
            }
        }
    }
}

/** Compact range selector for the top bar: "৭ দিন ▾" opens the list (৭ / ১৪ / ৩০ / ৪০ দিন, সব সময়, মাসিক). */
@Composable
private fun RangePicker(active: String, label: String, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(onClick = { open = true }, shape = RoundedCornerShape(50), color = scheme.primaryContainer) {
            Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (active == MONTH) "মাসিক" else label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "সময়সীমা", tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (AMAL_GRID_RANGES + (MONTH to "মাসিক")).forEach { (key, text) ->
                DropdownMenuItem(
                    text = { Text(text, fontWeight = if (key == active) FontWeight.Bold else FontWeight.Normal, color = if (key == active) scheme.primary else scheme.onSurface) },
                    leadingIcon = if (key == MONTH) ({ Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }) else null,
                    onClick = { open = false; onPick(key) },
                )
            }
        }
    }
}

private const val MONTH = "month"

/** "ডিসেম্বর ২০২৬" for a column (its full label is "<day> <month> <year> …"). */
private fun AmalGridColumn.monthLabel(): String = fullLabel.split(' ').let { w -> listOfNotNull(w.getOrNull(1), w.getOrNull(2)).joinToString(" ") }

private fun AmalGrid.months(): List<String> = columns.map { it.monthLabel() }.filter { it.isNotBlank() }.distinct()

@Composable
private fun MonthChips(months: List<String>, active: String?, onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        months.forEach { m ->
            FilterChip(
                selected = m == active,
                onClick = { onPick(m) },
                label = { Text(bn(m)) },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
        }
    }
}

/** Kind of amal row, for ordering: daily first, then Friday-only, then ones that fall on particular dates. */
private enum class RowKind { DAILY, FRIDAY, DATED }

private fun AmalGrid.rowKind(row: AmalGridRow): RowKind {
    val active = row.cells.indices.filter { row.cells[it].state != AmalCellState.OFF_DAY }
    if (columns.size < 2 || active.size == columns.size) return RowKind.DAILY
    if (active.isNotEmpty() && active.all { columns.getOrNull(it)?.isFriday == true }) return RowKind.FRIDAY
    return if (active.size * 2 < columns.size) RowKind.DATED else RowKind.DAILY
}

/** Friday-only amal: on the blank sheet its other days are gray. */
internal fun AmalGrid.fridayOnly(row: AmalGridRow): Boolean = rowKind(row) == RowKind.FRIDAY

/** Takbir-e-ula / awwal-waqt rows (one per waqt) get their own tint in the table. */
internal fun AmalGridRow.isTakbir() = "তাকবীর" in title || "উলা" in title || "আউয়াল" in title

/** True when a takbir-e-ula / awwal-waqt row is marked missed (✗) on day column [col]: its header turns red. */
internal fun AmalGrid.takbirMissed(col: Int): Boolean =
    rows.any { it.isTakbir() && it.cells.getOrNull(col)?.state == AmalCellState.MISSED }

/**
 * The grid as shown: columns limited to [month] (null = all), Friday / date-specific amal moved to the
 * bottom, per-row miss counts and the top-3 most-missed list recomputed for the visible days.
 */
private fun AmalGrid.view(month: String?, last: Int? = null): AmalGrid {
    val keep = columns.indices.filter { month == null || columns[it].monthLabel() == month }.let { k -> if (last != null) k.takeLast(last) else k }
    val cols = keep.map { columns[it] }
    val rows = rows.map { row ->
        val cells = keep.map { row.cells.getOrElse(it) { AmalGridCell(AmalCellState.OFF_DAY, "", null) } }
        row.copy(
            cells = cells,
            missedCount = cells.count { it.state == AmalCellState.MISSED },
            anyDone = cells.any { it.state == AmalCellState.DONE || it.state == AmalCellState.PARTIAL },
        )
    }
    val g = copy(columns = cols, rows = rows)
    val sorted = rows.withIndex().sortedWith(compareBy({ g.rowKind(it.value).ordinal }, { it.index })).map { it.value }
    val pct = cols.mapNotNull { it.percent }
    return g.copy(
        rows = sorted,
        totalPercent = if ((month == null && last == null) || pct.isEmpty()) totalPercent else bn(pct.sum() / pct.size) + "%",
        topMissed = rows.filter { it.missedCount > 0 }.sortedByDescending { it.missedCount }.take(3).map { it.title to bn(it.missedCount) + " বার" },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GridContent(grid: AmalGrid, table: Boolean, onMember: (String) -> Unit, onChanged: () -> Unit) {
    val nav = nav()
    // Another member's grid (staff) opens that member's day detail; own grid opens own days.
    val otherMember = if (grid.isSelf) null else grid.memberId
    val openDay = rememberAmalDayOpener(otherMember)
    val side = Modifier.padding(horizontal = 16.dp)
    LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // ভাই / বোন is already next to the name in the picker: no separate পুরুষ / নারী tag.
        val badges = grid.badges.filter { it != "পুরুষ" && it != "নারী" && it != "ভাই" && it != "বোন" }
        if (badges.isNotEmpty()) item {
            Column(side, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    badges.forEach { AmalBadge(it, if (it.contains("উস্তাদ")) AmalGold else if (it == "নারী") AmalFemale else MaterialTheme.colorScheme.primary) }
                }
            }
        }
        if (grid.warning != null) item {
            Surface(side, color = AmalWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(12.dp)) {
                    Icon(Icons.Rounded.GppMaybe, contentDescription = null, tint = AmalWarning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(grid.warning, style = MaterialTheme.typography.bodySmall, color = AmalWarning, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (grid.members.isNotEmpty()) item { Box(side) { MemberPicker(grid, onMember) } }
        grid.streak?.let { st -> if (grid.message == null) item { Box(side) { StreakCard(st) } } }
        if (grid.message != null) {
            item { Box(side) { AmalEmpty(grid.message.substringBefore('\n'), grid.message.substringAfter('\n', "").ifBlank { null }) } }
            return@LazyColumn
        }
        item { Box(side) { SummaryCard(grid) } }
        if (grid.columns.isEmpty()) {
            item { Box(side) { AmalEmpty("এই সময়ে কোনো দিন নেই", null) } }
        } else if (table) {
            item { GridTable(grid, openDay) }
        } else {
            items(grid.columns.indices.reversed().toList(), key = { grid.columns[it].key }) { i -> Box(side) { DayCard(grid, i) { openDay(grid.columns[i].key) } } }
        }
        // দ্বীনি বই: the books read on the days shown.
        val books = grid.booksOn(grid.columns.indices)
        if (books.isNotEmpty()) item {
            Box(side) {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("এই দিনগুলোতে পড়া দ্বীনি বই", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(books.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (grid.columns.isNotEmpty() && table) item { Box(side) { Legend() } }
        grid.truncatedNote?.let { note ->
            item { Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = side.fillMaxWidth()) }
        }
        if (grid.showComments) item { Box(side) { CommentsSection(grid, onChanged) } }
        if (grid.isSelf) item {
            Button(onClick = { nav.openSite("/dashboard/amalnama") }, modifier = side.fillMaxWidth()) {
                Icon(Icons.Rounded.EditNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("আজকের আমলনামা")
            }
        }
    }
}

/** Staff only: jump to any member's grid. */
@Composable
private fun MemberPicker(grid: AmalGrid, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = grid.members.firstOrNull { it.id == grid.selectedMemberId }
    fun label(name: String, gender: String) = name + when (gender) { "FEMALE" -> " (বোন)"; "MALE" -> " (ভাই)"; else -> "" }
    Box {
        SectionCard(onClick = { open = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(selected?.let { label(it.name, it.gender) } ?: "সদস্য নির্বাচন", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            grid.members.forEach { m ->
                DropdownMenuItem(text = { Text(label(m.name, m.gender)) }, onClick = { open = false; onPick(m.id) })
            }
        }
    }
}

@Composable
private fun SummaryCard(grid: AmalGrid) {
    var open by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val none = grid.topMissed.isEmpty()
    Surface(
        onClick = { if (!none) open = !open },
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (none) {
                    Text("কোনো আমল মিস হয়নি — আলহামদুলিল্লাহ!", style = MaterialTheme.typography.labelLarge, color = AmalSuccess, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                } else {
                    Text("সবচেয়ে বেশি মিস", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(6.dp))
                    AmalBadge(bn(grid.topMissed.size), AmalDanger)
                    Spacer(Modifier.weight(1f))
                }
                Text("সম্পন্নতা " + grid.totalPercent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.primary)
                if (!none) Icon(
                    Icons.Rounded.ArrowDropDown,
                    contentDescription = if (open) "বন্ধ করুন" else "দেখুন",
                    modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = if (open) 180f else 0f },
                )
            }
            if (open) Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                grid.topMissed.forEachIndexed { i, (title, count) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bn(i + 1) + ".", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.width(22.dp))
                        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        AmalBadge(count, AmalDanger)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            AmalCellState.DONE to "✓", AmalCellState.PARTIAL to "৩", AmalCellState.MISSED to "✗",
            AmalCellState.EXEMPT to "—", AmalCellState.NO_ENTRY to "·", AmalCellState.OFF_DAY to "",
        ).forEach { (state, mark) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).background(cellBackground(state))
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(mark, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cellColor(state)) }
                Spacer(Modifier.width(4.dp))
                Text(cellLabel(state), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun cellBackground(state: AmalCellState): Color =
    // Not due that day (e.g. a Friday amal on other days): plain gray.
    if (state == AmalCellState.OFF_DAY) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f) else cellColor(state).copy(alpha = 0.14f)

private val NAME_W = 132.dp
private val DAY_W = 46.dp
// Row heights follow the phone's text size, so large text is not cut.
private val grow: Float @Composable get() = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
private val HEAD_H @Composable get() = 58.dp * grow
// Short rows so more amals fit on a phone screen (2 lines of the 11 sp name fit).
private val ROW_H @Composable get() = 36.dp * grow
private val FOOT_H @Composable get() = 36.dp * grow

/** Paper-style grid: amal names fixed on the left, days scroll sideways (newest visible first). */
@Composable
private fun GridTable(grid: AmalGrid, onDay: (String) -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val rowState = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, grid.columns.size - 4))
    val takbirTint = MaterialTheme.colorScheme.tertiary
    Surface(shape = androidx.compose.ui.graphics.RectangleShape, color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, line)) {
        Row {
            Column(Modifier.width(NAME_W)) {
                Box(Modifier.fillMaxWidth().height(HEAD_H).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                    Column {
                        Text("আমল", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text(grid.memberName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                grid.rows.forEach { row ->
                    val takbir = row.isTakbir()
                    Column(
                        Modifier.fillMaxWidth().height(ROW_H)
                            .background(if (takbir) takbirTint.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                            .border(0.25.dp, line)
                            .then(if (takbir) Modifier.drawLeftBar(takbirTint) else Modifier)
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        // Only the amal's name: points / targets are worked out on the server and not shown here.
                        com.muhasabah.app.ui.common.OwnText(row.title, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = if (takbir) takbirTint else MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(Modifier.fillMaxWidth().height(FOOT_H).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                    Text("দিনের সম্পন্নতা", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LazyRow(state = rowState, modifier = Modifier.weight(1f)) {
                items(grid.columns.size, key = { grid.columns[it].key }) { i ->
                    val col = grid.columns[i]
                    val month = col.fullLabel.split(' ').getOrNull(1)
                    val prevMonth = grid.columns.getOrNull(i - 1)?.fullLabel?.split(' ')?.getOrNull(1)
                    DayColumn(col, if (month != prevMonth) month else null, grid.rows.map { it.cells.getOrNull(i) }, grid.rows.map { it.isTakbir() }, grid.takbirMissed(i)) { onDay(col.key) }
                }
                item(key = "total") {
                    Column(Modifier.width(52.dp)) {
                        Box(Modifier.fillMaxWidth().height(HEAD_H).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            Text("মিস", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                        grid.rows.forEach { row ->
                            Box(Modifier.fillMaxWidth().height(ROW_H).border(0.25.dp, line), contentAlignment = Alignment.Center) {
                                when {
                                    row.missedCount > 0 -> AmalBadge(bn(row.missedCount), AmalDanger)
                                    row.anyDone -> Text("✓", color = AmalSuccess, fontWeight = FontWeight.Bold)
                                    else -> Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(FOOT_H).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            Text(grid.totalPercent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** A 3 dp accent bar on the left edge of a row label. */
private fun Modifier.drawLeftBar(color: androidx.compose.ui.graphics.Color) = drawBehind { drawRect(color, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) }

@Composable
private fun DayColumn(col: AmalGridColumn, month: String?, cells: List<AmalGridCell?>, takbirRows: List<Boolean>, takbirMissed: Boolean, onClick: () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val headBg = when {
        // Takbir-e-ula missed that day: the date header is tinted red so it stands out at a glance.
        takbirMissed -> AmalDanger.copy(alpha = 0.22f)
        col.isPeriodDay -> AmalFemale.copy(alpha = 0.14f)
        col.isToday -> AmalGold.copy(alpha = 0.2f)
        col.isFriday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
        else -> MaterialTheme.colorScheme.surface
    }
    Column(Modifier.width(DAY_W)) {
        Column(
            Modifier.fillMaxWidth().height(HEAD_H).background(headBg).border(0.25.dp, line).clickable(onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(month.orEmpty(), fontSize = 8.sp, lineHeight = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Clip)
            Text(col.dayNumber, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (takbirMissed) AmalDanger else if (col.isToday) AmalGold else MaterialTheme.colorScheme.onSurface)
            Text(col.weekday, fontSize = 9.sp, lineHeight = 11.sp, color = if (takbirMissed) AmalDanger else if (col.isFriday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cells.forEachIndexed { r, cell ->
            val state = cell?.state ?: AmalCellState.OFF_DAY
            // A missed takbir-e-ula gets a darker red than other misses, so it stands out.
            val bg = if (state == AmalCellState.MISSED && takbirRows.getOrElse(r) { false }) AmalDanger.copy(alpha = 0.38f) else cellBackground(state)
            Box(
                Modifier.fillMaxWidth().height(ROW_H).background(bg)
                    .border(0.25.dp, line).clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) { CellMark(cell) }
        }
        Box(
            Modifier.fillMaxWidth().height(FOOT_H).background(if (col.percent == null) MaterialTheme.colorScheme.surfaceVariant else percentColor(col.percent).copy(alpha = 0.14f)).border(0.25.dp, line),
            contentAlignment = Alignment.Center,
        ) {
            Text(col.percent?.let { "${bn(it)}%" } ?: "·", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = percentColor(col.percent))
        }
    }
}

@Composable
private fun CellMark(cell: AmalGridCell?) {
    when (cell?.state) {
        AmalCellState.DONE, AmalCellState.PARTIAL -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(cell.value, fontSize = 13.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = cellColor(cell.state), maxLines = 1)
            if (cell.unit != null) Text(cell.unit, fontSize = 8.sp, lineHeight = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        AmalCellState.MISSED -> Text("✗", fontWeight = FontWeight.Bold, color = AmalDanger)
        AmalCellState.EXEMPT -> Text("—", fontWeight = FontWeight.Bold, color = AmalFemale)
        AmalCellState.NO_ENTRY -> Text("·", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> Unit
    }
}

/** Phone-friendly alternative: one card per day with what was missed. */
@Composable
private fun DayCard(grid: AmalGrid, index: Int, onClick: () -> Unit) {
    val col = grid.columns[index]
    val cells = grid.rows.mapNotNull { r -> r.cells.getOrNull(index)?.let { r to it } }
    val done = cells.count { it.second.state == AmalCellState.DONE }
    val partial = cells.filter { it.second.state == AmalCellState.PARTIAL }
    val missed = cells.filter { it.second.state == AmalCellState.MISSED }
    val noEntry = cells.any { it.second.state == AmalCellState.NO_ENTRY }
    SectionCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(
                        when {
                            col.isPeriodDay -> AmalFemale.copy(alpha = 0.14f)
                            col.isToday -> AmalGold.copy(alpha = 0.2f)
                            col.isFriday -> AmalGold.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(col.dayNumber, fontWeight = FontWeight.Bold)
                        Text(col.weekday, fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(bn(col.fullLabel), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AmalProgressBar((col.percent ?: 0) / 100f, percentColor(col.percent), Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(col.percent?.let { "${bn(it)}%" } ?: "—", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (noEntry || col.percent == null) {
                Text(if (col.isPeriodDay) "শরয়ী ওজরের দিন • এন্ট্রি নেই" else "এন্ট্রি নেই", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    "সম্পন্ন ${bn(done)}" + (if (partial.isNotEmpty()) " • আংশিক ${bn(partial.size)}" else "") + " • মিস ${bn(missed.size)}" +
                        (if (col.isPeriodDay) " • শরয়ী ওজরের দিন" else ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (missed.isNotEmpty()) com.muhasabah.app.ui.common.OwnText(com.muhasabah.app.ui.common.Lang.t("মিস:") + " " + missed.joinToString(", ") { it.first.title }, style = MaterialTheme.typography.bodySmall, color = AmalDanger)
                if (partial.isNotEmpty()) Text(
                    "আংশিক: " + partial.joinToString(", ") { "${it.first.title} (${it.second.value}${it.second.unit?.let { u -> " $u" } ?: ""})" },
                    style = MaterialTheme.typography.bodySmall, color = AmalWarning,
                )
            }
        }
    }
}

/** উস্তাদজির মন্তব্য — read by members; staff can add, author/staff can delete. */
@Composable
private fun CommentsSection(grid: AmalGrid, onChanged: () -> Unit) {
    val site = app().site
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<AmalComment?>(null) }
    var busy by remember { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("উস্তাদজির মন্তব্য (${bn(grid.comments.size)})", style = MaterialTheme.typography.titleSmall)
            }
            if (grid.comments.isEmpty()) Text("এখনো কোনো মন্তব্য নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            grid.comments.forEach { c ->
                Surface(color = AmalGold.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            OwnText(c.text, style = MaterialTheme.typography.bodyMedium)
                            Text(c.meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (c.id != null) IconButton(onClick = { confirm = c }) { Icon(Icons.Rounded.Delete, contentDescription = "মন্তব্য মুছুন", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            grid.commentTarget?.let { (memberId, memberName) ->
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 1000) text = it },
                    placeholder = { Text("$memberName-কে পরামর্শ বা উৎসাহ দিন…") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        val comment = text.trim()
                        if (comment.length < 2) { toast("অন্তত ২ অক্ষরের মন্তব্য লিখুন।"); return@Button }
                        busy = true
                        scope.launch {
                            try {
                                site.amalAddComment(memberId, comment)
                                toast("$memberName-এর জন্য মন্তব্য যোগ হয়েছে।")
                                text = ""
                                onChanged()
                            } catch (e: Exception) {
                                toast(e.message ?: "মন্তব্য জমা দেওয়া যায়নি।")
                            } finally { busy = false }
                        }
                    },
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (busy) "পাঠানো হচ্ছে…" else "মন্তব্য পাঠান")
                }
            }
        }
    }
    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("মন্তব্য মুছুন") },
            text = { Text("মন্তব্যটি মুছে ফেলবেন?") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        try {
                            site.amalDeleteComment(c.id ?: return@launch)
                            toast("মন্তব্য মুছে ফেলা হয়েছে।")
                            onChanged()
                        } catch (e: Exception) {
                            toast(e.message ?: "মন্তব্য মোছা যায়নি।")
                        }
                    }
                }) { Text("মুছুন", color = AmalDanger) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("বাতিল") } },
        )
    }
}

/** The selected member's takbir-e-ula (awwal waqt) streak, highlighted above the khata. */
@Composable
private fun StreakCard(streak: com.muhasabah.app.data.site.AmalStreak) {
    val p = com.muhasabah.app.ui.theme.palette
    val scheme = MaterialTheme.colorScheme
    val label = streak.label.ifBlank { "তাকবীরে উলা" }.let { if (it.contains("তাকবীর")) "তাকবীরে উলা" else if (it.contains("আউয়াল") || it.contains("আওয়াল")) "আউয়াল ওয়াক্ত" else it }
    com.muhasabah.app.ui.common.AppCard(Modifier.fillMaxWidth(), padding = 10.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.muhasabah.app.ui.common.FlameBadge(34.dp)
                Spacer(Modifier.width(10.dp))
                Text(bn(streak.current), fontSize = 24.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, color = p.orange)
                Column(Modifier.padding(start = 6.dp).weight(1f)) {
                    Text("দিন টানা", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("সর্বোচ্চ " + bn(streak.best), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = p.orange)
                    if (streak.todayDone != null && streak.todayTotal != null) {
                        Text("আজ " + bn(streak.todayDone) + "/" + bn(streak.todayTotal), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
            if (streak.recent.isNotEmpty()) {
                // Last 14 days: orange = all five waqt, red = missed, grey = not counted.
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    streak.recent.forEach { ok ->
                        val bar = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                        Box(
                            when (ok) {
                                true -> bar.background(p.orange)
                                false -> bar.background(scheme.error.copy(alpha = 0.25f))
                                null -> bar.background(scheme.surfaceContainerHigh)
                            },
                        )
                    }
                }
            }
        }
    }
}
