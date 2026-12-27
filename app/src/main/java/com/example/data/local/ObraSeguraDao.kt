package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkerDao {
    @Query("SELECT * FROM workers ORDER BY isArchived ASC, fullName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE isArchived = 0 ORDER BY fullName COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<WorkerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(worker: WorkerEntity): Long

    @Update
    suspend fun update(worker: WorkerEntity)

    @Query("UPDATE workers SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM workers WHERE id = :id AND isArchived = 1")
    suspend fun deleteArchivedById(id: Long): Int

    @Query("DELETE FROM workers")
    suspend fun deleteAll()
}

@Dao
interface TrainingSessionDao {
    @Transaction
    @Query("SELECT * FROM training_sessions ORDER BY createdAtMillis DESC")
    fun observeAllWithParticipants(): Flow<List<SessionWithParticipants>>

    @Transaction
    @Query("SELECT * FROM training_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionWithParticipants(sessionId: Long): SessionWithParticipants?

    @Query("SELECT id FROM training_sessions WHERE sessionUuid = :uuid LIMIT 1")
    suspend fun findSessionIdByUuid(uuid: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: TrainingSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipants(participants: List<SessionParticipantEntity>)

    @Transaction
    suspend fun insertSessionWithParticipantsIfNew(
        session: TrainingSessionEntity,
        participantsBuilder: (sessionId: Long) -> List<SessionParticipantEntity>,
    ): Long {
        val existing = findSessionIdByUuid(session.sessionUuid)
        if (existing != null) return existing
        val sessionId = insertSession(session)
        insertParticipants(participantsBuilder(sessionId))
        return sessionId
    }

    @Query("SELECT signaturePath FROM session_participants WHERE workerId = :workerId AND signaturePath != ''")
    suspend fun getSignaturePathsForWorker(workerId: Long): List<String>

    @Query("SELECT DISTINCT sessionId FROM session_participants WHERE workerId = :workerId")
    suspend fun getSessionIdsForWorker(workerId: Long): List<Long>

    @Query("DELETE FROM session_participants WHERE workerId = :workerId")
    suspend fun deleteParticipantsForWorker(workerId: Long): Int

    @Query("SELECT COUNT(*) FROM session_participants WHERE sessionId = :sessionId")
    suspend fun countParticipantsInSession(sessionId: Long): Int

    @Query("DELETE FROM training_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long): Int

    @Query("SELECT COUNT(*) FROM session_participants WHERE signaturePath = :path")
    suspend fun countParticipantsUsingSignature(path: String): Int

    @Query("SELECT COUNT(*) FROM training_records WHERE signaturePath = :path")
    suspend fun countLegacyRecordsUsingSignature(path: String): Int

    @Query("DELETE FROM session_participants")
    suspend fun deleteAllParticipants()

    @Query("DELETE FROM training_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM training_records")
    suspend fun deleteAllLegacyRecords()
}
