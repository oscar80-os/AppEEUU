package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WorkerEntity::class, TrainingRecordEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ObraSeguraDatabase : RoomDatabase() {
    abstract fun workerDao(): WorkerDao
    abstract fun trainingRecordDao(): TrainingRecordDao

    companion object {
        @Volatile
        private var INSTANCE: ObraSeguraDatabase? = null

        fun getInstance(context: Context): ObraSeguraDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ObraSeguraDatabase::class.java,
                    "obra_segura.db",
                ).build().also { INSTANCE = it }
            }
    }
}
