package com.serifpersia.vesta.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.serifpersia.vesta.data.local.entity.DoseRecord
import com.serifpersia.vesta.data.local.entity.DoseStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DoseRecordDao {
    @Insert
    suspend fun insert(record: DoseRecord)

    @Query("""
        SELECT * FROM dose_records 
        WHERE medicationId = :medicationId 
        ORDER BY timestamp DESC
    """)
    fun getRecordsForMedication(medicationId: Long): Flow<List<DoseRecord>>

    @Query("""
        SELECT * FROM dose_records 
        ORDER BY timestamp DESC 
        LIMIT :limit
    """)
    fun getRecentRecords(limit: Int = 50): Flow<List<DoseRecord>>

    @Query("""
        SELECT * FROM dose_records 
        WHERE timestamp BETWEEN :startOfDay AND :endOfDay
        ORDER BY timestamp ASC
    """)
    fun getRecordsForDay(startOfDay: Long, endOfDay: Long): Flow<List<DoseRecord>>

    @Query("""
        SELECT COUNT(*) FROM dose_records 
        WHERE medicationId = :medicationId 
        AND timestamp BETWEEN :startOfDay AND :endOfDay
        AND status = :status
    """)
    suspend fun getRecordCountForDay(
        medicationId: Long,
        startOfDay: Long,
        endOfDay: Long,
        status: DoseStatus,
    ): Int

    @Query("""
        SELECT COUNT(*) FROM dose_records 
        WHERE medicationId = :medicationId 
        AND timestamp BETWEEN :startOfDay AND :endOfDay
    """)
    suspend fun getTotalRecordCountForDay(
        medicationId: Long,
        startOfDay: Long,
        endOfDay: Long,
    ): Int

    @Query("""
        SELECT SUM(CASE WHEN status = 'TAKEN' THEN 1 ELSE 0 END) * 1.0 / 
               CASE WHEN COUNT(*) = 0 THEN 1 ELSE COUNT(*) END
        FROM dose_records 
        WHERE timestamp BETWEEN :startOfDay AND :endOfDay
    """)
    suspend fun getAdherenceForDay(startOfDay: Long, endOfDay: Long): Float?

    @Query("""
        SELECT * FROM dose_records 
        WHERE medicationId = :medicationId 
        AND timestamp BETWEEN :startOfDay AND :endOfDay
        ORDER BY timestamp DESC
    """)
    suspend fun getRecordsForMedicationDay(
        medicationId: Long,
        startOfDay: Long,
        endOfDay: Long,
    ): List<DoseRecord>

    @Query("""
        SELECT * FROM dose_records 
        WHERE medicationId = :medicationId 
        AND scheduledTime = :scheduledTime 
        AND timestamp BETWEEN :startOfDay AND :endOfDay 
        LIMIT 1
    """)
    suspend fun getRecordForMedicationAndTime(
        medicationId: Long,
        scheduledTime: String,
        startOfDay: Long,
        endOfDay: Long,
    ): DoseRecord?

    @Update
    suspend fun update(record: DoseRecord)

    @Query("DELETE FROM dose_records")
    suspend fun clearAllRecords()

    @Query("DELETE FROM dose_records WHERE medicationId = :medicationId")
    suspend fun clearRecordsForMedication(medicationId: Long)
}
