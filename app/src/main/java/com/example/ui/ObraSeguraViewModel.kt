package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ObraSeguraRepository
import com.example.data.ParticipantDraftInput
import com.example.data.local.SessionWithParticipants
import com.example.data.local.WorkerEntity
import com.example.data.model.AppSettings
import com.example.data.model.Course
import com.example.data.model.FontSizeOption
import com.example.data.model.ParticipantStatus
import com.example.util.TrainingLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface CoursesUiState {
    data object Loading : CoursesUiState
    data class Success(val courses: List<Course>) : CoursesUiState
    data class Error(val message: String) : CoursesUiState
}

data class ActiveParticipantEntry(
    val workerId: Long,
    val workerName: String,
    val workerTrade: String,
    val quizCompleted: Boolean = false,
    val correctAnswers: Int = 0,
    val totalQuestions: Int = 0,
    val scorePercent: Int = 0,
    val status: ParticipantStatus = ParticipantStatus.ATTENDED_ONLY,
    val signaturePath: String = "",
    val signedAtMillis: Long = 0L,
    val finished: Boolean = false,
)

data class ActiveSessionDraft(
    val sessionUuid: String = UUID.randomUUID().toString(),
    val courseId: String = "",
    val jobSite: String = "",
    val talkLanguage: String = "es",
    val currentWorkerIndex: Int = 0,
    val participants: List<ActiveParticipantEntry> = emptyList(),
    val savedSessionId: Long? = null,
) {
    val currentWorker: ActiveParticipantEntry?
        get() = participants.getOrNull(currentWorkerIndex)
    val allFinished: Boolean
        get() = participants.isNotEmpty() && participants.all { it.finished }
}

