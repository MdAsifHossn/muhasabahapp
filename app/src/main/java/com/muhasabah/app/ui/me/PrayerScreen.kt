package com.muhasabah.app.ui.me

import androidx.compose.foundation.layout.heightIn
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.AppJson
import com.muhasabah.app.data.PrayerMinutes
import com.muhasabah.app.data.PrayerStore
import com.muhasabah.app.data.site.MeForbidden
import com.muhasabah.app.data.site.MePrayerReminders
import com.muhasabah.app.data.site.parseMePrayerHeader
import com.muhasabah.app.ui.common.AppTopBar
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.nav
import com.muhasabah.app.ui.common.rememberLoader
import com.muhasabah.app.ui.common.rememberToast
import java.net.URLEncoder
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.common.HeroCard

// ── Website rules (lib/forbidden-times.ts) ───────────────────────────────

private enum class Kind { WAQT, FORBIDDEN, INFO }

private data class TimelineRow(val id: String, val label: String, val start: Int, val end: Int?, val kind: Kind, val icon: ImageVector, val hint: String? = null)

private fun buildRows(m: PrayerMinutes): List<TimelineRow> {
    val rows = listOf(
        TimelineRow("sahari", "সেহরির শেষ সময়", m.sahariEnd, null, Kind.INFO, Icons.Rounded.Restaurant),
        TimelineRow("fajr", "ফজর", m.fajr, m.sunrise, Kind.WAQT, Icons.Rounded.WbTwilight),
        TimelineRow("dhuhr", "যোহর", m.dhuhr, m.asr, Kind.WAQT, Icons.Rounded.WbSunny),
        TimelineRow("asr", "আসর", m.asr, m.maghrib - MeForbidden.SUNSET, Kind.WAQT, Icons.Rounded.WbSunny),
        TimelineRow("maghrib", "মাগরিব", m.maghrib, m.isha, Kind.WAQT, Icons.Rounded.WbTwilight),
        TimelineRow("isha", "এশা", m.isha, 24 * 60, Kind.WAQT, Icons.Rounded.Bedtime),
        TimelineRow("sunrise-at", "সূর্যোদয়", m.sunrise, null, Kind.INFO, Icons.Rounded.WbTwilight),
        TimelineRow("ishraq", "ইশরাকের সময় শুরু", m.ishraq, null, Kind.INFO, Icons.Rounded.WbSunny),
        TimelineRow("f-sunrise", "নিষিদ্ধ: সূর্যোদয়ের সময়", m.sunrise, m.sunrise + MeForbidden.SUNRISE, Kind.FORBIDDEN, Icons.Rounded.GppMaybe, "সূর্য পুরোপুরি উঠে যাওয়া পর্যন্ত"),
        TimelineRow("f-zawal", "নিষিদ্ধ: দ্বিপ্রহর (যাওয়াল)", m.dhuhr - MeForbidden.ZAWAL, m.dhuhr, Kind.FORBIDDEN, Icons.Rounded.GppMaybe, "সূর্য ঠিক মাথার উপরে থাকার সময়"),
        TimelineRow("f-sunset", "নিষিদ্ধ: সূর্যাস্তের সময়", m.maghrib - MeForbidden.SUNSET, m.maghrib, Kind.FORBIDDEN, Icons.Rounded.GppMaybe, "সূর্য হলুদ হওয়া থেকে অস্ত যাওয়া পর্যন্ত"),
        TimelineRow("iftar", "ইফতার", m.iftar, null, Kind.INFO, Icons.Rounded.Restaurant),
    )
    return rows.sortedWith(compareBy<TimelineRow> { it.start }.thenBy { it.kind.order() })
}

private fun Kind.order() = when (this) { Kind.INFO -> 0; Kind.WAQT -> 1; Kind.FORBIDDEN -> 2 }

