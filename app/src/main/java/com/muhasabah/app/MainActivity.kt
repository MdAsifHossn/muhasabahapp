package com.muhasabah.app

import androidx.compose.foundation.layout.fillMaxSize
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.muhasabah.app.data.SITE_HOST
import com.muhasabah.app.push.PushSetup
import com.muhasabah.app.ui.AppRoot
import com.muhasabah.app.ui.theme.MuhasabahTheme

class MainActivity : ComponentActivity() {

    companion object {
        /** Intent extra (also an FCM data key): site path or URL to open, e.g. "/dashboard". */
        const val EXTRA_URL = "url"
    }

    /** A website page to open, from a notification tap or an https link; consumed by [AppRoot]. */
    private val pendingUrl = mutableStateOf<String?>(null)

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Coming back after Android closed the app (or it updated itself): this intent was already opened before.
        // A new tap on a notification arrives through onNewIntent.
        if (savedInstanceState == null) readUrl(intent)
        setContent {
            MuhasabahTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    AppRoot(pendingUrl = pendingUrl.value, onUrlHandled = { done -> if (pendingUrl.value == done) pendingUrl.value = null })
                    com.muhasabah.app.ui.common.ForbiddenGlow()
                    com.muhasabah.app.ui.common.VolumeSparkle()
                }
            }
        }

        // Needed for prayer reminders as well as push messages.
        askNotificationPermission()
        if (PushSetup.isConfigured(this)) PushSetup.start(this)
    }

    /** Volume keys: a little light effect (the volume still changes as usual). */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                android.view.KeyEvent.KEYCODE_VOLUME_UP -> com.muhasabah.app.ui.common.AppEffects.volume.tryEmit(1)
                android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> com.muhasabah.app.ui.common.AppEffects.volume.tryEmit(-1)
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readUrl(intent)
    }

    private fun readUrl(intent: Intent?) {
        intent ?: return
        val fromExtra = intent.getStringExtra(EXTRA_URL)
        val fromLink = intent.data?.takeIf { it.host == SITE_HOST }?.toString()
        val target = fromExtra ?: fromLink ?: return
        intent.removeExtra(EXTRA_URL)
        intent.data = null
        pendingUrl.value = target
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
