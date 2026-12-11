@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

/**
 * Full-screen image viewer dialog with zoom/pan and long-press preview support.
 */

package com.nevkythera.neva.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.material3.MaterialTheme
import com.nevkythera.neva.api.XiaoQuApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun ImageViewerDialog(
    visible: Boolean,
    imageUrl: String?,
    onDismiss: () -> Unit,
    localImageId: Long? = null,
) {
    if (!visible) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
    ) {
        DialogScaledDensity {
            OpaqueDialogWindow()
            ImageViewerContent(url = imageUrl, localImageId = localImageId)
        }
    }
}

@Composable
private fun ImageViewerContent(url: String?, localImageId: Long?) {
    val bitmap = rememberViewerBitmap(url, localImageId)
    val imageAlpha = remember { Animatable(0f) }
    LaunchedEffect(bitmap) {
        if (bitmap != null) imageAlpha.animateTo(1f, animationSpec = tween(200))
        else imageAlpha.snapTo(0f)
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var zoomJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(url, localImageId) {
        zoomJob?.cancel()
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "帖子图片",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
                    .pointerInput(url, localImageId) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            zoomJob?.cancel()
                            val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                            scale = newScale
                            // Zoomed-in images pan slower: higher drag damping as scale grows.
                            val damping = (1f / newScale).coerceAtLeast(MIN_PAN_DAMPING)
                            val limitX = size.width * (newScale - 1f) / 2f
                            val limitY = size.height * (newScale - 1f) / 2f
                            offsetX = (offsetX + pan.x * damping).coerceIn(-limitX, limitX)
                            offsetY = (offsetY + pan.y * damping).coerceIn(-limitY, limitY)
                        }
                    }
                    .pointerInput(url, localImageId) {
                        detectTapGestures(onDoubleTap = { tap ->
                            zoomJob?.cancel()
                            val fromScale = scale
                            val zoomingIn = fromScale < MIN_SCALE + DOUBLE_TAP_EPS
                            val targetScale = if (zoomingIn) DOUBLE_TAP_SCALE else MIN_SCALE
                            val targetOffset = if (targetScale == MIN_SCALE) {
                                0f to 0f
                            } else {
                                val focusX = tap.x - size.width / 2f
                                val focusY = tap.y - size.height / 2f
                                val ratio = targetScale / fromScale
                                val rawX = offsetX - focusX * (ratio - 1f)
                                val rawY = offsetY - focusY * (ratio - 1f)
                                val limitX = size.width * (targetScale - 1f) / 2f
                                val limitY = size.height * (targetScale - 1f) / 2f
                                rawX.coerceIn(-limitX, limitX) to rawY.coerceIn(-limitY, limitY)
                            }
                            val s0 = scale
                            val x0 = offsetX
                            val y0 = offsetY
                            zoomJob = scope.launch {
                                coroutineScope {
                                    launch {
                                        animate(s0, targetScale, 0f, tween(ZOOM_ANIM_MS)) { v, _ -> scale = v }
                                    }
                                    launch {
                                        animate(x0, targetOffset.first, 0f, tween(ZOOM_ANIM_MS)) { v, _ -> offsetX = v }
                                    }
                                    launch {
                                        animate(y0, targetOffset.second, 0f, tween(ZOOM_ANIM_MS)) { v, _ -> offsetY = v }
                                    }
                                }
                            }
                        })
                    }
                    .alpha(imageAlpha.value),
                contentScale = ContentScale.Fit,
            )
        }

        if (bitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .nevaShimmer(shape = RectangleShape),
                contentAlignment = Alignment.Center,
            ) {
                MorphingRingIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    diameter = 48.dp,
                )
            }
        }
    }
}

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 8f
private const val DOUBLE_TAP_SCALE = 2.5f
private const val DOUBLE_TAP_EPS = 0.05f
private const val MIN_PAN_DAMPING = 0.35f
private const val ZOOM_ANIM_MS = 220

@Composable
private fun rememberViewerBitmap(url: String?, localImageId: Long?): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, url, localImageId) {
        value = null
        if (localImageId != null) {
            value = loadAlbumBitmap(context, localImageId, PREVIEW_SIZE_PX)
            return@produceState
        }
        if (url.isNullOrBlank()) return@produceState
        val bytes = XiaoQuApi.downloadImage(url).getOrNull()
        value = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }.value
}

private const val PREVIEW_SIZE_PX = 720
