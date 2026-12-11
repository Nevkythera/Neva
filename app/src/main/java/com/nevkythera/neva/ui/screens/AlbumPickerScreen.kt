@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

/**
 * Full-screen album picker with permission handling, thumbnails, and long-press preview.
 */

package com.nevkythera.neva.ui.screens

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.SquareEdgeButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.nevkythera.neva.ui.components.PressableButton

private data class AlbumImage(val id: Long, val dateAdded: Long)

private const val MAX_IMAGES = 60
private const val THUMBNAIL_SIZE_PX = 160
private const val REQUEST_READ_IMAGES = 1001

@Composable
fun AlbumPickerScreen(
    listState: ScalingLazyListState,
) {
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
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var previewId by remember { mutableStateOf<Long?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(granted) {
        images = if (granted) queryAlbumImages(context) else emptyList()
        if (!granted) selectedIds = emptySet()
    }

    AppScaffold(timeText = { ShapeAwareTimeText() }) {
        ScreenScaffold(
            scrollState = listState,
            scrollIndicator = { ShapeAwareScrollIndicator(listState) },
        ) {
            ScalingLazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    ListHeader { Text("相册选择器", style = MaterialTheme.typography.titleSmall) }
                }

                if (!granted) {
                    item {
                        Card(onClick = {
                            (context as? ComponentActivity)?.requestPermissions(
                                arrayOf(permission), REQUEST_READ_IMAGES,
                            )
                        }) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = "相册权限")
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    text = "点击授权访问相册",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                } else if (images.isEmpty()) {
                    item {
                        Text(
                            text = "相册里还没有图片",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    item {
                        Text(
                            text = "已选 ${selectedIds.size} 张 · 点击选择 / 长按看大图",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    images.chunked(3).forEach { row ->
                        item {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                row.forEach { image ->
                                    AlbumThumb(
                                        image = image,
                                        selected = image.id in selectedIds,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f),
                                        onClick = {
                                            selectedIds = if (image.id in selectedIds) {
                                                selectedIds - image.id
                                            } else {
                                                selectedIds + image.id
                                            }
                                        },
                                        onLongClick = { previewId = image.id },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        PressableButton(
                            onClick = { /* Test entry: selection is reflected by the top counter */ },
                            enabled = selectedIds.isNotEmpty(),
                        ) {
                            Text("已选 ${selectedIds.size} 张")
                        }
                    }
                }
            }
        }
    }

    val preview = previewId
    if (preview != null) {
        AlertDialog(
            visible = true,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { previewId = null },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("图片预览")
                }
            },
            content = {
                item {
                    DialogScaledDensity {
                        val bitmap = rememberLocalBitmap(context, preview, 480)
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = "图片预览",
                                    modifier = Modifier
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Fit,
                                )
                            } else {
                                Text("图片加载失败")
                            }
                        }
                    }
                }
            },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = { previewId = null }) { Text("关闭") }
                }
            },
        )
    }
}

@Composable
private fun AlbumThumb(
    image: AlbumImage,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val bitmap = rememberLocalBitmap(context, image.id, THUMBNAIL_SIZE_PX)
    val shape = RoundedCornerShape(8.dp)
    val borderModifier = if (selected) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .then(borderModifier)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "相册图片",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                Icons.Rounded.Image,
                contentDescription = "图片加载中",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "已选中",
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun rememberLocalBitmap(
    context: Context,
    imageId: Long,
    targetPx: Int,
): ImageBitmap? = produceState<ImageBitmap?>(initialValue = null, imageId, targetPx) {
    value = withContext(Dispatchers.IO) {
        runCatching {
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, imageId)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sample = maxOf(
                1,
                minOf(bounds.outWidth, bounds.outHeight) / targetPx,
            ).coerceAtLeast(1)
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)?.asImageBitmap()
            }
        }.getOrNull()
    }
}.value

private fun queryAlbumImages(context: Context): List<AlbumImage> {
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_ADDED,
    )
    val cursor = runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )
    }.getOrNull() ?: return emptyList()
    return cursor.use {
        val idColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val dateColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
        buildList {
            while (it.moveToNext() && size < MAX_IMAGES) {
                add(AlbumImage(it.getLong(idColumn), it.getLong(dateColumn)))
            }
        }
    }
}
