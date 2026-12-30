package com.offlineai.app.floating

import com.offlineai.app.core.format.PersianFormat

enum class TargetAppTone {
    NEUTRAL,
    FORMAL_EMAIL,
    CASUAL_MESSENGER
}

enum class VoiceEditCommandType {
    SHORTEN,
    MAKE_FORMAL,
    MAKE_CASUAL,
    TRANSLATE_ENGLISH
}

data class SmartCleanupOptions(
    val enabled: Boolean = true,
    val adaptToneToTargetApp: Boolean = true,
    val targetPackageName: String? = null,
    val personalDictionary: Map<String, String> = emptyMap(),
    val voiceShortcuts: Map<String, String> = emptyMap()
)

/**
 * 100% offline, deterministic, ultra-fast Persian Smart Speech Cleanup Engine.
 *
 * Pipeline:
 * 1. Voice Shortcut exact/prefix expansion (e.g. "آدرس من" -> saved address)
 * 2. Filler & stutter/repetition removal ("اِم", "یعنی", consecutive duplicate words)
 * 3. Mid-sentence self-correction ("سه‌شنبه بفرست، نه چهارشنبه" -> "چهارشنبه بفرست.")
 * 4. Personal Dictionary replacements (custom names & learned terms)
 * 5. Spoken list detection & Persian numbered/bullet formatting ("اول ... دوم ... سوم ...")
 * 6. Target-app tone adaptation (Formal for Email/Docs, Casual for Messengers, toggleable)
 * 7. Automatic Persian punctuation, half-space (ZWNJ), and spacing polish
 */
object SmartSpeechCleaner {

    private val PERSIAN_FILLERS = listOf(
        "اممم", "امم", "اِم", "اِ", "آآآ", "آآ", "هوم", "اوهوم",
        "خب ببین", "عرض کنم که", "عرض کنم", "ببینید", "راستش را بخواهید",
        "چیزه", "چیز"
    )

    private val QUESTION_STARTERS = listOf(
        "آیا", "چطور", "چگونه", "چرا", "کی", "کجا", "کدام", "چند", "مگه", "مگر", "چی"
    )

    fun classifyAppTone(packageName: String?): TargetAppTone {
        val pkg = packageName?.lowercase().orEmpty()
        if (pkg.isBlank()) return TargetAppTone.NEUTRAL
        val formalKeywords = listOf(
            "gm", "gmail", "mail", "outlook", "office", "docs", "word", "linkedin", "proton", "spark", "k9", "bluemail"
        )
        val casualKeywords = listOf(
            "telegram", "whatsapp", "eitaa", "bale", "rubika", "soroush", "igap", "instagram", "messaging", "mms", "sms", "discord", "signal"
        )
        return when {
            formalKeywords.any { pkg.contains(it) } -> TargetAppTone.FORMAL_EMAIL
            casualKeywords.any { pkg.contains(it) } -> TargetAppTone.CASUAL_MESSENGER
            else -> TargetAppTone.NEUTRAL
        }
    }

    /**
     * Detects voice edit commands intended to modify the user's most recent transcription.
     */
    fun detectVoiceEditCommand(rawSpeech: String): VoiceEditCommandType? {
        val norm = normalizeBasic(rawSpeech)
            .replace("؟", "")
            .replace(".", "")
            .replace("،", "")
            .trim()
        if (norm.length > 42) return null
        return when {
            norm in setOf("کوتاه کن", "کوتاهش کن", "خلاصه کن", "خلاصه‌اش کن", "متن را کوتاه کن") ->
                VoiceEditCommandType.SHORTEN
            norm in setOf("رسمی کن", "رسمی‌اش کن", "رسمیش کن", "اداری کن", "رسمی بنویس") ->
                VoiceEditCommandType.MAKE_FORMAL
            norm in setOf("خودمانی کن", "صمیمی کن", "خودمانی‌اش کن", "ساده‌اش کن") ->
                VoiceEditCommandType.MAKE_CASUAL
            norm in setOf("به انگلیسی ترجمه کن", "ترجمه به انگلیسی", "انگلیسی کن", "ترجمه‌اش کن به انگلیسی") ->
                VoiceEditCommandType.TRANSLATE_ENGLISH
            else -> null
        }
    }

