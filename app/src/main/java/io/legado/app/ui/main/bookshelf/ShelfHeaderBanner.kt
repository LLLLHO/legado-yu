package io.legado.app.ui.main.bookshelf

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ShelfHeaderCollectionManager
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.composePanelRadius
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfComposeCover
import io.legado.app.ui.main.bookshelf.compose.BookshelfItemUi
import io.legado.app.ui.widget.image.CoverImageView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 阅读YU：托盘颜色取值 0 表示「跟随主题色」。 */
const val SHELF_TRAY_FOLLOW_THEME = 0

/** 阅读YU：书架顶部「书封 / 书脊」的托盘预设颜色（与「跟随主题色 / 自定义色」一行显示）。 */
val SHELF_TRAY_PRESET_COLORS: List<Int> = listOf(
    0xFFB08D62.toInt(), // 原木金
    0xFFD8B98F.toInt(), // 浅木
    0xFF6E4B32.toInt(), // 胡桃棕
    0xFF2E2E30.toInt(), // 炭黑
    0xFF3B4F73.toInt()  // 藏蓝
)
val DEFAULT_SHELF_TRAY_COLOR: Int = SHELF_TRAY_FOLLOW_THEME
val DEFAULT_TRAY_CUSTOM_COLOR: Int = ShelfHeaderCollectionManager.DEFAULT_TRAY_CUSTOM_COLOR

/** 阅读YU：书架布局弹窗实时预览用的轮播图/托盘状态。 */
object ShelfHeaderDisplayState {
    var previewMaxHeightDp by mutableIntStateOf(0)
    var previewWidthPercent by mutableIntStateOf(0)
    var previewFitRatio: Boolean? by mutableStateOf<Boolean?>(null)
    var previewTrayColor: Int? by mutableStateOf<Int?>(null)
    var previewTopHeightDp by mutableIntStateOf(0)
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

    fun currentFitRatio(): Boolean {
        return previewFitRatio ?: ShelfHeaderCollectionManager.fitRatio()
    }

    fun currentTrayColor(): Int {
        return previewTrayColor ?: AppConfig.shelfTopTrayColor
    }

    fun currentTopHeightDp(): Int {
        return if (previewTopHeightDp > 0) {
            previewTopHeightDp.coerceIn(
                ShelfHeaderCollectionManager.MIN_TOP_HEIGHT_DP,
                ShelfHeaderCollectionManager.MAX_TOP_HEIGHT_DP
            )
        } else {
            ShelfHeaderCollectionManager.topHeightDp()
        }
    }

    fun notifyChanged() {
        revision++
    }
}

/** 书架顶部布局取值：0=无 1=书封 2=书脊 3=轮播图 */
const val SHELF_TOP_LAYOUT_NONE = 0
const val SHELF_TOP_LAYOUT_COVER = 1
const val SHELF_TOP_LAYOUT_SPINE = 2
const val SHELF_TOP_LAYOUT_CAROUSEL = 3

/**
 * 阅读YU：书架顶部布局分发（无 / 书封 / 书脊 / 轮播图）。
 */
@Composable
fun ShelfTopStage(
    books: List<BookshelfItemUi>,
    onBookClick: (BookshelfItemUi) -> Unit,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    horizontalMarginDp: Dp = 0.dp
) {
    val revision = ShelfHeaderDisplayState.revision
    val layout = remember(revision) { AppConfig.shelfTopLayout }
    when (layout) {
        SHELF_TOP_LAYOUT_NONE -> Unit
        SHELF_TOP_LAYOUT_COVER -> ShelfCoverStage(
            books = books,
            onBookClick = onBookClick,
            modifier = modifier,
            fragment = fragment,
            lifecycle = lifecycle,
            horizontalMarginDp = horizontalMarginDp
        )
        SHELF_TOP_LAYOUT_SPINE -> ShelfSpineStage(
            books = books,
            onBookClick = onBookClick,
            modifier = modifier,
            fragment = fragment,
            lifecycle = lifecycle,
            horizontalMarginDp = horizontalMarginDp
        )
        else -> ShelfHeaderBanner(
            modifier = modifier,
            horizontalMarginDp = horizontalMarginDp
        )
    }
}

/**
 * 阅读YU：书架轮播图，作为列表第一项随列表滚动。
 * 宽度按百分比可调（100% 与书架卡片外框同宽）；默认按原图比例显示高度（日夜各自按当前图的真实比例），
 * 也可关闭后用手动高度裁切填满；圆角跟随面板圆角；点击切换本套下一张并带滑动淡入淡出动画。
 */
