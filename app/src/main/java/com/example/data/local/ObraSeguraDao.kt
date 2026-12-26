package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    @Query("DELETE FROM workers")
    suspend fun deleteAll()
}

@Dao
interface TrainingRecordDao {
    @Query("SELECT * FROM training_records ORDER BY completedAtMillis DESC")
    fun observeAll(): Flow<List<TrainingRecordEntity>>

    @Query("SELECT * FROM training_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TrainingRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: TrainingRecordEntity): Long

    @Query("DELETE FROM training_records")
    suspend fun deleteAll()
}
