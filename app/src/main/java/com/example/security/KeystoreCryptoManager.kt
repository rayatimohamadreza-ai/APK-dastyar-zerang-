package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Protects user API keys on-device using Android Keystore AES-256-GCM.
 * Keys never leave the device in plaintext and are never logged.
 */
class KeystoreCryptoManager {

  private val keyStore: KeyStore by lazy {
    KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
  }

  private fun getOrCreateSecretKey(): SecretKey {
    val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
    if (existing != null) return existing.secretKey

    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  fun encrypt(plainText: String): String {
    if (plainText.isBlank()) return ""
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
    val iv = cipher.iv
    val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(iv.size + cipherBytes.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  fun decrypt(encryptedBase64: String): String {
    if (encryptedBase64.isBlank()) return ""
    val combined = Base64.decode(encryptedBase64, Base64.NO_WRAP)
    if (combined.size <= GCM_IV_LENGTH) return ""
    val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
    val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
    val cipher = Cipher.getInstance(TRANSFORMATION)
    val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
    val plainBytes = cipher.doFinal(cipherBytes)
    return String(plainBytes, Charsets.UTF_8)
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "zirak_api_key_master_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    fun maskKey(plainKey: String): String {
      val trimmed = plainKey.trim()
      if (trimmed.length <= 8) return "••••"
      return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
    }
  }
}
