package com.offlineai.app.engine.tts

/**
 * Pure Kotlin Persian + mixed-English text normalizer and sentence chunker for «صدای شاردی».
 * Handles:
 * - Markdown/HTML stripping so chat responses read naturally
 * - Jalali & Gregorian dates (e.g. ۱۴۰۵/۱۰/۰۹ -> نهم دی هزار و چهارصد و پنج)
 * - Times (e.g. ۱۴:۳۰ -> ساعت چهارده و سی دقیقه)
 * - Percentages (۲۵٪ -> بیست و پنج درصد), decimals (۳٫۱۴ -> سه ممیز چهارده), negative numbers
 * - Integers up to billions in fluent Persian words
 * - Common symbols & abbreviations
 * - Language-tagged span splitting ("fa" vs "en-us") so embedded English words are pronounced cleanly
 * - Sentence-by-sentence streaming chunking for low first-audio latency
 */
object PersianTtsNormalizer {

    data class LanguageSegment(
        val text: String,
        val voice: String // "fa" or "en-us"
    )

    private val PERSIAN_MONTHS = arrayOf(
        "", "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private val GREGORIAN_MONTHS = arrayOf(
        "", "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
    )

    private val ONES = arrayOf(
        "", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه"
    )
    private val TEENS = arrayOf(
        "ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده"
    )
    private val TENS = arrayOf(
        "", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود"
    )
    private val HUNDREDS = arrayOf(
        "", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد"
    )
    private val ORDINAL_DAY_OVERRIDES = mapOf(
        1 to "یکم",
        3 to "سوم",
        30 to "سی‌ام"
    )

    private val COMMON_UNITS = mapOf(
        "MB" to "مگابایت",
        "GB" to "گیگابایت",
        "KB" to "کیلوبایت",
        "TB" to "ترابایت",
        "km" to "کیلومتر",
        "cm" to "سانتی‌متر",
        "mm" to "میلی‌متر",
        "kg" to "کیلوگرم",
        "Hz" to "هرتز",
        "kHz" to "کیلوهرتز",
        "MHz" to "مگاهرتز",
        "ms" to "میلی‌ثانیه",
        "°C" to "درجه سانتی‌گراد",
        "℃" to "درجه سانتی‌گراد"
    )

    private val URL_REGEX = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
    private val MD_LINK_REGEX = Regex("""\[([^\]]+)]\(([^)]+)\)""")
    private val MD_CODE_BLOCK_REGEX = Regex("""```[\s\S]*?```""")
    private val MD_INLINE_CODE_REGEX = Regex("""`([^`]+)`""")
    private val MD_HEADER_REGEX = Regex("""(?m)^\s{0,3}#{1,6}\s*""")
    private val MD_BULLET_REGEX = Regex("""(?m)^\s*[-*•+]\s+""")
    private val DATE_REGEX = Regex("""\b(\d{4})[/\-](\d{1,2})[/\-](\d{1,2})\b""")
    private val SHORT_DATE_REGEX = Regex("""\b(\d{1,2})/(\d{1,2})/(\d{4})\b""")
    private val TIME_REGEX = Regex("""(?<!\d)([01]?\d|2[0-3]):([0-5]\d)(?::([0-5]\d))?(?!\d)""")
    private val PERCENT_REGEX = Regex("""(-?\d+(?:[.,]\d+)?)\s*[%٪]""")
    private val DECIMAL_REGEX = Regex("""(-?)(\d+)[.,](\d+)""")
    private val THOUSANDS_REGEX = Regex("""\b\d{1,3}(?:,\d{3})+\b""")
    private val SIGNED_INT_REGEX = Regex("""(?<![\d.])(-\d+)(?![\d.])""")
    private val INT_REGEX = Regex("""\d+""")
    private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
    private val EMOJI_OR_SYMBOL_REGEX = Regex("""[\p{So}\p{Cs}]""")

