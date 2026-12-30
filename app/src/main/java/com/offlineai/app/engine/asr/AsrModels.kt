package com.offlineai.app.engine.asr

import org.json.JSONArray
import org.json.JSONObject

data class WordTimestamp(
    val text: String,
    val startSec: Float,
    val endSec: Float,
    val join: Boolean = false
)

data class TranscriptSegment(
    val text: String,
    val startSec: Float,
    val endSec: Float,
    val words: List<WordTimestamp>
)

sealed interface LiveAsrEvent {
    data class Commit(val words: List<WordTimestamp>) : LiveAsrEvent
    data class Replace(val words: List<WordTimestamp>) : LiveAsrEvent
    data class Partial(val open: List<WordTimestamp>, val tail: List<WordTimestamp>) : LiveAsrEvent
    data class Eou(val atSec: Float, val probability: Float) : LiveAsrEvent
}

object AsrJsonCodec {

    fun wordsToText(words: List<WordTimestamp>): String {
        if (words.isEmpty()) return ""
        val sb = StringBuilder()
        for (word in words) {
            if (word.text.isEmpty()) continue
            if (sb.isNotEmpty() && !word.join && !sb.endsWith("\n") && !word.text.startsWith("\n")) {
                sb.append(' ')
            }
            sb.append(word.text)
        }
        return sb.toString().trim()
    }

    fun parseEvents(utf8Bytes: ByteArray?): List<LiveAsrEvent> {
        if (utf8Bytes == null || utf8Bytes.isEmpty()) return emptyList()
        val json = String(utf8Bytes, Charsets.UTF_8)
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val result = ArrayList<LiveAsrEvent>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            when (obj.optString("type")) {
                "commit" -> {
                    val words = parseWordsArray(obj.optJSONArray("words"))
                    if (words.isNotEmpty()) result.add(LiveAsrEvent.Commit(words))
                }
                "replace" -> {
                    val words = parseWordsArray(obj.optJSONArray("words"))
                    result.add(LiveAsrEvent.Replace(words))
                }
                "partial" -> {
                    val open = parseWordsArray(obj.optJSONArray("open"))
                    val tail = parseWordsArray(obj.optJSONArray("tail"))
                    result.add(LiveAsrEvent.Partial(open, tail))
                }
                "eou" -> {
                    result.add(
                        LiveAsrEvent.Eou(
                            atSec = obj.optDouble("at", 0.0).toFloat(),
                            probability = obj.optDouble("p", 0.0).toFloat()
                        )
                    )
                }
            }
        }
        return result
    }

    fun parseWords(utf8Bytes: ByteArray?): List<WordTimestamp> {
        if (utf8Bytes == null || utf8Bytes.isEmpty()) return emptyList()
        val json = String(utf8Bytes, Charsets.UTF_8)
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return parseWordsArray(array)
    }

    private fun parseWordsArray(array: JSONArray?): List<WordTimestamp> {
        if (array == null || array.length() == 0) return emptyList()
        val words = ArrayList<WordTimestamp>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            words.add(
                WordTimestamp(
                    text = obj.optString("text", ""),
                    startSec = obj.optDouble("start", 0.0).toFloat(),
                    endSec = obj.optDouble("end", 0.0).toFloat(),
                    join = obj.optBoolean("join", false)
                )
            )
        }
        return words
    }

    fun buildSegmentFromWords(words: List<WordTimestamp>): TranscriptSegment? {
        if (words.isEmpty()) return null
        val text = wordsToText(words)
        if (text.isBlank()) return null
        val start = words.first().startSec
        val end = words.last().endSec.coerceAtLeast(start)
        return TranscriptSegment(
            text = text,
            startSec = start,
            endSec = end,
            words = words
        )
    }

    fun segmentsToJson(segments: List<TranscriptSegment>): String {
        val arr = JSONArray()
        for (seg in segments) {
            val segObj = JSONObject()
            segObj.put("text", seg.text)
            segObj.put("start", seg.startSec.toDouble())
            segObj.put("end", seg.endSec.toDouble())
            val wordsArr = JSONArray()
            for (w in seg.words) {
                val wObj = JSONObject()
                wObj.put("text", w.text)
                wObj.put("start", w.startSec.toDouble())
                wObj.put("end", w.endSec.toDouble())
                if (w.join) wObj.put("join", true)
                wordsArr.put(wObj)
            }
            segObj.put("words", wordsArr)
            arr.put(segObj)
        }
        return arr.toString()
    }

    fun segmentsFromJson(json: String): List<TranscriptSegment> {
        if (json.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val result = ArrayList<TranscriptSegment>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val words = parseWordsArray(obj.optJSONArray("words"))
            result.add(
                TranscriptSegment(
                    text = obj.optString("text", ""),
                    startSec = obj.optDouble("start", 0.0).toFloat(),
                    endSec = obj.optDouble("end", 0.0).toFloat(),
                    words = words
                )
            )
        }
        return result
    }
}
