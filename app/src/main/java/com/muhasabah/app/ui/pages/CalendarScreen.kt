package com.muhasabah.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.HijriCalendar
import com.muhasabah.app.data.site.HijriDay
import com.muhasabah.app.data.site.HijriEvent
import com.muhasabah.app.data.site.HijriMonth
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.dashboard.categoryColor
import com.muhasabah.app.ui.theme.ArabicStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.muhasabah.app.ui.theme.palette

/** Colour of each important day (website EVENT_TONES → category colours). */
@Composable
private fun eventColor(e: HijriEvent): Color = when (e) {
    HijriEvent.NEWYEAR -> categoryColor("READING")
    HijriEvent.ASHURA -> categoryColor("DHIKR")
    HijriEvent.MIRAJ -> categoryColor("QURAN")
    HijriEvent.BARAT -> categoryColor("SUNNAH")
    HijriEvent.RAMADAN -> MaterialTheme.colorScheme.primary
    HijriEvent.QADR -> categoryColor("SELF_DISCIPLINE")
    HijriEvent.EID_FITR, HijriEvent.EID_ADHA -> PagesGold
    HijriEvent.ARAFAH -> categoryColor("SERVICE")
    HijriEvent.TASHRIQ -> categoryColor("CHARACTER")
    HijriEvent.BID -> categoryColor("SALAH")
    HijriEvent.MON_THU -> palette.neutral
}

/** Bangla calendar dates, so the three dates of a day are not mixed up. */
private val BanglaColor: Color @Composable get() = categoryColor("SALAH")

/** Dark disc = new moon, yellow disc = full moon. */
@Composable
private fun MoonMark(full: Boolean, size: androidx.compose.ui.unit.Dp, ring: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    // Always yellow: the themes' own "gold" can be blue.
    val yellow = androidx.compose.ui.graphics.lerp(Color.Yellow, JumuahColor, 0.35f)
    Box(Modifier.size(size).background(if (full) yellow else MaterialTheme.colorScheme.scrim, CircleShape).border(1.dp, if (full) JumuahColor else ring, CircleShape))
}

