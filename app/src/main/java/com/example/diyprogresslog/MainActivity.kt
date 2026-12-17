package com.example.diyprogresslog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.diyprogresslog.data.ProjectDatabase
import com.example.diyprogresslog.ui.theme.DIYProgressLogTheme

class MainActivity : ComponentActivity() {
    private val projectViewModelFactory = viewModelFactory {
        initializer {
            val dao = ProjectDatabase.getInstance(applicationContext).projectDao()
            ProjectViewModel(dao)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DIYProgressLogTheme {
                val model = viewModel<ProjectViewModel>(factory = projectViewModelFactory)
                ProjectApp(model)
            }
        }
    }
}

@Composable
private fun ProjectApp(model: ProjectViewModel) {
    val navController = rememberNavController()

    Scaffold { padding ->
        NavHost(
            navController = navController,
            startDestination = "projects",
            modifier = Modifier.padding(padding)
        ) {
            composable("projects") {
                val state by model.listState.collectAsStateWithLifecycle()
                ProjectListScreen(state) {
                    model.resetSaveState()
                    navController.navigate("add") { launchSingleTop = true }
                }
            }

            composable("add") {
                val state by model.saveState.collectAsStateWithLifecycle()
                LaunchedEffect(state.saved) {
                    if (state.saved) {
                        model.resetSaveState()
                        navController.popBackStack()
                    }
                }
                AddProjectScreen(
                    state = state,
                    onSave = model::addProject,
                    onCancel = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun ProjectListScreen(state: ProjectListState, onAdd: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Project List", style = MaterialTheme.typography.headlineSmall) }
        item { Button(onClick = onAdd) { Text("Add project") } }

        when {
            state.isLoading -> item { Text("Loading projects…") }
            state.error != null -> item { Text(state.error) }
            state.projects.isEmpty() -> item { Text("No projects yet.") }
            else -> items(state.projects, key = { it.id }) { project ->
                Card(modifier = Modifier.fillMaxWidth()) {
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
private fun AddProjectScreen(
    state: ProjectSaveState,
    onSave: (String, String, String, String) -> Unit,
    onCancel: () -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var stage by rememberSaveable { mutableStateOf("") }
    var nextAction by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = state.isSaving) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Add Project", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !state.isSaving
        )
        OutlinedTextField(
            value = stage,
            onValueChange = { stage = it },
            label = { Text("Current stage") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !state.isSaving
        )
        OutlinedTextField(
            value = nextAction,
            onValueChange = { nextAction = it },
            label = { Text("Next action") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isSaving
        )
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Follow-up date") },
            supportingText = { Text("Optional. Use YYYY-MM-DD.") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !state.isSaving
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onSave(title, stage, nextAction, date) },
                enabled = !state.isSaving
            ) {
                Text(if (state.isSaving) "Saving…" else "Save")
            }
            TextButton(onClick = onCancel, enabled = !state.isSaving) {
                Text("Cancel")
            }
        }
    }
}