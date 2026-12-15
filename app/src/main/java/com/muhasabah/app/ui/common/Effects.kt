package com.muhasabah.app.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.muhasabah.app.ui.theme.palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** App-wide one-shot visual effects, fired from outside Compose (e.g. MainActivity key events). */
object AppEffects {
    /** +1 = volume up, -1 = volume down. */
    val volume = MutableSharedFlow<Int>(extraBufferCapacity = 8)
}

private class Burst(val startNanos: Long, val up: Boolean, val seed: Int)

private const val BURST_NANOS = 900_000_000L

/**
 * Volume key pressed while the app is open: soft rings of light ripple in from the right edge (where the
 * volume keys are) with a few sparkles. Purely visual — the volume still changes and touches pass through.
 */
@Composable
fun VolumeSparkle(modifier: Modifier = Modifier) {
    val p = palette
    val bursts = remember { mutableStateListOf<Burst>() }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var seed = 0
        AppEffects.volume.collect { dir ->
            val t = withFrameNanos { it }
            bursts.add(Burst(t, dir > 0, seed++))
            if (bursts.size > 6) bursts.removeAt(0)
        }
    }
    LaunchedEffect(bursts.size) {
        while (bursts.isNotEmpty()) {
            now = withFrameNanos { it }
            bursts.removeAll { now - it.startNanos > BURST_NANOS }
        }
    }
    if (bursts.isEmpty()) return
    val a = p.glowA
    val b = p.glowB
    Canvas(modifier.fillMaxSize()) {
        bursts.forEach { burst ->
            val t = ((now - burst.startNanos).toFloat() / BURST_NANOS).coerceIn(0f, 1f)
            drawBurst(t, burst, a, b)
            // Keys sit on the right on most phones, on the left on some (realme): light both edges.
            withTransform({ scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f)) }) { drawBurst(t, burst, b, a) }
        }
    }
}

private fun DrawScope.drawBurst(t: Float, burst: Burst, a: Color, b: Color) {
    val ease = 1f - (1f - t) * (1f - t)
    val fade = 1f - t
    val center = Offset(size.width + 6.dp.toPx(), size.height * if (burst.up) 0.24f else 0.31f)
    // Edge glow.
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, a.copy(alpha = 0.35f * fade)), startX = size.width - 60.dp.toPx(), endX = size.width),
        topLeft = Offset(size.width - 60.dp.toPx(), center.y - 140.dp.toPx()),
        size = Size(60.dp.toPx(), 280.dp.toPx()),
    )
    // Three rings.
    for (i in 0..2) {
        val k = (ease - i * 0.12f).coerceIn(0f, 1f)
        if (k <= 0f) continue
        val radius = 30.dp.toPx() + k * 170.dp.toPx()
        drawCircle(
            Brush.sweepGradient(listOf(a, b, a), center),
            radius = radius,
            center = center,
            alpha = (0.55f - i * 0.14f) * fade,
            style = Stroke(width = (6 - i * 1.5f).dp.toPx()),
        )
    }
    // Sparkles flying inward.
    for (i in 0 until 7) {
        val ang = PI * (0.62 + 0.76 * i / 6.0) + (burst.seed % 3) * 0.05
        val dist = (40 + 150 * ease + 18 * ((i * 37 + burst.seed * 11) % 5)).dp.toPx()
        val pt = Offset(center.x + (dist * cos(ang)).toFloat(), center.y + (dist * sin(ang)).toFloat())
        sparkle(pt, (5 + (i % 3) * 2).dp.toPx() * (1f - 0.4f * t), if (i % 2 == 0) a else b, fade)
        if (burst.up) sparkle(Offset(pt.x, pt.y - 10.dp.toPx() * ease), 2.dp.toPx(), Color.White, fade * 0.8f)
    }
}

/** Four-point star. */
private fun DrawScope.sparkle(c: Offset, r: Float, color: Color, alpha: Float) {
    val path = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(path, color, alpha = alpha.coerceIn(0f, 1f))
}

/** Forbidden prayer windows (as the reminders: src/lib/forbidden-times.ts), in minutes of the day. */
private fun forbiddenNow(): Boolean {
    val m = runCatching { com.muhasabah.app.ui.common.forbiddenMinutes() }.getOrNull() ?: return false
    val now = LocalTime.now().let { it.hour * 60 + it.minute }
    return m.any { (from, to) -> now in from until to }
}

@Volatile
private var timingProvider: (() -> com.muhasabah.app.data.PrayerMinutes?)? = null

internal fun forbiddenMinutes(): List<Pair<Int, Int>>? {
    val m = timingProvider?.invoke() ?: return null
    return listOf(m.sunrise to m.ishraq, m.dhuhr - 8 to m.dhuhr, m.maghrib - 15 to m.maghrib)
}

/**
 * While it is a forbidden time for salah, the screen edges glow a soft, breathing red — a constant
 * reminder whatever page is open. Uses the last prayer timing the app saved (works offline).
 */
@Composable
fun ForbiddenGlow(modifier: Modifier = Modifier) {
    val store = app().prayerStore
    timingProvider = { store.lastTiming?.minutes }
    var active by remember { mutableStateOf(forbiddenNow()) }
    LaunchedEffect(Unit) {
        while (true) {
            active = forbiddenNow()
            delay(20_000)
        }
    }
    if (!active) return
    val red = palette.danger
    // Pulses three times when the forbidden time starts (or the screen opens), then stays lit. Pulsing for the
    // whole 15–20 minutes redrew every screen 60 times a second and made scrolling and page changes stutter.
    val pulseAnim = remember { androidx.compose.animation.core.Animatable(0.45f) }
    LaunchedEffect(Unit) {
        repeat(3) {
            pulseAnim.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            pulseAnim.animateTo(0.45f, tween(800, easing = FastOutSlowInEasing))
        }
        pulseAnim.animateTo(0.85f, tween(800, easing = FastOutSlowInEasing))
    }
    val pulse by pulseAnim.asState()
    Canvas(modifier.fillMaxSize()) {
        val w = 22.dp.toPx() + 10.dp.toPx() * pulse
        val c = red.copy(alpha = 0.55f * pulse)
        drawRect(Brush.verticalGradient(listOf(c, Color.Transparent), startY = 0f, endY = w), size = Size(size.width, w))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, c), startY = size.height - w, endY = size.height), topLeft = Offset(0f, size.height - w), size = Size(size.width, w))
        drawRect(Brush.horizontalGradient(listOf(c, Color.Transparent), startX = 0f, endX = w), size = Size(w, size.height))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, c), startX = size.width - w, endX = size.width), topLeft = Offset(size.width - w, 0f), size = Size(w, size.height))
    }
}
