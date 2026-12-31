package com.offlineai.app.floating

import com.offlineai.app.core.format.PersianFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Word-level alternative candidates surfaced when a homophone or personal-dictionary
 * correction is applied, allowing the user to tap a word and pick another option.
 */
data class WordAlternative(
    val wordIndex: Int,
    val currentWord: String,
    val candidates: List<String>
)

/**
 * Immutable audit record for every automatic correction so the user can 1-tap Undo.
 */
data class CorrectionRecord(
    val id: Long,
    val rawBefore: String,
    val correctedAfter: String,
    val reason: String,
    val alternatives: List<String> = emptyList()
)

/**
 * Live state emitted by the 3-layer streaming voice pipeline (Section 8.1):
 * - [committedText] is locked via Local Agreement and NEVER rewritten except on explicit
 *   user self-correction ("X، نه Y") or explicit Undo.
 * - [composingText] is the trailing uncertain window (3..6 words max) shown live inside the pill.
 * - [newlyCommittedDelta] is the exact word-level diff newly locked on this update.
 */
data class StreamingTranscriptState(
    val committedText: String = "",
    val composingText: String = "",
    val displayText: String = "",
    val newlyCommittedDelta: String = "",
    val selfCorrectionRewroteCommitted: Boolean = false,
    val lastCorrection: CorrectionRecord? = null,
    val wordAlternatives: List<WordAlternative> = emptyList()
)

data class RealtimeCorrectionConfig(
    val enabled: Boolean = true,
    val removeFillers: Boolean = true,
    val customPersianFillers: Set<String> = emptySet(),
    val customEnglishFillers: Set<String> = emptySet(),
    val personalDictionary: Map<String, String> = emptyMap(),
    val voiceShortcuts: Map<String, String> = emptyMap(),
    val targetPackageName: String? = null,
    val adaptToneToTargetApp: Boolean = false
)

data class RealtimeCorrectionResult(
    val text: String,
    val appliedRecords: List<CorrectionRecord>,
    val wordAlternatives: List<WordAlternative>,
    val hadExplicitSelfCorrection: Boolean
)

/**
 * Layer 3 — Deterministic, ultra-fast (< 2ms), 100% offline real-time speech corrector (Section 8.2).
 *
 * Capabilities:
 * 1. Configurable Persian & English filler removal (preserving meaningful "یعنی" / "like")
 *    and consecutive single-word & 2-word phrase stutter removal.
 * 2. High-precision semantic-category user self-correction ("فردا ساعت سه، نه چهار" -> "فردا ساعت چهار",
 *    "سه‌شنبه بفرست، نه چهارشنبه" -> "چهارشنبه بفرست", "Send at 3, no, 4" -> "Send at 4").
 *    Never modifies text when category match is uncertain.
 * 3. Persian normalization: Arabic ي/ك -> ی/ک, half-space (ZWNJ) for می‌/نمی‌/‌ها/‌های/‌تر/‌ترین,
 *    clean punctuation spacing, Persian digits in Persian sentences.
 * 4. Bidirectional contextual homophone rescoring (غذا/قضا، عرض/ارز، صفر/سفر، صواب/ثواب، خواست/خاست، آذر/آزار)
 *    + Personal Dictionary substitutions with tappable alternative candidates & 1-tap Undo records.
 */
object OfflineRealtimeCorrector {

    private var recordSeq = 1L

    private val DEFAULT_PERSIAN_FILLERS = setOf(
        "اممم", "امم", "اِم", "ام", "اوم", "اومم", "اِه", "اه", "آآآ", "آآ", "هوم", "اوهوم",
        "چیزه", "خب ببین", "عرض کنم که", "عرض کنم"
    )

    private val DEFAULT_ENGLISH_FILLERS = setOf(
        "um", "umm", "uh", "uhh", "er", "erm"
    )

    private val QUESTION_STARTERS_FA = setOf(
        "آیا", "چطور", "چگونه", "چرا", "کی", "کجا", "کدام", "چند", "مگه", "مگر", "چی", "چیه"
    )

    private val MEANINGFUL_YANI_PREFIXES = setOf("این", "اون", "آن", "که", "چی", "چه", "یعنی")

    private enum class SemanticCategory {
        NUMBER_OR_TIME,
        WEEKDAY_OR_DAY,
        MONTH,
        PERSON_NAME,
        UNKNOWN
    }

