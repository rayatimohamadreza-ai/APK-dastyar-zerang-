package com.example.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupMessage(
  val role: String,
  val content: String,
  val modelUsed: String = "",
  val isError: Boolean = false,
  val timestamp: Long,
)

@Serializable
data class BackupConversation(
  val title: String,
  val modelId: String,
  val createdAt: Long,
  val updatedAt: Long,
  val messages: List<BackupMessage>,
)

@Serializable
data class BackupMemoryFact(
  val content: String,
  val category: String,
  val isEnabled: Boolean,
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class ZirakBackupPayload(
  val schemaVersion: Int = 1,
  val exportedAtMillis: Long,
  val appVersion: String,
  val conversations: List<BackupConversation>,
  val memoryFacts: List<BackupMemoryFact>,
)

@Serializable
data class ZirakEncryptedEnvelope(
  val format: String = FORMAT_V1,
  val kdf: String = KDF_NAME,
  val iterations: Int = PBKDF2_ITERATIONS,
  val saltBase64: String,
  val ivBase64: String,
  val cipherTextBase64: String,
) {
  companion object {
    const val FORMAT_V1 = "ZIRAK_BAK_V1"
    const val KDF_NAME = "PBKDF2WithHmacSHA256"
    const val PBKDF2_ITERATIONS = 120_000
  }
}

data class BackupRestoreSummary(
  val conversationsRestored: Int,
  val messagesRestored: Int,
  val memoryFactsRestored: Int,
  val replacedExisting: Boolean,
)

/**
 * Portable password-encrypted backup manager using PBKDF2WithHmacSHA256 + AES/GCM/NoPadding.
 * Does NOT include device-bound Keystore API keys so backups restore safely across devices.
 */
object EncryptedBackupManager {
  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val KEY_BITS = 256
  private const val TAG_BITS = 128
  private const val MIN_PASSPHRASE_LENGTH = 6

  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val secureRandom = SecureRandom()

  fun validatePassphrase(passphrase: String): String? {
    val trimmed = passphrase.trim()
    return when {
      trimmed.length < MIN_PASSPHRASE_LENGTH ->
        "رمز پشتیبان باید حداقل ۶ کاراکتر باشد."
      else -> null
    }
  }

  fun encryptPayload(payload: ZirakBackupPayload, passphrase: String): Result<ByteArray> {
    val validationError = validatePassphrase(passphrase)
    if (validationError != null) {
      return Result.failure(IllegalArgumentException(validationError))
    }

    return runCatching {
      val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
      val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
      val secretKey = deriveAesKey(passphrase.trim(), salt, ZirakEncryptedEnvelope.PBKDF2_ITERATIONS)

      val plainBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
      val cipherBytes = cipher.doFinal(plainBytes)

      val envelope =
        ZirakEncryptedEnvelope(
          saltBase64 = encodeBase64(salt),
          ivBase64 = encodeBase64(iv),
          cipherTextBase64 = encodeBase64(cipherBytes),
        )
      json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
    }
  }

  fun decryptPayload(encryptedBytes: ByteArray, passphrase: String): Result<ZirakBackupPayload> {
    if (passphrase.trim().isEmpty()) {
      return Result.failure(IllegalArgumentException("لطفاً رمز عبور فایل پشتیبان را وارد کنید."))
    }
    if (encryptedBytes.isEmpty()) {
      return Result.failure(IllegalArgumentException("فایل پشتیبان خالی یا نامعتبر است."))
    }

    return try {
      val envelopeText = encryptedBytes.toString(Charsets.UTF_8)
      val envelope = json.decodeFromString<ZirakEncryptedEnvelope>(envelopeText)
      if (envelope.format != ZirakEncryptedEnvelope.FORMAT_V1) {
        return Result.failure(
          IllegalArgumentException("فرمت فایل پشتیبان پشتیبانی نمی‌شود.")
        )
      }
      if (envelope.iterations !in 10_000..1_000_000) {
        return Result.failure(IllegalArgumentException("پارامترهای رمزنگاری فایل نامعتبر است."))
      }

      val salt = decodeBase64(envelope.saltBase64)
      val iv = decodeBase64(envelope.ivBase64)
      val cipherBytes = decodeBase64(envelope.cipherTextBase64)
      if (salt.size != SALT_BYTES || iv.size != IV_BYTES || cipherBytes.isEmpty()) {
        return Result.failure(IllegalArgumentException("ساختار فایل پشتیبان آسیب دیده است."))
      }

      val secretKey = deriveAesKey(passphrase.trim(), salt, envelope.iterations)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
      val plainBytes = cipher.doFinal(cipherBytes)

      val payload = json.decodeFromString<ZirakBackupPayload>(plainBytes.toString(Charsets.UTF_8))
      Result.success(payload)
    } catch (_: AEADBadTagException) {
      Result.failure(
        IllegalArgumentException("رمز عبور اشتباه است یا فایل پشتیبان تغییر کرده است.")
      )
    } catch (e: Exception) {
      Result.failure(
        IllegalArgumentException("بازگشایی فایل پشتیبان ناموفق بود: فایل معتبر .zirakbak نیست.")
      )
    }
  }

  private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
    val factory = SecretKeyFactory.getInstance(ZirakEncryptedEnvelope.KDF_NAME)
    val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
    return try {
      val derived = factory.generateSecret(spec).encoded
      SecretKeySpec(derived, "AES")
    } finally {
      spec.clearPassword()
    }
  }

  private fun encodeBase64(bytes: ByteArray): String =
    try {
      Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Throwable) {
      pureKotlinBase64Encode(bytes)
    }

  private fun decodeBase64(encoded: String): ByteArray =
    try {
      Base64.decode(encoded, Base64.NO_WRAP)
    } catch (_: Throwable) {
      pureKotlinBase64Decode(encoded)
    }

  private const val BASE64_ALPHABET =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

  private fun pureKotlinBase64Encode(input: ByteArray): String {
    if (input.isEmpty()) return ""
    val out = StringBuilder(((input.size + 2) / 3) * 4)
    var i = 0
    while (i < input.size) {
      val b0 = input[i].toInt() and 0xFF
      val hasB1 = i + 1 < input.size
      val hasB2 = i + 2 < input.size
      val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
      val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      out.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
      out.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
      out.append(if (hasB1) BASE64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
      out.append(if (hasB2) BASE64_ALPHABET[triple and 0x3F] else '=')
      i += 3
    }
    return out.toString()
  }

  private fun pureKotlinBase64Decode(input: String): ByteArray {
    val clean = input.trim()
    if (clean.isEmpty()) return ByteArray(0)
    require(clean.length % 4 == 0) { "Invalid Base64 length" }
    val padding =
      when {
        clean.endsWith("==") -> 2
        clean.endsWith("=") -> 1
        else -> 0
      }
    val outSize = (clean.length / 4) * 3 - padding
    val out = ByteArray(outSize)
    var outIdx = 0
    var i = 0
    while (i < clean.length) {
      val c0 = decodeBase64Char(clean[i])
      val c1 = decodeBase64Char(clean[i + 1])
      val c2 = if (clean[i + 2] == '=') 0 else decodeBase64Char(clean[i + 2])
      val c3 = if (clean[i + 3] == '=') 0 else decodeBase64Char(clean[i + 3])
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      if (outIdx < outSize) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (outIdx < outSize) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (outIdx < outSize) out[outIdx++] = (triple and 0xFF).toByte()
      i += 4
    }
    return out
  }

  private fun decodeBase64Char(ch: Char): Int =
    when (ch) {
      in 'A'..'Z' -> ch - 'A'
      in 'a'..'z' -> ch - 'a' + 26
      in '0'..'9' -> ch - '0' + 52
      '+' -> 62
      '/' -> 63
      else -> throw IllegalArgumentException("Invalid Base64 char: $ch")
    }
}
