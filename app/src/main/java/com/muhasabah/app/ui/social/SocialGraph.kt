package com.muhasabah.app.ui.social

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.muhasabah.app.ui.common.SiteLink

private val GROUP_ID = Regex("^[a-fA-F0-9]{24}$")

/** Website paths shown by this feature's native screens. */
val socialLinks: List<SiteLink> = listOf(
    SiteLink("/dashboard/messages") { _, _ -> "social/messages" },
    SiteLink("/dashboard/messages/([a-fA-F0-9]{24})") { m, _ -> "social/chat/${m.groupValues[1]}" },
    SiteLink("/dashboard/groups") { _, uri ->
        val id = uri.getQueryParameter("group")
        if (id != null && GROUP_ID.matches(id)) "social/group/$id" else "social/groups"
    },
    SiteLink("/dashboard/notices") { _, _ -> "social/notices" },
    SiteLink("/dashboard/reviews") { _, _ -> "social/reviews" },
)

/** Native routes of this feature. */
fun NavGraphBuilder.socialGraph() {
    composable("social/messages") { MessagesScreen() }
    composable("social/chat/{user}") { DirectChatScreen(it.arguments?.getString("user").orEmpty()) }
    composable("social/groups") { GroupsScreen() }
    composable("social/group/{id}") { GroupThreadScreen(it.arguments?.getString("id").orEmpty()) }
    composable("social/notices") { NoticesScreen() }
    composable("social/reviews") { ReviewsScreen() }
    composable("notifications") { NotificationsScreen() }
}
