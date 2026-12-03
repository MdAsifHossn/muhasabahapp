package com.muhasabah.app.ui.me

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.muhasabah.app.ui.common.SiteLink

/** Website paths shown by this feature's native screens. */
val meLinks: List<SiteLink> = listOf(
    SiteLink("/dashboard/profile") { _, _ -> "me/profile" },
    SiteLink("/dashboard/settings") { _, _ -> "me/settings" },
    SiteLink("/dashboard/books") { _, _ -> "me/books" },
    SiteLink("/dashboard/hadith/bookmarks") { _, _ -> "me/bookmarks" },
    SiteLink("/dashboard/prayer") { _, _ -> "me/prayer" },
    SiteLink("/dashboard/offline") { _, _ -> "me/offline" },
)

/** Native routes of this feature. */
fun NavGraphBuilder.meGraph() {
    composable("me/profile") { MeProfileScreen() }
    composable("me/settings") { MeSettingsScreen() }
    composable("me/books") { MeBooksScreen() }
    composable("me/bookmarks") { MeBookmarksScreen() }
    composable("me/prayer") { MePrayerScreen() }
    composable("me/offline") { MeOfflineQuranScreen() }
    composable("me/offline/{n}") { MeOfflineReaderScreen(it.arguments?.getString("n")?.toIntOrNull() ?: 1) }
}