    /**
     * Executes deterministic offline voice edits (shorten, formalize, casualize) without requiring an LLM.
     */
    fun applyOfflineVoiceEdit(lastText: String, command: VoiceEditCommandType): String {
        val clean = lastText.trim()
        if (clean.isEmpty()) return ""
        return when (command) {
            VoiceEditCommandType.SHORTEN -> shortenOffline(clean)
            VoiceEditCommandType.MAKE_FORMAL -> applyTone(clean, TargetAppTone.FORMAL_EMAIL)
            VoiceEditCommandType.MAKE_CASUAL -> applyTone(clean, TargetAppTone.CASUAL_MESSENGER)
            VoiceEditCommandType.TRANSLATE_ENGLISH -> clean // Handled by offline LLM when available
        }
    }

    fun clean(rawText: String, options: SmartCleanupOptions = SmartCleanupOptions()): String {
        val base = rawText.replace(Regex("\\s+"), " ").trim()
        if (base.isEmpty()) return ""

        // 1. Check Voice Shortcuts first (exact match or normalized match)
        val shortcutHit = matchVoiceShortcut(base, options.voiceShortcuts)
        if (shortcutHit != null) return shortcutHit

        if (!options.enabled) {
            return applyPersonalDictionary(base, options.personalDictionary)
        }

        var text = normalizeBasic(base)

        // 2. Remove spoken fillers, stutters & consecutive duplicate words
        text = removeFillersAndRepetitions(text)

        // 3. Apply mid-sentence self-correction ("سه‌شنبه بفرست، نه چهارشنبه" -> "چهارشنبه بفرست")
        text = applySelfCorrections(text)

        // 4. Apply personal dictionary replacements
        text = applyPersonalDictionary(text, options.personalDictionary)

        // 5. Format spoken lists into clean Persian numbered lists
        val formattedList = formatSpokenListIfDetected(text)
        if (formattedList != null) {
            return formattedList
        }

        // 6. Adapt tone based on target app if enabled
        if (options.adaptToneToTargetApp) {
            val tone = classifyAppTone(options.targetPackageName)
            text = applyTone(text, tone)
        }

        // 7. Apply Persian half-space & automatic punctuation polish
        text = polishPersianPunctuation(text)
        return text
    }

