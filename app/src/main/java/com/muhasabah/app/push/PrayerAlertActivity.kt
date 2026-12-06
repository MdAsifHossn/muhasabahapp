package com.muhasabah.app.push

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muhasabah.app.MainActivity
import com.muhasabah.app.ui.theme.MuhasabahTheme
import com.muhasabah.app.ui.theme.heroBrush
import com.muhasabah.app.ui.theme.palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Full-screen reminder (waqt, forbidden time, sehri/iftar, special day). Opened by the notification's
 * full-screen intent, so it also shows over the lock screen and turns the screen on.
 */
class PrayerAlertActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(intent: Intent) {
        val id = intent.getStringExtra("id").orEmpty()
        val kind = runCatching { PrayerAlarms.Kind.valueOf(intent.getStringExtra("kind").orEmpty()) }.getOrDefault(PrayerAlarms.Kind.WAQT)
        val title = intent.getStringExtra("title").orEmpty()
        val message = intent.getStringExtra("message").orEmpty()
        val at = intent.getLongExtra("at", System.currentTimeMillis())
        setContent {
            MuhasabahTheme {
                AlertScreen(kind, title, message, at, onClose = { close(id) }, onOpen = { open(id, kind) })
            }
        }
    }

    private fun close(id: String) {
        PrayerAlarms.dismiss(this, id)
        finish()
    }

    private fun open(id: String, kind: PrayerAlarms.Kind) {
        PrayerAlarms.dismiss(this, id)
        val url = when (kind) {
            PrayerAlarms.Kind.SPECIAL -> "/calendar"
            PrayerAlarms.Kind.DAILY -> "/dashboard/amalnama"
            else -> "/dashboard/prayer"
        }
        val launch = { startActivity(Intent(this, MainActivity::class.java).putExtra("url", url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard != null && keyguard.isKeyguardLocked) {
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { launch(); finish() }
            })
        } else {
            launch()
            finish()
        }
    }

    companion object {
        fun intent(context: Context, id: String, kind: PrayerAlarms.Kind, title: String, message: String, at: Long): Intent =
            Intent(context, PrayerAlertActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra("id", id)
                .putExtra("kind", kind.name)
                .putExtra("title", title)
                .putExtra("message", message)
                .putExtra("at", at)
    }
}

@Composable
private fun AlertScreen(kind: PrayerAlarms.Kind, title: String, message: String, at: Long, onClose: () -> Unit, onOpen: () -> Unit) {
    val p = palette
    val time = runCatching {
        DateTimeFormatter.ofPattern("h:mm").format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
            .map { if (it.isDigit()) '০' + (it - '0') else it }.joinToString("")
    }.getOrDefault("")
    val (icon, label) = when (kind) {
        PrayerAlarms.Kind.WAQT -> Icons.Rounded.Mosque to "নামাজের সময়"
        PrayerAlarms.Kind.FORBIDDEN -> Icons.Rounded.Block to "নিষিদ্ধ সময়"
        PrayerAlarms.Kind.SPECIAL -> Icons.Rounded.NightsStay to "বিশেষ দিন"
        PrayerAlarms.Kind.DAILY -> Icons.Rounded.EditNote to "আমলনামা"
    }
    val accent = if (kind == PrayerAlarms.Kind.FORBIDDEN) p.danger else p.gold
    Box(Modifier.fillMaxSize().background(heroBrush)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, color = p.onHeroMuted, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(time, color = p.onHero, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))
            Box(Modifier.size(96.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(title, color = p.onHero, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(message, color = p.onHeroMuted, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(48.dp))
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.surface),
            ) { Text("ঠিক আছে", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = p.onHero),
            ) { Text("অ্যাপে দেখুন") }
        }
    }
}
