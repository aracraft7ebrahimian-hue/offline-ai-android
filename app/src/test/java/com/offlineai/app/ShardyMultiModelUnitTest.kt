package com.offlineai.app

import androidx.test.core.app.ApplicationProvider
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.engine.chat.ChatModelFamily
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.engine.chat.QwenPromptFormatter
import com.offlineai.app.engine.chat.ThinkingReplyParser
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.AccurateAsrModelModule
import com.offlineai.app.model.modules.AccurateChatModelModule
import com.offlineai.app.model.modules.HeavyAsrModelModule
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.ReasoningChatModelModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Strict unit tests for Shardy v4.3 multi-model ASR & Offline Chat architecture:
 * - Zero third-party model names anywhere in UI metadata
 * - 6 GB+ RAM warnings on Heavy ASR and Accurate Chat
 * - Thinking block hiding + optional «نمایش فکر» parsing (streaming & completed)
 * - Multi-family prompt formatting (Fast Qwen3.5, Reasoning DeepSeek-R1, Accurate Gemma 4)
 * - Active model selection, active model deletion fallback, undownloaded model behavior
 * - 4 GB vs 6 GB+ RAM profile selection
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShardyMultiModelUnitTest {

    @Test
    fun allSixAsrAndChatModelsHaveZeroThirdPartyNamesInUiLabels() {
        val forbidden = listOf(
            "shenava", "rizeh", "koochik", "tinyasr", "sherpa", "whisper", "silero",
            "qwen", "deepseek", "gemma", "llama", "gguf", "ggml", "onnx", "piper", "mana", "reza2kn", "unsloth"
        )
        val all = listOf(
            PersianAsrModelModule,
            AccurateAsrModelModule,
            HeavyAsrModelModule,
            OfflineChatModelModule,
            ReasoningChatModelModule,
            AccurateChatModelModule
        )
        assertEquals(listOf("سریع", "دقیق", "سنگین"), listOf(PersianAsrModelModule, AccurateAsrModelModule, HeavyAsrModelModule).map { it.shortTierFa })
        assertEquals(listOf("سریع", "استدلال", "دقیق"), listOf(OfflineChatModelModule, ReasoningChatModelModule, AccurateChatModelModule).map { it.shortTierFa })

        for (m in all) {
            val uiBundle = "${m.nameFa} ${m.subtitleFa} ${m.descriptionFa} ${m.shortTierFa} ${m.highRamWarningFa}".lowercase()
            for (term in forbidden) {
                assertFalse("UI string for ${m.id} leaked forbidden term '$term': $uiBundle", uiBundle.contains(term))
            }
            assertTrue("Every artifact must have expected SHA-256", m.artifacts.all { !it.expectedSha256.isNullOrBlank() })
        }

        // High-RAM warning must be enabled strictly on Heavy ASR (574MB) and Accurate Chat (2.4GB)
        assertFalse(PersianAsrModelModule.requiresHighRamWarning)
        assertFalse(AccurateAsrModelModule.requiresHighRamWarning)
        assertTrue(HeavyAsrModelModule.requiresHighRamWarning)
        assertFalse(OfflineChatModelModule.requiresHighRamWarning)
        assertFalse(ReasoningChatModelModule.requiresHighRamWarning)
        assertTrue(AccurateChatModelModule.requiresHighRamWarning)
    }

    @Test
    fun thinkingReplyParserHidesThinkBlockAndSupportsStreamingAndGemmaThought() {
        // Completed DeepSeek-R1 output
        val r1 = "<think>\n۴۵ تقسیم بر ۳ می‌شود ۱۵. ۱۵ ضربدر ۷ می‌شود ۱۰۵.\n</think>\nقیمت ۷ سیب ۱۰۵ هزار تومان است."
        val parsed = ThinkingReplyParser.parse(r1, isStreaming = false)
        assertEquals("۴۵ تقسیم بر ۳ می‌شود ۱۵. ۱۵ ضربدر ۷ می‌شود ۱۰۵.", parsed.thinkingText)
        assertEquals("قیمت ۷ سیب ۱۰۵ هزار تومان است.", parsed.finalAnswer)
        assertFalse(parsed.isStillThinking)
        assertEquals("قیمت ۷ سیب ۱۰۵ هزار تومان است.", ThinkingReplyParser.stripThinking(r1))

        // Mid-stream before </think> arrives
        val streaming = "<think>\nبگذار مرحله به مرحله حساب کنم..."
        val pStream = ThinkingReplyParser.parse(streaming, isStreaming = true)
        assertTrue(pStream.isStillThinking)
        assertEquals("", pStream.finalAnswer)
        assertNotNull(pStream.thinkingText)

        // Prompt-injected <think> without opening tag in output
        val closeOnly = "قدم اول: ۱۵ هزار تومان</think>\nپاسخ نهایی: ۱۰۵ هزار تومان"
        val pClose = ThinkingReplyParser.parse(closeOnly, isStreaming = false)
        assertEquals("قدم اول: ۱۵ هزار تومان", pClose.thinkingText)
        assertEquals("پاسخ نهایی: ۱۰۵ هزار تومان", pClose.finalAnswer)

        // Empty text
        val pEmpty = ThinkingReplyParser.parse("", isStreaming = false)
        assertEquals("", pEmpty.finalAnswer)
        assertNull(pEmpty.thinkingText)
    }

    @Test
    fun promptFormatterAdaptsCleanlyToAllThreeChatFamilies() {
        val msgs = listOf(
            ChatMessageEntity(id = 1L, sessionId = 1L, role = "user", content = "سلام"),
            ChatMessageEntity(id = 2L, sessionId = 1L, role = "assistant", content = "<think>فکر مخفی</think>سلام! چطور کمک کنم؟"),
            ChatMessageEntity(id = 3L, sessionId = 1L, role = "user", content = "قیمت ۷ سیب؟")
        )

        val fastPrompt = QwenPromptFormatter.buildPrompt(msgs, family = ChatModelFamily.QWEN35_FAST)
        assertTrue(fastPrompt.contains("<|im_start|>assistant\n<think>\n\n</think>"))
        assertFalse("Old <think> must be stripped from history", fastPrompt.contains("فکر مخفی"))

        val reasonPrompt = QwenPromptFormatter.buildPrompt(msgs, family = ChatModelFamily.DEEPSEEK_R1_REASONING)
        assertTrue(reasonPrompt.contains("<｜User｜>قیمت ۷ سیب؟<｜Assistant｜><think>\n"))
        assertFalse(reasonPrompt.contains("فکر مخفی"))

        val accPrompt = QwenPromptFormatter.buildPrompt(msgs, family = ChatModelFamily.GEMMA4_ACCURATE)
        assertTrue(accPrompt.contains("<|turn>user\nقیمت ۷ سیب؟<turn|>"))
        assertTrue(accPrompt.contains("<|turn>model\n"))
    }

    @Test
    fun activeModelSelectionAndDeletionFallbackAndUndownloadedGuardWork() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val mm = ModelManager(app, ConnectivityObserver(app))

        // Clean state: nothing downloaded
        mm.modules.forEach { mm.deleteModel(it.id) }
        assertFalse(mm.isAnyAsrReady())
        assertFalse(mm.isOfflineChatReady())
        assertNull(mm.resolveEffectiveFileAsrModelId())
        assertNull(mm.offlineChatModelFile())
        assertFalse("Cannot select undownloaded ASR model", mm.selectAsrModel(AccurateAsrModelModule.id))
        assertFalse("Cannot select undownloaded Chat model", mm.selectChatModel(ReasoningChatModelModule.id))

        // Offline download request gives friendly Persian message, never crashes
        mm.startDownload(PersianAsrModelModule.id)
        val st = mm.statuses.value[PersianAsrModelModule.id]
        assertTrue("Offline download must emit friendly Error or Downloading", st is ModelStatus.Error || st is ModelStatus.Downloading)
        if (st is ModelStatus.Error) {
            assertFalse("No raw HTTP/Exception jargon", st.messageFa.contains("Exception"))
        }

        // Delete active model safely resets status to NotDownloaded and falls back to default ID
        mm.deleteModel(PersianAsrModelModule.id)
        assertEquals(ModelStatus.NotDownloaded, mm.statuses.value[PersianAsrModelModule.id])
        assertEquals(PersianAsrModelModule.id, mm.selectedAsrModelId.value)
        assertEquals(OfflineChatModelModule.id, mm.selectedChatModelId.value)
        assertTrue("Device free storage query must be non-negative", mm.queryAvailableFreeBytes() >= 0L)
    }

    @Test
    fun fourGbPhoneUses2048ContextAndLowMemoryModeWhileSixGbUses4096() {
        val fourGb = LlamaEngine.selectMemoryProfile(
            totalRamBytes = 4L * 1024L * 1024L * 1024L,
            availRamBytes = 1400L * 1024L * 1024L,
            systemLowMemory = false
        )
        assertEquals(2048, fourGb.contextTokens)
        assertTrue(fourGb.lowMemoryMode)
        assertTrue(fourGb.isLowRamWarning)
        assertTrue(fourGb.hasEnoughRamToLoad)

        val lowAvail = LlamaEngine.selectMemoryProfile(
            totalRamBytes = 4L * 1024L * 1024L * 1024L,
            availRamBytes = 600L * 1024L * 1024L,
            systemLowMemory = false
        )
        assertFalse("Must refuse loading when free RAM < 850 MB", lowAvail.hasEnoughRamToLoad)

        val sixGb = LlamaEngine.selectMemoryProfile(
            totalRamBytes = 6L * 1024L * 1024L * 1024L,
            availRamBytes = 2800L * 1024L * 1024L,
            systemLowMemory = false
        )
        assertEquals(4096, sixGb.contextTokens)
        assertFalse(sixGb.lowMemoryMode)
        assertFalse(sixGb.isLowRamWarning)
        assertTrue(sixGb.hasEnoughRamToLoad)
    }
}
