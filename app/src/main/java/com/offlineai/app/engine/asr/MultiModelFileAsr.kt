package com.offlineai.app.engine.asr

import android.net.Uri
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.modules.AccurateAsrModelModule
import com.offlineai.app.model.modules.HeavyAsrModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule

/**
 * Unified offline file/subtitle ASR router across all 3 speech tiers:
 * - Fast (default): TinyAsrEngine
 * - Accurate: SherpaOnnxAsrEngine
 * - Heavy: WhisperCppAsrEngine
 *
 * NOTE: Floating overlay & live recording always use [TinyAsrEngine] directly so they stay fast and light.
 * After Heavy/Accurate file jobs complete, the engine is automatically unloaded to preserve RAM on 4-6 GB phones.
 */
class MultiModelFileAsr(
    private val modelManager: ModelManager,
    private val fastEngine: TinyAsrEngine,
    private val accurateEngine: SherpaOnnxAsrEngine,
    private val heavyEngine: WhisperCppAsrEngine
) {
    fun isAnyFileAsrReady(): Boolean = modelManager.isAnyAsrReady()

    fun activeTierLabelFa(): String = modelManager.activeAsrTierLabelFa()

    suspend fun transcribeAudioFile(
        uri: Uri,
        knownDurationSec: Float,
        onProgress: (progress: Float, decodedSec: Float) -> Unit,
        onSegment: (TranscriptSegment) -> Unit
    ): Pair<List<TranscriptSegment>, Float> {
        val targetId = modelManager.resolveEffectiveFileAsrModelId()
            ?: throw IllegalStateException(
                "هیچ بسته «صوت به متن» دانلود نشده است. ابتدا از صفحه «مدل‌ها» یکی از بسته‌های سریع، دقیق یا سنگین را دریافت کنید."
            )

        return when (targetId) {
            HeavyAsrModelModule.id -> {
                try {
                    heavyEngine.transcribeAudioFile(uri, knownDurationSec, onProgress, onSegment)
                } finally {
                    heavyEngine.unload()
                }
            }
            AccurateAsrModelModule.id -> {
                try {
                    accurateEngine.transcribeAudioFile(uri, knownDurationSec, onProgress, onSegment)
                } finally {
                    accurateEngine.unload()
                }
            }
            PersianAsrModelModule.id -> {
                fastEngine.transcribeAudioFile(uri, knownDurationSec, onProgress, onSegment)
            }
            else -> fastEngine.transcribeAudioFile(uri, knownDurationSec, onProgress, onSegment)
        }
    }

    suspend fun unloadNonFastEngines() {
        accurateEngine.unload()
        heavyEngine.unload()
    }
}
