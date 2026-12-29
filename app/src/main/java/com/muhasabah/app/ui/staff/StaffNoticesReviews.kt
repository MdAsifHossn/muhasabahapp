package com.muhasabah.app.ui.staff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.site.StaffNotice
import com.muhasabah.app.data.site.StaffReviewCard
import com.muhasabah.app.data.site.StaffReviewsPage
import com.muhasabah.app.data.site.createStaffNotice
import com.muhasabah.app.data.site.deleteStaffNotice
import com.muhasabah.app.data.site.deleteStaffReview
import com.muhasabah.app.data.site.parseStaffNotices
import com.muhasabah.app.data.site.parseStaffReviews
import com.muhasabah.app.data.site.saveStaffReview
import com.muhasabah.app.data.site.staffPage
import com.muhasabah.app.data.site.toggleStaffNoticePin
import com.muhasabah.app.data.site.updateStaffNotice
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader

// ── /dashboard/ustad/notices — নোটিশ দিন ─────────────────────────────────

private val AUDIENCE_TEXT = mapOf("ALL" to "সবার জন্য", "MALE" to "ভাইদের জন্য", "FEMALE" to "বোনদের জন্য")

@Composable
fun StaffNoticesScreen() {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-notices") { parseStaffNotices(site.staffPage("/dashboard/ustad/notices")) }
    val runner = rememberStaffRunner(loader.refresh)
    // null = closed; "" = new; id = editing that notice.
    var editor by remember { mutableStateOf<StaffNotice?>(null) }
    var composing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<StaffNotice?>(null) }

    Scaffold(
        topBar = { AppTopBar(title = "নোটিশ বোর্ড", subtitle = "উস্তাদ প্যানেল", onBack = nav::back) },
        floatingActionButton = {
            if (loader.value != null) ExtendedFloatingActionButton(onClick = { composing = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("নতুন নোটিশ") })
        },
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { notices ->
                LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Text(
                            "সবার জন্য, শুধু ভাইদের বা শুধু বোনদের জন্য নোটিশ দিন। সদস্যরা হোম পেজ ও নোটিশ বোর্ডে দেখতে পাবেন।",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item { Text("প্রকাশিত নোটিশ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    if (notices.isEmpty()) item { StaffEmpty("এখনও কোনো নোটিশ নেই", "প্রথম নোটিশটি লিখে সদস্যদের জানিয়ে দিন।") }
                    items(notices, key = { it.id }) { n -> NoticeCard(n, runner, onEdit = { editor = n }, onDelete = { confirm = n }) }
                }
            }
        }
    }

    if (composing || editor != null) {
        val initial = editor
        StaffSheet(
            title = if (initial != null) "নোটিশ সম্পাদনা" else "নতুন নোটিশ",
            description = if (initial != null) "প্রকাশিত নোটিশের তথ্য সংশোধন করুন।" else null,
            onClose = { if (!runner.busy) { composing = false; editor = null } },
        ) {
            NoticeForm(initial, runner) { composing = false; editor = null }
        }
    }
    confirm?.let { n ->
        StaffConfirm("নোটিশ মুছবেন?", "এই নোটিশ মুছে ফেলবেন?", "মুছুন", onConfirm = {
            runner.run("নোটিশ মুছে ফেলা হয়েছে।") { site.deleteStaffNotice(n.id) }
        }, onDismiss = { confirm = null })
    }
}


