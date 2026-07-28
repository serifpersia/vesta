package com.serifpersia.vesta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.serifpersia.vesta.data.local.AppDatabase
import com.serifpersia.vesta.data.local.entity.DoseRecord
import com.serifpersia.vesta.data.local.entity.DoseStatus
import com.serifpersia.vesta.data.local.entity.Medication
import com.serifpersia.vesta.data.repository.MedicationsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class HomeUiState(
    val medications: List<Medication> = emptyList(),
    val todayRecords: List<DoseRecord> = emptyList(),
    val adherencePercent: Float = 0f,
    val nextDoseMedication: Medication? = null,
    val nextDoseTime: String = "",
    val totalDoses: Int = 0,
    val takenDoses: Int = 0,
    val allDone: Boolean = false,
    val offDays: List<Medication> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MedicationsRepository

    val state: StateFlow<HomeUiState>

    init {
        val db = AppDatabase.getInstance(application)
        repository = MedicationsRepository(db.medicationDao(), db.doseRecordDao())

        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val endOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
        }.timeInMillis

        state = combine(
            repository.getEnabledMedications(),
            repository.getRecordsForDay(startOfDay, endOfDay),
        ) { meds, records ->
            val now = Calendar.getInstance()
            val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

            val takenByMedTime = mutableSetOf<Pair<Long, String>>()
            for (r in records) {
                if (r.status == DoseStatus.TAKEN) {
                    takenByMedTime.add(Pair(r.medicationId, r.scheduledTime))
                }
            }

            val dueMeds = meds.filter { repository.isDueToday(it) }
            val offMeds = meds.filter { !repository.isDueToday(it) }

            var totalDoses = 0
            var takenDoses = 0
            var nextMed: Medication? = null
            var nextTime = ""
            var allDone = true

            for (med in dueMeds) {
                val times = med.times.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                for (time in times) {
                    totalDoses++
                    val key = Pair(med.id, time)
                    if (takenByMedTime.contains(key)) {
                        takenDoses++
                    } else {
                        val parts = time.split(":")
                        if (parts.size == 2) {
                            val hour = parts[0].toIntOrNull() ?: continue
                            val minute = parts[1].toIntOrNull() ?: continue
                            if (hour * 60 + minute > currentMinutes) {
                                allDone = false
                                if (nextMed == null) {
                                    nextMed = med
                                    nextTime = time
                                }
                            }
                        }
                    }
                }
            }
            if (totalDoses > 0 && takenDoses == totalDoses) allDone = true

            val adh = if (totalDoses > 0) takenDoses.toFloat() / totalDoses else 0f

            HomeUiState(
                medications = dueMeds,
                todayRecords = records,
                adherencePercent = adh,
                nextDoseMedication = nextMed,
                nextDoseTime = nextTime,
                totalDoses = totalDoses,
                takenDoses = takenDoses,
                allDone = allDone,
                offDays = offMeds,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
    }

    fun recordDose(medicationId: Long, status: DoseStatus) {
        viewModelScope.launch {
            repository.recordDose(medicationId, status)
        }
    }
}
