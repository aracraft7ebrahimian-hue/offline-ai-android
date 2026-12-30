package com.offlineai.app.core.storage.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transcriptions")
data class TranscriptionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val text: String,
    /** JSON array of timestamped segments: [{"text":"...","start":0.0,"end":2.4,"words":[...]}] */
    val segmentsJson: String = "[]",
    /** "RECORDING" or "FILE" */
    val sourceType: String,
    val durationSeconds: Float = 0f,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
