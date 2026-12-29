package com.muhasabah.app.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffAmalItem
import com.muhasabah.app.data.site.StaffAmalItemInput
import com.muhasabah.app.data.site.StaffAmalItems
import com.muhasabah.app.data.site.deleteStaffAmalItem
import com.muhasabah.app.data.site.moveStaffAmalItem
import com.muhasabah.app.data.site.parseStaffAmalItems
import com.muhasabah.app.data.site.saveStaffAmalItem
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.data.site.toggleStaffAmalItem
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.dashboard.categoryColor

private val ITEM_AUDIENCE = mapOf("ALL" to "সবার জন্য", "MALE" to "ভাইদের জন্য", "FEMALE" to "বোনদের জন্য")

private fun matchesTab(item: StaffAmalItem, tab: String) = when (tab) {
    "men" -> item.genderScope != "FEMALE"
    "women" -> item.genderScope != "MALE"
    "jumuah" -> item.category == "JUMUAH" || item.specificDay == "FRIDAY"
    else -> true
}

private fun targetText(item: StaffAmalItem): String = when (item.inputType) {
    "BOOLEAN" -> "হ্যাঁ / না"
    "TEXT" -> "লিখিত"
    else -> item.targetValue?.takeIf { it > 0 }?.let { "লক্ষ্য ${bn(trimNum(it))} ${item.unit.orEmpty()}".trim() } ?: (STAFF_INPUT_LABELS[item.inputType] ?: item.inputType)
}

