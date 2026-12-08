/**
 * Shared shimmer clock and a modifier that sweeps a highlight for loading placeholders.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

object NevaShimmerClock {
    const val SWEEP_MS = 800L
    const val GAP_MS = 2000L
    const val PERIOD_MS = SWEEP_MS + GAP_MS

    val frameMs = mutableLongStateOf(0L)

    fun progress(): Float {
        val phase = frameMs.longValue % PERIOD_MS
        return if (phase < SWEEP_MS) phase.toFloat() / SWEEP_MS else -1f
    }
}

@Composable
fun NevaShimmerHost() {
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { now -> NevaShimmerClock.frameMs.longValue = now }
        }
    }
}

@Composable
fun Modifier.nevaShimmer(shape: Shape): Modifier {
    val highlight = Color.White.copy(alpha = SHIMMER_HIGHLIGHT_ALPHA)
    val transparent = Color.White.copy(alpha = 0f)
    return this
        .clip(shape)
        .drawWithContent {
            drawContent()
            val progress = NevaShimmerClock.progress()
            if (progress < 0f) return@drawWithContent
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@drawWithContent
            val centerX = -w + (w * 3f) * progress
            val halfBand = w * SHIMMER_BAND_HALF_RATIO
            val brush = Brush.linearGradient(
                colors = listOf(transparent, highlight, transparent),
                start = Offset(centerX - halfBand, 0f),
                end = Offset(centerX + halfBand, h),
            )
            drawRect(brush = brush)
        }
}

private const val SHIMMER_HIGHLIGHT_ALPHA = 0.16f
private const val SHIMMER_BAND_HALF_RATIO = 0.45f
