package com.muhasabah.app.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.TaskAlt
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.muhasabah.app.data.SITE
import com.muhasabah.app.ui.account.AccountScreen
import com.muhasabah.app.ui.amal.amalGraph
import com.muhasabah.app.ui.amal.amalLinks
import com.muhasabah.app.ui.common.AppBottomBar
import com.muhasabah.app.ui.common.BarItem
import com.muhasabah.app.ui.common.LocalNavigator
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import com.muhasabah.app.ui.common.LocalOpenWeb
import com.muhasabah.app.ui.common.Navigator
import com.muhasabah.app.ui.common.SiteLink
import com.muhasabah.app.ui.common.routeFor
import com.muhasabah.app.ui.dashboard.dashboardGraph
import com.muhasabah.app.ui.dashboard.dashboardLinks
import com.muhasabah.app.ui.dua.DuaBooksScreen
import com.muhasabah.app.ui.dua.DuaChapterScreen
import com.muhasabah.app.ui.dua.DuaChaptersScreen
import com.muhasabah.app.ui.hadith.HadithBooksScreen
import com.muhasabah.app.ui.hadith.HadithReaderScreen
import com.muhasabah.app.ui.hadith.HadithSectionsScreen
import com.muhasabah.app.ui.home.HomeScreen
import com.muhasabah.app.ui.me.meGraph
import com.muhasabah.app.ui.me.meLinks
import com.muhasabah.app.ui.names.NamesScreen
import com.muhasabah.app.ui.pages.pagesGraph
import com.muhasabah.app.ui.pages.pagesLinks
import com.muhasabah.app.ui.quran.SurahListScreen
import com.muhasabah.app.ui.quran.quranGraph
import com.muhasabah.app.ui.quran.quranLinks
import com.muhasabah.app.ui.quran.SurahReaderScreen
import com.muhasabah.app.ui.social.socialGraph
import com.muhasabah.app.ui.social.socialLinks
import com.muhasabah.app.ui.staff.staffGraph
import com.muhasabah.app.ui.staff.staffLinks
import kotlinx.coroutines.flow.first

private val memberTabs = listOf(
    BarItem("home", "হোম", Icons.Outlined.Home, Icons.Rounded.Home),
    BarItem("quran", "কুরআন", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Rounded.MenuBook),
    BarItem("hadith", "হাদীস", Icons.Outlined.AutoStories, Icons.Rounded.AutoStories),
    BarItem("dua", "দোয়া", Icons.Outlined.PanTool, Icons.Rounded.PanTool),
    BarItem("account", "আমলনামা", Icons.Outlined.TaskAlt, Icons.Rounded.TaskAlt),
)

/** দোয়া (reachable from home) makes room for everyone's amalnama: the panel for Ustadhji / admin, the read-only list for members. */
private val reviewerTabs = memberTabs.map {
    if (it.route == "dua") BarItem("members", "সদস্যরা", Icons.Outlined.Groups, Icons.Rounded.Groups) else it
}
private val everyoneTabs = memberTabs.map {
    if (it.route == "dua") BarItem("allmembers", "সদস্যরা", Icons.Outlined.Groups, Icons.Rounded.Groups) else it
}

/** Website paths for the core screens defined in this file. */
private val coreLinks = listOf(
    SiteLink("/") { _, _ -> "tab:home" },
    SiteLink("/quran") { _, uri -> uri.getQueryParameter("surah")?.toIntOrNull()?.let { "surah/$it" } ?: "tab:quran" },
    SiteLink("/dua") { _, _ -> "tab:dua" },
    SiteLink("/dua/([\\w-]+)") { m, _ -> "dua/chapter/${m.groupValues[1]}" },
    SiteLink("/(?:dashboard/)?names-of-allah") { _, _ -> "names" },
    SiteLink("/dashboard/hadith") { _, _ -> "tab:hadith" },
    SiteLink("/dashboard/hadith/(?!bookmarks)([\\w-]+)") { m, _ -> "hadith/${m.groupValues[1]}" },
    SiteLink("/dashboard/hadith/([\\w-]+)/(\\d+)") { m, _ -> "hadith/${m.groupValues[1]}/${m.groupValues[2]}" },
    SiteLink("/dashboard/members") { _, _ -> if (com.muhasabah.app.data.AppRole.reviewer) "tab:members" else "tab:allmembers" },
    SiteLink("/dashboard") { _, _ -> "tab:account" },
    SiteLink("/login") { _, _ -> "tab:account" },
)