/** /dashboard/amal-items (and /men, /women) — আমলের তালিকা / আমল আইটেম ব্যবস্থাপনা. */
@Composable
fun StaffAmalItemsScreen(page: String) {
    val site = app().site
    val nav = nav()
    val path = when (page) { "men" -> "/dashboard/amal-items/men"; "women" -> "/dashboard/amal-items/women"; else -> "/dashboard/amal-items" }
    val loader = rememberLoader("staff-amal-$page") { parseStaffAmalItems(site.staffPage(path)) }
    var editing by remember { mutableStateOf<StaffAmalItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(page) }
    Scaffold(
        topBar = { AppTopBar(title = "আমল আইটেম ব্যবস্থাপনা", subtitle = "উস্তাদ প্যানেল", onBack = nav::back) },
        floatingActionButton = {
            if (loader.value != null) ExtendedFloatingActionButton(onClick = { creating = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("নতুন আমল") })
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { data ->
                val runner = rememberStaffRunner(loader.refresh)
                AmalItemsBody(data, tab, { tab = it }, runner) { editing = it }
                if (creating || editing != null) {
                    val item = editing
                    StaffSheet(
                        title = if (item != null) "আমল সম্পাদনা" else "নতুন আমল যোগ করুন",
                        description = "পরিবর্তন সাথে সাথে সদস্যদের আমলনামায় প্রযোজ্য হবে।",
                        onClose = { if (!runner.busy) { editing = null; creating = false } },
                    ) {
                        val defaultAudience = when (tab) { "men" -> "MALE"; "women" -> "FEMALE"; else -> "ALL" }
                        ItemForm(item, defaultAudience, runner) { editing = null; creating = false }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmalItemsBody(data: StaffAmalItems, tab: String, onTab: (String) -> Unit, runner: StaffRunner, onEdit: (StaffAmalItem) -> Unit) {
    val site = app().site
    var query by rememberSaveable { mutableStateOf("") }
    var showInactive by rememberSaveable { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf<StaffAmalItem?>(null) }
    val canEdit = { item: StaffAmalItem -> data.isAdmin || item.createdById == data.currentUserId }
    val needle = query.trim().lowercase()
    val filtered = data.items.filter {
        matchesTab(it, tab) && (showInactive || it.isActive) &&
            (needle.isEmpty() || "${it.titleBn} ${it.description.orEmpty()} ${STAFF_CATEGORY_LABELS[it.category].orEmpty()}".lowercase().contains(needle))
    }
    val grouped = filtered.groupBy { it.category }.toList()

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                if (data.isAdmin) "ভাই ও বোনদের আমলনামার আমল, পয়েন্ট, দিন ও ওজর-অব্যাহতি নির্ধারণ করুন। উস্তাদজি হিসেবে আপনি সব আমল সম্পাদনা করতে পারবেন।"
                else "নতুন আমল যোগ করুন এবং নিজের যোগ করা আমল সম্পাদনা করুন। মূল (ডিফল্ট) তালিকা শুধু উস্তাদজি পরিবর্তন করতে পারেন।",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("ভাইয়েরা আজ যা দেখবেন", data.preview.male, StaffInfo),
                    Triple("বোনেরা আজ যা দেখবেন", data.preview.female, StaffFemale),
                ).forEach { (label, c, color) ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = color)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("$label (${data.preview.todayLabel})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${bn(c.today)}টি আমল • ${bn(trimNum(c.points))} পয়েন্ট", fontWeight = FontWeight.Bold)
                                if (!data.preview.isFriday) Text("শুক্রবারে ${bn(c.friday)}টি (জুমার আমলসহ)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item { StaffSearchField(query, "আমল খুঁজুন", { query = it }) }
        item {
            StaffSegmented(tab, listOf(
                Triple("all", "সব আমল", data.items.size),
                Triple("men", "ভাইদের", data.items.count { matchesTab(it, "men") }),
                Triple("women", "বোনদের", data.items.count { matchesTab(it, "women") }),
                Triple("jumuah", "জুমা", data.items.count { matchesTab(it, "jumuah") }),
            ), onTab)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showInactive, onCheckedChange = { showInactive = it })
                Text("বন্ধ (নিষ্ক্রিয়) আমলও দেখান", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (grouped.isEmpty()) item { StaffEmpty("এই তালিকায় কোনো আমল নেই।") }
        grouped.forEach { (category, list) ->
            item(key = "h-$category") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(categoryColor(category)))
                    Spacer(Modifier.width(8.dp))
                    Text(STAFF_CATEGORY_LABELS[category] ?: category, fontWeight = FontWeight.Bold, color = categoryColor(category))
                    Spacer(Modifier.width(8.dp))
                    StaffPill(bn(list.size), MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(list, key = { it.id }) { item ->
                val editable = canEdit(item)
                SectionCard(Modifier.alpha(if (item.isActive) 1f else 0.6f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                com.muhasabah.app.ui.common.OwnText(item.titleBn, fontWeight = FontWeight.SemiBold)
                                item.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            if (editable) {
                                Switch(checked = item.isActive, enabled = !runner.busy, onCheckedChange = {
                                    runner.run(if (item.isActive) "আমলটি বন্ধ করা হয়েছে।" else "আমলটি চালু করা হয়েছে।", "দুঃখিত, কাজটি সম্পন্ন হয়নি।") { site.toggleStaffAmalItem(item.id) }
                                })
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StaffPill(ITEM_AUDIENCE[item.genderScope] ?: item.genderScope, when (item.genderScope) { "MALE" -> StaffInfo; "FEMALE" -> StaffFemale; else -> MaterialTheme.colorScheme.onSurfaceVariant })
                            StaffPill(targetText(item), MaterialTheme.colorScheme.onSurfaceVariant)
                            StaffPill("+${bn(trimNum(item.points))} পয়েন্ট", StaffGold)
                            item.specificDay?.let { StaffPill("শুধু ${STAFF_WEEKDAY_LABELS[it] ?: it}", MaterialTheme.colorScheme.primary, Icons.Rounded.CalendarMonth) }
                            if (item.exemptOnPeriod) StaffPill("ওজরের দিনে অব্যাহতি", StaffFemale, Icons.Rounded.WaterDrop)
                            if (!item.isActive) StaffPill("বন্ধ", StaffDanger)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (item.createdById != null) "যোগ করেছেন: ${item.creatorName ?: "অজানা"}" else "মূল তালিকা",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!editable) {
                                Text(" • ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(" শুধু উস্তাদজি/নির্মাতা সম্পাদনা করতে পারবেন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (editable) {
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StaffOutlinedAction("সম্পাদনা", icon = Icons.Rounded.Edit) { onEdit(item) }
                                Spacer(Modifier.weight(1f))
                                IconButton(enabled = !runner.busy, onClick = { runner.run("ক্রম পরিবর্তন হয়েছে।", "দুঃখিত, কাজটি সম্পন্ন হয়নি।") { site.moveStaffAmalItem(item.id, up = true) } }) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "উপরে সরান")
                                }
                                IconButton(enabled = !runner.busy, onClick = { runner.run("ক্রম পরিবর্তন হয়েছে।", "দুঃখিত, কাজটি সম্পন্ন হয়নি।") { site.moveStaffAmalItem(item.id, up = false) } }) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "নিচে সরান")
                                }
                                IconButton(enabled = !runner.busy, onClick = { confirmDelete = item }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "মুছে ফেলুন", tint = StaffDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { item ->
        StaffConfirm(
            "আমল মুছবেন?",
            "“${item.titleBn}” মুছে ফেলবেন? কেউ আগে এটি পূরণ করে থাকলে মুছে না ফেলে বন্ধ (নিষ্ক্রিয়) করা হবে।",
            "মুছুন",
            onConfirm = {
                runner.run(null, "দুঃখিত, কাজটি সম্পন্ন হয়নি।") {
                    if (site.deleteStaffAmalItem(item.id)) "আগের রিপোর্ট ঠিক রাখতে আমলটি মুছে না ফেলে বন্ধ করা হয়েছে।" else "আমলটি মুছে ফেলা হয়েছে।"
                }
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun ItemForm(item: StaffAmalItem?, defaultAudience: String, runner: StaffRunner, onDone: () -> Unit) {
    val site = app().site
    var title by remember { mutableStateOf(item?.titleBn.orEmpty()) }
    var desc by remember { mutableStateOf(item?.description.orEmpty()) }
    var category by remember { mutableStateOf(item?.category ?: "SALAH") }
    var audience by remember { mutableStateOf(item?.genderScope ?: defaultAudience) }
    var inputType by remember { mutableStateOf(item?.inputType ?: "BOOLEAN") }
    var points by remember { mutableStateOf(item?.points?.let(::trimNum) ?: "1") }
    var target by remember { mutableStateOf(item?.targetValue?.let(::trimNum).orEmpty()) }
    var unit by remember { mutableStateOf(item?.unit.orEmpty()) }
    // The website's day select defaults to Friday for a new জুমা amal (keyed on category).
    var day by remember { mutableStateOf(item?.specificDay ?: "") }
    var active by remember { mutableStateOf(item?.isActive ?: true) }
    var exempt by remember { mutableStateOf(item?.exemptOnPeriod ?: (category == "SALAH")) }
    var required by remember { mutableStateOf(item?.isRequired ?: false) }
    val numeric = inputType != "BOOLEAN" && inputType != "TEXT"

    OutlinedTextField(title, { title = it.take(160) }, label = { Text("আমলের নাম") }, placeholder = { Text("যেমন: ফজর — জামাতের সাথে তাকবীরে উলা") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(desc, { desc = it.take(500) }, label = { Text("সংক্ষিপ্ত নির্দেশনা (ঐচ্ছিক)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StaffSelect("বিভাগ", category, STAFF_CATEGORY_LABELS.toList(), {
            category = it
            if (item == null) day = if (it == "JUMUAH") "FRIDAY" else ""
        }, Modifier.weight(1f))
        StaffSelect("কার জন্য", audience, listOf("ALL" to "সবার জন্য", "MALE" to "শুধু ভাইদের", "FEMALE" to "শুধু বোনদের"), { audience = it }, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StaffSelect("পূরণের ধরন", inputType, STAFF_INPUT_LABELS.toList(), { inputType = it }, Modifier.weight(1f))
        OutlinedTextField(
            points, { points = it.filter { c -> c.isDigit() || c == '.' }.take(6) }, label = { Text("পয়েন্ট") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
        )
    }
    if (numeric) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                target, { target = it.filter { c -> c.isDigit() || c == '.' }.take(7) }, label = { Text("লক্ষ্য") }, placeholder = { Text("যেমন ১০০") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
            )
            OutlinedTextField(unit, { unit = it.take(40) }, label = { Text("একক") }, placeholder = { Text("বার / মিনিট / পৃষ্ঠা") }, singleLine = true, modifier = Modifier.weight(1f))
        }
    }
    StaffSelect("কোন দিন", day, listOf("" to "প্রতিদিন") + STAFF_WEEKDAY_LABELS.map { it.key to "শুধু ${it.value}" }, { day = it })
    StaffCheck("চালু রাখুন", "বন্ধ থাকলে সদস্যদের আমলনামায় দেখাবে না।", active, { active = it })
    StaffCheck("ওজরের দিনে প্রযোজ্য নয়", "নামাজ, রোজা, তিলাওয়াতের মতো আমল — বোনদের শরয়ী ওজরের দিনে বাদ যাবে, মিস ধরা হবে না।", exempt, { exempt = it })
    StaffCheck("গুরুত্বপূর্ণ (আবশ্যক) আমল", "আমলনামায় বিশেষভাবে চিহ্নিত হবে।", required, { required = it })
    val pointsOk = (points.toDoubleOrNull() ?: 0.0) > 0
    StaffSubmitButton(if (item != null) "পরিবর্তন সংরক্ষণ" else "আমল যোগ করুন", runner.busy, enabled = title.trim().length >= 2 && pointsOk) {
        runner.run(if (item == null) "নতুন আমল যোগ হয়েছে।" else "আমল আপডেট হয়েছে।", "দুঃখিত, কাজটি সম্পন্ন হয়নি।", after = onDone) {
            site.saveStaffAmalItem(
                item?.id,
                StaffAmalItemInput(title, desc, category, audience, inputType, points, target, unit, day, active, exempt, required),
            )
        }
    }
    Spacer(Modifier.size(1.dp).background(Color.Transparent))
}
