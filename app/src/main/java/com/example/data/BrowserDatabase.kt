package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        TabSnapshotEntity::class,
        MigrationStepProgressEntity::class,
        DownloadEntity::class,
        PinnedShortcutEntity::class,
        OfflinePageEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun tabSnapshotDao(): TabSnapshotDao
    abstract fun migrationProgressDao(): MigrationProgressDao
    abstract fun downloadDao(): DownloadDao
    abstract fun pinnedShortcutDao(): PinnedShortcutDao
    abstract fun offlinePageDao(): OfflinePageDao

    companion object {
        @Volatile
        private var instance: BrowserDatabase? = null

        fun getInstance(context: Context): BrowserDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "oxide_browser.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
        }
    }
}
