package com.offlineai.app.engine.chat

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.model.modules.AccurateChatModelModule
import com.offlineai.app.model.modules.ReasoningChatModelModule

enum class ChatModelFamily {
    /** Qwen3.5-2B Q4_K_M — ChatML with direct (non-thinking) prefix for fast replies. */
    QWEN35_FAST,
    /** DeepSeek-R1-Distill-Qwen-1.5B Q4_K_M — DeepSeek R1 template with step-by-step <think>...</think>. */
    DEEPSEEK_R1_REASONING,
    /** Gemma 4 E2B QAT Q4 — Gemma 4 <|turn>...<turn|> template for rich, accurate replies. */
    GEMMA4_ACCURATE;

    companion object {
        fun fromModelId(modelId: String?): ChatModelFamily = when (modelId) {
            ReasoningChatModelModule.id -> DEEPSEEK_R1_REASONING
            AccurateChatModelModule.id -> GEMMA4_ACCURATE
            else -> QWEN35_FAST
        }
    }
}

/**
 * Multi-family prompt formatter for Shardy's 3 offline GGUF chat tiers:
 * - Fast (Qwen3.5): ChatML with fast direct reply prefix
 * - Reasoning (DeepSeek-R1): DeepSeek R1 turn markers emitting `<think>...</think>` followed by final Persian answer
 * - Accurate (Gemma 4 E2B): Gemma 4 `<|turn>...<turn|>` format
 */
object QwenPromptFormatter {
    private const val IM_START = "<|im_start|>"
    private const val IM_END = "<|im_end|>"
    private const val DIRECT_THINK_PREFIX = "<think>\n\n</think>\n\n"

    private const val DS_BOS = "<｜begin▁of▁sentence｜>"
    private const val DS_USER = "<｜User｜>"
    private const val DS_ASSISTANT = "<｜Assistant｜>"
    private const val DS_EOS = "<｜end▁of▁sentence｜>"

    private const val G4_TURN_OPEN = "<|turn>"
    private const val G4_TURN_CLOSE = "<turn|>"
    private const val G4_EMPTY_THOUGHT = "<|channel>thought\n<channel|>"

    fun buildPrompt(
        messages: List<ChatMessageEntity>,
        systemPrompt: String = AppConfig.DEFAULT_PERSIAN_SYSTEM_PROMPT,
        maxCharsBudget: Int = 4200,
        continuationPrefix: String? = null,
        family: ChatModelFamily = ChatModelFamily.QWEN35_FAST,
        allowThinking: Boolean = (family == ChatModelFamily.DEEPSEEK_R1_REASONING)
    ): String {
        val selected = selectRecentMessages(messages, systemPrompt.length + (continuationPrefix?.length ?: 0) + 128, maxCharsBudget)
        return when (family) {
            ChatModelFamily.QWEN35_FAST -> buildQwenChatMl(selected, systemPrompt, continuationPrefix)
            ChatModelFamily.DEEPSEEK_R1_REASONING -> buildDeepSeekR1(selected, systemPrompt, continuationPrefix, allowThinking)
            ChatModelFamily.GEMMA4_ACCURATE -> buildGemma4(selected, systemPrompt, continuationPrefix)
        }
    }

    private fun selectRecentMessages(
        messages: List<ChatMessageEntity>,
        baseCost: Int,
        maxCharsBudget: Int
    ): List<ChatMessageEntity> {
        val nonEmpty = messages.filter { it.content.isNotBlank() }
        val selected = ArrayList<ChatMessageEntity>()
        var usedChars = baseCost
        for (i in nonEmpty.indices.reversed()) {
            val msg = nonEmpty[i]
            // Strip any saved <think> block from prior assistant turns to conserve context window
            val clean = if (msg.role == "assistant") ThinkingReplyParser.stripThinking(msg.content) else msg.content.trim()
            val cost = clean.length + 32
            if (selected.isNotEmpty() && usedChars + cost > maxCharsBudget) {
                break
            }
            selected.add(msg.copy(content = clean))
            usedChars += cost
        }
        selected.reverse()
        return selected
    }

    private fun buildQwenChatMl(
        selected: List<ChatMessageEntity>,
        systemPrompt: String,
        continuationPrefix: String?
    ): String {
        val sb = StringBuilder()
        sb.append(IM_START).append("system\n").append(systemPrompt.trim()).append(IM_END).append('\n')
        for (msg in selected) {
            val role = if (msg.role == "assistant") "assistant" else "user"
            sb.append(IM_START).append(role).append('\n').append(msg.content.trim()).append(IM_END).append('\n')
        }
        sb.append(IM_START).append("assistant\n")
        sb.append(DIRECT_THINK_PREFIX)
        if (!continuationPrefix.isNullOrEmpty()) {
            sb.append(continuationPrefix)
        }
        return sb.toString()
    }

    private fun buildDeepSeekR1(
        selected: List<ChatMessageEntity>,
        systemPrompt: String,
        continuationPrefix: String?,
        allowThinking: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append(DS_BOS)
        sb.append(systemPrompt.trim()).append('\n')
        for (msg in selected) {
            if (msg.role == "assistant") {
                sb.append(DS_ASSISTANT).append(msg.content.trim()).append(DS_EOS)
            } else {
                sb.append(DS_USER).append(msg.content.trim())
            }
        }
        sb.append(DS_ASSISTANT)
        if (allowThinking && continuationPrefix.isNullOrEmpty()) {
            sb.append("<think>\n")
        } else {
            sb.append("<think>\n</think>\n")
            if (!continuationPrefix.isNullOrEmpty()) {
                sb.append(continuationPrefix)
            }
        }
        return sb.toString()
    }

    private fun buildGemma4(
        selected: List<ChatMessageEntity>,
        systemPrompt: String,
        continuationPrefix: String?
    ): String {
        val sb = StringBuilder()
        sb.append(G4_TURN_OPEN).append("system\n").append(systemPrompt.trim()).append(G4_TURN_CLOSE).append('\n')
        for (msg in selected) {
            val role = if (msg.role == "assistant") "model" else "user"
            sb.append(G4_TURN_OPEN).append(role).append('\n').append(msg.content.trim()).append(G4_TURN_CLOSE).append('\n')
        }
        sb.append(G4_TURN_OPEN).append("model\n")
        sb.append(G4_EMPTY_THOUGHT)
        if (!continuationPrefix.isNullOrEmpty()) {
            sb.append(continuationPrefix)
        }
        return sb.toString()
    }
}
