package com.muhasabah.app.ui.dashboard

import com.muhasabah.app.ui.common.fitText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import com.muhasabah.app.data.site.bookKey
import com.muhasabah.app.data.site.booksKey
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.site.AmalnamaDay
import com.muhasabah.app.data.site.DailyFormItem
import com.muhasabah.app.data.site.amalScore
import com.muhasabah.app.data.site.initialValue
import com.muhasabah.app.data.site.tickOrCount
import com.muhasabah.app.data.site.wholeOrAyat
import com.muhasabah.app.data.site.parseAmalnama
import com.muhasabah.app.data.site.saveAmalnama
import com.muhasabah.app.data.site.setPeriodDay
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
import com.muhasabah.app.ui.theme.tuned
import com.muhasabah.app.ui.common.HeroCard

/** Daily amalnama form — the website's /dashboard/amalnama (today / yesterday). */
@Composable
fun AmalnamaScreen(initialDay: String) {
    val site = app().site
    val nav = nav()
    // "today" / "yesterday", or one of the member's own earlier days ("2026-12-10", last 7 days only).
    val dateKey = initialDay.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
    var day by rememberSaveable { mutableStateOf(if (initialDay == "yesterday") "yesterday" else "today") }
    val loader = rememberLoader(dateKey ?: day) {
        when {
            dateKey != null -> parseAmalnama(site.page("/dashboard/amalnama?date=$dateKey"), "today", dateKey)
            day == "yesterday" -> parseAmalnama(site.page("/dashboard/amalnama?day=yesterday"), day)
            else -> parseAmalnama(site.page("/dashboard/amalnama"), day)
        }
    }
    Scaffold(
        topBar = {
            AppTopBar(
                title = if (dateKey != null) loader.value?.meta?.title?.ifBlank { null } ?: "আগের দিনের আমলনামা" else if (day == "today") "আজকের আমলনামা" else "গতকালের আমলনামা",
                subtitle = loader.value?.meta?.let { listOf(it.weekdayLabel, it.banglaDate).filter(String::isNotBlank).joinToString(" · ") },
                onBack = nav::back,
                actions = { IconButton(onClick = { nav.openSite("/dashboard/amalnama/grid") }) { Icon(Icons.Rounded.GridView, contentDescription = "আমলের খাতা") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (dateKey == null) SecondaryTabRow(selectedTabIndex = if (day == "today") 0 else 1) {
                Tab(selected = day == "today", onClick = { day = "today" }, text = { Text("আজ") })
                Tab(selected = day == "yesterday", onClick = { day = "yesterday" }, text = { Text("গতকাল") })
            } else Text(
                "আপনি গত ৭ দিনের আমলনামা পূরণ ও সম্পাদনা করতে পারবেন; এর আগের দিন শুধু দেখা যাবে।",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (loader.refreshing) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            LoadContent(loader) { data ->
                // Re-create the form state whenever fresh data arrives (like the site's keyed form).
                // The saved copy shows at once but stays read-only until the fresh copy arrives (nothing typed is lost).
                androidx.compose.runtime.key(data) { AmalnamaForm(data, waiting = loader.refreshing, onSaved = loader.refresh) }
            }
        }
    }
}

private data class Waqt(val label: String, val match: Regex)

private val WAQTS = listOf(
    Waqt("ফজর", Regex("^(ফজর|ইশরাক)")),
    Waqt("যুহর", Regex("^যুহর")),
    Waqt("আসর", Regex("^আসর")),
    Waqt("মাগরিব", Regex("^মাগরিব")),
    Waqt("ইশা ও তাহাজ্জুদ", Regex("^(ইশা|তাহাজ্জুদ)")),
)

/**
 * Category colours, close to the website's category hues. Palette colours where one matches; the
 * remaining website hues have no palette slot, so they are tuned() for the current mode.
 */
@Composable
fun categoryColor(category: String): Color = when (category) {
    "SALAH" -> Color(0xFF0F766E).tuned()
    "JUMUAH" -> Color(0xFFB7791F).tuned()
    "QURAN" -> palette.info
    "DHIKR" -> palette.violet
    "SUNNAH" -> palette.success
    "CHARACTER" -> palette.female
    "SERVICE" -> palette.orange
    "SELF_DISCIPLINE" -> Color(0xFF0E7490).tuned()
    "READING" -> Color(0xFF9333EA).tuned()
    else -> palette.neutral
}

private class Group(val key: String, val label: String, val sections: List<Pair<String?, List<DailyFormItem>>>)

@Composable
private fun AmalnamaForm(data: AmalnamaDay, waiting: Boolean = false, onSaved: () -> Unit) {
    val site = app().site
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    if (data.emptyMessage != null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(data.emptyMessage, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val values = remember {
        mutableStateMapOf<String, Any>().apply {
            data.items.forEach { item ->
                put(item.id, item.initialValue())
                item.books?.let { put(booksKey(item.id), it) }
            }
        }
    }
    var note by remember { mutableStateOf(data.personalNote) }
    var dirty by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var periodBusy by remember { mutableStateOf(false) }
    val readOnly = data.locked || waiting

    fun set(id: String, v: Any) { values[id] = v; dirty = true }

    val score = data.items.sumOf { amalScore(it, values[it.id]) }
    val max = data.items.sumOf { it.points }
    val doneCount = data.items.count { amalScore(it, values[it.id]) >= it.points }
    val percent = if (max > 0) Math.round(score / max * 100).toInt() else 0

    val groups = remember(data.items) {
        val out = LinkedHashMap<String, Pair<String, LinkedHashMap<String?, MutableList<DailyFormItem>>>>()
        data.items.forEach { item ->
            val g = out.getOrPut(item.category) { item.categoryLabel to LinkedHashMap() }
            val waqt = if (item.category == "SALAH") WAQTS.firstOrNull { it.match.containsMatchIn(item.titleBn) }?.label else null
            g.second.getOrPut(waqt) { mutableListOf() }.add(item)
        }
        out.map { (key, v) -> Group(key, v.first, v.second.map { it.key to it.value.toList() }) }
    }

    fun save(intent: String) {
        pending = intent
        scope.launch {
            try {
                site.saveAmalnama(data.day, intent, note, data.items, values.toMap(), data.dateKey)
                val submitted = intent == "submit" || data.status == "SUBMITTED"
                toast(
                    when {
                        submitted && percent >= 100 -> "মাশাআল্লাহ! আজ সব আমল সম্পন্ন — আমলনামা জমা হয়েছে।"
                        submitted -> "আমলনামা জমা হয়েছে। জাযাকাল্লাহু খাইরান!"
                        else -> "খসড়া সংরক্ষিত হয়েছে।"
                    },
                )
                dirty = false
                onSaved()
            } catch (e: ApiException) {
                toast(e.message ?: "সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।")
            } catch (e: Exception) {
                toast("সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।")
            } finally {
                pending = null
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            data.notices.forEach { msg ->
                item { Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) { Text(msg, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium) } }
            }
            item { SummaryCard(data, percent, score, max, doneCount, dirty) }
            if (data.periodDay != null) item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("শরয়ী ওজরের দিন", fontWeight = FontWeight.SemiBold)
                            Text("চালু করলে নামাজ ও রোজার আমল এই দিনের হিসাবে ধরা হবে না।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = data.periodDay,
                            enabled = !periodBusy && !readOnly,
                            onCheckedChange = {
                                periodBusy = true
                                scope.launch {
                                    try {
                                        site.setPeriodDay(data.day)
                                        onSaved()
                                    } catch (e: ApiException) {
                                        toast(e.message ?: "পরিবর্তন করা যায়নি।")
                                    } finally { periodBusy = false }
                                }
                            },
                        )
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(groups, key = { it.key }) { g ->
                        val all = g.sections.flatMap { it.second }
                        val done = all.count { amalScore(it, values[it.id]) >= it.points }
                        val index = groups.indexOf(g)
                        AssistChip(
                            onClick = { scope.launch { listState.animateScrollToItem(firstGroupIndex(data, groups, index)) } },
                            label = { Text("${g.label} ${bn(done)}/${bn(all.size)}") },
                        )
                    }
                }
            }
            groups.forEach { g ->
                item(key = "cat-" + g.key) { CategoryCard(g, values, readOnly, data.bookOptions) { id, v -> set(id, v) } }
            }
            item {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it; dirty = true },
                    enabled = !readOnly,
                    label = { Text("ব্যক্তিগত নোট (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            }
        }
        if (!readOnly) {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { save("draft") }, enabled = pending == null, modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
                        if (pending == "draft") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("খসড়া রাখুন", style = fitText(MaterialTheme.typography.labelLarge), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    Button(onClick = { save("submit") }, enabled = pending == null, modifier = Modifier.weight(1.4f).heightIn(min = 50.dp)) {
                        if (pending == "submit") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Text(if (data.status == "SUBMITTED") "সংশোধন জমা দিন" else "আমলনামা জমা দিন", style = fitText(MaterialTheme.typography.labelLarge), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** LazyColumn index of a category card: notices + summary + optional period + chips row come first. */
private fun firstGroupIndex(data: AmalnamaDay, groups: List<Group>, index: Int): Int =
    data.notices.size + 1 + (if (data.periodDay != null) 1 else 0) + 1 + index.coerceIn(0, groups.size - 1)

@Composable
private fun SummaryCard(data: AmalnamaDay, percent: Int, score: Double, max: Double, doneCount: Int, dirty: Boolean) {
    val p = palette
    val onHero = p.onHero
    HeroCard(shape = RoundedCornerShape(14.dp), padding = 18.dp) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(104.dp)) {
            CircularProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.size(104.dp),
                color = p.heroAccent,
                trackColor = onHero.copy(alpha = 0.15f),
                strokeWidth = 10.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${bn(percent)}%", color = onHero, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("সম্পন্ন", color = onHero.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val tags = buildList {
                if (data.meta.isFriday) add("জুমার দিন")
                if (data.status == "SUBMITTED") add("জমা হয়েছে")
                if (data.status == "LOCKED") add("লক করা")
                if (data.meta.isExcused) add("ওজরের দিন")
            }
            if (tags.isNotEmpty()) Text(tags.joinToString(" · "), color = p.heroAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("${bn(doneCount)}/${bn(data.items.size)} আমল সম্পন্ন", color = onHero, fontWeight = FontWeight.Bold)
            Text("পয়েন্ট ${bn(trim(score))}/${bn(trim(max))}", color = onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            if (data.meta.hijriDate.isNotBlank()) Text(data.meta.hijriDate, color = onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            if (data.meta.cycleLabel.isNotBlank()) Text(data.meta.cycleLabel, color = onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            val statusLine = when {
                dirty -> "পরিবর্তন সংরক্ষণ হয়নি"
                data.status == "SUBMITTED" -> "জমা দেওয়া হয়েছে"
                data.status == "DRAFT" -> "খসড়া সংরক্ষিত"
                data.status == "LOCKED" -> "লক করা — শুধু দেখা যাবে"
                else -> "এখনো সংরক্ষণ হয়নি"
            }
            Text(statusLine, color = if (dirty) p.heroAccent else onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
        }
    }
    }
}

private fun trim(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else "%.2f".format(d).trimEnd('0').trimEnd('.')

@Composable
private fun CategoryCard(group: Group, values: Map<String, Any>, readOnly: Boolean, bookOptions: List<String>, onChange: (String, Any) -> Unit) {
    val color = categoryColor(group.key)
    val all = group.sections.flatMap { it.second }
    val done = all.count { amalScore(it, values[it.id]) >= it.points }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
                Spacer(Modifier.width(8.dp))
                Text(group.label, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.weight(1f))
                Text("${bn(done)}/${bn(all.size)}", style = MaterialTheme.typography.labelLarge, color = color)
            }
            group.sections.forEach { (waqt, items) ->
                if (waqt != null) {
                    Text(waqt, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
                items.forEach { item ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ItemRow(item, values[item.id], readOnly, color) { onChange(item.id, it) }
                    if (item.inputType == "PAGES" && item.books != null) {
                        @Suppress("UNCHECKED_CAST")
                        val picked = values[booksKey(item.id)] as? List<String> ?: emptyList()
                        BookPicker(picked, bookOptions, readOnly, color) { onChange(booksKey(item.id), it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: DailyFormItem, value: Any?, readOnly: Boolean, color: Color, onChange: (Any) -> Unit) {
    when (item.inputType) {
        "BOOLEAN" -> {
            val checked = value == true
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !readOnly) { onChange(!checked) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (checked) color else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(12.dp))
                ItemTitle(item, Modifier.weight(1f))
            }
        }
        "TEXT" -> Column(Modifier.padding(vertical = 6.dp)) {
            ItemTitle(item, Modifier)
            OutlinedTextField(value = value as? String ?: "", onValueChange = onChange, enabled = !readOnly, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        else -> {
            val n = (value as? Number)?.toDouble() ?: 0.0
            // মিসওয়াক: a tick (value true) or a count.
            val ticked = value == true && item.tickOrCount
            Column(Modifier.padding(vertical = 6.dp)) {
                ItemTitle(item, Modifier)
                val target = item.targetValue
                // Free typing (no −/+ steppers); "লক্ষ্য পূরণ" fills the target in one tap.
                var text by remember(item.id) { mutableStateOf(if (n == 0.0) "" else trim(n)) }
                LaunchedEffect(n) { if ((text.toDoubleOrNull() ?: 0.0) != n) text = if (n == 0.0) "" else trim(n) }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { s ->
                            val clean = s.filter { it.isDigit() || it == '.' }.take(6)
                            text = clean
                            onChange(clean.toDoubleOrNull() ?: 0.0)
                        },
                        enabled = !readOnly,
                        singleLine = true,
                        placeholder = { Text(if (item.wholeOrAyat) "কত আয়াত" else "সংখ্যা লিখুন", maxLines = 1) },
                        suffix = item.unit?.takeIf { it.isNotBlank() }?.let { u -> { Text(u, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    )
                    if (item.tickOrCount || item.wholeOrAyat) {
                        Spacer(Modifier.width(10.dp))
                        // সূরা কাহাফ: the tick means the whole surah, saved as all its ayats.
                        val whole = target?.takeIf { item.wholeOrAyat }
                        val ticked = if (whole != null) n >= whole else ticked
                        val colors = if (ticked) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = color) else androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = color)
                        Button(
                            onClick = { text = if (whole == null || ticked) "" else trim(whole); onChange(if (ticked) 0.0 else whole ?: true) },
                            enabled = !readOnly,
                            colors = colors,
                            border = if (ticked) null else androidx.compose.foundation.BorderStroke(1.dp, color),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (whole != null) (if (ticked) "পুরোটা পড়া হয়েছে" else "পুরোটা পড়েছি") else if (ticked) "টিক দেওয়া" else "শুধু টিক", maxLines = 1)
                        }
                    } else if (target != null && target > 0) {
                        Spacer(Modifier.width(10.dp))
                        val reached = n >= target
                        androidx.compose.material3.FilledTonalButton(
                            onClick = { text = trim(target); onChange(target) },
                            enabled = !readOnly && !reached,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(if (reached) Icons.Rounded.CheckCircle else Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (reached) "পূরণ হয়েছে" else "লক্ষ্য ${bn(trim(target))} পূরণ", maxLines = 1)
                        }
                    }
                }
                if (target != null && target > 0 && !item.tickOrCount) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { (n / target).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp).clip(RoundedCornerShape(4.dp)),
                        color = color,
                    )
                }
            }
        }
    }
}

/**
 * দ্বীনি বই পাঠ: which books were read that day. Several can be picked from the member's own list, and a new name
 * can be added (it joins their list when the amalnama is saved). The same book never goes in twice.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BookPicker(books: List<String>, options: List<String>, readOnly: Boolean, color: Color, onChange: (List<String>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("আজ কোন কোন বই পড়েছেন?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (books.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                books.forEach { title ->
                    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = if (readOnly) 12.dp else 2.dp)) {
                            Text(title, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(vertical = 6.dp).weight(1f, fill = false))
                            if (!readOnly) {
                                IconButton(onClick = { onChange(books.filterNot { bookKey(it) == bookKey(title) }) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "বাদ দিন", tint = color, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else if (readOnly) {
            Text("কোনো বই লেখা হয়নি", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!readOnly) {
            OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (books.isEmpty()) "বই বাছুন" else "বই বদলান / যোগ করুন")
            }
        }
    }
    if (open) BookDialog(books, options, color, onDismiss = { open = false }) { onChange(it); open = false }
}

@Composable
private fun BookDialog(books: List<String>, options: List<String>, color: Color, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    // Every name to show: the member's list plus names picked earlier that are not in it yet.
    val all = remember { androidx.compose.runtime.mutableStateListOf<String>().apply { (options + books).forEach { t -> if (none { bookKey(it) == bookKey(t) }) add(t) } } }
    val picked = remember { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(books.map(::bookKey)) } }
    var draft by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) }
    fun addDraft() {
        val clean = java.text.Normalizer.normalize(draft, java.text.Normalizer.Form.NFC).replace(Regex("\\s+"), " ").trim().take(180)
        if (clean.length < 2) return
        val known = all.firstOrNull { bookKey(it) == bookKey(clean) }
        if (known != null) {
            hint = "এই বইটি আগেই তালিকায় আছে — বাছা হলো।"
        } else {
            all.add(clean)
            hint = null
        }
        if (bookKey(clean) !in picked) picked.add(bookKey(clean))
        draft = ""
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("কোন কোন বই পড়েছেন?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (all.isEmpty()) Text("আপনার তালিকায় এখনো কোনো বই নেই। নিচে নাম লিখে যোগ করুন।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Shrinks first on a short screen or with the keyboard open, so the "new book" box stays visible.
                Column(Modifier.weight(1f, fill = false).heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    all.forEach { title ->
                        val on = bookKey(title) in picked
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { if (on) picked.remove(bookKey(title)) else picked.add(bookKey(title)) }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(180); hint = null },
                        singleLine = true,
                        placeholder = { Text("নতুন বইয়ের নাম") },
                        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { addDraft() }),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    androidx.compose.material3.FilledTonalButton(onClick = { addDraft() }, enabled = draft.trim().length >= 2, shape = RoundedCornerShape(10.dp)) { Text("যোগ") }
                }
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = color) }
            }
        },
        confirmButton = { Button(onClick = { if (draft.isNotBlank()) addDraft(); onDone(all.filter { bookKey(it) in picked }) }) { Text("ঠিক আছে") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}

@Composable
private fun ItemTitle(item: DailyFormItem, modifier: Modifier) {
    Column(modifier) {
        com.muhasabah.app.ui.common.OwnText(item.titleBn, style = MaterialTheme.typography.bodyLarge)
        val extra = listOfNotNull(
            item.dayLabel,
            item.description?.takeIf { it.isNotBlank() },
            if (item.points != 1.0) "${bn(trim(item.points))} পয়েন্ট" else null,
        )
        if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

