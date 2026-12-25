package com.waveanime.ui.util

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@Composable
fun rememberIsTv(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTvUi = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        isTvUi || hasLeanback
    }
}

/**
 * Adds a TV focus scale + outline ring WITHOUT creating an extra focus target.
 * Place this BEFORE `.clickable(...)` or pass it as the `modifier` of focusable Material3
 * components (Button, IconButton, FilterChip, NavigationRailItem, etc.).
 */
fun Modifier.tvFocusOutline(
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.05f,
    focusedBorderWidth: Dp = 2.5.dp,
    focusedBorderColor: Color? = null,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "tvFocusScale"
    )
    val borderColor = focusedBorderColor ?: MaterialTheme.colorScheme.primary

    this
        .zIndex(if (isFocused) 1f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .onFocusChanged { state ->
            isFocused = state.hasFocus
        }
        .then(
            if (isFocused) {
                Modifier.border(focusedBorderWidth, borderColor, shape)
            } else {
                Modifier
            }
        )
}

/**
 * Convenience modifier for cards/rows that combines proper shape clipping,
 * single-stop TV focus visual feedback, and click handling.
 */
fun Modifier.tvClickable(
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.05f,
    focusedBorderWidth: Dp = 2.5.dp,
    focusedBorderColor: Color? = null,
    onClick: () -> Unit,
): Modifier = this
    .tvFocusOutline(
        shape = shape,
        focusedScale = focusedScale,
        focusedBorderWidth = focusedBorderWidth,
        focusedBorderColor = focusedBorderColor
    )
    .clip(shape)
    .clickable(onClick = onClick)