/** Under a month: on which days the moon is new and full. */
@Composable
private fun MoonLines(month: HijriMonth, onSelect: (HijriDay) -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        month.days.forEach { d ->
            val moon = d.moon ?: return@forEach
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onSelect(d) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                MoonMark(moon.full, 13.dp)
                Spacer(Modifier.width(8.dp))
                Text(moon.label, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${HijriCalendar.WEEKDAYS_BN[d.weekday]}, ${HijriCalendar.formatGregorian(d.date)}",
                    Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val JumuahColor: Color @Composable get() = categoryColor("JUMUAH")

private class CalendarData(val year: Int, val months: List<HijriMonth>)

/** Website /calendar — Hijri year/month calendar with important days. */
@Composable
fun HijriCalendarScreen(initialYear: Int?, initialView: String?, initialMonth: Int?) {
    val nav = nav()
    val today = remember { HijriCalendar.todayInDhaka() }
    val todayH = remember { HijriCalendar.toHijri(today) }
    var year by rememberSaveable { mutableIntStateOf(initialYear?.takeIf { it in HijriCalendar.MIN_YEAR..HijriCalendar.MAX_YEAR } ?: todayH.y) }
    var monthView by rememberSaveable { mutableStateOf(initialView == "month") }
    var month by rememberSaveable { mutableIntStateOf(initialMonth?.takeIf { it in 1..12 } ?: if (year == todayH.y) todayH.m else 1) }
    var selected by remember { mutableStateOf<HijriDay?>(null) }

    val loader = rememberLoader(year) { withContext(Dispatchers.Default) { CalendarData(year, HijriCalendar.buildYear(year)) } }
    val upcoming = remember { HijriCalendar.upcomingEvents(today) }

    Scaffold(topBar = { AppTopBar("হিজরি ক্যালেন্ডার", subtitle = "গুরুত্বপূর্ণ দিন ও সুন্নাত রোজা", onBack = { nav.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { data ->
                val listState = rememberLazyListState()
                // Year view: scroll to the current month once.
                LaunchedEffect(data.year, monthView) {
                    if (!monthView && data.year == todayH.y) listState.scrollToItem(2 + (todayH.m - 1))
                }
                LazyColumn(state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { TodayHero(today, todayH, upcoming.firstOrNull { it.event != HijriEvent.BID } ?: upcoming.firstOrNull()) }
                    item {
                        Controls(
                            year = year,
                            month = month,
                            monthView = monthView,
                            gregorianLabel = data.months.getOrNull(month - 1)?.gregorianLabel,
                            banglaLabel = data.months.getOrNull(month - 1)?.banglaLabel,
                            showToday = !monthView || year != todayH.y || month != todayH.m,
                            todayLabel = if (!monthView && year == todayH.y) "চলতি মাস" else "আজ",
                            onPrev = {
                                if (monthView) {
                                    if (month == 1) { if (year > HijriCalendar.MIN_YEAR) { year--; month = 12 } } else month--
                                } else if (year > HijriCalendar.MIN_YEAR) year--
                            },
                            onNext = {
                                if (monthView) {
                                    if (month == 12) { if (year < HijriCalendar.MAX_YEAR) { year++; month = 1 } } else month++
                                } else if (year < HijriCalendar.MAX_YEAR) year++
                            },
                            onToday = {
                                year = todayH.y
                                month = todayH.m
                            },
                            onView = { monthView = it },
                        )
                    }
                    if (data.year == year) {
                        if (monthView) {
                            val m = data.months.getOrNull(month - 1)
                            if (m != null) {
                                item { SectionCard { Column { MonthGrid(m, today, large = true) { selected = it }; MoonLines(m) { selected = it } } } }
                                val events = m.days.filter { it.major != null }
                                if (events.isNotEmpty()) item { MonthEvents(events) { selected = it } }
                            }
                        } else {
                            items(data.months, key = { "m${it.month}" }) { m ->
                                YearMonthCard(m, today, onOpenMonth = { month = m.month; monthView = true }) { selected = it }
                            }
                        }
                    }
                    item { UpcomingCard(upcoming) }
                    item { LegendCard() }
                    item {
                        Row(
                            Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large).padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Text(
                                "তারিখগুলো উম্মুল কুরা হিসাব থেকে বাংলাদেশের চাঁদ দেখার সাথে মিলিয়ে (এক দিন পিছিয়ে) দেখানো হয়েছে। চাঁদ দেখার ওপর নির্ভর করে এক দিন কম-বেশি হতে পারে। অমাবস্যা ও পূর্ণিমা চাঁদের হিসাব থেকে, বাংলাদেশের সময়ে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    selected?.let { DaySheet(it) { selected = null } }
}

@Composable
private fun TodayHero(today: java.time.LocalDate, h: com.muhasabah.app.data.site.HijriDate, next: com.muhasabah.app.data.site.UpcomingHijriEvent?) {
    PagesHero {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = PagesHeroMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("আজ • ${HijriCalendar.WEEKDAYS_BN[HijriCalendar.weekday(today)]}", color = PagesHeroMuted, style = MaterialTheme.typography.labelLarge)
            }
            Text(
                "${HijriCalendar.MONTHS_AR[h.m - 1]} ${HijriCalendar.arabicDigits(h.y)}هـ",
                style = ArabicStyle.copy(fontSize = 28.sp, lineHeight = 46.sp),
                color = PagesGoldSoft,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text("${bn(h.d)} ${HijriCalendar.MONTHS_BN[h.m - 1]}", style = MaterialTheme.typography.headlineMedium, color = palette.onHero)
            Text("${bn(h.y)} হিজরি", style = MaterialTheme.typography.titleMedium, color = PagesHeroMuted)
            Text(
                "${HijriCalendar.formatGregorian(today)} • ${HijriCalendar.banglaDate(today)} বঙ্গাব্দ",
                style = MaterialTheme.typography.bodySmall,
                color = PagesHeroMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (next != null) {
                Column(
                    Modifier.padding(top = 16.dp).fillMaxWidth()
                        .background(palette.heroGlass, MaterialTheme.shapes.medium)
                        .border(1.dp, palette.onHero.copy(alpha = 0.15f), MaterialTheme.shapes.medium)
                        .padding(14.dp),
                ) {
                    Text("পরবর্তী গুরুত্বপূর্ণ দিন", style = MaterialTheme.typography.labelMedium, color = PagesHeroMuted)
                    Text(next.event.label, style = MaterialTheme.typography.titleLarge, color = palette.onHero)
                    Text(
                        "${bn(next.h.d)} ${HijriCalendar.MONTHS_BN[next.h.m - 1]} • ${HijriCalendar.formatGregorian(next.date)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PagesHeroMuted,
                    )
                    Text(
                        HijriCalendar.daysLeftLabel(next.daysLeft),
                        modifier = Modifier.padding(top = 10.dp).background(palette.gold, MaterialTheme.shapes.small).padding(horizontal = 12.dp, vertical = 4.dp),
                        color = palette.onGold,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Controls(
    year: Int,
    month: Int,
    monthView: Boolean,
    gregorianLabel: String?,
    banglaLabel: String?,
    showToday: Boolean,
    todayLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onView: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = if (monthView) "আগের মাস" else "আগের বছর") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (monthView) {
                    Text(HijriCalendar.MONTHS_BN[month - 1], style = MaterialTheme.typography.titleLarge)
                    Text("${bn(year)} হিজরি" + (gregorianLabel?.let { " • $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!banglaLabel.isNullOrBlank()) Text("বাংলা: $banglaLabel", style = MaterialTheme.typography.bodySmall, color = BanglaColor)
                } else {
                    Text("${bn(year)} হিজরি", style = MaterialTheme.typography.titleLarge)
                }
            }
            FilledTonalIconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = if (monthView) "পরের মাস" else "পরের বছর") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showToday) OutlinedButton(onClick = onToday) { Text(todayLabel) }
            Spacer(Modifier.weight(1f))
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(selected = !monthView, onClick = { onView(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("বছর") }
                SegmentedButton(selected = monthView, onClick = { onView(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("মাস") }
            }
        }
    }
}

@Composable
private fun YearMonthCard(month: HijriMonth, today: java.time.LocalDate, onOpenMonth: () -> Unit, onSelect: (HijriDay) -> Unit) {
    val isCurrent = month.days.any { it.date == today }
    val shape = MaterialTheme.shapes.large
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(if (isCurrent) 2.dp else 1.dp, if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).clickable(onClick = onOpenMonth)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text(bn(month.month), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(8.dp))
                    Text(HijriCalendar.MONTHS_BN[month.month - 1], style = MaterialTheme.typography.titleMedium)
                }
                Text("${month.gregorianLabel} • ${bn(month.days.size)} দিন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("বাংলা: ${month.banglaLabel}", style = MaterialTheme.typography.bodySmall, color = BanglaColor)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(HijriCalendar.MONTHS_AR[month.month - 1], style = ArabicStyle.copy(fontSize = 17.sp, lineHeight = 26.sp), color = PagesGold)
                if (isCurrent) {
                    Text(
                        "চলতি মাস",
                        modifier = Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        MonthGrid(month, today, large = false, onSelect = onSelect)
        MoonLines(month, onSelect)
    }
}

@Composable
private fun MonthGrid(month: HijriMonth, today: java.time.LocalDate, large: Boolean, onSelect: (HijriDay) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            HijriCalendar.WEEK_HEADERS_BN.forEachIndexed { i, label ->
                Text(
                    label,
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = if (large) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (i == 6) JumuahColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val lead = month.days.first().col
        val cells: List<HijriDay?> = List(lead) { null } + month.days
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until 7) {
                    val d = week.getOrNull(i)
                    Box(Modifier.weight(1f)) { if (d != null) DayCell(d, d.date == today, large) { onSelect(d) } }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: HijriDay, isToday: Boolean, large: Boolean, onClick: () -> Unit) {
    val major = day.major
    val isFriday = day.weekday == 5
    val bg = when {
        isToday -> MaterialTheme.colorScheme.primary
        major != null -> eventColor(major).copy(alpha = 0.14f)
        day.h.m == 9 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        isFriday -> JumuahColor.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val fg = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        major != null -> eventColor(major)
        isFriday -> JumuahColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    val dots = if (isToday) day.events else day.events.filter { it != major }
    Box(Modifier.fillMaxWidth().height(if (large) 82.dp else 50.dp).clip(RoundedCornerShape(10.dp)).background(bg).clickable(onClick = onClick)) {
        Column(
            Modifier.fillMaxSize().padding(top = if (large) 8.dp else 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (large) Arrangement.Top else Arrangement.Center,
        ) {
            Text(bn(day.h.d), color = fg, fontWeight = FontWeight.SemiBold, fontSize = if (large) 18.sp else 15.sp, lineHeight = 18.sp)
            val gColor = if (isToday) fg.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
            val bColor = if (isToday) fg else BanglaColor
            if (large) {
                val g = day.date
                SmallDate(bn(g.dayOfMonth), if (g.dayOfMonth == 1) HijriCalendar.GREGORIAN_MONTHS_BN[g.monthValue - 1] else null, gColor)
                SmallDate(bn(day.bangla.d), if (day.bangla.d == 1) HijriCalendar.BANGLA_MONTHS[day.bangla.m] else null, bColor)
            } else {
                // English on the left, Bangla on the right.
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(bn(day.date.dayOfMonth), color = gColor, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
                    Text(bn(day.bangla.d), color = bColor, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
                }
            }
            if (large && major != null) {
                Text(major.short, color = fg, fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.padding(top = 2.dp).height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                dots.take(3).forEach { e -> Box(Modifier.size(5.dp).background(if (isToday) MaterialTheme.colorScheme.onPrimary else eventColor(e), CircleShape)) }
            }
        }
        day.moon?.let { Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { MoonMark(it.full, if (large) 11.dp else 9.dp, if (isToday) fg else MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

/** A small second date; on the first of a month with the month's name. */
@Composable
private fun SmallDate(day: String, month: String?, color: Color) {
    Text(
        if (month == null) day else "$day ${com.muhasabah.app.ui.common.Lang.t(month).let { if (com.muhasabah.app.ui.common.Lang.english) it.take(3) else it }}",
        color = color, fontSize = if (month == null) 10.sp else 8.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MonthEvents(days: List<HijriDay>, onSelect: (HijriDay) -> Unit) {
    SectionCard {
        Column {
            Text("এই মাসের গুরুত্বপূর্ণ দিন", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            days.forEachIndexed { i, d ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val major = d.major!!
                Row(Modifier.fillMaxWidth().clickable { onSelect(d) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DayBadge(d.h.d, eventColor(major))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(major.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("${HijriCalendar.WEEKDAYS_BN[d.weekday]}, ${HijriCalendar.formatGregorian(d.date)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayBadge(day: Int, color: Color) {
    Box(Modifier.size(40.dp).background(color.copy(alpha = 0.14f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        Text(bn(day), color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun UpcomingCard(list: List<com.muhasabah.app.data.site.UpcomingHijriEvent>) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("আসন্ন গুরুত্বপূর্ণ দিন", style = MaterialTheme.typography.titleMedium)
            list.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DayBadge(e.h.d, eventColor(e.event))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.event.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${HijriCalendar.MONTHS_BN[e.h.m - 1]} • ${HijriCalendar.formatGregorian(e.date)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PagesTag(HijriCalendar.daysLeftLabel(e.daysLeft), if (e.daysLeft <= 7) PagesGold else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LegendCard() {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("চিহ্নের অর্থ", style = MaterialTheme.typography.titleMedium)
            Text("বড় সংখ্যা হিজরি তারিখ। তার নিচে প্রথমটা ইংরেজি তারিখ, পরের রঙিনটা বাংলা তারিখ।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                listOf(false to "অমাবস্যা", true to "পূর্ণিমা").forEach { (full, label) ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        MoonMark(full, 11.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val entries: List<Pair<Color, String>> = HijriCalendar.LEGEND.map { eventColor(it) to (if (it == HijriEvent.MON_THU) "সোম/বৃহঃ রোজা" else it.label) } +
                (JumuahColor to "জুমাবার")
            entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (color, label) ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(color, CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySheet(day: HijriDay, onDismiss: () -> Unit) {
    val notes = remember(day) { HijriCalendar.dayNotes(day.h, day.weekday) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        com.muhasabah.app.ui.common.SheetColumn(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp), spacing = 14.dp) {
            Column {
                Text("${bn(day.h.d)} ${HijriCalendar.MONTHS_BN[day.h.m - 1]}", style = MaterialTheme.typography.titleLarge)
                Text("${HijriCalendar.WEEKDAYS_BN[day.weekday]}, ${HijriCalendar.formatGregorian(day.date)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PagesHero {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(HijriCalendar.MONTHS_AR[day.h.m - 1], style = ArabicStyle.copy(fontSize = 28.sp, lineHeight = 46.sp), color = PagesGoldSoft)
                    }
                    Text(HijriCalendar.formatHijri(day.h), style = MaterialTheme.typography.headlineSmall, color = palette.onHero, textAlign = TextAlign.Center)
                    Text("${HijriCalendar.WEEKDAYS_BN[day.weekday]} • ${HijriCalendar.formatGregorian(day.date)}", style = MaterialTheme.typography.bodyMedium, color = PagesHeroMuted)
                    Text("বাংলা: ${HijriCalendar.banglaDate(day.date)}", style = MaterialTheme.typography.bodyMedium, color = PagesHeroMuted)
                }
            }
            day.moon?.let { moon ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MoonMark(moon.full, 26.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(moon.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (moon.full) "চাঁদ পুরো গোল হবে ${HijriCalendar.clock(moon.at)} মিনিটে।" else "চাঁদ একদম দেখা যাবে না, সময় ${HijriCalendar.clock(moon.at)} মিনিট।",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (day.events.isNotEmpty()) {
                Text("এই দিনের গুরুত্ব", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                day.events.forEach { e ->
                    SectionCard {
                        Row {
                            Box(Modifier.padding(top = 7.dp).size(10.dp).background(eventColor(e), CircleShape))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(e.label, style = MaterialTheme.typography.titleSmall)
                                Text(e.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                Text(
                    "এই দিনে বিশেষ কোনো তারিখ নেই।",
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            notes.forEach { note ->
                Row {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PagesGold, modifier = Modifier.padding(top = 3.dp).size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(note, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (day.events.any { it.night }) {
                Row(Modifier.fillMaxWidth().background(palette.info.copy(alpha = 0.1f), MaterialTheme.shapes.medium).padding(14.dp)) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = palette.info, modifier = Modifier.padding(top = 3.dp).size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("ইসলামি দিন মাগরিব থেকে শুরু হয় — এই রাতটি আগের দিনের সন্ধ্যা থেকে শুরু।", style = MaterialTheme.typography.bodyMedium, color = palette.info)
                }
            }
        }
    }
}
