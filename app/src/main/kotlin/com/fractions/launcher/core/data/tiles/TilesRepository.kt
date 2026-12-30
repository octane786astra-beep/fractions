package com.fractions.launcher.core.data.tiles

import androidx.compose.runtime.Immutable
import androidx.room.withTransaction
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.AppStartable
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.category.AppCategorizer
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.category.CategorizerApp
import com.fractions.launcher.core.data.db.AppPrefsEntity
import com.fractions.launcher.core.data.db.DockItemEntity
import com.fractions.launcher.core.data.db.DrawerEntity
import com.fractions.launcher.core.data.db.DrawerWithTiles
import com.fractions.launcher.core.data.db.FractionsDatabase
import com.fractions.launcher.core.data.db.HiddenAppEntity
import com.fractions.launcher.core.data.db.TileEntity
import com.fractions.launcher.core.data.db.WebCacheEntity
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.theme.TileStyle
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Immutable
data class Tile(
    val app: AppInfo,
    /** Row id inside a drawer, 0 in the dock and the app drawer. */
    val id: Long = 0,
    val style: TileStyle = TileStyle.CLASSIC,
    val locked: Boolean = false,
    val muted: Boolean = false,
    val isNew: Boolean = false,
    val customIcon: String? = null,
) {
    val key: AppKey get() = app.key
    val label: String get() = app.label
}

@Immutable
data class Drawer(
    val id: Long,
    val label: String,
    val open: Boolean,
    val locked: Boolean,
    val sorted: Boolean,
    /** The drawer "New", which stays last. */
    val isNew: Boolean,
    val tiles: List<Tile>,
)

@Immutable
data class TilesLayout(
    val drawers: List<Drawer> = emptyList(),
    val dock: List<Tile> = emptyList(),
    /** Every app that is not hidden, alphabetical. */
    val apps: List<Tile> = emptyList(),
    val hidden: List<AppInfo> = emptyList(),
)

enum class DockResult { ADDED, ALREADY_THERE, FULL }

/** Drawer names that belong to the interface language. Implemented with string resources. */
interface DrawerNames {
    fun of(category: AppCategory): String
    val new: String
}

