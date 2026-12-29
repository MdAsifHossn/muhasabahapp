package com.muhasabah.app.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.muhasabah.app.ui.common.app
import kotlinx.coroutines.launch
import java.io.File

/**
 * On every start (and when the app comes back to the screen) looks for a newer version. When there is one, the
 * app cannot be used until it is updated: a dialog with no "পরে" — many people never found how to update.
 */
@Composable
fun UpdateCheck() {
    val context = LocalContext.current
    val http = app().http
    var release by remember { mutableStateOf<AppUpdater.Release?>(null) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(0) }
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_START) resumed++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumed) {
        if (release != null) return@LaunchedEffect
        val latest = runCatching { AppUpdater.check(context, http, force = true) }.getOrNull() ?: return@LaunchedEffect
        AppUpdater.available = latest
        release = latest
    }
    release?.let { r -> UpdateDialog(r, forced = true, onDismiss = {}) }
}

/** "নতুন আপডেট" dialog: download with progress, then Android's installer. */
@Composable
fun UpdateDialog(release: AppUpdater.Release, forced: Boolean = release.required, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val http = app().http
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun installNow(f: File) {
        // Android 12+ with the permission: installs at once with no extra prompt (the app restarts on the new version).
        if (AutoUpdate.silentPossible(context)) runCatching { AutoUpdate.install(context, f) }.onFailure { AppUpdater.install(context, f) }
        else if (AppUpdater.canInstall(context)) AppUpdater.install(context, f)
        else {
            error = "ফোনের সেটিংসে \"এই উৎস থেকে অনুমতি দিন\" চালু করে ফিরে এসে আবার \"ইনস্টল করুন\" চাপুন।"
            AppUpdater.openInstallPermission(context)
        }
    }

    AlertDialog(
        onDismissRequest = { if (progress == null && !forced) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = !forced, dismissOnClickOutside = !forced),
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
        title = { Text(if (forced) "আপডেট করা দরকার" else "নতুন আপডেট এসেছে") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "সংস্করণ ${release.versionName.ifBlank { release.versionCode.toString() }} (এখন আছে ${AppUpdater.currentName})",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (forced) Text("নতুন সংস্করণ ইনস্টল না করা পর্যন্ত অ্যাপ ব্যবহার করা যাবে না। নিচের বোতামে চাপ দিন — এক মিনিটেই হয়ে যাবে।", style = MaterialTheme.typography.bodyMedium)
                if (release.notes.isNotBlank()) Text(release.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                progress?.let { p ->
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), drawStopIndicator = {})
                    Text(if (file != null) "ডাউনলোড শেষ" else "ডাউনলোড হচ্ছে… ${(p * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                enabled = progress == null || file != null,
                onClick = {
                    error = null
                    file?.let { return@Button installNow(it) }
                    progress = 0f
                    scope.launch {
                        try {
                            val f = AppUpdater.download(context, http, release) { progress = it }
                            progress = 1f
                            file = f
                            installNow(f)
                        } catch (e: Exception) {
                            progress = null
                            error = "ডাউনলোড হয়নি — ইন্টারনেট দেখে আবার চেষ্টা করুন।"
                        }
                    }
                },
            ) { Text(if (file != null) "ইনস্টল করুন" else "আপডেট করুন") }
        },
        dismissButton = {
            if (!forced && progress == null) TextButton(onClick = onDismiss) { Text("পরে") }
        },
    )
}

/** Shown at the top of home (and the amalnama tab) while a newer version is waiting to be installed. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val release = AppUpdater.available ?: return
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        onClick = { open = true },
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = scheme.primaryContainer,
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = scheme.onPrimaryContainer)
            androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("নতুন সংস্করণ ${release.versionName.ifBlank { release.versionCode.toString() }} এসেছে", style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer)
                Text("এখন আছে ${AppUpdater.currentName} — চাপ দিয়ে আপডেট করুন", style = MaterialTheme.typography.labelSmall, color = scheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
            Button(onClick = { open = true }) { Text("আপডেট") }
        }
    }
    if (open) UpdateDialog(release, onDismiss = { open = false })
}
