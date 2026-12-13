package com.muhasabah.app.ui.dashboard

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.muhasabah.app.ui.common.SiteLink

val dashboardLinks: List<SiteLink> = listOf(
    SiteLink("/dashboard/amalnama") { _, uri ->
        // Staff editing a member's day lives in the staff screens.
        if (uri.getQueryParameter("member") != null) null
        else uri.getQueryParameter("date")?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }?.let { "amalnama/$it" }
            ?: ("amalnama/" + (if (uri.getQueryParameter("day") == "yesterday") "yesterday" else "today"))
    },
)

fun NavGraphBuilder.dashboardGraph() {
    composable("amalnama/{day}") { AmalnamaScreen(it.arguments?.getString("day") ?: "today") }
}
