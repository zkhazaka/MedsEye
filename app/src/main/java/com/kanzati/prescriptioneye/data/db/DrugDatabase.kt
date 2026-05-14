package com.kanzati.prescriptioneye.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DrugEntity::class, ScanHistoryEntity::class],
    version = 5,
    exportSchema = false
)
abstract class DrugDatabase : RoomDatabase() {

    abstract fun drugDao(): DrugDao
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        private const val DB_NAME = "prescription_eye_drugs.db"

        @Volatile
        private var INSTANCE: DrugDatabase? = null

        fun getInstance(context: Context): DrugDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    DrugDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
