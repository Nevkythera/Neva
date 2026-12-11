/**
 * Square-screen adaptations: shape-aware time text and scroll indicator drawn as straight segments.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.wear.compose.foundation.LocalReduceMotion
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.ScrollIndicatorDefaults
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.TimeTextDefaults
import kotlin.math.absoluteValue
import com.nevkythera.neva.ui.components.PressableButton

val LocalSquareShape = compositionLocalOf { false }

@Composable
fun ShapeAwareTimeText() {
    if (LocalSquareShape.current) {
        val timeSource = TimeTextDefaults.rememberTimeSource(TimeTextDefaults.timeFormat())
        val time = timeSource.currentTime()
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                text = time,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .background(
                        color = TimeTextDefaults.backgroundColor(),
                        shape = RoundedCornerShape(50),
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    } else {
        TimeText()
    }
}

@Composable
fun BoxScope.ShapeAwareScrollIndicator(state: ScalingLazyListState) {
    if (LocalSquareShape.current) {
        StraightScrollIndicator(state)
    } else {
        ScrollIndicator(state)
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun BoxScope.StraightScrollIndicator(state: ScalingLazyListState) {
    val colors = ScrollIndicatorDefaults.colors()

    val overscrollEffect = rememberOverscrollEffect()
    val reduceMotion = LocalReduceMotion.current

    fun decimalFirstIndex(info: androidx.wear.compose.foundation.lazy.ScalingLazyListLayoutInfo): Float {
        val items = info.visibleItemsInfo
        if (items.isEmpty()) return 0f
        val first = items.first()
        val isFirst = first.index == 0
        val beforePadding = if (isFirst) info.beforeContentPadding + info.beforeAutoCenteringPadding else 0
        val firstStart = first.offset - first.size / 2f - beforePadding
        val viewportStart = -(info.viewportSize.height / 2f)
        val invisible = ((viewportStart - firstStart) / (first.size + beforePadding).coerceAtLeast(1))
            .coerceAtLeast(0f)
        return first.index.toFloat() + invisible
    }

    fun decimalLastIndex(info: androidx.wear.compose.foundation.lazy.ScalingLazyListLayoutInfo): Float {
        val items = info.visibleItemsInfo
        if (items.isEmpty()) return 0f
        val last = items.last()
        val isLast = last.index == info.totalItemsCount - 1
        val afterPadding = if (isLast) info.afterContentPadding + info.afterAutoCenteringPadding else 0
        val lastEnd = last.offset + last.size / 2f + afterPadding
        val viewportEnd = info.viewportSize.height / 2f
        val fraction = (1f - (lastEnd - viewportEnd) / last.size.coerceAtLeast(1)).coerceAtMost(1f)
        return last.index.toFloat() + fraction
    }

    fun positionFraction(info: androidx.wear.compose.foundation.lazy.ScalingLazyListLayoutInfo): Float {
        if (info.visibleItemsInfo.isEmpty()) return 0f
        val first = decimalFirstIndex(info)
        val distanceFromEnd = info.totalItemsCount - decimalLastIndex(info)
        return if (first + distanceFromEnd == 0f) 0f else (first / (first + distanceFromEnd)).coerceIn(0f, 1f)
    }

    val fractionCache = remember { FractionCache() }
    fun sizeFraction(info: androidx.wear.compose.foundation.lazy.ScalingLazyListLayoutInfo): Float {
        if (info.visibleItemsInfo.isEmpty()) return 0f
        if (fractionCache.previousItemsCount != info.totalItemsCount) {
            fractionCache.previousItemsCount = info.totalItemsCount
            fractionCache.sizeFraction = ((decimalLastIndex(info) - decimalFirstIndex(info)) /
                info.totalItemsCount.toFloat().coerceAtLeast(1f))
                .coerceIn(MIN_SIZE_FRACTION, MAX_SIZE_FRACTION)
        }
        return fractionCache.sizeFraction
    }

    fun applyOverscroll(size: Float): Float {
        val fraction = readOverscrollFraction(overscrollEffect)
        if (fraction == 0f || reduceMotion) return size
        val atEdge = (fraction < 0f && !state.canScrollForward) ||
            (fraction > 0f && !state.canScrollBackward)
        return if (atEdge) {
            (size - OVERSCROLL_SHRINK_FRACTION *
                OVERSCROLL_EASING.transform(fraction.absoluteValue.coerceAtMost(1f)))
                .coerceIn(0f, 1f)
        } else size
    }

    val positionAnim = remember { Animatable(0f) }
    val sizeAnim = remember { Animatable(0f) }
    LaunchedEffect(state) {
        var skipFirst = true
        snapshotFlow {
            val info = state.layoutInfo
            Pair(positionFraction(info), applyOverscroll(sizeFraction(info)))
        }.collectLatest { (pos, size) ->
            if (skipFirst) {
                positionAnim.snapTo(pos)
                sizeAnim.snapTo(size)
                skipFirst = false
            } else {
                launch { positionAnim.animateTo(pos, animationSpec = ScrollIndicatorDefaults.PositionAnimationSpec) }
                launch { sizeAnim.animateTo(size, animationSpec = ScrollIndicatorDefaults.PositionAnimationSpec) }
            }
        }
    }

    val indicatorWidth = if (LocalConfiguration.current.screenWidthDp >= 225) 6.dp else 5.dp
    Canvas(
        modifier = Modifier
            .align(Alignment.Center)
            .height(INDICATOR_HEIGHT + indicatorWidth)
            .width(indicatorWidth),
    ) {
        val indicatorWidthPx = indicatorWidth.toPx()
        val radius = indicatorWidthPx / 2f
        val centerX = size.width / 2f
        val gapPx = indicatorWidthPx + GAP_HEIGHT.toPx()
        val drawableHeight = size.height - indicatorWidthPx

        val indicatorSize = sizeAnim.value.coerceIn(0f, 1f)
        val indicatorStart = positionAnim.value.coerceIn(0f, 1f) * (1f - indicatorSize)

        fun drawSegment(yStart: Float, sweep: Float, color: Color) {
            if (sweep <= 0f) return
            val seg = sweep.coerceAtMost(drawableHeight - yStart)
            if (seg <= gapPx) {
                val fraction = (seg / gapPx).coerceIn(0f, 1f)
                drawCircle(
                    color = color.copy(alpha = color.alpha * fraction),
                    radius = radius * fraction,
                    center = Offset(centerX, yStart + seg / 2f),
                )
            } else {
                drawLine(
                    color = color,
                    start = Offset(centerX, yStart + gapPx / 2f),
                    end = Offset(centerX, yStart + seg - gapPx / 2f),
                    strokeWidth = indicatorWidthPx,
                    cap = StrokeCap.Round,
                )
            }
        }

        val topSweep = drawableHeight * indicatorStart
        val midSweep = drawableHeight * indicatorSize
        val bottomSweep = drawableHeight * (1f - indicatorSize - indicatorStart)
        var y = radius
        drawSegment(y, topSweep, colors.trackColor)
        y += topSweep
        drawSegment(y, midSweep, colors.indicatorColor)
        y += midSweep
        drawSegment(y, bottomSweep, colors.trackColor)
    }
}

private fun readOverscrollFraction(effect: Any?): Float {
    if (effect == null) return 0f
    return try {
        val method = effect.javaClass.getMethod("getOverscrollFraction")
        method.isAccessible = true
        (method.invoke(effect) as? Number)?.toFloat() ?: 0f
    } catch (_: Throwable) {
        0f
    }
}

// Indicator geometry: height=50.dp, gap=3.dp, min/maxSizeFraction=0.3/0.7, overscrollShrink=0.1.
private val INDICATOR_HEIGHT = 50.dp
private val GAP_HEIGHT = 3.dp
private const val MIN_SIZE_FRACTION = 0.3f
private const val MAX_SIZE_FRACTION = 0.7f
private const val OVERSCROLL_SHRINK_FRACTION = 0.1f
private val OVERSCROLL_EASING: Easing = CubicBezierEasing(0f, 0f, 0.3f, 1f)

private class FractionCache {
    var sizeFraction: Float = 0f
    var previousItemsCount: Int = 0
}

@Composable
fun SquareEdgeButton(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalSquareShape.current) {
        PressableButton(onClick = onClick, content = content)
    } else {
        EdgeButton(onClick = onClick, content = content)
    }
}
