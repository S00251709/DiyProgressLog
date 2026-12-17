package com.example.diyprogresslog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class],
    version = 1,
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
            ).build().also {database ->
                instance = database
            }
        }
    }
}