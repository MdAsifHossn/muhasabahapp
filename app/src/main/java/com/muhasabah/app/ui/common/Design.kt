package com.muhasabah.app.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muhasabah.app.ui.theme.heroBrush
import com.muhasabah.app.ui.theme.palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ── Motion ───────────────────────────────────────────────────────────────

/** Click with a springy press-down (scale) and a ripple — used by every tappable card/tile. */
fun Modifier.bounceClick(enabled: Boolean = true, pressedScale: Float = 0.96f, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = ripple(), enabled = enabled, onClick = onClick)
}

// ── Depth ────────────────────────────────────────────────────────────────

/** Soft, brand-tinted drop shadow that gives cards their raised (3D) look. */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 8.dp): Modifier {
    val tint = if (palette.dark) Color.Black else MaterialTheme.colorScheme.primary
    return shadow(elevation, shape, clip = false, ambientColor = tint.copy(alpha = 0.18f), spotColor = tint.copy(alpha = 0.28f))
}

/** Card face: a light top edge fading down — reads as a lit, raised surface. */
@Composable
fun cardBrush(): Brush {
    val c = MaterialTheme.colorScheme
    return Brush.verticalGradient(listOf(c.surface, if (palette.dark) c.surfaceContainer else c.surfaceContainer.copy(alpha = 0.9f)))
}

/** Card rim: bright on top, faint below (a bevel). */
@Composable
fun rimBrush(): Brush = if (palette.dark) {
    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.03f)))
} else {
    Brush.verticalGradient(listOf(Color.White, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)))
}

/** Raised card used across the app. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    padding: Dp = 16.dp,
    elevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .let { if (onClick != null) it.bounceClick(onClick = onClick) else it }
            .softShadow(shape, elevation)
            .clip(shape)
            .background(cardBrush())
            .border(1.dp, rimBrush(), shape)
            .padding(padding),
        content = content,
    )
}

// ── Hero ─────────────────────────────────────────────────────────────────

/**
 * Gradient hero panel with a soft light and a faint eight-point star (রুবউল হিযব) — the top card
 * of main screens. Content colour is set to the palette's onHero.
 */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = palette
    Box(
        modifier
            .fillMaxWidth()
            .softShadow(shape, 14.dp)
            .clip(shape)
            .background(heroBrush)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))), shape),
    ) {
        HeroDecoration(Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides p.onHero) {
            Column(Modifier.padding(padding), content = content)
        }
    }
}

@Composable
private fun HeroDecoration(modifier: Modifier) {
    val glow = palette.gold
    Canvas(modifier) {
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent), center = Offset(size.width * 0.92f, 0f), radius = size.width * 0.65f),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.92f, 0f),
        )
        drawCircle(
            Brush.radialGradient(listOf(glow.copy(alpha = 0.16f), Color.Transparent), center = Offset(0f, size.height), radius = size.width * 0.55f),
            radius = size.width * 0.55f,
            center = Offset(0f, size.height),
        )
        // Eight-point star outline (two overlapping squares), partly off the right edge.
        val r = size.minDimension * 0.55f
        val c = Offset(size.width - r * 0.35f, size.height * 0.5f)
        for (turn in 0..1) {
            val path = Path()
            for (i in 0..3) {
                val a = (PI / 4 * turn + PI / 2 * i).toFloat()
                val pt = Offset(c.x + r * cos(a), c.y + r * sin(a))
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()
            drawPath(path, Color.White.copy(alpha = 0.07f), style = Stroke(width = 2.dp.toPx()))
        }
        drawCircle(Color.White.copy(alpha = 0.06f), radius = r * 0.42f, center = c, style = Stroke(width = 1.5.dp.toPx()))
    }
}

/** Frosted pill/panel on a hero. */
@Composable
fun HeroGlass(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.medium, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.clip(shape).background(palette.heroGlass).border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        content = content,
    )
}

/** Primary call-to-action on a hero (gold) or secondary (glass). */
@Composable
fun HeroButton(text: String, icon: ImageVector?, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .bounceClick(onClick = onClick)
            .then(if (primary) Modifier.shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.35f)) else Modifier)
            .clip(shape)
            .background(if (primary) Brush.verticalGradient(listOf(p.gold, lerpGold(p.gold))) else Brush.verticalGradient(listOf(p.heroGlass, p.heroGlass)))
            .border(1.dp, if (primary) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f), shape)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val color = if (primary) p.onGold else p.onHero
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun lerpGold(c: Color) = androidx.compose.ui.graphics.lerp(c, Color.Black, 0.16f)

// ── Small building blocks ────────────────────────────────────────────────

/** Icon in a soft tinted, slightly raised rounded square. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 44.dp, iconSize: Dp = 22.dp) {
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.08f))))
            .border(1.dp, Brush.verticalGradient(listOf(tint.copy(alpha = 0.35f), tint.copy(alpha = 0.06f))), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Compact launcher-style shortcut: badge + one-line label. */
@Composable
fun QuickTile(label: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium).bounceClick(pressedScale = 0.92f, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .softShadow(RoundedCornerShape(12.dp), 5.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(cardBrush())
                .border(1.dp, rimBrush(), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            IconBadge(icon, tint, size = 42.dp, iconSize = 22.dp)
        }
        Spacer(Modifier.height(7.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** Grid of [QuickTile]s, [columns] per row (no nested lazy list). */
@Composable
fun <T> TileGrid(items: List<T>, columns: Int = 4, modifier: Modifier = Modifier, tile: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { tile(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Small stat: value over label, for a row of 3–4. */
@Composable
fun StatPill(value: String, label: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.primary) {
    AppCard(modifier, padding = 0.dp, elevation = 4.dp, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1, softWrap = false)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Section title with an optional action on the right. */
@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** Fills the remaining space (for empty states inside cards). */
@Composable
fun FillSpacer() = Spacer(Modifier.fillMaxSize())
