package com.example.diyprogresslog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.diyprogresslog.data.ProjectRepository
import java.io.File
import com.example.diyprogresslog.data.ProjectEntity
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProjectListState(
    val projects: List<ProjectEntity> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

data class ProjectDetailsState(
    val project: ProjectEntity? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

data class ProjectFields(
    val title: String,
    val currentStage: String,
    val nextAction: String,
    val followUpDate: String
)

data class ProjectActionState(
    val isRunning: Boolean = false,
    val succeeded: Boolean = false,
    val error: String? = null
) {
    val isLocked: Boolean
        get() = isRunning || succeeded
}

class ProjectViewModel(private val repository: ProjectRepository) : ViewModel() {
    val listState = repository.observeAll()
        .map { projects -> ProjectListState(projects = projects, isLoading = false) }
        .catch {
            emit(ProjectListState(isLoading = false, error = "Could not load projects."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProjectListState()
        )

    private val _saveState = MutableStateFlow(ProjectActionState())
    val saveState = _saveState.asStateFlow()

    private val _deleteState = MutableStateFlow(ProjectActionState())
    val deleteState = _deleteState.asStateFlow()

    private val _photoState = MutableStateFlow(ProjectActionState())
    val photoState = _photoState.asStateFlow()

    private val _followUpState = MutableStateFlow(ProjectActionState())
    val followUpState = _followUpState.asStateFlow()

    fun observeProject(id: Long): Flow<ProjectDetailsState> =
        repository.observeById(id)
            .map { project -> ProjectDetailsState(project = project, isLoading = false) }
            .catch {
                emit(ProjectDetailsState(isLoading = false, error = "Could not load this project."))
            }

    fun resetSaveState() {
        _saveState.value = ProjectActionState()
    }

    fun resetDeleteState() {
        _deleteState.value = ProjectActionState()
    }

    fun saveProject(id: Long?, fields: ProjectFields) {
        if (_saveState.value.isLocked) return

        val title = fields.title.trim()
        val stage = fields.currentStage.trim()
        val nextAction = fields.nextAction.trim()

        if (title.isEmpty() || stage.isEmpty() || nextAction.isEmpty()) {
            _saveState.value = ProjectActionState(error = "Enter a title, stage and next action.")
            return
        }

        val date = fields.followUpDate.trim()
        if (date.isNotEmpty() && !isValidDate(date)) {
            _saveState.value = ProjectActionState(error = "Enter a valid date in YYYY-MM-DD format.")
            return
        }

        val followUpDate = date.ifEmpty { null }

        writeProject(_saveState, "Could not save the project. Try again.") {
            if (id == null) {
                repository.insert(
                    ProjectEntity(
                        title = title,
                        currentStage = stage,
                        nextAction = nextAction,
                        followUpDate = followUpDate
                    )
                )
                true
            } else {
                repository.updateDetails(id, title, stage, nextAction, followUpDate) == 1
            }
        }
    }

    fun deleteProject(id: Long) {
        writeProject(_deleteState, "Could not delete the project. Try again.") {
            repository.deleteProject(id)
        }
    }


    fun resetPhotoState() {
        _photoState.value = ProjectActionState()
    }

    fun takePhoto(id: Long, capture: suspend (File) -> Unit) {
        writeProject(_photoState, "Could not capture or save the photo. Try again.") {
            repository.takeProjectPhoto(id, capture)
        }
    }

    fun resetFollowUpState() {
        _followUpState.value = ProjectActionState()
    }

    fun completeFollowUp(id: Long, expectedDate: String) {
        writeProject(
            state = _followUpState,
            failureMessage = "Could not complete the follow-up. Try again.",
            missingMessage = "This follow-up has already changed or been completed."
        ) {
            repository.completeFollowUp(id, expectedDate) == 1
        }
    }

    private fun writeProject(
        state: MutableStateFlow<ProjectActionState>,
        failureMessage: String,
        missingMessage: String = "This project no longer exists",
        operation: suspend () -> Boolean
    ) {
        if (state.value.isLocked) return

        state.value = ProjectActionState(isRunning = true)
        viewModelScope.launch {
            try {
                state.value = if (operation()) {
                    ProjectActionState(succeeded = true)
                } else {
                    ProjectActionState(error = missingMessage)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                state.value = ProjectActionState(error = failureMessage)
            }
        }
    }

    private fun isValidDate(value: String): Boolean {
        if (!value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) return false

        val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
        }
        return format.parse(value, ParsePosition(0)) != null
    }
}