@Composable
fun ShelfHeaderBanner(
    modifier: Modifier = Modifier,
    horizontalMarginDp: Dp = 0.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val revision = ShelfHeaderDisplayState.revision
    val isNight = AppConfig.isNightTheme
    val path = remember(isNight, revision) {
        ShelfHeaderCollectionManager.currentImage(isNight)
    } ?: return
    val widthPercent = ShelfHeaderDisplayState.currentWidthPercent()
    val maxHeightDp = ShelfHeaderDisplayState.currentMaxHeightDp()
    val fitRatio = ShelfHeaderDisplayState.currentFitRatio()
    // 书架 LazyColumn/Grid 的 contentPadding 已是左右各 8dp；
    // 只有「网格布局 + 卡片自身水平 margin」的页面才再多留出 horizontalMarginDp
    val availableWidthDp = (screenWidthDp - 16.dp - horizontalMarginDp * 2).coerceAtLeast(48.dp)
    val rawWidthDp = availableWidthDp * widthPercent / 100f
    val radius = context.composePanelRadius().coerceAtLeast(12.dp)

    fun sizeFor(targetPath: String): Pair<Dp, Dp> {
        if (!fitRatio) return rawWidthDp to maxHeightDp.dp
        val aspect = ShelfHeaderCollectionManager.imageAspect(targetPath) ?: (9f / 16f)
        var w = rawWidthDp
        var h = w * aspect
        if (h > ShelfHeaderCollectionManager.MAX_FIT_HEIGHT_DP.dp) {
            val scale = ShelfHeaderCollectionManager.MAX_FIT_HEIGHT_DP.dp / h
            w *= scale
            h = ShelfHeaderCollectionManager.MAX_FIT_HEIGHT_DP.dp
        }
        return w to h
    }

    val (curWidth, curHeight) = sizeFor(path)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMarginDp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(curWidth)
                .height(curHeight)
                .clip(RoundedCornerShape(radius))
                .clickable {
                    ShelfHeaderCollectionManager.nextImage(isNight)
                    ShelfHeaderDisplayState.notifyChanged()
                }
        ) {
            AnimatedContent(
                targetState = path,
                transitionSpec = {
                    (slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(280))) togetherWith
                        (slideOutHorizontally(tween(280)) { -it / 3 } + fadeOut(tween(200)))
                },
                label = "shelfCarousel"
            ) { targetPath ->
                val (w, h) = sizeFor(targetPath)
                val targetWidthPx = with(density) { w.toPx() }.roundToInt().coerceAtLeast(1)
                val targetHeightPx = with(density) { h.toPx() }.roundToInt().coerceAtLeast(1)
                val bitmap = rememberCarouselBitmap(targetPath, targetWidthPx, targetHeightPx)
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(w)
                            .height(h)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .width(w)
                            .height(h)
                            .background(Color(0xFF888888).copy(alpha = 0.2f))
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberCarouselBitmap(path: String, targetWidthPx: Int, targetHeightPx: Int): ImageBitmap? {
    return remember(path, targetWidthPx, targetHeightPx) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                maxOf(
                    1,
                    minOf(
                        bounds.outWidth / targetWidthPx,
                        bounds.outHeight / targetHeightPx
                    )
                )
            } else {
                1
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.asImageBitmap()
        }.getOrNull()
    }
}

/** 阅读YU：托盘颜色 —— 0=跟随主题色（取当前主题强调色），否则用存储的 ARGB。 */
@Composable
private fun rememberShelfTrayColor(): Color {
    val context = LocalContext.current
    val palette = rememberThemeUiPalette()
    val stored = ShelfHeaderDisplayState.currentTrayColor()
    return if (stored == SHELF_TRAY_FOLLOW_THEME) {
        remember(palette.signature) { Color(context.accentColor) }
    } else {
        Color(stored)
    }
}

/**
 * 书封：默认展示最近阅读的 5 本书，最中间为最近阅读的一本；左右可拖动，
 * 松手自动吸附到整本封面（不会停在半本）；相邻封面重叠、中间更大更靠前。
 * 封面直接立在立体托盘上，不叠加任何遮罩/投影，透明封面也正常；点击封面打开书籍。
 */