@Singleton
class TilesRepository @Inject constructor(
    private val db: FractionsDatabase,
    private val catalog: AppCatalog,
    private val settings: SettingsRepository,
    private val names: DrawerNames,
    @param:AppScope private val scope: CoroutineScope,
) : AppStartable {
    private val dao = db.tiles()
    private val writes = Mutex()

    /** Null until apps and layout have loaded. */
    val layout: StateFlow<TilesLayout?> = combine(
        catalog.apps.filterNotNull(), dao.drawers(), dao.dock(), dao.hidden(), dao.appPrefs(), ::buildLayout,
    ).distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    /** Keeps the layout in step with installed apps. */
    override fun start() {
        scope.launch { catalog.apps.filterNotNull().collect(::sync) }
    }

    private fun buildLayout(
        apps: List<AppInfo>,
        drawers: List<DrawerWithTiles>,
        dock: List<DockItemEntity>,
        hidden: List<HiddenAppEntity>,
        prefs: List<AppPrefsEntity>,
    ): TilesLayout {
        val byKey = apps.associateBy { it.key }
        val look = prefs.associateBy { it.packageName to it.userSerial }
        val hiddenIds = hidden.mapTo(HashSet()) { it.packageName to it.userSerial }
        fun tile(app: AppInfo, id: Long = 0, isNew: Boolean = false): Tile {
            val p = look[app.packageName to app.key.userSerial]
            return Tile(app, id, TileStyle.entries.firstOrNull { it.name == p?.style } ?: TileStyle.CLASSIC, p?.locked == true, p?.muted == true, isNew, p?.customIcon)
        }
        fun AppInfo.isHidden() = (packageName to key.userSerial) in hiddenIds
        return TilesLayout(
            drawers = drawers.map { (drawer, rows) ->
                val tiles = rows.sortedBy { it.position }.mapNotNull { row ->
                    byKey[AppKey(row.packageName, row.className, row.userSerial)]?.takeUnless { it.isHidden() }?.let { tile(it, row.id, row.isNew) }
                }
                Drawer(
                    drawer.id, drawer.label, drawer.open, drawer.locked, drawer.sortAlphabetically, drawer.isNew,
                    if (drawer.sortAlphabetically) tiles.sortedBy { it.label.lowercase() } else tiles,
                )
            }.filter { !it.isNew || it.tiles.isNotEmpty() },
            dock = dock.mapNotNull { byKey[AppKey(it.packageName, it.className, it.userSerial)]?.let { app -> tile(app) } },
            apps = apps.filterNot { it.isHidden() }.map { tile(it) },
            hidden = apps.filter { it.isHidden() },
        )
    }

    private suspend fun <T> write(block: suspend () -> T): T = writes.withLock { db.withTransaction { block() } }

    private suspend fun sync(apps: List<AppInfo>) {
        if (!settings.current().layoutCreated) {
            // Onboarding offers the categories. Until then the apps are reachable through the app drawer.
            return
        }
        write {
            val drawers = dao.drawersOnce()
            val dock = dao.dockOnce()
            val known = drawers.flatMap { it.tiles }.mapTo(HashSet()) { it.packageName to it.userSerial }
            val installed = apps.mapTo(LinkedHashSet()) { it.key }
            val used = (drawers.flatMap { it.tiles }.map { it.key() } + dock.map { it.key() }).toSet()
            // A locked work profile reports no apps at all. Its tiles must survive that, but not the removal of the profile.
            val profiles = apps.mapTo(HashSet()) { it.key.userSerial }
            val checked = used.mapTo(HashSet()) { it.userSerial }.filter { it in profiles || !catalog.hasProfile(it) }
            val gone = used.filterTo(HashSet()) { it.userSerial in checked && it !in installed }
            drawers.forEach { drawer ->
                val swaps = replaceGone(drawer.tiles.map { it.key() }, gone, installed, used)
                drawer.tiles.filter { it.key() in swaps }.forEach { row ->
                    val next = swaps[row.key()]
                    if (next == null) dao.deleteTiles(listOf(row.id)) else dao.updateTiles(listOf(row.copy(className = next.className)))
                }
            }
            val dockSwaps = replaceGone(dock.map { it.key() }, gone, installed, used)
            dock.filter { it.key() in dockSwaps }.forEach { item ->
                dao.deleteDock(item.packageName, item.className, item.userSerial)
                dockSwaps[item.key()]?.let { dao.upsertDock(listOf(item.copy(className = it.className))) }
            }
            val seen = SeenApps.decode(db.webCache().get(SEEN)?.json)
            val added = apps.filter { (it.packageName to it.key.userSerial) !in known && seen != null && it.key.id() !in seen }
            if (added.isNotEmpty()) addToNew(added, markNew = true)
            rememberSeen(apps)
        }
    }

    private suspend fun rememberSeen(apps: List<AppInfo>) =
        db.webCache().put(WebCacheEntity(SEEN, SeenApps.encode(apps.map { it.key.id() }), System.currentTimeMillis()))

    private suspend fun addToNew(apps: List<AppInfo>, markNew: Boolean) {
        val drawerId = dao.newDrawer()?.id ?: dao.insertDrawer(DrawerEntity(label = names.new, position = Int.MAX_VALUE, isNew = true))
        val start = dao.drawersOnce().firstOrNull { it.drawer.id == drawerId }?.tiles?.size ?: 0
        dao.insertTiles(apps.mapIndexed { i, app -> app.key.toTile(drawerId, app.label, start + i, markNew) })
    }

    // Drawers

    suspend fun createDrawer(label: String, apps: List<AppKey>, open: Boolean = true): Long = write {
        val position = (dao.drawersOnce().filterNot { it.drawer.isNew }.maxOfOrNull { it.drawer.position } ?: -1) + 1
        val id = dao.insertDrawer(DrawerEntity(label = label.cleanName(), position = position, open = open))
        val labels = labels()
        dao.insertTiles(apps.distinct().mapIndexed { i, key -> key.toTile(id, labels[key].orEmpty(), i) })
        settings.update { it.copy(layoutCreated = true) }
        id
    }

    /** Apps that belong to [category], for the "Add drawer" sheet. */
    suspend fun appsFor(category: AppCategory): List<AppKey> {
        val apps = catalog.apps.filterNotNull().first()
        return apps.filter { AppCategorizer.categorize(it.toCategorizer()) == category }.take(MAX_PER_DRAWER).map { it.key }
    }

    suspend fun renameDrawer(id: Long, label: String) = dao.renameDrawer(id, label.cleanName())
    suspend fun deleteDrawer(id: Long) = dao.deleteDrawer(id)
    suspend fun setOpen(id: Long, open: Boolean) = dao.setOpen(id, open)
    suspend fun setAllOpen(open: Boolean) = dao.setAllOpen(open)
    suspend fun setOpenExactly(ids: List<Long>) = dao.setOpenExactly(ids)
    suspend fun setDrawerLocked(id: Long, locked: Boolean) = dao.setDrawerLocked(id, locked)
    suspend fun setSorted(id: Long, sorted: Boolean) = dao.setSorted(id, sorted)

    suspend fun reorderDrawers(ids: List<Long>) = write {
        val all = dao.drawersOnce().associate { it.drawer.id to it.drawer }
        dao.updateDrawers(ids.mapNotNull(all::get).mapIndexed { i, drawer -> drawer.copy(position = i) })
    }

    // Tiles

    /** The apps that the page can show. Hidden apps and those of a locked work profile keep their rows, but have no tile. */
    private suspend fun visibleApps(): Set<AppKey> = layout.filterNotNull().first().apps.mapTo(HashSet()) { it.key }

    /** Replaces the visible content of a drawer, in the given order. Invisible tiles stay behind it. */
    suspend fun setTiles(drawerId: Long, apps: List<AppKey>) {
        val visible = visibleApps()
        write {
            val rows = dao.drawersOnce().firstOrNull { it.drawer.id == drawerId }?.tiles.orEmpty().sortedBy { it.position }.associateBy { it.key() }
            val wanted = apps.distinct()
            val (removed, kept) = rows.keys.filter { it !in wanted }.partition { it in visible }
            dao.deleteTiles(removed.map { rows.getValue(it).id })
            dao.updateTiles((wanted + kept).mapIndexedNotNull { i, key -> rows[key]?.copy(position = i) })
            val labels = labels()
            dao.insertTiles(wanted.mapIndexedNotNull { i, key -> if (key in rows) null else key.toTile(drawerId, labels[key].orEmpty(), i) })
        }
    }

    /**
     * Moves tiles into [drawerId], from drawers ([tileIds]) or from the app drawer or dock ([newApps]). [index] counts the tiles that
     * the page shows.
     */
    suspend fun moveTiles(tileIds: List<Long>, newApps: List<AppKey>, drawerId: Long, index: Int) {
        val visible = visibleApps()
        write {
            val drawers = dao.drawersOnce()
            val moving = drawers.flatMap { it.tiles }.filter { it.id in tileIds }
            val movingKeys = moving.map { it.key() } + newApps
            val target = drawers.first { it.drawer.id == drawerId }.tiles.sortedBy { it.position }
            val at = rowIndex(target, index) { it.key() in visible }
            val before = target.take(at).filterNot { it.key() in movingKeys }
            val after = target.drop(at).filterNot { it.key() in movingKeys }
            // The same app may already be in the target drawer. The unique index would refuse the move, so that copy goes first.
            val doubles = target.filter { it.key() in movingKeys && it.id !in tileIds }
            dao.deleteTiles(doubles.map { it.id })
            val labels = labels()
            val inserted = newApps.distinct().filterNot { key -> moving.any { it.key() == key } }
            val order: List<Any> = before + moving + inserted + after
            dao.updateTiles(order.mapIndexedNotNull { i, row -> (row as? TileEntity)?.copy(drawerId = drawerId, position = i, isNew = false) })
            dao.insertTiles(order.mapIndexedNotNull { i, row -> (row as? AppKey)?.toTile(drawerId, labels[row].orEmpty(), i) })
        }
    }

    suspend fun removeTiles(ids: List<Long>) = dao.deleteTiles(ids)

    /** An app is new until it is opened for the first time. */
    suspend fun markOpened(key: AppKey) {
        val rows = dao.drawersOnce().flatMap { it.tiles }.filter { it.isNew && it.packageName == key.packageName && it.userSerial == key.userSerial }
        if (rows.isNotEmpty()) dao.updateTiles(rows.map { it.copy(isNew = false) })
    }

    // Dock

    suspend fun addToDock(key: AppKey, index: Int = Int.MAX_VALUE): DockResult = write {
        val items = dao.dockOnce()
        if (items.any { it.key() == key }) return@write DockResult.ALREADY_THERE
        if (items.size >= settings.current().columns) return@write DockResult.FULL
        val order = items.map { it.key() }.toMutableList().apply { add(index.coerceIn(0, size), key) }
        dao.upsertDock(order.mapIndexed { i, k -> DockItemEntity(k.packageName, k.className, k.userSerial, i) })
        DockResult.ADDED
    }

    suspend fun removeFromDock(key: AppKey) = dao.deleteDock(key.packageName, key.className, key.userSerial)

    /**
     * A new order of the apps that the dock shows. After a change to large tiles they may be more than would still fit in. Apps of a locked
     * work profile stay behind them.
     */
    suspend fun setDock(order: List<AppKey>) = write {
        // The dock also shows hidden apps, so this asks for the installed ones and not for [visibleApps].
        val shown = labels().keys
        val next = withUnseen(order, dao.dockOnce().map { it.key() }) { it in shown }
        dao.clearDock()
        dao.upsertDock(next.toDock())
    }

    // Single apps

    suspend fun hide(keys: List<AppKey>) = write { keys.forEach { dao.hide(HiddenAppEntity(it.packageName, it.userSerial)) } }

    /** An unhidden app without a tile shows up in the drawer "New". */
    suspend fun unhide(key: AppKey) = write {
        dao.unhide(key.packageName, key.userSerial)
        val hasTile = dao.drawersOnce().any { d -> d.tiles.any { it.packageName == key.packageName && it.userSerial == key.userSerial } }
        if (!hasTile) catalog.apps.value?.firstOrNull { it.key == key }?.let { addToNew(listOf(it), markNew = false) }
    }

    suspend fun setStyle(key: AppKey, style: TileStyle) = editPrefs(key) { it.copy(style = style.name) }
    suspend fun setLocked(key: AppKey, locked: Boolean) = editPrefs(key) { it.copy(locked = locked) }
    suspend fun setMuted(key: AppKey, muted: Boolean) = editPrefs(key) { it.copy(muted = muted) }
    suspend fun setCustomIcon(key: AppKey, icon: String?) = editPrefs(key) { it.copy(customIcon = icon) }

    private suspend fun editPrefs(key: AppKey, change: (AppPrefsEntity) -> AppPrefsEntity) = write {
        dao.upsertAppPrefs(change(dao.appPrefs(key.packageName, key.userSerial) ?: AppPrefsEntity(key.packageName, key.userSerial)))
    }

    // Whole layout

    /** Replaces all drawers. The dock stays. */
    suspend fun autoCategorize(enabled: Set<AppCategory> = AppCategory.entries.toSet()) {
        val apps = catalog.apps.filterNotNull().first()
        val hidden = dao.hidden().first().mapTo(HashSet()) { it.packageName to it.userSerial }
        val byId = apps.filterNot { (it.packageName to it.key.userSerial) in hidden }.associateBy { it.key.id() }
        val result = AppCategorizer.layout(byId.values.map { it.toCategorizer() }, enabled, MAX_PER_DRAWER)
        write {
            dao.deleteAllDrawers()
            result.drawers.forEachIndexed { position, drawer ->
                val id = dao.insertDrawer(DrawerEntity(label = names.of(drawer.category), position = position))
                dao.insertTiles(drawer.apps.mapNotNull { byId[it.key] }.mapIndexed { i, app -> app.key.toTile(id, app.label, i) })
            }
            val rest = result.uncategorized.mapNotNull { byId[it.key] }
            if (rest.isNotEmpty()) addToNew(rest, markNew = false)
            rememberSeen(apps)
        }
        settings.update { it.copy(layoutCreated = true, lastOpenDrawers = emptyList()) }
    }

    /** Deletes drawers, dock, hidden apps. All apps stay reachable through the app drawer. */
    suspend fun reset() {
        write {
            dao.deleteAllDrawers()
            dao.clearDock()
            dao.clearHidden()
            rememberSeen(catalog.apps.value.orEmpty())
        }
        settings.update { it.copy(layoutCreated = true, lastOpenDrawers = emptyList()) }
    }

    suspend fun export(): String {
        val current = layout.filterNotNull().first()
        return backupJson.encodeToString(
            Backup.serializer(),
            Backup(
                format = Backup.FORMAT,
                drawers = current.drawers.map { d -> BackupDrawer(d.label, d.open, d.locked, d.sorted, d.isNew, d.tiles.map { it.key.id() }) },
                dock = current.dock.map { it.key.id() },
                hidden = current.hidden.map { it.key.id() },
                looks = current.apps.filter { it.style != TileStyle.CLASSIC || it.locked || it.muted }.map { BackupLook(it.key.id(), it.style.name, it.locked, it.muted) },
            ),
        )
    }

    /** Returns false when [text] is not a backup of ours. The current layout is then untouched. */
    suspend fun import(text: String): Boolean {
        val backup = decodeBackup(text) ?: return false
        val labels = labels()
        write {
            dao.deleteAllDrawers()
            dao.clearDock()
            dao.clearHidden()
            backup.drawers.forEachIndexed { position, d ->
                val id = dao.insertDrawer(DrawerEntity(label = d.label.cleanName(), position = position, open = d.open, locked = d.locked, sortAlphabetically = d.sorted, isNew = d.isNew))
                // Apps that are missing on this phone are skipped.
                dao.insertTiles(d.apps.mapNotNull(::keyOf).filter { it in labels }.mapIndexed { i, key -> key.toTile(id, labels.getValue(key), i) })
            }
            // Like in [setDock], these may be more than fit in with large tiles.
            dao.upsertDock(backup.dock.mapNotNull(::keyOf).filter { it in labels }.distinct().toDock())
            backup.hidden.mapNotNull(::keyOf).forEach { dao.hide(HiddenAppEntity(it.packageName, it.userSerial)) }
            backup.looks.forEach { look ->
                val key = keyOf(look.app) ?: return@forEach
                // A backup knows nothing about custom icons, so the present one stays.
                val old = dao.appPrefs(key.packageName, key.userSerial) ?: AppPrefsEntity(key.packageName, key.userSerial)
                dao.upsertAppPrefs(old.copy(style = look.style, locked = look.locked, muted = look.muted))
            }
            rememberSeen(catalog.apps.value.orEmpty())
        }
        settings.update { it.copy(layoutCreated = true, lastOpenDrawers = emptyList()) }
        return true
    }

    private suspend fun labels(): Map<AppKey, String> = catalog.apps.filterNotNull().first().associate { it.key to it.label }

    private fun AppKey.toTile(drawerId: Long, label: String, position: Int, isNew: Boolean = false) =
        TileEntity(drawerId = drawerId, packageName = packageName, className = className, userSerial = userSerial, label = label, position = position, isNew = isNew)

    private fun List<AppKey>.toDock() = mapIndexed { i, key -> DockItemEntity(key.packageName, key.className, key.userSerial, i) }

    private fun TileEntity.key() = AppKey(packageName, className, userSerial)
    private fun DockItemEntity.key() = AppKey(packageName, className, userSerial)
    private fun AppInfo.toCategorizer() = CategorizerApp(key.id(), packageName, label, systemCategory)

    private companion object {
        const val MAX_PER_DRAWER = 8
        const val SEEN = "tiles.seen"
    }
}

