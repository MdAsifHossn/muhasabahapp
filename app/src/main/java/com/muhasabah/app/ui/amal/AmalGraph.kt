package com.muhasabah.app.ui.amal

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.muhasabah.app.data.site.AMAL_GRID_RANGES
import com.muhasabah.app.data.site.amalDaysAgo
import com.muhasabah.app.ui.common.SiteLink
import com.muhasabah.app.ui.common.nav

private val MEMBER_ID = Regex("^[a-fA-F\\d]{24}$")

internal fun amalGridRoute(days: String?, member: String? = null): String {
    val d = days?.takeIf { k -> AMAL_GRID_RANGES.any { it.first == k } || k == "month" } ?: "7"
    return "amal/grid?days=$d" + (member?.let { "&member=$it" } ?: "")
}

internal fun amalDayRoute(key: String, member: String?): String = "amal/day/$key" + (member?.let { "?member=$it" } ?: "")

/**
 * Opens a day: the member's own today / yesterday go to the native daily amalnama (editable),
 * their days 2–7 days back to the same form for that date,
 * any older day (or another member's day) to the read-only day detail.
 */
@Composable
internal fun rememberAmalDayOpener(member: String?): (String) -> Unit {
    val nav = nav()
    return { key ->
        when (if (member == null) amalDaysAgo(key) else null) {
            0L -> nav.openSite("/dashboard/amalnama")
            1L -> nav.openSite("/dashboard/amalnama?day=yesterday")
            // Own days up to 7 days back stay editable (the website's MEMBER_EDIT_DAYS); older ones are read-only.
            in 2L..7L -> nav.openSite("/dashboard/amalnama?date=$key")
            else -> nav.open(amalDayRoute(key, member))
        }
    }
}

/** Website paths shown by this feature's native screens. */
val amalLinks: List<SiteLink> = listOf(
    SiteLink("/dashboard/amalnama/history") { _, _ -> "amal/history" },
    SiteLink("/dashboard/amalnama/grid") { _, uri ->
        amalGridRoute(uri.getQueryParameter("days"), uri.getQueryParameter("member")?.takeIf { it.matches(MEMBER_ID) })
    },
    // Old list page → grid (same mapping as the website's redirect).
    SiteLink("/dashboard/amalnama/list") { _, uri ->
        val range = uri.getQueryParameter("range")
        amalGridRoute(if (range == "30" || range == "40" || range == "all") range else "7", uri.getQueryParameter("member")?.takeIf { it.matches(MEMBER_ID) })
    },
    SiteLink("/dashboard/progress") { _, _ -> "amal/progress" },
    // ৪০ দিনের মেয়াদ is gone; the website redirects /dashboard/cycles to progress.
    SiteLink("/dashboard/cycles") { _, _ -> "amal/progress" },
    SiteLink("/dashboard/leaderboard") { _, uri -> "amal/leaderboard?tab=" + (if (uri.getQueryParameter("tab") == "streak") "streak" else "overall") },
)

/** Native routes of this feature. */
fun NavGraphBuilder.amalGraph() {
    composable("amal/history") { AmalHistoryScreen() }
    composable(
        "amal/grid?days={days}&member={member}",
        listOf(
            navArgument("days") { type = NavType.StringType; defaultValue = "7" },
            navArgument("member") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { AmalGridScreen(it.arguments?.getString("days") ?: "7", it.arguments?.getString("member")) }
    composable(
        "amal/day/{key}?member={member}",
        listOf(navArgument("member") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { AmalDayScreen(it.arguments?.getString("key").orEmpty(), it.arguments?.getString("member")) }
    composable("amal/progress") { AmalProgressScreen() }
    composable(
        "amal/leaderboard?tab={tab}",
        listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "overall" }),
    ) { AmalLeaderboardScreen(it.arguments?.getString("tab") == "streak") }
}