private fun clockBn(minutes: Int, period: Boolean = false): String {
    val total = ((minutes % 1440) + 1440) % 1440
    val h = total / 60
    val m = total % 60
    val text = bn("%d:%02d".format(if (h % 12 == 0) 12 else h % 12, m))
    if (!period) return text
    val label = when { h < 4 -> "রাত"; h < 12 -> "সকাল"; h < 15 -> "দুপুর"; h < 17 -> "বিকাল"; h < 19 -> "সন্ধ্যা"; else -> "রাত" }
    return "$label $text"
}

private fun durationBn(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hours = safe / 60
    val rest = safe % 60
    return if (hours > 0) "${bn(hours)} ঘণ্টা ${bn(rest)} মিনিট" else "${bn(rest)} মিনিট"
}

private val BD_CITIES = listOf(
    PrayerStore.Place(23.8103, 90.4125, "Asia/Dhaka", "ঢাকা"),
    PrayerStore.Place(22.3569, 91.7832, "Asia/Dhaka", "চট্টগ্রাম"),
    PrayerStore.Place(24.8949, 91.8687, "Asia/Dhaka", "সিলেট"),
    PrayerStore.Place(24.3745, 88.6042, "Asia/Dhaka", "রাজশাহী"),
    PrayerStore.Place(22.8456, 89.5403, "Asia/Dhaka", "খুলনা"),
    PrayerStore.Place(22.701, 90.3535, "Asia/Dhaka", "বরিশাল"),
    PrayerStore.Place(25.7439, 89.2752, "Asia/Dhaka", "রংপুর"),
    PrayerStore.Place(24.7471, 90.4203, "Asia/Dhaka", "ময়মনসিংহ"),
    PrayerStore.Place(23.4607, 91.1809, "Asia/Dhaka", "কুমিল্লা"),
    PrayerStore.Place(21.4272, 92.0058, "Asia/Dhaka", "কক্সবাজার"),
)

