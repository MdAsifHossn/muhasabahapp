package com.muhasabah.app.ui.staff

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.muhasabah.app.data.site.DailyFormItem
import com.muhasabah.app.data.site.StaffAmalnama
import com.muhasabah.app.data.site.amalScore
import com.muhasabah.app.data.site.dateKeyOrToday
import com.muhasabah.app.data.site.deleteStaffAmalnamaDay
import com.muhasabah.app.data.site.initialValue
import com.muhasabah.app.data.site.parseStaffAmalnama
import com.muhasabah.app.data.site.saveStaffAmalnama
import com.muhasabah.app.data.site.setPeriodDayForStaff
import com.muhasabah.app.data.site.staffAmalnamaPath
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.dashboard.categoryColor
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.HeroCard

/**
 * Staff editing a member's day: /dashboard/amalnama?member=<id>[&day=yesterday][&date=YYYY-MM-DD]
 * (উস্তাদজি মোড — edit, unlock, delete).
 */
@Composable
fun StaffAmalnamaScreen(memberId: String, initialDay: String, initialDate: String?) {
    val site = app().site
    val nav = nav()
    var day by rememberSaveable { mutableStateOf(if (initialDay == "yesterday") "yesterday" else "today") }
    var dateKey by rememberSaveable { mutableStateOf(initialDate) }
    val loader = rememberLoader("staff-amalnama-$memberId-$day-$dateKey", cacheFirst = false) {
        parseStaffAmalnama(site.staffPage(staffAmalnamaPath(memberId, day, dateKey)), memberId, day, dateKey)
    }
    val runner = rememberStaffRunner(loader.refresh)
    var confirmDelete by remember { mutableStateOf(false) }
    val data = loader.value

    Scaffold(
        topBar = {
            AppTopBar(
                title = data?.meta?.title?.takeIf { it.isNotBlank() } ?: "সদস্যের আমলনামা",
                subtitle = data?.meta?.let { listOf(it.weekdayLabel, it.banglaDate).filter(String::isNotBlank).joinToString(" · ") }?.takeIf { it.isNotBlank() },
                onBack = nav::back,
                actions = {
                    if (data != null && data.status != null) {
                        IconButton(onClick = { confirmDelete = true }, enabled = !runner.busy) { Icon(Icons.Rounded.Delete, contentDescription = "এই দিনের আমলনামা মুছুন") }
                    }
                    IconButton(onClick = { nav.openSite("/dashboard/amalnama/grid?member=$memberId") }) { Icon(Icons.Rounded.GridView, contentDescription = "আগের দিনগুলোর হিসাব") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SecondaryTabRow(selectedTabIndex = if (day == "today") 0 else 1) {
                Tab(selected = day == "today", onClick = { day = "today"; dateKey = null }, text = { Text("আজ") })
                Tab(selected = day == "yesterday", onClick = { day = "yesterday"; dateKey = null }, text = { Text("গতকাল") })
            }
            StaffLoad(loader) { d -> key(d) { StaffAmalnamaForm(d, runner, loader.refresh) } }
        }
    }

    if (confirmDelete && data != null) {
        StaffConfirm(
            "আমলনামা মুছবেন?",
            "এই দিনের আমলনামা সম্পূর্ণ মুছে ফেলবেন? পরে এটি আবার নতুন করে তৈরি করা যাবে।",
            "মুছুন",
            onConfirm = { runner.run("এই দিনের আমলনামা মুছে ফেলা হয়েছে।", "আমলনামা মুছতে পারিনি।") { site.deleteStaffAmalnamaDay(memberId, data.dateKeyOrToday()) } },
            onDismiss = { confirmDelete = false },
        )
    }
}

private val WAQTS = listOf(
    "ফজর" to Regex("^(ফজর|ইশরাক)"),
    "যুহর" to Regex("^যুহর"),
    "আসর" to Regex("^আসর"),
    "মাগরিব" to Regex("^মাগরিব"),
    "ইশা ও তাহাজ্জুদ" to Regex("^(ইশা|তাহাজ্জুদ)"),
)

private class FormGroup(val key: String, val label: String, val sections: List<Pair<String?, List<DailyFormItem>>>)

@Composable
private fun StaffAmalnamaForm(data: StaffAmalnama, runner: StaffRunner, refresh: () -> Unit) {
    val site = app().site
    val nav = nav()
    if (data.emptyMessage != null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(data.emptyMessage, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val values = remember { mutableStateMapOf<String, Any>().apply { data.items.forEach { put(it.id, it.initialValue()) } } }
    var note by remember { mutableStateOf(data.personalNote) }
    var dirty by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    val readOnly = data.locked
    fun set(id: String, v: Any) { values[id] = v; dirty = true }

    val score = data.items.sumOf { amalScore(it, values[it.id]) }
    val max = data.items.sumOf { it.points }
    val doneCount = data.items.count { amalScore(it, values[it.id]) >= it.points }
    val percent = if (max > 0) Math.round(score / max * 100).toInt() else 0
    val groups = remember(data.items) {
        val out = LinkedHashMap<String, Pair<String, LinkedHashMap<String?, MutableList<DailyFormItem>>>>()
        data.items.forEach { item ->
            val g = out.getOrPut(item.category) { item.categoryLabel to LinkedHashMap() }
            val waqt = if (item.category == "SALAH") WAQTS.firstOrNull { it.second.containsMatchIn(item.titleBn) }?.first else null
            g.second.getOrPut(waqt) { mutableListOf() }.add(item)
        }
        out.map { (k, v) -> FormGroup(k, v.first, v.second.map { it.key to it.value.toList() }) }
    }

    fun save(intent: String) {
        pending = intent
        val submitted = intent == "submit" || data.status == "SUBMITTED"
        runner.run(if (submitted) "আমলনামা জমা হয়েছে। জাযাকাল্লাহু খাইরান!" else "খসড়া সংরক্ষিত হয়েছে।", "সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।", after = { dirty = false }) {
            try { site.saveStaffAmalnama(data, intent, note, values.toMap()) } finally { pending = null }
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            data.notices.forEach { msg ->
                item { Surface(color = StaffWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) { Text(msg, Modifier.padding(14.dp), color = StaffWarning, style = MaterialTheme.typography.bodyMedium) } }
            }
            item { Summary(data, percent, score, max, doneCount, dirty) }
            if (data.periodDay != null) item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("শরয়ী ওজরের দিন", fontWeight = FontWeight.SemiBold)
                            Text(
                                "চালু করলে নামাজ ও তিলাওয়াতের আমল ${if (data.day == "yesterday") "গতকালের" else "আজকের"} হিসাবে ধরা হবে না।",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(" শুধু সদস্য ও উস্তাদজি এটি দেখতে পারবেন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = data.periodDay,
                            enabled = !runner.busy && !data.periodDisabled,
                            onCheckedChange = {
                                runner.run("${if (data.day == "yesterday") "গতকালের" else "আজকের"} হিসাব হালনাগাদ হয়েছে।", "সংরক্ষণ করা যায়নি।") { site.setPeriodDayForStaff(data) }
                            },
                        )
                    }
                }
            }
            groups.forEach { g -> item(key = "cat-" + g.key) { GroupCard(g, values, readOnly) { id, v -> set(id, v) } } }
            item {
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 2000) { note = it; dirty = true } },
                    enabled = !readOnly,
                    label = { Text("ব্যক্তিগত নোট (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            }
            item {
                TextButton(onClick = { nav.openSite("/dashboard/amalnama/grid?member=${data.memberId}") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("আগের দিনগুলোর হিসাব দেখুন")
                }
            }
        }
        if (!readOnly) {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${bn(doneCount)}/${bn(data.items.size)} আমল • ${bn(percent)}%", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(statusLine(data, dirty), style = MaterialTheme.typography.labelSmall, color = if (dirty) StaffWarning else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { save("draft") }, enabled = !runner.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        if (pending == "draft") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("খসড়া")
                    }
                    Button(onClick = { save("submit") }, enabled = !runner.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        if (pending == "submit") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Text(if (data.status == "SUBMITTED") "আপডেট" else "জমা দিন")
                    }
                }
            }
        }
    }
}

private fun statusLine(data: StaffAmalnama, dirty: Boolean) = when {
    dirty -> "পরিবর্তন সংরক্ষণ হয়নি"
    data.status == "SUBMITTED" -> "জমা দেওয়া হয়েছে"
    data.status == "DRAFT" -> "খসড়া সংরক্ষিত"
    data.status == "LOCKED" -> "লক করা (উস্তাদজি সম্পাদনা করতে পারবেন)"
    else -> "এখনো সংরক্ষণ হয়নি"
}

@Composable
private fun Summary(data: StaffAmalnama, percent: Int, score: Double, max: Double, doneCount: Int, dirty: Boolean) {
    HeroCard(shape = RoundedCornerShape(14.dp), padding = 18.dp) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
            CircularProgressIndicator(
                progress = { percent / 100f }, modifier = Modifier.size(96.dp),
                color = palette.heroAccent, trackColor = palette.onHero.copy(alpha = 0.15f), strokeWidth = 9.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${bn(percent)}%", color = palette.onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("সম্পন্ন", color = palette.onHeroMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val tags = buildList {
                if (data.meta.isFriday) add("জুমার দিন")
                if (data.status == "SUBMITTED") add("জমা হয়েছে")
                if (data.status == "LOCKED") add("লক করা")
                if (data.meta.isExcused) add("ওজরের দিন")
            }
            if (tags.isNotEmpty()) Text(tags.joinToString(" · "), color = palette.heroAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("${bn(doneCount)}/${bn(data.items.size)} আমল সম্পন্ন", color = palette.onHero, fontWeight = FontWeight.Bold)
            Text("পয়েন্ট ${bn(trimNum(score))}/${bn(trimNum(max))}", color = palette.onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            if (data.meta.hijriDate.isNotBlank()) Text(data.meta.hijriDate, color = palette.onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            if (data.meta.cycleLabel.isNotBlank()) Text(data.meta.cycleLabel, color = palette.onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            Text(statusLine(data, dirty), color = if (dirty) palette.heroAccent else palette.onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
        }
    }
    }
}

@Composable
private fun GroupCard(group: FormGroup, values: Map<String, Any>, readOnly: Boolean, onChange: (String, Any) -> Unit) {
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
                if (waqt != null) Text(waqt, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                items.forEach { item ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    AmalRow(item, values[item.id], readOnly, color) { onChange(item.id, it) }
                }
            }
        }
    }
}

@Composable
private fun AmalRow(item: DailyFormItem, value: Any?, readOnly: Boolean, color: Color, onChange: (Any) -> Unit) {
    when (item.inputType) {
        "BOOLEAN" -> {
            val checked = value == true
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !readOnly) { onChange(!checked) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null,
                    tint = if (checked) color else MaterialTheme.colorScheme.outline, modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(12.dp))
                AmalTitle(item, Modifier.weight(1f))
            }
        }
        "TEXT" -> Column(Modifier.padding(vertical = 6.dp)) {
            AmalTitle(item, Modifier)
            OutlinedTextField(value = value as? String ?: "", onValueChange = onChange, enabled = !readOnly, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        else -> {
            val n = (value as? Number)?.toDouble() ?: 0.0
            Column(Modifier.padding(vertical = 6.dp)) {
                AmalTitle(item, Modifier)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    IconButton(onClick = { onChange((n - 1).coerceAtLeast(0.0)) }, enabled = !readOnly && n > 0) { Icon(Icons.Rounded.Remove, contentDescription = "কমান") }
                    var text by remember(n) { mutableStateOf(if (n == 0.0) "" else trimNum(n)) }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { s ->
                            val clean = s.filter { it.isDigit() || it == '.' }.take(6)
                            text = clean
                            onChange(clean.toDoubleOrNull() ?: 0.0)
                        },
                        enabled = !readOnly, singleLine = true, placeholder = { Text("০") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(96.dp),
                    )
                    IconButton(onClick = { onChange(n + 1) }, enabled = !readOnly) { Icon(Icons.Rounded.Add, contentDescription = "বাড়ান") }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        listOfNotNull(item.unit, item.targetValue?.let { "লক্ষ্য ${bn(trimNum(it))}" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val target = item.targetValue
                if (target != null && target > 0) {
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

@Composable
private fun AmalTitle(item: DailyFormItem, modifier: Modifier) {
    Column(modifier) {
        com.muhasabah.app.ui.common.OwnText(item.titleBn, style = MaterialTheme.typography.bodyLarge)
        val extra = listOfNotNull(
            item.dayLabel,
            item.description?.takeIf { it.isNotBlank() },
            if (item.points != 1.0) "${bn(trimNum(item.points))} পয়েন্ট" else null,
        )
        if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
