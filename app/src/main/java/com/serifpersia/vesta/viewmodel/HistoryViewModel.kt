package com.serifpersia.vesta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.serifpersia.vesta.data.local.AppDatabase
import com.serifpersia.vesta.data.local.entity.DoseRecord
import com.serifpersia.vesta.data.local.entity.Medication
import com.serifpersia.vesta.data.repository.MedicationsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

data class HistoryItem(
    val record: DoseRecord,
    val medicationName: String,
    val medicationColor: Long,
)

data class HistoryUiState(
    val items: List<HistoryItem> = emptyList(),
    val selectedDate: Long = Calendar.getInstance().timeInMillis,
    val filterStatus: String = "all",
)

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MedicationsRepository
    private val medicationsMap = mutableMapOf<Long, Medication>()

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    init {
        val db = AppDatabase.getInstance(application)
        repository = MedicationsRepository(db.medicationDao(), db.doseRecordDao())
        loadMedications()
        loadRecords()
    }

    private fun loadMedications() {
        viewModelScope.launch {
            repository.getAllMedications().collect { meds ->
                meds.forEach { medicationsMap[it.id] = it }
                loadRecords()
            }
        }
    }

    private fun loadRecords() {
        viewModelScope.launch {
            val day = _state.value.selectedDate
            val cal = Calendar.getInstance().apply { timeInMillis = day }
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val startOfDay = cal.timeInMillis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            val endOfDay = cal.timeInMillis

            repository.getRecordsForDay(startOfDay, endOfDay).collect { records ->
                val items = records.mapNotNull { record ->
                    val med = medicationsMap[record.medicationId] ?: return@mapNotNull null
                    HistoryItem(
                        record = record,
                        medicationName = med.name,
                        medicationColor = med.color,
                    )
                }
                _state.value = _state.value.copy(
                    items = items.sortedByDescending { it.record.timestamp }
                )
            }
        }
    }

    fun changeDate(date: Long) {
        _state.value = _state.value.copy(selectedDate = date)
        loadRecords()
    }

    fun goToPreviousDay() {
        val cal = Calendar.getInstance()
        cal.timeInMillis = _state.value.selectedDate
        cal.add(Calendar.DAY_OF_YEAR, -1)
        changeDate(cal.timeInMillis)
    }

    fun goToNextDay() {
        val cal = Calendar.getInstance()
        cal.timeInMillis = _state.value.selectedDate
        cal.add(Calendar.DAY_OF_YEAR, 1)
        changeDate(cal.timeInMillis)
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            loadRecords()
        }
    }
}
