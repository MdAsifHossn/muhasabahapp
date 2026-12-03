package com.muhasabah.app.ui.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.SiteBridge
import com.muhasabah.app.data.site.SocialGroupDetail
import com.muhasabah.app.data.site.SocialGroupSummary
import com.muhasabah.app.data.site.SocialPickUser
import com.muhasabah.app.data.site.parseSocialGroupDetail
import com.muhasabah.app.data.site.parseSocialGroups
import com.muhasabah.app.data.site.socialAddMembers
import com.muhasabah.app.data.site.socialCreateGroup
import com.muhasabah.app.data.site.socialDeleteGroup
import com.muhasabah.app.data.site.socialLeaveGroup
import com.muhasabah.app.data.site.socialRemoveMember
import com.muhasabah.app.data.site.socialRenameGroup
import com.muhasabah.app.data.site.socialSearchUsers
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.LoadContent
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val GroupAvatarBrush = Brush.linearGradient(listOf(Color(0xFF0F5257), Color(0xFF1A7F82)))
private val FemaleColor = Color(0xFFDB2777)

@Composable
private fun GroupAvatar(size: Int = 46) {
    Box(Modifier.size(size.dp).background(GroupAvatarBrush, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Groups, null, tint = Color(0xFFEBE6DA), modifier = Modifier.size((size * 0.48).dp))
    }
}

@Composable
private fun PersonAvatar(name: String, gender: String?) {
    val color = if (gender == "FEMALE") FemaleColor else MaterialTheme.colorScheme.primary
    Box(Modifier.size(36.dp).background(color.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1), color = color, fontWeight = FontWeight.Bold)
    }
}

// ── /dashboard/groups ────────────────────────────────────────────────────

