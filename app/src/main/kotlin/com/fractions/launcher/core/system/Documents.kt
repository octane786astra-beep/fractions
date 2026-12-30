package com.fractions.launcher.core.system

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes text files that the user chose in the system file picker. */
@Singleton
class Documents @Inject constructor(@param:ApplicationContext private val context: Context) {

    suspend fun write(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            // "wt" empties the file first. Otherwise the end of a longer old file would stay.
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) } != null
        } catch (e: IOException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    /** Null when the file cannot be read, or is far larger than any text file of ours. */
    suspend fun read(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val result = ByteArrayOutputStream()
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    result.write(buffer, 0, count)
                    if (result.size() > MAX_BYTES) return@withContext null
                }
                result.toByteArray().decodeToString()
            }
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    private companion object {
        const val BUFFER = 8 * 1024
        const val MAX_BYTES = 2 * 1024 * 1024
    }
}
