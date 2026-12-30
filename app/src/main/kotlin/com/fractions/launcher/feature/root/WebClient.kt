package com.fractions.launcher.feature.root

import com.fractions.launcher.core.data.db.WebCacheDao
import com.fractions.launcher.core.data.db.WebCacheEntity
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** An answer from the web with the time it was received. */
data class Saved<T>(val value: T, val savedAt: Long)

/** Small web requests whose last good answer stays available offline. */
@Singleton
class WebClient @Inject constructor(
    private val http: OkHttpClient,
    private val cache: WebCacheDao,
    private val json: Json,
) {
    fun <T> saved(key: String, serializer: KSerializer<T>): Flow<Saved<T>?> = cache.observe(key)
        .map { entry -> entry?.let { decode(serializer, it.json)?.let { value -> Saved<T>(value, entry.savedAt) } } }
        .flowOn(Dispatchers.Default)

    suspend fun savedAt(key: String): Long? = cache.get(key)?.savedAt

    suspend fun forget(key: String) = cache.delete(key)

    /** Asks the service and saves the answer. Returns false when there is no usable answer; the old one then stays. */
    suspend fun <T> refresh(key: String, url: HttpUrl, serializer: KSerializer<T>): Boolean {
        val text = download(url) ?: return false
        if (decode(serializer, text) == null) return false
        cache.put(WebCacheEntity(key, text, System.currentTimeMillis()))
        return true
    }

    /** One request without saving. Null when offline or when the service answers with an error. */
    suspend fun <T> get(url: HttpUrl, serializer: KSerializer<T>): T? = download(url)?.let { decode(serializer, it) }

    private suspend fun download(url: HttpUrl): String? = try {
        runInterruptible(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body.string() else null }
        }
    } catch (e: IOException) {
        // A cancelled request ends like this too, and its caller must stop then.
        currentCoroutineContext().ensureActive()
        null
    }

    private fun <T> decode(serializer: KSerializer<T>, text: String): T? = try {
        json.decodeFromString(serializer, text)
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}
