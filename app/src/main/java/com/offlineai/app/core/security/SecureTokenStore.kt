package com.offlineai.app.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.offlineai.app.core.config.AppConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface TokenCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String?
}

interface KeyValueStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher for storing the user's Shardy online token.
 * The secret key never leaves Android Keystore, and encrypted prefs are excluded from cloud backup.
 */
class AndroidKeystoreTokenCipher(
    private val keyAlias: String = "shardy_online_token_aes_v1"
) : TokenCipher {

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(keyAlias, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    override fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    override fun decrypt(cipherText: String): String? {
        return runCatching {
            val combined = Base64.decode(cipherText, Base64.NO_WRAP)
            if (combined.size < 14) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val payload = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        }.getOrNull()
    }
}

private class SharedPrefsKeyValueStorage(context: Context) : KeyValueStorage {
    private val prefs = context.getSharedPreferences("shardy_secure_vault", Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

/**
 * Secure storage for the user's Shardy Online token.
 * Token is encrypted at rest, never logged, never stored in Room history, and genuinely erased on clear().
 */
class SecureTokenStore(
    private val storage: KeyValueStorage,
    private val cipher: TokenCipher
) {
    constructor(context: Context) : this(
        SharedPrefsKeyValueStorage(context.applicationContext),
        AndroidKeystoreTokenCipher()
    )

    companion object {
        private const val KEY_TOKEN_ENC = "enc_shardy_token"
        private const val KEY_ENDPOINT_ENC = "enc_shardy_endpoint"
        private const val KEY_ONLINE_STT_API_KEY_ENC = "enc_shardy_online_stt_key"
    }

    private val _hasToken = MutableStateFlow(readTokenInternal() != null)
    val hasTokenFlow: StateFlow<Boolean> = _hasToken.asStateFlow()

    private val _hasOnlineSttKey = MutableStateFlow(readOnlineSttKeyInternal() != null)
    val hasOnlineSttKeyFlow: StateFlow<Boolean> = _hasOnlineSttKey.asStateFlow()

    fun hasToken(): Boolean = readTokenInternal() != null

    fun saveToken(token: String, endpointUrl: String = AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL) {
        val trimmed = token.trim()
        require(trimmed.isNotEmpty()) { "توکن نمی‌تواند خالی باشد." }
        storage.putString(KEY_TOKEN_ENC, cipher.encrypt(trimmed))
        val cleanUrl = endpointUrl.trim().trimEnd('/').ifEmpty { AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL }
        storage.putString(KEY_ENDPOINT_ENC, cipher.encrypt(cleanUrl))
        _hasToken.value = true
    }

    /** Returns ONLY the user-supplied personal token (null if none saved). Never returns built-in key. */
    fun getToken(): String? = readTokenInternal()

    /**
     * Returns the active credential for Shardy Online requests:
     * 1) User's own encrypted personal token if configured (strict priority)
     * 2) Obfuscated built-in fallback credential resolved transiently in memory
     */
    fun getEffectiveOnlineToken(): String {
        val userToken = readTokenInternal()
        if (!userToken.isNullOrBlank()) return userToken
        return BuiltInOnlineVault.resolveRuntimeKey()
    }

    fun isUsingPersonalToken(): Boolean = readTokenInternal() != null

    fun getEndpointUrl(): String {
        if (readTokenInternal() == null) return AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL
        val enc = storage.getString(KEY_ENDPOINT_ENC) ?: return AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL
        return cipher.decrypt(enc)?.takeIf { it.startsWith("https://") }
            ?: AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL
    }

    fun clearToken() {
        storage.remove(KEY_TOKEN_ENC)
        storage.remove(KEY_ENDPOINT_ENC)
        _hasToken.value = false
    }

    // --- Personal Online Speech-to-Text API Key (Gemini / OpenAI-Compatible) ---

    fun hasOnlineSttKey(): Boolean = readOnlineSttKeyInternal() != null

    fun saveOnlineSttKey(apiKey: String) {
        val trimmed = apiKey.trim()
        require(trimmed.isNotEmpty()) { "کلید API نمی‌تواند خالی باشد." }
        storage.putString(KEY_ONLINE_STT_API_KEY_ENC, cipher.encrypt(trimmed))
        _hasOnlineSttKey.value = true
    }

    fun getOnlineSttKey(): String? = readOnlineSttKeyInternal()

    fun clearOnlineSttKey() {
        storage.remove(KEY_ONLINE_STT_API_KEY_ENC)
        _hasOnlineSttKey.value = false
    }

    private fun readTokenInternal(): String? {
        val enc = storage.getString(KEY_TOKEN_ENC) ?: return null
        return cipher.decrypt(enc)?.takeIf { it.isNotBlank() }
    }

    private fun readOnlineSttKeyInternal(): String? {
        val enc = storage.getString(KEY_ONLINE_STT_API_KEY_ENC) ?: return null
        return cipher.decrypt(enc)?.takeIf { it.isNotBlank() }
    }
}
