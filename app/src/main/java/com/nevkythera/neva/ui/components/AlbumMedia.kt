/**
 * Loads and samples device album images via MediaStore, with a composable that remembers bitmaps.
 */

package com.nevkythera.neva.ui.components

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


data class AlbumImage(val id: Long, val dateAdded: Long)

const val ALBUM_MAX_IMAGES = 60

suspend fun loadAlbumBitmap(
    context: Context,
    imageId: Long,
    targetPx: Int,
): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, imageId)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val sample = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / targetPx).coerceAtLeast(1)
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)?.asImageBitmap()
        }
    }.getOrNull()
}

suspend fun readAlbumImageBytes(context: Context, imageId: Long): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, imageId)
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull()
}

tailrec fun findActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findActivity(context.baseContext)
    else -> null
}

@Composable
fun rememberAlbumBitmap(
    context: Context,
    imageId: Long,
    targetPx: Int,
): ImageBitmap? = produceState<ImageBitmap?>(initialValue = null, imageId, targetPx) {
    value = loadAlbumBitmap(context, imageId, targetPx)
}.value

fun queryAlbumImages(context: Context, limit: Int = ALBUM_MAX_IMAGES): List<AlbumImage> {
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
            while (it.moveToNext() && size < limit) {
                add(AlbumImage(it.getLong(idColumn), it.getLong(dateColumn)))
            }
        }
    }
}