/** Every website path the app can show natively, feature rules first. */
private val siteLinks: List<SiteLink> by lazy {
    dashboardLinks + amalLinks + socialLinks + meLinks + pagesLinks + staffLinks + quranLinks + coreLinks
}

/** Saved with each page: the exact route it was opened with. */
private const val OPENED = "opened_route"
private const val TAB_SLIDE_MS = 320
private const val PAGE_MS = 300

@Composable
fun AppRoot(pendingUrl: String?, onUrlHandled: (String) -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tabs = if (com.muhasabah.app.data.AppRole.reviewer) reviewerTabs else everyoneTabs
    val showBar = tabs.any { it.route == route }
    val context = LocalContext.current

    val navigator = remember(nav) {
        object : Navigator {
            override fun open(route: String) {
                if (route.startsWith("tab:")) return tab(route.removePrefix("tab:"))
                try {
                    // Tapping the same page twice must not stack it, but the same screen for another member / day / kitab is a
                    // new page: with launchSingleTop it kept showing the old one (e.g. a notification for member B over A).
                    val top = nav.currentBackStackEntry
                    val same = top?.destination?.route == route || top?.savedStateHandle?.get<String>(OPENED) == route
                    nav.navigate(route) { launchSingleTop = same }
                    nav.currentBackStackEntry?.savedStateHandle?.set(OPENED, route)
                } catch (e: IllegalArgumentException) {
                    Toast.makeText(context, com.muhasabah.app.ui.common.Lang.t("এই পাতাটি অ্যাপে পাওয়া যায়নি"), Toast.LENGTH_SHORT).show()
                }
            }
            override fun back() { if (!nav.popBackStack()) nav.showTab("home") }
            override fun tab(route: String) = nav.showTab(route)
            override fun openSite(target: String) {
                val native = siteLinks.routeFor(target)
                when {
                    native != null -> open(native)
                    target.startsWith("http") && Uri.parse(target).host != com.muhasabah.app.data.SITE_HOST ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                    else -> Toast.makeText(context, com.muhasabah.app.ui.common.Lang.t("এই পাতাটি অ্যাপে পাওয়া যায়নি"), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(pendingUrl) {
        if (pendingUrl != null) {
            // On a cold start the NavHost is not set up yet; wait for its first screen.
            androidx.compose.runtime.snapshotFlow { nav.currentBackStackEntry }.first { it != null }
            navigator.openSite(pendingUrl)
            onUrlHandled(pendingUrl)
        }
    }

    CompositionLocalProvider(LocalNavigator provides navigator, LocalOpenWeb provides navigator::openSite) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBar,
                    enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
                ) {
                    AppBottomBar(tabs, route) { nav.switchTab(it) }
                }
            },
        ) { padding ->
            com.muhasabah.app.update.UpdateCheck()
            // consumeWindowInsets: the bottom bar already sits above the system navigation bar, so screens'
            // own Scaffolds / navigationBarsPadding must not add that inset a second time (the empty strip above the bar).
            // On a tab's first page a sideways swipe moves to the next / previous tab (like most apps):
            // finger to the left → next tab (হোম → কুরআন → হাদীস → সদস্যরা → আমলনামা), to the right → back.
            // Rows that scroll sideways themselves (chips, cards) keep their swipe.
            // The page follows the finger; let go past a third of the way (or with a quick flick) and the next tab
            // slides in from that side, otherwise it springs back. No neighbour at the ends: a small rubber-band pull.
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val drag = remember { androidx.compose.animation.core.Animatable(0f) }
            val swipe = if (showBar) Modifier.pointerInput(route, tabs) {
                val width = size.width.toFloat().coerceAtLeast(1f)
                val i = tabs.indexOfFirst { it.route == route }
                val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                var raw = 0f
                fun shown(x: Float): Float {
                    val edge = (x > 0 && i <= 0) || (x < 0 && i >= tabs.lastIndex)
                    return if (edge) x * 0.18f else x * 0.55f
                }
                detectHorizontalDragGestures(
                    onDragStart = { raw = 0f; tracker.resetTracking() },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().x
                        val next = when {
                            (raw < -width / 3 || v < -1400f) && raw < 0 -> i + 1
                            (raw > width / 3 || v > 1400f) && raw > 0 -> i - 1
                            else -> i
                        }
                        if (i >= 0 && next != i && next in tabs.indices) {
                            nav.switchTab(tabs[next].route)
                            scope.launch { drag.animateTo(0f, androidx.compose.animation.core.tween(TAB_SLIDE_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                        } else {
                            scope.launch { drag.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f)) }
                        }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f) } },
                    onHorizontalDrag = { change, dx ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        raw += dx
                        scope.launch { drag.snapTo(shown(raw)) }
                    },
                )
            } else Modifier
            val tabIndex: (androidx.navigation.NavBackStackEntry) -> Int = { e -> tabs.indexOfFirst { it.route == e.destination.route } }
            Box(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).then(swipe)
                    .graphicsLayer { translationX = drag.value },
            ) {
                NavHost(
                    nav,
                    startDestination = "home",
                    // Tab to tab: the whole page slides in from the side of the tab you go to.
                    enterTransition = {
                        val from = tabIndex(initialState); val to = tabIndex(targetState)
                        if (from >= 0 && to >= 0) slideInHorizontally(tween(TAB_SLIDE_MS, easing = FastOutSlowInEasing)) { if (to > from) it else -it }
                        // Opening a page: it slides in over the old one, which moves back a little. Slides only, no fades:
                        // fading a whole page makes the phone draw it twice every frame, which is what made pages stutter.
                        else slideInHorizontally(tween(PAGE_MS, easing = FastOutSlowInEasing)) { it }
                    },
                    exitTransition = {
                        val from = tabIndex(initialState); val to = tabIndex(targetState)
                        if (from >= 0 && to >= 0) slideOutHorizontally(tween(TAB_SLIDE_MS, easing = FastOutSlowInEasing)) { if (to > from) -it / 3 else it / 3 }
                        else slideOutHorizontally(tween(PAGE_MS, easing = FastOutSlowInEasing)) { -it / 4 }
                    },
                    popEnterTransition = { slideInHorizontally(tween(PAGE_MS, easing = FastOutSlowInEasing)) { -it / 4 } },
                    popExitTransition = { slideOutHorizontally(tween(PAGE_MS, easing = FastOutSlowInEasing)) { it } },
                ) {
                    coreGraph(nav)
                    dashboardGraph()
                    amalGraph()
                    socialGraph()
                    meGraph()
                    pagesGraph()
                    staffGraph()
                    quranGraph()
                }
            }
        }
    }
}

