package com.muhasabah.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

// Colours from the website's design tokens (src/app/globals.css).
private val Light = lightColorScheme(
    primary = Color(0xFF0F5257),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2EFEE),
    onPrimaryContainer = Color(0xFF0C4A4E),
    secondary = Color(0xFF1A7F82),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EEEA),
    onSecondaryContainer = Color(0xFF1F3335),
    tertiary = Color(0xFFB08A3E),
    background = Color(0xFFEEF5F2),
    onBackground = Color(0xFF14282A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14282A),
    surfaceVariant = Color(0xFFE5EEEB),
    onSurfaceVariant = Color(0xFF5E6D6C),
    surfaceContainer = Color(0xFFF6FAF8),
    surfaceContainerHigh = Color(0xFFE9F1EE),
    outline = Color(0xFFBFD1CC),
    outlineVariant = Color(0xFFD5E2DE),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF5FC4C0),
    onPrimary = Color(0xFF062224),
    primaryContainer = Color(0xFF12403F),
    onPrimaryContainer = Color(0xFF8FDCD8),
    secondary = Color(0xFF86D6D2),
    onSecondary = Color(0xFF062224),
    secondaryContainer = Color(0xFF123D41),
    onSecondaryContainer = Color(0xFFD9E6E4),
    tertiary = Color(0xFFE0C27A),
    background = Color(0xFF072428),
    onBackground = Color(0xFFE6EEEC),
    surface = Color(0xFF0D3236),
    onSurface = Color(0xFFE6EEEC),
    surfaceVariant = Color(0xFF0A2C30),
    onSurfaceVariant = Color(0xFFA3BDBA),
    surfaceContainer = Color(0xFF0B2B2F),
    surfaceContainerHigh = Color(0xFF15464B),
    outline = Color(0xFF27626A),
    outlineVariant = Color(0xFF1A4A4F),
    error = Color(0xFFF2B8B5),
)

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

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun MuhasabahTheme(content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val mode = rememberThemeMode(context)
    val dark = when (mode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = AppShapes, content = content)
}

/**
 * App light/dark choice ("system" / "light" / "dark"), saved in SharedPreferences "settings" →
 * "themeMode" by the settings screen; the theme follows changes immediately.
 */
@Composable
private fun rememberThemeMode(context: android.content.Context): String {
    val prefs = androidx.compose.runtime.remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val state = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(prefs.getString("themeMode", "system") ?: "system") }
    androidx.compose.runtime.DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == "themeMode") state.value = p.getString("themeMode", "system") ?: "system"
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state.value
}
