package com.muhasabah.app.ui.quran

import android.app.Activity
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.muhasabah.app.R
import com.muhasabah.app.data.site.QuranStore
import com.muhasabah.app.ui.common.app
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Hero colours follow the app theme (no fixed teal + gold). */
internal val HeroBrush: Brush @Composable get() = com.muhasabah.app.ui.theme.heroBrush
internal val HeroGold: Color @Composable get() = com.muhasabah.app.ui.theme.palette.heroAccent
internal val HeroInk: Color @Composable get() = com.muhasabah.app.ui.theme.palette.onHero
internal val HeroMuted: Color @Composable get() = com.muhasabah.app.ui.theme.palette.onHeroMuted

@Composable
internal fun quranStore(): QuranStore {
    val context = LocalContext.current
    return remember { QuranStore.get(context) }
}

// ── Reader themes (website: components/quran/themes.ts) ──────────────────

internal data class ReaderTheme(
    val id: String,
    val label: String,
    val dark: Boolean,
    val top: Color,
    val bottom: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val gold: Color,
    val popover: Color,
)

private val white = Color.White
private val black = Color.Black

internal val ReaderThemes = listOf(
    ReaderTheme("emerald", "সবুজ রাত", true, Color(0xFF0F3A2D), Color(0xFF18232F), white.copy(alpha = 0.05f), Color(0xFFF3EFE2), Color(0xFFA7C2B5), white.copy(alpha = 0.10f), Color(0xFF3FCF95), Color(0xFF04261A), Color(0xFFE3C27A), Color(0xFF14211C)),
    ReaderTheme("night", "গভীর রাত", true, Color(0xFF0B1220), Color(0xFF111827), white.copy(alpha = 0.045f), Color(0xFFE6E9EF), Color(0xFF98A3B8), white.copy(alpha = 0.09f), Color(0xFF5FD3A8), Color(0xFF04261A), Color(0xFFD9B56A), Color(0xFF151C2B)),
    ReaderTheme("mint", "সবুজাভ", false, Color(0xFFF5FBF3), Color(0xFFE6F3E6), white.copy(alpha = 0.75f), Color(0xFF1D2A22), Color(0xFF5D7064), black.copy(alpha = 0.08f), Color(0xFF0B7A55), white, Color(0xFF9B6D1C), Color(0xFFFBFDFA)),
    ReaderTheme("paper", "সাদা", false, Color(0xFFFFFFFF), Color(0xFFF3F5F7), white, Color(0xFF1A1F24), Color(0xFF5F6B76), black.copy(alpha = 0.09f), Color(0xFF0B6E4F), white, Color(0xFF9B6D1C), Color(0xFFFFFFFF)),
    ReaderTheme("cream", "সেপিয়া", false, Color(0xFFFBF3E2), Color(0xFFF1E3C6), Color(0xFFFFFCF4).copy(alpha = 0.78f), Color(0xFF3A2E1C), Color(0xFF77664A), Color(0xFF5A3C14).copy(alpha = 0.14f), Color(0xFF8A5A14), white, Color(0xFF8A5A14), Color(0xFFFDF8EC)),
)

/** "app" follows the app's own light/dark colours. */
internal val AppThemeOption = "app" to "অ্যাপের মতো"

internal fun readerTheme(id: String): ReaderTheme? = if (id == "app") null else ReaderThemes.firstOrNull { it.id == id } ?: ReaderThemes[0]

private fun schemeFor(t: ReaderTheme): ColorScheme {
    val mid = t.top.compositeOver(t.bottom).let { Color((it.red + t.bottom.red) / 2, (it.green + t.bottom.green) / 2, (it.blue + t.bottom.blue) / 2) }
    val card = t.card.compositeOver(mid)
    val soft = t.accent.copy(alpha = if (t.dark) 0.18f else 0.12f).compositeOver(card)
    val line = t.line.compositeOver(card)
    val popoverHigh = t.ink.copy(alpha = 0.06f).compositeOver(t.popover)
    val base = if (t.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = t.accent,
        onPrimary = t.onAccent,
        primaryContainer = soft,
        onPrimaryContainer = t.accent,
        secondary = t.accent,
        onSecondary = t.onAccent,
        secondaryContainer = soft,
        onSecondaryContainer = t.ink,
        tertiary = t.gold,
        tertiaryContainer = t.gold.copy(alpha = 0.16f).compositeOver(card),
        onTertiaryContainer = t.gold,
        background = t.top,
        onBackground = t.ink,
        surface = card,
        onSurface = t.ink,
        surfaceVariant = line,
        onSurfaceVariant = t.muted,
        surfaceTint = t.accent,
        outline = t.ink.copy(alpha = 0.22f).compositeOver(card),
        outlineVariant = line,
        surfaceContainerLowest = t.popover,
        surfaceContainerLow = t.popover,
        surfaceContainer = t.popover,
        surfaceContainerHigh = popoverHigh,
        surfaceContainerHighest = popoverHigh,
        inverseSurface = t.ink,
        inverseOnSurface = t.top,
    )
}

