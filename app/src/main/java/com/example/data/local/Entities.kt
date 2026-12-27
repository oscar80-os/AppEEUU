package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.ParticipantStatus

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

/**
 * Legacy v1 table preserved for safe non-destructive migration.
 */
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
)

/**
 * v2 training session header storing talk context and course snapshot metadata.
 */
@Entity(
    tableName = "training_sessions",
    indices = [Index(value = ["sessionUuid"], unique = true)],
)
data class TrainingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionUuid: String,
    val courseId: String,
    val courseTitleEs: String,
    val courseTitleEn: String,
    val courseVersion: String,
    val courseWasDraft: Boolean,
    val companyName: String,
    val supervisorName: String,
    val jobSite: String,
    val talkLanguage: String,
    val isLegacyGroup: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    fun localizedCourseTitle(languageCode: String): String =
        if (languageCode == "en") courseTitleEn.ifBlank { courseTitleEs } else courseTitleEs
}

/**
 * v2 individual participant outcome & signature snapshot per training session.
 */
@Entity(
    tableName = "session_participants",
    foreignKeys = [
        ForeignKey(
            entity = TrainingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"]), Index(value = ["workerId"])],
)
data class SessionParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val workerId: Long,
    val workerName: String,
    val workerTrade: String,
    val correctAnswers: Int,
    val totalQuestions: Int,
    val scorePercent: Int,
    val status: String, // PASSED, FAILED, ATTENDED_ONLY
    val signaturePath: String,
    val signedAtMillis: Long,
    val isLegacyGroup: Boolean = false,
    val participantLanguage: String = "es",
) {
    val participantStatus: ParticipantStatus get() = ParticipantStatus.fromDb(status)
}

data class SessionWithParticipants(
    @Embedded val session: TrainingSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId",
    )
    val participants: List<SessionParticipantEntity>,
)
