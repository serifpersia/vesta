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

    fun isDueToday(medication: Medication): Boolean {
        val cal = Calendar.getInstance()
        return when (medication.scheduleType) {
            "weekly" -> {
                val today = cal.get(Calendar.DAY_OF_WEEK)
                medication.daysOfWeek.split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .contains(today)
            }
            "interval" -> {
                if (medication.intervalDays <= 1) return true
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = medication.createdAt
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val todayCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val daysSince = ((todayCal.timeInMillis - startCal.timeInMillis) / (1000L * 60 * 60 * 24)).toInt()
                daysSince >= 0 && daysSince % medication.intervalDays == 0
            }
            else -> true
        }
    }

    fun nextDueDate(medication: Medication): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        when (medication.scheduleType) {
            "daily" -> return cal.timeInMillis

            "weekly" -> {
                val selectedDays = medication.daysOfWeek.split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .sorted()
                if (selectedDays.isEmpty()) return cal.timeInMillis

                val today = cal.get(Calendar.DAY_OF_WEEK)
                for (offset in 0..7) {
                    val checkCal = Calendar.getInstance().apply {
                        timeInMillis = cal.timeInMillis
                        add(Calendar.DAY_OF_YEAR, offset)
                    }
                    val dayOfWeek = checkCal.get(Calendar.DAY_OF_WEEK)
                    if (selectedDays.contains(dayOfWeek)) {
                        return checkCal.timeInMillis
                    }
                }
                return cal.timeInMillis
            }

            "interval" -> {
                if (medication.intervalDays <= 1) return cal.timeInMillis

                val startCal = Calendar.getInstance().apply {
                    timeInMillis = medication.createdAt
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val daysSince = ((cal.timeInMillis - startCal.timeInMillis) / (1000L * 60 * 60 * 24)).toInt()
                if (daysSince < 0) return startCal.timeInMillis

                val remainder = daysSince % medication.intervalDays
                val daysToAdd = if (remainder == 0) 0 else medication.intervalDays - remainder
                cal.add(Calendar.DAY_OF_YEAR, daysToAdd)
                return cal.timeInMillis
            }

            else -> return cal.timeInMillis
        }
    }
}
