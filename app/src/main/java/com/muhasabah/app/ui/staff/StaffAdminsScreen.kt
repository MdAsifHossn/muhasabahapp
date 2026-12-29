package com.muhasabah.app.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffUsers
import com.muhasabah.app.data.site.parseStaffUsers
import com.muhasabah.app.data.site.setStaffAmalAdmin
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader

/**
 * উস্তাদ প্যানেল → অ্যাডমিন বানান: one switch per member. An admin keeps filling their own amalnama and
 * also sees everyone's khata, writes reviews/comments and is notified of submissions.
 */
@Composable
fun StaffAdminsScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-admins") { parseStaffUsers(site.staffPage("/dashboard/admin/members")) }
    Scaffold(topBar = { AppTopBar("অ্যাডমিন বানান", subtitle = "কে সবার আমলনামা দেখবে ও মতামত দেবে", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { AdminsBody(it, loader.refresh) }
        }
    }
}

@Composable
private fun AdminsBody(data: StaffUsers, refresh: () -> Unit) {
    val site = app().site
    val runner = rememberStaffRunner(refresh)
    var query by rememberSaveable { mutableStateOf("") }
    val members = data.users.filter { it.role == "MEMBER" && it.isActive }
    // The website reports `amalAdmin` only once its admin update is deployed.
    val supported = data.users.any { it.amalAdmin != null }
    val admins = members.filter { it.amalAdmin == true }
    val needle = query.trim().lowercase()
    val shown = members.filter { needle.isEmpty() || "${it.name} ${it.email}".lowercase().contains(needle) }
        .sortedWith(compareByDescending<com.muhasabah.app.data.site.StaffUser> { it.amalAdmin == true }.thenBy { it.name })

    LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("অ্যাডমিন যা পারবেন", fontWeight = FontWeight.Bold)
                    listOf(
                        "নিজের আমলনামা আগের মতোই পূরণ করবেন",
                        "সবার আজকের জমার অবস্থা ও যেকোনো সদস্যের আমলের খাতা দেখবেন",
                        "রিভিউ ও মন্তব্য দিয়ে তদারকি করবেন",
                        "কেউ আমলনামা জমা দিলে নোটিফিকেশন পাবেন",
                    ).forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text(
                        "সদস্য ব্যবস্থাপনা, পাসওয়ার্ড, নোটিশ, আমলের তালিকা ও সাইট সেটিংস শুধু উস্তাদজির কাছে থাকবে।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!supported) item {
            SectionCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = StaffWarning, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("ওয়েবসাইট আপডেট দরকার", fontWeight = FontWeight.Bold, color = StaffWarning)
                        Text(
                            "অ্যাডমিন ক্ষমতা সার্ভারে রাখা হয়, তাই ওয়েবসাইটে ছোট একটি আপডেট লাগানো না হলে সুইচগুলো কাজ করবে না। আপডেট লাগানোর পর এই পাতা টেনে রিফ্রেশ করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("সদস্যরা", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StaffPill("অ্যাডমিন ${bn(admins.size)} জন", StaffGold)
            }
        }
        item { StaffSearchField(query, "সদস্যের নাম খুঁজুন", { query = it }) }
        if (shown.isEmpty()) item { StaffEmpty("কোনো সদস্য পাওয়া যায়নি।") }
        items(shown, key = { it.id }) { u ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StaffAvatar(u.name, u.gender == "FEMALE", 38)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(u.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (u.amalAdmin == true) "অ্যাডমিন" else u.email,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (u.amalAdmin == true) StaffGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Switch(
                        checked = u.amalAdmin == true,
                        enabled = !runner.busy,
                        onCheckedChange = { next ->
                            runner.run(null) {
                                try {
                                    site.setStaffAmalAdmin(u.id, next)
                                } catch (e: com.muhasabah.app.data.ApiException) {
                                    if (!supported) throw com.muhasabah.app.data.ApiException("অ্যাডমিন ক্ষমতা সংরক্ষণ হবে ওয়েবসাইটে আপডেট লাগানোর পর।") else throw e
                                }
                            }
                        },
                    )
                }
            }
        }
        item { Spacer(Modifier.fillMaxWidth().padding(4.dp)) }
    }
}
