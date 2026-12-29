package com.muhasabah.app.ui.common

import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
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
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

/**
 * Entrance: fades in while rising a little and settling from 97% scale. Every card, hero and tile uses it,
 * so screens build up softly instead of popping in.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.appear(delayMillis: Int = 0, rise: Dp = 18.dp): Modifier = this

/*
 * Cards no longer fade in one by one: a half-transparent card is drawn into its own off-screen buffer on every
 * frame, and that ran exactly while the page was sliding in — the main reason opening a page stuttered. The page
 * slide alone is the animation now. Old version kept below for reference.
 */
@Suppress("unused")
private fun Modifier.appearFade(delayMillis: Int = 0, rise: Dp = 18.dp): Modifier = composed {
    // Only the first time: coming back to a page (Back) shows it as it was, without every card fading in again.
    var shown by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
            progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        shown = true
    }
    // Restored as already shown: no layer at all. (Not read from the animation here, so it never recomposes per frame.)
    if (remember { shown }) return@composed Modifier
    graphicsLayer {
        val v = progress.value
        alpha = v
        translationY = (1f - v) * rise.toPx()
        val sc = 0.97f + 0.03f * v
        scaleX = sc; scaleY = sc
    }
}

// ── Depth ────────────────────────────────────────────────────────────────

/** Soft, brand-tinted drop shadow that gives cards their raised (3D) look. */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 8.dp): Modifier {
    val p = palette
    val tint = when {
        p.soft -> MaterialTheme.colorScheme.primary
        p.dark -> Color.Black
        else -> MaterialTheme.colorScheme.primary
    }
    // Kept small on purpose: the phone redraws every shadow on each frame while a page scrolls or slides, and big
    // soft shadows (they were 1.6× this, up to 22dp) were the largest cost of a frame — pages stuttered.
    val e = minOf(elevation, 6.dp)
    return shadow(e, shape, clip = false, ambientColor = tint.copy(alpha = if (p.soft) 0.34f else 0.20f), spotColor = tint.copy(alpha = if (p.soft) 0.46f else 0.30f))
}

