package com.example.diyprogresslog.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val currentStage: String,
    val nextAction: String,
    val followUpDate: String? = null,
    val photoPath: String? = null,
    @ColumnInfo(defaultValue = "0")
    val isFollowUpDue: Boolean = false
)