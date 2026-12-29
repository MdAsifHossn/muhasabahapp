package com.muhasabah.app.ui.home

import android.Manifest
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.ui.text.style.TextOverflow
import com.muhasabah.app.data.site.DashboardHome
import com.muhasabah.app.data.site.parseDashboardHome
import com.muhasabah.app.ui.common.AppCard
import com.muhasabah.app.ui.common.HeroButton
import com.muhasabah.app.ui.common.HeroCard
import com.muhasabah.app.ui.common.HeroGlass
import com.muhasabah.app.ui.common.IconBadge
import com.muhasabah.app.ui.common.QuickTile
import com.muhasabah.app.ui.common.SectionTitle
import com.muhasabah.app.ui.common.TileGrid
import com.muhasabah.app.ui.common.bounceClick
import com.muhasabah.app.ui.common.softShadow
import com.muhasabah.app.ui.theme.heroBrush
import com.muhasabah.app.ui.theme.palette
import com.muhasabah.app.ui.theme.tuned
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.async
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
    val navigator = com.muhasabah.app.ui.common.nav()

    var place by remember { mutableStateOf(store.place) }
    var timing by remember { mutableStateOf(store.lastTiming) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var locating by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    // Login + today's amalnama status for the hero (quiet: failures just hide the status).
    var user by remember { mutableStateOf(application.auth.cachedUser) }
    var today by remember { mutableStateOf<DashboardHome?>(null) }
    LaunchedEffect(Unit) {
        // Saved copy first (instant), then the fresh one.
        if (application.auth.cachedUser != null && today == null) {
            today = runCatching { kotlinx.coroutines.withContext(com.muhasabah.app.data.site.CacheOnly) { parseDashboardHome(application.site.page("/dashboard")) } }.getOrNull()
        }
        // Session check and the dashboard load run side by side (the page needs no answer from the check).
        val fresh = async { if (application.auth.cachedUser != null) runCatching { parseDashboardHome(application.site.page("/dashboard")) }.getOrNull() else null }
        val checked = runCatching { application.auth.session() }
        // Offline (check failed): keep the last known user. A real "no session" logs out.
        val u = if (checked.isSuccess) checked.getOrNull() else application.auth.cachedUser
        if (checked.isSuccess) application.auth.cachedUser = u
        user = u
        if (u == null) { fresh.cancel(); today = null }
        if (u != null) {
            (fresh.await() ?: runCatching { parseDashboardHome(application.site.page("/dashboard")) }.getOrNull())?.let { today = it }
            // Warm the pages people open next (amalnama, khata, members).
            application.site.prefetch("/dashboard/amalnama", com.muhasabah.app.data.site.amalGridPath("7", null), com.muhasabah.app.ui.dashboard.MEMBERS_PATH)
            today?.let { com.muhasabah.app.data.AppRole.set(context, ustadh = u.role == "USTADH" || it.isStaff, admin = it.isAmalAdmin) }
        }
    }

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

    val nowMinutes = now.hour * 60 + now.minute
    val p = palette
    val links = listOf(
        QuickLink("কুরআন", Icons.AutoMirrored.Rounded.MenuBook, MaterialTheme.colorScheme.primary) { onTab("quran") },
        QuickLink("হাদীস", Icons.Rounded.AutoStories, p.info.tuned()) { onTab("hadith") },
        QuickLink("দোয়া", Icons.Rounded.PanTool, p.violet.tuned()) { onTab("dua") },
        QuickLink("৯৯ নাম", Icons.Rounded.Favorite, p.female.tuned()) { onOpen("names") },
        QuickLink("ক্যালেন্ডার", Icons.Rounded.CalendarMonth, p.orange.tuned()) { openWeb("/calendar") },
        QuickLink("সালাতের দোয়া", Icons.Rounded.Mosque, p.success.tuned()) { openWeb("/prayer/duas") },
        QuickLink("কিতাবখানা", Icons.Rounded.LocalLibrary, p.warning.tuned()) { openWeb("/library") },
        QuickLink("মাহরাম", Icons.Rounded.People, p.neutral.tuned()) { openWeb("/mahram") },
        QuickLink("কুরআন অডিও", Icons.Rounded.Headphones, p.info.tuned()) { openWeb("/dashboard/offline") },
        QuickLink("বুকমার্ক", Icons.Rounded.Bookmarks, p.female.tuned()) { openWeb("/dashboard/hadith/bookmarks") },
        QuickLink("লিডারবোর্ড", Icons.Rounded.EmojiEvents, p.gold) { if (user != null) openWeb("/dashboard/leaderboard") else onTab("account") },
        QuickLink("রিমাইন্ডার", Icons.Rounded.NotificationsActive, p.orange.tuned()) { openWeb("/dashboard/prayer") },
    )
    var menuOpen by remember { mutableStateOf(false) }
    user?.let { u ->
        if (menuOpen) com.muhasabah.app.ui.common.AccountMenuSheet(
            u,
            staff = u.role == "USTADH" || today?.isStaff == true,
            admin = today?.isAmalAdmin == true,
            onDismiss = { menuOpen = false },
            onOpen = { path -> menuOpen = false; if (path == "/dashboard") onTab("account") else openWeb(path) },
            onLogout = {
                menuOpen = false
                scope.launch { application.auth.signOut(); application.auth.cachedUser = null; com.muhasabah.app.data.AppRole.clear(context); user = null; today = null }
            },
        )
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8 } }
    Column(Modifier.fillMaxSize()) {
    // Fixed app bar: stays on top while the page scrolls under it.
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Header(user?.name, loggedIn = user != null, onBell = { navigator.open("notifications") }, onProfile = { if (user != null) menuOpen = true else onTab("account") }, onMessages = { navigator.open("social/messages") })
        androidx.compose.material3.HorizontalDivider(color = if (scrolled) MaterialTheme.colorScheme.outlineVariant else androidx.compose.ui.graphics.Color.Transparent)
    }
    LazyColumn(
        state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (com.muhasabah.app.update.AppUpdater.available != null) item { com.muhasabah.app.update.UpdateBanner() }
        item {
            HomeHero(
                today = now.toLocalDate(),
                timing = timing,
                nowMinutes = nowMinutes,
                loggedIn = user != null,
                status = today,
                onFill = { openWeb("/dashboard/amalnama") },
                onKhata = { openWeb("/dashboard/amalnama/grid") },
                onLogin = { onTab("account") },
            )
        }
        item { SectionTitle("পড়ুন ও আমল করুন") }
        item {
            TileGrid(links, columns = 4) { link, m -> QuickTile(link.label, link.icon, link.tint, m, link.onClick) }
        }
        item { SectionTitle("নামাজের সময়") }
        item {
            PrayerCard(
                timing = timing,
                place = place,
                nowMinutes = nowMinutes,
                loading = loading || locating,
                error = error,
                onLocate = { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                onRetry = { reload++ },
            )
        }
    }
    }
}

