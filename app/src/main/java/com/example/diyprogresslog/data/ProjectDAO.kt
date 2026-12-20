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

    @Query("SELECT * FROM ProjectEntity WHERE id = :id")
    fun observeById(id: Long): Flow<ProjectEntity?>

    @Query(
        """
            UPDATE ProjectEntity
            SET title = :title,
                currentStage = :currentStage,
                nextAction = :nextAction,
                isFollowUpDue = CASE
                WHEN followUpDate IS :followUpDate THEN isFollowUpDue
                ELSE 0
                END,
                followUpDate = :followUpDate
            WHERE id = :id
        """
    )
    suspend fun updateDetails(
        id: Long,
        title: String,
        currentStage: String,
        nextAction: String,
        followUpDate: String?
    ): Int

    @Query("SELECT * FROM ProjectEntity WHERE id = :id")
    suspend fun findById(id: Long): ProjectEntity?

    @Query("UPDATE ProjectEntity SET photoPath = :photoPath WHERE id = :id")
    suspend fun updatePhotoPath(id: Long, photoPath: String): Int

    @Query(
        """
        UPDATE ProjectEntity
        SET followUpDate = NULL, isFollowUpDue = 0
        WHERE id = :id AND followUpDate = :expectedDate
        """
    )
    suspend fun completeFollowUp(id: Long, expectedDate: String): Int

    @Query("DELETE FROM ProjectEntity WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query(
        """
        UPDATE ProjectEntity
        SET isFollowUpDue = CASE
            WHEN followUpDate IS NOT NULL AND followUpDate <= :today THEN 1
            ELSE 0
        END
        WHERE isFollowUpDue <> CASE
            WHEN followUpDate IS NOT NULL AND followUpDate <= :today THEN 1
            ELSE 0
        END
        """
    )
    suspend fun refreshDueFlags(today: String): Int

    @Query("SELECT COUNT(*) FROM ProjectEntity WHERE isFollowUpDue = 1")
    suspend fun countDueFollowUps(): Int
}
