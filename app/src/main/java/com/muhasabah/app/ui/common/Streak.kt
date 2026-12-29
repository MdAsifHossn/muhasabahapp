package com.muhasabah.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.amalNumber
import com.muhasabah.app.ui.theme.palette

/** The five-waqt takbir-e-ula (brothers) / awwal-waqt (sisters) streak: the app's headline number. */
data class TakbirStreak(
    /** "পাঁচ ওয়াক্তে তাকবীরে উলা" / "পাঁচ ওয়াক্তে আউয়াল ওয়াক্ত". */
    val label: String,
    val current: Int,
    val best: Int?,
    val todayDone: Int?,
    val todayTotal: Int?,
) {
    /** "সর্বোচ্চ ৯ · আজ ০/৫ ওয়াক্ত". */
    val detail: String
        get() = listOfNotNull(
            best?.let { "সর্বোচ্চ ${bn(it)}" },
            if (todayDone != null && todayTotal != null) "আজ ${bn(todayDone)}/${bn(todayTotal)} ওয়াক্ত" else null,
        ).joinToString(" · ")
}

/** Reads the streak card's text pieces ("পাঁচ ওয়াক্তে তাকবীরে উলা", "টানা", "৫", "দিন", "সর্বোচ্চ", "৯", …, "আজ", "০", "/", "৫"). */
fun takbirStreakOf(lines: List<String>): TakbirStreak? {
    if (lines.isEmpty()) return null
    val text = lines.joinToString(" ").replace(Regex("\\s*/\\s*"), "/").replace(Regex("\\s+"), " ").trim()
    val current = Regex("টানা ([০-৯0-9]+)").find(text)?.groupValues?.get(1)?.let(::amalNumber) ?: return null
    val best = Regex("সর্বোচ্চ ([০-৯0-9]+)").find(text)?.groupValues?.get(1)?.let(::amalNumber)
    val today = Regex("আজ ([০-৯0-9]+)/([০-৯0-9]+)").find(text)
    val label = text.substringBefore("টানা").trim().removeSuffix("ধারাবাহিকতা").trim()
    return TakbirStreak(
        label = label.ifBlank { "পাঁচ ওয়াক্তে তাকবীরে উলা" },
        current = current,
        best = best,
        todayDone = today?.groupValues?.get(1)?.let(::amalNumber),
        todayTotal = today?.groupValues?.get(2)?.let(::amalNumber),
    )
}

/** Big "🔥 ৫ দিন টানা" block for hero cards (hero colours). */
@Composable
fun StreakHeroBlock(streak: TakbirStreak, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    val p = palette
    // Two short lines: "৫ দিন টানা · তাকবীরে উলা" and "সর্বোচ্চ ৯ · আজ ০/৫ ওয়াক্ত".
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        FlameBadge(40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(bn(streak.current), color = p.onHero, fontSize = 26.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text(" দিন টানা", color = p.onHero, maxLines = 1, softWrap = false, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
                Text(" · " + shortStreakName(streak.label), color = p.onHeroMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
            }
            if (streak.detail.isNotBlank()) {
                Text(streak.detail, color = p.heroAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.let { Box(Modifier.align(Alignment.Top)) { it() } }
    }
}

/** "পাঁচ ওয়াক্তে তাকবীরে উলা" → "তাকবীরে উলা"; "… আউয়াল ওয়াক্ত" → "আউয়াল ওয়াক্ত". */
fun shortStreakName(label: String): String = when {
    label.contains("তাকবীর") -> "তাকবীরে উলা"
    label.contains("আউয়াল") || label.contains("আওয়াল") -> "আউয়াল ওয়াক্ত"
    else -> label
}

/** Rounded square with a warm gradient and a flame. */
@Composable
fun FlameBadge(size: androidx.compose.ui.unit.Dp) {
    val p = palette
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.linearGradient(listOf(p.warning, p.orange))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

/** Small status pill on a hero: "আজ জমা হয়েছে" / "খসড়া" / "আজ বাকি". */
@Composable
fun TodayStatusPill(submitted: Boolean, started: Boolean) {
    val p = palette
    val (label, color) = when {
        submitted -> "আজ জমা ✓" to p.success
        started -> "খসড়া" to p.warning
        else -> "আজ বাকি" to p.danger
    }
    Text(
        label,
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.85f)).padding(horizontal = 9.dp, vertical = 4.dp),
    )
}
