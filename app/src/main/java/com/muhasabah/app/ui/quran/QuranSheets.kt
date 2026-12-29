package com.muhasabah.app.ui.quran

import androidx.compose.foundation.ScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.muhasabah.app.data.site.QuranTafsirOption
import androidx.compose.material.icons.rounded.ArrowDropDown
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.OwnText
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muhasabah.app.data.Ayah
import com.muhasabah.app.data.SITE
import com.muhasabah.app.data.Surah
import com.muhasabah.app.data.quran.QuranTafsirStore
import com.muhasabah.app.data.site.QuranReadPrefs
import com.muhasabah.app.data.site.QuranReciters
import com.muhasabah.app.data.site.QuranTafsir
import com.muhasabah.app.data.site.QuranTafsirOptions
import com.muhasabah.app.data.site.quranJuzOf
import com.muhasabah.app.ui.common.Load
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast

// ── Small shared pieces ──────────────────────────────────────────────────

internal fun Surah.shortBangla() = banglaName.removePrefix("সূরা ").trim()
internal fun Surah.arabicShort() = name.removePrefix("سُورَةُ").trim()

internal fun speedLabel(speed: Float): String = bn(if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString()) + "x"

/** "আল-ফাতিহা ১:৫" */
internal fun citation(ayah: Ayah, surahs: List<Surah>): String {
    val name = surahs.getOrNull(ayah.surahNumber - 1)?.shortBangla() ?: "সূরা ${bn(ayah.surahNumber)}"
    return "$name ${bn(ayah.surahNumber)}:${bn(ayah.numberInSurah)}"
}

internal fun ayahShareText(ayah: Ayah, surahs: List<Surah>) = "${ayah.arabic}\n\n${ayah.bangla}\n\n— ${citation(ayah, surahs)}"

internal fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("কুরআন", text))
}

internal fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "শেয়ার করুন")) }
}

internal fun ayahUrl(ayah: Ayah) = "$SITE/quran?surah=${ayah.surahNumber}&ayah=${ayah.numberInSurah}"

@Composable
internal fun ArabicText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(text, style = style, color = color, modifier = modifier.fillMaxWidth(), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SheetTitle(text: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** [scroll]: the whole sheet scrolls; leave it off when the content scrolls by itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuranSheet(onDismiss: () -> Unit, skipPartial: Boolean = false, scroll: Boolean = false, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartial),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        val pad = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()
        if (scroll) com.muhasabah.app.ui.common.SheetColumn(pad, container = MaterialTheme.colorScheme.surfaceContainerLow) { content() } else Column(pad) { content() }
    }
}

// ── Settings (website: settings-sheet.tsx) ───────────────────────────────

private val VIEW_MODES = listOf(
    Triple("both", "আরবি ও বাংলা", "আরবি তিলাওয়াত ও বাংলা অর্থ"),
    Triple("bangla", "শুধু বাংলা", "আয়াত ধরে শুধু বাংলা অনুবাদ"),
    Triple("mushaf", "মুসহাফ", "কুরআনের পাতার মতো টানা আরবি"),
    Triple("arabic", "শুধু আরবি", "আয়াত ধরে শুধু আরবি তিলাওয়াত"),
)
private val SCRIPTS = listOf(
    Triple("indopak", "ইন্দো-পাক", "আমাদের দেশের কুরআনের লিপি"),
    Triple("uthmani", "উসমানী", "মদীনার মুসহাফের লিপি"),
)
private const val PREVIEW_INDOPAK = "قُلْ هُوَ اللّٰهُ اَحَدٌۚ اَللّٰهُ الصَّمَدُۚ لَمْ یَلِدْ ۙ۬ وَلَمْ یُوْلَدْۙ وَلَمْ یَكُنْ لَّهٗ كُفُوًا اَحَدٌ۠"
private const val PREVIEW_UTHMANI = "قُلْ هُوَ ٱللَّهُ أَحَدٌ ٱللَّهُ ٱلصَّمَدُ لَمْ يَلِدْ وَلَمْ يُولَدْ وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ"
private const val PREVIEW_BN = "বলুন, তিনি আল্লাহ, এক, আল্লাহ অমুখাপেক্ষী,"

