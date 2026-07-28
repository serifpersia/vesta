package com.serifpersia.vesta.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val strength: Float = 0f,
    val strengthUnit: String = "mg",
    val doseQuantity: Float = 1.0f,
    val brandName: String = "",
    val activeIngredient: String = "",
    val times: String = "08:00",
    val scheduleType: String = "daily",
    val intervalDays: Int = 1,
    val daysOfWeek: String = "",
    val notes: String = "",
    val color: Long = 0xFF0D9488,
    val enabled: Boolean = true,
    val imagePath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
