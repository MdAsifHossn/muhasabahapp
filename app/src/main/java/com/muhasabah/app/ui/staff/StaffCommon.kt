package com.muhasabah.app.ui.staff

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.site.LoggedOutException
import com.muhasabah.app.data.site.STAFF_ONLY_MESSAGE
import com.muhasabah.app.ui.common.ErrorView
import com.muhasabah.app.ui.common.Load
import com.muhasabah.app.ui.common.Loader
import com.muhasabah.app.ui.common.LoadingView
import com.muhasabah.app.ui.common.LoginNeededView
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberToast
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.muhasabah.app.ui.theme.palette

// ── Labels (same as the website's lib/constants.ts) ──────────────────────

internal val STAFF_CATEGORY_LABELS = linkedMapOf(
    "SALAH" to "নামাজ", "JUMUAH" to "জুমার বিশেষ আমল", "QURAN" to "কুরআন", "DHIKR" to "যিকির ও মুনাজাত",
    "SUNNAH" to "সুন্নাহ ও দৈনিক অভ্যাস", "CHARACTER" to "আখলাক", "SERVICE" to "খেদমত", "SELF_DISCIPLINE" to "আত্মসংযম",
    "READING" to "দ্বীনি অধ্যয়ন", "OTHER" to "অন্যান্য",
)
internal val STAFF_INPUT_LABELS = linkedMapOf(
    "BOOLEAN" to "হ্যাঁ/না", "NUMBER" to "সংখ্যা", "MINUTES" to "মিনিট", "PAGES" to "পৃষ্ঠা", "AYAT" to "আয়াত", "COUNT" to "গণনা", "TEXT" to "লিখিত",
)
internal val STAFF_WEEKDAY_LABELS = linkedMapOf(
    "SUNDAY" to "রবিবার", "MONDAY" to "সোমবার", "TUESDAY" to "মঙ্গলবার", "WEDNESDAY" to "বুধবার",
    "THURSDAY" to "বৃহস্পতিবার", "FRIDAY" to "শুক্রবার", "SATURDAY" to "শনিবার",
)
internal val STAFF_ROLE_LABELS = mapOf("MEMBER" to "সদস্য", "USTADH" to "উস্তাদজি", "ADMIN" to "পুরনো অ্যাডমিন (মাইগ্রেট করুন)")
internal val STAFF_GENDER_LABELS = mapOf("MALE" to "পুরুষ", "FEMALE" to "নারী", "OTHER" to "অন্যান্য")

/** Deeper gold that stays readable as text on light cards; the palette's light gold in dark mode. */
internal val StaffGold: Color @Composable get() = com.muhasabah.app.ui.amal.AmalGold
internal val StaffFemale: Color @Composable get() = palette.female
internal val StaffSuccess: Color @Composable get() = palette.success
internal val StaffWarning: Color @Composable get() = palette.warning
internal val StaffDanger: Color @Composable get() = palette.danger
internal val StaffInfo: Color @Composable get() = palette.info

@Composable
internal fun percentColor(v: Double): Color = when {
    v >= 75 -> StaffSuccess
    v >= 40 -> StaffWarning
    else -> StaffDanger
}

internal fun pct(v: Double?): String = bn(Math.round(v ?: 0.0)) + "%"

