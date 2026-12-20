package com.example.diyprogresslog

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.UUID
import kotlinx.coroutines.flow.flowOf

@Composable
fun FollowUpCheck() {
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { WorkManager.getInstance(context) }
    var requestId by rememberSaveable { mutableStateOf<String?>(null) }

    val updates = remember(manager, requestId) {
        val id = requestId
        if (id == null) {
            flowOf<WorkInfo?>(null)
        } else {
            manager.getWorkInfoByIdFlow(UUID.fromString(id))
        }
    }

    val latest by updates.collectAsStateWithLifecycle(initialValue = null)
    val info = latest?.takeIf { it.id.toString() == requestId }
    val checking = requestId != null && info?.state?.isFinished != true

    Column {
        Button(
            enabled = !checking,
            onClick = {
                requestId = FollowUpWork.runManualCheck(context).toString()
            }
        ) {
            Text("Check due follow-ups")
        }

        when (info?.state) {
            WorkInfo.State.SUCCEEDED -> {
                val count = info.outputData.getInt(DUE_COUNT_KEY, 0)
                Text("Check complete. $count due.")
            }
            WorkInfo.State.RUNNING -> Text("Checking follow-ups…")
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> Text("Check queued…")
            WorkInfo.State.FAILED -> Text("Due check failed. Try again.")
            WorkInfo.State.CANCELLED -> Text("Due check was cancelled.")
            null -> if (checking) Text("Check queued…")
        }
    }
}