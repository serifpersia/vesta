package com.serifpersia.vesta.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.serifpersia.vesta.data.local.AppDatabase
import com.serifpersia.vesta.data.local.entity.Medication
import com.serifpersia.vesta.data.repository.MedicationsRepository
import com.serifpersia.vesta.notification.ReminderManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class AddEditMedicationViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MedicationsRepository

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _strength = MutableStateFlow("")
    val strength: StateFlow<String> = _strength.asStateFlow()

    private val _strengthUnit = MutableStateFlow("mg")
    val strengthUnit: StateFlow<String> = _strengthUnit.asStateFlow()

    private val _doseQuantity = MutableStateFlow("1")
    val doseQuantity: StateFlow<String> = _doseQuantity.asStateFlow()

    private val _brandName = MutableStateFlow("")
    val brandName: StateFlow<String> = _brandName.asStateFlow()

    private val _activeIngredient = MutableStateFlow("")
    val activeIngredient: StateFlow<String> = _activeIngredient.asStateFlow()

    private val _times = MutableStateFlow(listOf<String>())
    val times: StateFlow<List<String>> = _times.asStateFlow()

    private val _scheduleType = MutableStateFlow("daily")
    val scheduleType: StateFlow<String> = _scheduleType.asStateFlow()

    private val _intervalDays = MutableStateFlow(2)
    val intervalDays: StateFlow<Int> = _intervalDays.asStateFlow()

    private val _selectedDays = MutableStateFlow(setOf<Int>())
    val selectedDays: StateFlow<Set<Int>> = _selectedDays.asStateFlow()

    private val _notes = MutableStateFlow("")
    val notes: StateFlow<String> = _notes.asStateFlow()

    private val _color = MutableStateFlow(0xFF0D9488.toLong())
    val color: StateFlow<Long> = _color.asStateFlow()

    private val _imagePath = MutableStateFlow("")
    val imagePath: StateFlow<String> = _imagePath.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _saveComplete = MutableStateFlow(false)
    val saveComplete: StateFlow<Boolean> = _saveComplete.asStateFlow()

    private var editId: Long? = null

    init {
        val db = AppDatabase.getInstance(application)
        repository = MedicationsRepository(db.medicationDao(), db.doseRecordDao())
    }

    fun loadMedication(id: Long) {
        viewModelScope.launch {
            val med = repository.getMedicationById(id) ?: return@launch
            editId = med.id
            _name.value = med.name
            _strength.value = if (med.strength > 0) med.strength.toBigDecimal().stripTrailingZeros().toPlainString() else ""
            _strengthUnit.value = med.strengthUnit
            _doseQuantity.value = med.doseQuantity.toBigDecimal().stripTrailingZeros().toPlainString()
            _brandName.value = med.brandName
            _activeIngredient.value = med.activeIngredient
            _times.value = med.times.split(",").map { it.trim() }.sorted()
            _scheduleType.value = med.scheduleType
            _intervalDays.value = med.intervalDays
            _selectedDays.value = med.daysOfWeek.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toSet()
            _notes.value = med.notes
            _color.value = med.color
            _imagePath.value = med.imagePath
        }
    }

    fun updateName(value: String) { _name.value = value }
    fun updateStrength(value: String) { _strength.value = value }
    fun updateStrengthUnit(value: String) { _strengthUnit.value = value }
    fun updateDoseQuantity(value: String) { _doseQuantity.value = value }
    fun updateBrandName(value: String) { _brandName.value = value }
    fun updateActiveIngredient(value: String) { _activeIngredient.value = value }
    fun updateTimes(value: List<String>) { _times.value = value.sorted() }
    fun addTime(time: String) {
        _times.value = (_times.value + time).sorted()
    }
    fun removeTime(index: Int) {
        val list = _times.value.toMutableList()
        if (list.size > 1 || list.isEmpty()) list.removeAt(index)
        else if (list.isNotEmpty()) list.removeAt(index)
        _times.value = list
    }
    fun updateScheduleType(value: String) { _scheduleType.value = value }
    fun updateIntervalDays(value: Int) { _intervalDays.value = value.coerceIn(1, 90) }
    fun toggleDay(day: Int) {
        val current = _selectedDays.value.toMutableSet()
        if (current.contains(day)) current.remove(day) else current.add(day)
        _selectedDays.value = current
    }
    fun updateNotes(value: String) { _notes.value = value }
    fun updateColor(value: Long) { _color.value = value }

    fun setImageUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val dir = File(ctx.filesDir, "medication_images")
                dir.mkdirs()
                val filename = "med_${System.currentTimeMillis()}.jpg"
                val dest = File(dir, filename)
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                _imagePath.value = dest.absolutePath
            } catch (_: Exception) { }
        }
    }

    fun removeImage() {
        val path = _imagePath.value
        if (path.isNotBlank()) {
            File(path).delete()
            _imagePath.value = ""
        }
    }

    fun save() {
        viewModelScope.launch {
            _isSaving.value = true
            val timesStr = _times.value.joinToString(",")
            val strengthVal = _strength.value.toFloatOrNull() ?: 0f
            val qtyVal = _doseQuantity.value.toFloatOrNull() ?: 1f
            val daysStr = when (_scheduleType.value) {
                "weekly" -> _selectedDays.value.sorted().joinToString(",")
                else -> ""
            }
            val medication = Medication(
                id = editId ?: 0,
                name = _name.value.trim(),
                strength = strengthVal,
                strengthUnit = _strengthUnit.value.trim().ifEmpty { "mg" },
                doseQuantity = qtyVal,
                brandName = _brandName.value.trim(),
                activeIngredient = _activeIngredient.value.trim(),
                times = timesStr,
                scheduleType = _scheduleType.value,
                intervalDays = if (_scheduleType.value == "interval") _intervalDays.value else 1,
                daysOfWeek = daysStr,
                notes = _notes.value.trim(),
                color = _color.value,
                enabled = true,
                imagePath = _imagePath.value,
            )
            val savedId = if (editId != null) {
                repository.update(medication)
                for (time in _times.value) {
                    ReminderManager.cancelReminder(getApplication(), editId!!, time)
                }
                editId!!
            } else {
                repository.insert(medication)
            }

            val displayDosage = if (strengthVal > 0 && qtyVal > 0) {
                val qtyStr = if (qtyVal == qtyVal.toInt().toFloat()) qtyVal.toInt().toString() else qtyVal.toString()
                val strStr = if (strengthVal == strengthVal.toInt().toFloat()) strengthVal.toInt().toString() else strengthVal.toString()
                "$qtyStr \u00d7 $strStr${_strengthUnit.value}"
            } else ""

            val med = medication.copy(id = savedId)
            for (time in _times.value) {
                ReminderManager.scheduleReminder(
                    context = getApplication(),
                    medication = med,
                    dosage = displayDosage,
                    timeString = time,
                )
            }

            _isSaving.value = false
            _saveComplete.value = true
        }
    }
}
