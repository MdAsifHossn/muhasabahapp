package com.muhasabah.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import kotlin.math.min

/**
 * [style] for a label in a tight place (tab, bottom bar, button beside another button): it still grows with the
 * phone's text size, but only up to [max] times, so the label is not cut on a narrow phone.
 */
@Composable
fun fitText(style: TextStyle, max: Float = 1.15f): TextStyle {
    val scale = LocalDensity.current.fontScale
    val k = min(scale, max) / scale
    return if (k >= 1f) style else style.copy(fontSize = style.fontSize * k, lineHeight = style.lineHeight * k)
}
