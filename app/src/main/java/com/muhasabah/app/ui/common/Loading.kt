package com.muhasabah.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.site.LoggedOutException
import kotlin.coroutines.cancellation.CancellationException

/**
 * [retry] reloads showing the spinner; [refresh] reloads quietly, keeping the current content on
 * screen (use after saving something). [refreshing] is true during a quiet reload.
 */
class Loader<T>(val state: Load<T>, val refreshing: Boolean, val retry: () -> Unit, val refresh: () -> Unit) {
    val value: T? get() = (state as? Load.Ready)?.value
}

fun Throwable.toFailed(): Load.Failed = when (this) {
    is LoggedOutException -> Load.Failed(message ?: "", offline = false, loggedOut = true)
    is ApiException -> Load.Failed(message ?: "", offline)
    else -> Load.Failed(message ?: "অজানা সমস্যা", false)
}

/** Runs [block] when [key] changes (or on retry/refresh) and exposes Loading / Ready / Failed. */
@Composable
fun <T> rememberLoader(key: Any?, block: suspend () -> T): Loader<T> {
    var attempt by remember(key) { mutableIntStateOf(0) }
    var quiet by remember(key) { mutableStateOf(false) }
    var state by remember(key) { mutableStateOf<Load<T>>(Load.Loading) }
    LaunchedEffect(key, attempt) {
        if (!quiet || state !is Load.Ready) state = Load.Loading
        val next = try {
            Load.Ready(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is ApiException && e !is LoggedOutException) android.util.Log.e("Muhasabah", "load failed", e)
            e.toFailed()
        }
        // A failed quiet refresh keeps the old content (e.g. offline after saving).
        if (!(quiet && next is Load.Failed && state is Load.Ready && !next.loggedOut)) state = next
        quiet = false
    }
    return Loader(state, quiet, retry = { quiet = false; attempt++ }, refresh = { quiet = true; attempt++ })
}

/** Shows loading / error UI, or [content] with the loaded value. */
@Composable
fun <T> LoadContent(loader: Loader<T>, content: @Composable (T) -> Unit) {
    when (val s = loader.state) {
        is Load.Loading -> LoadingView()
        is Load.Failed -> if (s.loggedOut) LoginNeededView() else ErrorView(s.message, s.offline, loader.retry)
        is Load.Ready -> content(s.value)
    }
}
