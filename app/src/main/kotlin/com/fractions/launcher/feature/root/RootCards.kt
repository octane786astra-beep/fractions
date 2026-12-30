package com.fractions.launcher.feature.root

import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.db.RootDao
import com.fractions.launcher.core.data.db.WidgetEntity
import com.fractions.launcher.core.system.WidgetHost
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The cards on Root and their pinned copies. Changes are saved at once and survive a closed screen. */
@Singleton
class RootCards @Inject constructor(
    private val dao: RootDao,
    private val host: WidgetHost,
    @param:AppScope private val scope: CoroutineScope,
) {
    val cards: Flow<List<RootCard>> = dao.widgets().map { rows -> rows.mapNotNull(WidgetEntity::toCard) }
    val pinned: Flow<List<RootCard>> = dao.pinned().map { rows -> rows.mapNotNull(WidgetEntity::toCard) }

    private val _added = MutableSharedFlow<CardKey>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Cards the user has just added, so that the page can move to them. */
    val added: SharedFlow<CardKey> = _added.asSharedFlow()

    private val writes = Mutex()

    /** Adds one of our own cards. A card that is already there opens again and moves to the end. */
    fun add(type: CardType) = change { rows ->
        val old = rows.firstOrNull { it.type == type.name && it.widgetId == 0 }
        val last = (rows.maxOfOrNull { it.position } ?: -1) + 1
        val row = old?.copy(expanded = true, position = last) ?: WidgetEntity(type.name, 0, label = "", position = last)
        _added.tryEmit(CardKey(type))
        listOf(row)
    }

    suspend fun addHosted(widgetId: Int, provider: String, label: String, span: CardSpan) {
        writes.withLock {
            val last = (dao.widgetsOnce().maxOfOrNull { it.position } ?: -1) + 1
            val row = WidgetEntity(CardType.HOSTED.name, widgetId, label, last, provider = provider, columns = span.columns, rows = span.rows)
            dao.upsertWidgets(listOf(row))
        }
        _added.tryEmit(CardKey(CardType.HOSTED, widgetId))
    }

    /** Gives back the ids of widgets whose setup never finished, for example because Android killed us. */
    suspend fun deleteUnusedWidgetIds() {
        val used = dao.widgetsOnce().filter { it.type == CardType.HOSTED.name }.map { it.widgetId }.toSet()
        host.ownedIds().filterNot { it in used }.forEach(host::delete)
    }

    /** Widgets from before the grid have no shape yet, and one that their app does not allow could not be corrected by hand. */
    suspend fun completeShapes() = writes.withLock {
        val old = dao.widgetsOnce().filter { it.type == CardType.HOSTED.name && (it.columns == 0 || it.rows == 0) }
        if (old.isEmpty()) return@withLock
        val shapes = withContext(Dispatchers.Main) { old.map { host.shapeOf(it.widgetId) } }
        dao.upsertWidgets(old.zip(shapes).mapNotNull { (row, shape) -> shape?.let(row::withShape) })
    }

    fun remove(key: CardKey) {
        scope.launch {
            writes.withLock { dao.deleteWidget(key.type.name, key.widgetId) }
            if (key.type == CardType.HOSTED) host.delete(key.widgetId)
        }
    }

    fun toggle(key: CardKey) = edit(key) { it.copy(expanded = !it.expanded) }

    fun rename(key: CardKey, label: String) = edit(key) { it.copy(label = label.trim().take(RootLimits.NAME_LENGTH)) }

    fun resize(key: CardKey, heightDp: Int) = edit(key) { it.copy(heightDp = heightDp) }

    fun reshape(key: CardKey, span: CardSpan) = edit(key) { it.copy(columns = span.columns, rows = span.rows) }

    fun reorder(visible: List<CardKey>) = change { rows ->
        val byKey = rows.mapNotNull { row -> row.toCard()?.let { it.key to row } }.toMap()
        mergeOrder(byKey.keys.toList(), visible).mapIndexed { index, key -> byKey.getValue(key).copy(position = index) }
    }

    suspend fun pin(key: CardKey): PinResult = writes.withLock {
        val cards = dao.widgetsOnce()
        val row = cards.firstOrNull { it.isAt(key) } ?: return PinResult.DONE
        val card = row.toCard() ?: return PinResult.DONE
        val pinned = cards.filter { it.pinned }
        val result = canPin(card, pinned.mapNotNull(WidgetEntity::toCard))
        if (result == PinResult.DONE) {
            val place = (pinned.maxOfOrNull { it.pinnedPosition } ?: -1) + 1
            dao.upsertWidgets(listOf(row.copy(pinned = true, pinnedPosition = place)))
        }
        result
    }

    fun unpin(key: CardKey) = edit(key) { it.copy(pinned = false) }

    private fun edit(key: CardKey, transform: (WidgetEntity) -> WidgetEntity) = change { rows ->
        rows.filter { it.isAt(key) }.map(transform)
    }

    private fun change(edited: (List<WidgetEntity>) -> List<WidgetEntity>) {
        scope.launch { writes.withLock { dao.upsertWidgets(edited(dao.widgetsOnce())) } }
    }

    private fun WidgetEntity.isAt(key: CardKey) = type == key.type.name && widgetId == key.widgetId
}
