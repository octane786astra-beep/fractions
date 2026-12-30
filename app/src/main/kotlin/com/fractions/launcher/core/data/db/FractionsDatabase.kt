package com.fractions.launcher.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DrawerEntity::class, TileEntity::class, AppPrefsEntity::class, DockItemEntity::class, HiddenAppEntity::class,
        UsageDailyEntity::class, UsageLimitEntity::class, WidgetEntity::class, NoteEntity::class,
        ThreadEntity::class, MessageEntity::class, TagEntity::class, ThreadTagEntity::class, WebCacheEntity::class,
        RemovedThreadEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class FractionsDatabase : RoomDatabase() {
    abstract fun tiles(): TilesDao
    abstract fun usage(): UsageDao
    abstract fun root(): RootDao
    abstract fun conversations(): ConversationsDao
    abstract fun webCache(): WebCacheDao
}

/** Hosted widgets got a shape. */
internal val Migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE widgets ADD COLUMN `columns` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE widgets ADD COLUMN `rows` INTEGER NOT NULL DEFAULT 0")
    }
}