class ObraSeguraViewModel(
    application: Application,
    private val repository: ObraSeguraRepository,
) : AndroidViewModel(application) {

    private val draftFile = File(application.filesDir, "active_session_draft.json")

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

    val sessions: StateFlow<List<SessionWithParticipants>> = repository.allSessionsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _coursesState = MutableStateFlow<CoursesUiState>(CoursesUiState.Loading)
    val coursesState: StateFlow<CoursesUiState> = _coursesState.asStateFlow()

    private val _sessionDraft = MutableStateFlow<ActiveSessionDraft?>(null)
    val sessionDraft: StateFlow<ActiveSessionDraft?> = _sessionDraft.asStateFlow()

    private val _lastSavedSession = MutableStateFlow<SessionWithParticipants?>(null)
    val lastSavedSession: StateFlow<SessionWithParticipants?> = _lastSavedSession.asStateFlow()

    private val _supervisorUnlocked = MutableStateFlow(false)
    val supervisorUnlocked: StateFlow<Boolean> = _supervisorUnlocked.asStateFlow()

    private val _pendingOneTimeRecoveryCode = MutableStateFlow<String?>(null)
    val pendingOneTimeRecoveryCode: StateFlow<String?> = _pendingOneTimeRecoveryCode.asStateFlow()

    init {
        loadCourses()
        restoreDraftFromDisk()
    }

    fun loadCourses(forceReload: Boolean = false) {
        viewModelScope.launch {
            _coursesState.value = CoursesUiState.Loading
            repository.loadCourses(forceReload)
                .onSuccess { list -> _coursesState.value = CoursesUiState.Success(list) }
                .onFailure { error -> _coursesState.value = CoursesUiState.Error(error.message ?: "") }
        }
    }

    fun getCourseFromCache(courseId: String): Course? =
        (coursesState.value as? CoursesUiState.Success)?.courses?.firstOrNull { it.id == courseId }

    fun beginSessionDraft(
        courseId: String,
        jobSite: String,
        selectedWorkers: List<WorkerEntity>,
        talkLanguage: String,
    ) {
        val draft = ActiveSessionDraft(
            sessionUuid = UUID.randomUUID().toString(),
            courseId = courseId,
            jobSite = jobSite.trim(),
            talkLanguage = talkLanguage,
            currentWorkerIndex = 0,
            participants = selectedWorkers.map {
                ActiveParticipantEntry(
                    workerId = it.id,
                    workerName = it.fullName,
                    workerTrade = it.trade,
                )
            },
            savedSessionId = null,
        )
        _lastSavedSession.value = null
        updateDraft(draft)
    }

    fun recordCurrentWorkerQuiz(correctAnswers: Int, totalQuestions: Int) {
        val draft = _sessionDraft.value ?: return
        val idx = draft.currentWorkerIndex
        val entry = draft.participants.getOrNull(idx) ?: return
        val (status, percent) = TrainingLogic.evaluateStatus(
            quizCompleted = true,
            correctAnswers = correctAnswers,
            totalQuestions = totalQuestions,
        )
        val updatedList = draft.participants.toMutableList()
        updatedList[idx] = entry.copy(
            quizCompleted = true,
            correctAnswers = correctAnswers,
            totalQuestions = totalQuestions,
            scorePercent = percent,
            status = status,
        )
        updateDraft(draft.copy(participants = updatedList))
    }

    fun markCurrentWorkerAttendedOnly() {
        val draft = _sessionDraft.value ?: return
        val idx = draft.currentWorkerIndex
        val entry = draft.participants.getOrNull(idx) ?: return
        val updatedList = draft.participants.toMutableList()
        updatedList[idx] = entry.copy(
            quizCompleted = false,
            correctAnswers = 0,
            totalQuestions = 0,
            scorePercent = 0,
            status = ParticipantStatus.ATTENDED_ONLY,
        )
        updateDraft(draft.copy(participants = updatedList))
    }

    fun saveCurrentWorkerSignatureAndAdvance(
        bitmap: Bitmap,
        onComplete: (allWorkersDone: Boolean) -> Unit,
        onError: () -> Unit,
    ) {
        val draft = _sessionDraft.value ?: run { onError(); return }
        val idx = draft.currentWorkerIndex
        val entry = draft.participants.getOrNull(idx) ?: run { onError(); return }

        viewModelScope.launch {
            runCatching {
                val path = repository.saveSignaturePng(bitmap, "w${entry.workerId}_$idx")
                val updatedList = draft.participants.toMutableList()
                // Enforce status safety: never mark PASSED without completed quiz
                val safeStatus = if (!entry.quizCompleted || entry.totalQuestions <= 0) {
                    ParticipantStatus.ATTENDED_ONLY
                } else {
                    TrainingLogic.evaluateStatus(true, entry.correctAnswers, entry.totalQuestions).first
                }
                updatedList[idx] = entry.copy(
                    status = safeStatus,
                    signaturePath = path,
                    signedAtMillis = System.currentTimeMillis(),
                    finished = true,
                )
                val nextIndex = if (idx + 1 < updatedList.size) idx + 1 else idx
                val newDraft = draft.copy(
                    participants = updatedList,
                    currentWorkerIndex = nextIndex,
                )
                updateDraft(newDraft)
                newDraft.allFinished
            }.onSuccess(onComplete)
                .onFailure { onError() }
        }
    }

    fun saveCompletedSession(
        onSaved: (SessionWithParticipants) -> Unit,
        onError: () -> Unit,
    ) {
        val draft = _sessionDraft.value ?: run { onError(); return }
        val existing = _lastSavedSession.value
        if (existing != null && existing.session.sessionUuid == draft.sessionUuid) {
            onSaved(existing)
            return
        }
        val course = getCourseFromCache(draft.courseId) ?: run { onError(); return }
        viewModelScope.launch {
            runCatching {
                val inputs = draft.participants.map { p ->
                    val (safeStatus, safePercent) = TrainingLogic.evaluateStatus(
                        quizCompleted = p.quizCompleted,
                        correctAnswers = p.correctAnswers,
                        totalQuestions = p.totalQuestions,
                    )
                    ParticipantDraftInput(
                        workerId = p.workerId,
                        workerName = p.workerName,
                        workerTrade = p.workerTrade,
                        correctAnswers = if (p.quizCompleted) p.correctAnswers else 0,
                        totalQuestions = if (p.quizCompleted) p.totalQuestions else 0,
                        scorePercent = safePercent,
                        status = safeStatus,
                        signaturePath = p.signaturePath,
                        signedAtMillis = if (p.signedAtMillis > 0L) p.signedAtMillis else System.currentTimeMillis(),
                    )
                }
                repository.saveTrainingSession(
                    sessionUuid = draft.sessionUuid,
                    course = course,
                    companyName = settings.value.companyName,
                    supervisorName = settings.value.supervisorName,
                    jobSite = draft.jobSite,
                    talkLanguage = draft.talkLanguage,
                    participants = inputs,
                )
            }.onSuccess { saved ->
                _lastSavedSession.value = saved
                updateDraft(draft.copy(savedSessionId = saved.session.id))
                onSaved(saved)
            }.onFailure {
                onError()
            }
        }
    }

    fun clearSessionDraft() {
        _sessionDraft.value = null
        _lastSavedSession.value = null
        viewModelScope.launch(Dispatchers.IO) { draftFile.delete() }
    }

    private fun updateDraft(draft: ActiveSessionDraft) {
        _sessionDraft.value = draft
        persistDraftToDisk(draft)
    }

    private fun persistDraftToDisk(draft: ActiveSessionDraft) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val root = JSONObject().apply {
                    put("sessionUuid", draft.sessionUuid)
                    put("courseId", draft.courseId)
                    put("jobSite", draft.jobSite)
                    put("talkLanguage", draft.talkLanguage)
                    put("currentWorkerIndex", draft.currentWorkerIndex)
                    put("savedSessionId", draft.savedSessionId ?: -1L)
                    put(
                        "participants",
                        JSONArray().apply {
                            draft.participants.forEach { p ->
                                put(
                                    JSONObject().apply {
                                        put("workerId", p.workerId)
                                        put("workerName", p.workerName)
                                        put("workerTrade", p.workerTrade)
                                        put("quizCompleted", p.quizCompleted)
                                        put("correctAnswers", p.correctAnswers)
                                        put("totalQuestions", p.totalQuestions)
                                        put("scorePercent", p.scorePercent)
                                        put("status", p.status.dbValue)
                                        put("signaturePath", p.signaturePath)
                                        put("signedAtMillis", p.signedAtMillis)
                                        put("finished", p.finished)
                                    },
                                )
                            }
                        },
                    )
                }
                draftFile.writeText(root.toString(), Charsets.UTF_8)
            }
        }
    }

    private fun restoreDraftFromDisk() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (!draftFile.exists()) return@runCatching
                val root = JSONObject(draftFile.readText(Charsets.UTF_8))
                val arr = root.getJSONArray("participants")
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            ActiveParticipantEntry(
                                workerId = o.getLong("workerId"),
                                workerName = o.getString("workerName"),
                                workerTrade = o.getString("workerTrade"),
                                quizCompleted = o.optBoolean("quizCompleted", false),
                                correctAnswers = o.optInt("correctAnswers", 0),
                                totalQuestions = o.optInt("totalQuestions", 0),
                                scorePercent = o.optInt("scorePercent", 0),
                                status = ParticipantStatus.fromDb(o.optString("status", "ATTENDED_ONLY")),
                                signaturePath = o.optString("signaturePath", ""),
                                signedAtMillis = o.optLong("signedAtMillis", 0L),
                                finished = o.optBoolean("finished", false),
                            ),
                        )
                    }
                }
                val savedId = root.optLong("savedSessionId", -1L).takeIf { it > 0L }
                if (savedId == null && list.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        _sessionDraft.value = ActiveSessionDraft(
                            sessionUuid = root.getString("sessionUuid"),
                            courseId = root.getString("courseId"),
                            jobSite = root.optString("jobSite", ""),
                            talkLanguage = root.optString("talkLanguage", "es"),
                            currentWorkerIndex = root.optInt("currentWorkerIndex", 0),
                            participants = list,
                            savedSessionId = null,
                        )
                    }
                }
            }
        }
    }

    fun completeOnboarding(
        companyName: String,
        supervisorName: String,
        languageCode: String,
        pin: String,
    ) {
        viewModelScope.launch {
            val recovery = repository.completeOnboarding(companyName, supervisorName, languageCode, pin)
            _pendingOneTimeRecoveryCode.value = recovery
        }
    }

    fun dismissOneTimeRecoveryCode() {
        _pendingOneTimeRecoveryCode.value = null
    }

    fun setLanguage(languageCode: String) {
        viewModelScope.launch { repository.setLanguage(languageCode) }
    }

    fun setCompanyDetails(companyName: String, supervisorName: String) {
        viewModelScope.launch { repository.setCompanyDetails(companyName, supervisorName) }
    }

    fun setFontSize(option: FontSizeOption) {
        viewModelScope.launch { repository.setFontSize(option) }
    }

    fun setReminderDays(days: Int) {
        viewModelScope.launch { repository.setReminderDays(days) }
    }

    fun markBackupCompleted() {
        viewModelScope.launch { repository.markBackupCompleted() }
    }

    fun verifyPinOnly(candidatePin: String): Boolean =
        repository.verifyPin(candidatePin, settings.value)

    fun verifyAndUnlockPin(candidatePin: String): Boolean {
        val current = settings.value
        if (System.currentTimeMillis() < current.pinLockoutUntilMillis) return false
        val ok = repository.verifyPin(candidatePin, current)
        if (ok) {
            viewModelScope.launch { repository.clearPinFailures() }
            if (!current.hasLegacyPin) {
                _supervisorUnlocked.value = true
            }
        } else {
            viewModelScope.launch { repository.recordFailedPinAttempt(current.pinFailedAttempts) }
        }
        return ok
    }

    fun upgradeLegacyPin(newPin: String, onRecoveryGenerated: (String) -> Unit) {
        viewModelScope.launch {
            val code = repository.updateSupervisorPinWithRecovery(newPin)
            _supervisorUnlocked.value = true
            onRecoveryGenerated(code)
        }
    }

    fun changePinWithVerification(
        currentPin: String,
        newPin: String,
        onResult: (recoveryCode: String?) -> Unit,
    ) {
        if (!repository.verifyPin(currentPin, settings.value)) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val code = repository.updateSupervisorPinWithRecovery(newPin)
            onResult(code)
        }
    }

    fun recoverAccessWithCode(
        code: String,
        newPin: String,
        onResult: (newRecoveryCode: String?) -> Unit,
    ) {
        if (!repository.verifyRecoveryCode(code, settings.value)) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val nextRecovery = repository.updateSupervisorPinWithRecovery(newPin)
            _supervisorUnlocked.value = true
            onResult(nextRecovery)
        }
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
        viewModelScope.launch { repository.updateWorker(worker, fullName, trade) }
    }

    fun setWorkerArchived(workerId: Long, archived: Boolean) {
        viewModelScope.launch { repository.setWorkerArchived(workerId, archived) }
    }

    fun eraseAllDataWithPin(currentPin: String, onResult: (Boolean) -> Unit) {
        if (!repository.verifyPin(currentPin, settings.value)) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val lang = settings.value.languageCode
            repository.eraseAllData(lang)
            clearSessionDraft()
            _supervisorUnlocked.value = false
            onResult(true)
        }
    }

    class Factory(
        private val application: Application,
        private val repository: ObraSeguraRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ObraSeguraViewModel(application, repository) as T
        }
    }
}
