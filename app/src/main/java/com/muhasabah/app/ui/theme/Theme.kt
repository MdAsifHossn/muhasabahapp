package com.muhasabah.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.site.ME_THEMES
import com.muhasabah.app.data.site.MeSettings
import com.muhasabah.app.data.site.MeTheme

/** Arabic text: the device's Naskh fallback font renders Quranic marks well. */
val ArabicStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 26.sp, lineHeight = 50.sp)

private val Type = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(lineHeight = 28.sp),
        bodyMedium = t.bodyMedium.copy(lineHeight = 24.sp),
    )
}

/** Restrained corners: cards 12–14 dp, never pill-shaped panels. */
private val SoftShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

/** The app's own defaults when no theme is chosen: a true dark (near-black + white text) and the site's light. */
// Default look when nobody chose a theme and no site theme is known: the brand (logo blue) theme.
private val APP_DARK = ME_THEMES.first { it.id == "amalnama-night" }
private val APP_LIGHT = ME_THEMES.first { it.id == "amalnama" }

private fun c(v: Long) = Color(v)
private fun mix(a: Color, b: Color, t: Float) = lerp(a, b, t)

/** Readable ink for a solid fill (themes.ts `inkOn`). */
private fun inkOn(fill: Color) = if (fill.luminance() > 0.32f) Color(0xFF1B1405) else Color.White

/**
 * Every colour of the app from a theme's four inputs — the same derivation the website does in CSS
 * (lib/themes.ts `derived()`), so cards, borders, muted text, soft tints, buttons and the hero all follow it.
 */
fun themeColors(t: MeTheme): Pair<ColorScheme, AppPalette> {
    val dark = t.dark
    val bg = c(t.bg)
    val card = c(t.card)
    val primary = c(t.primary)
    val accent = c(t.accent)
    val fg = t.fg?.let(::c) ?: if (dark) Color(0xFFECF0F1) else Color(0xFF14202A)
    val onPrimary = t.onPrimary?.let(::c) ?: if (dark) Color(0xFF04121A) else Color.White
    val toward = if (dark) Color.White else Color.Black
    val primarySoft = mix(card, primary, if (dark) 0.18f else 0.12f)
    val onPrimarySoft = mix(primary, toward, if (dark) 0.30f else 0.18f)
    val accentSoft = mix(card, accent, 0.16f)
    val onAccentSoft = mix(accent, toward, 0.28f)
    val night = Color(0xFF04080C)

    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primarySoft,
        onPrimaryContainer = onPrimarySoft,
        inversePrimary = mix(primary, toward, 0.4f),
        secondary = mix(primary, fg, 0.25f),
        onSecondary = onPrimary,
        secondaryContainer = mix(bg, primary, if (dark) 0.14f else 0.10f),
        onSecondaryContainer = onPrimarySoft,
        tertiary = accent,
        onTertiary = inkOn(accent),
        tertiaryContainer = accentSoft,
        onTertiaryContainer = onAccentSoft,
        background = bg,
        onBackground = fg,
        surface = card,
        onSurface = fg,
        surfaceVariant = mix(bg, fg, 0.07f),
        onSurfaceVariant = mix(bg, fg, 0.64f),
        surfaceTint = primary,
        inverseSurface = fg,
        inverseOnSurface = bg,
        outline = mix(bg, fg, if (dark) 0.26f else 0.22f),
        outlineVariant = mix(bg, fg, if (dark) 0.13f else 0.10f),
        surfaceBright = mix(card, fg, if (dark) 0.10f else 0f),
        surfaceDim = mix(bg, Color.Black, if (dark) 0.2f else 0.04f),
        surfaceContainerLowest = if (dark) mix(bg, Color.Black, 0.3f) else card,
        surfaceContainerLow = mix(card, bg, 0.5f),
        surfaceContainer = mix(card, fg, if (dark) 0.04f else 0.02f),
        surfaceContainerHigh = mix(card, fg, if (dark) 0.08f else 0.045f),
        surfaceContainerHighest = mix(card, fg, if (dark) 0.12f else 0.07f),
        error = if (dark) Color(0xFFF2B8B5) else Color(0xFFB3261E),
        errorContainer = if (dark) Color(0xFF4A1715) else Color(0xFFFBE3E1),
        onErrorContainer = if (dark) Color(0xFFFFDAD6) else Color(0xFF7A1A14),
        scrim = Color.Black,
    )

    // Hero card. Dark: stays near-black with only a tint of the theme (a true dark mode).
    // Light: the theme colour itself, drifting toward the accent. Cute: a candy gradient.
    val hero1: Color
    val hero2: Color
    val hero3: Color
    when {
        t.mono -> {
            val flat = if (dark) Color(0xFF111111) else Color(0xFF0A0A0A)
            hero1 = flat; hero2 = flat; hero3 = flat
        }
        t.soft && dark -> {
            hero1 = mix(card, primary, 0.30f); hero2 = mix(card, mix(primary, accent, 0.5f), 0.28f); hero3 = mix(card, accent, 0.30f)
        }
        t.soft -> {
            hero1 = mix(primary, Color.White, 0.06f); hero2 = mix(primary, accent, 0.5f); hero3 = mix(accent, Color.White, 0.04f)
        }
        dark -> {
            hero1 = mix(card, primary, 0.10f); hero2 = mix(card, primary, 0.17f); hero3 = mix(card, accent, 0.16f)
        }
        else -> {
            hero1 = mix(night, primary, 0.84f); hero2 = primary; hero3 = mix(primary, accent, 0.34f)
        }
    }
    val heroLight = hero2.luminance() > 0.45f
    val onHero = if (heroLight) Color(0xFF15121F) else Color(0xFFF6F8F6)
    val ctaOnHero = when {
        t.mono -> if (dark) Color.White else Color.White
        t.soft && !dark -> Color.White
        dark -> primary
        else -> if (accent.luminance() > 0.6f) Color.White else accent
    }
    val ctaInk = when {
        t.soft && !dark -> primary
        else -> inkOn(ctaOnHero)
    }
    val grey = if (dark) Color(0xFFE0E0E0) else Color(0xFF222222)
    val status = if (dark) DarkPalette else LightPalette
    val palette = AppPalette(
        dark = dark,
        heroStart = hero1,
        heroMid = hero2,
        heroEnd = hero3,
        onHero = onHero,
        onHeroMuted = onHero.copy(alpha = 0.74f),
        heroGlass = if (heroLight) Color.White.copy(alpha = 0.32f) else Color.White.copy(alpha = if (dark) 0.07f else 0.14f),
        gold = accent,
        onGold = inkOn(accent),
        goldSoft = accentSoft,
        success = if (t.mono) grey else status.success,
        warning = if (t.mono) grey else status.warning,
        danger = status.danger,
        info = if (t.mono) grey else status.info,
        female = if (t.mono) grey else status.female,
        neutral = status.neutral,
        violet = if (t.mono) grey else status.violet,
        orange = if (t.mono) grey else status.orange,
        heroCta = ctaOnHero,
        heroAccent = when {
            t.mono -> Color.White
            dark -> mix(accent, Color.White, 0.15f)
            t.soft -> mix(accent, Color.White, 0.78f)
            else -> mix(accent, Color.White, 0.55f)
        },
        onHeroCta = ctaInk,
        glowA = if (t.mono) Color.White else primary,
        glowB = if (t.mono) Color.White else accent,
        soft = t.soft,
    )
    return scheme to palette
}

