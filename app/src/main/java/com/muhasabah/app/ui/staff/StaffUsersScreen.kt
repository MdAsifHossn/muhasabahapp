package com.muhasabah.app.ui.staff

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffUser
import com.muhasabah.app.data.site.StaffUsers
import com.muhasabah.app.data.site.deleteStaffUser
import com.muhasabah.app.data.site.parseStaffUsers
import com.muhasabah.app.data.site.resetStaffUserPassword
import com.muhasabah.app.data.site.saveStaffUser
import com.muhasabah.app.data.site.setStaffGroupCreator
import com.muhasabah.app.data.site.setStaffAmalAdmin
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader

/** /dashboard/admin/members — ব্যবহারকারী ও রোল. */
@Composable
fun StaffUsersScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-users") { parseStaffUsers(site.staffPage("/dashboard/admin/members")) }
    var creating by remember { mutableStateOf(false) }
    Scaffold(
        topBar = { AppTopBar(title = "ব্যবহারকারী ও রোল", subtitle = "উস্তাদ প্যানেল", onBack = nav::back) },
        floatingActionButton = {
            if (loader.value != null) ExtendedFloatingActionButton(onClick = { creating = true }, icon = { Icon(Icons.Rounded.PersonAdd, null) }, text = { Text("নতুন ব্যবহারকারী") })
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { UsersBody(it, creating, { creating = false }, loader.refresh) }
        }
    }
}

