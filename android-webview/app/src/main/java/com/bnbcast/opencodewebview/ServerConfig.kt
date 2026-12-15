package com.bnbcast.opencodewebview

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local-only storage for the self-hosted server address.
 *
 * The server password is encrypted at rest with an AndroidKeyStore AES-GCM
 * key (non-exportable, created on first save). Nothing leaves the device
 * except to the configured server.
 */
object ServerConfig {
    private const val PREFS = "server_config"
    private const val KEY_URL = "server_url"
    private const val KEY_PASSWORD = "server_password"
    private const val KEY_ALIAS = "opencode-webview-prefs-key"
    private const val ENC_PREFIX = "enc:v1:"
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun serverUrl(context: Context): String = prefs(context).getString(KEY_URL, "") ?: ""

    fun serverPassword(context: Context): String {
        val raw = prefs(context).getString(KEY_PASSWORD, "") ?: ""
        if (raw.isEmpty()) return ""
        if (!raw.startsWith(ENC_PREFIX)) return raw // legacy plaintext from an older build
        return try {
            decrypt(raw.removePrefix(ENC_PREFIX))
        } catch (e: Exception) {
            "" // tampered/unreadable blob: treat as not configured rather than crash
        }
    }

    fun save(context: Context, url: String, password: String) {
        val trimmed = password.trim()
        prefs(context).edit()
            .putString(KEY_URL, url.trim())
            .putString(KEY_PASSWORD, if (trimmed.isEmpty()) "" else ENC_PREFIX + encrypt(trimmed))
            .apply()
    }

    fun isConfigured(context: Context): Boolean = serverUrl(context).isNotBlank()

    /** HTTP Basic credential the OpenCode server expects: user `opencode`, password = server password. */
    fun basicAuthHeader(context: Context): String? {
        val password = serverPassword(context)
        if (password.isEmpty()) return null
        val token = Base64.encodeToString("opencode:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "Basic $token"
    }

    /** base64url credential for the web boot script's `auth_token` query parameter. */
    fun authToken(context: Context): String? {
        val password = serverPassword(context)
        if (password.isEmpty()) return null
        return Base64.encodeToString(
            "opencode:$password".toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val combined = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(TAG_BITS, combined.copyOfRange(0, IV_SIZE)),
        )
        return String(cipher.doFinal(combined.copyOfRange(IV_SIZE, combined.size)), Charsets.UTF_8)
    }
}
