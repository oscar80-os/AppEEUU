package com.example

import com.example.data.local.SessionParticipantEntity
import com.example.data.local.SessionWithParticipants
import com.example.data.local.TrainingSessionEntity
import com.example.data.local.WorkerEntity
import com.example.data.model.Course
import com.example.data.model.LocalizedText
import com.example.data.model.ParticipantStatus
import com.example.util.SecurityCrypto
import com.example.util.TrainingLogic
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TrainingLogicTest {

    @Test
    fun evaluateStatus_respects80PercentThreshold() {
        val (s0, p0) = TrainingLogic.evaluateStatus(true, 0, 5)
        assertEquals(ParticipantStatus.FAILED, s0)
        assertEquals(0, p0)

        val (s3, p3) = TrainingLogic.evaluateStatus(true, 3, 5)
        assertEquals(ParticipantStatus.FAILED, s3)
        assertEquals(60, p3)

        val (s4, p4) = TrainingLogic.evaluateStatus(true, 4, 5)
        assertEquals(ParticipantStatus.PASSED, s4)
        assertEquals(80, p4)

        val (s5, p5) = TrainingLogic.evaluateStatus(true, 5, 5)
        assertEquals(ParticipantStatus.PASSED, s5)
        assertEquals(100, p5)
    }

    @Test
    fun evaluateStatus_neverMarksPassedWithoutCompletedQuiz() {
        val (noQuizStatus, noQuizPct) = TrainingLogic.evaluateStatus(false, 5, 5)
        assertEquals(ParticipantStatus.ATTENDED_ONLY, noQuizStatus)
        assertEquals(0, noQuizPct)

        val (zeroTotalStatus, zeroTotalPct) = TrainingLogic.evaluateStatus(true, 4, 0)
        assertEquals(ParticipantStatus.ATTENDED_ONLY, zeroTotalStatus)
        assertEquals(0, zeroTotalPct)

        val (negTotalStatus, negTotalPct) = TrainingLogic.evaluateStatus(true, 1, -2)
        assertEquals(ParticipantStatus.ATTENDED_ONLY, negTotalStatus)
        assertEquals(0, negTotalPct)
    }

    @Test
    fun shuffleOptions_preservesCorrectAnswerAcrossSeeds() {
        val es = listOf("Opción A", "Opción B correcta", "Opción C", "Opción D")
        val en = listOf("Option A", "Option B correct", "Option C", "Option D")
        val originalCorrect = 1

        for (seed in 0 until 25) {
            val shuffled = TrainingLogic.shuffleOptions(es, en, originalCorrect, Random(seed))
            assertEquals("Opción B correcta", shuffled.displayOptionsEs[shuffled.mappedCorrectIndex])
            assertEquals("Option B correct", shuffled.displayOptionsEn[shuffled.mappedCorrectIndex])
            assertEquals(es.toSet(), shuffled.displayOptionsEs.toSet())
            assertEquals(en.toSet(), shuffled.displayOptionsEn.toSet())
        }
    }

    @Test
    fun sanitizeCsvCell_neutralizesSpreadsheetFormulasAndQuotes() {
        assertEquals("\"'=SUM(A1:A2)\"", TrainingLogic.sanitizeCsvCell("=SUM(A1:A2)"))
        assertEquals("\"'+1-800-555\"", TrainingLogic.sanitizeCsvCell("+1-800-555"))
        assertEquals("\"'-danger\"", TrainingLogic.sanitizeCsvCell("-danger"))
        assertEquals("\"'@cmd\"", TrainingLogic.sanitizeCsvCell("@cmd"))
        assertEquals("\"'\ttab\"", TrainingLogic.sanitizeCsvCell("\ttab"))
        assertEquals("\"'\rcr\"", TrainingLogic.sanitizeCsvCell("\rcr"))
        assertEquals("\"Juan \"\"El Jefe\"\"\"", TrainingLogic.sanitizeCsvCell("Juan \"El Jefe\""))
        assertEquals("\"María López\"", TrainingLogic.sanitizeCsvCell("María López"))
    }

    @Test
    fun pendingCoursesCount_onlyCountsPassedStatus() {
        val courses = listOf(
            sampleCourse("c1"),
            sampleCourse("c2"),
        )
        val w1 = WorkerEntity(id = 1, fullName = "Ana", trade = "Limpieza")
        val w2 = WorkerEntity(id = 2, fullName = "Luis", trade = "Albañil")
        val session = TrainingSessionEntity(
            id = 10, sessionUuid = "u1", courseId = "c1",
            courseTitleEs = "C1", courseTitleEn = "C1", courseVersion = "",
            courseWasDraft = true, companyName = "Co", supervisorName = "Sup",
            jobSite = "", talkLanguage = "es", isLegacyGroup = false, createdAtMillis = 1000L,
        )
        val swp = SessionWithParticipants(
            session = session,
            participants = listOf(
                SessionParticipantEntity(
                    id = 1, sessionId = 10, workerId = 1, workerName = "Ana", workerTrade = "Limpieza",
                    correctAnswers = 4, totalQuestions = 5, scorePercent = 80,
                    status = ParticipantStatus.PASSED.dbValue, signaturePath = "", signedAtMillis = 2000L,
                ),
                SessionParticipantEntity(
                    id = 2, sessionId = 10, workerId = 2, workerName = "Luis", workerTrade = "Albañil",
                    correctAnswers = 0, totalQuestions = 0, scorePercent = 0,
                    status = ParticipantStatus.ATTENDED_ONLY.dbValue, signaturePath = "", signedAtMillis = 2000L,
                ),
            ),
        )
        val s1 = TrainingLogic.workerCourseSummary(1L, listOf(swp), courses)
        assertEquals(listOf("c1"), s1.approvedCourses.map { it.id })
        assertEquals(listOf("c2"), s1.pendingCourses.map { it.id })
        assertEquals(2000L, s1.lastCompletedAtMillis)

        val s2 = TrainingLogic.workerCourseSummary(2L, listOf(swp), courses)
        assertTrue(s2.approvedCourses.isEmpty())
        assertEquals(2, s2.pendingCourses.size)

        assertEquals(2, TrainingLogic.countWorkersWithPendingCourses(listOf(w1, w2), listOf(swp), courses))
    }

    @Test
    fun lockoutDuration_escalatesExponentiallyAfterFiveFailures() {
        assertEquals(0L, SecurityCrypto.computeLockoutDurationMillis(0))
        assertEquals(0L, SecurityCrypto.computeLockoutDurationMillis(4))
        assertEquals(30_000L, SecurityCrypto.computeLockoutDurationMillis(5))
        assertEquals(60_000L, SecurityCrypto.computeLockoutDurationMillis(6))
        assertEquals(120_000L, SecurityCrypto.computeLockoutDurationMillis(7))
        assertEquals(240_000L, SecurityCrypto.computeLockoutDurationMillis(8))
        assertEquals(3_600_000L, SecurityCrypto.computeLockoutDurationMillis(20))
    }

    @Test
    fun backupEncryption_roundTripsAndRejectsWrongPasswordOrCorruption() {
        val sample = "PK\u0003\u0004obra-segura-test-zip-bytes-1234567890".toByteArray()
        val encrypted = SecurityCrypto.encryptBackupBytes(sample, "ClaveSegura2026!")
        val decrypted = SecurityCrypto.decryptBackupBytes(encrypted, "ClaveSegura2026!")
        assertArrayEquals(sample, decrypted)

        var wrongFailed = false
        try {
            SecurityCrypto.decryptBackupBytes(encrypted, "otra-clave")
        } catch (_: Exception) {
            wrongFailed = true
        }
        assertTrue(wrongFailed)

        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        var tamperFailed = false
        try {
            SecurityCrypto.decryptBackupBytes(tampered, "ClaveSegura2026!")
        } catch (_: Exception) {
            tamperFailed = true
        }
        assertTrue(tamperFailed)
    }

    @Test
    fun recoveryCode_hasExpectedFormatAndNormalizes() {
        val code = SecurityCrypto.generateRecoveryCode()
        assertEquals(9, code.length)
        assertEquals('-', code[4])
        val normalized = SecurityCrypto.normalizeRecoveryCode(" ${code.lowercase()} ")
        assertEquals(8, normalized.length)
        assertFalse(normalized.contains("-"))
    }

    @Test
    fun reminderDays_identifiesCoursesDueForOptionalReview() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 1_750_000_000_000L
        val courses = listOf(sampleCourse("c1"), sampleCourse("c2"))
        val w1 = WorkerEntity(id = 1, fullName = "Ana", trade = "Limpieza")
        val oldSession = TrainingSessionEntity(
            id = 1, sessionUuid = "r1", courseId = "c1",
            courseTitleEs = "C1", courseTitleEn = "C1", courseVersion = "",
            courseWasDraft = true, companyName = "Co", supervisorName = "Sup",
            jobSite = "", talkLanguage = "es", isLegacyGroup = false, createdAtMillis = now - 35L * dayMs,
        )
        val recentSession = TrainingSessionEntity(
            id = 2, sessionUuid = "r2", courseId = "c2",
            courseTitleEs = "C2", courseTitleEn = "C2", courseVersion = "",
            courseWasDraft = true, companyName = "Co", supervisorName = "Sup",
            jobSite = "", talkLanguage = "es", isLegacyGroup = false, createdAtMillis = now - 10L * dayMs,
        )
        val sessions = listOf(
            SessionWithParticipants(
                session = oldSession,
                participants = listOf(
                    SessionParticipantEntity(
                        id = 1, sessionId = 1, workerId = 1, workerName = "Ana", workerTrade = "Limpieza",
                        correctAnswers = 5, totalQuestions = 5, scorePercent = 100,
                        status = ParticipantStatus.PASSED.dbValue, signaturePath = "",
                        signedAtMillis = now - 35L * dayMs,
                    ),
                ),
            ),
            SessionWithParticipants(
                session = recentSession,
                participants = listOf(
                    SessionParticipantEntity(
                        id = 2, sessionId = 2, workerId = 1, workerName = "Ana", workerTrade = "Limpieza",
                        correctAnswers = 4, totalQuestions = 5, scorePercent = 80,
                        status = ParticipantStatus.PASSED.dbValue, signaturePath = "",
                        signedAtMillis = now - 10L * dayMs,
                    ),
                ),
            ),
        )

        // Reminder disabled
        val off = TrainingLogic.workerCourseSummary(1L, sessions, courses, reminderDays = 0, nowMillis = now)
        assertTrue(off.dueForReviewCourses.isEmpty())
        assertEquals(0, TrainingLogic.countWorkersDueForReview(listOf(w1), sessions, courses, 0, now))

        // 30-day optional reminder: c1 (35 days ago) is due, c2 (10 days ago) is not
        val due30 = TrainingLogic.workerCourseSummary(1L, sessions, courses, reminderDays = 30, nowMillis = now)
        assertEquals(listOf("c1"), due30.dueForReviewCourses.map { it.id })
        assertEquals(1, TrainingLogic.countWorkersDueForReview(listOf(w1), sessions, courses, 30, now))

        // 60-day optional reminder: neither is due yet
        val due60 = TrainingLogic.workerCourseSummary(1L, sessions, courses, reminderDays = 60, nowMillis = now)
        assertTrue(due60.dueForReviewCourses.isEmpty())
        assertEquals(0, TrainingLogic.countWorkersDueForReview(listOf(w1), sessions, courses, 60, now))
    }

    private fun sampleCourse(id: String) = Course(
        id = id, icon = "shield", durationMinutes = 5, isDraft = true,
        draftNotice = LocalizedText("Borrador", "Draft"),
        title = LocalizedText("Curso $id", "Course $id"),
        summary = LocalizedText("Resumen", "Summary"),
        cards = emptyList(), questions = emptyList(),
    )
}
