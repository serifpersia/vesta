package com.serifpersia.vesta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.serifpersia.vesta.data.local.AppDatabase
import com.serifpersia.vesta.data.local.entity.Medication
import com.serifpersia.vesta.data.repository.MedicationsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MedicationsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MedicationsRepository

    val allMedications: Flow<List<Medication>>

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        val db = AppDatabase.getInstance(application)
        repository = MedicationsRepository(db.medicationDao(), db.doseRecordDao())
        allMedications = repository.getAllMedications()
    }

    fun deleteMedication(medication: Medication) {
        viewModelScope.launch {
            repository.delete(medication)
        }
    }

    fun toggleEnabled(medication: Medication) {
        viewModelScope.launch {
            repository.update(medication.copy(enabled = !medication.enabled))
        }
    }
}
