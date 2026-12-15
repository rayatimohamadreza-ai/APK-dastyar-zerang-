package com.example.files

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.example.BuildConfig
import com.example.data.local.ChatMessageEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PersistedAttachment(
  val localUriString: String,
  val localFilePath: String,
  val mimeType: String,
  val displayName: String,
  val sizeBytes: Long,
)

class ImageStorageManager(private val context: Context) {

  private val imagesDir: File
    get() = File(context.filesDir, "generated_images").apply { if (!exists()) mkdirs() }

  private val attachmentsDir: File
    get() = File(context.filesDir, "chat_attachments").apply { if (!exists()) mkdirs() }

  suspend fun saveGeneratedBytes(bytes: ByteArray): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val decoded =
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("فایل تصویر دریافت‌شده معتبر نیست.")
        val fileName = "zirak_img_${System.currentTimeMillis()}.png"
        val targetFile = File(imagesDir, fileName)
        FileOutputStream(targetFile).use { out ->
          val ok = decoded.compress(Bitmap.CompressFormat.PNG, 96, out)
          decoded.recycle()
          if (!ok) throw IllegalStateException("ذخیره تصویر روی حافظه داخلی ناموفق بود.")
        }
        targetFile.absolutePath
      }
    }

  suspend fun deletePrivateImage(localFilePath: String) =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = File(localFilePath)
        if (file.exists()) file.delete()
      }
    }

  /**
   * Copies any picked Photo Picker or SAF file (image, PDF, text/code document)
   * into app-private filesDir/chat_attachments/ so history & sharing persist across restarts.
   */
  suspend fun importAttachmentFromUri(
    uri: Uri,
    preferredMimeType: String? = null,
  ): Result<PersistedAttachment> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        var resolvedName = ""
        var reportedSize = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx >= 0) resolvedName = cursor.getString(nameIdx).orEmpty()
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
          }
        }

        if (reportedSize > MAX_ATTACHMENT_BYTES) {
          throw IllegalStateException("حجم فایل انتخاب‌شده بیش از سقف مجاز (۱۸ مگابایت) است.")
        }

        val detectedMime =
          resolver.getType(uri)?.takeIf { it.isNotBlank() }
            ?: preferredMimeType?.takeIf { it.isNotBlank() }
            ?: guessMimeFromName(resolvedName)

        val safeName = sanitizeFileName(resolvedName, detectedMime)
        val targetFile = File(attachmentsDir, "att_${System.currentTimeMillis()}_$safeName")

        val buffer = ByteArray(16 * 1024)
        var totalRead = 0L

        try {
          resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { fos ->
              while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                totalRead += read
                if (totalRead > MAX_ATTACHMENT_BYTES) {
                  throw IllegalStateException("حجم فایل انتخاب‌شده بیش از سقف مجاز (۱۸ مگابایت) است.")
                }
                fos.write(buffer, 0, read)
              }
            }
          } ?: throw IllegalStateException("خواندن فایل انتخاب‌شده ممکن نیست.")

          if (totalRead <= 0L) {
            throw IllegalStateException("فایل انتخاب‌شده خالی است.")
          }
        } catch (e: Exception) {
          targetFile.delete()
          throw e
        }

        PersistedAttachment(
          localUriString = Uri.fromFile(targetFile).toString(),
          localFilePath = targetFile.absolutePath,
          mimeType = detectedMime,
          displayName = resolvedName.ifBlank { safeName },
          sizeBytes = targetFile.length(),
        )
      }
    }

  suspend fun readAttachmentBytes(uriString: String, maxBytes: Int = MAX_ATTACHMENT_BYTES): ByteArray? =
    withContext(Dispatchers.IO) {
      try {
        val uri = uriString.toUri()
        val raw =
          if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            if (!f.exists() || f.length() > maxBytes) return@withContext null
            f.readBytes()
          } else {
            context.contentResolver.openInputStream(uri)?.use { input ->
              val bytes = input.readBytes()
              if (bytes.size > maxBytes) return@withContext null
              bytes
            }
          }
        raw
      } catch (_: Exception) {
        null
      }
    }

  suspend fun readTextAttachmentSnippet(
    uriString: String,
    mimeType: String?,
    displayName: String?,
  ): String? =
    withContext(Dispatchers.IO) {
      if (!isTextDocumentAttachment(mimeType, displayName)) return@withContext null
      val bytes = readAttachmentBytes(uriString, maxBytes = MAX_TEXT_EXTRACT_BYTES) ?: return@withContext null
      val text = bytes.toString(Charsets.UTF_8).trim()
      if (text.isEmpty()) return@withContext null
      if (text.length > MAX_TEXT_PROMPT_CHARS) {
        text.take(MAX_TEXT_PROMPT_CHARS) + "\n... [ادامه سند به‌دلیل محدودیت طول خلاصه شد]"
      } else {
        text
      }
    }

  /**
   * Saves a generated PNG to the public Pictures/Zirak gallery on Android 10+ (API 29+)
   * using Scoped Storage MediaStore with ZERO storage permissions.
   */
  suspend fun saveToPublicGallery(localFilePath: String): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val source = File(localFilePath)
        if (!source.exists()) throw IllegalStateException("فایل تصویر در حافظه یافت نشد.")

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
          throw UnsupportedOperationException("LEGACY_API_USE_SAF")
        }

        val displayName = "Zirak_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val values =
          ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Zirak")
            put(MediaStore.Images.Media.IS_PENDING, 1)
          }

        val uri =
          resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("دسترسی به گالری توسط سیستم انجام نشد.")

        try {
          resolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { input -> input.copyTo(out) }
          } ?: throw IllegalStateException("خطا در نوشتن فایل در گالری.")

          values.clear()
          values.put(MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
          "تصویر با نام $displayName در پوشه Pictures/Zirak گالری ذخیره شد."
        } catch (e: Exception) {
          resolver.delete(uri, null, null)
          throw e
        }
      }
    }

  suspend fun copyImageToDocumentUri(localFilePath: String, destinationUri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val source = File(localFilePath)
        if (!source.exists()) throw IllegalStateException("فایل تصویر یافت نشد.")
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
          source.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("نوشتن در مسیر انتخاب‌شده ممکن نیست.")
        "تصویر در مسیر انتخاب‌شده ذخیره شد."
      }
    }

  fun shareImage(localFilePath: String, promptCaption: String): Result<Unit> = runCatching {
    val file = File(localFilePath)
    if (!file.exists()) throw IllegalStateException("فایل تصویر برای اشتراک‌گذاری یافت نشد.")
    val authority = "${BuildConfig.APPLICATION_ID}.fileprovider"
    val contentUri = FileProvider.getUriForFile(context, authority, file)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, contentUri)
        if (promptCaption.isNotBlank()) {
          putExtra(Intent.EXTRA_TEXT, "ساخته‌شده با دستیار زرنگ:\n$promptCaption")
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val chooser =
      Intent.createChooser(shareIntent, "اشتراک‌گذاری تصویر").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  fun openAttachmentExternally(uriString: String, mimeType: String?): Result<Unit> = runCatching {
    val targetUri = resolveShareableUri(uriString)
      ?: throw IllegalStateException("فایل پیوست برای باز کردن در دسترس نیست.")
    val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "*/*"
    val viewIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(targetUri, resolvedMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val chooser =
      Intent.createChooser(viewIntent, "باز کردن فایل").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  fun shareAttachmentAndText(
    uriString: String?,
    mimeType: String?,
    text: String,
    chooserTitle: String = "اشتراک‌گذاری پیام",
  ): Result<Unit> = runCatching {
    val streamUri = uriString?.let { resolveShareableUri(it) }
    val shareIntent =
      if (streamUri != null) {
        Intent(Intent.ACTION_SEND).apply {
          type = mimeType?.takeIf { it.isNotBlank() } ?: "*/*"
          putExtra(Intent.EXTRA_STREAM, streamUri)
          if (text.isNotBlank()) {
            putExtra(Intent.EXTRA_TEXT, text)
          }
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      } else {
        if (text.isBlank()) throw IllegalStateException("محتوایی برای اشتراک‌گذاری وجود ندارد.")
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, text)
        }
      }

    val chooser =
      Intent.createChooser(shareIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  fun shareFullConversationTranscript(
    title: String,
    modelLabel: String,
    messages: List<ChatMessageEntity>,
  ): Result<Unit> = runCatching {
    if (messages.isEmpty()) {
      throw IllegalStateException("هنوز پیامی در این گفت‌وگو ثبت نشده است.")
    }
    val timeFormatter = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    val builder = StringBuilder()
    builder.appendLine("گفت‌وگو با دستیار زرنگ")
    builder.appendLine("عنوان: ${title.ifBlank { "گفت‌وگو" }}")
    if (modelLabel.isNotBlank()) {
      builder.appendLine("مدل: $modelLabel")
    }
    builder.appendLine("────────────────────────")
    messages.forEach { msg ->
      val speaker = if (msg.role == "USER") "کاربر" else "دستیار زرنگ"
      val formattedTime = timeFormatter.format(Date(msg.timestamp))
      builder.appendLine("[$speaker • $formattedTime]")
      if (!msg.attachmentDisplayName.isNullOrBlank()) {
        builder.appendLine("📎 پیوست: ${msg.attachmentDisplayName}")
      } else if (!msg.imageUri.isNullOrBlank()) {
        builder.appendLine("🖼️ پیوست تصویر")
      }
      if (msg.content.isNotBlank()) {
        builder.appendLine(msg.content.trim())
      }
      builder.appendLine()
    }

    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "گفت‌وگوی دستیار زرنگ" })
        putExtra(Intent.EXTRA_TEXT, builder.toString().trim())
      }
    val chooser =
      Intent.createChooser(shareIntent, "اشتراک‌گذاری کامل گفت‌وگو").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  private fun resolveShareableUri(uriString: String): Uri? {
    val parsed = uriString.toUri()
    val authority = "${BuildConfig.APPLICATION_ID}.fileprovider"
    return when {
      parsed.scheme == "file" && parsed.path != null -> {
        val file = File(parsed.path!!)
        if (!file.exists()) return null
        FileProvider.getUriForFile(context, authority, file)
      }
      parsed.scheme == null -> {
        val file = File(uriString)
        if (!file.exists()) return null
        FileProvider.getUriForFile(context, authority, file)
      }
      else -> parsed
    }
  }

  companion object {
    const val MAX_ATTACHMENT_BYTES = 18 * 1024 * 1024
    const val MAX_TEXT_EXTRACT_BYTES = 256 * 1024
    const val MAX_TEXT_PROMPT_CHARS = 12_000

    fun isImageAttachment(mimeType: String?, displayName: String?): Boolean {
      val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
      val ext = displayName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
      return mime.startsWith("image/") ||
        (mime.isBlank() && ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic"))
    }

    fun isPdfAttachment(mimeType: String?, displayName: String?): Boolean {
      val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
      val ext = displayName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
      return mime == "application/pdf" || ext == "pdf"
    }

    fun isTextDocumentAttachment(mimeType: String?, displayName: String?): Boolean {
      val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
      val ext = displayName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
      return mime.startsWith("text/") ||
        mime == "application/json" ||
        mime == "application/xml" ||
        mime == "application/javascript" ||
        ext in setOf("txt", "md", "csv", "json", "xml", "kt", "kts", "java", "py", "js", "ts", "html", "css", "yaml", "yml", "log")
    }

    fun guessMimeFromName(name: String): String {
      val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
      if (ext.isBlank()) return "application/octet-stream"
      return when (ext) {
        "md" -> "text/markdown"
        "kt", "kts", "py", "ts", "yaml", "yml", "log" -> "text/plain"
        "json" -> "application/json"
        "pdf" -> "application/pdf"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
      }
    }

    fun sanitizeFileName(rawName: String, mimeType: String): String {
      val trimmed = rawName.trim()
      val cleaned =
        trimmed.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_').take(48)
      if (cleaned.isNotBlank() && '.' in cleaned) return cleaned
      val ext =
        when {
          mimeType == "application/pdf" -> "pdf"
          mimeType.startsWith("image/png") -> "png"
          mimeType.startsWith("image/webp") -> "webp"
          mimeType.startsWith("image/") -> "jpg"
          mimeType == "application/json" -> "json"
          mimeType.startsWith("text/") -> "txt"
          else -> "bin"
        }
      return (cleaned.ifBlank { "attachment" }) + ".$ext"
    }
  }
}
