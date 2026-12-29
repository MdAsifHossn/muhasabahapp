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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muhasabah.app.MainActivity
import com.muhasabah.app.ui.theme.MuhasabahTheme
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
    // Each kind has its own mood: forbidden red, waqt the theme colours, special violet, daily green.
    val (main, second) = when (kind) {
        PrayerAlarms.Kind.FORBIDDEN -> p.danger to p.orange
        PrayerAlarms.Kind.WAQT -> p.glowA to p.glowB
        PrayerAlarms.Kind.SPECIAL -> p.violet to p.female
        PrayerAlarms.Kind.DAILY -> p.success to p.info
    }
    val deep = lerp(main, Color.Black, 0.86f)
    val mid = lerp(main, Color.Black, 0.62f)
    val ink = Color.White

    val motion = rememberInfiniteTransition(label = "alert")
    val drift by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    val turn by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(40000, easing = LinearEasing)), label = "turn")
    val ring by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "ring")
    val float by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "float")
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(mid, deep, Color.Black)))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val a = Offset(w * (0.15f + 0.7f * drift), h * 0.18f)
            drawCircle(Brush.radialGradient(listOf(main.copy(alpha = 0.55f), Color.Transparent), a, w * 0.8f), w * 0.8f, a)
            val b = Offset(w * (0.85f - 0.6f * drift), h * 0.86f)
            drawCircle(Brush.radialGradient(listOf(second.copy(alpha = 0.40f), Color.Transparent), b, w * 0.75f), w * 0.75f, b)
            // Big turning eight-point star behind the icon.
            val c = Offset(w / 2f, h * 0.42f)
            val r = w * 0.48f
            val start = Math.toRadians(turn.toDouble())
            for (k in 0..1) {
                val path = Path()
                for (i in 0..3) {
                    val ang = (start + PI / 4 * k + PI / 2 * i).toFloat()
                    val pt = Offset(c.x + r * cos(ang), c.y + r * sin(ang))
                    if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                path.close()
                drawPath(path, Color.White.copy(alpha = 0.07f), style = Stroke(width = 2.dp.toPx()))
            }
            // Rising specks of light.
            for (i in 0 until 18) {
                val x = w * ((i * 0.6180339f) % 1f)
                val y = h * (1f - ((float + i * 0.137f) % 1f))
                val rr = (1.5f + (i % 4)).dp.toPx()
                drawCircle(if (i % 2 == 0) main else second, rr, Offset(x, y), alpha = 0.25f + 0.35f * ((i % 3) / 2f))
            }
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp)
                .graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 40.dp.toPx() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                label,
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(main.copy(alpha = 0.28f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(time, color = ink, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(26.dp))
            Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    for (i in 0..2) {
                        val k = (ring + i / 3f) % 1f
                        drawCircle(main, radius = size.minDimension * (0.28f + 0.22f * k), alpha = 0.5f * (1f - k), style = Stroke(width = 3.dp.toPx()))
                    }
                }
                Box(
                    Modifier.size(104.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(lerp(main, Color.White, 0.25f), main, lerp(main, second, 0.6f))))
                        .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(54.dp))
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(title, color = ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(message, color = ink.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(44.dp))
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = lerp(main, Color.Black, 0.45f)),
            ) { Text("ঠিক আছে", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ink),
            ) { Text("অ্যাপে দেখুন") }
        }
    }
}
