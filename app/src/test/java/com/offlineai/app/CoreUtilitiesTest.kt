package com.offlineai.app

import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.engine.chat.QwenPromptFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreUtilitiesTest {

    @Test
    fun persianDigitsAndSizesFormatCorrectly() {
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianFormat.digitsOnly("1234567890"))
        assertEquals("۳۴٫۲ مگابایت", PersianFormat.bytes(35_815_690L))
        assertEquals("۱٫۱۹ گیگابایت", PersianFormat.bytes(1_280_835_840L))
        assertEquals("۰۱:۰۵", PersianFormat.durationSeconds(65f))
        assertEquals("۷۵٪", PersianFormat.percent(0.75f))
    }

    @Test
    fun jalaliCalendarConvertsKnownDateCorrectly() {
        // 2026-03-21 is 1405-01-01 (Nowruz 1405)
        val nowruz = JalaliCalendar.fromGregorian(2026, 3, 21)
        assertEquals(JalaliCalendar.JalaliDate(1405, 1, 1), nowruz)

        // 2026-12-30 is 1405-10-09 (9 Dey 1405)
        val dey = JalaliCalendar.fromGregorian(2026, 12, 30)
        assertEquals(JalaliCalendar.JalaliDate(1405, 10, 9), dey)
    }

    @Test
    fun wordsToTextRespectsJoinFlag() {
        val words = listOf(
            WordTimestamp("سلام،", 0.0f, 0.4f, join = false),
            WordTimestamp("خوبی؟", 0.45f, 0.9f, join = false),
            WordTimestamp("\n", 0.9f, 0.9f, join = true),
            WordTimestamp("ممنون.", 1.0f, 1.4f, join = false)
        )
        assertEquals("سلام، خوبی؟\nممنون.", AsrJsonCodec.wordsToText(words))
    }

    @Test
    fun qwenPromptFormatterUsesDirectThinkingPrefixAndContinuation() {
        val history = listOf(
            ChatMessageEntity(id = 1, sessionId = 1, role = "user", content = "سلام، خوبی؟")
        )
        val prompt = QwenPromptFormatter.buildPrompt(history, continuationPrefix = "سلام! ")
        assertTrue(prompt.startsWith("<|im_start|>system\n"))
        assertTrue(prompt.contains("<|im_start|>user\nسلام، خوبی؟<|im_end|>\n"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\nسلام! "))
    }
}
