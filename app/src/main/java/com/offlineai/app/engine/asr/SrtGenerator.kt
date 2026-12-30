package com.offlineai.app.engine.asr

import java.util.Locale

/**
 * Generates standard UTF-8 SubRip (.srt) subtitles from timestamped speech segments.
 */
object SrtGenerator {

    fun formatSrtTimestamp(seconds: Float): String {
        val totalMs = (seconds.coerceAtLeast(0f) * 1000f).toLong()
        val hours = totalMs / 3_600_000L
        val minutes = (totalMs % 3_600_000L) / 60_000L
        val secs = (totalMs % 60_000L) / 1_000L
        val millis = totalMs % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, millis)
    }

    fun generateSrt(segments: List<TranscriptSegment>): String {
        if (segments.isEmpty()) return ""
        val sb = StringBuilder()
        var index = 1
        for (seg in segments) {
            val cleanText = seg.text.trim()
            if (cleanText.isEmpty()) continue
            val start = seg.startSec.coerceAtLeast(0f)
            val end = seg.endSec.coerceAtLeast(start + 0.4f)
            sb.append(index++).append('\n')
            sb.append(formatSrtTimestamp(start))
                .append(" --> ")
                .append(formatSrtTimestamp(end))
                .append('\n')
            sb.append(cleanText).append("\n\n")
        }
        return sb.toString().trimEnd() + "\n"
    }
}