internal fun trimNum(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else "%.2f".format(d).trimEnd('0').trimEnd('.')

// ── Dates (Bangladesh time, Bangla digits) ───────────────────────────────

private val BN_MONTHS = listOf("জানুয়ারী", "ফেব্রুয়ারী", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
private val DHAKA: ZoneId = ZoneId.of("Asia/Dhaka")

internal fun parseIso(iso: String): ZonedDateTime? = runCatching { Instant.parse(iso).atZone(DHAKA) }.getOrNull()

/** "৩ ডিসেম্বর, ২০২৬" (or without the year). */
internal fun bnDate(iso: String, withYear: Boolean = true): String {
    val d = parseIso(iso) ?: return ""
    val base = "${bn(d.dayOfMonth)} ${BN_MONTHS[d.monthValue - 1]}"
    return if (withYear) "$base, ${bn(d.year)}" else base
}

/** Same day-part clock as the website's chat: "সকাল ৯:০৫". */
internal fun bnChatTime(iso: String): String {
    val d = parseIso(iso) ?: return ""
    val h = d.hour
    val part = when {
        h < 4 -> "রাত"; h < 6 -> "ভোর"; h < 12 -> "সকাল"; h < 15 -> "দুপুর"; h < 18 -> "বিকাল"; h < 20 -> "সন্ধ্যা"; else -> "রাত"
    }
    val h12 = if (h % 12 == 0) 12 else h % 12
    return bn("$part $h12:%02d".format(d.minute))
}

internal fun bnChatDay(iso: String): String {
    val d = parseIso(iso)?.toLocalDate() ?: return ""
    val today = ZonedDateTime.now(DHAKA).toLocalDate()
    return when (d) {
        today -> "আজ"
        today.minusDays(1) -> "গতকাল"
        else -> "${bn(d.dayOfMonth)} ${BN_MONTHS[d.monthValue - 1]}, ${bn(d.year)}"
    }
}

/** Inbox stamp: time for today, otherwise a short date. */
internal fun bnInboxStamp(iso: String): String {
    val d = parseIso(iso) ?: return ""
    return if (d.toLocalDate() == ZonedDateTime.now(DHAKA).toLocalDate()) bnChatTime(iso) else bnDate(iso, withYear = false)
}

// ── Loading with a clear "staff only" state ──────────────────────────────

@Composable
internal fun <T> StaffLoad(loader: Loader<T>, content: @Composable (T) -> Unit) {
    when (val s = loader.state) {
        is Load.Loading -> LoadingView()
        is Load.Failed -> when {
            s.loggedOut -> LoginNeededView()
            s.message == STAFF_ONLY_MESSAGE -> StaffOnlyView()
            else -> ErrorView(s.message, s.offline, loader.retry)
        }
        is Load.Ready -> content(s.value)
    }
}

@Composable
internal fun StaffOnlyView() {
    val nav = nav()
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("শুধু উস্তাদজির জন্য", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "এই অংশটি উস্তাদ প্যানেলের। আপনার অ্যাকাউন্টে এটি দেখার অনুমতি নেই।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { nav.back() }) { Text("ফিরে যান") }
    }
}

// ── Running website actions ──────────────────────────────────────────────

/** Runs website actions one at a time with a busy flag, toasts the result and refreshes after success. */
internal class StaffRunner(private val scope: CoroutineScope, private val toast: (String) -> Unit, private val onDone: () -> Unit) {
    var busy by mutableStateOf(false)
        private set

    /** [success] null = use the String the block returns. */
    fun run(success: String?, fallback: String = "কাজটি সম্পন্ন হয়নি।", after: () -> Unit = {}, block: suspend () -> Any?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val r = block()
                toast(success ?: (r as? String) ?: "সম্পন্ন হয়েছে।")
                after()
                onDone()
            } catch (e: LoggedOutException) {
                toast("লগইন করা নেই — আবার প্রবেশ করুন।")
            } catch (e: ApiException) {
                toast(e.message?.takeIf { it.isNotBlank() } ?: fallback)
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(fallback)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun rememberStaffRunner(onDone: () -> Unit): StaffRunner {
    val scope = rememberCoroutineScope()
    val toast = rememberToast()
    return remember(scope) { StaffRunner(scope, toast, onDone) }
}

// ── Small pieces ─────────────────────────────────────────────────────────

@Composable
internal fun StaffAvatar(name: String, female: Boolean, size: Int = 40) {
    val bg = if (female) StaffFemale.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer
    val fg = if (female) StaffFemale else MaterialTheme.colorScheme.primary
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).ifEmpty { "?" }, color = fg, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
internal fun StaffPill(text: String, color: Color = MaterialTheme.colorScheme.primary, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** Horizontally scrolling filter chips with counts (the website's Segmented control). */
@Composable
internal fun <T> StaffSegmented(value: T, options: List<Triple<T, String, Int?>>, onChange: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (v, label, count) ->
            FilterChip(
                selected = v == value,
                onClick = { onChange(v) },
                label = { Text(if (count != null) "$label ${bn(count)}" else label) },
            )
        }
    }
}

@Composable
internal fun StaffSearchField(value: String, placeholder: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun StaffEmpty(title: String, note: String? = null) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (note != null) {
                Spacer(Modifier.height(6.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun StaffConfirm(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = true) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}

/** Bottom sheet for editors (the website's Sheet). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StaffSheet(title: String, description: String? = null, onClose: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

/** A labelled dropdown (the website's <Select>). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StaffSelect(label: String, value: String, options: List<Pair<String, String>>, onChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { if (enabled) open = it }, modifier = modifier) {
        OutlinedTextField(
            value = com.muhasabah.app.ui.common.Lang.t(options.firstOrNull { it.first == value }?.second ?: ""),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled),
        )
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (v, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onChange(v); open = false })
            }
        }
    }
}

/** Checkbox card with a title and helper line. */
@Composable
internal fun StaffCheck(title: String, helper: String?, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Surface(
        onClick = { if (enabled) onChange(!checked) },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
            Checkbox(checked = checked, onCheckedChange = if (enabled) onChange else null, enabled = enabled)
            Column(Modifier.padding(top = 10.dp, end = 6.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                if (helper != null) Text(helper, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun StaffSubmitButton(text: String, busy: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled && !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Text(if (busy) "সংরক্ষণ হচ্ছে…" else text)
    }
}

@Composable
internal fun StaffStatTile(label: String, value: String, note: String?, color: Color, modifier: Modifier = Modifier, progress: Double? = null) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = modifier, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
            if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            if (progress != null) {
                Spacer(Modifier.height(6.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { (progress / 100).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(5.dp)),
                    color = color,
                )
            }
        }
    }
}

internal val StaffListPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)

@Composable
internal fun StaffOutlinedAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
