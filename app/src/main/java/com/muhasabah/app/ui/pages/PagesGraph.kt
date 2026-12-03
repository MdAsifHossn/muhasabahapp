package com.muhasabah.app.ui.pages

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.muhasabah.app.ui.common.SiteLink

private fun enc(s: String) = Uri.encode(s)

/** Website paths shown by this feature's native screens. */
val pagesLinks: List<SiteLink> = listOf(
    SiteLink("/calendar") { _, uri ->
        val year = uri.getQueryParameter("year")?.toIntOrNull() ?: -1
        val view = if (uri.getQueryParameter("view") == "month") "month" else "year"
        val m = uri.getQueryParameter("m")?.toIntOrNull() ?: -1
        "pages/calendar?year=$year&view=$view&m=$m"
    },
    SiteLink("/mahram") { _, _ -> "pages/mahram" },
    SiteLink("/prayer/duas") { _, _ -> "pages/prayer-duas" },
    SiteLink("/library") { _, uri ->
        val q = uri.getQueryParameter("q").orEmpty()
        val sort = if (uri.getQueryParameter("sort") == "name") "name" else "new"
        val view = if (uri.getQueryParameter("view") == "saved") "saved" else "all"
        "pages/library?q=${enc(q)}&sort=$sort&view=$view"
    },
    SiteLink("/library/(\\d+)") { m, _ -> "pages/library/${m.groupValues[1]}" },
)

/** Native routes of this feature. */
fun NavGraphBuilder.pagesGraph() {
    composable(
        "pages/calendar?year={year}&view={view}&m={m}",
        listOf(
            navArgument("year") { type = NavType.IntType; defaultValue = -1 },
            navArgument("view") { type = NavType.StringType; defaultValue = "year" },
            navArgument("m") { type = NavType.IntType; defaultValue = -1 },
        ),
    ) {
        val a = it.arguments
        HijriCalendarScreen(
            initialYear = a?.getInt("year")?.takeIf { y -> y > 0 },
            initialView = a?.getString("view"),
            initialMonth = a?.getInt("m")?.takeIf { m -> m > 0 },
        )
    }
    composable("pages/mahram") { MahramScreen() }
    composable("pages/prayer-duas") { SalatDuasScreen() }
    composable(
        "pages/library?q={q}&sort={sort}&view={view}",
        listOf(
            navArgument("q") { type = NavType.StringType; defaultValue = "" },
            navArgument("sort") { type = NavType.StringType; defaultValue = "new" },
            navArgument("view") { type = NavType.StringType; defaultValue = "all" },
        ),
    ) {
        val a = it.arguments
        LibraryScreen(
            initialQuery = a?.getString("q").orEmpty(),
            initialSortByName = a?.getString("sort") == "name",
            initialSaved = a?.getString("view") == "saved",
        )
    }
    composable("pages/library/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
        LibraryBookScreen(it.arguments!!.getInt("id"))
    }
}
