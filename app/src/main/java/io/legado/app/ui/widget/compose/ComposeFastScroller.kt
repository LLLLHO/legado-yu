package io.legado.app.ui.widget.compose

import android.content.Context
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.toThemeTextColorOrNull
import my.nanihadesuka.compose.InternalLazyColumnScrollbar
import my.nanihadesuka.compose.InternalLazyVerticalGridScrollbar
import my.nanihadesuka.compose.ScrollbarLayoutSide
import my.nanihadesuka.compose.ScrollbarSelectionActionable
import my.nanihadesuka.compose.ScrollbarSelectionMode
import my.nanihadesuka.compose.ScrollbarSettings

@Composable
fun ComposeLazyListFastScroller(
    state: LazyListState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minThumbHeight: Dp = 44.dp,
    touchTargetWidth: Dp = AppConfig.fastScrollerTouchTargetDp.dp,
    dragHotZoneWidth: Dp = touchTargetWidth
) {
    val totalItems = state.layoutInfo.totalItemsCount
    val visibleItems = state.layoutInfo.visibleItemsInfo.size
    if (!enabled || totalItems <= visibleItems || visibleItems <= 0 || totalItems <= 0) return
    val settings = rememberLegadoScrollbarSettings(
        minThumbHeight = minThumbHeight,
        viewportMainAxisPx = state.layoutInfo.viewportSize.height
    )
    InternalLazyColumnScrollbar(
        state = state,
        modifier = modifier
            .fillMaxHeight()
            .width(maxOf(touchTargetWidth, dragHotZoneWidth)),
        settings = settings
    )
}

@Composable
fun ComposeLazyGridFastScroller(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minThumbHeight: Dp = 44.dp,
    touchTargetWidth: Dp = AppConfig.fastScrollerTouchTargetDp.dp,
    dragHotZoneWidth: Dp = touchTargetWidth
) {
    val totalItems = state.layoutInfo.totalItemsCount
    val visibleItems = state.layoutInfo.visibleItemsInfo.size
    if (!enabled || totalItems <= visibleItems || visibleItems <= 0 || totalItems <= 0) return
    val settings = rememberLegadoScrollbarSettings(
        minThumbHeight = minThumbHeight,
        viewportMainAxisPx = state.layoutInfo.viewportSize.height
    )
    InternalLazyVerticalGridScrollbar(
        state = state,
        modifier = modifier
            .fillMaxHeight()
            .width(maxOf(touchTargetWidth, dragHotZoneWidth)),
        settings = settings
    )
}

/** 书源管理等管理页快速滚动条滑块的 ARGB 颜色（日/夜与自定义字体色同源）。 */
fun legadoScrollbarThumbColor(context: Context): Int {
    val base = AppConfig.uiFontColor.toThemeTextColorOrNull() ?: context.secondaryTextColor
    return androidx.compose.ui.graphics.Color(base).copy(alpha = 0.54f).toArgb()
}

@Composable
private fun rememberLegadoScrollbarSettings(
    minThumbHeight: Dp,
    viewportMainAxisPx: Int
): ScrollbarSettings {
    val context = LocalContext.current
    val thumbColor = androidx.compose.ui.graphics.Color(legadoScrollbarThumbColor(context))
    val minThumbPx = with(LocalDensity.current) { minThumbHeight.toPx() }
    val minThumbFraction = if (viewportMainAxisPx > 0) {
        (minThumbPx / viewportMainAxisPx).coerceIn(0.045f, 0.12f)
    } else {
        0.07f
    }
    val maxThumbFraction = maxOf(minThumbFraction, 0.18f)
    return ScrollbarSettings(
        enabled = true,
        side = ScrollbarLayoutSide.End,
        alwaysShowScrollbar = false,
        scrollbarPadding = 4.dp,
        thumbThickness = 6.dp,
        thumbShape = CircleShape,
        thumbMinLength = minThumbFraction,
        thumbMaxLength = maxThumbFraction,
        thumbUnselectedColor = thumbColor,
        thumbSelectedColor = thumbColor.copy(alpha = 0.82f),
        selectionMode = ScrollbarSelectionMode.Thumb,
        selectionActionable = ScrollbarSelectionActionable.WhenVisible,
        hideDelayMillis = 900,
        hideDisplacement = 10.dp,
        durationAnimationMillis = 160
    )
}
