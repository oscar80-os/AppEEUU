package com.example.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.withTransaction
import com.example.data.local.ObraSeguraDatabase
import com.example.data.local.CourseRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.SessionParticipantEntity
import com.example.data.local.SessionWithParticipants
import com.example.data.local.TrainingSessionDao
import com.example.data.local.TrainingSessionEntity
import com.example.data.local.WorkerDao
import com.example.data.local.WorkerEntity
import com.example.data.model.AppSettings
import com.example.data.model.Course
import com.example.data.model.FontSizeOption
import com.example.data.model.ParticipantStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class DeleteWorkerOutcome {
    DELETED,
    BLOCKED_PENDING_TALK,
    NOT_FOUND_OR_ACTIVE,
    WRONG_PIN_OR_LOCKED,
}

data class ParticipantDraftInput(
    val workerId: Long,
    val workerName: String,
    val workerTrade: String,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercent: Int,
    val status: ParticipantStatus,
    val signaturePath: String,
    val signedAtMillis: Long,
    val participantLanguage: String = "es",
)

class ObraSeguraRepository(
    private val context: Context,
    private val workerDao: WorkerDao,
    private val sessionDao: TrainingSessionDao,
    val preferences: PreferencesRepository,
    private val courseRepository: CourseRepository,
    private val database: ObraSeguraDatabase? = null,
) {
    val settingsFlow: Flow<AppSettings> = preferences.settingsFlow
    val allWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeAll()
    val activeWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeActive()
    val allSessionsFlow: Flow<List<SessionWithParticipants>> = sessionDao.observeAllWithParticipants()

    suspend fun loadCourses(forceReload: Boolean = false): Result<List<Course>> =
        courseRepository.loadCourses(forceReload)

    suspend fun getCourseById(id: String): Course? =
        courseRepository.getCourseById(id)

    suspend fun addWorker(fullName: String, trade: String): Long =
        workerDao.insert(
            WorkerEntity(
                fullName = fullName.trim(),
                trade = trade.trim(),
            ),
        )

    suspend fun updateWorker(worker: WorkerEntity, fullName: String, trade: String) {
        workerDao.update(
            worker.copy(
                fullName = fullName.trim(),
                trade = trade.trim(),
            ),
        )
    }

    suspend fun setWorkerArchived(workerId: Long, archived: Boolean) {
        workerDao.setArchived(workerId, archived)
    }

    /**
     * Permanently deletes an archived worker, their session_participants rows, and any
     * session left with zero participants inside a single database transaction.
     * Signature PNG files no longer referenced by any remaining record are deleted ONLY
     * after the transaction commits cleanly.
     * Refuses to delete a worker who is part of an unfinished talk.
     */
    suspend fun deleteArchivedWorker(
        workerId: Long,
        activeDraftWorkerIds: Set<Long> = emptySet(),
    ): DeleteWorkerOutcome = withContext(Dispatchers.IO) {
        if (workerId in activeDraftWorkerIds) {
            return@withContext DeleteWorkerOutcome.BLOCKED_PENDING_TALK
        }

        val txBlock: suspend () -> Pair<DeleteWorkerOutcome, List<String>> = {
            val sigPaths = sessionDao.getSignaturePathsForWorker(workerId).distinct()
            val affectedSessionIds = sessionDao.getSessionIdsForWorker(workerId).distinct()
            val deletedWorkers = workerDao.deleteArchivedById(workerId)
            if (deletedWorkers == 0) {
                DeleteWorkerOutcome.NOT_FOUND_OR_ACTIVE to emptyList()
            } else {
                sessionDao.deleteParticipantsForWorker(workerId)
                affectedSessionIds.forEach { sessionId ->
                    if (sessionDao.countParticipantsInSession(sessionId) == 0) {
                        sessionDao.deleteSessionById(sessionId)
                    }
                }
                val orphanSigs = sigPaths.filter { path ->
                    val usedByParticipant = sessionDao.countParticipantsUsingSignature(path) > 0
                    val usedByLegacy = runCatching {
                        sessionDao.countLegacyRecordsUsingSignature(path) > 0
                    }.getOrDefault(false)
                    !usedByParticipant && !usedByLegacy
                }
                DeleteWorkerOutcome.DELETED to orphanSigs
            }
        }

        val (outcome, orphanSigs) = if (database != null) {
            database.withTransaction { txBlock() }
        } else {
            txBlock()
        }

        if (outcome == DeleteWorkerOutcome.DELETED) {
            orphanSigs.forEach { path ->
                runCatching { File(path).delete() }
            }
        }
        outcome
    }

    suspend fun saveSignaturePng(bitmap: Bitmap, tag: String): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "signatures").apply { mkdirs() }
            val safeTag = tag.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            val file = File(dir, "sig_${safeTag}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        }

    suspend fun saveTrainingSession(
        sessionUuid: String,
        course: Course,
        companyName: String,
        supervisorName: String,
        jobSite: String,
        talkLanguage: String,
        participants: List<ParticipantDraftInput>,
    ): SessionWithParticipants {
        val now = System.currentTimeMillis()
        val sessionEntity = TrainingSessionEntity(
            sessionUuid = sessionUuid,
            courseId = course.id,
            courseTitleEs = course.title.es,
            courseTitleEn = course.title.en,
            courseVersion = course.version,
            courseWasDraft = course.isDraft,
            companyName = companyName.trim(),
            supervisorName = supervisorName.trim(),
            jobSite = jobSite.trim(),
            talkLanguage = talkLanguage,
            isLegacyGroup = false,
            createdAtMillis = now,
        )
        val sessionId = sessionDao.insertSessionWithParticipantsIfNew(sessionEntity) { assignedId ->
            participants.map { p ->
                SessionParticipantEntity(
                    sessionId = assignedId,
                    workerId = p.workerId,
                    workerName = p.workerName,
                    workerTrade = p.workerTrade,
                    correctAnswers = p.correctAnswers,
                    totalQuestions = p.totalQuestions,
                    scorePercent = p.scorePercent,
                    status = p.status.dbValue,
                    signaturePath = p.signaturePath,
                    signedAtMillis = p.signedAtMillis,
                    isLegacyGroup = false,
                    participantLanguage = p.participantLanguage.ifBlank { talkLanguage },
                )
            }
        }
        return sessionDao.getSessionWithParticipants(sessionId)
            ?: SessionWithParticipants(sessionEntity.copy(id = sessionId), emptyList())
    }

    suspend fun completeOnboarding(
        companyName: String,
        supervisorName: String,
        languageCode: String,
        pin: String,
    ): String = preferences.completeOnboarding(companyName, supervisorName, languageCode, pin)

    suspend fun updateSupervisorPinWithRecovery(newPin: String): String =
        preferences.updateSupervisorPinWithRecovery(newPin)

    suspend fun setLanguage(languageCode: String) = preferences.setLanguage(languageCode)

    suspend fun setCompanyDetails(companyName: String, supervisorName: String) =
        preferences.setCompanyDetails(companyName, supervisorName)

    suspend fun setFontSize(option: FontSizeOption) = preferences.setFontSize(option)

    suspend fun setReminderDays(days: Int) = preferences.setReminderDays(days)

    suspend fun setAutoReadEnabled(enabled: Boolean) = preferences.setAutoReadEnabled(enabled)

    suspend fun setPendingCleanupBackupUri(uriString: String?) =
        preferences.setPendingCleanupBackupUri(uriString)

    suspend fun getPendingCleanupBackupUri(): String? =
        preferences.getPendingCleanupBackupUri()

    suspend fun markBackupCompleted(timestampMillis: Long = System.currentTimeMillis()) =
        preferences.markBackupCompleted(timestampMillis)

    suspend fun verifyPin(candidate: String, settings: AppSettings): Boolean =
        preferences.verifyPin(candidate, settings)

    suspend fun verifyRecoveryCode(candidate: String, settings: AppSettings): Boolean =
        preferences.verifyRecoveryCode(candidate, settings)

    suspend fun recordFailedPinAttempt(currentAttempts: Int): Pair<Int, Long> =
        preferences.recordFailedPinAttempt(currentAttempts)

    suspend fun clearPinFailures() = preferences.clearPinFailures()

    suspend fun eraseAllData(currentLanguage: String) = withContext(Dispatchers.IO) {
        sessionDao.deleteAllParticipants()
        sessionDao.deleteAllSessions()
        sessionDao.deleteAllLegacyRecords()
        workerDao.deleteAll()
        File(context.filesDir, "signatures").deleteRecursively()
        File(context.cacheDir, "exports").deleteRecursively()
        preferences.resetAllKeepingLanguage(currentLanguage)
    }
}
