package com.example.util

import com.example.data.local.SessionWithParticipants
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.data.model.ParticipantStatus
import kotlin.random.Random

data class ShuffledQuestionOptions(
    val displayOptionsEs: List<String>,
    val displayOptionsEn: List<String>,
    val mappedCorrectIndex: Int,
)

object TrainingLogic {

    /**
     * Never returns PASSED when a worker did not complete the quiz or totalQuestions <= 0.
     */
    fun evaluateStatus(
        quizCompleted: Boolean,
        correctAnswers: Int,
        totalQuestions: Int,
    ): Pair<ParticipantStatus, Int> {
        if (!quizCompleted || totalQuestions <= 0) {
            return ParticipantStatus.ATTENDED_ONLY to 0
        }
        val clampedCorrect = correctAnswers.coerceIn(0, totalQuestions)
        val percent = ((clampedCorrect * 100f) / totalQuestions).toInt()
        val status = if (percent >= 80) ParticipantStatus.PASSED else ParticipantStatus.FAILED
        return status to percent
    }

    /**
     * Shuffles option order per attempt while accurately preserving which option is correct.
     */
    fun shuffleOptions(
        esOptions: List<String>,
        enOptions: List<String>,
        originalCorrectIndex: Int,
        random: Random = Random.Default,
    ): ShuffledQuestionOptions {
        val indices = esOptions.indices.shuffled(random)
        val mappedEs = indices.map { esOptions[it] }
        val mappedEn = indices.map { idx -> enOptions.getOrElse(idx) { esOptions[idx] } }
        val newCorrect = indices.indexOf(originalCorrectIndex).coerceAtLeast(0)
        return ShuffledQuestionOptions(
            displayOptionsEs = mappedEs,
            displayOptionsEn = mappedEn,
            mappedCorrectIndex = newCorrect,
        )
    }

    /**
     * Computes passed course IDs and last approved date per worker.
     */
    fun workerCourseSummary(
        workerId: Long,
        sessions: List<SessionWithParticipants>,
        courses: List<Course>,
        reminderDays: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
    ): WorkerProgressSummary {
        val approvedByCourse = mutableMapOf<String, Long>()
        var lastAnyMillis = 0L
        sessions.forEach { swp ->
            swp.participants.filter { it.workerId == workerId }.forEach { p ->
                if (p.signedAtMillis > lastAnyMillis) lastAnyMillis = p.signedAtMillis
                if (p.participantStatus == ParticipantStatus.PASSED) {
                    val prev = approvedByCourse[swp.session.courseId] ?: 0L
                    if (p.signedAtMillis > prev) approvedByCourse[swp.session.courseId] = p.signedAtMillis
                }
            }
        }
        val approvedCourses = courses.filter { approvedByCourse.containsKey(it.id) }
        val pendingCourses = courses.filterNot { approvedByCourse.containsKey(it.id) }
        val dueCourses = if (reminderDays > 0) {
            val thresholdMs = reminderDays.toLong() * 24L * 60L * 60L * 1000L
            approvedCourses.filter { c ->
                val lastPassed = approvedByCourse[c.id] ?: 0L
                lastPassed > 0L && (nowMillis - lastPassed) >= thresholdMs
            }
        } else {
            emptyList()
        }
        return WorkerProgressSummary(
            approvedCourses = approvedCourses,
            pendingCourses = pendingCourses,
            dueForReviewCourses = dueCourses,
            lastCompletedAtMillis = approvedByCourse.values.maxOrNull() ?: lastAnyMillis,
        )
    }

    fun countWorkersWithPendingCourses(
        activeWorkers: List<WorkerEntity>,
        sessions: List<SessionWithParticipants>,
        courses: List<Course>,
    ): Int {
        if (courses.isEmpty() || activeWorkers.isEmpty()) return 0
        return activeWorkers.count { worker ->
            workerCourseSummary(worker.id, sessions, courses).pendingCourses.isNotEmpty()
        }
    }

    fun countWorkersDueForReview(
        activeWorkers: List<WorkerEntity>,
        sessions: List<SessionWithParticipants>,
        courses: List<Course>,
        reminderDays: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        if (reminderDays <= 0 || courses.isEmpty() || activeWorkers.isEmpty()) return 0
        return activeWorkers.count { worker ->
            workerCourseSummary(
                workerId = worker.id,
                sessions = sessions,
                courses = courses,
                reminderDays = reminderDays,
                nowMillis = nowMillis,
            ).dueForReviewCourses.isNotEmpty()
        }
    }

    /**
     * Neutralizes spreadsheet formula injection for CSV cells.
     */
    fun sanitizeCsvCell(raw: String): String {
        val trimmed = raw
        val needsPrefix = trimmed.isNotEmpty() && trimmed.first() in charArrayOf('=', '+', '-', '@', '\t', '\r')
        val neutralized = if (needsPrefix) "'$trimmed" else trimmed
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}

data class WorkerProgressSummary(
    val approvedCourses: List<Course>,
    val pendingCourses: List<Course>,
    val dueForReviewCourses: List<Course> = emptyList(),
    val lastCompletedAtMillis: Long,
)
