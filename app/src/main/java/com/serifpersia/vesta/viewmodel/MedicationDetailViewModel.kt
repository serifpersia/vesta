package com.serifpersia.vesta.viewmodel

import android.app.Application
import android.app.NotificationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.serifpersia.vesta.data.api.DrugInfoRepository
import com.serifpersia.vesta.data.api.DrugInfoResult
import com.serifpersia.vesta.data.local.AppDatabase
import com.serifpersia.vesta.data.local.entity.DoseRecord
import com.serifpersia.vesta.data.local.entity.DoseStatus
import com.serifpersia.vesta.data.local.entity.Medication
import com.serifpersia.vesta.data.repository.AppPreferences
import com.serifpersia.vesta.data.repository.MedicationsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

data class DoseTimeState(
    val time: String,
    val status: DoseStatus? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MedicationDetailViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MedicationsRepository
    private val preferences = AppPreferences(application)

    private val _medicationId = MutableStateFlow(0L)

    val medication: StateFlow<Medication?>

    val doseTimeStates: StateFlow<List<DoseTimeState>>

    val doseRecords: StateFlow<List<DoseRecord>>

    private val _drugInfo = MutableStateFlow<DrugInfoResult?>(null)
    val drugInfo: StateFlow<DrugInfoResult?> = _drugInfo.asStateFlow()

    private val _isLoadingInfo = MutableStateFlow(false)
    val isLoadingInfo: StateFlow<Boolean> = _isLoadingInfo.asStateFlow()

    private val _isDeleted = MutableStateFlow(false)
    val isDeleted: StateFlow<Boolean> = _isDeleted.asStateFlow()

    private val _medicationDueToday = MutableStateFlow(true)
    val medicationDueToday: StateFlow<Boolean> = _medicationDueToday.asStateFlow()

    private val _nextDueDateMillis = MutableStateFlow(0L)
    val nextDueDateMillis: StateFlow<Long> = _nextDueDateMillis.asStateFlow()

    init {
        val db = AppDatabase.getInstance(application)
        repository = MedicationsRepository(db.medicationDao(), db.doseRecordDao())

        medication = _medicationId.flatMapLatest { id ->
            if (id > 0) repository.getMedicationByIdFlow(id) else flowOf(null)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        doseRecords = _medicationId.flatMapLatest { id ->
            if (id > 0) repository.getRecordsForMedication(id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        doseTimeStates = combine(
            medication,
            doseRecords,
        ) { med, records ->
            if (med == null) return@combine emptyList()
            val isDue = repository.isDueToday(med)
            _medicationDueToday.value = isDue
            if (!isDue) {
                _nextDueDateMillis.value = repository.nextDueDate(med)
                return@combine emptyList()
            }
            _nextDueDateMillis.value = 0L
            val times = med.times.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            val end = cal.timeInMillis
            val todayRecords = records.filter { it.timestamp in start..end }

            times.map { time ->
                val record = todayRecords.find { it.scheduledTime == time }
                DoseTimeState(time = time, status = record?.status)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    fun loadMedication(id: Long) {
        _medicationId.value = id
    }

    fun recordDoseForTime(scheduledTime: String, status: DoseStatus) {
        viewModelScope.launch {
            val id = _medicationId.value
            if (id > 0) {
                repository.recordDose(id, status, scheduledTime)
                val nm = getApplication<Application>().getSystemService(NotificationManager::class.java)
                nm.cancel(id.toInt())
            }
        }
    }

    fun deleteMedication() {
        viewModelScope.launch {
            val id = _medicationId.value
            if (id > 0) {
                repository.clearHistoryForMedication(id)
                repository.deleteById(id)
                _isDeleted.value = true
            }
        }
    }

    fun loadDrugInfo() {
        viewModelScope.launch {
            _isLoadingInfo.value = true
            val med = _medicationId.value.let { id ->
                if (id > 0) repository.getMedicationById(id) else null
            }
            if (med != null) {
                val lang = preferences.wikiLanguageCode.first()
                val repo = DrugInfoRepository(lang)
                val result = repo.getDrugInfo(
                    drugName = med.activeIngredient.ifBlank { med.name },
                    brandName = med.brandName,
                )
                _drugInfo.value = result
            }
            _isLoadingInfo.value = false
        }
    }
}
