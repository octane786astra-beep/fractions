package com.fractions.launcher.core.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class DrawerWithTiles(
    @Embedded val drawer: DrawerEntity,
    @Relation(parentColumn = "id", entityColumn = "drawerId") val tiles: List<TileEntity>,
)

@Dao
interface TilesDao {
    @Transaction
    @Query("SELECT * FROM drawers ORDER BY isNew, position")
    fun drawers(): Flow<List<DrawerWithTiles>>

    @Transaction
    @Query("SELECT * FROM drawers ORDER BY isNew, position")
    suspend fun drawersOnce(): List<DrawerWithTiles>

    @Query("SELECT * FROM drawers WHERE isNew = 1 LIMIT 1")
    suspend fun newDrawer(): DrawerEntity?

    @Insert suspend fun insertDrawer(drawer: DrawerEntity): Long
    @Update suspend fun updateDrawers(drawers: List<DrawerEntity>)
    @Query("UPDATE drawers SET label = :label WHERE id = :id") suspend fun renameDrawer(id: Long, label: String)
    @Query("UPDATE drawers SET open = :open WHERE id = :id") suspend fun setOpen(id: Long, open: Boolean)
    @Query("UPDATE drawers SET open = :open") suspend fun setAllOpen(open: Boolean)
    @Query("UPDATE drawers SET open = (id IN (:ids))") suspend fun setOpenExactly(ids: List<Long>)
    @Query("UPDATE drawers SET locked = :locked WHERE id = :id") suspend fun setDrawerLocked(id: Long, locked: Boolean)
    @Query("UPDATE drawers SET sortAlphabetically = :sort WHERE id = :id") suspend fun setSorted(id: Long, sort: Boolean)
    @Query("DELETE FROM drawers WHERE id = :id") suspend fun deleteDrawer(id: Long)
    @Query("DELETE FROM drawers") suspend fun deleteAllDrawers()

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTiles(tiles: List<TileEntity>)
    @Update(onConflict = OnConflictStrategy.IGNORE) suspend fun updateTiles(tiles: List<TileEntity>)
    @Query("DELETE FROM tiles WHERE id IN (:ids)") suspend fun deleteTiles(ids: List<Long>)
    @Query("DELETE FROM tiles WHERE packageName = :packageName AND userSerial = :userSerial")
    suspend fun deleteTilesOf(packageName: String, userSerial: Long)

    @Query("SELECT * FROM dock_items ORDER BY position") fun dock(): Flow<List<DockItemEntity>>
    @Query("SELECT * FROM dock_items ORDER BY position") suspend fun dockOnce(): List<DockItemEntity>
    @Upsert suspend fun upsertDock(items: List<DockItemEntity>)
    @Query("DELETE FROM dock_items WHERE packageName = :packageName AND className = :className AND userSerial = :userSerial")
    suspend fun deleteDock(packageName: String, className: String, userSerial: Long)
    @Query("DELETE FROM dock_items") suspend fun clearDock()

    @Query("SELECT * FROM hidden_apps") fun hidden(): Flow<List<HiddenAppEntity>>
    @Upsert suspend fun hide(app: HiddenAppEntity)
    @Query("DELETE FROM hidden_apps WHERE packageName = :packageName AND userSerial = :userSerial")
    suspend fun unhide(packageName: String, userSerial: Long)
    @Query("DELETE FROM hidden_apps") suspend fun clearHidden()

    @Query("SELECT * FROM app_prefs") fun appPrefs(): Flow<List<AppPrefsEntity>>
    @Query("SELECT * FROM app_prefs WHERE packageName = :packageName AND userSerial = :userSerial")
    suspend fun appPrefs(packageName: String, userSerial: Long): AppPrefsEntity?
    @Upsert suspend fun upsertAppPrefs(prefs: AppPrefsEntity)
}

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_limits") fun limits(): Flow<List<UsageLimitEntity>>
    @Query("SELECT * FROM usage_limits WHERE packageName = :packageName") suspend fun limit(packageName: String): UsageLimitEntity?
    @Upsert suspend fun upsertLimit(limit: UsageLimitEntity)
    @Query("DELETE FROM usage_limits WHERE packageName = :packageName") suspend fun deleteLimit(packageName: String)

    @Upsert suspend fun upsertDaily(rows: List<UsageDailyEntity>)
    @Query("SELECT * FROM usage_daily WHERE epochDay BETWEEN :fromDay AND :toDay") suspend fun daily(fromDay: Long, toDay: Long): List<UsageDailyEntity>
    @Query("SELECT * FROM usage_daily WHERE packageName = :packageName AND epochDay BETWEEN :fromDay AND :toDay")
    suspend fun dailyOf(packageName: String, fromDay: Long, toDay: Long): List<UsageDailyEntity>
}

