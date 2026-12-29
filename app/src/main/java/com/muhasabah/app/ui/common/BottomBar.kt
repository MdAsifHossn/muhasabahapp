package com.muhasabah.app.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.muhasabah.app.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.muhasabah.app.ui.common.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor

data class BarItem(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val PILL_W = 56.dp
private val PILL_H = 30.dp
private val PILL_TOP = 8.dp

/**
 * Bottom navigation: a raised surface with rounded top corners. One tinted pill slides (and stretches a little
 * while moving) from tab to tab; the chosen icon pops with a small bounce.
 */
@Composable
fun AppBottomBar(items: List<BarItem>, selected: String?, onSelect: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val index = items.indexOfFirst { it.route == selected }
    val pos by animateFloatAsState(
        index.coerceAtLeast(0).toFloat(),
        spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "pill",
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = c.surface,
        shadowElevation = 12.dp,
        tonalElevation = 2.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().height(62.dp)) {
            val slot = maxWidth / items.size
            if (index >= 0) {
                // 0 when resting on a tab, 1 halfway between two tabs.
                val frac = pos - floor(pos)
                val moving = 1f - abs(frac - 0.5f) * 2f
                val width = PILL_W + 22.dp * (if (frac == 0f) 0f else moving)
                Box(
                    Modifier
                        .offset(x = slot * pos + (slot - width) / 2, y = PILL_TOP)
                        .size(width, PILL_H)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(c.primaryContainer, c.primaryContainer.copy(alpha = 0.75f)))),
                )
            }
            Row(Modifier.fillMaxSize()) {
                items.forEach { item ->
                    BarButton(item, item.route == selected, Modifier.weight(1f)) { onSelect(item.route) }
                }
            }
        }
    }
}

@Composable
private fun BarButton(item: BarItem, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val pop by animateFloatAsState(
        if (active) 1.14f else 1f,
        spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMediumLow),
        label = "tabPop",
    )
    val content by animateColorAsState(if (active) c.primary else c.onSurfaceVariant, label = "tabColor")
    Box(
        modifier
            .fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = ripple(bounded = false, radius = 32.dp)) {
                if (!active) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.padding(top = PILL_TOP), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(PILL_W, PILL_H), contentAlignment = Alignment.Center) {
                Icon(
                    if (active) item.selectedIcon else item.icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(22.dp).graphicsLayer { scaleX = pop; scaleY = pop },
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                item.label,
                color = content,
                // Five labels share a narrow bar: very large system text is held back here so no name is cut.
                style = fitText(MaterialTheme.typography.labelSmall, max = 1.1f),
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
