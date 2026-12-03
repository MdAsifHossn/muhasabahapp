package com.muhasabah.app.ui.staff

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.muhasabah.app.ui.common.SiteLink

private val OBJECT_ID = Regex("^[a-fA-F0-9]{24}$")
private val DATE_KEY = Regex("^\\d{4}-\\d{2}-\\d{2}$")

/** Website paths shown by this feature's native screens. */
val staffLinks: List<SiteLink> = listOf(
    SiteLink("/dashboard/ustad") { _, _ -> "staff/ustad" },
    SiteLink("/dashboard/ustad/messages") { _, uri ->
        uri.getQueryParameter("member")?.takeIf { OBJECT_ID.matches(it) }?.let { "staff/chat/$it" } ?: "staff/inbox"
    },
    SiteLink("/dashboard/ustad/messages/([a-fA-F0-9]{24})") { m, _ -> "staff/chat/${m.groupValues[1]}" },
    SiteLink("/dashboard/ustad/reviews") { _, uri ->
        "staff/reviews/" + (uri.getQueryParameter("member")?.takeIf { OBJECT_ID.matches(it) } ?: "-")
    },
    SiteLink("/dashboard/ustad/notices") { _, _ -> "staff/notices" },
    SiteLink("/dashboard/admin") { _, _ -> "staff/admin" },
    SiteLink("/dashboard/admin/members") { _, _ -> "staff/users" },
    // Legacy admin URLs: the website redirects these.
    SiteLink("/dashboard/admin/cycles") { _, _ -> "staff/admin" },
    SiteLink("/dashboard/admin/reviews") { _, _ -> "staff/reviews/-" },
    SiteLink("/dashboard/admin/amal-items") { _, _ -> "staff/amal-items/all" },
    SiteLink("/dashboard/admin/appearance") { _, _ -> "staff/appearance" },
    SiteLink("/dashboard/admin/settings") { _, _ -> "staff/settings" },
    SiteLink("/dashboard/amal-items") { _, _ -> "staff/amal-items/all" },
    SiteLink("/dashboard/amal-items/(men|women)") { m, _ -> "staff/amal-items/${m.groupValues[1]}" },
    // Only staff editing a member's day; the member's own form is the dashboard feature's.
    SiteLink("/dashboard/amalnama") { _, uri ->
        val member = uri.getQueryParameter("member")?.takeIf { OBJECT_ID.matches(it) } ?: return@SiteLink null
        val day = if (uri.getQueryParameter("day") == "yesterday") "yesterday" else "today"
        val date = uri.getQueryParameter("date")?.takeIf { DATE_KEY.matches(it) } ?: "-"
        "staff/amalnama/$member/$day/$date"
    },
)

/** Native routes of this feature. */
fun NavGraphBuilder.staffGraph() {
    composable("staff/ustad") { UstadDashboardScreen() }
    composable("staff/inbox") { StaffInboxScreen() }
    composable("staff/chat/{member}") { StaffChatScreen(it.arguments?.getString("member").orEmpty()) }
    composable("staff/reviews/{member}") { StaffReviewsScreen(it.arguments?.getString("member")?.takeIf { m -> m != "-" }) }
    composable("staff/notices") { StaffNoticesScreen() }
    composable("staff/admin") { StaffAdminScreen() }
    composable("staff/users") { StaffUsersScreen() }
    composable("staff/appearance") { StaffAppearanceScreen() }
    composable("staff/settings") { StaffSettingsScreen() }
    composable("staff/amal-items/{tab}") { StaffAmalItemsScreen(it.arguments?.getString("tab") ?: "all") }
    composable("staff/amalnama/{member}/{day}/{date}") {
        StaffAmalnamaScreen(
            memberId = it.arguments?.getString("member").orEmpty(),
            initialDay = it.arguments?.getString("day") ?: "today",
            initialDate = it.arguments?.getString("date")?.takeIf { d -> d != "-" },
        )
    }
}
