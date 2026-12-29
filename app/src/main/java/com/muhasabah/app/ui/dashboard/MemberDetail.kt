package com.muhasabah.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.StaffBoardMember
import com.muhasabah.app.ui.common.AppCard
import com.muhasabah.app.ui.common.FlameBadge
import com.muhasabah.app.ui.common.IconBadge
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.bounceClick
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.theme.tuned

/** What the member sheet shows; built from the members board or, failing that, a leaderboard row. */
internal data class MemberInfo(
    val id: String,
    val name: String,
    val gender: String,
    val takbirCurrent: Int?,
    val takbirBest: Int?,
    /** Days in a row with a submitted amalnama, up to today (today counts once submitted); 7 = "৭+". */
    val submitStreak: Int?,
    val lastSubmitted: String?,
    val hidden: Boolean = false,
) {
    companion object {
        fun of(m: StaffBoardMember) = MemberInfo(
            id = m.id,
            name = m.name,
            gender = m.gender,
            takbirCurrent = if (m.hidden) null else m.streak?.current ?: 0,
            takbirBest = m.streak?.best,
            submitStreak = if (m.hidden) null else submitStreak(m),
            lastSubmitted = m.lastSubmitted,
            hidden = m.hidden,
        )

        private fun submitStreak(m: StaffBoardMember): Int? {
            if (m.spark.isEmpty()) return null
            var days = m.spark
            // Today still open: yesterday's run is still alive.
            if (days.last() == null && m.todayStatus != "submitted") days = days.dropLast(1)
            return days.reversed().takeWhile { it != null }.size
        }
    }
}

internal fun genderWord(gender: String) = when (gender) { "FEMALE" -> "বোন"; "MALE" -> "ভাই"; else -> null }

/** Takbir-e-ula for brothers, awwal waqt for sisters. */
internal fun prayerStreakName(gender: String) = if (gender == "FEMALE") "আউয়াল ওয়াক্ত" else "তাকবীরে উলা"

