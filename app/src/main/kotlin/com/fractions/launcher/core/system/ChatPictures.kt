package com.fractions.launcher.core.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Photos of people and groups, kept as files because a notification takes its picture with it. */
@Singleton
class ChatPictures @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val directory: File by lazy { File(context.filesDir, "chat_pictures") }

    fun file(name: String): File = File(directory, name)

    /** Stores [picture] cropped to a square and returns its file name. Without a usable picture, the [previous] one stays. */
    suspend fun save(threadId: String, picture: Drawable?, previous: String?): String? = withContext(Dispatchers.IO) {
        if (picture == null) return@withContext previous
        try {
            val bytes = png(picture)
            // The name follows the content, so an unchanged photo is not written again and a new one is not hidden by a cache.
            val name = "${digest(threadId.encodeToByteArray())}-${digest(bytes)}.png"
            if (name != previous || !file(name).exists()) {
                directory.mkdirs()
                file(name).writeBytes(bytes)
                if (previous != null && previous != name) file(previous).delete()
            }
            name
        } catch (e: IOException) {
            previous
        }
    }

    suspend fun delete(names: List<String>) = withContext(Dispatchers.IO) { names.forEach { file(it).delete() } }

    private fun png(picture: Drawable): ByteArray {
        val width = picture.intrinsicWidth.coerceAtLeast(1)
        val height = picture.intrinsicHeight.coerceAtLeast(1)
        val scale = max(SIZE_PX / width.toFloat(), SIZE_PX / height.toFloat())
        val scaledWidth = (width * scale).roundToInt()
        val scaledHeight = (height * scale).roundToInt()
        val left = (SIZE_PX - scaledWidth) / 2
        val top = (SIZE_PX - scaledHeight) / 2
        val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
        picture.setBounds(left, top, left + scaledWidth, top + scaledHeight)
        picture.draw(Canvas(bitmap))
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun digest(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).take(8).joinToString("") { "%02x".format(it) }

    private companion object {
        const val SIZE_PX = 168
    }
}
