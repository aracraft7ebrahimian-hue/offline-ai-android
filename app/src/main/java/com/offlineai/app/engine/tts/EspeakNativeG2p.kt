package com.offlineai.app.engine.tts

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Thread-safe JNI wrapper around minimal compiled espeak-ng (fa + en-US).
 * Extracts ~1.2 MB of phoneme tables from app assets once into filesDir/espeak-ng-data.
 * Zero network calls, zero model weights inside the APK.
 */
class EspeakNativeG2p(private val context: Context) {

    @Volatile
    private var initialized = false

    private val initLock = Any()

    companion object {
        private const val ASSET_DIR = "espeak-ng-data"
        private const val DATA_STAMP_VERSION = "1.52.0-fa-en-v1"
        private const val STAMP_FILE = ".shardy_stamp"

        private val libraryLoaded: Boolean by lazy {
            runCatching {
                System.loadLibrary("shardy_espeak_jni")
                true
            }.getOrDefault(false)
        }
    }

    fun isLibraryAvailable(): Boolean = libraryLoaded

    fun ensureInitialized(): Boolean {
        if (initialized) return true
        synchronized(initLock) {
            if (initialized) return true
            if (!libraryLoaded) return false
            val dataDir = extractAssetsIfNeeded() ?: return false
            val ok = runCatching { nativeInit(dataDir.absolutePath) }.getOrDefault(false)
            initialized = ok
            return ok
        }
    }

    /**
     * Converts a language-tagged text span into IPA phonemes without inline switch tags.
     * @param voiceName "fa" for Persian, "en-us" for English words inside Persian text.
     */
    fun textToIpa(text: String, voiceName: String = "fa"): String {
        if (text.isBlank()) return ""
        if (!ensureInitialized()) return ""
        return runCatching {
            nativeTextToIpa(text, voiceName)
        }.getOrDefault("").trim()
    }

    fun release() {
        synchronized(initLock) {
            if (initialized && libraryLoaded) {
                runCatching { nativeTerminate() }
            }
            initialized = false
        }
    }

    private fun extractAssetsIfNeeded(): File? {
        return runCatching {
            val outDir = File(context.filesDir, ASSET_DIR)
            val stampFile = File(outDir, STAMP_FILE)
            val keyFile = File(outDir, "fa_dict")
            if (stampFile.exists() && keyFile.exists() && stampFile.readText().trim() == DATA_STAMP_VERSION) {
                return@runCatching outDir
            }
            if (outDir.exists()) outDir.deleteRecursively()
            outDir.mkdirs()
            copyAssetDir(ASSET_DIR, outDir)
            stampFile.writeText(DATA_STAMP_VERSION)
            outDir
        }.getOrNull()
    }

    private fun copyAssetDir(assetPath: String, destDir: File) {
        val entries = context.assets.list(assetPath) ?: return
        if (entries.isEmpty()) {
            // Leaf file
            destDir.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                FileOutputStream(destDir).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
            return
        }
        destDir.mkdirs()
        for (name in entries) {
            val childAsset = "$assetPath/$name"
            val childDest = File(destDir, name)
            val subEntries = context.assets.list(childAsset)
            if (subEntries.isNullOrEmpty()) {
                context.assets.open(childAsset).use { input ->
                    FileOutputStream(childDest).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
            } else {
                copyAssetDir(childAsset, childDest)
            }
        }
    }

    private external fun nativeInit(dataPath: String): Boolean
    private external fun nativeTextToIpa(text: String, voiceName: String): String
    private external fun nativeTerminate()
}
