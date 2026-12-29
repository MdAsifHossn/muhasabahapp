package com.muhasabah.app.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.muhasabah.app.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muhasabah.app.R
import com.muhasabah.app.ui.theme.palette
import kotlin.math.PI
import kotlin.math.sin

/**
 * The app's loading animation: the আমলনামা logo floats and tilts in 3D (like a card turning in the
 * hand), a gold arc orbits around it, and a soft shadow breathes underneath.
 * [size] is the logo's size; [label] (optional) is shown below with animated dots.
 */
@Composable
fun BrandLoader(modifier: Modifier = Modifier, size: Dp = 84.dp, label: String? = "লোড হচ্ছে") {
    val p = palette
    val t = rememberInfiniteTransition(label = "brand-loader")
    // One phase drives tilt + float so they stay in step (0..1 over 2.4 s).
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "phase")
    val orbit by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "orbit")
    val sweep by t.animateFloat(40f, 150f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sweep")
    val dots by t.animateFloat(0f, 3.99f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "dots")

    val a = phase * 2 * PI.toFloat()
    val tiltY = sin(a) * 28f // turn left/right
    val tiltX = sin(a * 2) * 8f // small nod
    val lift = (sin(a * 2) + 1f) / 2f // 0 = down, 1 = up

    val ring = size * 1.55f
    Column(
        modifier.semantics { contentDescription = label ?: "লোড হচ্ছে" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(ring), contentAlignment = Alignment.Center) {
            val primary = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize()) {
                // soft glow
                drawCircle(
                    Brush.radialGradient(listOf(primary.copy(alpha = 0.18f + 0.10f * lift), primary.copy(alpha = 0f))),
                    radius = this.size.minDimension / 2f,
                )
                // faint track + orbiting gold arc
                val stroke = (size.toPx() * 0.055f).coerceAtLeast(3f)
                val inset = stroke / 2f + 2f
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                drawArc(primary.copy(alpha = 0.10f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                drawArc(
                    Brush.sweepGradient(listOf(p.gold.copy(alpha = 0f), p.gold, p.gold)),
                    orbit, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Image(
                painterResource(R.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        rotationY = tiltY
                        rotationX = tiltX
                        translationY = -lift * size.toPx() * 0.08f
                        cameraDistance = 10f * density
                    }
                    .shadow((6 + 10 * lift).dp, RoundedCornerShape(size * 0.24f), clip = false)
                    .clip(RoundedCornerShape(size * 0.24f)),
            )
        }
        // ground shadow: smaller and lighter while the logo is up
        Canvas(Modifier.width(size).height(size * 0.12f)) {
            val w = this.size.width * (0.75f - 0.2f * lift)
            drawOval(
                androidx.compose.ui.graphics.Color.Black,
                topLeft = Offset((this.size.width - w) / 2f, 0f),
                size = Size(w, this.size.height),
                alpha = 0.22f - 0.1f * lift,
            )
        }
        if (label != null) {
            Spacer(Modifier.height(10.dp))
            // Always three dots (so the text never shifts); the ones not yet "typed" are invisible.
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            val shown = dots.toInt()
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append(Lang.t(label))
                    repeat(3) { i ->
                        withStyle(androidx.compose.ui.text.SpanStyle(color = if (i < shown) color else color.copy(alpha = 0f))) { append(".") }
                    }
                },
                style = MaterialTheme.typography.labelLarge,
                color = color,
            )
        }
    }
}

/** Full-screen centred [BrandLoader]. */
@Composable
fun BrandLoadingView(modifier: Modifier = Modifier, label: String? = "লোড হচ্ছে") {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { BrandLoader(label = label) }
}
