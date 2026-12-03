package com.muhasabah.app.ui.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.muhasabah.app.R
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.PrayerMinutes
import com.muhasabah.app.data.PrayerStore
import com.muhasabah.app.data.PrayerTiming
import com.muhasabah.app.ui.common.LocalOpenWeb
import com.muhasabah.app.ui.common.SectionCard
import com.muhasabah.app.ui.common.app
import com.muhasabah.app.ui.common.bn
import com.muhasabah.app.ui.common.formatMinutes
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val HIJRI_MONTHS = listOf("মুহাররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি", "জুমাদাল উলা", "জুমাদাল উখরা", "রজব", "শাবান", "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ")
private val GREG_MONTHS = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
private val WEEKDAYS = listOf("সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার", "রবিবার")

/** Same as the website: Umm al-Qura shifted by one day for Bangladesh (HIJRI_OFFSET_DAYS = -1). */
private fun hijriText(today: LocalDate): String {
    val h = HijrahDate.from(today.minusDays(1))
    return "${bn(h.get(ChronoField.DAY_OF_MONTH))} ${HIJRI_MONTHS[h.get(ChronoField.MONTH_OF_YEAR) - 1]} ${bn(h.get(ChronoField.YEAR))} হিজরি"
}

private data class Waqt(val key: String, val label: String, val start: Int)

private fun waqts(m: PrayerMinutes) = listOf(
    Waqt("fajr", "ফজর", m.fajr),
    Waqt("dhuhr", "যোহর", m.dhuhr),
    Waqt("asr", "আসর", m.asr),
    Waqt("maghrib", "মাগরিব", m.maghrib),
    Waqt("isha", "এশা", m.isha),
)

/** The waqt in progress (null between sunrise and dhuhr) and the next one. */
private fun currentAndNext(m: PrayerMinutes, now: Int): Pair<Waqt?, Waqt> {
    val list = waqts(m)
    val next = list.firstOrNull { it.start > now } ?: list.first()
    val current = when {
        now >= m.isha || now < m.fajr -> list[4]
        now < m.sunrise -> list[0]
        now < m.dhuhr -> null
        now < m.asr -> list[1]
        now < m.maghrib -> list[2]
        else -> list[3]
    }
    return current to next
}