@Composable
private fun ShelfCoverStage(
    books: List<BookshelfItemUi>,
    onBookClick: (BookshelfItemUi) -> Unit,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    horizontalMarginDp: Dp = 0.dp
) {
    ShelfHeaderDisplayState.revision
    val recent = remember(books) {
        books.filterIsInstance<BookshelfBookItemUi>()
            .sortedByDescending { it.display.durChapterTime }
            .take(12)
    }
    if (recent.isEmpty()) return
    // 最近阅读的一本放中间：左侧放第 3、2 本（越靠近中间越新），右侧依次放第 4、5、6… 本
    val ordered = remember(recent) {
        val left = recent.drop(1).take(2).reversed()
        left + recent.first() + recent.drop(1).drop(2)
    }
    val leftCount = remember(recent) { minOf(2, maxOf(0, recent.size - 1)) }
    val count = ordered.size
    val density = LocalDensity.current
    val trayColor = rememberShelfTrayColor()
    val topHeight = ShelfHeaderDisplayState.currentTopHeightDp().dp
    val coverHeight = topHeight
    val coverWidth = topHeight * 0.75f
    var centerIndex by remember(ordered) { mutableIntStateOf(leftCount) }
    var offsetSteps by remember(ordered) { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun settle(target: Int) {
        val clamped = target.coerceIn(0, count - 1)
        settleJob?.cancel()
        if (clamped == centerIndex && offsetSteps == 0f) return
        settleJob = scope.launch {
            animate(
                initialValue = offsetSteps,
                targetValue = (clamped - centerIndex).toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { value, _ ->
                offsetSteps = value
            }
            offsetSteps = 0f
            centerIndex = clamped
        }
    }

    val pos = centerIndex + offsetSteps
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMarginDp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(coverHeight + 4.dp)
        ) {
            val viewportHalfPx = with(density) { maxWidth.toPx() } / 2f
            val coverWidthPx = with(density) { coverWidth.toPx() }
            // 始终最多显示 5 本（中间 + 左右各 2 本）：步进按视口宽度铺满这 5 本，
            // 高度调小时封面变小、间距自动拉大，而不是多显示书
            val insetPx = with(density) { 6.dp.toPx() }
            val fitTwoStepPx = ((viewportHalfPx - insetPx) - coverWidthPx * 0.44f) / 2f
            val stepPx = fitTwoStepPx.coerceAtLeast(1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count, stepPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { settleJob?.cancel() },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (centerIndex + offsetSteps - dragAmount / stepPx)
                                    .coerceIn(0f, (count - 1).toFloat())
                                offsetSteps = next - centerIndex
                            },
                            onDragEnd = {
                                settle((centerIndex + offsetSteps).roundToInt())
                            },
                            onDragCancel = {
                                settle((centerIndex + offsetSteps).roundToInt())
                            }
                        )
                    }
            ) {
                ordered.forEachIndexed { index, item ->
                    val dist = index - pos
                    val absDist = abs(dist)
                    // 只绘制中间及左右各 2 本；拖动时边缘渐隐进出，静止时恒为 5 本完整封面
                    if (absDist <= 2.4f) {
                        val alpha = if (absDist <= 2f) 1f else (1f - (absDist - 2f) / 0.4f).coerceIn(0f, 1f)
                        val scale = 1f - 0.06f * minOf(absDist, 2f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset {
                                    IntOffset(
                                        x = (viewportHalfPx + dist * stepPx - coverWidthPx / 2f).roundToInt(),
                                        y = 0
                                    )
                                }
                                .zIndex(10f - absDist)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    this.alpha = alpha
                                }
                                .width(coverWidth)
                                .height(coverHeight)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onBookClick(item) }
                        ) {
                            // FLAT：无外投影；透明封面直接透出底色，不叠加遮罩/暗角
                            BookshelfComposeCover(
                                item = item,
                                modifier = Modifier.fillMaxSize(),
                                fragment = fragment,
                                lifecycle = lifecycle,
                                fillBounds = true,
                                style = CoverImageView.CoverStyle.FLAT
                            )
                        }
                    }
                }
            }
        }
        ShelfTray(
            color = trayColor,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 阅读YU：按书 key 生成稳定的 0..1 伪随机数，让书脊高低宽窄错落但没有规律。 */
private fun shelfSpineRand(key: String, salt: Int): Float {
    var h = key.hashCode() * 31 + salt * 0x9E3779B9.toInt()
    h = h xor (h ushr 15)
    h *= 0x2C1B3C6D
    h = h xor (h ushr 12)
    h *= 0x297A2D39
    h = h xor (h ushr 15)
    return (h.toLong() and 0xFFFFL).toFloat() / 65535f
}

/**
 * 书脊：封面裁成窄书脊紧密排列（无缝隙、直角不露圆角），高低宽窄按书本身随机错落，
 * 底部落在立体托盘上；左右滑动，点书脊打开书籍。
 */
@Composable
private fun ShelfSpineStage(
    books: List<BookshelfItemUi>,
    onBookClick: (BookshelfItemUi) -> Unit,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    horizontalMarginDp: Dp = 0.dp
) {
    ShelfHeaderDisplayState.revision
    val bookItems = remember(books) {
        books.filterIsInstance<BookshelfBookItemUi>().take(120)
    }
    if (bookItems.isEmpty()) return
    val trayColor = rememberShelfTrayColor()
    val topHeight = ShelfHeaderDisplayState.currentTopHeightDp().dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMarginDp)
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(topHeight),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            itemsIndexed(bookItems, key = { _, item -> item.key }) { _, item ->
                val widthRand = shelfSpineRand(item.key, 1)
                val heightRand = shelfSpineRand(item.key, 2)
                val spineWidth = topHeight * (0.13f + 0.10f * widthRand)
                val spineHeight = topHeight * (0.64f + 0.36f * heightRand)
                Box(
                    modifier = Modifier
                        .width(spineWidth)
                        .height(spineHeight)
                        .clickable { onBookClick(item) }
                ) {
                    BookshelfComposeCover(
                        item = item,
                        modifier = Modifier.fillMaxSize(),
                        fragment = fragment,
                        lifecycle = lifecycle,
                        fillBounds = true,
                        style = CoverImageView.CoverStyle.FLAT,
                        cornerRadiusDp = 0f
                    )
                    // 书脊圆柱体明暗：左缘暗、偏左高光、右缘更暗
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color.Black.copy(alpha = 0.34f),
                                    0.16f to Color.White.copy(alpha = 0.18f),
                                    0.42f to Color.Transparent,
                                    0.72f to Color.Black.copy(alpha = 0.12f),
                                    1f to Color.Black.copy(alpha = 0.40f)
                                )
                            )
                    )
                    // 顶部与底部压暗，接近实体的书脊
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.20f),
                                    0.07f to Color.Transparent,
                                    0.90f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.28f)
                                )
                            )
                    )
                    // 书与书之间紧贴的细缝阴影
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(Color.Black.copy(alpha = 0.32f))
                    )
                }
            }
        }
        ShelfTray(
            color = trayColor,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 立体托盘：顶面高光 → 前立面加深的薄板造型，端头压暗、顶棱镜面高光与下方柔和投影。 */
@Composable
private fun ShelfTray(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.height(15.dp)
    ) {
        val w = size.width
        val h = size.height
        val radius = 3.dp.toPx()
        val bodyTop = 0f
        val bodyBottom = h * 0.62f
        // 下方柔和投影：紧贴底板一层深影 + 向下渐隐的扩散影
        val shadowTop = bodyBottom - 1.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.30f),
                0.42f to Color.Black.copy(alpha = 0.13f),
                1f to Color.Black.copy(alpha = 0f),
                startY = shadowTop,
                endY = h
            ),
            topLeft = Offset(4.dp.toPx(), shadowTop),
            size = Size(w - 8.dp.toPx(), h - shadowTop),
            cornerRadius = CornerRadius(radius * 1.5f)
        )
        // 托盘主体：顶面亮、前立面暗，形成厚度
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to lerp(color, Color.White, 0.60f),
                    0.10f to lerp(color, Color.White, 0.32f),
                    0.26f to lerp(color, Color.White, 0.10f),
                    0.36f to lerp(color, Color.Black, 0.12f),
                    0.60f to lerp(color, Color.Black, 0.22f),
                    1f to lerp(color, Color.Black, 0.50f)
                ),
                startY = bodyTop,
                endY = bodyBottom
            ),
            topLeft = Offset(0f, bodyTop),
            size = Size(w, bodyBottom - bodyTop),
            cornerRadius = CornerRadius(radius)
        )
        // 左右端头压暗，让托盘看起来有厚度与弧面
        drawRoundRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 0.24f),
                0.06f to Color.Transparent,
                0.94f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.30f)
            ),
            topLeft = Offset(0f, bodyTop),
            size = Size(w, bodyBottom - bodyTop),
            cornerRadius = CornerRadius(radius)
        )
        // 顶棱镜面高光（两端渐隐）
        drawLine(
            brush = Brush.horizontalGradient(
                0f to Color.White.copy(alpha = 0f),
                0.08f to Color.White.copy(alpha = 0.65f),
                0.5f to Color.White.copy(alpha = 0.42f),
                0.92f to Color.White.copy(alpha = 0.65f),
                1f to Color.White.copy(alpha = 0f)
            ),
            start = Offset(radius, bodyTop + 0.8.dp.toPx()),
            end = Offset(w - radius, bodyTop + 0.8.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        // 前立面底部暗边
        drawLine(
            color = Color.Black.copy(alpha = 0.30f),
            start = Offset(radius, bodyBottom - 0.5.dp.toPx()),
            end = Offset(w - radius, bodyBottom - 0.5.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
    }
}
