package com.ilovepets.app.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val PhotoEdge = 512
private const val MaxBytes = 72_000

/** Re-encode the selected photo as a bounded JPEG, without its location or camera metadata. */
internal fun readProfilePhoto(resolver: ContentResolver, uri: Uri): String {
    val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val longest = max(info.size.width, info.size.height)
            val scale = (PhotoEdge.toFloat() / longest).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        val options = BitmapFactory.Options()
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / options.inSampleSize.coerceAtLeast(1) > PhotoEdge * 2) {
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Couldn’t open photo.")
    }
    val scale = (PhotoEdge.toFloat() / max(source.width, source.height)).coerceAtMost(1f)
    val bitmap = if (scale == 1f) source else Bitmap.createScaledBitmap(
        source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true,
    )
    return try {
        for (quality in listOf(83, 69, 52, 36)) {
            val output = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output))
            if (output.size() <= MaxBytes) return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        }
        error("Photo is too large.")
    } finally {
        if (bitmap !== source) bitmap.recycle()
        source.recycle()
    }
}

internal fun decodeProfilePhoto(base64: String): Bitmap? = runCatching {
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    require(bytes.size <= MaxBytes)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth in 1..PhotoEdge && bounds.outHeight in 1..PhotoEdge)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
