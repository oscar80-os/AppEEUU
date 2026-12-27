package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.example.ObraSeguraApp
import com.example.data.DeleteWorkerOutcome
import com.example.data.ObraSeguraRepository
import com.example.data.ParticipantDraftInput
import com.example.data.local.SessionWithParticipants
import com.example.data.local.WorkerEntity
import com.example.data.model.AppSettings
import com.example.data.model.Course
import com.example.data.model.FontSizeOption
import com.example.data.model.ParticipantStatus
import com.example.util.BackupHelper
import com.example.util.BackupInspection
import com.example.util.BackupLimitExceededException
import com.example.util.InsufficientStorageException
import com.example.util.RestoreCommitResult
import com.example.util.RestorePreWriteException
import com.example.util.RestoreRollbackException
import com.example.util.TrainingLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    val participantLanguage: String = "es",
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

sealed interface BackupStatus {
    data class Created(
        val workerCount: Int,
        val sessionCount: Int,
        val signatureCount: Int,
    ) : BackupStatus

    data object CreateFailed : BackupStatus
    data object Restored : BackupStatus
    data object InvalidOrFailed : BackupStatus
    data object TooLarge : BackupStatus
    data object RestoreRecovered : BackupStatus
    data object RestoreUnverified : BackupStatus
    data object RestoreAbortedNoChanges : BackupStatus
    data object InsufficientStorage : BackupStatus
}

