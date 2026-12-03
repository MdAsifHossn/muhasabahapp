package com.muhasabah.app.ui.amal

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.muhasabah.app.data.site.AmalGridCell
import com.muhasabah.app.data.site.AmalGridColumn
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
    val loader = rememberLoader(days to member) { parseAmalGrid(site.page(amalGridPath(days, member))) }
    val rangeLabel = AMAL_GRID_RANGES.firstOrNull { it.first == days }?.second ?: "৭ দিন"
    Scaffold(
        topBar = {
            AppTopBar(
                title = loader.value?.title?.ifBlank { null } ?: "আমার আমলনামা",
                subtitle = "আমলনামা রিপোর্ট • $rangeLabel",
                onBack = nav::back,
                actions = {
                    IconButton(onClick = { table = !table }) {
                        Icon(if (table) Icons.Rounded.ViewAgenda else Icons.Rounded.TableChart, contentDescription = if (table) "দিনভিত্তিক কার্ড" else "খাতা (টেবিল)")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                RangeChips(days) { days = it }
                LoadContent(loader) { grid ->
                    GridContent(grid, table, onMember = { member = it }, onChanged = loader.refresh)
                }
            }
        }
    }
}

@Composable
private fun RangeChips(active: String, onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AMAL_GRID_RANGES.forEach { (key, label) ->
            FilterChip(selected = key == active, onClick = { onPick(key) }, label = { Text(label) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GridContent(grid: AmalGrid, table: Boolean, onMember: (String) -> Unit, onChanged: () -> Unit) {
    val nav = nav()
    // Another member's grid (staff) opens that member's day detail; own grid opens own days.
    val otherMember = if (grid.isSelf) null else grid.memberId
    val openDay = rememberAmalDayOpener(otherMember)
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AmalIntro("কাগজের আমলনামার মতো — প্রতিটি দিনে কোন আমল হয়েছে, কোনটি মিস হয়েছে একনজরে।")
                if (grid.badges.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    grid.badges.forEach { AmalBadge(it, if (it.contains("উস্তাদ")) AmalGold else if (it == "নারী") AmalFemale else MaterialTheme.colorScheme.primary) }
                }
            }
        }
        if (grid.warning != null) item {
            Surface(color = AmalWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(12.dp)) {
                    Icon(Icons.Rounded.GppMaybe, contentDescription = null, tint = AmalWarning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(grid.warning, style = MaterialTheme.typography.bodySmall, color = AmalWarning, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (grid.members.isNotEmpty()) item { MemberPicker(grid, onMember) }
        if (grid.message != null) {
            item { AmalEmpty(grid.message.substringBefore('\n'), grid.message.substringAfter('\n', "").ifBlank { null }) }
            return@LazyColumn
        }
        grid.streak?.let { s -> item { AmalStreakCard(s) } }
        item { SummaryCard(grid) }
        item { Legend() }
        if (grid.columns.isEmpty()) {
            item { AmalEmpty("এই সময়ে কোনো দিন নেই", null) }
        } else if (table) {
            item { GridTable(grid, openDay) }
        } else {
            items(grid.columns.indices.reversed().toList(), key = { grid.columns[it].key }) { i -> DayCard(grid, i) { openDay(grid.columns[i].key) } }
        }
        grid.truncatedNote?.let { note ->
            item { Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
        if (grid.showComments) item { CommentsSection(grid, onChanged) }
        if (grid.isSelf) item {
            Button(onClick = { nav.openSite("/dashboard/amalnama") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.EditNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("আজকের আমলনামা")
            }
        } else if (grid.memberId != null && grid.columns.any { it.canManage }) item {
            Button(onClick = { nav.openSite("/dashboard/amalnama?member=${grid.memberId}") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.EditNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("আজকের আমল সম্পাদনা")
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
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("সারসংক্ষেপ", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(grid.windowLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            grid.stats.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { s ->
                        val color = when (s.label) {
                            "মিস আমল" -> AmalDanger
                            "এন্ট্রি দেওয়া দিন" -> AmalGold
                            "এন্ট্রি নেই" -> MaterialTheme.colorScheme.onSurfaceVariant
                            "শরয়ী ওজরের দিন" -> AmalFemale
                            else -> MaterialTheme.colorScheme.primary
                        }
                        AmalStatBox(s.label, s.value, color, Modifier.weight(1f), s.note)
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("সবচেয়ে বেশি মিস", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (grid.topMissed.isEmpty()) {
                    Text("এই সময়ে কোনো আমল মিস হয়নি। আলহামদুলিল্লাহ!", color = AmalSuccess, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                } else grid.topMissed.forEach { (title, count) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
    if (state == AmalCellState.OFF_DAY) MaterialTheme.colorScheme.surface else cellColor(state).copy(alpha = 0.14f)

private val NAME_W = 118.dp
private val DAY_W = 46.dp
private val HEAD_H = 58.dp
private val ROW_H = 52.dp
private val FOOT_H = 36.dp

/** Paper-style grid: amal names fixed on the left, days scroll sideways (newest visible first). */
@Composable
private fun GridTable(grid: AmalGrid, onDay: (String) -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val rowState = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, grid.columns.size - 4))
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, line)) {
        Row {
            Column(Modifier.width(NAME_W)) {
                Box(Modifier.fillMaxWidth().height(HEAD_H).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                    Column {
                        Text("আমল", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text(grid.memberName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                grid.rows.forEach { row ->
                    Column(
                        Modifier.fillMaxWidth().height(ROW_H).border(0.25.dp, line).padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(row.title, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (row.note.isNotBlank()) Text(row.note, fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    DayColumn(col, if (month != prevMonth) month else null, grid.rows.map { it.cells.getOrNull(i) }) { onDay(col.key) }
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

@Composable
private fun DayColumn(col: AmalGridColumn, month: String?, cells: List<AmalGridCell?>, onClick: () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val headBg = when {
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
            Text(col.dayNumber, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (col.isToday) AmalGold else MaterialTheme.colorScheme.onSurface)
            Text(col.weekday, fontSize = 9.sp, lineHeight = 11.sp, color = if (col.isFriday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cells.forEach { cell ->
            val state = cell?.state ?: AmalCellState.OFF_DAY
            Box(
                Modifier.fillMaxWidth().height(ROW_H).background(cellBackground(state)).border(0.25.dp, line).clickable(onClick = onClick),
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
                    Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(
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
                if (missed.isNotEmpty()) Text("মিস: " + missed.joinToString(", ") { it.first.title }, style = MaterialTheme.typography.bodySmall, color = AmalDanger)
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
                Surface(color = AmalGold.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(c.text, style = MaterialTheme.typography.bodyMedium)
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