    /**
     * Learns word-level replacements when the user manually corrects a transcription
     * (handles both 1-to-1 substitutions and split-word merges such as "شار دی" -> "شاردی").
     */
    fun learnCorrectionsFromEdit(originalText: String, editedText: String): List<Pair<String, String>> {
        val origWords = normalizeBasic(originalText)
            .replace(Regex("[.،؛؟!:\\n]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }
        val editWords = normalizeBasic(editedText)
            .replace(Regex("[.،؛؟!:\\n]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }

        if (origWords.isEmpty() || editWords.isEmpty()) return emptyList()
        val learned = mutableListOf<Pair<String, String>>()
        var i = 0
        var j = 0
        while (i < origWords.size && j < editWords.size) {
            if (origWords[i] == editWords[j]) {
                i++; j++; continue
            }
            // Check 2-word spoken phrase merged into 1 corrected word (e.g. "شار دی" -> "شاردی")
            if (i + 1 < origWords.size &&
                (origWords[i] + origWords[i + 1] == editWords[j] ||
                    (i + 2 < origWords.size && j + 1 < editWords.size && origWords[i + 2] == editWords[j + 1]))
            ) {
                learned.add("${origWords[i]} ${origWords[i + 1]}" to editWords[j])
                i += 2; j += 1
            } else {
                learned.add(origWords[i] to editWords[j])
                i++; j++
            }
        }
        return learned.distinct().take(5)
    }

    private fun matchVoiceShortcut(text: String, shortcuts: Map<String, String>): String? {
        if (shortcuts.isEmpty()) return null
        val normInput = normalizeBasic(text).replace(Regex("[.،؟!]"), "").trim()
        for ((trigger, expansion) in shortcuts) {
            val normTrigger = normalizeBasic(trigger).replace(Regex("[.،؟!]"), "").trim()
            if (normTrigger.isNotEmpty() && normInput == normTrigger) {
                return expansion.trim()
            }
        }
        return null
    }

    private fun normalizeBasic(input: String): String =
        input
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace(Regex("\\s+"), " ")
            .trim()

    fun removeFillersAndRepetitions(input: String): String {
        var s = input

        // Remove false-start stutters like "می‌خوا... می‌خواستم"
        s = s.replace(Regex("([\\p{L}\\u200c]{2,})\\.{2,}\\s+"), "")

        // Remove known spoken fillers when standalone
        for (filler in PERSIAN_FILLERS) {
            s = s.replace(Regex("(^|[\\s،])" + Regex.escape(filler) + "(?=[\\s،.]|$)"), "$1")
        }

        // Remove standalone filler "یعنی" only when NOT part of a self-correction ("نه یعنی")
        s = s.replace(Regex("(^|[\\s،])یعنی(?=[\\s،]+(?!نه\\b))"), "$1")

        // Collapse consecutive identical words ("من من می‌رم" -> "من می‌رم")
        val tokens = s.replace(Regex("\\s+"), " ").trim().split(' ').filter { it.isNotBlank() }
        val deduped = ArrayList<String>(tokens.size)
        for (tok in tokens) {
            val cleanTok = tok.trim('،', '.', '؟', '!')
            val prevClean = deduped.lastOrNull()?.trim('،', '.', '؟', '!')
            if (cleanTok.isNotEmpty() && cleanTok == prevClean) continue
            deduped.add(tok)
        }
        return deduped.joinToString(" ")
            .replace(Regex("\\s+،"), "،")
            .replace(Regex("،\\s*،+"), "،")
            .replace(Regex("^،\\s*"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Handles natural Persian mid-sentence self-corrections:
     * - "سه‌شنبه بفرست، نه چهارشنبه" -> "چهارشنبه بفرست"
     * - "ساعت پنج بیا، ببخشید ساعت شش" -> "ساعت شش بیا"
     * - "برای علی بفرست، نه ببخشید رضا" -> "برای رضا بفرست"
     * - "امروز میام، اشتباه گفتم فردا" -> "فردا میام"
     */
    fun applySelfCorrections(input: String): String {
        val markers = listOf("نه ببخشید", "ببخشید منظورم", "اشتباه گفتم", "منظورم", "ببخشید", "نه")
        val pattern = Regex("^(.*?)[\\s،]+(" + markers.joinToString("|") { Regex.escape(it) } + ")[\\s،]+(.+)$")
        val match = pattern.find(input.trim()) ?: return input

        val beforeRaw = match.groupValues[1].trim().trimEnd('،', '.')
        val correctionRaw = match.groupValues[3].trim().trimEnd('.')
        if (beforeRaw.isEmpty() || correctionRaw.isEmpty()) return input

        val beforeWords = beforeRaw.split(Regex("\\s+")).filter { it.isNotBlank() }
        val corrWords = correctionRaw.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (beforeWords.isEmpty() || corrWords.isEmpty()) return input

        // Case 1: Single/two-word correction matching a day/time/entity at the start of the sentence
        // Example: "سه‌شنبه بفرست" + correction "چهارشنبه" -> "چهارشنبه بفرست"
        if (corrWords.size <= 2 && beforeWords.size >= 2) {
            val dayTokens = setOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "پنجشنبه", "جمعه", "امروز", "فردا", "پس‌فردا")
            val corrFirst = corrWords.first()
            if (corrFirst in dayTokens) {
                val dayIdx = beforeWords.indexOfFirst { it in dayTokens }
                if (dayIdx >= 0) {
                    val replaced = beforeWords.toMutableList()
                    replaced[dayIdx] = correctionRaw
                    return replaced.joinToString(" ")
                }
            }
            // If correction shares a prefix word with a phrase in before (e.g. "ساعت پنج بیا" + "ساعت شش")
            if (corrWords.size == 2) {
                val anchorIdx = beforeWords.indexOfFirst { it == corrFirst }
                if (anchorIdx >= 0 && anchorIdx + 1 < beforeWords.size) {
                    val replaced = beforeWords.toMutableList()
                    replaced[anchorIdx] = corrWords[0]
                    replaced[anchorIdx + 1] = corrWords[1]
                    return replaced.joinToString(" ")
                }
            }
            // General case: replace the first token when before has 2..3 words ("سه‌شنبه بفرست" -> "چهارشنبه بفرست")
            if (beforeWords.size in 2..3 && corrWords.size == 1) {
                val replaced = beforeWords.toMutableList()
                replaced[0] = correctionRaw
                return replaced.joinToString(" ")
            }
        }

        // Case 2: Full clause replacement (e.g. "می‌خواستم بگم نمیام، نه فردا حتماً میام" -> "فردا حتماً میام")
        return correctionRaw
    }

    fun applyPersonalDictionary(input: String, dictionary: Map<String, String>): String {
        if (dictionary.isEmpty()) return input
        var result = input
        val sorted = dictionary.entries.sortedByDescending { it.key.length }
        for ((spoken, preferred) in sorted) {
            if (spoken.isBlank() || preferred.isBlank()) continue
            val regex = Regex("(?<![\\p{L}\\u200c])" + Regex.escape(spoken.trim()) + "(?![\\p{L}\\u200c])")
            result = result.replace(regex, preferred.trim())
        }
        return result
    }

    /**
     * Converts spoken sequential lists into clean numbered Persian lists:
     * "اول خرید نان دوم تماس با مشتری سوم ارسال گزارش" ->
     * ۱. خرید نان
     * ۲. تماس با مشتری
     * ۳. ارسال گزارش
     */
    fun formatSpokenListIfDetected(input: String): String? {
        val ordinalRegex = Regex("(?:^|[\\s،.])(مورد اول|اول|یکم|مورد دوم|دوم|مورد سوم|سوم|مورد چهارم|چهارم|مورد پنجم|پنجم)(?=[\\s،:]+)")
        val matches = ordinalRegex.findAll(input).toList()
        if (matches.size >= 2) {
            val prefix = input.substring(0, matches.first().range.first).trim().trimEnd('،', ':')
            val items = mutableListOf<String>()
            for (i in matches.indices) {
                val start = matches[i].range.last + 1
                val end = if (i + 1 < matches.size) matches[i + 1].range.first else input.length
                val itemText = input.substring(start, end)
                    .trim()
                    .trimStart('،', ':', ' ')
                    .trimEnd('،', '.', ' ')
                if (itemText.isNotEmpty()) {
                    items.add(polishPersianPunctuation(itemText, addFinalPeriod = false))
                }
            }
            if (items.size >= 2) {
                val sb = StringBuilder()
                if (prefix.isNotEmpty()) sb.append(prefix).append(":\n")
                items.forEachIndexed { idx, item ->
                    sb.append(PersianFormat.number(idx + 1)).append(". ").append(item)
                    if (idx < items.lastIndex) sb.append('\n')
                }
                return sb.toString()
            }
        }
        return null
    }

    fun applyTone(input: String, tone: TargetAppTone): String {
        var s = input
        when (tone) {
            TargetAppTone.FORMAL_EMAIL -> {
                val replacements = listOf(
                    "می‌خوام" to "می‌خواهم",
                    "میخوام" to "می‌خواهم",
                    "می‌رم" to "می‌روم",
                    "میرم" to "می‌روم",
                    "می‌آم" to "می‌آیم",
                    "میام" to "می‌آیم",
                    "بفرست" to "ارسال فرمایید",
                    "ببین" to "ملاحظه فرمایید",
                    "مرسی" to "با سپاس",
                    "ممنون" to "سپاسگزارم",
                    "اوکی" to "بسیار خوب"
                )
                for ((from, to) in replacements) {
                    s = s.replace(Regex("(?<![\\p{L}\\u200c])" + Regex.escape(from) + "(?![\\p{L}\\u200c])"), to)
                }
                if (s.startsWith("سلام ") || s.startsWith("سلام،")) {
                    s = "با سلام و احترام، " + s.removePrefix("سلام").trimStart('،', ' ')
                }
            }
            TargetAppTone.CASUAL_MESSENGER -> {
                val replacements = listOf(
                    "می‌خواهم" to "می‌خوام",
                    "می‌روم" to "می‌رم",
                    "ارسال فرمایید" to "بفرست",
                    "با سپاس فراوان" to "ممنون"
                )
                for ((from, to) in replacements) {
                    s = s.replace(Regex("(?<![\\p{L}\\u200c])" + Regex.escape(from) + "(?![\\p{L}\\u200c])"), to)
                }
            }
            TargetAppTone.NEUTRAL -> Unit
        }
        return s
    }

    fun polishPersianPunctuation(input: String, addFinalPeriod: Boolean = true): String {
        var s = input
            .replace(Regex("\\s+([،.؟!:؛])"), "$1")
            .replace(Regex("([،؛:])(?!\\s|$)"), "$1 ")
            // Common Persian ZWNJ half-space polish
            .replace(Regex("\\bمی\\s+(روم|خواهم|خوام|کنم|کند|کنیم|کنید|کنند|شود|شوند|باشد|باشند|توانم|تواند|گویم|گوید|فرستم|آیم|آید|بینم)"), "می‌$1")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (s.isEmpty()) return ""
        if (addFinalPeriod && s.last() !in charArrayOf('.', '؟', '!', '…')) {
            val firstWord = s.split(' ').firstOrNull().orEmpty()
            val isQuestion = QUESTION_STARTERS.any { firstWord == it } || s.endsWith("نیست") || s.endsWith("هست")
            s += if (isQuestion) "؟" else "."
        }
        return s
    }

    private fun shortenOffline(text: String): String {
        val sentences = text.split(Regex("(?<=[.؟!\\n])\\s+")).filter { it.isNotBlank() }
        if (sentences.size > 1) return sentences.first().trim()
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        return if (words.size <= 10) text else words.take(10).joinToString(" ").trimEnd('،', '.') + "."
    }
}