@Composable
private fun Header(name: String?, loggedIn: Boolean, onBell: () -> Unit, onProfile: () -> Unit, onMessages: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(46.dp).softShadow(RoundedCornerShape(10.dp), 6.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("আমলনামা", style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize))
            Text(
                name?.trim()?.ifBlank { null } ?: "হিসাব দিনের আগে নিজের হিসাব নিন",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (loggedIn) {
            com.muhasabah.app.ui.common.MessagesButton(onMessages)
            Spacer(Modifier.width(8.dp))
            com.muhasabah.app.ui.common.BellButton(onBell)
        }
        Spacer(Modifier.width(8.dp))
        RoundAction(if (loggedIn) Icons.Rounded.Person else Icons.AutoMirrored.Rounded.Login, if (loggedIn) "প্রোফাইল" else "লগইন", onProfile)
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    AppCard(Modifier.size(44.dp), onClick = onClick, shape = CircleShape, padding = 0.dp, elevation = 4.dp) {
        Icon(icon, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(22.dp))
    }
}

@Composable
private fun HomeHero(
    today: LocalDate,
    timing: PrayerTiming?,
    nowMinutes: Int,
    loggedIn: Boolean,
    status: DashboardHome?,
    onFill: () -> Unit,
    onKhata: () -> Unit,
    onLogin: () -> Unit,
) {
    val p = palette
    HeroCard {
        Text(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            color = p.onHero.copy(alpha = 0.92f),
            style = com.muhasabah.app.ui.theme.ArabicStyle.copy(fontSize = 25.sp, lineHeight = 34.sp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(top = 0.dp),
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${bn(today.dayOfMonth)} ${GREG_MONTHS[today.monthValue - 1]}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(WEEKDAYS[today.dayOfWeek.value - 1] + " · " + bn(today.year), color = p.onHeroMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Text(hijriText(today), color = p.heroAccent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            if (timing != null) {
                val (_, next) = currentAndNext(timing.minutes, nowMinutes)
                val until = ((next.start - nowMinutes) + 1440) % 1440
                HeroGlass(shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.End) {
                        Text("পরবর্তী ওয়াক্ত", color = p.onHeroMuted, style = MaterialTheme.typography.labelSmall)
                        Text("${next.label} ${formatMinutes(next.start)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${durationText(until)} পর", color = p.heroAccent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        HeroGlass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val streak = status?.let { com.muhasabah.app.ui.common.takbirStreakOf(it.streakLines) }
                if (loggedIn && streak != null) {
                    // The app's headline: how many days in a row with takbir-e-ula in all five waqt.
                    com.muhasabah.app.ui.common.StreakHeroBlock(streak, Modifier.fillMaxWidth()) {
                        com.muhasabah.app.ui.common.TodayStatusPill(status.todaySubmitted, status.todayStarted)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.muhasabah.app.ui.common.FlameBadge(40.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (!loggedIn) "তাকবীরে উলা — টানা কত দিন?" else status?.todayTitle ?: "আজকের আমলনামা",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (!loggedIn) "লগইন করে প্রতিদিনের হিসাব রাখুন" else "প্রতিদিনের আমল পূরণ করুন",
                                color = p.onHeroMuted,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (loggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroButton(if (status?.todaySubmitted == true) "আমলনামা দেখুন" else "আমলনামা পূরণ", Icons.Rounded.EditNote, Modifier.weight(1f), onClick = onFill)
                        HeroButton("খাতা", Icons.Rounded.GridView, Modifier.weight(0.7f), primary = false, onClick = onKhata)
                    }
                } else {
                    HeroButton("লগইন / নিবন্ধন", Icons.AutoMirrored.Rounded.Login, Modifier.fillMaxWidth(), onClick = onLogin)
                }
            }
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
    val p = palette
    AppCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Schedule, MaterialTheme.colorScheme.primary, size = 36.dp, iconSize = 19.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(timing?.district?.takeIf { it.isNotBlank() } ?: place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("আজকের ওয়াক্ত", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
                Row(
                    Modifier.clip(CircleShape).bounceClick(onClick = onLocate).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("অবস্থান", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            if (error != null) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (timing == null) {
                if (!loading) {
                    Text(
                        "আবার চেষ্টা করুন",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(CircleShape).bounceClick(onClick = onRetry).padding(8.dp),
                    )
                }
                return@Column
            }
            val m = timing.minutes
            val (current, _) = currentAndNext(m, nowMinutes)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                waqts(m).forEach { w ->
                    val active = current?.key == w.key
                    val shape = RoundedCornerShape(12.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .then(if (active) Modifier.softShadow(shape, 8.dp) else Modifier)
                            .clip(shape)
                            .background(if (active) heroBrush else Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainerHigh)))
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val color = if (active) p.onHero else MaterialTheme.colorScheme.onSurface
                        Text(w.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (active) p.onHeroMuted else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        Text(formatMinutes(w.start), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color, maxLines = 1, softWrap = false)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniTime("সেহরি শেষ", formatMinutes(m.sahariEnd, true), Icons.Rounded.DarkMode, Modifier.weight(1f))
                MiniTime("সূর্যোদয়", formatMinutes(m.sunrise, true), Icons.Rounded.WbTwilight, Modifier.weight(1f))
                MiniTime("ইফতার", formatMinutes(m.iftar, true), Icons.Rounded.Restaurant, Modifier.weight(1f))
            }
            ForbiddenTimes(m, nowMinutes)
        }
    }
}

@Composable
private fun MiniTime(label: String, value: String, icon: ImageVector, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.gold, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            // Auto-shrinks so "৫:১১ পিএম" fits narrow phones instead of being cut.
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize))
        }
    }
}

/** Approximate forbidden prayer times, as on the website (src/lib/forbidden-times.ts). */
@Composable
private fun ForbiddenTimes(m: PrayerMinutes, now: Int) {
    val windows = listOf(
        Triple("সূর্যোদয়", m.sunrise, m.sunrise + 15),
        Triple("যাওয়াল", m.dhuhr - 8, m.dhuhr),
        Triple("সূর্যাস্ত", m.maghrib - 15, m.maghrib),
    )
    val active = windows.firstOrNull { now >= it.second && now < it.third }
    val warn = palette.danger
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(warn.copy(alpha = 0.09f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = warn, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (active != null) "এখন নিষিদ্ধ সময়: ${active.first}" else "নামাজের নিষিদ্ধ সময় (আনুমানিক)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = warn,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            windows.forEach { (label, start, end) ->
                val on = active?.first == label
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) warn.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text("${formatMinutes(start)}–${formatMinutes(end)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private data class QuickLink(val label: String, val icon: ImageVector, val tint: Color, val onClick: () -> Unit)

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
