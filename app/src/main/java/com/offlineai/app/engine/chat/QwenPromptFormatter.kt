package com.offlineai.app.engine.chat

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.storage.chat.ChatMessageEntity

/**
 * Formats conversation history using the official Qwen3.5 ChatML template with direct-answer mode
 * (`<think>\n\n</think>\n\n`) so mobile inference stays fast, concise, and free of long hidden
 * thinking chains on 4-6 GB RAM devices.
 */
object QwenPromptFormatter {

    private const val IM_START = "<|im_start|>"
    private const val IM_END = "<|im_end|>"
    private const val DIRECT_THINK_PREFIX = "<think>\n\n</think>\n\n"

    /**
     * Builds a ChatML prompt bounded to roughly [maxCharsBudget] characters by dropping oldest
     * turns first while preserving the Persian system prompt and the latest user turn.
     *
     * When [continuationPrefix] is non-null, appends it to the open assistant turn so the model
     * continues seamlessly from where the user paused/stopped generation.
     */
    fun buildPrompt(
        messages: List<ChatMessageEntity>,
        systemPrompt: String = AppConfig.DEFAULT_PERSIAN_SYSTEM_PROMPT,
        maxCharsBudget: Int = 6000,
        continuationPrefix: String? = null
    ): String {
        val sb = StringBuilder()
        sb.append(IM_START).append("system\n")
        sb.append(systemPrompt.trim())
        sb.append(IM_END).append('\n')

        val nonEmpty = messages.filter { it.content.isNotBlank() }
        // Select recent turns that fit inside maxCharsBudget
        val selected = ArrayList<ChatMessageEntity>()
        var usedChars = sb.length + (continuationPrefix?.length ?: 0) + 64
        for (i in nonEmpty.indices.reversed()) {
            val msg = nonEmpty[i]
            val cost = msg.content.length + 32
            if (selected.isNotEmpty() && usedChars + cost > maxCharsBudget) {
                break
            }
            selected.add(msg)
            usedChars += cost
        }
        selected.reverse()

        for (msg in selected) {
            val role = if (msg.role == "assistant") "assistant" else "user"
            sb.append(IM_START).append(role).append('\n')
            sb.append(msg.content.trim())
            sb.append(IM_END).append('\n')
        }

        sb.append(IM_START).append("assistant\n")
        sb.append(DIRECT_THINK_PREFIX)
        if (!continuationPrefix.isNullOrEmpty()) {
            sb.append(continuationPrefix)
        }
        return sb.toString()
    }
}