@Composable
fun GroupsScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("groups") { parseSocialGroups(site.page("/dashboard/groups")) }
    var creating by remember { mutableStateOf(false) }
    RefreshOnResume(loader)
    val data = loader.value
    val unread = data?.groups?.sumOf { it.unread } ?: 0
    Scaffold(
        topBar = {
            AppTopBar(
                "গ্রুপ চ্যাট",
                subtitle = data?.let { if (unread > 0) bn(unread) + "টি নতুন" else bn(it.groups.size) + "টি গ্রুপ" },
                onBack = nav::back,
            )
        },
        floatingActionButton = {
            if (data?.canCreate == true) {
                androidx.compose.material3.ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Rounded.Add, null) },
                    text = { Text("নতুন গ্রুপ") },
                )
            }
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LoadContent(loader) { list ->
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp)) {
                    if (list.groups.isEmpty()) {
                        item {
                            EmptyState(
                                Icons.Rounded.Groups,
                                "কোনো গ্রুপ নেই",
                                if (list.canCreate) "এখনো কোনো গ্রুপ নেই। \"নতুন গ্রুপ\" বোতামে চেপে নিজের পছন্দের সদস্যদের নিয়ে গ্রুপ খুলুন — সবাই বার্তা পাঠাতে, উত্তর দিতে ও প্রতিক্রিয়া জানাতে পারবেন।"
                                else "আপনি এখনো কোনো গ্রুপে নেই। উস্তাদজি বা গ্রুপ-নির্মাতা আপনাকে যোগ করলে এখানে দেখতে পাবেন। গ্রুপ খোলার অনুমতি উস্তাদজি দিতে পারেন।",
                            )
                        }
                    } else {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                list.groups.forEachIndexed { i, g ->
                                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    GroupRow(g) { nav.open("social/group/${g.id}") }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "জায়গা বাঁচাতে গ্রুপ ও ব্যক্তিগত বার্তা ৭ দিন পর স্বয়ংক্রিয়ভাবে মুছে যায়।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
    if (creating) {
        CreateGroupSheet(
            site = site,
            onDismiss = { creating = false },
            onCreated = { id ->
                creating = false
                loader.refresh()
                nav.open("social/group/$id")
            },
        )
    }
}

@Composable
private fun GroupRow(g: SocialGroupSummary, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val hasUnread = g.unread > 0
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        GroupAvatar()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.name, style = MaterialTheme.typography.titleSmall, fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            when {
                g.lastDeleted -> Text("বার্তাটি মুছে ফেলা হয়েছে", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = scheme.onSurfaceVariant, maxLines = 1)
                else -> Text(
                    if (g.lastBody.isNotBlank()) "${g.lastSender}: ${g.lastBody}" else bn(g.memberCount) + " জন সদস্য",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal,
                    color = if (hasUnread) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (g.lastBody.isNotBlank()) ChatFormat.stamp(g.lastAt) else "",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasUnread) scheme.primary else scheme.onSurfaceVariant,
                fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
            )
            Spacer(Modifier.height(6.dp))
            if (hasUnread) {
                Box(Modifier.heightIn(min = 22.dp).background(scheme.primary, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
                    Text(bn(g.unread), color = scheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            } else Spacer(Modifier.height(22.dp))
        }
    }
}

// ── User picker (website's UserPicker: name search + multi-select) ───────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserPicker(site: SiteBridge, selected: List<SocialPickUser>, onChange: (List<SocialPickUser>) -> Unit, excludeIds: Set<String> = emptySet()) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SocialPickUser>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        if (query.isNotEmpty()) delay(300)
        loading = true
        results = try { site.socialSearchUsers(query) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
        loading = false
    }
    val chosen = selected.map { it.id }.toSet()
    val visible = results.filter { it.id !in excludeIds }
    fun toggle(u: SocialPickUser) = onChange(if (u.id in chosen) selected.filter { it.id != u.id } else selected + u)
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (selected.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                selected.forEach { u ->
                    InputChip(selected = true, onClick = { toggle(u) }, label = { Text(u.name) }, trailingIcon = { Icon(Icons.Rounded.Close, "${u.name} বাদ দিন", Modifier.size(16.dp)) })
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(60) },
            placeholder = { Text("নাম দিয়ে খুঁজুন…") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, scheme.outlineVariant), color = scheme.surface) {
            Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                when {
                    loading && visible.isEmpty() -> Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("খোঁজা হচ্ছে…", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    visible.isEmpty() -> Text("কাউকে পাওয়া যায়নি", Modifier.fillMaxWidth().padding(20.dp), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    else -> visible.forEachIndexed { i, u ->
                        if (i > 0) HorizontalDivider(color = scheme.outlineVariant)
                        val on = u.id in chosen
                        Row(
                            Modifier.fillMaxWidth().background(if (on) scheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent).clickable { toggle(u) }.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PersonAvatar(u.name, u.gender)
                            Spacer(Modifier.width(10.dp))
                            Text(u.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val tag = when {
                                u.isUstadh -> "উস্তাদজি" to scheme.tertiary
                                u.gender == "FEMALE" -> "বোন" to FemaleColor
                                u.gender == "MALE" -> "ভাই" to scheme.primary
                                else -> null
                            }
                            tag?.let { (t, c) ->
                                Text(t, color = c, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.background(c.copy(alpha = 0.12f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Icon(if (on) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (on) scheme.primary else scheme.outline)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupSheet(site: SiteBridge, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<List<SocialPickUser>>(emptyList()) }
    var pending by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("নতুন গ্রুপ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("নাম দিন ও সদস্য বেছে নিন। পরে আরও সদস্য যোগ করা যাবে।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("গ্রুপের নাম") },
                placeholder = { Text("যেমন: কুরআন শিক্ষা হালাকা") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("সদস্য যোগ করুন", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            UserPicker(site, picked, { picked = it })
            Button(
                onClick = {
                    if (pending) return@Button
                    pending = true
                    scope.launch {
                        try {
                            val id = site.socialCreateGroup(name, picked.map { it.id })
                            toast("গ্রুপ তৈরি হয়েছে")
                            onCreated(id)
                        } catch (e: CancellationException) { throw e } catch (e: Exception) {
                            toast(e.socialMessage("গ্রুপ তৈরি করা যায়নি।"))
                        } finally { pending = false }
                    }
                },
                enabled = !pending && name.trim().length >= 2,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (pending) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary); Spacer(Modifier.width(8.dp)) }
                Text("গ্রুপ তৈরি করুন" + if (picked.isNotEmpty()) " (${bn(picked.size)} জন যোগ হবেন)" else "")
            }
        }
    }
}

// ── /dashboard/groups?group=<id> ─────────────────────────────────────────

@Composable
fun GroupThreadScreen(groupId: String) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader(groupId) { parseSocialGroupDetail(site.page("/dashboard/groups?group=$groupId")) }
    var showInfo by remember { mutableStateOf(false) }
    val detail = loader.value
    if (detail == null) {
        Scaffold(topBar = { AppTopBar("গ্রুপ চ্যাট", onBack = nav::back) }) { p ->
            Box(Modifier.padding(p)) {
                if (loader.state is com.muhasabah.app.ui.common.Load.Ready) {
                    EmptyState(Icons.Rounded.Groups, "গ্রুপটি পাওয়া যায়নি", "আপনি এই গ্রুপের সদস্য নন, অথবা গ্রুপটি মুছে ফেলা হয়েছে।")
                } else LoadContent(loader) {}
            }
        }
        return
    }
    ChatThread(
        groupId = groupId,
        initialMessages = detail.messages,
        title = detail.info.name,
        subtitle = bn(detail.info.members.size) + " জন সদস্য",
        canModerate = detail.info.isAdmin,
        onBack = nav::back,
        headerActions = { IconButton(onClick = { showInfo = true }) { Icon(Icons.Rounded.Info, contentDescription = "গ্রুপের তথ্য") } },
    )
    if (showInfo) {
        GroupInfoSheet(
            site = site,
            detail = detail,
            onDismiss = { showInfo = false },
            onChanged = loader.refresh,
            onGone = { showInfo = false; nav.back() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupInfoSheet(site: SiteBridge, detail: SocialGroupDetail, onDismiss: () -> Unit, onChanged: () -> Unit, onGone: () -> Unit) {
    val group = detail.info
    val me = detail.currentUserId
    val isCreator = group.createdById == me
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var busy by remember { mutableStateOf<String?>(null) }
    var name by remember(group.name) { mutableStateOf(group.name) }
    var adding by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<List<SocialPickUser>>(emptyList()) }
    var confirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    fun run(key: String, success: String, after: () -> Unit = {}, task: suspend () -> Unit) {
        if (busy != null) return
        busy = key
        scope.launch {
            try {
                task()
                toast(success)
                after()
                onChanged()
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                toast(e.socialMessage("কাজটি সম্পন্ন করা যায়নি।"))
            } finally { busy = null }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GroupAvatar(52)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(group.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(bn(group.members.size) + " জন সদস্য", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }

            if (group.isAdmin) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("গ্রুপের নাম") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { run("rename", "নাম বদলানো হয়েছে") { site.socialRenameGroup(group.id, name) } },
                        enabled = busy == null && name.trim() != group.name && name.trim().length >= 2,
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("সংরক্ষণ") }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("সদস্য", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (group.isAdmin && detail.canAdd) {
                    TextButton(onClick = { adding = !adding }) {
                        Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (adding) "বন্ধ করুন" else "সদস্য যোগ করুন")
                    }
                }
            }
            if (adding) {
                Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, scheme.outlineVariant), color = scheme.surface) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        UserPicker(site, picked, { picked = it }, excludeIds = group.members.map { it.userId }.toSet())
                        Button(
                            onClick = {
                                run("add", "সদস্য যোগ হয়েছে", after = { picked = emptyList(); adding = false }) {
                                    site.socialAddMembers(group.id, picked.map { it.id })
                                }
                            },
                            enabled = picked.isNotEmpty() && busy == null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(bn(picked.size) + " জনকে যোগ করুন") }
                    }
                }
            }
            Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, scheme.outlineVariant), color = scheme.surface) {
                Column {
                    group.members.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider(color = scheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PersonAvatar(m.name, m.gender)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                m.name + if (m.userId == me) " (আপনি)" else "",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            when {
                                m.isCreator -> Row(
                                    Modifier.background(scheme.tertiary.copy(alpha = 0.14f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.WorkspacePremium, null, tint = scheme.tertiary, modifier = Modifier.size(12.dp))
                                    Text(" নির্মাতা", color = scheme.tertiary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }
                                m.isAdmin -> Text("অ্যাডমিন", color = scheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.background(scheme.primaryContainer, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                            if (group.isAdmin && !m.isCreator && m.userId != me) {
                                IconButton(
                                    enabled = busy == null,
                                    onClick = {
                                        confirm = Triple("সদস্য সরান", "${m.name} কে গ্রুপ থেকে সরাবেন?") {
                                            run("rm-${m.userId}", "সদস্য সরানো হয়েছে") { site.socialRemoveMember(group.id, m.userId) }
                                        }
                                    },
                                ) { Icon(Icons.Rounded.PersonRemove, "${m.name} কে সরান", tint = scheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        confirm = Triple("গ্রুপ ছাড়ুন", "আপনি কি এই গ্রুপ ছেড়ে যেতে চান?") {
                            run("leave", "গ্রুপ ছেড়েছেন", after = onGone) { site.socialLeaveGroup(group.id) }
                        }
                    },
                    enabled = busy == null,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("গ্রুপ ছাড়ুন")
                }
                if (isCreator) {
                    Button(
                        onClick = {
                            confirm = Triple("গ্রুপ মুছুন", "গ্রুপ ও এর সব বার্তা স্থায়ীভাবে মুছে যাবে। নিশ্চিত?") {
                                run("delete", "গ্রুপ মুছে ফেলা হয়েছে", after = onGone) { site.socialDeleteGroup(group.id) }
                            }
                        },
                        enabled = busy == null,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.errorContainer, contentColor = scheme.error),
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("গ্রুপ মুছুন")
                    }
                }
            }
            if (busy != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
            Text("গ্রুপের সব বার্তা ৭ দিন পর স্বয়ংক্রিয়ভাবে মুছে যায়।", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }

    confirm?.let { (title, text, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { confirm = null; action() }) { Text("হ্যাঁ") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("বাতিল") } },
        )
    }
}