    fun normalizeForSpeech(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw

        // 1. Strip markdown & URLs so chat messages sound natural
        text = MD_CODE_BLOCK_REGEX.replace(text, " بلوک کد. ")
        text = MD_LINK_REGEX.replace(text) { it.groupValues[1] }
        text = URL_REGEX.replace(text, " لینک وب ")
        text = MD_INLINE_CODE_REGEX.replace(text) { it.groupValues[1] }
        text = MD_HEADER_REGEX.replace(text, "")
        text = MD_BULLET_REGEX.replace(text, "")
        text = text.replace("**", "").replace("__", "").replace("~~", "")

        // 2. Unify Arabic/Persian variants & digits for structured parsing
        text = toAsciiDigits(text)
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace('٫', '.') // Persian decimal separator
            .replace('٬', ',') // Persian thousands separator
            .replace('×', ' ')
            .replace("«", " ")
            .replace("»", " ")
            .replace('“', ' ')
            .replace('”', ' ')
            .replace('„', ' ')
            .replace("'", "'")
            .replace('—', ',')
            .replace('–', ',')

        // 3. Remove emojis / lone pictographs
        text = EMOJI_OR_SYMBOL_REGEX.replace(text, " ")

        // 4. Expand units right after numbers (e.g. 60MB -> 60 مگابایت)
        for ((unit, faWord) in COMMON_UNITS) {
            val escaped = Regex.escape(unit)
            text = Regex("""(\d)\s*$escaped\b""").replace(text) { "${it.groupValues[1]} $faWord " }
        }

        // 5. Dates (YYYY/MM/DD or YYYY-MM-DD)
        text = DATE_REGEX.replace(text) { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@replace m.value
            val mo = m.groupValues[2].toIntOrNull() ?: return@replace m.value
            val d = m.groupValues[3].toIntOrNull() ?: return@replace m.value
            formatDateFa(y, mo, d) ?: m.value
        }
        // DD/MM/YYYY
        text = SHORT_DATE_REGEX.replace(text) { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@replace m.value
            val mo = m.groupValues[2].toIntOrNull() ?: return@replace m.value
            val y = m.groupValues[3].toIntOrNull() ?: return@replace m.value
            formatDateFa(y, mo, d) ?: m.value
        }

        // 6. Times (HH:MM or HH:MM:SS)
        text = TIME_REGEX.replace(text) { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return@replace m.value
            val min = m.groupValues[2].toIntOrNull() ?: return@replace m.value
            val sec = m.groupValues[3].toIntOrNull()
            val hWord = integerToPersianWords(h.toLong())
            val parts = mutableListOf<String>()
            parts.add(if (min == 0 && sec == null) hWord else "$hWord و ${integerToPersianWords(min.toLong())} دقیقه")
            if (sec != null && sec > 0) {
                parts.add("و ${integerToPersianWords(sec.toLong())} ثانیه")
            }
            " ${parts.joinToString(" ")} "
        }

        // 7. Thousands separators (e.g. 1,250,000 -> 1250000)
        text = THOUSANDS_REGEX.replace(text) { it.value.replace(",", "") }

        // 8. Percentages (25% / ۲۵٪)
        text = PERCENT_REGEX.replace(text) { m ->
            val numStr = m.groupValues[1].replace(',', '.')
            val spoken = if (numStr.contains('.')) {
                val neg = numStr.startsWith('-')
                val clean = numStr.removePrefix("-")
                val sp = clean.split('.')
                val prefix = if (neg) "منفی " else ""
                "$prefix${decimalToPersianWords(sp[0], sp[1])}"
            } else {
                signedIntToPersianWords(numStr)
            }
            " $spoken درصد "
        }

        // 9. Decimals (3.14)
        text = DECIMAL_REGEX.replace(text) { m ->
            val neg = if (m.groupValues[1] == "-") "منفی " else ""
            " $neg${decimalToPersianWords(m.groupValues[2], m.groupValues[3])} "
        }

        // 10. Negative integers & remaining integers
        text = SIGNED_INT_REGEX.replace(text) { m -> " ${signedIntToPersianWords(m.groupValues[1])} " }
        text = INT_REGEX.replace(text) { m ->
            val rawNum = m.value
            // Very long numbers (e.g. phone/card > 12 digits) read digit by digit
            if (rawNum.length > 12) {
                rawNum.map { digit -> integerToPersianWords((digit - '0').toLong()) }.joinToString(" ")
            } else {
                val v = rawNum.toLongOrNull() ?: return@replace rawNum
                " ${integerToPersianWords(v)} "
            }
        }

        // 11. Mathematical & Persian punctuation
        text = text
            .replace("،", ", ")
            .replace("؛", "; ")
            .replace("؟", "? ")
            .replace("٪", " درصد ")
            .replace("%", " درصد ")
            .replace("=", " مساوی ")
            .replace("+", " به علاوه ")
            .replace("&", " و ")
            .replace("@", " ات ")
            .replace("*", " ")
            .replace("#", " ")
            .replace("|", ", ")
            .replace(Regex("""\.\.\.+"""), ". ")
            .replace(Regex("""[ \t]+([.,!?;:])"""), "$1")
            .replace(Regex("""([.,!?;:])(?=\S)"""), "$1 ")
            .replace(Regex("""\n{2,}"""), "\n")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        return text
    }

