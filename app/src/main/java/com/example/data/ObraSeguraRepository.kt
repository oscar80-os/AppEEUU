package com.example.data

import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.CourseRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrainingRecordDao
import com.example.data.local.TrainingRecordEntity
import com.example.data.local.WorkerDao
import com.example.data.local.WorkerEntity
import com.example.data.model.AppSettings
import com.example.data.model.Course
import com.example.data.model.FontSizeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ObraSeguraRepository(
    private val context: Context,
    private val workerDao: WorkerDao,
    private val recordDao: TrainingRecordDao,
    val preferences: PreferencesRepository,
    private val courseRepository: CourseRepository,
) {
    val settingsFlow: Flow<AppSettings> = preferences.settingsFlow
    val allWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeAll()
    val activeWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeActive()
    val allRecordsFlow: Flow<List<TrainingRecordEntity>> = recordDao.observeAll()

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

    suspend fun saveTrainingRecord(
        course: Course,
        companyName: String,
        selectedWorkers: List<WorkerEntity>,
        correctAnswers: Int,
        totalQuestions: Int,
        signatureBitmap: Bitmap,
    ): TrainingRecordEntity {
        val timestamp = System.currentTimeMillis()
        val signaturePath = saveSignaturePng(signatureBitmap, timestamp)
        val scorePercent = if (totalQuestions > 0) {
            ((correctAnswers * 100f) / totalQuestions).toInt()
        } else {
            0
        }
        val record = TrainingRecordEntity(
            courseId = course.id,
            courseTitleEs = course.title.es,
            courseTitleEn = course.title.en,
            companyName = companyName.trim(),
            workerIdsCsv = selectedWorkers.joinToString(",") { it.id.toString() },
            workerNamesCsv = selectedWorkers.joinToString("|") { "${it.fullName} (${it.trade})" },
            correctAnswers = correctAnswers,
            totalQuestions = totalQuestions,
            scorePercent = scorePercent,
            passed = scorePercent >= 80,
            signaturePath = signaturePath,
            completedAtMillis = timestamp,
        )
        val id = recordDao.insert(record)
        return record.copy(id = id)
    }

    private suspend fun saveSignaturePng(bitmap: Bitmap, timestamp: Long): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "signatures").apply { mkdirs() }
            val file = File(dir, "sig_$timestamp.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        }

    suspend fun completeOnboarding(companyName: String, languageCode: String, pin: String) {
        preferences.completeOnboarding(companyName, languageCode, pin)
    }

    suspend fun setLanguage(languageCode: String) = preferences.setLanguage(languageCode)

    suspend fun setCompanyName(name: String) = preferences.setCompanyName(name)

    suspend fun setFontSize(option: FontSizeOption) = preferences.setFontSize(option)

    suspend fun setSupervisorPin(pin: String) = preferences.setSupervisorPin(pin)

    fun verifyPin(candidate: String, storedHash: String): Boolean =
        preferences.verifyPin(candidate, storedHash)

    suspend fun eraseAllData(currentLanguage: String) = withContext(Dispatchers.IO) {
        workerDao.deleteAll()
        recordDao.deleteAll()
        File(context.filesDir, "signatures").deleteRecursively()
        File(context.cacheDir, "exports").deleteRecursively()
        preferences.resetAllKeepingLanguage(currentLanguage)
    }
}
