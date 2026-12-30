package com.offlineai.app.engine.tts

import org.json.JSONObject
import java.io.File
import java.text.Normalizer

/**
 * Parser for Piper `.onnx.json` configuration files and IPA -> interleaved phoneme ID encoder.
 */
data class PiperVoiceConfig(
    val sampleRate: Int,
    val noiseScale: Float,
    val lengthScale: Float,
    val noiseW: Float,
    val phonemeIdMap: Map<String, LongArray>
) {
    /**
     * Converts an IPA phoneme string into Piper's expected token sequence:
     * `[BOS('^'), pad('_'), p1, pad('_'), p2, pad('_'), ..., EOS('$')]`
     */
    fun encodeIpaToIds(ipaText: String): LongArray {
        val normalized = Normalizer.normalize(ipaText, Normalizer.Form.NFD)
        val bos = phonemeIdMap["^"] ?: longArrayOf(1L)
        val eos = phonemeIdMap["$"] ?: longArrayOf(2L)
        val pad = phonemeIdMap["_"] ?: longArrayOf(0L)

        val ids = ArrayList<Long>(normalized.length * 2 + 4)
        bos.forEach { ids.add(it) }
        pad.forEach { ids.add(it) }

        var prevWasSpace = true
        var i = 0
        while (i < normalized.length) {
            val cp = normalized.codePointAt(i)
            val ch = String(Character.toChars(cp))
            i += Character.charCount(cp)

            if (ch == "\u200c" || ch == "\u200d" || ch == "\ufeff" || ch == "\n" || ch == "\r") {
                continue
            }
            if (ch == " " && prevWasSpace) continue

            val mapped = phonemeIdMap[ch]
            if (mapped != null) {
                mapped.forEach { ids.add(it) }
                pad.forEach { ids.add(it) }
                prevWasSpace = (ch == " ")
            }
        }
        eos.forEach { ids.add(it) }
        return ids.toLongArray()
    }

    companion object {
        fun parse(configFile: File): PiperVoiceConfig = parseJsonString(configFile.readText(Charsets.UTF_8))

        fun parseJsonString(jsonText: String): PiperVoiceConfig {
            val root = JSONObject(jsonText)
            val audio = root.optJSONObject("audio")
            val inference = root.optJSONObject("inference")
            val idMapObj = root.getJSONObject("phoneme_id_map")

            val map = HashMap<String, LongArray>(idMapObj.length())
            val keys = idMapObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = idMapObj.getJSONArray(key)
                val vals = LongArray(arr.length()) { idx -> arr.getLong(idx) }
                map[key] = vals
            }

            return PiperVoiceConfig(
                sampleRate = audio?.optInt("sample_rate", 22_050) ?: 22_050,
                noiseScale = (inference?.optDouble("noise_scale", 0.667) ?: 0.667).toFloat(),
                lengthScale = (inference?.optDouble("length_scale", 1.0) ?: 1.0).toFloat(),
                noiseW = (inference?.optDouble("noise_w", 0.8) ?: 0.8).toFloat(),
                phonemeIdMap = map
            )
        }
    }
}
