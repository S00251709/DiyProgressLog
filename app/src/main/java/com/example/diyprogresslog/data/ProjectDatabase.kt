package com.example.diyprogresslog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private val migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE ProjectEntity ADD COLUMN isFollowUpDue INTEGER NOT NULL DEFAULT 0"
        )
    }
}

@Database(
    entities = [ProjectEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ProjectDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        private var instance: ProjectDatabase? = null

        @Synchronized
        fun getInstance(context: Context): ProjectDatabase {
            return instance ?: Room.databaseBuilder(
                context.applicationContext,
                ProjectDatabase::class.java,
                "diy_progress_log.db"
            )
                .addMigrations(migration1To2)
                .build()
                .also { database -> instance = database }
        }
    }
}