@Composable
internal fun QuranSettingsSheet(prefs: QuranReadPrefs, onChange: (QuranReadPrefs) -> Unit, onDismiss: () -> Unit) {
    QuranSheet(onDismiss, skipPartial = false) {
        SheetTitle("কুরআন পড়ার সেটিংস")
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            val showTranslation = prefs.view == "both" || prefs.view == "bangla"
            val showArabic = prefs.view != "bangla"

            // Live preview in the chosen theme / script / size.
            ReaderThemed(prefs.theme) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(readerBackground(prefs.theme))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(16.dp),
                ) {
                    if (showArabic) {
                        ArabicText(if (prefs.script == "indopak") PREVIEW_INDOPAK else PREVIEW_UTHMANI, quranTextStyle(prefs.script, prefs.arabicPx), color = MaterialTheme.colorScheme.onBackground)
                    }
                    if (showTranslation) {
                        if (showArabic) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Text(PREVIEW_BN, fontSize = prefs.banglaPx.sp, lineHeight = (prefs.banglaPx * 1.8f).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SettingsSection("পড়ার ধরন") {
                OptionGrid(VIEW_MODES, prefs.view) { onChange(prefs.copy(view = it)) }
            }

            SettingsSection("অক্ষরের আকার") {
                if (showArabic) {
                    SizeSlider("আরবি", prefs.arabicPx, QuranReadPrefs.ARABIC_MIN, QuranReadPrefs.ARABIC_MAX, 2) { onChange(prefs.copy(arabicPx = it)) }
                }
                if (showTranslation) {
                    SizeSlider("অনুবাদ", prefs.banglaPx, QuranReadPrefs.BANGLA_MIN, QuranReadPrefs.BANGLA_MAX, 1) { onChange(prefs.copy(banglaPx = it)) }
                } else {
                    Text(
                        "বাংলা অনুবাদ পড়তে উপরের পড়ার ধরনের “আরবি ও বাংলা” বা “শুধু বাংলা” নির্বাচন করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
                    )
                }
            }

            SettingsSection("পাতার রং") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderThemes.forEach { t ->
                        ThemeSwatch(t.label, Brush.verticalGradient(listOf(t.top, t.bottom)), t.ink, t.accent, prefs.theme == t.id) { onChange(prefs.copy(theme = t.id)) }
                    }
                    val appScheme = MaterialTheme.colorScheme
                    ThemeSwatch(AppThemeOption.second, Brush.verticalGradient(listOf(appScheme.background, appScheme.surface)), appScheme.onBackground, appScheme.primary, prefs.theme == AppThemeOption.first) {
                        onChange(prefs.copy(theme = AppThemeOption.first))
                    }
                }
            }

            SettingsSection("কুরআনের লিপি") {
                OptionGrid(SCRIPTS, prefs.script) { onChange(prefs.copy(script = it)) }
            }

            SettingsSection("তাজবীদ রঙ") {
                var legend by remember { mutableStateOf(false) }
                val on = prefs.tajweed
                Surface(
                    onClick = { onChange(prefs.copy(tajweed = !on)) },
                    shape = MaterialTheme.shapes.small,
                    color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("কলকলা, গুন্নাহ, ইখফা, মাদ্দ… রঙে দেখান", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (on) "চালু — ইন্দো-পাক ও উসমানী দুই লিপিতেই" else "বন্ধ — সাধারণ লেখা",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        androidx.compose.material3.Switch(checked = on, onCheckedChange = null)
                    }
                }
                androidx.compose.material3.TextButton(onClick = { legend = !legend }) { Text(if (legend) "রঙের অর্থ লুকান" else "কোন রঙ কী বোঝায়?") }
                if (legend) TajweedLegend(Modifier.padding(horizontal = 4.dp))
            }

            SettingsSection("তাফসীর") {
                val on = prefs.inlineTafsir
                val context = LocalContext.current
                Surface(
                    onClick = { onChange(prefs.copy(inlineTafsir = !on)) },
                    shape = MaterialTheme.shapes.small,
                    color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("অনুবাদের নিচে তাফসীর", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (prefs.view == "mushaf") "মুসহাফ ধরনে দেখা যায় না, অন্য পড়ার ধরন বাছুন"
                                else if (on) "চালু — প্রতিটি আয়াতের নিচেই তাফসীর, একটানা স্ক্রল করে পড়ুন" else "বন্ধ — তাফসীর বোতামে চাপলে আলাদা করে খুলবে",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        androidx.compose.material3.Switch(checked = on, onCheckedChange = null)
                    }
                }
                if (on) TafsirBookPicker(tafsirBook()) { chooseTafsir(context, it) }
            }

            SettingsSection("বাংলা অনুবাদ") {
                val context = androidx.compose.ui.platform.LocalContext.current
                val all = com.muhasabah.app.data.quran.QuranTranslations.all
                val current = all.firstOrNull { it.id == prefs.translation } ?: all.first()
                PickerDropdown(
                    title = current.name,
                    subtitle = listOfNotNull(
                        current.by.takeIf { it.isNotBlank() },
                        if (com.muhasabah.app.data.quran.QuranTranslations.isOnPhone(context, current.id)) null else "প্রথমবার ইন্টারনেট থেকে নামবে",
                    ).joinToString(" · ").ifBlank { null },
                    options = all.map { Triple(it.id, it.name, it.by.takeIf { b -> b.isNotBlank() }) },
                    selected = current.id,
                ) { onChange(prefs.copy(translation = it)) }
            }

            SettingsSection("তিলাওয়াত") {
                val reciter = QuranReciters.firstOrNull { it.id == prefs.validReciter } ?: QuranReciters.first()
                PickerDropdown(
                    title = reciter.name,
                    subtitle = null,
                    options = QuranReciters.map { Triple(it.id, it.name, null) },
                    selected = reciter.id,
                ) { onChange(prefs.copy(reciter = it)) }
                Spacer(Modifier.height(10.dp))
                Text("গতি", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Segmented(QuranReadPrefs.SPEEDS.map { speedLabel(it) }, QuranReadPrefs.SPEEDS.indexOf(prefs.speed)) { onChange(prefs.copy(speed = QuranReadPrefs.SPEEDS[it])) }
                Spacer(Modifier.height(6.dp))
                Text("প্রতি আয়াত পুনরাবৃত্তি", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Segmented(QuranReadPrefs.REPEATS.map { bn(it) + " বার" }, QuranReadPrefs.REPEATS.indexOf(prefs.repeat)) { onChange(prefs.copy(repeat = QuranReadPrefs.REPEATS[it])) }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun OptionGrid(options: List<Triple<String, String, String>>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (value, label, _) ->
                    OptionRow(label, null, selected == value, Modifier.weight(1f)) { onSelect(value) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One field showing the current choice; tapping opens the whole list (translation, reciter). */
@Composable
private fun PickerDropdown(title: String, subtitle: String?, options: List<Triple<String, String, String?>>, selected: String, onSelect: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, scheme.outlineVariant),
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.primary)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 380.dp)) {
            options.forEach { (id, label, hint) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Column {
                            Text(label, fontWeight = if (id == selected) FontWeight.Bold else FontWeight.Normal, color = if (id == selected) scheme.primary else scheme.onSurface)
                            if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                        }
                    },
                    trailingIcon = { if (id == selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp)) },
                    onClick = { open = false; onSelect(id) },
                )
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, hint: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = if (selected) scheme.primary else scheme.onSurface)
                if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 2)
            }
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ThemeSwatch(label: String, brush: Brush, ink: androidx.compose.ui.graphics.Color, accent: androidx.compose.ui.graphics.Color, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(78.dp).clip(RoundedCornerShape(12.dp))
            .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(10.dp)).background(brush).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.fillMaxWidth().height(2.dp).background(accent, CircleShape))
                Box(Modifier.fillMaxWidth().height(4.dp).background(ink.copy(alpha = 0.8f), CircleShape))
                Box(Modifier.fillMaxWidth(0.7f).height(4.dp).background(ink.copy(alpha = 0.55f), CircleShape))
            }
            if (selected) {
                Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(18.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SizeSlider(label: String, value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(if (com.muhasabah.app.ui.common.Lang.english) 84.dp else 56.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(((it - min) / step).toInt() * step + min) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min) / step - 1,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(width = 40.dp, height = 30.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
            Text(bn(value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == selected,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, labels.size),
                icon = {},
            ) { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
    }
}

// ── Ayah actions ─────────────────────────────────────────────────────────

@Composable
internal fun AyahActionsSheet(
    ayah: Ayah,
    surahs: List<Surah>,
    prefs: QuranReadPrefs,
    playing: Boolean,
    bookmarked: Boolean,
    onTafsir: () -> Unit,
    onPlay: () -> Unit,
    onBookmark: () -> Unit,
    onMarkHere: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val toast = rememberToast()
    QuranSheet(onDismiss, scroll = true) {
        SheetTitle("আয়াত ${citation(ayah, surahs)}")
        ArabicText(ayah.arabic, quranTextStyle(prefs.script, 24), maxLines = 3)
        if (ayah.bangla.isNotBlank()) {
            OwnText(ayah.bangla, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onTafsir, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = MaterialTheme.shapes.medium) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("তাফসীর পড়ুন")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionTile(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "থামান" else "তিলাওয়াত", Modifier.weight(1f), onPlay)
            ActionTile(if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (bookmarked) "বুকমার্ক সরান" else "বুকমার্ক", Modifier.weight(1f), onBookmark)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionTile(Icons.Rounded.ContentCopy, "কপি", Modifier.weight(1f)) {
                copyText(context, ayahShareText(ayah, surahs))
                toast("আয়াত কপি হয়েছে")
                onDismiss()
            }
            ActionTile(Icons.Rounded.Share, "শেয়ার", Modifier.weight(1f)) {
                shareText(context, citation(ayah, surahs), ayahShareText(ayah, surahs) + "\n" + ayahUrl(ayah))
                onDismiss()
            }
            ActionTile(Icons.Rounded.PinDrop, "এখানে থামলাম", Modifier.weight(1f), onMarkHere)
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 64.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

// ── Tafsir (website: tafsir-sheet.tsx) ───────────────────────────────────

private val tafsirCache = HashMap<String, QuranTafsir>()
private const val SHORT_NAME = "সংক্ষিপ্ত তাফসীর (আল-মুখতাসার)"

/** Goes up when another tafsir book is chosen, so the open page follows. */
private var tafsirChoice by mutableIntStateOf(0)

private fun chooseTafsir(context: android.content.Context, id: Int) {
    QuranTafsirStore.choose(context, id)
    tafsirChoice++
}

/** The tafsir book in use. */
@Composable
internal fun tafsirBook(): QuranTafsirOption {
    val context = LocalContext.current
    return remember(tafsirChoice) { QuranTafsirStore.chosen(context).let { id -> QuranTafsirOptions.firstOrNull { it.id == id } } ?: QuranTafsirOptions.first() }
}

/** Whose translation it is, under the text. */
@Composable
internal fun TranslatorLine(ayah: Ayah) {
    if (ayah.translator.isNotBlank()) Text("অনুবাদ: ${ayah.translator}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}

/** The tafsir of ayah [index] on the page itself, under its translation ("অনুবাদের নিচে তাফসীর"). */
@Composable
internal fun InlineTafsir(ayahs: List<Ayah>, index: Int, book: QuranTafsirOption, size: Int, onOpen: () -> Unit) {
    val ayah = ayahs[index]
    val context = LocalContext.current
    val app = app()
    fun key(a: Ayah) = "${a.surahNumber}:${a.numberInSurah}:${book.id}"
    suspend fun fetch(a: Ayah) = tafsirCache[key(a)] ?: QuranTafsirStore.get(context, app.api, app.http, a.surahNumber, a.numberInSurah, book.id).also { tafsirCache[key(a)] = it }
    var data by remember(ayah.number, book.id) { mutableStateOf(tafsirCache[key(ayah)]) }
    var failed by remember(ayah.number, book.id) { mutableStateOf(false) }
    var attempt by remember(ayah.number, book.id) { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(ayah.number, book.id, attempt) {
        try {
            failed = false
            data = fetch(ayah)
            // The neighbours too, so they already have their height when they scroll in.
            for (i in listOf(index + 1, index - 1, index + 2, index - 2, index - 3)) ayahs.getOrNull(i)?.let { fetch(it) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (data == null) failed = true
        }
    }
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(MaterialTheme.shapes.medium).background(scheme.surfaceContainerHigh).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(if ("তাফসীর" in book.fullName) book.credit else "তাফসীর: ${book.credit}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = scheme.primary)
        val t = data
        // A passage explained together is written once, under its first ayah on this page.
        val first = t != null && t.from in 1 until ayah.numberInSurah && ayahs.getOrNull(index - 1)?.surahNumber == ayah.surahNumber
        when {
            t == null && failed -> androidx.compose.material3.TextButton(onClick = { attempt++ }) { Text("তাফসীর লোড করা যায়নি — আবার চেষ্টা করুন") }
            t == null -> Text("তাফসীর লোড হচ্ছে…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            first -> Text(
                "আয়াত ${bn(t!!.from)} এর তাফসীরে এই আয়াতের ব্যাখ্যাও আছে। এখানে পড়তে চাপুন।",
                style = MaterialTheme.typography.bodySmall, color = scheme.primary,
                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onOpen).padding(vertical = 6.dp),
            )
            t.text.isBlank() && t.extra.isBlank() -> Text("এই আয়াতের জন্য আলাদা কোনো তাফসীর পাওয়া যায়নি।", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            else -> {
                if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                if (t.text.isNotBlank()) TafsirText(t.text, size.toFloat(), arabic = book.arabic)
                if (t.extra.isNotBlank()) {
                    Text(SHORT_NAME, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = scheme.primary)
                    TafsirText(t.extra, size.toFloat(), arabic = false)
                }
            }
        }
    }
}

/**
 * Tafsir of one ayah, with the tafsir books, text size, copy, and previous/next ayah
 * inside [ayahs] (the open surah/juz).
 */
@Composable
internal fun TafsirSheet(ayahs: List<Ayah>, startIndex: Int, surahs: List<Surah>, prefs: QuranReadPrefs, onDismiss: () -> Unit) {
    var index by remember { mutableIntStateOf(startIndex) }
    val ayah = ayahs.getOrNull(index) ?: return
    val context = LocalContext.current
    var tafsirId by rememberSaveable { mutableIntStateOf(QuranTafsirStore.chosen(context)) }
    val book = QuranTafsirOptions.firstOrNull { it.id == tafsirId } ?: QuranTafsirOptions.first()
    var size by rememberSaveable { mutableFloatStateOf(17f) }
    val api = app().api
    val http = app().http
    val toast = rememberToast()
    val key = "${ayah.surahNumber}:${ayah.numberInSurah}:$tafsirId"
    val loader = rememberLoader(key) {
        tafsirCache[key] ?: QuranTafsirStore.get(context, api, http, ayah.surahNumber, ayah.numberInSurah, tafsirId).also { tafsirCache[key] = it }
    }
    val surah = surahs.getOrNull(ayah.surahNumber - 1)
    val title = "${surah?.shortBangla() ?: "সূরা ${bn(ayah.surahNumber)}"} • আয়াত ${bn(ayah.numberInSurah)}"

    QuranSheet(onDismiss, skipPartial = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text("পারা ${bn(quranJuzOf(ayah.surahNumber, ayah.numberInSurah))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { index-- }, enabled = index > 0) { Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "আগের আয়াত") }
            IconButton(onClick = { index++ }, enabled = index < ayahs.lastIndex) { Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "পরের আয়াত") }
        }
        TafsirBookPicker(book) { tafsirId = it; chooseTafsir(context, it) }
        Spacer(Modifier.height(8.dp))
        // A new ayah or book starts from the top.
        Column(Modifier.verticalScroll(remember(ayah.number, tafsirId) { ScrollState(0) })) {
            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(14.dp)) {
                ArabicText(ayah.arabic, quranTextStyle(prefs.script, 24))
                if (ayah.bangla.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    OwnText(ayah.bangla, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TranslatorLine(ayah)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val data = loader.value
                Column(Modifier.weight(1f)) {
                    Text("তাফসীর", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(book.credit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { size = (size - 1.5f).coerceAtLeast(14f) }, enabled = size > 14f) { Icon(Icons.Rounded.TextDecrease, contentDescription = "ফন্টের আকার কমান") }
                Text(bn(size.toInt()), style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = { size = (size + 1.5f).coerceAtMost(26f) }, enabled = size < 26f) { Icon(Icons.Rounded.TextIncrease, contentDescription = "ফন্টের আকার বাড়ান") }
                IconButton(
                    onClick = {
                        val plain = AnnotatedString.fromHtml(data?.text.orEmpty()).text.trim()
                        val short = data?.extra?.ifBlank { null }?.let { "\n\nসংক্ষিপ্ত তাফসীর:\n" + AnnotatedString.fromHtml(it).text.trim() }.orEmpty()
                        copyText(context, "$title\n${book.credit}\n\n$plain$short\n\n${book.source}")
                        toast("তাফসীর কপি করা হয়েছে")
                    },
                    enabled = data != null && (data.text.isNotBlank() || data.extra.isNotBlank()),
                ) { Icon(Icons.Rounded.ContentCopy, contentDescription = "তাফসীর কপি করুন") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(top = 12.dp)) {
                when (val s = loader.state) {
                    is Load.Loading -> Row(Modifier.align(Alignment.TopCenter).padding(top = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("তাফসীর লোড হচ্ছে…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    is Load.Failed -> Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (s.offline) "ইন্টারনেট সংযোগ নেই" else "তাফসীর লোড করা যায়নি", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        if (s.offline) {
                            Text("ডাউনলোড পাতা থেকে এই তাফসীর অফলাইনের জন্য নামিয়ে রাখতে পারেন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = loader.retry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("আবার চেষ্টা করুন")
                        }
                    }
                    is Load.Ready -> {
                        val html = s.value.text
                        if (html.isBlank() && s.value.extra.isBlank()) {
                            Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("এই আয়াতের জন্য আলাদা কোনো তাফসীর পাওয়া যায়নি।", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                                Text("অন্য তাফসীর গ্রন্থ নির্বাচন করে দেখতে পারেন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (s.value.note.isNotBlank()) {
                                    Text(
                                        s.value.note,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.secondaryContainer).padding(12.dp),
                                    )
                                }
                                if (html.isNotBlank()) TafsirText(html, size, arabic = book.arabic)
                                if (s.value.extra.isNotBlank()) {
                                    Text(SHORT_NAME, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    TafsirText(s.value.extra, size, arabic = false)
                                }
                                Text(book.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One row with the chosen book; tapping it lists all the books. */
@Composable
private fun TafsirBookPicker(book: QuranTafsirOption, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Surface(
            onClick = { open = true },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(book.fullName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "তাফসীরের বই বদলান")
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            QuranTafsirOptions.forEach { opt ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(opt.fullName, fontWeight = if (opt.id == book.id) FontWeight.Bold else null)
                            if (opt.by.isNotBlank()) Text(opt.by, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (opt.about.isNotBlank()) Text(opt.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = { open = false; onPick(opt.id) },
                )
            }
        }
    }
}

@Composable
private fun TafsirText(html: String, size: Float, arabic: Boolean) {
    val text = remember(html) { calmHeadings(trimEnd(AnnotatedString.fromHtml(html))) }
    if (arabic) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(text, style = quranTextStyle("uthmani", (size + 4).toInt()), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
        }
    } else {
        Text(text, fontSize = size.sp, lineHeight = (size * 1.9f).sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Headings inside a tafsir only a little larger than its text, so they do not outweigh the ayah. */
private fun calmHeadings(s: AnnotatedString) = AnnotatedString(
    s.text,
    s.spanStyles.map { r -> if (r.item.fontSize.isEm && r.item.fontSize.value > 1.12f) r.copy(item = r.item.copy(fontSize = androidx.compose.ui.unit.TextUnit(1.12f, androidx.compose.ui.unit.TextUnitType.Em))) else r },
    s.paragraphStyles,
)

private fun trimEnd(s: AnnotatedString): AnnotatedString {
    var end = s.length
    while (end > 0 && s[end - 1].isWhitespace()) end--
    return s.subSequence(0, end)
}

// ── Jump to ayah ─────────────────────────────────────────────────────────

/** One surah's ayah range inside the open surah/juz. */
internal data class JumpGroup(val surah: Int, val first: Int, val last: Int)

@Composable
internal fun JumpSheet(groups: List<JumpGroup>, surahs: List<Surah>, onGo: (surah: Int, ayah: Int) -> Unit, onPickOther: () -> Unit, onDismiss: () -> Unit) {
    var target by remember { mutableIntStateOf(groups.firstOrNull()?.surah ?: 1) }
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val group = groups.firstOrNull { it.surah == target } ?: groups.firstOrNull()

    fun go() {
        val g = group ?: return
        val digits = value.trim().map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")
        val n = digits.toIntOrNull()
        if (n == null || n < g.first || n > g.last) {
            error = "${bn(g.first)} থেকে ${bn(g.last)} এর মধ্যে নম্বর দিন"
            return
        }
        onGo(g.surah, n)
    }

    QuranSheet(onDismiss, skipPartial = true, scroll = true) {
        SheetTitle("আয়াতে যান")
        if (groups.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEach { g ->
                    FilterChip(selected = g.surah == group?.surah, onClick = { target = g.surah; error = null }, label = { Text(surahs.getOrNull(g.surah - 1)?.shortBangla() ?: bn(g.surah)) })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.take(3); error = null },
                modifier = Modifier.weight(1f),
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                placeholder = { Text(group?.let { "আয়াত নম্বর (${bn(it.first)}–${bn(it.last)})" } ?: "আয়াত নম্বর") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go() }),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { go() }, modifier = Modifier.height(56.dp), shape = MaterialTheme.shapes.medium) { Text("যান") }
        }
        // Quick picks: every 10th ayah of the chosen surah.
        group?.let { g ->
            val picks = (listOf(g.first) + (((g.first / 10) + 1) * 10..g.last step 10).toList()).distinct()
            if (picks.size > 1) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    picks.take(30).forEach { n ->
                        Surface(onClick = { onGo(g.surah, n) }, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(bn(n), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onPickOther, modifier = Modifier.fillMaxWidth()) { Text("অন্য সূরা / পারা বেছে নিন") }
    }
}
