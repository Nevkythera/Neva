/**
 * Avatar composable that downloads and remembers a network image as a bitmap.
 */

package com.nevkythera.neva.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import com.nevkythera.neva.api.XiaoQuApi

@Composable
fun rememberNetworkBitmap(url: String?): ImageBitmap? =
    produceState<ImageBitmap?>(initialValue = null, url) {
        if (url.isNullOrBlank()) return@produceState
        val bytes = XiaoQuApi.downloadImage(url).getOrNull()
        value = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }.value

@Composable
fun NetworkAvatar(
    url: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = "头像",
) {
    val bitmap = rememberNetworkBitmap(url)
    val isLoading = !url.isNullOrBlank() && bitmap == null
    val imageAlpha = remember { Animatable(0f) }
    LaunchedEffect(bitmap) {
        if (bitmap != null) imageAlpha.animateTo(1f, animationSpec = tween(200))
        else imageAlpha.snapTo(0f)
    }
    val base = modifier
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainer)
    val shell = if (isLoading) base.nevaShimmer(shape = CircleShape) else base
    Box(modifier = shell, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize().alpha(imageAlpha.value),
                contentScale = ContentScale.Crop,
            )
        } else if (!isLoading) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