const val DRAWER_NAME_MAX = 15

private fun String.cleanName() = trim().take(DRAWER_NAME_MAX)

private fun AppKey.id() = "$packageName/$className/$userSerial"

private fun keyOf(id: String): AppKey? {
    val parts = id.split('/')
    return if (parts.size == 3) AppKey(parts[0], parts[1], parts[2].toLongOrNull() ?: return null) else null
}

/** The apps that were installed when the layout was last updated, so that only later ones count as new. */
private object SeenApps {
    fun encode(ids: List<String>) = ids.joinToString("\n")
    fun decode(text: String?): Set<String>? = text?.split('\n')?.toSet()
}

private val backupJson = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

/** Null when [text] is not a backup of ours. */
internal fun decodeBackup(text: String): Backup? = try {
    backupJson.decodeFromString(Backup.serializer(), text).takeIf { it.format == Backup.FORMAT }
} catch (e: SerializationException) {
    null
} catch (e: IllegalArgumentException) {
    null
}

@Serializable
internal data class Backup(
    /** Has no default, so that a file without it is refused. Any other JSON object would pass as an empty backup. */
    val format: String,
    val drawers: List<BackupDrawer> = emptyList(),
    val dock: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
    val looks: List<BackupLook> = emptyList(),
) {
    companion object {
        const val FORMAT = "fractions-tiles-1"
    }
}

@Serializable
internal data class BackupDrawer(val label: String, val open: Boolean, val locked: Boolean, val sorted: Boolean, val isNew: Boolean, val apps: List<String>)

@Serializable
internal data class BackupLook(val app: String, val style: String, val locked: Boolean, val muted: Boolean)
