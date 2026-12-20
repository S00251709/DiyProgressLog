package com.example.diyprogresslog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.diyprogresslog.data.ProjectEntity

@Composable
fun ProjectListScreen(
    state: ProjectListState,
    onAdd: () -> Unit,
    onFollowUps: () -> Unit,
    onOpen: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Project List", style = MaterialTheme.typography.headlineSmall) }
        item { TextButton(onClick = onFollowUps) { Text("Follow-Ups")} }
        item { Button(onClick = onAdd) { Text("Add project") } }

        when {
            state.isLoading -> item { Text("Loading projects…") }
            state.error != null -> item { Text(state.error) }
            state.projects.isEmpty() -> item { Text("No projects yet.") }
            else -> items(state.projects, key = { it.id }) { project ->
                Card(
                    onClick = { onOpen(project.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(project.title, style = MaterialTheme.typography.titleMedium)
                        Text(project.currentStage)
                        Text(project.nextAction)
                        project.followUpDate?.let { Text("Follow up on $it") }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectDetailsScreen(
    project: ProjectEntity,
    deleteError: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCamera: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteConfirmation by rememberSaveable(project.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Project Details", style = MaterialTheme.typography.headlineSmall)
        Text(project.title, style = MaterialTheme.typography.titleLarge)
        ProjectDetailField("Current stage", project.currentStage)
        ProjectDetailField("Next action", project.nextAction)
        ProjectDetailField("Follow-up date", project.followUpDate ?: "None scheduled")
        val photoPath = project.photoPath
        if (photoPath == null) {
            Text("No progress photo yet.")
        } else {
            ProjectPhoto(photoPath)
        }

        Button(onClick = onCamera) {
            Text(if (photoPath == null) "Take progress photo" else "Replace progress photo")
        }
        deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onEdit) { Text("Edit") }
            TextButton(onClick = { showDeleteConfirmation = true }) { Text("Delete") }
            TextButton(onClick = onBack) { Text("Back") }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete project?") },
            text = { Text("Remove ${project.title} from your project list?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    onDelete()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProjectDetailField(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun ProjectFormScreen(
    project: ProjectEntity?,
    state: ProjectActionState,
    onSave: (ProjectFields) -> Unit,
    onCancel: () -> Unit
) {
    val projectId = project?.id
    var title by rememberSaveable(projectId) { mutableStateOf(project?.title.orEmpty()) }
    var stage by rememberSaveable(projectId) { mutableStateOf(project?.currentStage.orEmpty()) }
    var nextAction by rememberSaveable(projectId) { mutableStateOf(project?.nextAction.orEmpty()) }
    var date by rememberSaveable(projectId) { mutableStateOf(project?.followUpDate.orEmpty()) }

    BackHandler(enabled = state.isLocked) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (project == null) "Add Project" else "Edit Project",
            style = MaterialTheme.typography.headlineSmall
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !state.isLocked
        )
        OutlinedTextField(
            value = stage,
            onValueChange = { stage = it },
            label = { Text("Current stage") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !state.isLocked
        )
        OutlinedTextField(
            value = nextAction,
            onValueChange = { nextAction = it },
            label = { Text("Next action") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLocked
        )
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Follow-up date") },
            supportingText = { Text("Optional. Use YYYY-MM-DD.") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !state.isLocked
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onSave(ProjectFields(title, stage, nextAction, date)) },
                enabled = !state.isLocked
            ) {
                Text(if (state.isRunning) "Saving…" else "Save")
            }
            TextButton(onClick = onCancel, enabled = !state.isLocked) {
                Text("Cancel")
            }
        }
    }
}

@Composable
fun ProjectMessage(message: String, onBack: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(message)
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("Back") }
        }
    }
}