/** Card face: a light top edge fading down — reads as a lit, raised surface. */
@Composable
fun cardBrush(): Brush {
    val c = MaterialTheme.colorScheme
    val p = palette
    if (p.soft) {
        val top = if (p.dark) androidx.compose.ui.graphics.lerp(c.surface, Color.White, 0.06f) else c.surface
        return Brush.verticalGradient(listOf(top, androidx.compose.ui.graphics.lerp(c.surface, c.primary, if (p.dark) 0.10f else 0.06f)))
    }
    return Brush.verticalGradient(listOf(c.surface, if (p.dark) c.surfaceContainer else c.surfaceContainer.copy(alpha = 0.9f)))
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
            .appear()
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
            .appear(rise = 26.dp)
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

/**
 * Soft lights in the theme colours + an eight-point star (রুবউল হিযব). Drawn once and then still: when they
 * moved forever the home screen redrew 60 times a second, so screen changes and scrolling stuttered.
 */
@Composable
private fun HeroDecoration(modifier: Modifier) {
    val p = palette
    val drift = 0.35f
    val turn = 12f
    val breathe = 1f
    val glowA = p.glowA
    val glowB = p.glowB
    val lineColor = if (p.onHero.red < 0.5f) Color.Black else Color.White
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Light A drifts along the top, light B along the bottom, crossing each other slowly.
        val a = Offset(w * (0.95f - 0.45f * drift), h * (0.05f + 0.25f * drift))
        val rA = w * 0.62f * breathe
        drawCircle(Brush.radialGradient(listOf(glowA.copy(alpha = if (p.dark) 0.30f else 0.32f), Color.Transparent), center = a, radius = rA), radius = rA, center = a)
        val b = Offset(w * (0.05f + 0.50f * drift), h * (1.0f - 0.20f * drift))
        val rB = w * 0.55f
        drawCircle(Brush.radialGradient(listOf(glowB.copy(alpha = if (p.dark) 0.26f else 0.30f), Color.Transparent), center = b, radius = rB), radius = rB, center = b)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), center = Offset(w * 0.9f, 0f), radius = w * 0.5f), radius = w * 0.5f, center = Offset(w * 0.9f, 0f))
        // Eight-point star outline (two overlapping squares), partly off the right edge, slowly turning.
        val r = size.minDimension * 0.55f
        val c = Offset(w - r * 0.35f, h * 0.5f)
        val start = Math.toRadians(turn.toDouble())
        for (k in 0..1) {
            val path = Path()
            for (i in 0..3) {
                val ang = (start + PI / 4 * k + PI / 2 * i).toFloat()
                val pt = Offset(c.x + r * cos(ang), c.y + r * sin(ang))
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()
            drawPath(path, lineColor.copy(alpha = 0.08f), style = Stroke(width = 2.dp.toPx()))
        }
        drawCircle(lineColor.copy(alpha = 0.07f), radius = r * 0.42f, center = c, style = Stroke(width = 1.5.dp.toPx()))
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

/** Primary call-to-action on a hero (theme colour, with a light sweeping across now and then) or secondary (glass). */
@Composable
fun HeroButton(text: String, icon: ImageVector?, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val p = palette
    val shape = if (p.soft) RoundedCornerShape(14.dp) else RoundedCornerShape(10.dp)
    // One light sweep when the button appears (not forever: that kept the screen redrawing). Read only while
    // drawing, so the sweep never recomposes the button.
    val shine = if (primary) {
        val sweep = remember { Animatable(-0.4f) }
        LaunchedEffect(Unit) { sweep.animateTo(1.6f, tween(1400, delayMillis = 900, easing = LinearEasing)) }
        sweep
    } else null
    Row(
        modifier
            .bounceClick(onClick = onClick)
            .then(if (primary) Modifier.shadow(10.dp, shape, ambientColor = p.heroCta.copy(alpha = 0.35f), spotColor = p.heroCta.copy(alpha = 0.45f)) else Modifier)
            .clip(shape)
            .background(if (primary) Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(p.heroCta, Color.White, 0.12f), p.heroCta, androidx.compose.ui.graphics.lerp(p.heroCta, Color.Black, 0.10f))) else Brush.verticalGradient(listOf(p.heroGlass, p.heroGlass)))
            .border(1.dp, if (primary) Color.White.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.16f), shape)
            .then(
                if (shine != null) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                    drawContent()
                    val x = size.width * shine.value
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.38f), Color.Transparent),
                            start = Offset(x - size.height * 1.2f, 0f),
                            end = Offset(x, size.height),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                } else Modifier,
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val color = if (primary) p.onHeroCta else p.onHero
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize))
    }
}

// ── Small building blocks ────────────────────────────────────────────────

/** Icon in a soft tinted, slightly raised rounded square. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 44.dp, iconSize: Dp = 22.dp) {
    val shape = RoundedCornerShape(size * 0.22f)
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

/** Compact launcher-style shortcut: a raised card holding the badge and a one-line label (fills its column). */
@Composable
fun QuickTile(label: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .appear(rise = 12.dp)
            .bounceClick(pressedScale = 0.92f, onClick = onClick)
            .softShadow(tileShape(), 4.dp)
            .clip(tileShape())
            .background(cardBrush())
            .border(1.dp, rimBrush(), tileShape())
            .padding(top = 10.dp, bottom = 8.dp, start = 2.dp, end = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, tint, size = 40.dp, iconSize = 21.dp)
        Spacer(Modifier.height(6.dp))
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

@Composable
private fun tileShape(): Shape = if (palette.soft) RoundedCornerShape(14.dp) else RoundedCornerShape(10.dp)

/** Grid of [QuickTile]s, [columns] per row (no nested lazy list). */
@Composable
fun <T> TileGrid(items: List<T>, columns: Int = 4, modifier: Modifier = Modifier, tile: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
