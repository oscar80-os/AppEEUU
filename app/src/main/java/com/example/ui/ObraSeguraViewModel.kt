package com.example.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ObraSeguraRepository
import com.example.data.local.TrainingRecordEntity
import com.example.data.local.WorkerEntity
import com.example.data.model.AppSettings
import com.example.data.model.Course
import com.example.data.model.FontSizeOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CoursesUiState {
    data object Loading : CoursesUiState
    data class Success(val courses: List<Course>) : CoursesUiState
    data class Error(val message: String) : CoursesUiState
}

data class ActiveQuizResult(
    val courseId: String,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercent: Int,
    val passed: Boolean,
)

class ObraSeguraViewModel(
    private val repository: ObraSeguraRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings(isLoaded = false),
        )

    val allWorkers: StateFlow<List<WorkerEntity>> = repository.allWorkersFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val activeWorkers: StateFlow<List<WorkerEntity>> = repository.activeWorkersFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val records: StateFlow<List<TrainingRecordEntity>> = repository.allRecordsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _coursesState = MutableStateFlow<CoursesUiState>(CoursesUiState.Loading)
    val coursesState: StateFlow<CoursesUiState> = _coursesState.asStateFlow()

    private val _activeQuizResult = MutableStateFlow<ActiveQuizResult?>(null)
    val activeQuizResult: StateFlow<ActiveQuizResult?> = _activeQuizResult.asStateFlow()

    private val _supervisorUnlocked = MutableStateFlow(false)
    val supervisorUnlocked: StateFlow<Boolean> = _supervisorUnlocked.asStateFlow()

    init {
        loadCourses()
    }

    fun loadCourses(forceReload: Boolean = false) {
        viewModelScope.launch {
            _coursesState.value = CoursesUiState.Loading
            repository.loadCourses(forceReload)
                .onSuccess { list ->
                    _coursesState.value = CoursesUiState.Success(list)
                }
                .onFailure { error ->
                    _coursesState.value = CoursesUiState.Error(error.message ?: "")
                }
        }
    }

    fun getCourseFromCache(courseId: String): Course? =
        (coursesState.value as? CoursesUiState.Success)?.courses?.firstOrNull { it.id == courseId }

    fun setQuizResult(courseId: String, correctAnswers: Int, totalQuestions: Int) {
        val percent = if (totalQuestions > 0) ((correctAnswers * 100f) / totalQuestions).toInt() else 0
        _activeQuizResult.value = ActiveQuizResult(
            courseId = courseId,
            correctAnswers = correctAnswers,
            totalQuestions = totalQuestions,
            scorePercent = percent,
            passed = percent >= 80,
        )
    }

    fun clearQuizResult() {
        _activeQuizResult.value = null
    }

    fun completeOnboarding(companyName: String, languageCode: String, pin: String) {
        viewModelScope.launch {
            repository.completeOnboarding(companyName, languageCode, pin)
        }
    }

    fun setLanguage(languageCode: String) {
        viewModelScope.launch {
            repository.setLanguage(languageCode)
        }
    }

    fun setCompanyName(companyName: String) {
        viewModelScope.launch {
            repository.setCompanyName(companyName)
        }
    }

    fun setFontSize(option: FontSizeOption) {
        viewModelScope.launch {
            repository.setFontSize(option)
        }
    }

    fun setSupervisorPin(pin: String) {
        viewModelScope.launch {
            repository.setSupervisorPin(pin)
        }
    }

    fun verifyAndUnlockPin(candidatePin: String): Boolean {
        val storedHash = settings.value.supervisorPinHash
        val ok = repository.verifyPin(candidatePin, storedHash)
        if (ok) _supervisorUnlocked.value = true
        return ok
    }

    fun lockSupervisorArea() {
        _supervisorUnlocked.value = false
    }

    fun addWorker(fullName: String, trade: String, onAdded: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.addWorker(fullName, trade)
            onAdded(id)
        }
    }

    fun updateWorker(worker: WorkerEntity, fullName: String, trade: String) {
        viewModelScope.launch {
            repository.updateWorker(worker, fullName, trade)
        }
    }

    fun setWorkerArchived(workerId: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setWorkerArchived(workerId, archived)
        }
    }

    fun saveRecord(
        course: Course,
        selectedWorkers: List<WorkerEntity>,
        correctAnswers: Int,
        totalQuestions: Int,
        signatureBitmap: Bitmap,
        onSaved: (TrainingRecordEntity) -> Unit,
        onError: () -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveTrainingRecord(
                    course = course,
                    companyName = settings.value.companyName,
                    selectedWorkers = selectedWorkers,
                    correctAnswers = correctAnswers,
                    totalQuestions = totalQuestions,
                    signatureBitmap = signatureBitmap,
                )
            }.onSuccess(onSaved)
                .onFailure { onError() }
        }
    }

    fun eraseAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            val lang = settings.value.languageCode
            repository.eraseAllData(lang)
            _supervisorUnlocked.value = false
            _activeQuizResult.value = null
            onDone()
        }
    }

    class Factory(private val repository: ObraSeguraRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ObraSeguraViewModel(repository) as T
        }
    }
}