@Composable
fun MuhasabahTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val mode by remember { MeSettings.themeMode(context) }.collectAsState()
    val themeId by remember { MeSettings.themeId(context) }.collectAsState()
    val siteThemeId by remember { MeSettings.siteThemeId(context) }.collectAsState()
    val systemDark = isSystemInDarkTheme()
    // Own theme first; then (on "ডিফল্ট") the site-wide theme Ustadhji published; then light/dark.
    val chosen = ME_THEMES.firstOrNull { it.id == themeId }
        ?: if (mode == "system") ME_THEMES.firstOrNull { it.id == siteThemeId } else null
    val theme = chosen ?: when (mode) {
        "light" -> APP_LIGHT
        "dark" -> APP_DARK
        else -> if (systemDark) APP_DARK else APP_LIGHT
    }
    val (scheme, palette) = remember(theme) { themeColors(theme) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !theme.dark
                isAppearanceLightNavigationBars = !theme.dark
            }
        }
    }
    // A very narrow phone (or a large "display size") gets the layout of a 360 dp wide one, drawn a little smaller, so
    // nothing is squeezed. Text follows the phone's setting up to 1.3 times; beyond that, screens would be unusable.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val fitted = remember(density, widthDp) {
        androidx.compose.ui.unit.Density(density.density * (widthDp / 360f).coerceIn(0.8f, 1f), density.fontScale.coerceAtMost(1.3f))
    }
    CompositionLocalProvider(LocalPalette provides palette, androidx.compose.ui.platform.LocalDensity provides fitted) {
        MaterialTheme(colorScheme = scheme, typography = Type, shapes = if (palette.soft) SoftShapes else AppShapes, content = content)
    }
}
