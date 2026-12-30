package com.fractions.launcher.feature.tiles

import android.graphics.Rect as AndroidRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppShortcut
import com.fractions.launcher.core.data.db.AppPrefsEntity
import com.fractions.launcher.core.data.db.TilesDao
import com.fractions.launcher.core.data.search.SearchEngine
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.data.tiles.TilesRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Contact
import com.fractions.launcher.core.system.ContactsReader
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.ShortcutIcons
import com.fractions.launcher.core.system.SystemActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What a source found, and the query it was asked for. */
private data class Answer<T>(val query: String, val items: List<T>)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val tiles: TilesRepository,
    private val catalog: AppCatalog,
    private val settings: SettingsRepository,
    private val contacts: ContactsReader,
    private val shortcutIcons: ShortcutIcons,
    private val system: SystemActions,
    usage: UsageRepository,
    permissions: Permissions,
    tilesDao: TilesDao,
) : ViewModel(), SearchActions {
    private val query = MutableStateFlow("")
    private val engine = settings.settings.map { SearchEngine.of(it.searchEngine) }.distinctUntilChanged()
    private val contactsAllowed = permissions.granted.map { AppPermission.CONTACTS in it }.distinctUntilChanged()

    private val searchHidden = settings.settings.map { it.searchHiddenApps }.distinctUntilChanged()

    /** Null until loaded. */
    private val prefs: StateFlow<List<AppPrefsEntity>?> = tilesDao.appPrefs().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val apps: Flow<Answer<Tile>> = combine(
        query, tiles.layout, usage.today, searchHidden, tilesDao.appPrefs(),
    ) { text, layout, today, withHidden, prefs ->
        val hidden = if (withHidden) layout?.hidden.orEmpty() else emptyList()
        // The layout lists hidden apps without their lock, which must hold here too.
        val all = layout?.apps.orEmpty() + hidden.map { app ->
            Tile(app, locked = prefs.any { it.locked && it.packageName == app.packageName && it.userSerial == app.key.userSerial })
        }
        val used = today.orEmpty()
        Answer(text, if (text.isBlank()) suggestedApps(layout?.apps.orEmpty(), layout?.dock.orEmpty(), used, LIMIT) else rankApps(text, all, used, LIMIT))
    }

    private val people: Flow<Answer<Contact>> = combine(query, contactsAllowed) { text, _ -> text }
        .mapLatest { text -> Answer(text, if (text.isBlank()) contacts.suggested(LIMIT) else contacts.search(text, LIMIT)) }
        .onStart { emit(Answer("", emptyList())) }

    /** Package and user profile of the apps whose shortcuts must not be found. */
    private val excluded: Flow<Set<Pair<String, Long>>> = combine(tiles.layout.filterNotNull(), searchHidden) { layout, withHidden ->
        if (withHidden) emptySet<Pair<String, Long>>() else layout.hidden.map { it.packageName to it.key.userSerial }.toSet()
    }.distinctUntilChanged()

    private val shortcuts: Flow<Answer<AppShortcut>> = combine(query, excluded) { text, without -> text to without }
        .mapLatest { (text, without) -> Answer(text, catalog.shortcuts(text.trim(), LIMIT, without)) }
        .onStart { emit(Answer("", emptyList())) }

    private val local = combine(apps, people, shortcuts) { foundApps, foundPeople, foundShortcuts ->
        val text = foundApps.query
        SearchUiState(
            query = text,
            apps = foundApps.items,
            people = foundPeople.itemsFor(text) { it.name.contains(text.trim(), ignoreCase = true) },
            shortcuts = foundShortcuts.itemsFor(text) { shortcutText(it).contains(text.trim(), ignoreCase = true) },
        )
    }

    val state: StateFlow<SearchUiState> = combine(local, engine, contactsAllowed) { found, chosen, allowed ->
        found.copy(
            web = if (chosen == null) null else found.query.trim().ifEmpty { null },
            engine = chosen,
            contactsAllowed = allowed,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), SearchUiState())

    /** While a source is still busy with [text], its last results stay as far as they match. Panels would flicker otherwise. */
    private fun <T> Answer<T>.itemsFor(text: String, matches: (T) -> Boolean): List<T> = when {
        query == text -> items
        text.isBlank() -> emptyList()
        else -> items.filter(matches)
    }

    fun onQuery(text: String) {
        query.value = text
    }

    /** [waiting] is searched for right away. It is empty when the user only wanted to choose. */
    fun setEngine(engine: SearchEngine, waiting: String) {
        viewModelScope.launch { settings.update { it.copy(searchEngine = engine.id) } }
        if (waiting.isNotEmpty()) system.openUrl(engine.searchUrl(waiting))
    }

    override fun openApp(tile: Tile, bounds: Rect?) {
        val area = bounds?.let { AndroidRect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt()) }
        if (catalog.launch(tile.key, area)) viewModelScope.launch { tiles.markOpened(tile.key) } else system.toast(R.string.no_app_can_open)
    }

    override fun openPerson(contact: Contact) {
        viewModelScope.launch { if (!contacts.open(contact)) system.toast(R.string.no_app_can_open) }
    }

    /** A shortcut leads into the app, so the app's lock holds for it too. */
    fun isLocked(shortcut: AppShortcut): Boolean =
        prefs.value?.any { it.locked && it.packageName == shortcut.packageName && it.userSerial == shortcut.userSerial } ?: true

    override fun openShortcut(shortcut: AppShortcut) = catalog.launchShortcut(shortcut)

    /** Uses the chosen engine. The page asks for one first when there is none. */
    override fun openWeb(query: String) {
        state.value.engine?.let { system.openUrl(it.searchUrl(query)) }
    }

    override suspend fun shortcutIcon(shortcut: AppShortcut): ImageBitmap? = shortcutIcons.load(shortcut)

    private companion object {
        const val LIMIT = 5
        const val STOP_MILLIS = 5_000L
    }
}
