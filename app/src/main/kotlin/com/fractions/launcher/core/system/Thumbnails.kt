package com.fractions.launcher.core.system

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import java.io.File
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Small enough for a wallpaper card. A full wallpaper takes about 10 MB in memory. */
private const val THUMBNAIL_PX = 480

/** A small copy of a wallpaper of ours. Null while it loads. */
@Composable
fun rememberThumbnail(@DrawableRes resource: Int): ImageBitmap? {
    val resources = LocalContext.current.resources
    return rememberLoaded(resource) { decodeSmall { options -> BitmapFactory.decodeResource(resources, resource, options.apply { inScaled = false }) } }
}

/** A small copy of an image file. Null while it loads, and when there is no such file. */
@Composable
fun rememberThumbnail(file: File?): ImageBitmap? = rememberLoaded(file) { file?.let { decodeSmall { options -> BitmapFactory.decodeFile(it.path, options) } } }

@Composable
private fun rememberLoaded(key: Any?, load: () -> ImageBitmap?): ImageBitmap? {
    // A preview is drawn once and does not wait for other threads.
    val preview = LocalInspectionMode.current
    val image by produceState(if (preview) load() else null, key) { if (!preview) value = withContext(Dispatchers.IO) { load() } }
    return image
}

private fun decodeSmall(decode: (BitmapFactory.Options) -> Bitmap?): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    val sample = (min(bounds.outWidth, bounds.outHeight) / THUMBNAIL_PX).coerceAtLeast(1)
    return decode(BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}
