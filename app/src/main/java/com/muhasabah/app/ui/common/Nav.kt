package com.muhasabah.app.ui.common

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muhasabah.app.data.SITE_HOST

/** Navigation for every screen: native routes, tabs, and website paths mapped to native screens. */
interface Navigator {
    /** Push a native route, e.g. "amalnama/today". */
    fun open(route: String)
    fun back()
    /** Switch to a bottom tab ("home", "quran", "hadith", "dua", "account") at its first page. */
    fun tab(route: String)
    /** Open a website link ("/dashboard/reviews", full URL) as its native screen. */
    fun openSite(target: String)
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }

@Composable
fun nav(): Navigator = LocalNavigator.current

/**
 * A website path → native route rule. Each feature contributes its rules to [SiteLinks.all]
 * (in AppRoot), so links in notifications, notices or the site open the right native screen.
 */
class SiteLink(pattern: String, val route: (MatchResult, Uri) -> String?) {
    val regex = Regex("^$pattern/?$")
}

/** Maps a site URL/path to a native route; null when the app has no screen for it. */
fun List<SiteLink>.routeFor(target: String): String? {
    val uri = if (target.startsWith("/")) Uri.parse("https://$SITE_HOST$target") else Uri.parse(target)
    if (uri.host != null && uri.host != SITE_HOST) return null
    val path = uri.path.orEmpty().ifEmpty { "/" }.let { if (it.length > 1) it.trimEnd('/') else it }
    for (link in this) {
        val m = link.regex.find(path) ?: continue
        link.route(m, uri)?.let { return it }
    }
    return null
}

/** Shown when a page needs login (the website sent us to its login page). */
@Composable
fun LoginNeededView(modifier: Modifier = Modifier) {
    val nav = nav()
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("প্রবেশ করা প্রয়োজন", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "এই অংশ দেখতে আপনার অ্যাকাউন্টে প্রবেশ করুন।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { nav.tab("account") }) { Text("প্রবেশ করুন") }
    }
}

/** Short message at the bottom of the screen (like the website's toasts). */
@Composable
fun rememberToast(): (String) -> Unit {
    val context = LocalContext.current
    return { msg -> Toast.makeText(context, Lang.t(msg), Toast.LENGTH_SHORT).show() }
}
