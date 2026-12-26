package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Intentionally stores only full name and trade for worker privacy.
 */
@Entity(tableName = "workers")
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val trade: String,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "training_records")
data class TrainingRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: String,
    val courseTitleEs: String,
    val courseTitleEn: String,
    val companyName: String,
    val workerIdsCsv: String,
    val workerNamesCsv: String,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercent: Int,
    val passed: Boolean,
    val signaturePath: String,
    val completedAtMillis: Long = System.currentTimeMillis(),
) {
    fun localizedCourseTitle(languageCode: String): String =
        if (languageCode == "en") courseTitleEn.ifBlank { courseTitleEs } else courseTitleEs

    fun workerIds(): List<Long> =
        workerIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }

    fun workerNames(): List<String> =
        workerNamesCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}
