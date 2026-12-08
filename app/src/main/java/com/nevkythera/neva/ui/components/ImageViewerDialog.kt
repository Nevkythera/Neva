@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

/**
 * Full-screen image viewer dialog with zoom/pan and long-press preview support.
 */

package com.nevkythera.neva.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
    LaunchedEffect(url, localImageId) {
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
                            scale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                            val limitX = size.width * (scale - 1f) / 2f
                            val limitY = size.height * (scale - 1f) / 2f
                            offsetX = (offsetX + pan.x).coerceIn(-limitX, limitX)
                            offsetY = (offsetY + pan.y).coerceIn(-limitY, limitY)
                        }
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
