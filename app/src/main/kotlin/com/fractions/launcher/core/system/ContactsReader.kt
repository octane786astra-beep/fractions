package com.fractions.launcher.core.system

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract.Contacts
import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.db.WebCacheDao
import com.fractions.launcher.core.data.db.WebCacheEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class Contact(val id: Long, val lookupKey: String, val name: String, val photoUri: String? = null)

/** Finds people in the phone's contacts. Every list is empty while the permission is missing. */
@Singleton
class ContactsReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissions: Permissions,
    private val cache: WebCacheDao,
) {
    /** Names that start with [query] come first. */
    suspend fun search(query: String, limit: Int): List<Contact> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        val pattern = "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%"
        return read("${Contacts.DISPLAY_NAME_PRIMARY} LIKE ? ESCAPE '!'", arrayOf(pattern), CANDIDATES)
            .sortedBy { !it.name.startsWith(text, ignoreCase = true) }
            .take(limit)
    }

    /** People opened from the search before, then favourites. Android no longer tells apps who was called most. */
    suspend fun suggested(limit: Int): List<Contact> {
        val recent = recentKeys()
        val known = if (recent.isEmpty()) {
            emptyList()
        } else {
            read("${Contacts.LOOKUP_KEY} IN (${recent.joinToString(",") { "?" }})", recent.toTypedArray(), recent.size)
                .sortedBy { recent.indexOf(it.lookupKey) }
        }
        return (known + read("${Contacts.STARRED} = 1", null, limit)).distinctBy { it.lookupKey }.take(limit)
    }

    /** Opens the contact card. Returns false when no app can show it. */
    suspend fun open(contact: Contact): Boolean {
        val keys = (listOf(contact.lookupKey) + recentKeys()).distinct().take(MAX_RECENT)
        cache.put(WebCacheEntity(RECENT, keys.joinToString("\n"), System.currentTimeMillis()))
        return context.tryStart(Intent(Intent.ACTION_VIEW, Contacts.getLookupUri(contact.id, contact.lookupKey)))
    }

    private suspend fun recentKeys(): List<String> = cache.get(RECENT)?.json?.split('\n').orEmpty().filter { it.isNotEmpty() }

    private suspend fun read(selection: String, args: Array<String>?, limit: Int): List<Contact> = withContext(Dispatchers.IO) {
        if (!permissions.isGranted(AppPermission.CONTACTS)) return@withContext emptyList()
        // Contact providers of some vendors throw on queries that others accept.
        runCatching {
            context.contentResolver.query(Contacts.CONTENT_URI, COLUMNS, selection, args, "${Contacts.STARRED} DESC, ${Contacts.SORT_KEY_PRIMARY}")
                ?.use { cursor ->
                    buildList {
                        while (size < limit && cursor.moveToNext()) {
                            val name = cursor.getString(2)
                            val key = cursor.getString(1)
                            if (!name.isNullOrBlank() && key != null) add(Contact(cursor.getLong(0), key, name, cursor.getString(3)))
                        }
                    }
                }
        }.getOrNull().orEmpty()
    }

    private companion object {
        val COLUMNS = arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_THUMBNAIL_URI)
        const val CANDIDATES = 50
        const val MAX_RECENT = 5
        const val RECENT = "search.people"
    }
}
