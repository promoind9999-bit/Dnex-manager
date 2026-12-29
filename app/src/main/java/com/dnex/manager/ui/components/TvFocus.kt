package com.dnex.manager.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.dnex.manager.ui.theme.DnexTheme

/**
 * Adds a sleek glowing focus ring and gentle scale animation for Android TV D-Pad
 * and hardware keyboard navigation while remaining completely lightweight on phones.
 */
fun Modifier.tvFocusable(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    scaleOnFocus: Float = 1.025f
): Modifier = composed {
    if (!enabled) return@composed this
    val ringColor = DnexTheme.extras.focusRing
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleOnFocus else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tv_focus_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .border(
            width = if (isFocused) 2.5.dp else 0.dp,
            color = if (isFocused) ringColor else Color.Transparent,
            shape = shape
        )
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
}
