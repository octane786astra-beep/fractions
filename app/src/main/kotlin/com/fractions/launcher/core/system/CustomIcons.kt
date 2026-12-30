package com.fractions.launcher.core.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import com.fractions.launcher.core.data.apps.AppKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Icons that the user picked from the photo library, kept as files in private storage. */
@Singleton
class CustomIcons @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val directory: File get() = File(context.filesDir, DIR)

    /** Copies the image, cropped to a square. Returns the file name, or null when the image cannot be read. */
    suspend fun import(uri: Uri, key: AppKey): String? = withContext(Dispatchers.IO) {
        try {
            val source = decode(uri)
            val icon = ThumbnailUtils.extractThumbnail(source, SIZE_PX, SIZE_PX)
            val file = File(directory.apply { mkdirs() }, "${prefix(key)}${System.currentTimeMillis()}.png")
            file.outputStream().use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
            clean(key, keep = file.name)
            file.name
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    suspend fun delete(key: AppKey) = withContext(Dispatchers.IO) { clean(key, keep = null) }

    private fun clean(key: AppKey, keep: String?) {
        directory.listFiles()?.filter { it.name.startsWith(prefix(key)) && it.name != keep }?.forEach { it.delete() }
    }

    private fun prefix(key: AppKey) = "${key.packageName}-${key.userSerial}-"

    private fun decode(uri: Uri): Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(max(1, min(info.size.width, info.size.height) / SIZE_PX))
        }
    } else {
        decodeUpright(context.contentResolver, uri, MAX_SIDE)
    }

    companion object {
        /** Folder inside filesDir. */
        const val DIR = "icons"
        private const val SIZE_PX = 192
        /** Leaves enough of the shorter side of a long picture. */
        private const val MAX_SIDE = SIZE_PX * 4
    }
}