/** Member sheet: the two streaks first, then the khata (everyone) and message / review (Ustadhji and admins). */
@Composable
internal fun MemberDetail(info: MemberInfo, reviewer: Boolean, open: (String) -> Unit) {
    val p = palette
    com.muhasabah.app.ui.common.SheetColumn(Modifier.padding(horizontal = 16.dp).navigationBarsPadding(), spacing = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(info.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            genderWord(info.gender)?.let {
                Spacer(Modifier.width(8.dp))
                val c = (if (info.gender == "FEMALE") p.female else MaterialTheme.colorScheme.primary).tuned()
                Text(it, color = c, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 3.dp))
            }
        }
        if (info.hidden) {
            Text("এই সদস্য তার আমলনামা গোপন রেখেছেন।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The headline: takbir-e-ula streak. Compact: badge + number on one line, small caption below.
                StatMini(
                    Modifier.weight(1f).fillMaxHeight(),
                    Brush.linearGradient(listOf(p.orange.copy(alpha = 0.18f), p.warning.copy(alpha = 0.08f))),
                    badge = { FlameBadge(30.dp) },
                    value = bn(info.takbirCurrent ?: 0),
                    unit = " দিন টানা",
                    color = p.orange.tuned(),
                    caption = prayerStreakName(info.gender) + (info.takbirBest?.let { " · সর্বোচ্চ ${bn(it)}" } ?: ""),
                )
                val s = info.submitStreak
                StatMini(
                    Modifier.weight(1f).fillMaxHeight(),
                    androidx.compose.ui.graphics.SolidColor(p.success.tuned().copy(alpha = 0.10f)),
                    badge = { IconBadge(Icons.Rounded.EventAvailable, p.success.tuned(), size = 30.dp, iconSize = 18.dp) },
                    value = if (s == null) "—" else bn(s) + if (s >= 7) "+" else "",
                    unit = " দিন জমা",
                    color = p.success.tuned(),
                    caption = "শেষ: ${info.lastSubmitted ?: "কখনো নয়"}",
                )
            }
        }
        val actions = buildList {
            if (!info.hidden) {
                add(Action("আমলের খাতা (৭ দিন)", "/dashboard/amalnama/grid?member=${info.id}&days=7", Icons.Rounded.GridView, MaterialTheme.colorScheme.primary))
                add(Action("আমলের খাতা (৩০ দিন)", "/dashboard/amalnama/grid?member=${info.id}&days=30", Icons.Rounded.Today, p.success.tuned()))
            }
            if (reviewer) {
                add(Action("বার্তা পাঠান", "/dashboard/messages/${info.id}", Icons.Rounded.Forum, p.violet.tuned()))
                add(Action("রিভিউ / ফিডব্যাক লিখুন", "/dashboard/ustad/reviews?member=${info.id}", Icons.Rounded.RateReview, p.orange.tuned()))
            }
        }
        actions.forEach { a ->
            AppCard(Modifier.fillMaxWidth(), onClick = { open(a.href) }, padding = 12.dp, elevation = 3.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(a.icon, a.tint, size = 38.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(a.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StatMini(modifier: Modifier, bg: androidx.compose.ui.graphics.Brush, badge: @Composable () -> Unit, value: String, unit: String, color: Color, caption: String) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        badge()
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 20.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = color)
                Text(unit, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(bottom = 2.dp))
            }
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

private class Action(val label: String, val href: String, val icon: ImageVector, val tint: Color)

internal enum class BoardShow { ALL, PENDING, DONE }

/** সব সদস্য / আজ বাকি / জমা দিয়েছেন — three small tiles that also filter the list. */
@Composable
internal fun MemberCounts(members: List<StaffBoardMember>, show: BoardShow, onShow: (BoardShow) -> Unit) {
    val p = palette
    val pending = members.count { !it.hidden && it.todayStatus != "submitted" }
    val done = members.count { it.todayStatus == "submitted" }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(BoardShow.ALL, "সব সদস্য", members.size) to MaterialTheme.colorScheme.primary,
            Triple(BoardShow.PENDING, "আজ বাকি", pending) to p.danger.tuned(),
            Triple(BoardShow.DONE, "জমা দিয়েছেন", done) to p.success.tuned(),
        ).forEach { (t, color) ->
            val selected = show == t.first
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .bounceClick(pressedScale = 0.96f) { onShow(t.first) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(bn(t.third), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
                Text(t.second, style = com.muhasabah.app.ui.common.fitText(MaterialTheme.typography.labelMedium, max = 1.1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

internal fun List<StaffBoardMember>.shown(show: BoardShow) = filter {
    when (show) {
        BoardShow.ALL -> true
        BoardShow.PENDING -> !it.hidden && it.todayStatus != "submitted"
        BoardShow.DONE -> it.todayStatus == "submitted"
    }
}

/** Every member in one dropdown (instead of a search box); picking one opens their sheet. */
@Composable
internal fun MemberDropdown(members: List<StaffBoardMember>, onPick: (StaffBoardMember) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        AppCard(Modifier.fillMaxWidth(), onClick = { open = true }, padding = 12.dp, elevation = 3.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("সদস্য বাছুন (${bn(members.size)} জন)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            members.sortedBy { it.name }.forEach { m ->
                DropdownMenuItem(
                    text = { Text(m.name + (genderWord(m.gender)?.let { " ($it)" } ?: ""), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        val (label, c) = when {
                            m.hidden -> "গোপন" to MaterialTheme.colorScheme.onSurfaceVariant
                            m.todayStatus == "submitted" -> "জমা" to palette.success.tuned()
                            else -> "বাকি" to palette.danger.tuned()
                        }
                        Text(label, color = c, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    },
                    onClick = { open = false; onPick(m) },
                )
            }
        }
    }
}