    private val PERSIAN_NUMBER_WORDS = setOf(
        "صفر", "یک", "دو", "سه", "چهار", "پنج", "شش", "شیش", "هفت", "هشت", "نه", "ده",
        "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "پونزده", "شانزده", "شونزده",
        "هفده", "هجده", "نوزده", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود",
        "صد", "دویست", "پانصد", "هزار", "نیم", "ربع", "ظهر", "صبح", "عصر", "شب"
    )

    private val ENGLISH_NUMBER_WORDS = setOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "twenty", "thirty",
        "forty", "fifty", "hundred", "morning", "noon", "afternoon", "evening", "night"
    )

    private val WEEKDAY_WORDS = setOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "سهشنبه", "چهارشنبه", "پنج‌شنبه", "پنجشنبه", "جمعه",
        "امروز", "فردا", "پس‌فردا", "دیروز", "پریروز",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "today", "tomorrow", "yesterday"
    )

    private val MONTH_WORDS = setOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december"
    )

    private val COMMON_NAMES = setOf(
        "علی", "رضا", "محمد", "حسین", "مهدی", "امیر", "سارا", "مریم", "زهرا", "فاطمه",
        "نگار", "نیما", "پویا", "آرش", "مینا", "نازنین", "فرهاد", "سعید", "حمید", "امید",
        "کیان", "پارسا", "آوا", "تارا", "یلدا", "بابک", "بهرام", "شهاب", "آرمان",
        "ali", "reza", "sara", "maryam", "john", "alex", "david", "emma", "daniel"
    )

    private data class HomophoneRule(
        val pair: Pair<String, String>,
        val contextForFirst: Set<String>,
        val contextForSecond: Set<String>
    )

    private val HOMOPHONE_RULES = listOf(
        HomophoneRule(
            pair = "غذا" to "قضا",
            contextForFirst = setOf("خوردن", "بخوریم", "بخورم", "ناهار", "شام", "صبحانه", "رستوران", "سفارش", "آشپز", "خوشمزه", "پخت", "گرم"),
            contextForSecond = setOf("نماز", "روزه", "حکم", "دادگاه", "قاضی", "قضاوت", "قدر")
        ),
        HomophoneRule(
            pair = "عرض" to "ارز",
            contextForFirst = setOf("سلام", "ادب", "طول", "ارتفاع", "متر", "سانتی", "خیابان", "خدمت", "کردم", "می‌کنم"),
            contextForSecond = setOf("دلار", "یورو", "قیمت", "صرافی", "نرخ", "بازار", "خرید", "فروش", "دیجیتال", "بانک")
        ),
        HomophoneRule(
            pair = "سفر" to "صفر",
            contextForFirst = setOf("مسافرت", "تور", "بلیط", "قطار", "هواپیما", "جاده", "شمال", "کیش", "مشهد", "تهران", "رفتم", "می‌ریم", "بریم"),
            contextForSecond = setOf("عدد", "درجه", "ساعت", "درصد", "شماره", "کد", "مقدار", "کیلومتر", "تا")
        ),
        HomophoneRule(
            pair = "ثواب" to "صواب",
            contextForFirst = setOf("خیر", "اجر", "خدا", "کار", "کمک", "دعا", "صدقه", "داره", "دارد"),
            contextForSecond = setOf("درست", "صلاح", "تصمیم", "ناصواب", "رای")
        ),
        HomophoneRule(
            pair = "خواست" to "خاست",
            contextForFirst = setOf("درخواست", "دل", "مطلب", "بیاد", "بیاید", "بگه", "بگوید", "برود", "بفرستد"),
            contextForSecond = setOf("از", "جا", "جایش", "بلند", "ایستاد")
        ),
        HomophoneRule(
            pair = "خواب" to "خاب",
            contextForFirst = setOf("شب", "بیدار", "تخت", "صبح", "می‌خوابم", "ببره", "دیدم", "خسته"),
            contextForSecond = emptySet()
        ),
        HomophoneRule(
            pair = "آذر" to "آزار",
            contextForFirst = setOf("ماه", "پاییز", "آبان", "دی", "تاریخ", "روز", "تولد"),
            contextForSecond = setOf("اذیت", "ناراحت", "مردم", "میده", "می‌دهد")
        )
    )

    private val ZWNJ_PREFIXES = listOf("می", "نمی")
    private val ZWNJ_SUFFIXES = setOf("ها", "های", "هام", "هات", "هاش", "هایم", "هایت", "هایش", "تر", "ترین")
    private val NOT_VERB_AFTER_MI = setOf("و", "یا", "که", "در", "از", "به", "با", "برای", "را", "این", "آن", "نه")

    fun correctRealtime(
        rawInput: String,
        config: RealtimeCorrectionConfig = RealtimeCorrectionConfig(),
        finalizePunctuation: Boolean = false
    ): RealtimeCorrectionResult {
        val trimmed = rawInput.replace(Regex("\\s+"), " ").trim()
        if (trimmed.isEmpty()) {
            return RealtimeCorrectionResult("", emptyList(), emptyList(), false)
        }

        // Voice shortcut exact match when finalizing
        if (finalizePunctuation && config.voiceShortcuts.isNotEmpty()) {
            val normKey = normalizeCharacters(trimmed).replace(Regex("[.،؟!]"), "").trim()
            for ((trigger, expansion) in config.voiceShortcuts) {
                val t = normalizeCharacters(trigger).replace(Regex("[.،؟!]"), "").trim()
                if (t.isNotEmpty() && normKey == t) {
                    return RealtimeCorrectionResult(
                        text = expansion.trim(),
                        appliedRecords = listOf(CorrectionRecord(recordSeq++, trimmed, expansion.trim(), "میان‌بر صوتی")),
                        wordAlternatives = emptyList(),
                        hadExplicitSelfCorrection = false
                    )
                }
            }
        }

        val records = mutableListOf<CorrectionRecord>()
        val alternatives = mutableListOf<WordAlternative>()

        // Step 1: Arabic -> Persian letter normalization & whitespace cleanup
        var text = normalizeCharacters(trimmed)
        if (!config.enabled) {
            text = SmartSpeechCleaner.applyPersonalDictionary(text, config.personalDictionary)
            return RealtimeCorrectionResult(text, emptyList(), emptyList(), false)
        }

        // Step 2: Configurable filler & stutter repetition removal (preserves meaningful "یعنی" / "like")
        if (config.removeFillers) {
            val beforeFillers = text
            text = removeFillersAndStutters(text, config.customPersianFillers, config.customEnglishFillers)
            if (text != beforeFillers) {
                records.add(CorrectionRecord(recordSeq++, beforeFillers, text, "حذف کلمه اضافه/تکرار"))
            }
        }

        // Step 3: Semantic-category self-correction ("فردا ساعت سه، نه چهار" -> "فردا ساعت چهار")
        val beforeSelf = text
        val selfCorrected = applySemanticSelfCorrection(text, config.personalDictionary)
        val hadSelfCorrection = selfCorrected != beforeSelf
        if (hadSelfCorrection) {
            text = selfCorrected
            records.add(CorrectionRecord(recordSeq++, beforeSelf, text, "اصلاح گفتار کاربر"))
        }

        // Step 4: Persian ZWNJ (half-space) normalization
        text = applyPersianHalfSpace(text)

        // Step 5: Personal dictionary substitutions (with Undo & alternative candidate)
        if (config.personalDictionary.isNotEmpty()) {
            val beforeDict = text
            text = SmartSpeechCleaner.applyPersonalDictionary(text, config.personalDictionary)
            if (text != beforeDict) {
                records.add(CorrectionRecord(recordSeq++, beforeDict, text, "فرهنگ شخصی"))
            }
        }

        // Step 6: Bidirectional contextual homophone rescoring
        val (rescored, homophoneRecords, homophoneAlts) = rescoreContextualHomophones(text)
        text = rescored
        records.addAll(homophoneRecords)
        alternatives.addAll(homophoneAlts)

        // Step 7: Spoken list formatting (only on finalize)
        if (finalizePunctuation) {
            val formattedList = SmartSpeechCleaner.formatSpokenListIfDetected(text)
            if (formattedList != null) {
                text = formattedList
            } else {
                if (config.adaptToneToTargetApp) {
                    val tone = SmartSpeechCleaner.classifyAppTone(config.targetPackageName)
                    text = SmartSpeechCleaner.applyTone(text, tone)
                }
                text = polishPunctuationAndDigits(text, addEndMark = true)
            }
        } else {
            text = polishPunctuationAndDigits(text, addEndMark = false)
        }

        return RealtimeCorrectionResult(
            text = text,
            appliedRecords = records,
            wordAlternatives = alternatives,
            hadExplicitSelfCorrection = hadSelfCorrection
        )
    }

    fun normalizeCharacters(input: String): String =
        input
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace(Regex("\\s+"), " ")
            .trim()

    fun removeFillersAndStutters(
        input: String,
        customFa: Set<String> = emptySet(),
        customEn: Set<String> = emptySet()
    ): String {
        var s = input
        // Remove false starts ending with ellipsis ("می‌خوا... می‌خواستم")
        s = s.replace(Regex("([\\p{L}\\u200c]{2,})\\.{2,}\\s+"), "")

        val faFillers = DEFAULT_PERSIAN_FILLERS + customFa
        val enFillers = DEFAULT_ENGLISH_FILLERS + customEn

        val rawTokens = s.split(Regex("\\s+")).filter { it.isNotBlank() }
        val filtered = ArrayList<String>(rawTokens.size)
        for (i in rawTokens.indices) {
            val tok = rawTokens[i]
            val bare = tok.trim('،', ',', '.', '؟', '?', '!', '؛').lowercase()
            val prevBare = filtered.lastOrNull()?.trim('،', ',', '.', '؟', '?', '!', '؛')?.lowercase()
            val nextBare = rawTokens.getOrNull(i + 1)?.trim('،', ',', '.', '؟', '?', '!', '؛')?.lowercase()

            // Remove known standalone Persian/English fillers
            if (bare in faFillers || bare in enFillers) continue

            // Contextual "یعنی": keep if preceded by این/اون/آن/که/چی ("این یعنی چی") or part of "X یعنی Y" self-correction
            if (bare == "یعنی") {
                val isMeaningful = prevBare in MEANINGFUL_YANI_PREFIXES || nextBare in setOf("چی", "چه", "چیه", "چیست")
                val isSelfCorrectionCandidate = prevBare != null && nextBare != null &&
                    classifyCategory(prevBare, emptyMap()) != SemanticCategory.UNKNOWN &&
                    classifyCategory(prevBare, emptyMap()) == classifyCategory(nextBare, emptyMap())
                if (!isMeaningful && !isSelfCorrectionCandidate && (i == 0 || tok.endsWith("،") || filtered.lastOrNull()?.endsWith("،") == true)) {
                    continue
                }
            }

            // Contextual English "like": drop ONLY if framed by commas (", like,") or repeated ("like like")
            if (bare == "like" && ((filtered.lastOrNull()?.endsWith(",") == true && tok.endsWith(",")) || prevBare == "like")) {
                continue
            }

            // Collapse consecutive duplicate single words ("من من می‌خوام" -> "من می‌خوام")
            if (bare.isNotEmpty() && bare == prevBare && bare !in setOf("نه")) continue

            filtered.add(tok)
        }

        // Collapse consecutive duplicate 2-word phrases ("فردا صبح فردا صبح میام" -> "فردا صبح میام")
        val dedupedPhrases = ArrayList<String>(filtered.size)
        var idx = 0
        while (idx < filtered.size) {
            if (idx + 3 < filtered.size &&
                bareWord(filtered[idx]) == bareWord(filtered[idx + 2]) &&
                bareWord(filtered[idx + 1]) == bareWord(filtered[idx + 3])
            ) {
                dedupedPhrases.add(filtered[idx])
                dedupedPhrases.add(filtered[idx + 1])
                idx += 4
            } else {
                dedupedPhrases.add(filtered[idx])
                idx += 1
            }
        }

        return dedupedPhrases.joinToString(" ")
            .replace(Regex("\\s+،"), "،")
            .replace(Regex("،\\s*،+"), "،")
            .replace(Regex("^،\\s*"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * High-precision semantic-category self-correction (Section 8.2):
     * - "فردا ساعت سه، نه چهار" -> "فردا ساعت چهار"
     * - "سه‌شنبه بفرست، نه چهارشنبه" -> "چهارشنبه بفرست"
     * - "به علی بگو، ببخشید رضا" -> "به رضا بگو"
     * - "فردا ساعت سه، نه نه چهار" -> "فردا ساعت چهار"
     * - "Send at 3, no, 4" -> "Send at 4"
     * - "Meet on Monday, I mean Tuesday" -> "Meet on Tuesday"
     * If uncertain (mismatched or unknown categories), leaves original text untouched.
     */
    fun applySemanticSelfCorrection(
        input: String,
        personalDictionary: Map<String, String> = emptyMap()
    ): String {
        val tokens = input.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        if (tokens.size < 3) return input

        var i = 1
        while (i < tokens.size - 1) {
            val markerSpan = matchCorrectionMarkerSpan(tokens, i)
            if (markerSpan == 0) {
                i++
                continue
            }
            val markerStart = i
            val replacementIdx = markerStart + markerSpan
            if (replacementIdx >= tokens.size) break

            val replacementTok = tokens[replacementIdx]
            val replacementBare = bareWord(replacementTok)
            val replacementCat = classifyCategory(replacementBare, personalDictionary)

            if (replacementCat != SemanticCategory.UNKNOWN) {
                // Search backwards up to 5 tokens for a matching semantic category to replace
                val searchStart = (markerStart - 1)
                val searchMin = (markerStart - 5).coerceAtLeast(0)
                var targetIdx = -1
                for (j in searchStart downTo searchMin) {
                    val candBare = bareWord(tokens[j])
                    if (classifyCategory(candBare, personalDictionary) == replacementCat && candBare != replacementBare) {
                        targetIdx = j
                        break
                    }
                }
                if (targetIdx >= 0) {
                    // Replace target token cleanly and strip trailing comma from token before marker
                    tokens[targetIdx] = replacementBare
                    if (markerStart - 1 >= 0 && markerStart - 1 != targetIdx) {
                        tokens[markerStart - 1] = tokens[markerStart - 1].trimEnd('،', ',')
                    }
                    // Remove marker tokens + the consumed replacement token
                    val removeCount = markerSpan + 1
                    repeat(removeCount) {
                        if (markerStart < tokens.size) tokens.removeAt(markerStart)
                    }
                    // Continue scanning from current index in case of chained self-corrections
                    continue
                }
            }
            i++
        }

        return tokens.joinToString(" ")
            .replace(Regex("\\s+،"), "،")
            .replace(Regex("\\s+,"), ",")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun matchCorrectionMarkerSpan(tokens: List<String>, idx: Int): Int {
        val w0 = bareWord(tokens[idx])
        val w1 = tokens.getOrNull(idx + 1)?.let(::bareWord)
        val prevHasPause = tokens[idx - 1].endsWith("،") || tokens[idx - 1].endsWith(",")
        return when {
            w0 == "نه" && w1 == "نه" -> 2
            w0 == "نه" && w1 == "ببخشید" -> 2
            w0 == "ببخشید" && w1 == "منظورم" -> 2
            w0 == "اشتباه" && w1 == "گفتم" -> 2
            w0 == "i" && w1 == "mean" -> 2
            w0 == "no" && w1 == "sorry" -> 2
            w0 == "نه" -> 1
            w0 == "ببخشید" -> 1
            w0 == "منظورم" -> 1
            w0 == "یعنی" -> 1
            w0 == "sorry" && (prevHasPause || tokens[idx].endsWith(",")) -> 1
            w0 == "no" && (prevHasPause || tokens[idx].endsWith(",")) -> 1
            else -> 0
        }
    }

    private fun classifyCategory(bare: String, personalDict: Map<String, String>): SemanticCategory {
        if (bare.isEmpty()) return SemanticCategory.UNKNOWN
        val latinDigits = bare.map { ch ->
            when (ch) {
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            }
        }.joinToString("")
        if (latinDigits.matches(Regex("^\\d+([:.]\\d+)?$"))) return SemanticCategory.NUMBER_OR_TIME
        if (bare in PERSIAN_NUMBER_WORDS || bare in ENGLISH_NUMBER_WORDS) return SemanticCategory.NUMBER_OR_TIME
        if (bare in WEEKDAY_WORDS) return SemanticCategory.WEEKDAY_OR_DAY
        if (bare in MONTH_WORDS) return SemanticCategory.MONTH
        if (bare in COMMON_NAMES || personalDict.values.any { it.equals(bare, ignoreCase = true) }) {
            return SemanticCategory.PERSON_NAME
        }
        return SemanticCategory.UNKNOWN
    }

    fun applyPersianHalfSpace(input: String): String {
        val tokens = input.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size < 2) return input
        val out = ArrayList<String>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val cur = tokens[i]
            val next = tokens.getOrNull(i + 1)
            // Prefix ZWNJ: "می روم" -> "می‌روم", "نمی خواهم" -> "نمی‌خواهم"
            if (cur in ZWNJ_PREFIXES && next != null && isPersianWord(next) && bareWord(next) !in NOT_VERB_AFTER_MI) {
                out.add("$cur\u200c$next")
                i += 2
                continue
            }
            // Suffix ZWNJ: "کتاب ها" -> "کتاب‌ها", "بهتر تر" / "بزرگ ترین" -> "بزرگ‌ترین"
            if (out.isNotEmpty() && bareWord(cur) in ZWNJ_SUFFIXES && isPersianWord(out.last()) && !out.last().endsWith('،')) {
                val prev = out.removeAt(out.lastIndex)
                out.add("$prev\u200c$cur")
                i += 1
                continue
            }
            out.add(cur)
            i += 1
        }
        return out.joinToString(" ")
    }

    private fun rescoreContextualHomophones(
        input: String
    ): Triple<String, List<CorrectionRecord>, List<WordAlternative>> {
        val tokens = input.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        if (tokens.size < 2) return Triple(input, emptyList(), emptyList())

        val records = mutableListOf<CorrectionRecord>()
        val alternatives = mutableListOf<WordAlternative>()
        val contextWindowSet = tokens.map(::bareWord).toSet()

        for (i in tokens.indices) {
            val bare = bareWord(tokens[i])
            val suffixPunct = tokens[i].substring(bare.length.coerceAtMost(tokens[i].length))
            for (rule in HOMOPHONE_RULES) {
                val (w1, w2) = rule.pair
                if (bare != w1 && bare != w2) continue
                val score1 = rule.contextForFirst.count { it in contextWindowSet }
                val score2 = rule.contextForSecond.count { it in contextWindowSet }
                val chosen = when {
                    score1 > score2 -> w1
                    score2 > score1 -> w2
                    else -> bare
                }
                val other = if (chosen == w1) w2 else w1
                alternatives.add(
                    WordAlternative(
                        wordIndex = i,
                        currentWord = chosen,
                        candidates = listOf(chosen, other)
                    )
                )
                if (chosen != bare) {
                    val before = tokens.joinToString(" ")
                    tokens[i] = chosen + suffixPunct
                    val after = tokens.joinToString(" ")
                    records.add(
                        CorrectionRecord(
                            id = recordSeq++,
                            rawBefore = before,
                            correctedAfter = after,
                            reason = "اصلاح هم‌صدا ($bare ← $chosen)",
                            alternatives = listOf(chosen, bare)
                        )
                    )
                }
            }
        }
        return Triple(tokens.joinToString(" "), records, alternatives)
    }

    fun polishPunctuationAndDigits(input: String, addEndMark: Boolean): String {
        var s = input
            .replace(Regex("\\s+([،؟.!؛:])"), "$1")
            .replace(Regex("([،؛:])([^\\s])"), "$1 $2")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (s.isEmpty()) return ""

        val hasPersianChars = s.any { it in '\u0600'..'\u06FF' }
        if (hasPersianChars) {
            s = PersianFormat.toPersianDigits(s)
        }
        if (addEndMark) {
            val last = s.last()
            if (last !in charArrayOf('.', '؟', '?', '!', '؛', ':')) {
                val firstWord = bareWord(s.substringBefore(' '))
                val isQuestion = firstWord in QUESTION_STARTERS_FA ||
                    s.contains("آیا ") || s.endsWith("نیست") || s.endsWith("مگه") || s.endsWith("چطوره")
                s += if (isQuestion) (if (hasPersianChars) "؟" else "?") else "."
            }
        }
        return s
    }

    private fun bareWord(token: String): String =
        token.trim('،', ',', '.', '؟', '?', '!', '؛', ':', '"', '«', '»').lowercase()

    private fun isPersianWord(token: String): Boolean =
        token.any { it in '\u0600'..'\u06FF' }
}

/**
 * Layer 2 — Local Agreement Streaming Stabilizer (Section 8.1).
 *
 * Guarantees:
 * - A word is locked into [committedTokens] ONLY after matching across 2 consecutive partial hypotheses
 *   OR after [vadSilenceCommitMs] (~600ms) of VAD silence.
 * - Only the trailing [uncertainWindowMaxWords] (3..6 words) remain mutable as [composingText].
 * - Committed text is NEVER rewritten unless an explicit user self-correction ("X، نه Y") fires or
 *   the user taps Undo.
 * - Rate-limited to <= 5 updates/sec ([minEmitIntervalMs] = 200ms) with word-level diffing so UI and
 *   target text boxes never flicker, duplicate, or jump the cursor.
 */
class StreamingVoiceStabilizer(
    private val uncertainWindowMaxWords: Int = 5,
    private val vadSilenceCommitMs: Long = 600L,
    private val minEmitIntervalMs: Long = 200L
) {
    private val committedTokens = mutableListOf<String>()
    private var previousHypothesisTokens: List<String> = emptyList()
    private var lastCommittedCount = 0
    private var lastEmitMs = 0L
    private var lastEmittedDisplay = ""
    private val undoStack = ArrayDeque<Pair<List<String>, CorrectionRecord>>()
    private var latestAlternatives: List<WordAlternative> = emptyList()

    fun reset() {
        committedTokens.clear()
        previousHypothesisTokens = emptyList()
        lastCommittedCount = 0
        lastEmitMs = 0L
        lastEmittedDisplay = ""
        undoStack.clear()
        latestAlternatives = emptyList()
    }

    fun onHypothesis(
        rawHypothesis: String,
        config: RealtimeCorrectionConfig,
        nowMs: Long,
        vadSilentMs: Long = 0L,
        forceFinalize: Boolean = false
    ): StreamingTranscriptState? {
        if (!forceFinalize && lastEmitMs > 0L && (nowMs - lastEmitMs) < minEmitIntervalMs) {
            return null
        }

        val corrected = OfflineRealtimeCorrector.correctRealtime(
            rawInput = rawHypothesis,
            config = config,
            finalizePunctuation = forceFinalize
        )
        val newTokens = corrected.text.split(Regex("\\s+")).filter { it.isNotBlank() }
        latestAlternatives = corrected.wordAlternatives

        var rewroteCommitted = false
        if (corrected.hadExplicitSelfCorrection && committedTokens.isNotEmpty()) {
            // Explicit user self-correction ("فردا ساعت سه، نه چهار") is allowed to revise committed prefix
            val snapshot = committedTokens.toList()
            val rec = corrected.appliedRecords.lastOrNull()
            if (rec != null) {
                undoStack.addLast(snapshot to rec)
            }
            val lockCount = if (forceFinalize || vadSilentMs >= vadSilenceCommitMs) {
                newTokens.size
            } else {
                (newTokens.size - uncertainWindowMaxWords).coerceAtLeast(0)
            }
            committedTokens.clear()
            committedTokens.addAll(newTokens.take(lockCount))
            rewroteCommitted = true
        } else {
            // Save undo point if a homophone/dictionary correction touched the active text
            val rec = corrected.appliedRecords.lastOrNull()
            if (rec != null && (undoStack.lastOrNull()?.second?.correctedAfter != rec.correctedAfter)) {
                undoStack.addLast(previousHypothesisTokens.toList() to rec)
            }

            // Compute Local Agreement prefix between previous & current hypothesis
            val maxAgree = minOf(previousHypothesisTokens.size, newTokens.size)
            var agreeLen = 0
            while (agreeLen < maxAgree && previousHypothesisTokens[agreeLen] == newTokens[agreeLen]) {
                agreeLen++
            }

            val targetLockCount = when {
                forceFinalize || vadSilentMs >= vadSilenceCommitMs -> newTokens.size
                else -> minOf(agreeLen, (newTokens.size - uncertainWindowMaxWords).coerceAtLeast(0))
            }

            // Only APPEND newly agreed tokens — never overwrite existing committed tokens!
            if (targetLockCount > committedTokens.size) {
                for (k in committedTokens.size until targetLockCount) {
                    if (k < newTokens.size) committedTokens.add(newTokens[k])
                }
            }
        }

        previousHypothesisTokens = newTokens

        // Trailing uncertain composing window: strictly the words after committedTokens, capped to uncertainWindowMaxWords
        val composingTokens = if (forceFinalize || vadSilentMs >= vadSilenceCommitMs) {
            emptyList()
        } else if (newTokens.size > committedTokens.size) {
            newTokens.subList(committedTokens.size, newTokens.size).takeLast(uncertainWindowMaxWords)
        } else {
            emptyList()
        }

        val committedStr = committedTokens.joinToString(" ")
        val composingStr = composingTokens.joinToString(" ")
        val displayStr = listOf(committedStr, composingStr).filter { it.isNotBlank() }.joinToString(" ")

        // Word-level diff: compute newly committed words since previous emit
        val delta = if (!rewroteCommitted && committedTokens.size > lastCommittedCount) {
            committedTokens.subList(lastCommittedCount, committedTokens.size).joinToString(" ")
        } else {
            ""
        }
        lastCommittedCount = committedTokens.size

        if (!forceFinalize && displayStr == lastEmittedDisplay && delta.isEmpty() && !rewroteCommitted) {
            return null
        }

        lastEmitMs = nowMs
        lastEmittedDisplay = displayStr
        return StreamingTranscriptState(
            committedText = committedStr,
            composingText = composingStr,
            displayText = displayStr,
            newlyCommittedDelta = delta,
            selfCorrectionRewroteCommitted = rewroteCommitted,
            lastCorrection = undoStack.lastOrNull()?.second,
            wordAlternatives = latestAlternatives
        )
    }

    /** Reverts the last automatic correction immediately (Section 8 Undo). */
    fun undoLastCorrection(): StreamingTranscriptState? {
        val (prevTokens, rec) = undoStack.removeLastOrNull() ?: return null
        val restored = rec.rawBefore.split(Regex("\\s+")).filter { it.isNotBlank() }
        committedTokens.clear()
        committedTokens.addAll(if (restored.isNotEmpty()) restored else prevTokens)
        previousHypothesisTokens = committedTokens.toList()
        lastCommittedCount = committedTokens.size
        val text = committedTokens.joinToString(" ")
        lastEmittedDisplay = text
        return StreamingTranscriptState(
            committedText = text,
            composingText = "",
            displayText = text,
            newlyCommittedDelta = "",
            selfCorrectionRewroteCommitted = true,
            lastCorrection = undoStack.lastOrNull()?.second,
            wordAlternatives = emptyList()
        )
    }

    /** Replaces a word at [wordIndex] with an alternative candidate tapped by the user. */
    fun applyWordAlternative(wordIndex: Int, replacement: String): StreamingTranscriptState? {
        val all = (committedTokens + previousHypothesisTokens.drop(committedTokens.size)).toMutableList()
        if (wordIndex !in all.indices) return null
        val old = all[wordIndex]
        if (old == replacement) return null
        all[wordIndex] = replacement
        if (wordIndex < committedTokens.size) {
            committedTokens[wordIndex] = replacement
        }
        previousHypothesisTokens = all
        val committedStr = committedTokens.joinToString(" ")
        val composingStr = all.drop(committedTokens.size).joinToString(" ")
        val displayStr = listOf(committedStr, composingStr).filter { it.isNotBlank() }.joinToString(" ")
        lastEmittedDisplay = displayStr
        return StreamingTranscriptState(
            committedText = committedStr,
            composingText = composingStr,
            displayText = displayStr,
            newlyCommittedDelta = "",
            selfCorrectionRewroteCommitted = wordIndex < committedTokens.size,
            lastCorrection = undoStack.lastOrNull()?.second,
            wordAlternatives = latestAlternatives
        )
    }
}

/**
 * Asynchronous, non-blocking conflated coroutine pipeline connecting Layer 1 (Streaming ASR)
 * to Layers 2 & 3 on Dispatchers.Default so UI thread is NEVER blocked and stale partials drop.
 */
class StreamingVoicePipeline(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val stabilizer: StreamingVoiceStabilizer = StreamingVoiceStabilizer()
) {
    private data class PartialPacket(
        val rawText: String,
        val config: RealtimeCorrectionConfig,
        val nowMs: Long,
        val vadSilentMs: Long
    )

    private val incoming = Channel<PartialPacket>(capacity = Channel.CONFLATED)
    private val _state = MutableStateFlow(StreamingTranscriptState())
    val stateFlow: StateFlow<StreamingTranscriptState> = _state.asStateFlow()

    private var workerJob: Job? = null

    fun start() {
        stop()
        stabilizer.reset()
        _state.value = StreamingTranscriptState()
        workerJob = scope.launch(dispatcher) {
            for (pkt in incoming) {
                val updated = stabilizer.onHypothesis(
                    rawHypothesis = pkt.rawText,
                    config = pkt.config,
                    nowMs = pkt.nowMs,
                    vadSilentMs = pkt.vadSilentMs,
                    forceFinalize = false
                )
                if (updated != null) {
                    _state.value = updated
                }
            }
        }
    }

    fun offerPartial(
        rawText: String,
        config: RealtimeCorrectionConfig,
        nowMs: Long,
        vadSilentMs: Long = 0L
    ) {
        incoming.trySend(PartialPacket(rawText, config, nowMs, vadSilentMs))
    }

    fun finalizeSync(
        rawText: String,
        config: RealtimeCorrectionConfig,
        nowMs: Long
    ): StreamingTranscriptState {
        val finalState = stabilizer.onHypothesis(
            rawHypothesis = rawText,
            config = config,
            nowMs = nowMs,
            vadSilentMs = 1_000L,
            forceFinalize = true
        ) ?: _state.value
        _state.value = finalState
        return finalState
    }

    fun undoLastCorrection(): StreamingTranscriptState? {
        val reverted = stabilizer.undoLastCorrection() ?: return null
        _state.value = reverted
        return reverted
    }

    fun chooseWordAlternative(wordIndex: Int, replacement: String): StreamingTranscriptState? {
        val updated = stabilizer.applyWordAlternative(wordIndex, replacement) ?: return null
        _state.value = updated
        return updated
    }

    fun stop() {
        workerJob?.cancel()
        workerJob = null
    }
}
