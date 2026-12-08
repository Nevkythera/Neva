@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

/**
 * Ring-shaped loading indicator that morphs between shapes while rotating.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.toPath
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import kotlin.math.max
import kotlin.math.sqrt

@Composable
fun MorphingRingIndicator(
    modifier: Modifier = Modifier,
    color: Color,
    diameter: Dp = 48.dp,
    strokeWidth: Dp? = null,
) {
    val effectiveStroke = strokeWidth ?: (diameter * 0.08f)

    val shapes = remember {
        listOf(
            RoundedPolygon.circle(numVertices = 12),
            RoundedPolygon.star(
                numVerticesPerRadius = 4,
                innerRadius = 0.4f,
                rounding = CornerRounding(0.4f),
            ),
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.6f,
                rounding = CornerRounding(0.15f),
            ),
            RoundedPolygon.star(
                numVerticesPerRadius = 5,
                innerRadius = 0.7f,
                rounding = CornerRounding(0.2f),
            ),
        ).map { it.normalized() }
    }
    val morphSequence = remember(shapes) {
        buildList {
            for (i in shapes.indices) {
                add(Morph(shapes[i], shapes[(i + 1) % shapes.size]))
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition()

    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(ROTATION_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
    )

    val morphProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = MORPH_DURATION_MS
                for (i in 0 until MORPH_STEPS) {
                    val stepStart = i * MORPH_STEP_MS
                    val stepEnd = (i + 1) * MORPH_STEP_MS
                    val target = (i + 1) / MORPH_STEPS.toFloat()
                    if (i == 0) 0f at stepStart
                    target at (stepStart + MORPH_DEFORM_MS) using MORPH_EASING
                    target at stepEnd
                }
            },
            repeatMode = RepeatMode.Restart,
        ),
    )

    val headProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = HEAD_TAIL_DURATION_MS
                0f at 0 using MORPH_EASING
                1f at HEAD_TAIL_DURATION_MS
            },
            repeatMode = RepeatMode.Restart,
        ),
    )

    val tailProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = HEAD_TAIL_DURATION_MS
                0f at 0 using MORPH_EASING
                0f at TAIL_DELAY_MS using MORPH_EASING
                1f at HEAD_TAIL_DURATION_MS
            },
            repeatMode = RepeatMode.Restart,
        ),
    )

    Canvas(modifier = modifier.size(diameter)) {
        val scaled = morphProgress * morphSequence.size
        val index = scaled.toInt().coerceIn(0, morphSequence.size - 1)
        val frac = (scaled - index).coerceIn(0f, 1f)
        val path = Path()
        morphSequence[index].toPath(progress = frac, path = path, startAngle = 0)
        processPath(path, size, fill = 0.82f)

        val stroke = Stroke(width = effectiveStroke.toPx(), cap = StrokeCap.Round)

        rotate(BASE_ROTATION + rotation) {
            drawPath(path = path, color = color.copy(alpha = 0.5f), style = stroke)

            val pm = PathMeasure().apply { setPath(path, false) }
            val total = pm.length
            if (total > 0f) {
                val c = size.center
                val tailDist = distanceAtAngle(pm, total, c.x, c.y, tailProgress * 360f - 90f)
                val headDist = distanceAtAngle(pm, total, c.x, c.y, headProgress * 360f - 90f)
                var arc = (headDist - tailDist + total) % total
                var start = tailDist
                val minArc = MIN_ARC_RATIO * total
                if (arc < minArc) {
                    arc = minArc
                    start = (headDist - minArc + total) % total
                }
                val highlightStroke = Stroke(
                    width = effectiveStroke.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(arc, total - arc), -start),
                )
                drawPath(path = path, color = color, style = highlightStroke)
            }
        }
    }
}

private fun distanceAtAngle(
    pm: PathMeasure,
    total: Float,
    cx: Float,
    cy: Float,
    angleDeg: Float,
): Float {
    val rad = Math.toRadians(angleDeg.toDouble())
    val targetCos = Math.cos(rad).toFloat()
    val targetSin = Math.sin(rad).toFloat()
    var bestDist = 0f
    var bestScore = Float.MAX_VALUE
    for (i in 0..360) {
        val d = i / 360f * total
        val pos = pm.getPosition(d)
        val dx = pos.x - cx
        val dy = pos.y - cy
        val len = max(sqrt(dx * dx + dy * dy), 1f)
        val ux = dx / len
        val uy = dy / len
        val score = (ux - targetCos) * (ux - targetCos) + (uy - targetSin) * (uy - targetSin)
        if (score < bestScore) {
            bestScore = score
            bestDist = d
        }
    }
    return bestDist
}

private const val BASE_ROTATION = -90f

private const val ROTATION_DURATION_MS = 2000
private const val MORPH_DURATION_MS = 8000
private const val MORPH_STEPS = 4
private const val MORPH_STEP_MS = 2000
private const val MORPH_DEFORM_MS = 500
private const val HEAD_TAIL_DURATION_MS = 2000
private const val TAIL_DELAY_MS = 500
private const val MIN_ARC_RATIO = 0.15625f
private val MORPH_EASING = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

private fun processPath(path: Path, size: Size, fill: Float) {
    val bounds = path.getBounds()
    val span = max(bounds.width, bounds.height)
    if (span > 0f) {
        val s = (size.minDimension * fill) / span
        val matrix = Matrix()
        matrix.reset()
        matrix.scale(x = s, y = s)
        path.transform(matrix)
    }
    path.translate(size.center - path.getBounds().center)
}
