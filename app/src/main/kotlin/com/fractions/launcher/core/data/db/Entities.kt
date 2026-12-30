package com.fractions.launcher.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** `userSerial` is the serial number of the Android user profile (work profile support). */
@Entity(tableName = "drawers")
data class DrawerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val position: Int,
    val open: Boolean = false,
    val locked: Boolean = false,
    val sortAlphabetically: Boolean = false,
    /** The drawer "New", which always stays last. */
    val isNew: Boolean = false,
)

@Entity(
    tableName = "tiles",
    foreignKeys = [ForeignKey(DrawerEntity::class, ["id"], ["drawerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("drawerId"), Index(value = ["drawerId", "packageName", "className", "userSerial"], unique = true)],
)
data class TileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val drawerId: Long,
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val label: String,
    val position: Int,
    val isNew: Boolean = false,
)

/** Look and lock of an app, shared by all its tiles. */
@Entity(tableName = "app_prefs", primaryKeys = ["packageName", "userSerial"])
data class AppPrefsEntity(
    val packageName: String,
    val userSerial: Long,
    val style: String = "CLASSIC",
    val locked: Boolean = false,
    val muted: Boolean = false,
    /** File name in the app's private icon folder, or a reference into an icon pack. */
    val customIcon: String? = null,
)

@Entity(tableName = "dock_items", primaryKeys = ["packageName", "className", "userSerial"])
data class DockItemEntity(
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val position: Int,
)

@Entity(tableName = "hidden_apps", primaryKeys = ["packageName", "userSerial"])
data class HiddenAppEntity(val packageName: String, val userSerial: Long)

@Entity(tableName = "usage_daily", primaryKeys = ["packageName", "epochDay"])
data class UsageDailyEntity(val packageName: String, val epochDay: Long, val millis: Long)

@Entity(tableName = "usage_limits")
data class UsageLimitEntity(
    @PrimaryKey val packageName: String,
    val minutes: Int,
    val snoozedUntil: Long? = null,
    /** Day on which the five-minute warning was last shown. */
    val warnedEpochDay: Long? = null,
)

@Entity(tableName = "widgets", primaryKeys = ["type", "widgetId"])
data class WidgetEntity(
    /** WEATHER, CALCULATOR, MEDIA, CONVERTER, NOTES or HOSTED. */
    val type: String,
    /** The system's widget id for hosted widgets, 0 for our own cards. */
    val widgetId: Int,
    val label: String,
    val position: Int,
    val expanded: Boolean = true,
    /** Content height in dp, null for the natural height. */
    val heightDp: Int? = null,
    val pinned: Boolean = false,
    val pinnedPosition: Int = 0,
    val pinnedHeightDp: Int? = null,
    /** Component of the provider, for hosted widgets. */
    val provider: String? = null,
    /** Shape of a hosted widget in grid cells. 0 in rows from before the grid, which have a [heightDp] instead. */
    @ColumnInfo(defaultValue = "0") val columns: Int = 0,
    @ColumnInfo(defaultValue = "0") val rows: Int = 0,
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "threads", indices = [Index("lastTime"), Index("mergedInto")])
data class ThreadEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val userSerial: Long,
    val title: String,
    /** Name given by the user, which wins over [title]. */
    val customTitle: String? = null,
    val isGroup: Boolean,
    /** File name of the avatar in the app's private folder. */
    val image: String? = null,
    val lastTime: Long,
    val read: Boolean = false,
    val muted: Boolean = false,
    val pinnedAt: Long? = null,
    val archived: Boolean = false,
    val mergedInto: String? = null,
    /** Time of the newest message ever seen here. Unlike [lastTime] it never goes back. */
    val seenUntil: Long = 0,
)

/** A chat the user removed. Chat apps send their history again, and nothing up to [until] may come back. */
@Entity(tableName = "removed_threads")
data class RemovedThreadEntity(@PrimaryKey val id: String, val until: Long)

@Entity(
    tableName = "messages",
    foreignKeys = [ForeignKey(ThreadEntity::class, ["id"], ["threadId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["threadId", "time"])],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: String,
    val sender: String?,
    val text: String,
    val time: Long,
    val fromMe: Boolean,
    /** Kept so that the message is recognised when its notification repeats it. [text] is only a fingerprint then. */
    val deleted: Boolean = false,
)

@Entity(tableName = "tags")
data class TagEntity(@PrimaryKey val label: String, val emoji: String, @ColumnInfo(defaultValue = "0") val createdAt: Long = 0)

@Entity(
    tableName = "thread_tags",
    primaryKeys = ["label", "threadId"],
    foreignKeys = [
        ForeignKey(TagEntity::class, ["label"], ["label"], onDelete = ForeignKey.CASCADE, onUpdate = ForeignKey.CASCADE),
        ForeignKey(ThreadEntity::class, ["id"], ["threadId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("threadId")],
)
data class ThreadTagEntity(val label: String, val threadId: String)

/** Last good answer of a web service, so that cards work offline. */
@Entity(tableName = "web_cache")
data class WebCacheEntity(@PrimaryKey val key: String, val json: String, val savedAt: Long)
