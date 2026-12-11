@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

/**
 * In-app multi-select album picker dialog with permission handling and thumbnail grid.
 */

package com.nevkythera.neva.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.PressableButton

@Composable
fun AlbumPickerDialog(
    visible: Boolean,
    maxCount: Int,
    selectedIds: List<Long> = emptyList(),
    onConfirm: (List<Long>) -> Unit,
    onPreview: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val context = LocalContext.current
    val permission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }
    var images by remember { mutableStateOf<List<AlbumImage>>(emptyList()) }
    var chosen by remember(visible) { mutableStateOf(selectedIds) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, visible) {
        if (!visible) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(granted, visible) {
        images = if (granted) queryAlbumImages(context) else emptyList()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
    ) {
        DialogScaledDensity {
            OpaqueDialogWindow()
            Box(modifier = Modifier.fillMaxSize()) {
                ScalingLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 24.dp,
                        start = 8.dp,
                        end = 8.dp,
                        bottom = 88.dp,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item {
                        Text(
                            text = "选择图片（${chosen.size}/$maxCount）",
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Text(
                            text = "长按预览图片",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (!granted) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                PressableButton(onClick = {
                                    (findActivity(context) as? ComponentActivity)?.requestPermissions(
                                        arrayOf(permission), 1002,
                                    )
                                }) { Text("授权访问相册") }
                            }
                        }
                    } else if (images.isEmpty()) {
                        item {
                            Text(
                                "相册里还没有图片",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        images.chunked(3).forEach { row ->
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    row.forEach { image ->
                                        val isChosen = image.id in chosen
                                        PickerThumb(
                                            imageId = image.id,
                                            chosen = isChosen,
                                            order = if (isChosen) chosen.indexOf(image.id) + 1 else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f),
                                            onClick = {
                                                chosen = when {
                                                    isChosen -> chosen - image.id
                                                    chosen.size < maxCount -> chosen + image.id
                                                    else -> chosen
                                                }
                                            },
                                            onPreview = { onPreview(image.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                FilledIconButton(
                    onClick = { onConfirm(chosen) },
                    enabled = chosen.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "确定")
                }
            }
        }
    }
}

@Composable
private fun PickerThumb(
    imageId: Long,
    chosen: Boolean,
    order: Int?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onPreview: () -> Unit,
) {
    val context = LocalContext.current
    val bitmap = rememberAlbumBitmap(context, imageId, PICKER_THUMB_PX)
    val shape = RoundedCornerShape(8.dp)
    val borderModifier = if (chosen) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
    } else Modifier

    val imageAlpha = remember { Animatable(0f) }
    LaunchedEffect(bitmap) {
        if (bitmap != null) imageAlpha.animateTo(1f, animationSpec = tween(350))
        else imageAlpha.snapTo(0f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(borderModifier)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .combinedClickable(onClick = onClick, onLongClick = onPreview),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nevaShimmer(shape = shape),
            )
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = "相册图片",
                modifier = Modifier.fillMaxSize().alpha(imageAlpha.value),
                contentScale = ContentScale.Crop,
            )
        }
        if (order != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = order.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        } else if (chosen) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        Spacer(Modifier.size(0.dp))
    }
}

private const val PICKER_THUMB_PX = 160
