package com.example.diyprogresslog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Insert
    suspend fun insert(projectEntity: ProjectEntity): Long

    @Query("SELECT * FROM ProjectEntity ORDER BY title ASC")
    fun observeAll(): Flow<List<ProjectEntity>>
}