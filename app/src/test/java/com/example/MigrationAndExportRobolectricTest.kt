package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DeleteWorkerOutcome
import com.example.data.ObraSeguraRepository
import com.example.data.ParticipantDraftInput
import com.example.data.local.CourseRepository
import com.example.data.local.ObraSeguraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.SessionParticipantEntity
import com.example.data.local.SessionWithParticipants
import com.example.data.local.TrainingSessionEntity
import com.example.data.model.ParticipantStatus
import com.example.util.ExportHelper
import com.example.util.LocaleHelper
import com.example.util.SecurityCrypto
import com.example.util.TrainingLogic
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationAndExportRobolectricTest {

    @Test
    fun migration1To2_preservesLegacyTrainingRecordsAsGroup() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_v1_v2.db"
        context.deleteDatabase(dbName)

        // 1. Create a genuine v1 SQLite database manually
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fullName` TEXT NOT NULL,
                `trade` TEXT NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `training_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `courseId` TEXT NOT NULL,
                `courseTitleEs` TEXT NOT NULL,
                `courseTitleEn` TEXT NOT NULL,
                `companyName` TEXT NOT NULL,
                `workerIdsCsv` TEXT NOT NULL,
                `workerNamesCsv` TEXT NOT NULL,
                `correctAnswers` INTEGER NOT NULL,
                `totalQuestions` INTEGER NOT NULL,
                `scorePercent` INTEGER NOT NULL,
                `passed` INTEGER NOT NULL,
                `signaturePath` TEXT NOT NULL,
                `completedAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL(
            """
            INSERT INTO workers (id, fullName, trade, isArchived, createdAtMillis)
            VALUES (1, 'Juan Pérez', 'Albañil', 0, 1700000000000)
            """.trimIndent(),
        )
        rawDb.execSQL(
            """
            INSERT INTO training_records (
                id, courseId, courseTitleEs, courseTitleEn, companyName,
                workerIdsCsv, workerNamesCsv, correctAnswers, totalQuestions,
                scorePercent, passed, signaturePath, completedAtMillis
            ) VALUES (
                7, 'falls', 'Prevención de caídas', 'Fall Prevention', 'Obras Morales',
                '1,2', 'Juan Pérez (Albañil)|Ana López (Pintura)', 4, 5,
                80, 1, '/tmp/legacy.png', 1700000100000
            )
            """.trimIndent(),
        )
        rawDb.version = 1
        rawDb.close()

        // 2. Open with Room v3 — Room automatically runs MIGRATION_1_2 + MIGRATION_2_3 and validates schema
        val roomDb = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .addMigrations(ObraSeguraDatabase.MIGRATION_1_2, ObraSeguraDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val workers = roomDb.workerDao().observeAll().first()
            assertEquals(1, workers.size)
            assertEquals("Juan Pérez", workers[0].fullName)

            val sessions = roomDb.trainingSessionDao().observeAllWithParticipants().first()
            assertEquals(1, sessions.size)
            val s = sessions[0]
            assertTrue(s.session.isLegacyGroup)
            assertEquals("legacy_7", s.session.sessionUuid)
            assertEquals("falls", s.session.courseId)
            assertEquals(2, s.participants.size)
            assertEquals("Juan Pérez", s.participants[0].workerName)
            assertEquals("Albañil", s.participants[0].workerTrade)
            assertEquals(ParticipantStatus.PASSED, s.participants[0].participantStatus)
            assertTrue(s.participants[0].isLegacyGroup)
            assertEquals("Ana López", s.participants[1].workerName)
            assertEquals("Pintura", s.participants[1].workerTrade)
            assertTrue(s.participants[1].isLegacyGroup)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration2To3_backfillsParticipantLanguageFromSessionTalkLanguage() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_v2_v3.db"
        context.deleteDatabase(dbName)

        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE `workers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fullName` TEXT NOT NULL,
                `trade` TEXT NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL(
            """
            CREATE TABLE `training_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionUuid` TEXT NOT NULL,
                `courseId` TEXT NOT NULL,
                `courseTitleEs` TEXT NOT NULL,
                `courseTitleEn` TEXT NOT NULL,
                `courseVersion` TEXT NOT NULL,
                `courseWasDraft` INTEGER NOT NULL,
                `companyName` TEXT NOT NULL,
                `supervisorName` TEXT NOT NULL,
                `jobSite` TEXT NOT NULL,
                `talkLanguage` TEXT NOT NULL,
                `isLegacyGroup` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL(
            """
            CREATE TABLE `session_participants` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionId` INTEGER NOT NULL,
                `workerId` INTEGER NOT NULL,
                `workerName` TEXT NOT NULL,
                `workerTrade` TEXT NOT NULL,
                `correctAnswers` INTEGER NOT NULL,
                `totalQuestions` INTEGER NOT NULL,
                `scorePercent` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `signaturePath` TEXT NOT NULL,
                `signedAtMillis` INTEGER NOT NULL,
                `isLegacyGroup` INTEGER NOT NULL,
                FOREIGN KEY(`sessionId`) REFERENCES `training_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        rawDb.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_training_sessions_sessionUuid` ON `training_sessions` (`sessionUuid`)",
        )
        rawDb.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_session_participants_sessionId` ON `session_participants` (`sessionId`)",
        )
        rawDb.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_session_participants_workerId` ON `session_participants` (`workerId`)",
        )
        rawDb.execSQL(
            """
            CREATE TABLE `training_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `courseId` TEXT NOT NULL,
                `courseTitleEs` TEXT NOT NULL,
                `courseTitleEn` TEXT NOT NULL,
                `companyName` TEXT NOT NULL,
                `workerIdsCsv` TEXT NOT NULL,
                `workerNamesCsv` TEXT NOT NULL,
                `correctAnswers` INTEGER NOT NULL,
                `totalQuestions` INTEGER NOT NULL,
                `scorePercent` INTEGER NOT NULL,
                `passed` INTEGER NOT NULL,
                `signaturePath` TEXT NOT NULL,
                `completedAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL("INSERT INTO workers VALUES (1, 'Sofía Díaz', 'Limpieza', 0, 1700000000000)")
        rawDb.execSQL("INSERT INTO workers VALUES (2, 'John Miller', 'Construcción', 0, 1700000000000)")
        rawDb.execSQL(
            "INSERT INTO training_sessions VALUES (1, 's-es', 'falls', 'Caídas', 'Falls', '', 1, 'Co', 'Sup', '', 'es', 0, 1700000000000)",
        )
        rawDb.execSQL(
            "INSERT INTO training_sessions VALUES (2, 's-en', 'heat', 'Calor', 'Heat', '', 1, 'Co', 'Sup', '', 'en', 0, 1700000100000)",
        )
        rawDb.execSQL(
            "INSERT INTO session_participants VALUES (1, 1, 1, 'Sofía Díaz', 'Limpieza', 5, 5, 100, 'PASSED', '', 1700000005000, 0)",
        )
        rawDb.execSQL(
            "INSERT INTO session_participants VALUES (2, 2, 2, 'John Miller', 'Construcción', 4, 5, 80, 'PASSED', '', 1700000105000, 0)",
        )
        rawDb.version = 2
        rawDb.close()

        val roomDb = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .addMigrations(ObraSeguraDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val sessions = roomDb.trainingSessionDao().observeAllWithParticipants().first()
            assertEquals(2, sessions.size)
            val enSession = sessions.first { it.session.sessionUuid == "s-en" }
            val esSession = sessions.first { it.session.sessionUuid == "s-es" }
            assertEquals("en", enSession.participants[0].participantLanguage)
            assertEquals("es", esSession.participants[0].participantLanguage)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun quizOptions_correctIsLongestInAtMost10Of25QuestionsPerLanguageAndNeutralSpanish() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawJson = context.assets.open("courses.json").bufferedReader().use { it.readText() }
        assertFalse("Must use 'patas del enchufe' instead of 'clavijas'", rawJson.contains("clavijas", ignoreCase = true))
        assertFalse("Must use 'extensión múltiple' instead of 'regleta'", rawJson.contains("regleta", ignoreCase = true))

        val courses = CourseRepository(context).loadCourses(forceReload = true).getOrThrow()
        val allQuestions = courses.flatMap { it.questions }
        assertEquals(25, allQuestions.size)

        var esLongestCount = 0
        var esShortestCount = 0
        var enLongestCount = 0
        var enShortestCount = 0
        allQuestions.forEachIndexed { idx, q ->
            val esLens = q.options.es.map { it.length }
            val esCorrectLen = esLens[q.correctIndex]
            val esMaxLen = esLens.max()
            val esMinLen = esLens.min()
            val esSpread = (esMaxLen - esMinLen).toDouble() / esMaxLen.toDouble()
            assertTrue(
                "ES Q${idx + 1} option spread ${(esSpread * 100).toInt()}% exceeds 20% ($esLens)",
                esSpread <= 0.20,
            )
            if (esCorrectLen == esMaxLen) esLongestCount++
            if (esCorrectLen == esMinLen) esShortestCount++

            val enLens = q.options.en.map { it.length }
            val enCorrectLen = enLens[q.correctIndex]
            val enMaxLen = enLens.max()
            val enMinLen = enLens.min()
            val enSpread = (enMaxLen - enMinLen).toDouble() / enMaxLen.toDouble()
            assertTrue(
                "EN Q${idx + 1} option spread ${(enSpread * 100).toInt()}% exceeds 20% ($enLens)",
                enSpread <= 0.20,
            )
            if (enCorrectLen == enMaxLen) enLongestCount++
            if (enCorrectLen == enMinLen) enShortestCount++
        }
        val esMiddleCount = allQuestions.size - esLongestCount - esShortestCount
        val enMiddleCount = allQuestions.size - enLongestCount - enShortestCount
        assertTrue("ES longest=$esLongestCount/25 (must be 6..10)", esLongestCount in 6..10)
        assertTrue("ES shortest=$esShortestCount/25 (must be 6..10)", esShortestCount in 6..10)
        assertTrue("ES middle=$esMiddleCount/25 (must be >=5)", esMiddleCount >= 5)
        assertTrue("EN longest=$enLongestCount/25 (must be 6..10)", enLongestCount in 6..10)
        assertTrue("EN shortest=$enShortestCount/25 (must be 6..10)", enShortestCount in 6..10)
        assertTrue("EN middle=$enMiddleCount/25 (must be >=5)", enMiddleCount >= 5)
    }

    @Test
    fun timeFormatting_uses12HourClockAndPhoneTimezone() {
        val originalTz = TimeZone.getDefault()
        try {
            // 2026-06-15 18:30:00 UTC -> 14:30 (2:30 PM) in America/New_York, 11:30 (11:30 AM) in America/Los_Angeles
            val sampleUtcMillis = 1781548200000L
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val nyEn = LocaleHelper.formatDateTime(sampleUtcMillis, "en")
            val nyEs = LocaleHelper.formatDateTime(sampleUtcMillis, "es")
            val nyTable = LocaleHelper.formatTime12hWithDate(sampleUtcMillis, "en")
            assertTrue("Expected 2:30 in NY EN, got: $nyEn", nyEn.contains("2:30"))
            assertTrue("Expected PM in NY EN, got: $nyEn", nyEn.contains("PM", ignoreCase = true))
            assertTrue("Expected 2:30 in NY ES, got: $nyEs", nyEs.contains("2:30"))
            assertTrue("Expected 2:30 PM in table, got: $nyTable", nyTable.contains("2:30") && nyTable.contains("PM", ignoreCase = true))

            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val laEn = LocaleHelper.formatDateTime(sampleUtcMillis, "en")
            assertTrue("Expected 11:30 in LA EN, got: $laEn", laEn.contains("11:30"))
            assertTrue("Expected AM in LA EN, got: $laEn", laEn.contains("AM", ignoreCase = true))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun mixedLanguages_englishSupervisorTwoSpanishOneEnglishWorkers_englishExport() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ObraSeguraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ObraSeguraRepository(
                context = context,
                workerDao = db.workerDao(),
                sessionDao = db.trainingSessionDao(),
                preferences = PreferencesRepository(context),
                courseRepository = CourseRepository(context),
            )
            val w1 = repo.addWorker("Juan Pérez", "Albañil")
            val w2 = repo.addWorker("Rosa Gómez", "Limpieza")
            val w3 = repo.addWorker("Mike Davis", "Carpentry")
            val course = repo.loadCourses(true).getOrThrow().first()
            val saved = repo.saveTrainingSession(
                sessionUuid = "mixed-lang-1",
                course = course,
                companyName = "Apex Builders",
                supervisorName = "Sarah Lee",
                jobSite = "Site 4",
                talkLanguage = "en",
                participants = listOf(
                    ParticipantDraftInput(w1, "Juan Pérez", "Albañil", 5, 5, 100, ParticipantStatus.PASSED, "", 1700000001000L, "es"),
                    ParticipantDraftInput(w2, "Rosa Gómez", "Limpieza", 4, 5, 80, ParticipantStatus.PASSED, "", 1700000002000L, "es"),
                    ParticipantDraftInput(w3, "Mike Davis", "Carpentry", 3, 5, 60, ParticipantStatus.FAILED, "", 1700000003000L, "en"),
                ),
            )
            val englishCtx = LocaleHelper.createLocalizedContext(context, "en")
            val pages = ExportHelper.paginateParticipants(englishCtx, saved.participants, saved.session.courseWasDraft)
            assertEquals(1, pages.size)
            assertEquals(3, pages[0].size)

            val csv = ExportHelper.generateCsv(englishCtx, listOf(saved), "en").getOrThrow()
            val lines = csv.readText(Charsets.UTF_8).removePrefix("\uFEFF").trimEnd().lines()
            assertEquals(4, lines.size)
            assertTrue("Worker 1 language must be es: ${lines[1]}", lines[1].contains("\"es\""))
            assertTrue("Worker 2 language must be es: ${lines[2]}", lines[2].contains("\"es\""))
            assertTrue("Worker 3 language must be en: ${lines[3]}", lines[3].contains("\"en\""))
        } finally {
            db.close()
        }
    }

    @Test
    fun pbkdf2AndLegacyPinVerification_workCorrectly() {
        val salt = SecurityCrypto.generateSaltBase64()
        val hash = SecurityCrypto.hashSecretPbkdf2("482913", salt)
        assertTrue(SecurityCrypto.verifySecretPbkdf2("482913", salt, hash))
        assertFalse(SecurityCrypto.verifySecretPbkdf2("000000", salt, hash))

        val legacyHash = SecurityCrypto.hashLegacyPinSha256("1234")
        assertEquals(legacyHash, SecurityCrypto.hashLegacyPinSha256("1234"))
        assertTrue(legacyHash != SecurityCrypto.hashLegacyPinSha256("9999"))
    }

    @Test
    fun coursesJson_hasAll5DraftCoursesWithUniqueIllustrationsAnd911Notes() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CourseRepository(context)
        val courses = repo.loadCourses(forceReload = true).getOrThrow()

        assertEquals(5, courses.size)
        val allImageKeys = mutableSetOf<String>()
        var emergencyCount = 0
        courses.forEach { course ->
            assertTrue("Course ${course.id} must stay draft", course.isDraft)
            assertEquals("", course.version)
            assertEquals("", course.reviewDate)
            assertEquals("", course.reviewerName)
            assertEquals(6, course.cards.size)
            assertEquals(5, course.questions.size)
            course.cards.forEach { card ->
                assertTrue("Duplicate imageKey: ${card.imageKey}", allImageKeys.add(card.imageKey))
                if (card.emergencyNote != null) emergencyCount++
            }
        }
        assertEquals(30, allImageKeys.size)
        assertTrue("Expected 911 emergency notes on critical cards", emergencyCount >= 5)
        val chemCourse = courses.first { it.id == "chemical_safety" }
        assertTrue(chemCourse.isDraft)
        assertTrue(
            "chemical_safety must include 911 note in Spanish",
            chemCourse.cards.any { it.emergencyNote?.es?.contains("911") == true },
        )
        assertTrue(
            "chemical_safety must include 911 note in English",
            chemCourse.cards.any { it.emergencyNote?.en?.contains("911") == true },
        )
    }

    @Test
    fun pdfPagination_handles1_9_11_And30ParticipantsWithLongNamesAndDraftBanner() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val localized = LocaleHelper.createLocalizedContext(context, "es")
        val sigFile = createDummySignature(context, "test_pdf_sig.png")

        val counts = listOf(1, 9, 11, 30)
        val pageCounts = mutableMapOf<Int, Int>()

        counts.forEach { count ->
            val wasDraft = (count != 9)
            val swp = buildSessionWithCount(count, sigFile.absolutePath, wasDraft = wasDraft)
            val pages = ExportHelper.paginateParticipants(localized, swp.participants, wasDraft)
            val totalRows = pages.sumOf { it.size }
            assertEquals("No participant may be dropped for count=$count", count, totalRows)

            val maxAvailable = ExportHelper.maxTableBottomY() - ExportHelper.tableStartY(wasDraft)
            pages.forEachIndexed { pageIdx, pageRows ->
                val usedHeight = pageRows.sumOf { ExportHelper.measureRowHeight(localized, it).toDouble() }
                assertTrue(
                    "Page ${pageIdx + 1} for $count participants overflows footer ($usedHeight > $maxAvailable)",
                    usedHeight <= maxAvailable + 0.01,
                )
            }
            pageCounts[count] = pages.size
        }

        // Draft banner shifts tableStartY down by 26pt vs non-draft
        assertEquals(26f, ExportHelper.tableStartY(true) - ExportHelper.tableStartY(false), 0.01f)
        assertEquals(1, pageCounts[1])
        assertTrue("11 participants with long names should use >= 2 pages", (pageCounts[11] ?: 0) >= 2)
        assertTrue("30 participants with long names should use >= 3 pages", (pageCounts[30] ?: 0) >= 3)
        sigFile.delete()
    }

    @Test
    fun csvGeneration_includesUtf8BomOneRowPerWorkerAndNeutralizesFormulas() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val localized = LocaleHelper.createLocalizedContext(context, "es")
        val swp = SessionWithParticipants(
            session = TrainingSessionEntity(
                id = 1, sessionUuid = "csv-1", courseId = "heat",
                courseTitleEs = "Calor extremo", courseTitleEn = "Extreme Heat",
                courseVersion = "", courseWasDraft = true, companyName = "Constructora =Mal",
                supervisorName = "Carlos", jobSite = "+Obra Norte", talkLanguage = "es",
                isLegacyGroup = false, createdAtMillis = 1700000000000L,
            ),
            participants = listOf(
                SessionParticipantEntity(
                    id = 1, sessionId = 1, workerId = 1, workerName = "=SUM(A1)", workerTrade = "@Oficio",
                    correctAnswers = 4, totalQuestions = 5, scorePercent = 80,
                    status = ParticipantStatus.PASSED.dbValue, signaturePath = "", signedAtMillis = 1700000005000L,
                ),
                SessionParticipantEntity(
                    id = 2, sessionId = 1, workerId = 2, workerName = "José Núñez", workerTrade = "Jardinería",
                    correctAnswers = 0, totalQuestions = 0, scorePercent = 0,
                    status = ParticipantStatus.ATTENDED_ONLY.dbValue, signaturePath = "", signedAtMillis = 1700000009000L,
                ),
            ),
        )

        val csvFile = ExportHelper.generateCsv(localized, listOf(swp), "es").getOrThrow()
        val rawBytes = csvFile.readBytes()
        // Verify UTF-8 BOM: EF BB BF
        assertEquals(0xEF.toByte(), rawBytes[0])
        assertEquals(0xBB.toByte(), rawBytes[1])
        assertEquals(0xBF.toByte(), rawBytes[2])

        val lines = csvFile.readText(Charsets.UTF_8).removePrefix("\uFEFF").trimEnd().lines()
        assertEquals(3, lines.size) // header + 2 workers
        assertTrue(lines[1].contains("\"'=SUM(A1)\""))
        assertTrue(lines[1].contains("\"'@Oficio\""))
        assertTrue(lines[1].contains("\"'+Obra Norte\""))
        assertTrue(lines[2].contains("José Núñez"))
    }

    @Test
    fun endToEndFlow_workerCourseQuizSignatureDuplicateGuardPdfAndCsv() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ObraSeguraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ObraSeguraRepository(
                context = context,
                workerDao = db.workerDao(),
                sessionDao = db.trainingSessionDao(),
                preferences = PreferencesRepository(context),
                courseRepository = CourseRepository(context),
            )
            val w1 = repo.addWorker("Pedro Gómez", "Albañil")
            val w2 = repo.addWorker("Lucía Herrera", "Limpieza")
            val course = repo.loadCourses(true).getOrThrow().first()

            val bmp = createDummyBitmap()
            val sig1 = repo.saveSignaturePng(bmp, "e2e_1")
            val sig2 = repo.saveSignaturePng(bmp, "e2e_2")
            assertTrue(File(sig1).exists())
            assertTrue(File(sig2).exists())

            val (p1Status, p1Pct) = TrainingLogic.evaluateStatus(true, 4, 5)
            val (p2Status, p2Pct) = TrainingLogic.evaluateStatus(false, 0, 0)
            val inputs = listOf(
                ParticipantDraftInput(w1, "Pedro Gómez", "Albañil", 4, 5, p1Pct, p1Status, sig1, System.currentTimeMillis()),
                ParticipantDraftInput(w2, "Lucía Herrera", "Limpieza", 0, 0, p2Pct, p2Status, sig2, System.currentTimeMillis()),
            )

            // Save twice with same sessionUuid -> must NOT duplicate
            val saved1 = repo.saveTrainingSession(
                sessionUuid = "e2e-uuid-unique-1",
                course = course,
                companyName = "Obras Prueba",
                supervisorName = "Carlos",
                jobSite = "Calle 5",
                talkLanguage = "es",
                participants = inputs,
            )
            val saved2 = repo.saveTrainingSession(
                sessionUuid = "e2e-uuid-unique-1",
                course = course,
                companyName = "Obras Prueba",
                supervisorName = "Carlos",
                jobSite = "Calle 5",
                talkLanguage = "es",
                participants = inputs,
            )
            assertEquals(saved1.session.id, saved2.session.id)
            val allSessions = repo.allSessionsFlow.first()
            assertEquals(1, allSessions.size)
            assertEquals(2, allSessions[0].participants.size)
            assertEquals(ParticipantStatus.PASSED, allSessions[0].participants[0].participantStatus)
            assertEquals(ParticipantStatus.ATTENDED_ONLY, allSessions[0].participants[1].participantStatus)

            val localized = LocaleHelper.createLocalizedContext(context, "es")
            val pages = ExportHelper.paginateParticipants(localized, allSessions[0].participants, allSessions[0].session.courseWasDraft)
            assertEquals(1, pages.size)
            assertEquals(2, pages[0].size)
            val csv = ExportHelper.generateCsv(localized, allSessions, "es").getOrThrow()
            assertTrue(csv.exists() && csv.length() > 100L)
        } finally {
            db.close()
        }
    }

    @Test
    fun deleteArchivedWorker_removesOnlyThatWorkerParticipantsAndUnsharedSignatures() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ObraSeguraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val sigUniqueA = createDummySignature(context, "del_unique_a.png")
        val sigSoloA = createDummySignature(context, "del_solo_a.png")
        val sigUniqueB = createDummySignature(context, "del_unique_b.png")
        val sigShared = createDummySignature(context, "del_shared.png")
        try {
            val repo = ObraSeguraRepository(
                context = context,
                workerDao = db.workerDao(),
                sessionDao = db.trainingSessionDao(),
                preferences = PreferencesRepository(context),
                courseRepository = CourseRepository(context),
                database = db,
            )
            val workerA = repo.addWorker("Elena Archivada", "Limpieza")
            val workerB = repo.addWorker("Mateo Activo", "Construcción")
            val course = repo.loadCourses(true).getOrThrow().first()

            // Session 1: Worker A (unique sig A) and Worker B (unique sig B)
            repo.saveTrainingSession(
                sessionUuid = "del-session-1",
                course = course,
                companyName = "Obras Prueba",
                supervisorName = "Carlos",
                jobSite = "Obra 1",
                talkLanguage = "es",
                participants = listOf(
                    ParticipantDraftInput(workerA, "Elena Archivada", "Limpieza", 4, 5, 80, ParticipantStatus.PASSED, sigUniqueA.absolutePath, 1700000001000L),
                    ParticipantDraftInput(workerB, "Mateo Activo", "Construcción", 5, 5, 100, ParticipantStatus.PASSED, sigUniqueB.absolutePath, 1700000002000L),
                ),
            )
            // Session 2: Both A and B share sigShared
            repo.saveTrainingSession(
                sessionUuid = "del-session-2",
                course = course,
                companyName = "Obras Prueba",
                supervisorName = "Carlos",
                jobSite = "Obra 2",
                talkLanguage = "es",
                participants = listOf(
                    ParticipantDraftInput(workerA, "Elena Archivada", "Limpieza", 0, 0, 0, ParticipantStatus.ATTENDED_ONLY, sigShared.absolutePath, 1700000003000L),
                    ParticipantDraftInput(workerB, "Mateo Activo", "Construcción", 4, 5, 80, ParticipantStatus.PASSED, sigShared.absolutePath, 1700000004000L),
                ),
            )
            // Session 3: SOLO Worker A (must be deleted when A is removed so no empty session remains)
            repo.saveTrainingSession(
                sessionUuid = "del-session-solo-a",
                course = course,
                companyName = "Obras Prueba",
                supervisorName = "Carlos",
                jobSite = "Obra 3",
                talkLanguage = "es",
                participants = listOf(
                    ParticipantDraftInput(workerA, "Elena Archivada", "Limpieza", 5, 5, 100, ParticipantStatus.PASSED, sigSoloA.absolutePath, 1700000005000L),
                ),
            )

            // Guard: active worker B MUST NOT be deletable
            val activeDeleteResult = repo.deleteArchivedWorker(workerB)
            assertEquals(DeleteWorkerOutcome.NOT_FOUND_OR_ACTIVE, activeDeleteResult)
            assertEquals(2, repo.allWorkersFlow.first().size)

            // Archive worker A
            repo.setWorkerArchived(workerA, true)

            // Guard: archived worker A inside a pending talk MUST be blocked without deleting anything
            val blockedResult = repo.deleteArchivedWorker(workerA, activeDraftWorkerIds = setOf(workerA))
            assertEquals(DeleteWorkerOutcome.BLOCKED_PENDING_TALK, blockedResult)
            assertEquals(2, repo.allWorkersFlow.first().size)
            assertEquals(3, repo.allSessionsFlow.first().size)
            assertTrue("Signature must remain when deletion is blocked", sigUniqueA.exists())
            assertTrue("Solo signature must remain when deletion is blocked", sigSoloA.exists())

            // Now pending talk is gone -> delete archived worker A in a single transaction
            val archivedDeleteResult = repo.deleteArchivedWorker(workerA, activeDraftWorkerIds = emptySet())
            assertEquals(DeleteWorkerOutcome.DELETED, archivedDeleteResult)

            val remainingWorkers = repo.allWorkersFlow.first()
            assertEquals(1, remainingWorkers.size)
            assertEquals(workerB, remainingWorkers[0].id)

            val remainingSessions = repo.allSessionsFlow.first()
            assertEquals("Solo session with 0 participants must be deleted", 2, remainingSessions.size)
            assertFalse(remainingSessions.any { it.session.sessionUuid == "del-session-solo-a" })
            val allParticipants = remainingSessions.flatMap { it.participants }
            assertEquals("Only worker B's 2 participants must remain", 2, allParticipants.size)
            assertTrue(allParticipants.all { it.workerId == workerB })

            assertFalse("Unreferenced signature of archived worker A must be deleted", sigUniqueA.exists())
            assertFalse("Unreferenced solo signature of archived worker A must be deleted", sigSoloA.exists())
            assertTrue("Worker B's signature must remain", sigUniqueB.exists())
            assertTrue("Shared signature still referenced by worker B must remain", sigShared.exists())
        } finally {
            db.close()
            sigUniqueA.delete()
            sigSoloA.delete()
            sigUniqueB.delete()
            sigShared.delete()
        }
    }

    private fun buildSessionWithCount(
        count: Int,
        signaturePath: String,
        wasDraft: Boolean,
    ): SessionWithParticipants {
        val session = TrainingSessionEntity(
            id = count.toLong(),
            sessionUuid = "pdf-test-$count",
            courseId = "falls",
            courseTitleEs = "Prevención de caídas en obra residencial y comercial",
            courseTitleEn = "Fall Prevention",
            courseVersion = "",
            courseWasDraft = wasDraft,
            companyName = "Construcciones Morales y Asociados del Norte LLC",
            supervisorName = "Carlos Eduardo Rivera Morales",
            jobSite = "Proyecto Avenida Central 450, Edificio B",
            talkLanguage = "es",
            isLegacyGroup = false,
            createdAtMillis = 1700000000000L,
        )
        val participants = (1..count).map { idx ->
            val status = when {
                idx % 3 == 0 -> ParticipantStatus.ATTENDED_ONLY
                idx % 4 == 0 -> ParticipantStatus.FAILED
                else -> ParticipantStatus.PASSED
            }
            SessionParticipantEntity(
                id = idx.toLong(),
                sessionId = count.toLong(),
                workerId = idx.toLong(),
                workerName = "María Fernanda de los Ángeles Rodríguez Hernández Villalobos #$idx",
                workerTrade = "Instalación y mantenimiento general",
                correctAnswers = when (status) {
                    ParticipantStatus.PASSED -> 5
                    ParticipantStatus.FAILED -> 2
                    ParticipantStatus.ATTENDED_ONLY -> 0
                },
                totalQuestions = if (status == ParticipantStatus.ATTENDED_ONLY) 0 else 5,
                scorePercent = when (status) {
                    ParticipantStatus.PASSED -> 100
                    ParticipantStatus.FAILED -> 40
                    ParticipantStatus.ATTENDED_ONLY -> 0
                },
                status = status.dbValue,
                signaturePath = signaturePath,
                signedAtMillis = 1700000000000L + idx * 60_000L,
                isLegacyGroup = false,
            )
        }
        return SessionWithParticipants(session, participants)
    }

    private fun createDummyBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(240, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(20f, 70f, 200f, 30f, paint)
        return bmp
    }

    private fun createDummySignature(context: Context, name: String): File {
        val file = File(context.cacheDir, name)
        FileOutputStream(file).use { out ->
            createDummyBitmap().compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        return file
    }
}
