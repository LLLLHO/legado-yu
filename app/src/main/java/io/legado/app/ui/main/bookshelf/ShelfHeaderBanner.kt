package io.legado.app.ui.main.bookshelf

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ShelfHeaderCollectionManager
import io.legado.app.lib.theme.composePanelRadius
import kotlin.math.roundToInt

/** 阅读YU：书架布局弹窗实时预览用的头图状态。 */
object ShelfHeaderDisplayState {
    var previewMaxHeightDp by mutableIntStateOf(0)
    var previewWidthPercent by mutableIntStateOf(0)
    var revision by mutableIntStateOf(0)

    fun currentMaxHeightDp(): Int {
        return if (previewMaxHeightDp > 0) {
            previewMaxHeightDp.coerceIn(
                ShelfHeaderCollectionManager.MIN_MAX_HEIGHT_DP,
                ShelfHeaderCollectionManager.MAX_MAX_HEIGHT_DP
            )
        } else {
            ShelfHeaderCollectionManager.maxHeightDp()
        }
    }

    fun currentWidthPercent(): Int {
        return if (previewWidthPercent > 0) {
            previewWidthPercent.coerceIn(
                ShelfHeaderCollectionManager.MIN_WIDTH_PERCENT,
                ShelfHeaderCollectionManager.MAX_WIDTH_PERCENT
            )
        } else {
            ShelfHeaderCollectionManager.widthPercent()
        }
    }

    fun notifyChanged() {
        revision++
    }
}

/**
 * 阅读YU：书架头图，作为列表第一项随列表滚动。
 * 默认宽度与书架卡片外框同宽（含卡片边框），宽度可按百分比调节；
 * 高度由「书架布局」最大高度滑杆控制；圆角跟随面板圆角并裁在图片本身上，
 * 点击可切换本套头图的下一张。
 */
@Composable
fun ShelfHeaderBanner(horizontalMarginDp: Dp = 0.dp) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val maxHeightDp = ShelfHeaderDisplayState.currentMaxHeightDp().dp
    val widthPercent = ShelfHeaderDisplayState.currentWidthPercent()
    val revision = ShelfHeaderDisplayState.revision
    val isNight = AppConfig.isNightTheme
    val path = remember(isNight, revision) {
        ShelfHeaderCollectionManager.currentImage(isNight)
    } ?: return
    // 书架 LazyColumn/Grid 的 contentPadding 已是左右各 8dp；
    // 只有「网格布局 + 卡片自身水平 margin」的页面才再多留出 horizontalMarginDp
    val availableWidthDp = (screenWidthDp - 16.dp - horizontalMarginDp * 2).coerceAtLeast(48.dp)
    val bannerWidthDp = availableWidthDp * widthPercent / 100f
    val targetWidthPx = with(density) { bannerWidthDp.toPx() }.roundToInt().coerceAtLeast(1)
    val maxHeightPx = with(density) { maxHeightDp.toPx() }.roundToInt().coerceAtLeast(1)
    val radius = context.composePanelRadius().coerceAtLeast(12.dp)
    val bitmap = remember(path, targetWidthPx, maxHeightPx) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                maxOf(
                    1,
                    minOf(
                        bounds.outWidth / targetWidthPx,
                        bounds.outHeight / maxHeightPx
                    )
                )
            } else {
                1
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.asImageBitmap()
        }.getOrNull()
    } ?: return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxHeightDp)
            .padding(horizontal = horizontalMarginDp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(bannerWidthDp)
                .height(maxHeightDp)
                .clip(RoundedCornerShape(radius))
                .clickable {
                    ShelfHeaderCollectionManager.nextImage(isNight)
                    ShelfHeaderDisplayState.notifyChanged()
                }
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
