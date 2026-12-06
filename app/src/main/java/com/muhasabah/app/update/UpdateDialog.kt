package com.muhasabah.app.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** Checks for a newer APK once in a while (on app start) and offers it. */
@Composable
fun UpdateCheck() {
    val context = LocalContext.current
    val http = app().http
    var release by remember { mutableStateOf<AppUpdater.Release?>(null) }
    LaunchedEffect(Unit) {
        release = runCatching { AppUpdater.check(context, http) }.getOrNull()
    }
    release?.let { r -> UpdateDialog(r, onDismiss = { if (!r.required) { AppUpdater.skip(context, r); release = null } }) }
}

/** "নতুন আপডেট" dialog: download with progress, then Android's installer. */
@Composable
fun UpdateDialog(release: AppUpdater.Release, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val http = app().http
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun installNow(f: File) {
        if (AppUpdater.canInstall(context)) AppUpdater.install(context, f)
        else {
            error = "ফোনের সেটিংসে \"এই উৎস থেকে অনুমতি দিন\" চালু করে ফিরে এসে আবার \"ইনস্টল করুন\" চাপুন।"
            AppUpdater.openInstallPermission(context)
        }
    }

    AlertDialog(
        onDismissRequest = { if (progress == null && !release.required) onDismiss() },
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
        title = { Text("নতুন আপডেট এসেছে") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "সংস্করণ ${release.versionName.ifBlank { release.versionCode.toString() }} (এখন আছে ${AppUpdater.currentName})",
                    style = MaterialTheme.typography.bodyMedium,
                )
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
            if (!release.required && progress == null) TextButton(onClick = onDismiss) { Text("পরে") }
        },
    )
}
