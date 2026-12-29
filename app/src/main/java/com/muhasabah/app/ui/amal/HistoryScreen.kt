package com.muhasabah.app.ui.amal

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.AmalHistory
import com.muhasabah.app.data.site.AmalHistoryDay
import com.muhasabah.app.data.site.parseAmalHistory
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette

/** আগের দিনের আমল — the website's /dashboard/amalnama/history (last 30 days). */
@Composable
fun AmalHistoryScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("amal-history") { parseAmalHistory(site.page("/dashboard/amalnama/history")) }
    Scaffold(
        topBar = {
            AppTopBar(
                title = "দিনভিত্তিক ইতিহাস",
                subtitle = "শেষ ৩০ দিন",
                onBack = nav::back,
                actions = { IconButton(onClick = { nav.open(amalGridRoute("30")) }) { Icon(Icons.Rounded.GridView, contentDescription = "গ্রিড ভিউ") } },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { data -> HistoryContent(data) }
        }
    }
}

@Composable
private fun HistoryContent(data: AmalHistory) {
    val open = rememberAmalDayOpener(member = null)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { AmalIntro("শেষ ৩০ দিনের প্রতিটি দিন — কত শতাংশ হয়েছে, কোন আমল মিস হয়েছে।") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmalStatBox("গড়", data.average?.let { "${bn(it)}%" } ?: "—", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                AmalStatBox("এন্ট্রি", data.entered, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                AmalStatBox("টানা", data.streak, AmalGold, Modifier.weight(1f))
            }
        }
        if (data.days.isEmpty()) {
            item { AmalEmpty("এখনো কোনো দিন নেই", "আজকের আমলনামা পূরণ করলে ইতিহাস এখানে দেখা যাবে।") }
        } else {
            item { TrendCard(data.days.reversed()) }
            items(data.days, key = { it.key }) { day -> HistoryDayCard(day) { open(day.key) } }
        }
    }
}

/** Completion trend across the window (oldest → newest), drawn with Canvas. */
@Composable
private fun TrendCard(days: List<AmalHistoryDay>) {
    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val pal = palette
    SectionCard {
        Column {
            Text("সম্পন্নতার ধারা", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val w = size.width
                val h = size.height
                listOf(0f, 0.5f, 1f).forEach { f ->
                    val y = h - f * h
                    drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                }
                if (days.isEmpty()) return@Canvas
                val step = if (days.size > 1) w / (days.size - 1) else 0f
                val line = Path()
                val area = Path()
                var started = false
                var lastX = 0f
                var firstX = 0f
                days.forEachIndexed { i, d ->
                    val p = d.percent ?: return@forEachIndexed
                    val x = i * step
                    val y = h - p / 100f * h
                    if (!started) { line.moveTo(x, y); area.moveTo(x, h); area.lineTo(x, y); firstX = x; started = true } else { line.lineTo(x, y); area.lineTo(x, y) }
                    lastX = x
                }
                if (started) {
                    area.lineTo(lastX, h); area.lineTo(firstX, h); area.close()
                    drawPath(area, Brush.verticalGradient(listOf(primary.copy(alpha = 0.25f), Color.Transparent)))
                    drawPath(line, primary, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                days.forEachIndexed { i, d ->
                    val x = i * step
                    if (d.percent == null) {
                        drawCircle(pal.danger.copy(alpha = 0.5f), 2.5.dp.toPx(), Offset(x, h - 1.dp.toPx()))
                    } else {
                        drawCircle(percentColor(d.percent, pal), 3.dp.toPx(), Offset(x, h - d.percent / 100f * h))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(days.first().dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(days.last().dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HistoryDayCard(day: AmalHistoryDay, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (day.isFriday) AmalGold.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day.dayNumber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(day.weekday, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(day.dateLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (day.isPeriodDay) AmalBadge("মাসিক", AmalFemale)
                        Spacer(Modifier.width(4.dp))
                        when (day.status) {
                            "DRAFT" -> AmalBadge("খসড়া", MaterialTheme.colorScheme.onSurfaceVariant)
                            "SUBMITTED" -> AmalBadge("জমা", MaterialTheme.colorScheme.primary)
                            else -> AmalBadge("এন্ট্রি নেই", AmalDanger)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AmalProgressBar((day.percent ?: 0) / 100f, percentColor(day.percent), Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(day.percent?.let { "${bn(it)}%" } ?: "—", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp))
                    }
                }
            }
            if (day.status != null && day.missed.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "মিস: " + day.missed.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = AmalDanger,
                )
            }
        }
    }
}

@Composable
internal fun AmalBadge(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}
