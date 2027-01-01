package com.fynks.tools.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The app's Room database: the saved-link library and the recent files.
 * Settings are not here; they live in DataStore (see SettingsStore).
 *
 * Schema export is off: the schema is small and versioned by
 * [LegacyMigration] and the tests, so there is no schema directory to keep.
 */
@Database(
    entities = [LinkEntity::class, RecentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ToolsDatabase : RoomDatabase() {

    abstract fun linkDao(): LinkDao
    abstract fun recentDao(): RecentDao

    companion object {
        @Volatile
        private var instance: ToolsDatabase? = null

        fun get(context: Context): ToolsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ToolsDatabase::class.java,
                    "tools.db"
                ).build().also { instance = it }
            }
    }
}