private fun durationText(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${bn(m)} মিনিট"
        m == 0 -> "${bn(h)} ঘণ্টা"
        else -> "${bn(h)} ঘণ্টা ${bn(m)} মিনিট"
    }
}

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onTab: (String) -> Unit) {
    val application = app()
    val store = application.prayerStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openWeb = LocalOpenWeb.current

    var place by remember { mutableStateOf(store.place) }
    var timing by remember { mutableStateOf(store.lastTiming) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var locating by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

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

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            locating = true
            scope.launch {
                val found = locate(context)
                locating = false
                if (found != null) {
                    store.place = found
                    place = found
                } else {
                    error = "অবস্থান পাওয়া যায়নি। লোকেশন চালু আছে কিনা দেখুন।"
                }
            }
        } else {
            error = "লোকেশনের অনুমতি দেওয়া হয়নি — ঢাকার সময় দেখানো হচ্ছে"
        }
    }

    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header() }
        item {
            DateCard(now.toLocalDate())
        }
        item {
            PrayerCard(
                timing = timing,
                place = place,
                nowMinutes = now.hour * 60 + now.minute,
                loading = loading || locating,
                error = error,
                onLocate = { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                onRetry = { reload++ },
            )
        }
        item {
            Text("পড়ুন ও আমল করুন", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
        }
        item {
            val links = listOf(
                QuickLink("আল-কুরআন", Icons.AutoMirrored.Rounded.MenuBook) { onTab("quran") },
                QuickLink("হাদীস", Icons.Rounded.AutoStories) { onTab("hadith") },
                QuickLink("দোয়া ও যিকির", Icons.Rounded.PanTool) { onTab("dua") },
                QuickLink("আল্লাহর ৯৯ নাম", Icons.Rounded.Favorite) { onOpen("names") },
                QuickLink("আমলনামা", Icons.Rounded.TaskAlt) { onTab("account") },
                QuickLink("হিজরি ক্যালেন্ডার", Icons.Rounded.CalendarMonth) { openWeb("/calendar") },
                QuickLink("নামাজের দু'আ", Icons.AutoMirrored.Rounded.MenuBook) { openWeb("/prayer/duas") },
                QuickLink("কিতাবখানা", Icons.Rounded.LocalLibrary) { openWeb("/library") },
                QuickLink("মাহরাম তালিকা", Icons.Rounded.People) { openWeb("/mahram") },
            )
            QuickGrid(links)
        }
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text("মুহাসাবাহ", style = MaterialTheme.typography.titleLarge)
            Text("হিসাব দিনের আগে নিজের হিসাব নিন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DateCard(today: LocalDate) {
    val gradient = Brush.linearGradient(listOf(Color(0xFF0F5257), Color(0xFF1A7F82)))
    Box(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(gradient).padding(20.dp),
    ) {
        Column {
            Text("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Text(
                "${bn(today.dayOfMonth)} ${GREG_MONTHS[today.monthValue - 1]} ${bn(today.year)}",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                "${WEEKDAYS[today.dayOfWeek.value - 1]} · ${hijriText(today)}",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun PrayerCard(
    timing: PrayerTiming?,
    place: PrayerStore.Place,
    nowMinutes: Int,
    loading: Boolean,
    error: String?,
    onLocate: () -> Unit,
    onRetry: () -> Unit,
) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("নামাজের সময়", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                AssistChip(
                    onClick = onLocate,
                    label = { Text(timing?.district?.takeIf { it.isNotBlank() } ?: place.name) },
                    leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = { Icon(Icons.Rounded.MyLocation, contentDescription = "আমার অবস্থান", modifier = Modifier.size(16.dp)) },
                )
            }
            if (error != null) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (timing == null) {
                if (!loading) {
                    AssistChip(onClick = onRetry, label = { Text("আবার চেষ্টা করুন") })
                }
                return@Column
            }
            val m = timing.minutes
            val (current, next) = currentAndNext(m, nowMinutes)
            val until = ((next.start - nowMinutes) + 1440) % 1440
            Text(
                buildString {
                    append("পরবর্তী ওয়াক্ত: ${next.label} — ${durationText(until)} পর")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                waqts(m).forEach { w ->
                    val active = current?.key == w.key
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ) {
                        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(w.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(formatMinutes(w.start), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniTime("সেহরি শেষ", formatMinutes(m.sahariEnd, true), Modifier.weight(1f))
                MiniTime("সূর্যোদয়", formatMinutes(m.sunrise, true), Modifier.weight(1f))
                MiniTime("ইফতার", formatMinutes(m.iftar, true), Modifier.weight(1f))
            }
            ForbiddenTimes(m, nowMinutes)
        }
    }
}

@Composable
private fun MiniTime(label: String, value: String, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Approximate forbidden prayer times, as on the website (src/lib/forbidden-times.ts). */
@Composable
private fun ForbiddenTimes(m: PrayerMinutes, now: Int) {
    val windows = listOf(
        Triple("সূর্যোদয়ের সময়", m.sunrise, m.sunrise + 15),
        Triple("দ্বিপ্রহর (যাওয়াল)", m.dhuhr - 8, m.dhuhr),
        Triple("সূর্যাস্তের সময়", m.maghrib - 15, m.maghrib),
    )
    val active = windows.firstOrNull { now >= it.second && now < it.third }
    val warn = Color(0xFFB4482F)
    Surface(shape = MaterialTheme.shapes.medium, color = warn.copy(alpha = 0.10f)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = warn, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("নামাজের নিষিদ্ধ সময় (আনুমানিক)", style = MaterialTheme.typography.labelLarge, color = warn)
            }
            if (active != null) {
                Text("এখন নিষিদ্ধ সময় চলছে: ${active.first}", style = MaterialTheme.typography.bodySmall, color = warn, fontWeight = FontWeight.SemiBold)
            }
            windows.forEach { (label, start, end) ->
                Row {
                    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("${formatMinutes(start)} – ${formatMinutes(end)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private data class QuickLink(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun QuickGrid(links: List<QuickLink>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        links.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { link ->
                    SectionCard(Modifier.weight(1f), onClick = link.onClick) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(link.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(link.label, style = MaterialTheme.typography.labelLarge, maxLines = 2)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Current coarse location and its place name (Bangla where the geocoder supports it). */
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
        } else {
            null
        }
    } ?: lm.getLastKnownLocation(provider)
    location ?: return null

    val name = withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.forLanguageTag("bn")).getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()?.let { it.subAdminArea ?: it.locality ?: it.adminArea }
        }.getOrNull()
    } ?: "আমার অবস্থান"
    return PrayerStore.Place(location.latitude, location.longitude, TimeZone.getDefault().id, name)
}