data class BackupUiState(
    val pendingCreateUri: Uri? = null,
    val pendingCreateCanDelete: Boolean = false,
    val pendingRestoreUri: Uri? = null,
    val pendingInspection: BackupInspection? = null,
    val busy: Boolean = false,
    val status: BackupStatus? = null,
    val isError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ObraSeguraViewModel(
    application: Application,
    initialRepository: ObraSeguraRepository,
) : AndroidViewModel(application) {

    private val repositoryFlow = MutableStateFlow(initialRepository)
    private val repository: ObraSeguraRepository
        get() = repositoryFlow.value

    private val draftFile = File(application.filesDir, "active_session_draft.json")

    val settings: StateFlow<AppSettings> = repositoryFlow
        .flatMapLatest { it.settingsFlow }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings(isLoaded = false),
        )

    val allWorkers: StateFlow<List<WorkerEntity>> = repositoryFlow
        .flatMapLatest { it.allWorkersFlow }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val activeWorkers: StateFlow<List<WorkerEntity>> = repositoryFlow
        .flatMapLatest { it.activeWorkersFlow }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val sessions: StateFlow<List<SessionWithParticipants>> = repositoryFlow
        .flatMapLatest { it.allSessionsFlow }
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

    private val _isVerifyingPin = MutableStateFlow(false)
    val isVerifyingPin: StateFlow<Boolean> = _isVerifyingPin.asStateFlow()

    private val _backupUiState = MutableStateFlow(BackupUiState())
    val backupUiState: StateFlow<BackupUiState> = _backupUiState.asStateFlow()

    private val _pendingRestoreNotice = MutableStateFlow<BackupStatus?>(
        when ((application as? ObraSeguraApp)?.consumePendingRestoreNoticeName()) {
            NOTICE_ABORTED_NO_CHANGES -> BackupStatus.RestoreAbortedNoChanges
            NOTICE_RECOVERED -> BackupStatus.RestoreRecovered
            else -> null
        },
    )
    val pendingRestoreNotice: StateFlow<BackupStatus?> = _pendingRestoreNotice.asStateFlow()

    private val _activeTalkLanguage = MutableStateFlow<String?>(null)
    val activeTalkLanguage: StateFlow<String?> = _activeTalkLanguage.asStateFlow()

    // Max 2-minute grace window so opening SAF file picker does not unmount Settings / lock PIN area.
    private var backupPickerGraceUntilMillis: Long = 0L

    companion object {
        const val BACKUP_PICKER_GRACE_MS = 120_000L
        private const val ROLLBACK_MARKER_FILE = "pending_restore_rollback.txt"
        const val NOTICE_ABORTED_NO_CHANGES = "restore_aborted_no_changes"
        const val NOTICE_RECOVERED = "restore_recovered"
    }

    init {
        loadCourses()
        restoreDraftFromDisk()
        cleanupStalePendingBackupUri()
    }

    fun dismissPendingRestoreNotice() {
        _pendingRestoreNotice.value = null
    }

    internal fun rebuildContainerAndRefreshRepository() {
        val app = getApplication<Application>() as? ObraSeguraApp ?: return
        app.rebuildContainer()
        repositoryFlow.value = app.container.repository
    }

    internal fun setPendingInspectionForTest(inspection: BackupInspection) {
        _backupUiState.update { it.copy(pendingInspection = inspection, busy = false, status = null, isError = false) }
    }

    private fun cleanupStalePendingBackupUri() {
        viewModelScope.launch(Dispatchers.IO) {
            val staleUri = repository.getPendingCleanupBackupUri()
            if (!staleUri.isNullOrBlank()) {
                BackupHelper.deleteUriSafely(getApplication(), Uri.parse(staleUri))
                repository.setPendingCleanupBackupUri(null)
            }
        }
    }

    fun setActiveTalkLanguage(languageCode: String) {
        _activeTalkLanguage.value = if (languageCode == "en") "en" else "es"
    }

    fun currentTalkLanguage(): String =
        _activeTalkLanguage.value ?: if (settings.value.languageCode == "en") "en" else "es"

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
        val normalizedLang = if (talkLanguage == "en") "en" else "es"
        _activeTalkLanguage.value = normalizedLang
        val draft = ActiveSessionDraft(
            sessionUuid = UUID.randomUUID().toString(),
            courseId = courseId,
            jobSite = jobSite.trim(),
            talkLanguage = normalizedLang,
            currentWorkerIndex = 0,
            participants = selectedWorkers.map {
                ActiveParticipantEntry(
                    workerId = it.id,
                    workerName = it.fullName,
                    workerTrade = it.trade,
                    participantLanguage = normalizedLang,
                )
            },
            savedSessionId = null,
        )
        _lastSavedSession.value = null
        updateDraft(draft)
    }

    fun setCurrentWorkerLanguage(languageCode: String) {
        val draft = _sessionDraft.value ?: return
        val idx = draft.currentWorkerIndex
        val entry = draft.participants.getOrNull(idx) ?: return
        val normalized = if (languageCode == "en") "en" else "es"
        if (entry.participantLanguage == normalized) return
        val updatedList = draft.participants.toMutableList()
        updatedList[idx] = entry.copy(participantLanguage = normalized)
        updateDraft(draft.copy(participants = updatedList))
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
                        participantLanguage = p.participantLanguage.ifBlank { draft.talkLanguage },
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
                                        put("participantLanguage", p.participantLanguage)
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
                val fallbackTalkLang = root.optString("talkLanguage", "es").ifBlank { "es" }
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
                                participantLanguage = o.optString("participantLanguage", fallbackTalkLang).ifBlank { fallbackTalkLang },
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
                            talkLanguage = fallbackTalkLang,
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

    fun setAutoReadEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoReadEnabled(enabled) }
    }

    fun markBackupCompleted() {
        viewModelScope.launch { repository.markBackupCompleted() }
    }

    fun beginExternalFilePicker() {
        backupPickerGraceUntilMillis = System.currentTimeMillis() + BACKUP_PICKER_GRACE_MS
    }

    fun onAppStopped() {
        val grace = backupPickerGraceUntilMillis
        if (grace == 0L || System.currentTimeMillis() > grace) {
            backupPickerGraceUntilMillis = 0L
            abandonPendingCreateUri()
            lockSupervisorArea()
        }
    }

    fun onAppStarted() {
        val grace = backupPickerGraceUntilMillis
        if (grace > 0L && System.currentTimeMillis() > grace) {
            backupPickerGraceUntilMillis = 0L
            abandonPendingCreateUri()
            lockSupervisorArea()
        }
    }

    fun onCreateBackupFileSelected(uri: Uri?) {
        val expired = backupPickerGraceUntilMillis > 0L &&
            System.currentTimeMillis() > backupPickerGraceUntilMillis
        backupPickerGraceUntilMillis = 0L
        if (expired) {
            if (uri != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    val hasContent = BackupHelper.uriHasExistingContent(getApplication(), uri)
                    if (!hasContent) {
                        BackupHelper.deleteUriSafely(getApplication(), uri)
                    }
                    repository.setPendingCleanupBackupUri(null)
                }
            }
            lockSupervisorArea()
            return
        }
        if (uri != null) {
            // Only mark newly created/empty destination files for cleanup; never delete pre-existing non-empty files.
            val canDelete = !BackupHelper.uriHasExistingContent(getApplication(), uri)
            viewModelScope.launch(Dispatchers.IO) {
                repository.setPendingCleanupBackupUri(if (canDelete) uri.toString() else null)
            }
            _backupUiState.update {
                it.copy(
                    pendingCreateUri = uri,
                    pendingCreateCanDelete = canDelete,
                    status = null,
                    isError = false,
                )
            }
        }
    }

    fun onRestoreBackupFileSelected(uri: Uri?) {
        val expired = backupPickerGraceUntilMillis > 0L &&
            System.currentTimeMillis() > backupPickerGraceUntilMillis
        backupPickerGraceUntilMillis = 0L
        if (expired) {
            lockSupervisorArea()
            return
        }
        if (uri != null) {
            _backupUiState.update {
                it.copy(pendingRestoreUri = uri, status = null, isError = false)
            }
        }
    }

    fun cancelPendingBackupDialog() {
        abandonPendingCreateUri()
        _backupUiState.update {
            it.copy(pendingCreateUri = null, pendingCreateCanDelete = false, pendingRestoreUri = null)
        }
    }

    private fun abandonPendingCreateUri() {
        val state = _backupUiState.value
        val createUri = state.pendingCreateUri ?: return
        val canDelete = state.pendingCreateCanDelete
        _backupUiState.update { it.copy(pendingCreateUri = null, pendingCreateCanDelete = false) }
        viewModelScope.launch(Dispatchers.IO) {
            if (canDelete) {
                BackupHelper.deleteUriSafely(getApplication(), createUri)
            }
            repository.setPendingCleanupBackupUri(null)
        }
    }

    fun cancelPendingRestoreConfirm() {
        val inspection = _backupUiState.value.pendingInspection
        inspection?.dispose()
        _backupUiState.update { it.copy(pendingInspection = null) }
    }

    fun executeCreateBackup(password: String) {
        val state = _backupUiState.value
        val destUri = state.pendingCreateUri ?: return
        val canDeleteOnFailure = state.pendingCreateCanDelete
        if (state.busy) return
        val currentSettings = settings.value
        _backupUiState.update {
            it.copy(
                pendingCreateUri = null,
                pendingCreateCanDelete = false,
                busy = true,
                status = null,
                isError = false,
            )
        }
        viewModelScope.launch {
            repository.setPendingCleanupBackupUri(if (canDeleteOnFailure) destUri.toString() else null)
            BackupHelper.createEncryptedBackup(
                context = getApplication(),
                destUri = destUri,
                password = password,
                settings = currentSettings,
                deleteDestOnFailure = canDeleteOnFailure,
            )
                .onSuccess { summary ->
                    repository.setPendingCleanupBackupUri(null)
                    repository.markBackupCompleted()
                    _backupUiState.update {
                        it.copy(
                            busy = false,
                            isError = false,
                            status = BackupStatus.Created(
                                workerCount = summary.workerCount,
                                sessionCount = summary.sessionCount,
                                signatureCount = summary.signatureCount,
                            ),
                        )
                    }
                }
                .onFailure {
                    if (canDeleteOnFailure) {
                        BackupHelper.deleteUriSafely(getApplication(), destUri)
                    }
                    repository.setPendingCleanupBackupUri(null)
                    _backupUiState.update {
                        it.copy(
                            busy = false,
                            isError = true,
                            status = BackupStatus.CreateFailed,
                        )
                    }
                }
        }
    }

    fun inspectSelectedBackup(password: String) {
        val srcUri = _backupUiState.value.pendingRestoreUri ?: return
        if (_backupUiState.value.busy) return
        _backupUiState.value.pendingInspection?.dispose()
        _backupUiState.update {
            it.copy(
                pendingRestoreUri = null,
                pendingInspection = null,
                busy = true,
                status = null,
                isError = false,
            )
        }
        viewModelScope.launch {
            BackupHelper.inspectBackupFromUri(getApplication(), srcUri, password)
                .onSuccess { inspection ->
                    _backupUiState.update {
                        it.copy(busy = false, pendingInspection = inspection, isError = false)
                    }
                }
                .onFailure { err ->
                    val status = if (err is BackupLimitExceededException) {
                        BackupStatus.TooLarge
                    } else {
                        BackupStatus.InvalidOrFailed
                    }
                    _backupUiState.update {
                        it.copy(
                            busy = false,
                            isError = true,
                            status = status,
                        )
                    }
                }
        }
    }

    fun confirmStagedRestore(
        onRestartReady: () -> Unit,
        commitRestore: suspend (Application, BackupInspection) -> Result<RestoreCommitResult> = { ctx, insp ->
            BackupHelper.commitStagedRestore(ctx, insp)
        },
    ) {
        val inspection = _backupUiState.value.pendingInspection ?: return
        if (_backupUiState.value.busy) return
        _backupUiState.update {
            it.copy(pendingInspection = null, busy = true, status = null, isError = false)
        }
        viewModelScope.launch {
            commitRestore(getApplication(), inspection)
                .onSuccess { result ->
                    result.restoredSettings?.let { s ->
                        repository.preferences.applyRestoredNonSensitiveSettings(
                            companyName = s.companyName,
                            supervisorName = s.supervisorName,
                            languageCode = s.languageCode,
                            fontSizeKey = s.fontSizeKey,
                            reminderDays = s.reminderDays,
                            autoReadEnabled = s.autoReadEnabled,
                        )
                    }
                    withContext(Dispatchers.IO) {
                        runCatching { draftFile.delete() }
                    }
                    _sessionDraft.value = null
                    _lastSavedSession.value = null
                    rebuildContainerAndRefreshRepository()
                    _backupUiState.update {
                        it.copy(busy = false, isError = false, status = BackupStatus.Restored)
                    }
                    onRestartReady()
                }
                .onFailure { err ->
                    val markerFile = File(getApplication<Application>().filesDir, ROLLBACK_MARKER_FILE)
                    when {
                        err is InsufficientStorageException -> {
                            _backupUiState.update {
                                it.copy(busy = false, isError = true, status = BackupStatus.InsufficientStorage)
                            }
                        }
                        err is RestorePreWriteException -> {
                            // Room was closed before live files changed: rebuild container & restart cleanly
                            // with a clear message that original data was NOT modified.
                            rebuildContainerAndRefreshRepository()
                            (getApplication<Application>() as? ObraSeguraApp)?.pendingRestoreNoticeName =
                                NOTICE_ABORTED_NO_CHANGES
                            _pendingRestoreNotice.value = BackupStatus.RestoreAbortedNoChanges
                            _backupUiState.update {
                                it.copy(busy = false, isError = true, status = BackupStatus.RestoreAbortedNoChanges)
                            }
                            onRestartReady()
                        }
                        err is RestoreRollbackException && err.verified && !markerFile.exists() -> {
                            // Rollback succeeded & BOTH DB + all signatures verified: rebuild container and restart cleanly
                            rebuildContainerAndRefreshRepository()
                            (getApplication<Application>() as? ObraSeguraApp)?.pendingRestoreNoticeName =
                                NOTICE_RECOVERED
                            _pendingRestoreNotice.value = BackupStatus.RestoreRecovered
                            _backupUiState.update {
                                it.copy(busy = false, isError = true, status = BackupStatus.RestoreRecovered)
                            }
                            onRestartReady()
                        }
                        err is RestoreRollbackException -> {
                            // Rollback was NOT fully verified — keep marker & rollbackDir, do NOT claim recovery
                            _backupUiState.update {
                                it.copy(busy = false, isError = true, status = BackupStatus.RestoreUnverified)
                            }
                        }
                        else -> {
                            // Failure occurred before closing Room and before modifying live files
                            _backupUiState.update {
                                it.copy(busy = false, isError = true, status = BackupStatus.InvalidOrFailed)
                            }
                        }
                    }
                }
        }
    }

    fun verifyAndUnlockPin(candidatePin: String, onResult: (Boolean) -> Unit) {
        val current = settings.value
        if (_isVerifyingPin.value || System.currentTimeMillis() < current.pinLockoutUntilMillis) {
            onResult(false)
            return
        }
        _isVerifyingPin.value = true
        viewModelScope.launch {
            try {
                val ok = repository.verifyPin(candidatePin, current)
                if (ok) {
                    repository.clearPinFailures()
                    if (!current.hasLegacyPin) {
                        _supervisorUnlocked.value = true
                    }
                } else {
                    repository.recordFailedPinAttempt(current.pinFailedAttempts)
                }
                onResult(ok)
            } finally {
                _isVerifyingPin.value = false
            }
        }
    }

    fun upgradeLegacyPin(newPin: String, onRecoveryGenerated: (String) -> Unit) {
        if (_isVerifyingPin.value) return
        _isVerifyingPin.value = true
        viewModelScope.launch {
            try {
                val code = repository.updateSupervisorPinWithRecovery(newPin)
                _supervisorUnlocked.value = true
                onRecoveryGenerated(code)
            } finally {
                _isVerifyingPin.value = false
            }
        }
    }

    fun changePinWithVerification(
        currentPin: String,
        newPin: String,
        onResult: (recoveryCode: String?) -> Unit,
    ) {
        if (_isVerifyingPin.value) return
        _isVerifyingPin.value = true
        viewModelScope.launch {
            try {
                if (!repository.verifyPin(currentPin, settings.value)) {
                    onResult(null)
                    return@launch
                }
                val code = repository.updateSupervisorPinWithRecovery(newPin)
                onResult(code)
            } finally {
                _isVerifyingPin.value = false
            }
        }
    }

    fun recoverAccessWithCode(
        code: String,
        newPin: String,
        onResult: (newRecoveryCode: String?) -> Unit,
    ) {
        if (_isVerifyingPin.value) return
        _isVerifyingPin.value = true
        viewModelScope.launch {
            try {
                if (!repository.verifyRecoveryCode(code, settings.value)) {
                    onResult(null)
                    return@launch
                }
                val nextRecovery = repository.updateSupervisorPinWithRecovery(newPin)
                _supervisorUnlocked.value = true
                onResult(nextRecovery)
            } finally {
                _isVerifyingPin.value = false
            }
        }
    }

    fun lockSupervisorArea() {
        _supervisorUnlocked.value = false
    }

    override fun onCleared() {
        _backupUiState.value.pendingInspection?.dispose()
        super.onCleared()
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

    fun deleteArchivedWorkerWithPin(
        workerId: Long,
        currentPin: String,
        onResult: (DeleteWorkerOutcome) -> Unit,
    ) {
        val pendingWorkerIds = _sessionDraft.value
            ?.takeIf { it.savedSessionId == null }
            ?.participants
            ?.map { it.workerId }
            ?.toSet()
            .orEmpty()
        if (workerId in pendingWorkerIds) {
            onResult(DeleteWorkerOutcome.BLOCKED_PENDING_TALK)
            return
        }
        val current = settings.value
        if (_isVerifyingPin.value || System.currentTimeMillis() < current.pinLockoutUntilMillis) {
            onResult(DeleteWorkerOutcome.WRONG_PIN_OR_LOCKED)
            return
        }
        _isVerifyingPin.value = true
        viewModelScope.launch {
            try {
                if (!repository.verifyPin(currentPin, current)) {
                    repository.recordFailedPinAttempt(current.pinFailedAttempts)
                    onResult(DeleteWorkerOutcome.WRONG_PIN_OR_LOCKED)
                    return@launch
                }
                repository.clearPinFailures()
                val outcome = repository.deleteArchivedWorker(workerId, pendingWorkerIds)
                onResult(outcome)
            } finally {
                _isVerifyingPin.value = false
            }
        }
    }

    fun eraseAllDataWithPin(currentPin: String, onResult: (Boolean) -> Unit) {
        val current = settings.value
        if (_isVerifyingPin.value || System.currentTimeMillis() < current.pinLockoutUntilMillis) {
            onResult(false)
            return
        }
        _isVerifyingPin.value = true
        viewModelScope.launch {
            try {
                if (!repository.verifyPin(currentPin, current)) {
                    repository.recordFailedPinAttempt(current.pinFailedAttempts)
                    onResult(false)
                    return@launch
                }
                repository.clearPinFailures()
                val lang = current.languageCode
                repository.eraseAllData(lang)
                clearSessionDraft()
                _supervisorUnlocked.value = false
                onResult(true)
            } finally {
                _isVerifyingPin.value = false
            }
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