private fun NavGraphBuilder.coreGraph(nav: NavHostController) {
    composable("home") {
        HomeScreen(onOpen = { nav.navigate(it) }, onTab = { nav.switchTab(it) })
    }
    composable("quran") { SurahListScreen(onOpen = { nav.navigate("surah/$it") }) }
    composable("surah/{n}", listOf(navArgument("n") { type = NavType.IntType })) {
        SurahReaderScreen(it.arguments!!.getInt("n"), onBack = { nav.popBackStack() }, onOpen = { n -> nav.navigate("surah/$n") { popUpTo("quran") } })
    }
    composable("hadith") { HadithBooksScreen(onOpen = { book -> nav.navigate("hadith/$book") }) }
    composable("hadith/{book}") {
        val book = it.arguments!!.getString("book")!!
        HadithSectionsScreen(book, onBack = { nav.popBackStack() }, onOpen = { s -> nav.navigate("hadith/$book/$s") })
    }
    composable("hadith/{book}/{section}", listOf(navArgument("section") { type = NavType.IntType })) {
        val book = it.arguments!!.getString("book")!!
        val section = it.arguments!!.getInt("section")
        HadithReaderScreen(book, section, onBack = { nav.popBackStack() }, onOpen = { s -> nav.navigate("hadith/$book/$s") { popUpTo("hadith/$book") } })
    }
    composable("members") { com.muhasabah.app.ui.staff.UstadDashboardScreen(asTab = true) }
    composable("allmembers") { com.muhasabah.app.ui.dashboard.MembersScreen() }
    composable("dua") { DuaBooksScreen(onOpen = { id -> nav.navigate("dua/book/$id") }, onOpenChapter = { id -> nav.navigate("dua/chapter/$id") }) }
    composable("dua/book/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
        DuaChaptersScreen(it.arguments!!.getInt("id"), onBack = { nav.popBackStack() }, onOpen = { id -> nav.navigate("dua/chapter/$id") })
    }
    composable("dua/chapter/{id}") {
        DuaChapterScreen(it.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
    }
    composable("names") { NamesScreen(onBack = { nav.popBackStack() }) }
    composable("account") { AccountScreen() }
}

/** Switches to [route]'s tab and shows its first page (for links, so old sub-screens don't come back). */
private fun NavHostController.showTab(route: String) {
    switchTab(route)
    popBackStack(route, inclusive = false)
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Full site URL for a path (used for sharing links). */
fun siteUrl(target: String): String? = when {
    target.startsWith("/") -> SITE + target
    Uri.parse(target).host == com.muhasabah.app.data.SITE_HOST -> target
    else -> null
}
