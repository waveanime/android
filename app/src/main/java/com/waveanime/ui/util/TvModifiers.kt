package com.waveanime.ui.util

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/**
 * Provided once at the app root in [com.waveanime.MainActivity] so every composable
 * can query TV mode without repeated [UiModeManager] / [PackageManager] lookups.
 */
val LocalIsTv = staticCompositionLocalOf { false }

fun detectIsTv(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTvUi = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    return isTvUi || hasLeanback
}

@Composable
fun rememberIsTv(): Boolean = LocalIsTv.current

/**
 * Adds an MD3 Expressive spring-animated TV focus scale + outline ring WITHOUT creating
 * an extra focus target. Short-circuits on mobile touch devices to avoid extra allocations.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun Modifier.tvFocusOutline(
    shape: Shape = RoundedCornerShape(16.dp),
    focusedScale: Float = 1.05f,
    focusedBorderWidth: Dp = 2.5.dp,
    focusedBorderColor: Color? = null,
): Modifier = composed {
    if (!LocalIsTv.current) return@composed this

    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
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

fun Modifier.tvClickable(
    shape: Shape = RoundedCornerShape(16.dp),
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

/**
 * Combines single-stop TV focus highlight, shape clipping, click, long-press,
 * and Android TV remote Menu button handling for context menus.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tvCombinedClickable(
    shape: Shape = RoundedCornerShape(16.dp),
    focusedScale: Float = 1.04f,
    focusedBorderWidth: Dp = 2.5.dp,
    focusedBorderColor: Color? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = this
    .tvFocusOutline(
        shape = shape,
        focusedScale = focusedScale,
        focusedBorderWidth = focusedBorderWidth,
        focusedBorderColor = focusedBorderColor
    )
    .onPreviewKeyEvent { keyEvent ->
        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
            keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MENU
        ) {
            onLongClick()
            true
        } else {
            false
        }
    }
    .clip(shape)
    .combinedClickable(
        onClick = onClick,
        onLongClick = onLongClick
    )

/**
 * Ensures Android TV D-Pad navigation scrolls the parent [LazyListState] all the way back
 * to index 0 (revealing non-focusable headers/banners) whenever the first focusable block regains focus.
 */
fun Modifier.tvScrollToTopOnFocus(listState: LazyListState): Modifier = composed {
    if (!LocalIsTv.current) return@composed this
    val scope = rememberCoroutineScope()
    this.onFocusChanged { focus ->
        if (focus.hasFocus && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            scope.launch { listState.animateScrollToItem(0) }
        }
    }
}

/**
 * Grid variant of [tvScrollToTopOnFocus] for screens hosting a [LazyGridState] below top filters.
 */
fun Modifier.tvScrollToTopOnFocus(gridState: LazyGridState): Modifier = composed {
    if (!LocalIsTv.current) return@composed this
    val scope = rememberCoroutineScope()
    this.onFocusChanged { focus ->
        if (focus.hasFocus && (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0)) {
            scope.launch { gridState.animateScrollToItem(0) }
        }
    }
}