/** Applies the chosen reading theme to [content] (and the status-bar icon colour). */
@Composable
internal fun ReaderThemed(themeId: String, content: @Composable () -> Unit) {
    val t = readerTheme(themeId)
    val scheme = if (t == null) MaterialTheme.colorScheme else remember(t) { schemeFor(t) }
    val dark = t?.dark ?: (MaterialTheme.colorScheme.background.luminance() < 0.4f)
    val view = LocalView.current
    DisposableEffect(dark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = !dark
        onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
    }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

/** Page background for the current reader theme. */
@Composable
internal fun readerBackground(themeId: String): Brush {
    val t = readerTheme(themeId)
    return if (t == null) Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
    else Brush.verticalGradient(listOf(t.top, t.bottom))
}

/** Gold of the current reader theme (ayah markers, bookmarks). */
@Composable
internal fun readerGold(themeId: String): Color = readerTheme(themeId)?.gold ?: MaterialTheme.colorScheme.tertiary

// ── Quran fonts ──────────────────────────────────────────────────────────

/**
 * The website draws Indo-Pak text with the "IndoPak Nastaleeq" font (Quran Foundation CDN) and
 * Uthmani text + ayah-end rosettes with Scheherazade New.
 *  - Scheherazade New (SIL Open Font License 1.1) is bundled in res/font, so it works offline at once.
 *  - The IndoPak font ("AlQuran IndoPak by QuranWBW") says "not for distribution without written
 *    notice", so it is NOT shipped in the APK: it is downloaded once to filesDir and reused offline;
 *    until then Indo-Pak text is drawn with Scheherazade New.
 */
internal object QuranFonts {
    private const val INDOPAK_URL = "https://verses.quran.foundation/fonts/quran/hafs/nastaleeq/indopak/indopak-nastaleeq-waqf-lazim-v4.2.1.ttf"
    private const val INDOPAK_FILE = "indopak-nastaleeq-4.2.1.ttf"

    var indopak by mutableStateOf<FontFamily?>(null)
        private set
    var naskh by mutableStateOf<FontFamily?>(FontFamily(Font(R.font.scheherazade_new)))
        private set
    /** True while the IndoPak font is being downloaded. */
    var downloading by mutableStateOf(false)
        private set
    private val started = AtomicBoolean(false)

    fun indopakFile(context: Context) = File(File(context.filesDir, "quran-fonts"), INDOPAK_FILE)

    suspend fun ensure(context: Context, client: OkHttpClient) {
        if (!started.compareAndSet(false, true)) return
        downloading = true
        try {
            withContext(Dispatchers.IO) {
                val dir = File(context.filesDir, "quran-fonts").apply { mkdirs() }
                File(dir, "scheherazade-new.ttf").delete() // old download — bundled now
                indopak = load(client, File(dir, INDOPAK_FILE), INDOPAK_URL)
                if (indopak == null) started.set(false) // retry next time (offline)
            }
        } finally {
            downloading = false
        }
    }

    private fun load(client: OkHttpClient, file: File, url: String): FontFamily? {
        if (!valid(file)) {
            runCatching {
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val tmp = File(file.parentFile, file.name + ".part")
                    tmp.outputStream().use { out -> response.body.byteStream().copyTo(out) }
                    if (valid(tmp)) tmp.renameTo(file) else tmp.delete()
                }
            }
        }
        if (!valid(file)) return null
        return runCatching { FontFamily(Font(file)) }.getOrNull()
    }

    /** TrueType / OpenType signature. */
    private fun valid(file: File): Boolean {
        if (!file.exists() || file.length() < 10_000) return false
        val head = ByteArray(4)
        file.inputStream().use { if (it.read(head) != 4) return false }
        return (head[0].toInt() == 0 && head[1].toInt() == 1 && head[2].toInt() == 0 && head[3].toInt() == 0) ||
            String(head, Charsets.US_ASCII) == "OTTO" || String(head, Charsets.US_ASCII) == "true"
    }
}

/** Starts the font download once (call from Quran screens). */
@Composable
internal fun EnsureQuranFonts() {
    val application = app()
    LaunchedEffect(Unit) { QuranFonts.ensure(application, application.http) }
}

/** Arabic Quran text style for a script and size (website: .quran-text). */
internal fun quranTextStyle(script: String, px: Int): TextStyle {
    val indo = script == "indopak"
    val family = if (indo) QuranFonts.indopak ?: QuranFonts.naskh ?: FontFamily.Serif else QuranFonts.naskh ?: FontFamily.Serif
    val factor = if (indo && QuranFonts.indopak != null) 2.3f else 2.0f
    return TextStyle(
        fontFamily = family,
        fontSize = px.sp,
        lineHeight = (px * factor).sp,
        textDirection = TextDirection.Rtl,
        textAlign = TextAlign.Right,
    )
}

/** Font for the ayah-end rosette "۝١٢" (Scheherazade draws the number inside). */
internal fun ayahEndFamily(): FontFamily = QuranFonts.naskh ?: FontFamily.Serif
