package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WorkerEntity::class,
        TrainingRecordEntity::class,
        TrainingSessionEntity::class,
        SessionParticipantEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class ObraSeguraDatabase : RoomDatabase() {
    abstract fun workerDao(): WorkerDao
    abstract fun trainingSessionDao(): TrainingSessionDao

    companion object {
        const val DATABASE_NAME = "obra_segura.db"

        /**
         * Lossless migration v1 -> v2: creates training_sessions & session_participants
         * and copies all legacy v1 training_records flagged as isLegacyGroup = 1.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `training_sessions` (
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
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_training_sessions_sessionUuid` ON `training_sessions` (`sessionUuid`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `session_participants` (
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_session_participants_sessionId` ON `session_participants` (`sessionId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_session_participants_workerId` ON `session_participants` (`workerId`)",
                )

                // Migrate existing v1 training_records without losing data
                val cursor = db.query(
                    """
                    SELECT id, courseId, courseTitleEs, courseTitleEn, companyName,
                           workerIdsCsv, workerNamesCsv, correctAnswers, totalQuestions,
                           scorePercent, passed, signaturePath, completedAtMillis
                    FROM training_records
                    """.trimIndent(),
                )
                cursor.use { c ->
                    while (c.moveToNext()) {
                        val legacyId = c.getLong(0)
                        val courseId = c.getString(1) ?: ""
                        val titleEs = c.getString(2) ?: ""
                        val titleEn = c.getString(3) ?: ""
                        val company = c.getString(4) ?: ""
                        val workerIdsRaw = c.getString(5) ?: ""
                        val workerNamesRaw = c.getString(6) ?: ""
                        val correct = c.getInt(7)
                        val total = c.getInt(8)
                        val percent = c.getInt(9)
                        val passed = c.getInt(10) == 1
                        val sigPath = c.getString(11) ?: ""
                        val completedAt = c.getLong(12)

                        val uuid = "legacy_$legacyId"
                        db.execSQL(
                            """
                            INSERT OR IGNORE INTO training_sessions (
                                sessionUuid, courseId, courseTitleEs, courseTitleEn,
                                courseVersion, courseWasDraft, companyName, supervisorName,
                                jobSite, talkLanguage, isLegacyGroup, createdAtMillis
                            ) VALUES (?, ?, ?, ?, '', 1, ?, '', '', 'es', 1, ?)
                            """.trimIndent(),
                            arrayOf<Any>(uuid, courseId, titleEs, titleEn, company, completedAt),
                        )

                        val sessionIdCursor = db.query(
                            "SELECT id FROM training_sessions WHERE sessionUuid = ? LIMIT 1",
                            arrayOf(uuid),
                        )
                        val sessionId = sessionIdCursor.use { sc ->
                            if (sc.moveToFirst()) sc.getLong(0) else -1L
                        }
                        if (sessionId <= 0L) continue

                        val ids = workerIdsRaw.split(",").map { it.trim().toLongOrNull() ?: 0L }
                        val names = workerNamesRaw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                        val status = if (total <= 0) {
                            "ATTENDED_ONLY"
                        } else if (passed && percent >= 80) {
                            "PASSED"
                        } else {
                            "FAILED"
                        }
                        names.forEachIndexed { idx, rawLabel ->
                            val workerId = ids.getOrElse(idx) { 0L }
                            val parenStart = rawLabel.lastIndexOf(" (")
                            val parsedName = if (parenStart > 0 && rawLabel.endsWith(")")) {
                                rawLabel.substring(0, parenStart).trim()
                            } else {
                                rawLabel
                            }
                            val parsedTrade = if (parenStart > 0 && rawLabel.endsWith(")")) {
                                rawLabel.substring(parenStart + 2, rawLabel.length - 1).trim()
                            } else {
                                ""
                            }
                            db.execSQL(
                                """
                                INSERT INTO session_participants (
                                    sessionId, workerId, workerName, workerTrade,
                                    correctAnswers, totalQuestions, scorePercent, status,
                                    signaturePath, signedAtMillis, isLegacyGroup
                                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)
                                """.trimIndent(),
                                arrayOf<Any>(
                                    sessionId,
                                    workerId,
                                    parsedName,
                                    parsedTrade,
                                    correct,
                                    total,
                                    percent,
                                    status,
                                    sigPath,
                                    completedAt,
                                ),
                            )
                        }
                    }
                }
            }
        }

        /**
         * Lossless migration v2 -> v3: adds participantLanguage to session_participants
         * and backfills existing rows from their parent training_sessions.talkLanguage.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `session_participants` ADD COLUMN `participantLanguage` TEXT NOT NULL DEFAULT 'es'",
                )
                db.execSQL(
                    """
                    UPDATE `session_participants`
                    SET `participantLanguage` = COALESCE(
                        (SELECT `talkLanguage` FROM `training_sessions` WHERE `training_sessions`.`id` = `session_participants`.`sessionId`),
                        'es'
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var INSTANCE: ObraSeguraDatabase? = null

        fun getInstance(context: Context): ObraSeguraDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ObraSeguraDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
