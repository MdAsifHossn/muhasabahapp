package com.muhasabah.app.ui.quran

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.muhasabah.app.ui.common.SiteLink
import com.muhasabah.app.ui.common.nav

/** Native routes of the Quran reader (besides AppRoot's "quran" and "surah/{n}"). */
object QuranRoutes {
    fun surah(n: Int, ayah: Int = 0) = "quran/surah/$n?ayah=$ayah"
    fun juz(n: Int, surah: Int = 0, ayah: Int = 0) = "quran/juz/$n?s=$surah&ayah=$ayah"
    const val downloads = "quran/downloads"
    /** [kind] "audio" (res = reciter id) or "tafsir" (res = tafsir id). */
    fun downloadSurahs(kind: String, res: String) = "quran/downloads/$kind/$res"
}

/**
 * Website /quran links: `?surah=N[&ayah=A]` and `?juz=N[&s=S&ayah=A]` open the reader; bare /quran
 * returns null so AppRoot's core rule ("tab:quran") handles it. Register before coreLinks.
 */
val quranLinks: List<SiteLink> = listOf(
    // The old "নেট ছাড়া কুরআন" page: the text is bundled now; downloads live here.
    SiteLink("/dashboard/offline") { _, _ -> QuranRoutes.downloads },
    SiteLink("/quran") { _, uri ->
        val surah = uri.getQueryParameter("surah")?.toIntOrNull()?.takeIf { it in 1..114 }
        val juz = uri.getQueryParameter("juz")?.toIntOrNull()?.takeIf { it in 1..30 }
        val ayah = uri.getQueryParameter("ayah")?.toIntOrNull()?.takeIf { it in 1..286 } ?: 0
        when {
            surah != null -> QuranRoutes.surah(surah, ayah)
            juz != null -> QuranRoutes.juz(juz, uri.getQueryParameter("s")?.toIntOrNull()?.takeIf { it in 1..114 } ?: 0, ayah)
            else -> null
        }
    },
)

fun NavGraphBuilder.quranGraph() {
    composable(QuranRoutes.downloads) { QuranDownloadsScreen() }
    composable(
        "quran/downloads/{kind}/{res}",
        listOf(navArgument("kind") { type = NavType.StringType }, navArgument("res") { type = NavType.StringType }),
    ) {
        QuranDownloadSurahsScreen(it.arguments!!.getString("kind").orEmpty(), it.arguments!!.getString("res").orEmpty())
    }
    composable(
        "quran/surah/{n}?ayah={ayah}",
        listOf(navArgument("n") { type = NavType.IntType }, navArgument("ayah") { type = NavType.IntType; defaultValue = 0 }),
    ) {
        val navigator = nav()
        val n = it.arguments!!.getInt("n")
        QuranReaderScreen(mode = "surah", id = n, initialSurah = n, initialAyah = it.arguments!!.getInt("ayah"), onBack = { navigator.back() })
    }
    composable(
        "quran/juz/{n}?s={s}&ayah={ayah}",
        listOf(
            navArgument("n") { type = NavType.IntType },
            navArgument("s") { type = NavType.IntType; defaultValue = 0 },
            navArgument("ayah") { type = NavType.IntType; defaultValue = 0 },
        ),
    ) {
        val navigator = nav()
        val args = it.arguments!!
        QuranReaderScreen(mode = "juz", id = args.getInt("n"), initialSurah = args.getInt("s"), initialAyah = args.getInt("ayah"), onBack = { navigator.back() })
    }
}
