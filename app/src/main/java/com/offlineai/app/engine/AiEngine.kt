package com.offlineai.app.engine

/**
 * Common lifecycle contract for all on-device AI engines (ASR today; Chat LLM and TTS in future versions).
 */
interface AiEngine {
    val engineId: String
    val isLoaded: Boolean
    suspend fun ensureLoaded()
    suspend fun unload()
}