    /**
     * Splits normalized text into streaming sentence chunks so playback begins on sentence 1
     * without waiting for the entire text to synthesize.
     */
    fun splitIntoSentences(rawText: String, maxChunkChars: Int = 180): List<String> {
        val normalized = normalizeForSpeech(rawText)
        if (normalized.isBlank()) return emptyList()

        val rawParts = normalized.split(Regex("""(?<=[.!?;\n])\s+|\n+"""))
        val chunks = mutableListOf<String>()

        for (part in rawParts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.length <= maxChunkChars) {
                chunks.add(trimmed)
                continue
            }
            // Sub-split long sentences on commas, then spaces
            val clauses = trimmed.split(Regex("""(?<=,)\s+"""))
            val buf = StringBuilder()
            for (clause in clauses) {
                val c = clause.trim()
                if (c.isEmpty()) continue
                if (buf.isEmpty()) {
                    if (c.length <= maxChunkChars) {
                        buf.append(c)
                    } else {
                        splitByWords(c, maxChunkChars, chunks)
                    }
                } else if (buf.length + 1 + c.length <= maxChunkChars) {
                    buf.append(' ').append(c)
                } else {
                    chunks.add(buf.toString())
                    buf.clear()
                    if (c.length <= maxChunkChars) {
                        buf.append(c)
                    } else {
                        splitByWords(c, maxChunkChars, chunks)
                    }
                }
            }
            if (buf.isNotEmpty()) {
                chunks.add(buf.toString())
            }
        }
        return chunks
    }

    /**
     * Segments a normalized sentence into contiguous Persian ("fa") and English ("en-us") runs
     * so embedded English words use native English G2P instead of garbled Persian rules.
     */
    fun segmentByLanguage(sentence: String): List<LanguageSegment> {
        if (sentence.isBlank()) return emptyList()
        val result = mutableListOf<LanguageSegment>()
        val tokenRegex = Regex("""[A-Za-z][A-Za-z0-9'\-]*|[^A-Za-z]+""")
        val matches = tokenRegex.findAll(sentence).toList()

        val pending = StringBuilder()
        var pendingVoice: String? = null

        fun flush() {
            val t = pending.toString().trim()
            if (t.isNotEmpty() && pendingVoice != null) {
                result.add(LanguageSegment(t, pendingVoice!!))
            }
            pending.clear()
            pendingVoice = null
        }

        for (match in matches) {
            val token = match.value
            val isLatinWord = token.first().let { it in 'A'..'Z' || it in 'a'..'z' }
            if (isLatinWord) {
                if (pendingVoice == "en-us") {
                    pending.append(' ').append(token)
                } else {
                    flush()
                    pendingVoice = "en-us"
                    pending.append(token)
                }
            } else {
                val trimmed = token.trim()
                if (trimmed.isEmpty()) continue
                // Keep punctuation attached to previous segment to preserve natural intonation
                val isOnlyPunct = trimmed.all { !it.isLetterOrDigit() }
                if (isOnlyPunct && pendingVoice != null) {
                    pending.append(trimmed)
                } else if (pendingVoice == "fa") {
                    pending.append(' ').append(trimmed)
                } else {
                    flush()
                    pendingVoice = "fa"
                    pending.append(trimmed)
                }
            }
        }
        flush()
        return result
    }

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun splitByWords(text: String, maxChars: Int, out: MutableList<String>) {
        val words = text.split(Regex("""\s+"""))
        val buf = StringBuilder()
        for (w in words) {
            if (w.isEmpty()) continue
            if (buf.isEmpty()) {
                buf.append(w)
            } else if (buf.length + 1 + w.length <= maxChars) {
                buf.append(' ').append(w)
            } else {
                out.add(buf.toString())
                buf.clear()
                buf.append(w)
            }
        }
        if (buf.isNotEmpty()) out.add(buf.toString())
    }

    private fun formatDateFa(year: Int, month: Int, day: Int): String? {
        if (month !in 1..12 || day !in 1..31) return null
        val isJalali = year in 1300..1500
        val monthName = if (isJalali) PERSIAN_MONTHS[month] else if (year in 1900..2100) GREGORIAN_MONTHS[month] else return null
        val dayWord = ORDINAL_DAY_OVERRIDES[day] ?: "${integerToPersianWords(day.toLong())}م"
        val yearWord = integerToPersianWords(year.toLong())
        return " $dayWord $monthName $yearWord "
    }

    private fun decimalToPersianWords(intPart: String, fracPart: String): String {
        val whole = intPart.toLongOrNull()?.let { integerToPersianWords(it) } ?: intPart
        val trimmedFrac = fracPart.trimEnd('0')
        if (trimmedFrac.isEmpty()) return whole
        val leadingZeros = trimmedFrac.takeWhile { it == '0' }.length
        val fracWords = if (leadingZeros > 0 || trimmedFrac.length > 3) {
            trimmedFrac.map { integerToPersianWords((it - '0').toLong()) }.joinToString(" ")
        } else {
            val fVal = trimmedFrac.toLongOrNull()
            if (fVal != null) integerToPersianWords(fVal) else trimmedFrac
        }
        return "$whole ممیز $fracWords"
    }

    private fun signedIntToPersianWords(raw: String): String {
        val neg = raw.startsWith('-')
        val value = raw.removePrefix("-").toLongOrNull() ?: return raw
        return if (neg && value != 0L) "منفی ${integerToPersianWords(value)}" else integerToPersianWords(value)
    }

    fun integerToPersianWords(value: Long): String {
        if (value == 0L) return "صفر"
        if (value < 0L) return "منفی ${integerToPersianWords(-value)}"

        val scales = arrayOf("", "هزار", "میلیون", "میلیارد", "تریلیون")
        var remaining = value
        var scaleIdx = 0
        val parts = mutableListOf<String>()

        while (remaining > 0L && scaleIdx < scales.size) {
            val group = (remaining % 1000L).toInt()
            if (group > 0) {
                val gWords = under1000ToPersian(group)
                val label = scales[scaleIdx]
                val combined = when {
                    label.isEmpty() -> gWords
                    scaleIdx == 1 && group == 1 -> "هزار"
                    else -> "$gWords $label"
                }
                parts.add(combined)
            }
            remaining /= 1000L
            scaleIdx++
        }
        return parts.reversed().joinToString(" و ")
    }

    private fun under1000ToPersian(n: Int): String {
        val parts = mutableListOf<String>()
        val h = n / 100
        val rem = n % 100
        if (h > 0) parts.add(HUNDREDS[h])
        when {
            rem in 1..9 -> parts.add(ONES[rem])
            rem in 10..19 -> parts.add(TEENS[rem - 10])
            rem >= 20 -> {
                parts.add(TENS[rem / 10])
                val o = rem % 10
                if (o > 0) parts.add(ONES[o])
            }
        }
        return parts.joinToString(" و ")
    }
}
