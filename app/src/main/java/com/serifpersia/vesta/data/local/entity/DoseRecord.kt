package com.serifpersia.vesta.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "dose_records",
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("medicationId"), Index("timestamp")],
)
data class DoseRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val medicationId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val status: DoseStatus = DoseStatus.TAKEN,
    val scheduledTime: String = "",
)

enum class DoseStatus {
    TAKEN, SKIPPED, MISSED
}
