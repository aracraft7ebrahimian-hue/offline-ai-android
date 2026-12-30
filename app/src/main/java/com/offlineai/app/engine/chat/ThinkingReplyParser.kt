package com.offlineai.app.engine.chat

/**
 * Pure-Kotlin parser that cleanly separates optional model reasoning blocks
 * (`<think>...</think>`, `<|thought|>...<thought|>`, `<|channel>thought\n...<channel|>`)
 * from the final Persian answer.
 *
 * Used by ChatScreen so the reasoning model hides its internal scratchpad by default
 * and offers an optional framed «نمایش فکر» / «پنهان کردن فکر» button per message.
 */
data class ParsedAssistantReply(
    val thinkingText: String?,
    val finalAnswer: String,
    val isStillThinking: Boolean
)

object ThinkingReplyParser {

    private val OPEN_TAGS = listOf("<think>", "<|thought|>", "<|channel>thought\n", "<|channel>thought")
    private val CLOSE_TAGS = listOf("</think>", "<thought|>", "<channel|>")

    fun parse(rawContent: String, isStreaming: Boolean = false): ParsedAssistantReply {
        if (rawContent.isEmpty()) {
            return ParsedAssistantReply(thinkingText = null, finalAnswer = "", isStillThinking = false)
        }

        // Case 1: Explicit opening tag present
        val openMatch = findFirst(rawContent, OPEN_TAGS)
        if (openMatch != null) {
            val (openIdx, openTag) = openMatch
            val afterOpen = openIdx + openTag.length
            val closeMatch = findFirst(rawContent, CLOSE_TAGS, startIndex = afterOpen)
            return if (closeMatch != null) {
                val (closeIdx, closeTag) = closeMatch
                val thought = rawContent.substring(afterOpen, closeIdx).trim().takeIf { it.isNotEmpty() }
                val prefix = rawContent.substring(0, openIdx).trim()
                val suffix = rawContent.substring(closeIdx + closeTag.length).trim()
                val answer = listOf(prefix, suffix).filter { it.isNotEmpty() }.joinToString("\n").trim()
                ParsedAssistantReply(
                    thinkingText = thought,
                    finalAnswer = answer,
                    isStillThinking = false
                )
            } else {
                val thought = rawContent.substring(afterOpen).trim().takeIf { it.isNotEmpty() }
                val prefix = rawContent.substring(0, openIdx).trim()
                ParsedAssistantReply(
                    thinkingText = thought,
                    finalAnswer = prefix,
                    isStillThinking = isStreaming
                )
            }
        }

        // Case 2: Prompt already injected `<think>\n`, so output begins directly with reasoning and contains `</think>`
        val closeOnly = findFirst(rawContent, CLOSE_TAGS)
        if (closeOnly != null) {
            val (closeIdx, closeTag) = closeOnly
            val thought = rawContent.substring(0, closeIdx).trim().takeIf { it.isNotEmpty() }
            val answer = rawContent.substring(closeIdx + closeTag.length).trim()
            return ParsedAssistantReply(
                thinkingText = thought,
                finalAnswer = answer,
                isStillThinking = false
            )
        }

        // Normal non-thinking response
        return ParsedAssistantReply(
            thinkingText = null,
            finalAnswer = rawContent.trim(),
            isStillThinking = false
        )
    }

    /** Strips any reasoning tags completely (for single-turn tools like Translate / Summary / Agents). */
    fun stripThinking(rawContent: String): String {
        val parsed = parse(rawContent, isStreaming = false)
        return parsed.finalAnswer.ifBlank { rawContent.trim() }
    }

    private fun findFirst(text: String, tags: List<String>, startIndex: Int = 0): Pair<Int, String>? {
        var bestIdx = Int.MAX_VALUE
        var bestTag: String? = null
        for (tag in tags) {
            val idx = text.indexOf(tag, startIndex)
            if (idx in 0 until bestIdx) {
                bestIdx = idx
                bestTag = tag
            }
        }
        return if (bestTag != null) bestIdx to bestTag else null
    }
}