@Composable
private fun NoticeForm(initial: StaffNotice?, runner: StaffRunner, onDone: () -> Unit) {
    val site = app().site
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(initial?.body.orEmpty()) }
    var audience by rememberSaveable { mutableStateOf(initial?.audience ?: "ALL") }
    var pinned by rememberSaveable { mutableStateOf(initial?.pinned ?: false) }
    OutlinedTextField(title, { if (it.length <= 140) title = it }, label = { Text("শিরোনাম") }, placeholder = { Text("যেমন: এই শুক্রবার বিশেষ হালাকা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(body, { if (it.length <= 4000) body = it }, label = { Text("বিস্তারিত") }, placeholder = { Text("সদস্যদের উদ্দেশে আপনার বার্তা…") }, minLines = 5, modifier = Modifier.fillMaxWidth())
    StaffSelect("কারা দেখবেন", audience, listOf("ALL" to "সবাই", "MALE" to "শুধু ভাইয়েরা", "FEMALE" to "শুধু বোনেরা"), { audience = it })
    StaffCheck("উপরে পিন করে রাখুন", null, pinned, { pinned = it })
    StaffSubmitButton(if (initial != null) "নোটিশ আপডেট করুন" else "নোটিশ প্রকাশ করুন", runner.busy, enabled = title.trim().length >= 2 && body.trim().length >= 2) {
        if (initial != null) runner.run("নোটিশ আপডেট হয়েছে।", "নোটিশ প্রকাশ করা যায়নি।", after = onDone) { site.updateStaffNotice(initial.id, title, body, audience, pinned) }
        else runner.run("নোটিশ প্রকাশিত হয়েছে।", "নোটিশ প্রকাশ করা যায়নি।", after = onDone) { site.createStaffNotice(title, body, audience, pinned) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoticeCard(n: StaffNotice, runner: StaffRunner, onEdit: () -> Unit, onDelete: () -> Unit) {
    val site = app().site
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (n.pinned) StaffPill("পিন করা", StaffGold, Icons.Rounded.PushPin)
                StaffPill(AUDIENCE_TEXT[n.audience] ?: n.audience, when (n.audience) { "MALE" -> StaffInfo; "FEMALE" -> StaffFemale; else -> MaterialTheme.colorScheme.primary })
            }
            OwnText(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OwnText(n.body, style = MaterialTheme.typography.bodyMedium)
            Text("${n.authorName} • ${bnDate(n.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (n.canManage) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffOutlinedAction("সম্পাদনা", enabled = !runner.busy, icon = Icons.Rounded.Edit, onClick = onEdit)
                    StaffOutlinedAction(if (n.pinned) "পিন সরান" else "পিন করুন", enabled = !runner.busy, icon = Icons.Rounded.PushPin) {
                        runner.run(if (n.pinned) "পিন সরানো হয়েছে।" else "নোটিশ পিন করা হয়েছে।") { site.toggleStaffNoticePin(n.id) }
                    }
                    StaffOutlinedAction("মুছুন", enabled = !runner.busy, icon = Icons.Rounded.Delete, onClick = onDelete)
                }
            }
        }
    }
}

// ── /dashboard/ustad/reviews — মতামত/রিভিউ লিখুন ─────────────────────────

@Composable
fun StaffReviewsScreen(initialMember: String?) {
    val site = app().site
    val nav = nav()
    val loader = rememberLoader("staff-reviews-$initialMember") {
        parseStaffReviews(site.staffPage("/dashboard/ustad/reviews" + (initialMember?.let { "?member=$it" } ?: "")))
    }
    val runner = rememberStaffRunner(loader.refresh)
    var memberId by rememberSaveable { mutableStateOf(initialMember.orEmpty()) }
    var confirm by remember { mutableStateOf<StaffReviewCard?>(null) }

    Scaffold(topBar = { AppTopBar(title = "সদস্যদের রিভিউ", subtitle = "উস্তাদ প্যানেল", onBack = nav::back) }) { padding ->
        PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = loader.refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            StaffLoad(loader) { page ->
                LazyColumn(contentPadding = StaffListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Text(
                            "সদস্যের আমলনামা দেখে উৎসাহ ও নসীহত দিন। প্রতি সদস্যের জন্য আপনার একটি চলমান রিভিউ থাকে — আবার লিখলে আপডেট হবে।",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item { ReviewComposer(page, memberId, runner) { memberId = it } }
                    item { Text(page.listTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    if (page.reviews.isEmpty()) item { StaffEmpty("এখনও কোনো রিভিউ নেই", "উপরের ফর্ম থেকে প্রথম রিভিউ লিখুন।") }
                    items(page.reviews, key = { it.review.id }) { card ->
                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row {
                                    Column(Modifier.weight(1f)) {
                                        Text(card.review.memberName, fontWeight = FontWeight.Bold)
                                        Text("${card.review.reviewerName} • ${bnDate(card.review.updatedAt, withYear = false)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (card.review.isVisibleToMember) StaffPill("সদস্য দেখতে পাবেন", MaterialTheme.colorScheme.primary, Icons.Rounded.Visibility)
                                    else StaffPill("ব্যক্তিগত নোট", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.VisibilityOff)
                                }
                                OwnText(card.review.comment, style = MaterialTheme.typography.bodyMedium)
                                if (card.review.mine || card.canDelete) {
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (card.review.mine) StaffOutlinedAction("সম্পাদনা", icon = Icons.Rounded.Edit) { memberId = card.review.memberId }
                                        if (card.canDelete) StaffOutlinedAction("মুছুন", enabled = !runner.busy, icon = Icons.Rounded.Delete) { confirm = card }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { c ->
        StaffConfirm("রিভিউ মুছবেন?", "এই রিভিউ মুছে ফেলবেন?", "মুছুন", onConfirm = {
            runner.run("রিভিউ মুছে ফেলা হয়েছে।", "মুছে ফেলা যায়নি।") { site.deleteStaffReview(c.review.id) }
        }, onDismiss = { confirm = null })
    }
}

@Composable
private fun ReviewComposer(page: StaffReviewsPage, memberId: String, runner: StaffRunner, onMember: (String) -> Unit) {
    val site = app().site
    val existing = page.mine.firstOrNull { it.memberId == memberId }
    // Re-seed the text when the member (or the saved review) changes — like the website's keyed textarea.
    var comment by remember(memberId, existing?.comment) { mutableStateOf(existing?.comment.orEmpty()) }
    var visible by remember(memberId, existing?.isVisibleToMember) { mutableStateOf(existing?.isVisibleToMember ?: true) }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("রিভিউ লিখুন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StaffSelect("সদস্য", memberId, listOf("" to "সদস্য নির্বাচন করুন") + page.members.map { it.id to it.label }, onMember)
            OutlinedTextField(
                comment, { if (it.length <= 3000) comment = it },
                label = { Text(if (existing != null) "আপনার রিভিউ (আপডেট করুন)" else "রিভিউ ও নসীহত") },
                supportingText = { Text("সদস্যের আমলনামা দেখে উৎসাহ ও সংশোধনের পরামর্শ লিখুন।") },
                minLines = 5, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            )
            StaffCheck("সদস্যকে দেখানো হবে", "বন্ধ রাখলে এটি শুধু উস্তাদজির ব্যক্তিগত নোট হিসেবে থাকবে।", visible, { visible = it })
            StaffSubmitButton(if (existing != null) "রিভিউ আপডেট করুন" else "রিভিউ সংরক্ষণ করুন", runner.busy, enabled = memberId.isNotEmpty() && comment.trim().length >= 3) {
                runner.run(if (existing != null) "রিভিউ আপডেট হয়েছে।" else "রিভিউ সংরক্ষিত হয়েছে।", "রিভিউ সংরক্ষণ করা যায়নি।") {
                    site.saveStaffReview(memberId, comment, visible)
                }
            }
        }
    }
    Spacer(Modifier.width(0.dp))
}
