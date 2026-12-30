package com.fractions.launcher.core.system

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Width and height, reduced in proportion so that the longer side is at most [maxSide]. */
internal fun fitInside(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
    val longer = max(width, height)
    if (longer <= maxSide) return width to height
    val scale = maxSide.toDouble() / longer
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

/** The largest power of two that leaves the longer side at [maxSide] or above. */
internal fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
    var size = 1
    while (max(width, height) / (size * 2) >= maxSide) size *= 2
    return size
}

/**
 * Decodes a picture for Android 8.1, which has no ImageDecoder: turned upright, with the longer side at most [maxSide], and without
 * loading it at full size first. Throws an [IOException] when it cannot be read. Call it away from the main thread.
 */
internal fun decodeUpright(resolver: ContentResolver, uri: Uri, maxSide: Int): Bitmap {
    fun open(): InputStream = resolver.openInputStream(uri) ?: throw IOException("No data")

    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, options) }
    if (options.outWidth <= 0 || options.outHeight <= 0) throw IOException("Not a picture")
    options.inSampleSize = sampleSize(options.outWidth, options.outHeight, maxSide)
    options.inJustDecodeBounds = false
    val bitmap = open().use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Damaged picture")

    val (width, height) = fitInside(bitmap.width, bitmap.height, maxSide)
    val matrix = Matrix().apply { setScale(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height) }
    matrix.turnUpright(open().use(::orientation))
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/** Only some formats have this information. The others are upright already. */
private fun orientation(stream: InputStream): Int = try {
    ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
} catch (e: IOException) {
    ExifInterface.ORIENTATION_NORMAL
}

private fun Matrix.turnUpright(orientation: Int) {
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> postRotate(270f)
    }
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL, ExifInterface.ORIENTATION_FLIP_VERTICAL,
        ExifInterface.ORIENTATION_TRANSPOSE, ExifInterface.ORIENTATION_TRANSVERSE,
        -> postScale(-1f, 1f)
    }
}
