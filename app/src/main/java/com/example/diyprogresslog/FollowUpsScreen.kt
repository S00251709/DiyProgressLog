package com.example.diyprogresslog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FollowUpsScreen(
    state: ProjectListState,
    action: ProjectActionState,
    onBack: () -> Unit,
    onReschedule: (Long) -> Unit,
    onComplete: (Long, String) -> Unit
) {
    val scheduledProjects = remember(state.projects) {
        state.projects.mapNotNull { project ->
            project.followUpDate?.let { date -> project to date }
        }.sortedBy { (_, date) -> date }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                TextButton(onClick = onBack, enabled = !action.isLocked) {
                    Text("Back to projects")
                }
                Text("Follow-Ups", style = MaterialTheme.typography.headlineSmall)
                FollowUpCheck()
            }
        }

        if (action.isRunning) {
            item { Text("Completing follow-up…") }
        }
        action.error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }

        when {
            state.isLoading -> item { Text("Loading follow-ups…") }
            state.error != null -> item { Text(state.error) }
            scheduledProjects.isEmpty() -> item { Text("No follow-ups scheduled.") }
            else -> items(scheduledProjects, key = { (project, _) -> project.id }) { (project, date) ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(project.title, style = MaterialTheme.typography.titleMedium)
                        Text("Follow up on $date")
                        if (project.isFollowUpDue) {
                            Text(
                                "Due",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(project.nextAction)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { onReschedule(project.id) },
                                enabled = !action.isLocked
                            ) {
                                Text("Reschedule")
                            }
                            Button(
                                onClick = { onComplete(project.id, date) },
                                enabled = !action.isLocked
                            ) {
                                Text("Complete")
                            }
                        }
                    }
                }
            }
        }
    }
}