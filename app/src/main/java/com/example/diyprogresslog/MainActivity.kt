package com.example.diyprogresslog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.diyprogresslog.data.ProjectDatabase
import com.example.diyprogresslog.data.ProjectEntity
import com.example.diyprogresslog.ui.theme.DIYProgressLogTheme
import com.example.diyprogresslog.data.ProjectRepository
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    private val projectViewModelFactory = viewModelFactory {
        initializer {
            val database = ProjectDatabase.getInstance(applicationContext)
            ProjectViewModel(ProjectRepository(applicationContext, database))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FollowUpWork.schedulePeriodic(applicationContext)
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
    val context = LocalContext.current.applicationContext
    val goBack: () -> Unit = { navController.popBackStack() }

    Scaffold { padding ->
        NavHost(
            navController = navController,
            startDestination = "projects",
            modifier = Modifier.padding(padding)
        ) {
            composable("projects") {
                val state by model.listState.collectAsStateWithLifecycle()
                ProjectListScreen(
                    state = state,
                    onAdd = {
                        model.resetSaveState()
                        navController.navigate("project-form/0") { launchSingleTop = true }
                    },
                    onFollowUps = {
                        model.resetFollowUpState()
                        FollowUpWork.refreshSoon(context)
                        navController.navigate("follow-ups") { launchSingleTop = true }
                    },
                    onOpen = { id ->
                        model.resetDeleteState()
                        navController.navigate("project/$id") { launchSingleTop = true }
                    }
                )
            }

            composable("follow-ups") {
                val state by model.listState.collectAsStateWithLifecycle()
                val action by model.followUpState.collectAsStateWithLifecycle()

                LaunchedEffect(action.succeeded) {
                    if (action.succeeded) model.resetFollowUpState()
                }

                BackHandler(enabled = action.isRunning) { }

                FollowUpsScreen(
                    state = state,
                    action = action,
                    onBack = goBack,
                    onReschedule = { id ->
                        model.resetSaveState()
                        navController.navigate("project-form/$id") { launchSingleTop = true }
                    },
                    onComplete = model::completeFollowUp
                )
            }

            composable(
                route = "project/{projectId}",
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val id = requireNotNull(entry.arguments).getLong("projectId")
                val action by model.deleteState.collectAsStateWithLifecycle()

                LaunchedEffect(action.succeeded) {
                    if (action.succeeded) {
                        if (navController.currentBackStackEntry?.id == entry.id) goBack()
                        model.resetDeleteState()
                    }
                }

                BackHandler(enabled = action.isLocked) { }
                if (action.isLocked) {
                    ProjectMessage("Deleting project…")
                } else {
                    ProjectContent(model, id, goBack) { project ->
                        ProjectDetailsScreen(
                            project = project,
                            deleteError = action.error,
                            onBack = goBack,
                            onEdit = {
                                model.resetSaveState()
                                navController.navigate("project-form/$id") { launchSingleTop = true }
                            },
                            onCamera = {
                                model.resetPhotoState()
                                navController.navigate("camera/$id") { launchSingleTop = true }
                            },
                            onDelete = { model.deleteProject(id) }
                        )
                    }
                }
            }

            composable(
                route = "camera/{projectId}",
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val id = requireNotNull(entry.arguments).getLong("projectId")
                val state by model.photoState.collectAsStateWithLifecycle()

                LaunchedEffect(state.succeeded) {
                    if (state.succeeded) {
                        FollowUpWork.refreshSoon(context)
                        if (navController.currentBackStackEntry?.id == entry.id) goBack()
                        model.resetPhotoState()
                    }
                }

                ProjectContent(model, id, goBack) {
                    ProgressCameraScreen(
                        state = state,
                        onCapture = { capture -> model.takePhoto(id, capture) },
                        onBack = goBack
                    )
                }
            }

            composable(
                route = "project-form/{projectId}",
                arguments = listOf(navArgument("projectId") { type = NavType.LongType })
            ) { entry ->
                val id = requireNotNull(entry.arguments).getLong("projectId")
                val state by model.saveState.collectAsStateWithLifecycle()

                LaunchedEffect(state.succeeded) {
                    if (state.succeeded) {
                        if (navController.currentBackStackEntry?.id == entry.id) goBack()
                        model.resetSaveState()
                    }
                }

                if (id == 0L) {
                    ProjectFormScreen(
                        project = null,
                        state = state,
                        onSave = { fields -> model.saveProject(null, fields) },
                        onCancel = goBack
                    )
                } else {
                    ProjectContent(model, id, goBack) { project ->
                        ProjectFormScreen(
                            project = project,
                            state = state,
                            onSave = { fields -> model.saveProject(id, fields) },
                            onCancel = goBack
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectContent(
    model: ProjectViewModel,
    id: Long,
    onBack: () -> Unit,
    content: @Composable (ProjectEntity) -> Unit
) {
    val projectFlow = remember(model, id) { model.observeProject(id) }
    val state = projectFlow.collectAsStateWithLifecycle(
        initialValue = ProjectDetailsState()
    ).value
    val project = state.project
    val error = state.error

    when {
        state.isLoading -> ProjectMessage("Loading project…", onBack)
        error != null -> ProjectMessage(error, onBack)
        project == null -> ProjectMessage("This project no longer exists.", onBack)
        else -> content(project)
    }
}
