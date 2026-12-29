package com.muhasabah.app.ui.amal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Leaderboard
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.AmalBar
import com.muhasabah.app.data.site.AmalProgress
import com.muhasabah.app.data.site.parseAmalProgress
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.dashboard.categoryColor
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.theme.palette

/** আমার উন্নতি — the website's /dashboard/progress (last 30 days). */
@Composable
fun AmalProgressScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("amal-progress") { parseAmalProgress(site.page("/dashboard/progress")) }
    Scaffold(
        topBar = {
            AppTopBar(
                title = "আমার অগ্রগতি",
                subtitle = "শেষ ৩০ দিন",
                onBack = nav::back,
                actions = {
                    IconButton(onClick = { nav.open("amal/history") }) { Icon(Icons.Rounded.CalendarMonth, contentDescription = "দিনভিত্তিক ইতিহাস") }
                    IconButton(onClick = { nav.open("amal/leaderboard?tab=overall") }) { Icon(Icons.Rounded.Leaderboard, contentDescription = "লিডারবোর্ড") }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { data -> ProgressContent(data) }
        }
    }
}

@Composable
private fun ProgressContent(data: AmalProgress) {
    val open = rememberAmalDayOpener(member = null)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { AmalIntro("ধারাবাহিকতা, গড় সম্পন্নতা আর কোন জায়গায় আরও মনোযোগ দরকার।") }
        data.streak?.let { s -> item { AmalStreakCard(s) } }
        item { StatsCard(data) }
        if (data.bars.isNotEmpty()) item { BarChartCard(data.bars, open) }
        item { CategoryCard(data) }
        item { MissedCard(data) }
    }
}

@Composable
private fun StatsCard(data: AmalProgress) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmalRing(data.average, MaterialTheme.colorScheme.primary, size = 96.dp, label = "গড়")
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                data.stats.filter { it.label != "গড় সম্পন্নতা" }.forEach { s ->
                    val color = when (s.label) {
                        "টানা জমা" -> AmalGold
                        "এন্ট্রি নেই" -> AmalDanger
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(8.dp).height(8.dp).clip(RoundedCornerShape(50)).background(color))
                        Spacer(Modifier.width(8.dp))
                        Text(s.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(s.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** শেষ ১৪ দিন — bar chart drawn with Canvas; tapping a bar opens that day. */
@Composable
private fun BarChartCard(bars: List<AmalBar>, onDay: (String) -> Unit) {
    val measurer = rememberTextMeasurer()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val track = MaterialTheme.colorScheme.surfaceVariant
    val gridLine = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val pal = palette
    val gold = AmalGold
    SectionCard {
        Column {
            Text("শেষ ১৪ দিন", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(12.dp))
            Canvas(
                Modifier.fillMaxWidth().height(180.dp).pointerInput(bars) {
                    detectTapGestures { pos ->
                        val slot = size.width / bars.size.toFloat()
                        bars.getOrNull((pos.x / slot).toInt())?.let { onDay(it.key) }
                    }
                },
            ) {
                val labelH = 18.dp.toPx()
                val valueH = 14.dp.toPx()
                val chartTop = valueH
                val chartBottom = size.height - labelH
                val chartH = chartBottom - chartTop
                val slot = size.width / bars.size
                val barW = slot * 0.62f
                listOf(0f, 0.5f, 1f).forEach { f ->
                    val y = chartBottom - f * chartH
                    drawLine(gridLine, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }
                bars.forEachIndexed { i, bar ->
                    val x = i * slot + (slot - barW) / 2
                    val pct = bar.percent
                    val h = maxOf(pct ?: 0, 4) / 100f * chartH
                    drawRoundRect(
                        color = if (pct == null) track else percentColor(pct, pal),
                        topLeft = Offset(x, chartBottom - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    if (pct != null) {
                        val t = measurer.measure(com.muhasabah.app.ui.common.Lang.t(bn(pct)), TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = muted))
                        drawText(t, topLeft = Offset(i * slot + (slot - t.size.width) / 2, chartBottom - h - t.size.height - 1.dp.toPx()))
                    }
                    val l = measurer.measure((if (com.muhasabah.app.ui.common.Lang.english) WEEKDAY_EN[bar.weekday] else null) ?: com.muhasabah.app.ui.common.Lang.t(bar.weekday), TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (bar.isFriday) gold else muted))
                    drawText(l, topLeft = Offset(i * slot + (slot - l.size.width) / 2, chartBottom + 3.dp.toPx()))
                }
                // Baseline.
                drawLine(primary.copy(alpha = 0.4f), Offset(0f, chartBottom), Offset(size.width, chartBottom), 1.dp.toPx())
            }
        }
    }
}

@Composable
private fun CategoryCard(data: AmalProgress) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("বিভাগভিত্তিক সম্পন্নতা", style = MaterialTheme.typography.titleSmall)
            if (data.categories.isEmpty()) {
                Text("এখনো কোনো এন্ট্রি নেই।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else data.categories.forEach { c ->
                Column {
                    Row {
                        Text(c.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text("${bn(c.percent)}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    AmalProgressBar(c.percent / 100f, categoryColor(c.key))
                }
            }
        }
    }
}

@Composable
private fun MissedCard(data: AmalProgress) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("যেগুলোতে আরও মনোযোগ দরকার", style = MaterialTheme.typography.titleSmall)
            if (data.topMissed.isEmpty()) {
                Text("মাশাআল্লাহ! এখন পর্যন্ত কোনো আমল মিস হয়নি।", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AmalSuccess)
            } else {
                val max = data.topMissed.maxOf { it.second }.coerceAtLeast(1)
                data.topMissed.forEach { (title, count) ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            AmalBadge("${bn(count)} দিন", AmalDanger)
                        }
                        Spacer(Modifier.height(6.dp))
                        AmalProgressBar(count / max.toFloat(), AmalDanger.copy(alpha = 0.7f), height = 4.dp)
                    }
                }
            }
        }
    }
}

/** The letters under the bars. */
private val WEEKDAY_EN = mapOf("শ" to "Sa", "র" to "Su", "সো" to "Mo", "ম" to "Tu", "বু" to "We", "বৃ" to "Th", "শু" to "Fr")
