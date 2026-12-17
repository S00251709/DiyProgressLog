package com.example.diyprogresslog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.diyprogresslog.data.ProjectDao
import com.example.diyprogresslog.data.ProjectEntity
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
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

data class ProjectSaveState(
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null
)

class ProjectViewModel(private val dao: ProjectDao) : ViewModel() {
    val listState = dao.observeAll()
        .map { projects -> ProjectListState(projects = projects, isLoading = false) }
        .catch {
            emit(ProjectListState(isLoading = false, error = "Could not load projects."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProjectListState()
        )

    private val _saveState = MutableStateFlow(ProjectSaveState())
    val saveState = _saveState.asStateFlow()

    fun resetSaveState() {
        _saveState.value = ProjectSaveState()
    }

    fun addProject(title: String, stage: String, nextAction: String, followUpDate: String) {
        if (_saveState.value.isSaving || _saveState.value.saved) return

        if (title.isBlank() || stage.isBlank() || nextAction.isBlank()) {
            _saveState.value = ProjectSaveState(error = "Enter a title, stage and next action.")
            return
        }

        val date = followUpDate.trim()
        if (date.isNotEmpty() && !isValidDate(date)) {
            _saveState.value = ProjectSaveState(error = "Enter a valid date in YYYY-MM-DD format.")
            return
        }

        _saveState.value = ProjectSaveState(isSaving = true)
        viewModelScope.launch {
            try {
                dao.insert(
                    ProjectEntity(
                        title = title.trim(),
                        currentStage = stage.trim(),
                        nextAction = nextAction.trim(),
                        followUpDate = date.ifEmpty { null }
                    )
                )
                _saveState.value = ProjectSaveState(saved = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _saveState.value = ProjectSaveState(error = "Could not save the project. Try again.")
            }
        }
    }

    private fun isValidDate(value: String): Boolean {
        if (!value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) return false
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }
        return format.parse(value, ParsePosition(0)) != null
    }
}