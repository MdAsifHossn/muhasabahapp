package com.muhasabah.app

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

        readUrl(intent)
        setContent {
            MuhasabahTheme {
                AppRoot(pendingUrl = pendingUrl.value, onUrlHandled = { pendingUrl.value = null })
            }
        }

        // Needed for prayer reminders as well as push messages.
        askNotificationPermission()
        if (PushSetup.isConfigured(this)) PushSetup.start(this)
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
