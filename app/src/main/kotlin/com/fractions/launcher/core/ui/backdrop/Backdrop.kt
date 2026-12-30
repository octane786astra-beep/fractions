package com.fractions.launcher.core.ui.backdrop

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The wallpaper cropped to the screen, plus one blurred copy that all surfaces share.
 * Both are null in Focus and Sun, which have a plain page. [blurred] is null when the user switched blur off.
 */
@Immutable
data class Backdrop(val sharp: ImageBitmap? = null, val blurred: ImageBitmap? = null)

val LocalBackdrop = compositionLocalOf { Backdrop() }

object BackdropFactory {
    private const val BLUR_SCALE = 0.3f
    private const val BLUR_RADIUS = 25

    /** Slow: call it off the main thread. */
    fun create(source: Bitmap, width: Int, height: Int, blur: Boolean): Backdrop {
        val sharp = cropTo(source, width, height)
        val blurred = if (blur) {
            val small = cropTo(source, (width * BLUR_SCALE).roundToInt().coerceAtLeast(1), (height * BLUR_SCALE).roundToInt().coerceAtLeast(1))
            blurInPlace(small, BLUR_RADIUS)
            small
        } else {
            null
        }
        return Backdrop(sharp.asImageBitmap(), blurred?.asImageBitmap())
    }

    private fun cropTo(source: Bitmap, width: Int, height: Int): Bitmap {
        val scale = max(width / source.width.toFloat(), height / source.height.toFloat())
        val w = source.width * scale
        val h = source.height * scale
        val left = (width - w) / 2
        val top = (height - h) / 2
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val target = RectF(left, top, left + w, top + h)
        Canvas(result).apply {
            // A picture with transparent parts must still cover what lies below it.
            drawColor(Color.BLACK)
            drawBitmap(source, Rect(0, 0, source.width, source.height), target, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return result
    }

    /** Three box passes are close to a Gaussian blur and cost the same for every radius. */
    private fun blurInPlace(bitmap: Bitmap, radius: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val box = (radius / 2).coerceAtLeast(1)
        val line = IntArray(max(w, h))
        repeat(3) {
            for (y in 0 until h) boxLine(pixels, y * w, 1, w, box, line)
            for (x in 0 until w) boxLine(pixels, x, w, h, box, line)
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun boxLine(pixels: IntArray, start: Int, step: Int, count: Int, radius: Int, out: IntArray) {
        val size = radius * 2 + 1
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val p = pixels[start + i.coerceIn(0, count - 1) * step]
            r += p shr 16 and 0xFF
            g += p shr 8 and 0xFF
            b += p and 0xFF
        }
        for (i in 0 until count) {
            out[i] = (0xFF shl 24) or ((r + size / 2) / size shl 16) or ((g + size / 2) / size shl 8) or ((b + size / 2) / size)
            val old = pixels[start + (i - radius).coerceAtLeast(0) * step]
            val new = pixels[start + (i + radius + 1).coerceAtMost(count - 1) * step]
            r += (new shr 16 and 0xFF) - (old shr 16 and 0xFF)
            g += (new shr 8 and 0xFF) - (old shr 8 and 0xFF)
            b += (new and 0xFF) - (old and 0xFF)
        }
        for (i in 0 until count) pixels[start + i * step] = out[i]
    }
}