/** The website's /dashboard/prayer — নামাজের সময়, location and reminder settings. */
@Composable
fun MePrayerScreen() {
    val application = app()
    val store = application.prayerStore
    val site = application.site
    val nav = nav()
    val toast = rememberToast()

    var place by remember { mutableStateOf(store.place) }
    var timing by remember { mutableStateOf(store.lastTiming) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    val header = rememberLoader(Unit) { parseMePrayerHeader(site.page("/dashboard/prayer")) }.value

    val zone = remember(place) { runCatching { ZoneId.of(place.tz) }.getOrDefault(ZoneId.systemDefault()) }
    var now by remember { mutableStateOf(ZonedDateTime.now(zone)) }
    LaunchedEffect(zone) {
        while (true) {
            now = ZonedDateTime.now(zone)
            delay(20_000)
        }
    }
    LaunchedEffect(place, reload) {
        loading = true
        error = null
        try {
            val fresh = application.api.prayerTimes(place.lat, place.lon, place.tz, place.name)
            timing = fresh
            store.lastTiming = fresh
        } catch (e: ApiException) {
            error = if (e.offline) "অফলাইন — শেষ সংরক্ষিত সময় দেখানো হচ্ছে" else e.message
        } finally {
            loading = false
        }
    }

    Scaffold(topBar = { AppTopBar("নামাজের সময়", subtitle = listOfNotNull(place.name, header?.eyebrow?.substringAfter("•", "")?.trim()?.takeIf { it.isNotBlank() }).joinToString(" • "), onBack = nav::back) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            header?.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionCard(onClick = { nav.openSite("/prayer/duas") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("নামাজে পঠিতব্য যাবতীয় আরবি ও বাংলা অর্থ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text("তাকবীরে তাহরীমা থেকে সালাম পর্যন্ত প্রতিটি রুকনের বিশুদ্ধ আরবি ও প্রামাণ্য অর্থ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("সময় যে জায়গার জন্য দেখাচ্ছে", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { picking = true }) {
                        Icon(Icons.Rounded.Place, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            error?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = { reload++ }) { Text("আবার চেষ্টা") }
                }
            }
            val minutes = timing?.minutes
            if (minutes == null) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (loading) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)) }
                        Text("${place.name} এর সময় লোড হচ্ছে…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Timeline(minutes, now.hour * 60 + now.minute)
                if (timing?.source == "fallback") {
                    Text("লাইভ সময় পাওয়া যায়নি — আনুমানিক সময় দেখানো হচ্ছে।", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ReminderCard()
            Spacer(Modifier.height(12.dp))
        }
    }

    if (picking) {
        LocationSheet(
            current = place,
            onDismiss = { picking = false },
            onChoose = { chosen ->
                store.place = chosen
                place = chosen
                picking = false
                toast("${chosen.name} এর সময় দেখানো হচ্ছে")
            },
        )
    }
}

@Composable
private fun Timeline(m: PrayerMinutes, now: Int) {
    val rows = remember(m) { buildRows(m) }
    val upcoming = rows.firstOrNull { it.start > now }
    val fajr = rows.first { it.id == "fajr" }
    val nextLabel = (upcoming?.label ?: "আগামীকাল ফজর").replace(Regex("^নিষিদ্ধ: "), "নিষিদ্ধ সময় — ")
    val nextStart = upcoming?.start ?: fajr.start
    val inMinutes = if (upcoming != null) upcoming.start - now else 24 * 60 - now + fajr.start

    HeroCard(shape = RoundedCornerShape(14.dp)) {
        Text("পরবর্তী", color = palette.onHeroMuted, style = MaterialTheme.typography.labelMedium)
        Text(nextLabel, color = palette.onHero, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Text("${com.muhasabah.app.ui.common.Lang.t(clockBn(nextStart, true))} • ${com.muhasabah.app.ui.common.Lang.t("${durationBn(inMinutes)} পর")}", color = palette.onHero.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
    }

    SectionCard {
        Column {
            rows.forEachIndexed { index, row ->
                val current = row.end != null && now >= row.start && now < row.end
                val past = (row.end ?: (row.start + 1)) <= now
                val (tileBg, tileFg) = when (row.kind) {
                    Kind.FORBIDDEN -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                    Kind.WAQT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                    Kind.INFO -> palette.goldSoft to com.muhasabah.app.ui.amal.AmalGold
                }
                val rowBg = when {
                    current && row.kind == Kind.FORBIDDEN -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    current && row.kind == Kind.WAQT -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else -> Color.Transparent
                }
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(rowBg).alpha(if (past && !current) 0.55f else 1f).padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(tileBg), contentAlignment = Alignment.Center) {
                        Icon(row.icon, null, tint = tileFg, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(row.label, fontWeight = FontWeight.SemiBold, color = if (row.kind == Kind.FORBIDDEN) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        row.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (current) {
                            Text(
                                (if (row.kind == Kind.FORBIDDEN) "এখন নিষিদ্ধ সময়" else "চলমান ওয়াক্ত") + " — ${durationBn(row.end - now)} বাকি",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.kind == Kind.FORBIDDEN) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(clockBn(row.start), fontWeight = FontWeight.SemiBold)
                        if (row.end != null && row.end < 24 * 60) Text("– ${clockBn(row.end)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    Text("নিষিদ্ধ সময় (আনুমানিক): ${MeForbidden.NOTE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * The website's ReminderSettingsCard. Phone push here = Android notifications for this app (FCM);
 * the other switches are saved on this device (MePrayerReminders), like the website's localStorage.
 */
@Composable
private fun ReminderCard() {
    val context = LocalContext.current
    val toast = rememberToast()
    val settings by remember { MePrayerReminders.settings(context) }.collectAsState()
    var pushOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        pushOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pushOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (granted && pushOn) toast("পুশ চালু হয়েছে — অ্যাপ বন্ধ থাকলেও ফোনে জানানো হবে।")
        else openNotificationSettings(context)
    }

    MeCard("রিমাইন্ডার", Icons.Rounded.NotificationsActive) {
        Column {
            SwitchRow(Icons.Rounded.Smartphone, "ফোনে পুশ নোটিফিকেশন", "অ্যাপ বন্ধ থাকলেও নোটিশ ও বার্তা এলে ফোনে জানাবে", pushOn) { value ->
                if (value && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else {
                    if (!value) toast("ফোনের সেটিংস থেকে এই অ্যাপের নোটিফিকেশন বন্ধ করুন।")
                    openNotificationSettings(context)
                }
            }
            if (pushOn) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SwitchRow(Icons.AutoMirrored.Rounded.Chat, "বার্তা ও নোটিশের পুশ", "নতুন বার্তা, গ্রুপ বা নোটিশ এলে ফোনে জানাবে", settings.pushMessages) {
                    MePrayerReminders.update(context, settings.copy(pushMessages = it))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SwitchRow(Icons.Rounded.Fullscreen, "নামাজের সময় পূর্ণ-স্ক্রিন রিমাইন্ডার", "প্রতি ওয়াক্ত শুরু হলে পুরো স্ক্রিনজুড়ে মনে করিয়ে দেবে", settings.waqt) {
                MePrayerReminders.update(context, settings.copy(waqt = it))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SwitchRow(Icons.Rounded.GppMaybe, "নিষিদ্ধ সময়ের রিমাইন্ডার", "সূর্যোদয়, দ্বিপ্রহর ও সূর্যাস্তের নিষিদ্ধ সময় শুরু হলে", settings.forbidden) {
                MePrayerReminders.update(context, settings.copy(forbidden = it))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SwitchRow(Icons.Rounded.Event, "বিশেষ দিন ও রোজা", "সেহরি-ইফতার, আইয়ামে বীজ, সোম-বৃহস্পতি, আরাফা, আশুরা, ঈদ, শবে বরাত, কদর", settings.special) {
                MePrayerReminders.update(context, settings.copy(special = it))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SwitchRow(Icons.Rounded.EditNote, "প্রতিদিনের আমলনামা", "রাতে আজকের আমলনামা জমা দেওয়ার কথা মনে করিয়ে দেবে", settings.daily) {
                MePrayerReminders.update(context, settings.copy(daily = it))
            }
        }
        AlertAccess()
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).padding(12.dp),
        ) {
            Icon(Icons.Rounded.Info, null, Modifier.size(16.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text(
                "পুশ চালু থাকলে নোটিশ ও বার্তার খবর ফোনে আসে। ওয়াক্ত, নিষিদ্ধ সময়, সেহরি-ইফতার ও বিশেষ দিনের রিমাইন্ডার আপনার বেছে নেওয়া শহরের সময় অনুযায়ী আসে — ফোন লক থাকলে পুরো স্ক্রিনে দেখায়।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Android may block exact alarms / full-screen alerts; show a fix-it row for whichever is off. */
@Composable
private fun AlertAccess() {
    val context = LocalContext.current
    var exact by remember { mutableStateOf(true) }
    var fullScreen by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        exact = Build.VERSION.SDK_INT < 31 || context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() != false
        fullScreen = Build.VERSION.SDK_INT < 34 || context.getSystemService(android.app.NotificationManager::class.java)?.canUseFullScreenIntent() != false
        onPauseOrDispose { }
    }
    if (exact && fullScreen) return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.errorContainer).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "রিমাইন্ডার ঠিক সময়ে ও পুরো স্ক্রিনে দেখাতে ফোনের একটি অনুমতি দরকার।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        if (!exact) androidx.compose.material3.FilledTonalButton(onClick = {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) { Text("ঠিক সময়ের অ্যালার্মের অনুমতি দিন") }
        if (!fullScreen && Build.VERSION.SDK_INT >= 34) androidx.compose.material3.FilledTonalButton(onClick = {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) { Text("পূর্ণ-স্ক্রিন রিমাইন্ডারের অনুমতি দিন") }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private data class GeoResult(val name: String, val detail: String, val place: PrayerStore.Place)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LocationSheet(current: PrayerStore.Place, onDismiss: () -> Unit, onChoose: (PrayerStore.Place) -> Unit) {
    val context = LocalContext.current
    val client = app().http
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<GeoResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val term = query.trim()
        if (term.length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(350)
        searching = true
        results = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(term, "UTF-8")}&count=8&language=bn&format=json"
                client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    val json = AppJson.parseToJsonElement(r.body.string()) as JsonObject
                    (json["results"] as? JsonArray).orEmpty().mapNotNull { e ->
                        val o = e as? JsonObject ?: return@mapNotNull null
                        val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val lat = o["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                        val lon = o["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                        val country = o["country"]?.jsonPrimitive?.contentOrNull
                        val admin = o["admin1"]?.jsonPrimitive?.contentOrNull
                        val tz = o["timezone"]?.jsonPrimitive?.contentOrNull?.takeIf { runCatching { ZoneId.of(it) }.isSuccess } ?: TimeZone.getDefault().id
                        GeoResult(
                            name,
                            listOfNotNull(admin, country).joinToString(", "),
                            PrayerStore.Place(Math.round(lat * 10000) / 10000.0, Math.round(lon * 10000) / 10000.0, tz, listOfNotNull(name, country).joinToString(", ")),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
        searching = false
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) { toast("অবস্থান পাওয়া যায়নি। অনুমতি দিন বা শহর খুঁজে বেছে নিন।"); return@rememberLauncherForActivityResult }
        locating = true
        scope.launch {
            val found = locate(context)
            locating = false
            if (found != null) onChoose(found) else toast("অবস্থান পাওয়া যায়নি। অনুমতি দিন বা শহর খুঁজে বেছে নিন।")
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).imePadding().navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text("সময়ের অবস্থান", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("নামাজ, সেহরি ও ইফতারের সময় এই জায়গার জন্য হিসাব হবে।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }, enabled = !locating, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                if (locating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Icon(Icons.Rounded.MyLocation, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("আমার বর্তমান অবস্থান ব্যবহার করুন")
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text("বিশ্বের যেকোনো শহর খুঁজুন… (যেমন: Riyadh, London, মক্কা)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (searching) Text("খোঁজা হচ্ছে…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (results.isNotEmpty()) {
                SectionCard {
                    Column {
                        results.forEachIndexed { i, r ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(Modifier.fillMaxWidth().clickable { onChoose(r.place) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Place, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(r.name, fontWeight = FontWeight.SemiBold)
                                if (r.detail.isNotBlank()) Text(", ${r.detail}", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else if (query.trim().length >= 2 && !searching) {
                Text("কোনো শহর পাওয়া যায়নি। ইংরেজি বানানে চেষ্টা করুন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("বাংলাদেশের প্রধান শহর", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BD_CITIES.forEach { city ->
                    val on = Math.abs(current.lat - city.lat) < 0.01 && Math.abs(current.lon - city.lon) < 0.01
                    FilterChip(
                        selected = on,
                        onClick = { onChoose(city) },
                        label = { Text(city.name) },
                        leadingIcon = if (on) ({ Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }) else null,
                    )
                }
            }
            Text(
                "আপনার বেছে নেওয়া অবস্থান শুধু এই ডিভাইসে সংরক্ষিত থাকে; সময় হিসাবের জন্যই ব্যবহৃত হয়। আসরের সময় হানাফী মতে গণনা করা হয়।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val dhaka = BD_CITIES.first()
            if (!(Math.abs(current.lat - dhaka.lat) < 0.01 && Math.abs(current.lon - dhaka.lon) < 0.01)) {
                TextButton(onClick = { onChoose(dhaka) }) { Text("ঢাকায় ফিরে যান") }
            }
        }
    }
}

/** Current coarse location and its place name (same approach as the home screen). */
@SuppressLint("MissingPermission")
private suspend fun locate(context: Context): PrayerStore.Place? {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
    val location: Location? = withTimeoutOrNull(15_000) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { cont.resume(it) }
            }
        } else null
    } ?: lm.getLastKnownLocation(provider)
    location ?: return null
    val name = withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.forLanguageTag("bn")).getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()?.let { it.subAdminArea ?: it.locality ?: it.adminArea }
        }.getOrNull()
    } ?: "আমার অবস্থান"
    return PrayerStore.Place(Math.round(location.latitude * 1000) / 1000.0, Math.round(location.longitude * 1000) / 1000.0, TimeZone.getDefault().id, name)
}