private sealed interface UserEditor {
    data object Create : UserEditor
    data class Edit(val user: StaffUser) : UserEditor
    data class Password(val user: StaffUser) : UserEditor
    data class Delete(val user: StaffUser) : UserEditor
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsersBody(data: StaffUsers, creating: Boolean, onCreateClosed: () -> Unit, refresh: () -> Unit) {
    val site = app().site
    val runner = rememberStaffRunner(refresh)
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var role by rememberSaveable { mutableStateOf("ALL") }
    var gender by rememberSaveable { mutableStateOf("ALL") }
    var editor by remember { mutableStateOf<UserEditor?>(null) }
    androidx.compose.runtime.LaunchedEffect(creating) {
        if (creating) { editor = UserEditor.Create; onCreateClosed() }
    }

    val users = data.users
    val filtered = if (picked != null) users.filter { it.id == picked } else users.filter {
        (role == "ALL" || it.role == role) && (gender == "ALL" || it.gender == gender)
    }
    val unset = users.count { it.gender == "OTHER" }

    LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "সদস্য ও উস্তাদজি অ্যাকাউন্ট তৈরি, রোল ও লিঙ্গ নির্ধারণ, পাসওয়ার্ড রিসেট এবং সক্রিয়/নিষ্ক্রিয় করুন।",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            // Four counts in one row.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniStat("মোট", users.size, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                MiniStat("উস্তাদজি", users.count { it.role == "USTADH" }, StaffGold, Modifier.weight(1f))
                MiniStat("সদস্য", users.count { it.role == "MEMBER" }, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MiniStat("নিষ্ক্রিয়", users.count { !it.isActive }, StaffDanger, Modifier.weight(1f))
            }
        }
        if (unset > 0) item {
            Surface(color = StaffWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
                Text(
                    "${bn(unset)} জন ব্যবহারকারীর লিঙ্গ নির্ধারিত নেই — তারা শুধু “সবার” আমল পাচ্ছেন। সম্পাদনা করে পুরুষ/নারী নির্বাচন করুন।",
                    Modifier.padding(14.dp), color = StaffWarning, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item { UserDropdown(users, picked) { picked = it } }
        if (picked == null) item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StaffSelect("রোল", role, listOf(
                    "ALL" to "সব রোল (${bn(users.size)})",
                    "MEMBER" to "${STAFF_ROLE_LABELS.getValue("MEMBER")} (${bn(users.count { it.role == "MEMBER" })})",
                    "USTADH" to "${STAFF_ROLE_LABELS.getValue("USTADH")} (${bn(users.count { it.role == "USTADH" })})",
                ), { role = it }, Modifier.weight(1f))
                StaffSelect("লিঙ্গ", gender, listOf(
                    "ALL" to "সবাই", "MALE" to "ভাই", "FEMALE" to "বোন", "OTHER" to "নির্ধারিত নয়",
                ), { gender = it }, Modifier.weight(1f))
            }
        }
        if (filtered.isEmpty()) item { StaffEmpty("কোনো ব্যবহারকারী পাওয়া যায়নি।") }
        items(filtered, key = { it.id }) { u ->
            SectionCard(Modifier.alpha(if (u.isActive) 1f else 0.7f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        StaffAvatar(u.name, u.gender == "FEMALE", 44)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(u.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                when (u.gender) {
                                    "MALE" -> Text(" (ভাই)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    "FEMALE" -> Text(" (বোন)", style = MaterialTheme.typography.labelMedium, color = StaffFemale, fontWeight = FontWeight.SemiBold)
                                }
                                if (u.id == data.currentUserId) Text(" (আপনি)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                                StaffPill(STAFF_ROLE_LABELS[u.role] ?: u.role, if (u.role == "USTADH") StaffGold else MaterialTheme.colorScheme.onSurfaceVariant)
                                if (u.gender != "MALE" && u.gender != "FEMALE") StaffPill("লিঙ্গ নির্ধারিত নয়", StaffWarning)
                                if (!u.isActive) StaffPill("নিষ্ক্রিয়", StaffDanger)
                                if (u.hideAmalnama) StaffPill("আমলনামা গোপন", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.VisibilityOff)
                                if (u.role == "MEMBER" && u.groupCreator) StaffPill("গ্রুপ নির্মাতা")
                                if (u.role == "MEMBER" && u.amalAdmin == true) StaffPill("অ্যাডমিন", StaffGold)
                            }
                            Text(
                                "যোগদান ${bnDate(u.joinedAt)}" + if (u.hideAmalnama) "" else " • ${bn(u.entryCount)} দিনের আমলনামা",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    if (u.role == "MEMBER") {
                        // অ্যাডমিন ক্ষমতা first: the website stores it as User.amalAdmin (needs the website update to save).
                        val isAdmin = u.amalAdmin == true
                        Surface(color = StaffGold.copy(alpha = 0.10f), shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("অ্যাডমিন ক্ষমতা", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text("সবার আমল দেখবেন, মতামত ও বার্তা দেবেন, জমার নোটিফিকেশন পাবেন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = isAdmin, enabled = !runner.busy && u.isActive, onCheckedChange = { next ->
                                    runner.run(null) {
                                        try {
                                            site.setStaffAmalAdmin(u.id, next)
                                        } catch (e: com.muhasabah.app.data.ApiException) {
                                            if (u.amalAdmin == null) throw com.muhasabah.app.data.ApiException("অ্যাডমিন ক্ষমতা সংরক্ষণ হবে ওয়েবসাইটে আপডেট লাগানোর পর।") else throw e
                                        }
                                    }
                                })
                            }
                        }
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("গ্রুপ তৈরির অনুমতি", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text("গ্রুপ চ্যাট খুলতে ও সদস্য যোগ করতে পারবেন", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = u.groupCreator, enabled = !runner.busy && u.isActive, onCheckedChange = { next ->
                                    runner.run(null) { site.setStaffGroupCreator(u.id, next) }
                                })
                            }
                        }
                    }
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StaffOutlinedAction("সম্পাদনা", Modifier.weight(1f), icon = Icons.Rounded.Edit) { editor = UserEditor.Edit(u) }
                        StaffOutlinedAction("পাসওয়ার্ড", Modifier.weight(1f), icon = Icons.Rounded.Key) { editor = UserEditor.Password(u) }
                        IconButton(onClick = { editor = UserEditor.Delete(u) }, enabled = u.id != data.currentUserId) {
                            Icon(Icons.Rounded.Delete, contentDescription = "${u.name} মুছে ফেলুন", tint = if (u.id != data.currentUserId) StaffDanger else MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    val close = { if (!runner.busy) editor = null }
    when (val e = editor) {
        null -> Unit
        UserEditor.Create, is UserEditor.Edit -> {
            val editing = (e as? UserEditor.Edit)?.user
            StaffSheet(
                title = if (editing != null) "ব্যবহারকারী সম্পাদনা" else "নতুন ব্যবহারকারী",
                description = editing?.email ?: "সদস্য বা উস্তাদজি অ্যাকাউন্ট তৈরি করুন।",
                onClose = close,
            ) { UserForm(editing, editing?.id == data.currentUserId, runner) { editor = null } }
        }
        is UserEditor.Password -> StaffSheet("পাসওয়ার্ড রিসেট", "${e.user.name} — ${e.user.email}", close) {
            var pass by remember { mutableStateOf("") }
            OutlinedTextField(
                pass, { pass = it.take(128) }, label = { Text("নতুন পাসওয়ার্ড") },
                supportingText = { Text("কমপক্ষে ৮ অক্ষর। ব্যবহারকারী সব ডিভাইস থেকে লগআউট হবেন।") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { runner.run(null, after = { editor = null }) { site.resetStaffUserPassword(e.user.id, pass) } }, enabled = pass.length >= 8 && !runner.busy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Key, null)
                Spacer(Modifier.width(6.dp))
                Text(if (runner.busy) "সেট হচ্ছে…" else "পাসওয়ার্ড সেট করুন")
            }
        }
        is UserEditor.Delete -> StaffSheet("অ্যাকাউন্ট মুছে ফেলবেন?", null, close) {
            Text(
                "${e.user.name}-এর অ্যাকাউন্ট, আমলনামা, বই, রিভিউ ও মন্তব্য স্থায়ীভাবে মুছে যাবে। এটি আর ফেরানো যাবে না। শুধু সাময়িক বন্ধ রাখতে চাইলে “সম্পাদনা” থেকে নিষ্ক্রিয় করুন।",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = close, enabled = !runner.busy, modifier = Modifier.weight(1f)) { Text("বাতিল") }
                Button(
                    onClick = { runner.run(null, after = { editor = null }) { site.deleteStaffUser(e.user.id) } },
                    enabled = !runner.busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    modifier = Modifier.weight(1f),
                ) { Text(if (runner.busy) "মুছছে…" else "স্থায়ীভাবে মুছুন") }
            }
        }
    }
}

/** Small count tile; four fit in one row. */
@Composable
private fun MiniStat(label: String, value: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(bn(value), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Every user in one list: "নাম (ভাই)"; picking one shows only that user. */
@Composable
private fun UserDropdown(users: List<StaffUser>, picked: String?, onPick: (String?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val current = users.firstOrNull { it.id == picked }
    fun word(g: String) = when (g) { "MALE" -> " (ভাই)"; "FEMALE" -> " (বোন)"; else -> "" }
    androidx.compose.foundation.layout.Box {
        Surface(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = scheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = scheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    current?.let { it.name + word(it.gender) } ?: "সব ব্যবহারকারী (${bn(users.size)})",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (current != null) IconButton(onClick = { onPick(null) }, modifier = Modifier.padding(0.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "সবাই দেখান")
                } else Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            androidx.compose.material3.DropdownMenuItem(text = { Text("সব ব্যবহারকারী", fontWeight = FontWeight.Bold) }, onClick = { open = false; onPick(null) })
            users.sortedBy { it.name }.forEach { u ->
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(u.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text(word(u.gender), style = MaterialTheme.typography.labelMedium, color = if (u.gender == "FEMALE") StaffFemale else scheme.primary)
                            if (u.role == "USTADH") Text(" · উস্তাদজি", style = MaterialTheme.typography.labelSmall, color = StaffGold)
                            if (!u.isActive) Text(" · নিষ্ক্রিয়", style = MaterialTheme.typography.labelSmall, color = StaffDanger)
                        }
                    },
                    onClick = { open = false; onPick(u.id) },
                )
            }
        }
    }
}

@Composable
private fun UserForm(editing: StaffUser?, isSelf: Boolean, runner: StaffRunner, onDone: () -> Unit) {
    val site = app().site
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var email by remember { mutableStateOf(editing?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(editing?.role ?: "MEMBER") }
    var gender by remember { mutableStateOf(editing?.gender?.takeIf { it != "OTHER" } ?: "") }
    var active by remember { mutableStateOf(editing?.isActive ?: true) }

    OutlinedTextField(name, { name = it.take(100) }, label = { Text("নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(
        email, { email = it.take(160) }, label = { Text("ইমেইল") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false), modifier = Modifier.fillMaxWidth(),
    )
    if (editing == null) {
        OutlinedTextField(
            password, { password = it.take(128) }, label = { Text("পাসওয়ার্ড") },
            supportingText = { Text("কমপক্ষে ৮ অক্ষর। ব্যবহারকারী পরে প্রোফাইল থেকে পরিবর্তন করতে পারবেন।") },
            singleLine = true, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), modifier = Modifier.fillMaxWidth(),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StaffSelect("রোল", role, listOf("MEMBER" to STAFF_ROLE_LABELS.getValue("MEMBER"), "USTADH" to STAFF_ROLE_LABELS.getValue("USTADH")), { role = it }, Modifier.weight(1f), enabled = !isSelf)
        StaffSelect("লিঙ্গ", gender, listOf("" to "নির্বাচন করুন", "MALE" to "পুরুষ", "FEMALE" to "নারী"), { gender = it }, Modifier.weight(1f))
    }
    StaffCheck("অ্যাকাউন্ট সক্রিয়", "নিষ্ক্রিয় করলে সব ডিভাইস থেকে সাথে সাথে লগআউট হয়ে যাবে।", if (isSelf) true else active, { active = it }, enabled = !isSelf)
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
        Text(
            "সদস্য: নিজের আমলনামা • উস্তাদজি: সদস্যদের আমলনামা দেখা, মন্তব্য, রিভিউ, নোটিশ, আমল আইটেম ও সম্পূর্ণ ব্যবস্থাপনা।",
            Modifier.padding(10.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val valid = name.trim().length >= 2 && email.isNotBlank() && gender.isNotEmpty() && (editing != null || password.length >= 8)
    StaffSubmitButton(if (editing != null) "পরিবর্তন সংরক্ষণ" else "ব্যবহারকারী তৈরি করুন", runner.busy, enabled = valid) {
        runner.run(null, after = onDone) {
            site.saveStaffUser(
                userId = editing?.id,
                name = name, email = email,
                password = if (editing == null) password else null,
                // A self-edit keeps the current role and stays active (the website's hidden inputs).
                role = if (isSelf) editing?.role ?: "USTADH" else role,
                gender = gender,
                isActive = if (isSelf) true else active,
            )
        }
    }
}
