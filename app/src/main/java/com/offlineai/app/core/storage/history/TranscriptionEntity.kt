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
    /** "RECORDING", "FILE", "NOTE", "SUBTITLE", "OCR", "AGENT_NOTE", "AGENT_TEXT", "AGENT_FILE", "AGENT_DAILY", "TRANSLATION", "SUMMARY" */
    val sourceType: String,
    val durationSeconds: Float = 0f,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val tagLabel: String = "",
    val summaryText: String = ""
)
