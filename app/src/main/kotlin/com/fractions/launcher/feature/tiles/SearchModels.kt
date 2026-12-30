package com.fractions.launcher.feature.tiles

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.fractions.launcher.core.data.apps.AppShortcut
import com.fractions.launcher.core.data.search.SearchEngine
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.system.Contact

/** Results for [query], best match first in every list. */
@Immutable
data class SearchUiState(
    val query: String = "",
    val apps: List<Tile> = emptyList(),
    val people: List<Contact> = emptyList(),
    val shortcuts: List<AppShortcut> = emptyList(),
    /** Ways to continue the query. */
    /** The text to search the web for, or null when there is none or no engine was chosen. */
    val web: String? = null,
    val engine: SearchEngine? = null,
    val contactsAllowed: Boolean = true,
)

internal fun shortcutText(shortcut: AppShortcut) = "${shortcut.appLabel}: ${shortcut.label}"

/** What the keyboard's action key runs. */
internal sealed interface TopMatch {
    data class App(val tile: Tile) : TopMatch
    data class Person(val contact: Contact) : TopMatch
    data class Shortcut(val shortcut: AppShortcut) : TopMatch
    data class Web(val query: String) : TopMatch
}

/** Apps win over people, people over shortcuts, and the web is the last resort. Null while nothing is typed. */
internal fun topMatch(state: SearchUiState): TopMatch? = when {
    state.query.isBlank() -> null
    state.apps.isNotEmpty() -> TopMatch.App(state.apps.first())
    state.people.isNotEmpty() -> TopMatch.Person(state.people.first())
    state.shortcuts.isNotEmpty() -> TopMatch.Shortcut(state.shortcuts.first())
    else -> TopMatch.Web(state.query.trim())
}

@Stable
interface SearchActions {
    fun openApp(tile: Tile, bounds: Rect?) {}
    fun openPerson(contact: Contact) {}
    fun openShortcut(shortcut: AppShortcut) {}
    fun openWeb(query: String) {}
    fun chooseEngine() {}
    fun allowContacts() {}
    fun close() {}
    suspend fun shortcutIcon(shortcut: AppShortcut): ImageBitmap? = null
}

object NoSearchActions : SearchActions
