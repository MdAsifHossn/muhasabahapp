package com.muhasabah.app.ui.amal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.AmalCellState
import com.muhasabah.app.data.site.AmalStreak
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.HeroCard
import com.muhasabah.app.ui.theme.AppPalette
import com.muhasabah.app.ui.theme.palette
import androidx.compose.ui.graphics.lerp

// Status colours (website's success / warning / danger / female tokens), from the theme palette.
internal val AmalSuccess: Color @Composable get() = palette.success
internal val AmalWarning: Color @Composable get() = palette.warning
internal val AmalDanger: Color @Composable get() = palette.danger
internal val AmalFemale: Color @Composable get() = palette.female
/** Deeper gold that stays readable as text on light cards; the palette's light gold in dark mode. */
internal val AmalGold: Color @Composable get() = palette.let { if (it.dark) it.gold else lerp(it.gold, Color.Black, 0.2f) }

/** Website rule: ≥৮০ green, ≥৪০ amber, else red; null = no entry. Usable in draw scopes. */
internal fun percentColor(percent: Int?, p: AppPalette): Color = when {
    percent == null -> p.neutral
    percent >= 80 -> p.success
    percent >= 40 -> p.warning
    else -> p.danger
}

@Composable
internal fun percentColor(percent: Int?): Color = percentColor(percent, palette)

@Composable
internal fun cellColor(state: AmalCellState): Color = when (state) {
    AmalCellState.DONE -> AmalSuccess
    AmalCellState.PARTIAL -> AmalWarning
    AmalCellState.MISSED -> AmalDanger
    AmalCellState.EXEMPT -> AmalFemale
    AmalCellState.NO_ENTRY -> palette.neutral
    AmalCellState.OFF_DAY -> Color.Transparent
}

internal fun cellLabel(state: AmalCellState): String = when (state) {
    AmalCellState.DONE -> "সম্পন্ন"
    AmalCellState.PARTIAL -> "আংশিক"
    AmalCellState.MISSED -> "মিস"
    AmalCellState.EXEMPT -> "ওজরের দিনে প্রযোজ্য নয়"
    AmalCellState.NO_ENTRY -> "এন্ট্রি নেই"
    AmalCellState.OFF_DAY -> "এই দিনে প্রযোজ্য নয়"
}

/** Small tinted stat box (label / big value / optional note). */
@Composable
internal fun AmalStatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier, note: String? = null) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(com.muhasabah.app.ui.common.Lang.t(label).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

/** Rounded progress bar. */
@Composable
internal fun AmalProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

/** Ring chart for a percentage, drawn with Canvas. */
@Composable
internal fun AmalRing(percent: Int, color: Color, size: Dp = 84.dp, label: String? = null) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 0.12f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * percent.coerceIn(0, 100) / 100f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${bn(percent)}%", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The website's PrayerStreakCard: five-waqt streak with the last 14 days. */
@Composable
internal fun AmalStreakCard(streak: AmalStreak) {
    val p = palette
    val onHero = p.onHero
    val record = streak.current > 0 && streak.current >= streak.best
    HeroCard(shape = RoundedCornerShape(12.dp), padding = 16.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(p.heroGlass), contentAlignment = Alignment.Center) {
                Icon(if (record) Icons.Rounded.WorkspacePremium else Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = p.gold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("পাঁচ ওয়াক্তে ${streak.label}", color = onHero, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("টানা ", color = onHero.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                    Surface(color = p.heroGlass, shape = RoundedCornerShape(6.dp)) {
                        Text(bn(streak.current), color = onHero, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                    Text(" দিন", color = onHero.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = onHero.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
                    Text(" সর্বোচ্চ ${bn(streak.best)}", color = onHero.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (streak.recent.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                streak.recent.forEach { mark ->
                    Box(
                        Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(
                            when (mark) {
                                true -> p.gold
                                false -> onHero.copy(alpha = 0.22f)
                                null -> onHero.copy(alpha = 0.08f)
                            },
                        ),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(streak.motivation, color = onHero.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (streak.todayTotal != null && streak.todayTotal > 0) {
                Surface(color = p.heroGlass, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "আজ ${bn(streak.todayDone ?: 0)}/${bn(streak.todayTotal)} ওয়াক্ত",
                        color = onHero, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
    }
}

/** Empty-state card. */
@Composable
internal fun AmalEmpty(title: String, description: String?) {
    SectionCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (!description.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Page intro text under the top bar (the website's PageHeader description). */
@Composable
internal fun AmalIntro(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
