package com.serifpersia.vesta.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.serifpersia.vesta.data.local.dao.DoseRecordDao
import com.serifpersia.vesta.data.local.dao.MedicationDao
import com.serifpersia.vesta.data.local.entity.DoseRecord
import com.serifpersia.vesta.data.local.entity.Medication

@Database(
    entities = [Medication::class, DoseRecord::class],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao
    abstract fun doseRecordDao(): DoseRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_3_4 = Migration(3, 4) { db ->
            db.execSQL("ALTER TABLE medications ADD COLUMN scheduleType TEXT NOT NULL DEFAULT 'daily'")
            db.execSQL("ALTER TABLE medications ADD COLUMN intervalDays INTEGER NOT NULL DEFAULT 1")
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "vesta_database",
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
