package com.example.diyprogresslog.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class ProjectRepository(context: Context, private val database: ProjectDatabase) {
    private val appContext = context.applicationContext
    private val dao = database.projectDao()

    fun observeAll(): Flow<List<ProjectEntity>> = dao.observeAll()

    fun observeById(id: Long): Flow<ProjectEntity?> = dao.observeById(id)

    suspend fun insert(project: ProjectEntity): Long = dao.insert(project)

    suspend fun updateDetails(
        id: Long,
        title: String,
        currentStage: String,
        nextAction: String,
        followUpDate: String?
    ): Int = dao.updateDetails(id, title, currentStage, nextAction, followUpDate)

    suspend fun completeFollowUp(id: Long, expectedDate: String): Int =
        dao.completeFollowUp(id, expectedDate)

    suspend fun deleteProject(id: Long): Boolean {
        currentCoroutineContext().ensureActive()

        return withContext(Dispatchers.IO + NonCancellable) {
            val deleted = database.withTransaction {
                val project = dao.findById(id) ?: return@withTransaction null
                if (dao.deleteById(id) == 1) project else null
            } ?: return@withContext false

            removePhoto(deleted.photoPath)
            true
        }
    }

    suspend fun takeProjectPhoto(id: Long, capture: suspend (File) -> Unit): Boolean {
        val directory = projectPhotoDirectory(appContext)
        val candidate = File(directory, "${UUID.randomUUID()}.jpg")
        var attached = false

        try {
            withContext(Dispatchers.IO) {
                if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
                    throw IOException("Could not create the project photo directory.")
                }
            }

            withTimeoutOrNull(12_000L) {
                capture(candidate)
            } ?: throw IOException("Camera capture timed out.")

            currentCoroutineContext().ensureActive()

            return withContext(Dispatchers.IO + NonCancellable) {
                if (!candidate.isFile || candidate.length() == 0L) {
                    throw IOException("Camera did not save a project photo.")
                }

                val previous = database.withTransaction {
                    val project = dao.findById(id) ?: return@withTransaction null
                    if (dao.updatePhotoPath(id, candidate.name) == 1) project else null
                } ?: return@withContext false

                attached = true
                removePhoto(previous.photoPath)
                true
            }
        } finally {
            if (!attached) {
                withContext(Dispatchers.IO + NonCancellable) {
                    deleteProjectPhotoFile(candidate)
                }
            }
        }
    }

    private fun removePhoto(photoPath: String?) {
        val file = photoPath?.let { projectPhotoFile(appContext, it) } ?: return
        deleteProjectPhotoFile(file)
    }
}

private val projectPhotoName = Regex("[0-9a-f-]{36}\\.jpg")

private fun projectPhotoDirectory(context: Context): File =
    File(context.filesDir, "project-photos")

internal fun projectPhotoFile(context: Context, photoPath: String): File? {
    if (!projectPhotoName.matches(photoPath)) return null
    return File(projectPhotoDirectory(context), photoPath)
}

private fun deleteProjectPhotoFile(file: File) {
    try {
        if (!file.delete() && file.exists()) {
            Log.w("ProjectRepository", "Could not remove a project photo.")
        }
    } catch (error: SecurityException) {
        Log.w("ProjectRepository", "Could not remove a project photo.", error)
    }
}