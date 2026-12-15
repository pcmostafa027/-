package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val MAX_PHOTO_DIMENSION_PX = 480
private const val MAX_BASE64_LENGTH = 140_000

private val decodedPhotoCache = object : LruCache<String, ImageBitmap>(36) {}

/**
 * Decodes a photo picked via Android Photo Picker, scales it cleanly to a compact
 * thumbnail, and JPEG-compresses it to a bounded Base64 string suitable for Firestore sync.
 */
suspend fun encodePickedPhotoToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_PHOTO_DIMENSION_PX) {
                    val sample = (longest / MAX_PHOTO_DIMENSION_PX).coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val longest = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (longest / sampleSize > MAX_PHOTO_DIMENSION_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } ?: return@runCatching null

        val scaledBitmap = scaleBitmapToMaxDimension(rawBitmap, MAX_PHOTO_DIMENSION_PX)
        if (scaledBitmap !== rawBitmap) {
            rawBitmap.recycle()
        }

        val stream = ByteArrayOutputStream()
        var quality = 78
        var encoded = ""
        while (quality >= 34) {
            stream.reset()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            val bytes = stream.toByteArray()
            val candidate = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (candidate.length <= MAX_BASE64_LENGTH) {
                encoded = candidate
                break
            }
            quality -= 14
        }
        if (encoded.isEmpty()) {
            val smaller = scaleBitmapToMaxDimension(scaledBitmap, 280)
            stream.reset()
            smaller.compress(Bitmap.CompressFormat.JPEG, 45, stream)
            val candidate = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (smaller !== scaledBitmap) smaller.recycle()
            if (candidate.length <= MAX_BASE64_LENGTH) {
                encoded = candidate
            }
        }
        scaledBitmap.recycle()
        encoded.takeIf { it.isNotEmpty() }
    }.getOrNull()
}

private fun scaleBitmapToMaxDimension(bitmap: Bitmap, maxDim: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= maxDim && h <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / max(w, h).toFloat()
    val targetW = (w * ratio).toInt().coerceAtLeast(1)
    val targetH = (h * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
}

fun getCachedBase64Bitmap(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    val cacheKey = "${base64.length}_${base64.hashCode()}"
    return synchronized(decodedPhotoCache) { decodedPhotoCache.get(cacheKey) }
}

fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    val cacheKey = "${base64.length}_${base64.hashCode()}"
    synchronized(decodedPhotoCache) {
        decodedPhotoCache.get(cacheKey)?.let { return it }
    }
    return runCatching {
        val clean = base64.substringAfter("base64,", base64)
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also { bmp ->
            synchronized(decodedPhotoCache) { decodedPhotoCache.put(cacheKey, bmp) }
        }
    }.getOrNull()
}

suspend fun decodeBase64ToImageBitmapAsync(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    getCachedBase64Bitmap(base64)?.let { return it }
    return withContext(Dispatchers.Default) {
        decodeBase64ToImageBitmap(base64)
    }
}
