package com.muhasabah.app.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class BarItem(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/**
 * Edge-to-edge bottom navigation (like native Android apps): flat surface with a hairline on top, the
 * active tab marked by a small tinted indicator behind its icon. Compact — 60 dp plus the system inset.
 */
@Composable
fun AppBottomBar(items: List<BarItem>, selected: String?, onSelect: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(60.dp)) {
            items.forEach { item ->
                BarButton(item, item.route == selected, Modifier.weight(1f)) { onSelect(item.route) }
            }
        }
    }
}

@Composable
private fun BarButton(item: BarItem, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val t by animateFloatAsState(if (active) 1f else 0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium), label = "tab")
    val content by animateColorAsState(if (active) c.primary else c.onSurfaceVariant, label = "tabColor")
    Box(
        modifier
            .fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = ripple(bounded = false, radius = 36.dp)) {
                if (!active) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                // Indicator grows out from the icon when the tab becomes active.
                Box(
                    Modifier
                        .width(56.dp)
                        .height(30.dp)
                        .graphicsLayer { scaleX = 0.5f + 0.5f * t; alpha = t }
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.primaryContainer),
                )
                Icon(if (active) item.selectedIcon else item.icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(3.dp))
            Text(
                item.label,
                color = content,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
