package com.muhasabah.app.ui.amal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.AmalCellState
import com.muhasabah.app.data.site.AmalGrid
import com.muhasabah.app.data.site.AmalGridCell
import com.muhasabah.app.data.site.AmalGridRow
import com.muhasabah.app.data.site.amalDaysAgo
import com.muhasabah.app.data.site.amalDeleteEntry
import com.muhasabah.app.data.site.amalGridPath
import com.muhasabah.app.data.site.amalRangeFor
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

/**
 * One day's amalnama, read-only (days the website no longer lets members edit). Built from the
 * grid page's column for that day, so it shows exactly what the website's grid shows.
 */
@Composable
fun AmalDayScreen(key: String, member: String?) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader(key to member) { parseAmalGrid(site.page(amalGridPath(amalRangeFor(key), member))) }
    val title = loader.value?.columns?.firstOrNull { it.key == key }?.fullLabel?.let(::bn) ?: "দিনের আমলনামা"
    Scaffold(topBar = { AppTopBar(title = title, subtitle = loader.value?.memberName, onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { grid -> DayContent(grid, key, member, loader.refresh) }
        }
    }
}

@Composable
private fun DayContent(grid: AmalGrid, key: String, member: String?, onChanged: () -> Unit) {
    val nav = nav()
    val site = app().site
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    val index = grid.columns.indexOfFirst { it.key == key }
    if (grid.message != null || index < 0) {
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item { AmalEmpty(grid.message?.substringBefore('\n') ?: "এই দিনের তথ্য পাওয়া যায়নি", "যোগ দেওয়ার আগের দিন বা অনেক পুরোনো দিনের আমলনামা দেখানো যায় না।") }
        }
        return
    }
    val col = grid.columns[index]
    val entries = grid.rows.mapNotNull { r -> r.cells.getOrNull(index)?.takeIf { it.state != AmalCellState.OFF_DAY }?.let { r to it } }
    val noEntry = col.percent == null || entries.any { it.second.state == AmalCellState.NO_ENTRY }
    val ago = amalDaysAgo(key)
    val memberId = member ?: grid.memberId
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AmalRing(col.percent ?: 0, percentColor(col.percent), label = "সম্পন্নতা")
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(bn(col.fullLabel), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (noEntry) AmalBadge("এন্ট্রি নেই", AmalDanger) else AmalBadge("এন্ট্রি আছে", MaterialTheme.colorScheme.primary)
                            if (col.isPeriodDay) AmalBadge("শরয়ী ওজরের দিন", AmalFemale)
                            if (col.isFriday) AmalBadge("জুমাবার", AmalGold)
                        }
                        if (!noEntry) {
                            val count = { s: AmalCellState -> entries.count { it.second.state == s } }
                            Text(
                                "সম্পন্ন ${bn(count(AmalCellState.DONE))} • আংশিক ${bn(count(AmalCellState.PARTIAL))} • মিস ${bn(count(AmalCellState.MISSED))}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        // Own today / yesterday can still be filled in (website allows only these two days).
        if (member == null && grid.isSelf && (ago == 0L || ago == 1L)) item {
            Button(onClick = { nav.openSite(if (ago == 0L) "/dashboard/amalnama" else "/dashboard/amalnama?day=yesterday") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.EditNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (ago == 0L) "আজকের আমলনামা খুলুন" else "গতকালের আমলনামা খুলুন")
            }
        }
        // Staff: same edit / delete buttons as the website's grid header.
        if (col.canManage && memberId != null) item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { nav.openSite("/dashboard/amalnama?member=$memberId&date=$key") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("সম্পাদনা")
                }
                if (col.entryId != null) Button(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("মুছে ফেলুন")
                }
            }
        }
        if (noEntry) {
            item { AmalEmpty("এই দিনে কোনো এন্ট্রি নেই", "এই দিনের আমলনামা পূরণ করা হয়নি।") }
        } else {
            listOf(AmalCellState.MISSED, AmalCellState.PARTIAL, AmalCellState.DONE, AmalCellState.EXEMPT).forEach { state ->
                val group = entries.filter { it.second.state == state }
                if (group.isNotEmpty()) item(key = state.name) { StateGroup(state, group) }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("আমলনামা মুছুন") },
            text = { Text("এই দিনের আমলনামা সম্পূর্ণ মুছে ফেলবেন? পরে এটি আবার নতুন করে তৈরি করা যাবে।") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        try {
                            site.amalDeleteEntry(col.entryId ?: return@launch)
                            toast("এই দিনের আমলনামা মুছে ফেলা হয়েছে।")
                            onChanged()
                        } catch (e: Exception) {
                            toast(e.message ?: "আমলনামা মুছতে পারিনি।")
                        }
                    }
                }) { Text("মুছুন", color = AmalDanger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("বাতিল") } },
        )
    }
}

@Composable
private fun StateGroup(state: AmalCellState, rows: List<Pair<AmalGridRow, AmalGridCell>>) {
    val color = cellColor(state)
    SectionCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
                Spacer(Modifier.width(8.dp))
                Text("${cellLabel(state)} (${bn(rows.size)})", style = MaterialTheme.typography.titleSmall, color = color)
            }
            rows.forEachIndexed { i, (row, cell) ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.title, style = MaterialTheme.typography.bodyMedium)
                        if (row.note.isNotBlank()) Text(row.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    val mark = when (state) {
                        AmalCellState.DONE, AmalCellState.PARTIAL -> cell.value + (cell.unit?.let { " $it" } ?: "")
                        AmalCellState.MISSED -> "✗"
                        AmalCellState.EXEMPT -> "—"
                        else -> ""
                    }
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(mark, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
