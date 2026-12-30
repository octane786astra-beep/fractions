package com.fractions.launcher.feature.root

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fractions.launcher.core.data.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val Context.rootMemory: DataStore<Preferences> by preferencesDataStore(
    name = "root_cards",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** What our own cards remember between starts, such as the last calculation. */
@Singleton
class RootMemory @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:AppScope private val scope: CoroutineScope,
    private val json: Json,
) {
    suspend fun <T> load(key: String, serializer: KSerializer<T>): T? {
        val text = context.rootMemory.data.first()[stringPreferencesKey(key)] ?: return null
        return try {
            json.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            null
        }
    }

    fun <T> save(key: String, serializer: KSerializer<T>, value: T) {
        val text = json.encodeToString(serializer, value)
        scope.launch { context.rootMemory.edit { it[stringPreferencesKey(key)] = text } }
    }
}