@Dao
interface RootDao {
    @Query("SELECT * FROM widgets ORDER BY position") fun widgets(): Flow<List<WidgetEntity>>
    @Query("SELECT * FROM widgets ORDER BY position") suspend fun widgetsOnce(): List<WidgetEntity>
    @Query("SELECT * FROM widgets WHERE pinned = 1 ORDER BY pinnedPosition") fun pinned(): Flow<List<WidgetEntity>>
    @Upsert suspend fun upsertWidgets(widgets: List<WidgetEntity>)
    @Query("DELETE FROM widgets WHERE type = :type AND widgetId = :widgetId") suspend fun deleteWidget(type: String, widgetId: Int)

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC") fun notes(): Flow<List<NoteEntity>>
    @Query("SELECT * FROM notes WHERE id = :id") suspend fun note(id: Long): NoteEntity?
    @Upsert suspend fun upsertNote(note: NoteEntity): Long
    @Query("DELETE FROM notes WHERE id = :id") suspend fun deleteNote(id: Long)
}

data class ThreadRow(
    @Embedded val thread: ThreadEntity,
    val lastText: String?,
    val lastFromMe: Boolean?,
    val lastSender: String?,
)

@Dao
interface ConversationsDao {
    @Query(
        """
        SELECT t.*, m.text AS lastText, m.fromMe AS lastFromMe, m.sender AS lastSender FROM threads t
        LEFT JOIN messages m ON m.id = (SELECT id FROM messages WHERE threadId = t.id AND deleted = 0 ORDER BY time DESC, id DESC LIMIT 1)
        ORDER BY t.lastTime DESC
        """,
    )
    fun threads(): Flow<List<ThreadRow>>

    @Query("SELECT * FROM threads WHERE id = :id") fun thread(id: String): Flow<ThreadEntity?>
    @Query("SELECT * FROM threads WHERE id = :id") suspend fun threadOnce(id: String): ThreadEntity?
    @Query("SELECT * FROM threads WHERE mergedInto = :id") suspend fun mergedInto(id: String): List<ThreadEntity>
    @Upsert suspend fun upsertThread(thread: ThreadEntity)
    @Update suspend fun updateThreads(threads: List<ThreadEntity>)
    @Query("DELETE FROM threads WHERE id IN (:ids)") suspend fun deleteThreads(ids: List<String>)
    @Query("UPDATE threads SET read = :read WHERE id IN (:ids)") suspend fun setRead(ids: List<String>, read: Boolean)

    @Upsert suspend fun upsertRemoved(threads: List<RemovedThreadEntity>)
    @Query("SELECT until FROM removed_threads WHERE id = :id") suspend fun removedUntil(id: String): Long?

    @Query("SELECT * FROM messages WHERE threadId IN (:threadIds) AND deleted = 0 ORDER BY time, id")
    fun messages(threadIds: List<String>): Flow<List<MessageEntity>>
    /** Includes deleted messages, which must stay known. */
    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY time DESC, id DESC LIMIT :limit")
    suspend fun latestMessages(threadId: String, limit: Int): List<MessageEntity>
    @Insert suspend fun insertMessages(messages: List<MessageEntity>)
    @Query("SELECT * FROM messages WHERE id = :id") suspend fun messageOnce(id: Long): MessageEntity?
    @Update suspend fun updateMessage(message: MessageEntity)
    /** Back to the newest message that is left. Without one, the time stays. */
    @Query(
        """
        UPDATE threads SET lastTime = COALESCE((SELECT MAX(time) FROM messages WHERE threadId = threads.id AND deleted = 0), lastTime)
        WHERE id = :threadId
        """,
    )
    suspend fun refreshLastTime(threadId: String)
    /** [query] must have %, _ and ! escaped with !. */
    @Query("SELECT DISTINCT threadId FROM messages WHERE deleted = 0 AND text LIKE '%' || :query || '%' ESCAPE '!'")
    suspend fun threadsWithText(query: String): List<String>

    @Query("SELECT * FROM tags ORDER BY createdAt") fun tags(): Flow<List<TagEntity>>
    @Query("SELECT * FROM thread_tags") fun threadTags(): Flow<List<ThreadTagEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTag(tag: TagEntity): Long
    @Query("UPDATE tags SET label = :newLabel, emoji = :emoji WHERE label = :label") suspend fun updateTag(label: String, newLabel: String, emoji: String)
    @Query("DELETE FROM tags WHERE label = :label") suspend fun deleteTag(label: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addThreadTags(tags: List<ThreadTagEntity>)
    @Query("DELETE FROM thread_tags WHERE label = :label AND threadId IN (:threadIds)")
    suspend fun removeThreadTag(label: String, threadIds: List<String>)
}

@Dao
interface WebCacheDao {
    @Query("SELECT * FROM web_cache WHERE `key` = :key") suspend fun get(key: String): WebCacheEntity?
    @Query("SELECT * FROM web_cache WHERE `key` = :key") fun observe(key: String): Flow<WebCacheEntity?>
    @Upsert suspend fun put(entry: WebCacheEntity)
    @Query("DELETE FROM web_cache WHERE `key` = :key") suspend fun delete(key: String)
}
