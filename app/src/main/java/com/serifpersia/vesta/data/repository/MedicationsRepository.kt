package com.serifpersia.vesta.data.repository

import com.serifpersia.vesta.data.local.dao.DoseRecordDao
import com.serifpersia.vesta.data.local.dao.MedicationDao
import com.serifpersia.vesta.data.local.entity.DoseRecord
import com.serifpersia.vesta.data.local.entity.DoseStatus
import com.serifpersia.vesta.data.local.entity.Medication
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class MedicationsRepository(
    private val medicationDao: MedicationDao,
    private val doseRecordDao: DoseRecordDao,
) {
    fun getAllMedications(): Flow<List<Medication>> = medicationDao.getAllMedications()

    fun getEnabledMedications(): Flow<List<Medication>> = medicationDao.getEnabledMedications()

    suspend fun getMedicationById(id: Long): Medication? = medicationDao.getMedicationById(id)

    fun getMedicationByIdFlow(id: Long): Flow<Medication?> = medicationDao.getMedicationByIdFlow(id)

    suspend fun insert(medication: Medication): Long = medicationDao.insert(medication)

    suspend fun update(medication: Medication) = medicationDao.update(medication)

    suspend fun delete(medication: Medication) = medicationDao.delete(medication)

    suspend fun deleteById(id: Long) = medicationDao.deleteById(id)

    fun getEnabledCount(): Flow<Int> = medicationDao.getEnabledCount()

    fun getRecordsForMedication(medicationId: Long): Flow<List<DoseRecord>> =
        doseRecordDao.getRecordsForMedication(medicationId)

    fun getRecentRecords(limit: Int = 50): Flow<List<DoseRecord>> =
        doseRecordDao.getRecentRecords(limit)

    suspend fun recordDose(medicationId: Long, status: DoseStatus, scheduledTime: String = "") {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        val endOfDay = cal.timeInMillis

        val existing = doseRecordDao.getRecordForMedicationAndTime(
            medicationId, scheduledTime, startOfDay, endOfDay
        )
        if (existing != null) {
            doseRecordDao.update(existing.copy(status = status))
        } else {
            doseRecordDao.insert(
                DoseRecord(
                    medicationId = medicationId,
                    status = status,
                    scheduledTime = scheduledTime,
                )
            )
        }
    }

    suspend fun getAdherenceForToday(): Float? {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        val endOfDay = cal.timeInMillis
        return doseRecordDao.getAdherenceForDay(startOfDay, endOfDay)
    }

    fun getRecordsForDay(startOfDay: Long, endOfDay: Long): Flow<List<DoseRecord>> =
        doseRecordDao.getRecordsForDay(startOfDay, endOfDay)

    suspend fun hasTakenDoseToday(medicationId: Long, scheduledTime: String): Boolean {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        val endOfDay = cal.timeInMillis

        val records = doseRecordDao.getRecordsForMedicationDay(
            medicationId, startOfDay, endOfDay
        )
        return records.any { it.status == DoseStatus.TAKEN }
    }

    suspend fun clearAllHistory() {
        doseRecordDao.clearAllRecords()
    }

    suspend fun clearHistoryForMedication(medicationId: Long) {
        doseRecordDao.clearRecordsForMedication(medicationId)
    }
}
