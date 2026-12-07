package com.muhasabah.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Colours that Material's scheme has no slot for (hero gradient, gold, status colours), one set per
 * light/dark mode. Screens must use these (or MaterialTheme.colorScheme) — never raw Color(0x…) —
 * so every card and button follows the theme.
 */
@Immutable
data class AppPalette(
    val dark: Boolean,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    /** Frosted panels and chips laid on the hero. */
    val heroGlass: Color,
    val gold: Color,
    val onGold: Color,
    val goldSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val female: Color,
    val neutral: Color,
    val violet: Color,
    val orange: Color,
    /** Main button on a hero card, and its text. */
    val heroCta: Color = gold,
    val onHeroCta: Color = onGold,
    /** Highlight text/icons on a hero (dates, counts, flames). */
    val heroAccent: Color = gold,
    /** The two colours of the moving lights on hero cards. */
    val glowA: Color = heroEnd,
    val glowB: Color = gold,
    /** Cute 3D-soft theme: rounder, puffier. */
    val soft: Boolean = false,
)

val LightPalette = AppPalette(
    dark = false,
    heroStart = Color(0xFF0B4246),
    heroMid = Color(0xFF0F5257),
    heroEnd = Color(0xFF1B7F84),
    onHero = Color.White,
    onHeroMuted = Color.White.copy(alpha = 0.78f),
    heroGlass = Color.White.copy(alpha = 0.13f),
    gold = Color(0xFFE0607E),
    onGold = Color.White,
    goldSoft = Color(0xFFFBE4EA),
    success = Color(0xFF15803D),
    warning = Color(0xFFC2700A),
    danger = Color(0xFFD12F2F),
    info = Color(0xFF2563EB),
    female = Color(0xFFDB2777),
    neutral = Color(0xFF64748B),
    violet = Color(0xFF7C3AED),
    orange = Color(0xFFEA580C),
)

val DarkPalette = AppPalette(
    dark = true,
    heroStart = Color(0xFF0B1415),
    heroMid = Color(0xFF0F1D1E),
    heroEnd = Color(0xFF162426),
    onHero = Color(0xFFF2FBFA),
    onHeroMuted = Color(0xFFF2FBFA).copy(alpha = 0.74f),
    heroGlass = Color.White.copy(alpha = 0.09f),
    gold = Color(0xFFA78BFA),
    onGold = Color(0xFF12082A),
    goldSoft = Color(0xFF221A38),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFF87171),
    info = Color(0xFF60A5FA),
    female = Color(0xFFF472B6),
    neutral = Color(0xFF94A3B8),
    violet = Color(0xFFA78BFA),
    orange = Color(0xFFFB923C),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** The current palette: `palette.gold`, `palette.success`, … */
val palette: AppPalette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** The brand hero gradient (cards at the top of screens). */
val heroBrush: Brush
    @Composable @ReadOnlyComposable get() = LocalPalette.current.let {
        Brush.linearGradient(listOf(it.heroStart, it.heroMid, it.heroEnd), start = Offset.Zero, end = Offset.Infinite)
    }

/** A vivid accent colour (category, status) adjusted to read well in the current mode. */
@Composable
@ReadOnlyComposable
fun Color.tuned(): Color = if (LocalPalette.current.dark) lerp(this, Color.White, 0.30f) else this
