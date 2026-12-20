package com.example.diyprogresslog

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.diyprogresslog.data.ProjectDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

internal const val DUE_COUNT_KEY = "follow_up_due_count"

class FollowUpWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        return try {
            val database = ProjectDatabase.getInstance(applicationContext)
            val dao = database.projectDao()

            val dueCount = database.withTransaction {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                dao.refreshDueFlags(today)
                dao.countDueFollowUps()
            }

            Result.success(workDataOf(DUE_COUNT_KEY to dueCount))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e("FollowUpWorker", "Could not check due follow-ups.", error)
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}

object FollowUpWork {
    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<FollowUpWorker>(
            1, TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "follow-up-periodic",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun refreshSoon(context: Context) {
        val request = OneTimeWorkRequestBuilder<FollowUpWorker>().build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "follow-up-refresh",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun runManualCheck(context: Context): UUID {
        val request = OneTimeWorkRequestBuilder<FollowUpWorker>().build()
        WorkManager.getInstance(context).enqueue(request)
        return request.id
    }
}