package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecordedVoiceClip(
  val filePath: String,
  val durationMs: Long,
  val byteSize: Long,
)

data class AudioRecordUiState(
  val isRecording: Boolean = false,
  val amplitude: Float = 0f,
  val elapsedSeconds: Int = 0,
  val errorMessage: String? = null,
)

object WavAudioUtils {
  const val SAMPLE_RATE_HZ = 16_000
  const val CHANNELS: Short = 1
  const val BITS_PER_SAMPLE: Short = 16

  fun computeNormalizedRmsFromPcm16Le(pcmBytes: ByteArray, byteCount: Int): Float {
    val sampleCount = byteCount / 2
    if (sampleCount <= 0) return 0f
    var sumSquares = 0.0
    var i = 0
    while (i + 1 < byteCount) {
      val low = pcmBytes[i].toInt() and 0xFF
      val high = pcmBytes[i + 1].toInt()
      val sample = (high shl 8) or low
      val d = sample.toDouble()
      sumSquares += d * d
      i += 2
    }
    val rms = sqrt(sumSquares / sampleCount.toDouble())
    return (rms / 8500.0).toFloat().coerceIn(0f, 1f)
  }

  fun createWavHeader(
    pcmDataSize: Int,
    sampleRate: Int = SAMPLE_RATE_HZ,
    channels: Short = CHANNELS,
    bitsPerSample: Short = BITS_PER_SAMPLE,
  ): ByteArray {
    val safeDataSize = pcmDataSize.coerceAtLeast(0)
    val totalDataLen = safeDataSize + 36
    val byteRate = sampleRate * channels * (bitsPerSample / 8)
    val blockAlign = (channels * (bitsPerSample / 8)).toShort()

    val header = ByteArray(44)
    header[0] = 'R'.code.toByte()
    header[1] = 'I'.code.toByte()
    header[2] = 'F'.code.toByte()
    header[3] = 'F'.code.toByte()
    writeIntLittleEndian(header, 4, totalDataLen)
    header[8] = 'W'.code.toByte()
    header[9] = 'A'.code.toByte()
    header[10] = 'V'.code.toByte()
    header[11] = 'E'.code.toByte()

    header[12] = 'f'.code.toByte()
    header[13] = 'm'.code.toByte()
    header[14] = 't'.code.toByte()
    header[15] = ' '.code.toByte()
    writeIntLittleEndian(header, 16, 16)
    writeShortLittleEndian(header, 20, 1)
    writeShortLittleEndian(header, 22, channels)
    writeIntLittleEndian(header, 24, sampleRate)
    writeIntLittleEndian(header, 28, byteRate)
    writeShortLittleEndian(header, 32, blockAlign)
    writeShortLittleEndian(header, 34, bitsPerSample)

    header[36] = 'd'.code.toByte()
    header[37] = 'a'.code.toByte()
    header[38] = 't'.code.toByte()
    header[39] = 'a'.code.toByte()
    writeIntLittleEndian(header, 40, safeDataSize)
    return header
  }

  private fun writeIntLittleEndian(target: ByteArray, offset: Int, value: Int) {
    target[offset] = (value and 0xFF).toByte()
    target[offset + 1] = ((value shr 8) and 0xFF).toByte()
    target[offset + 2] = ((value shr 16) and 0xFF).toByte()
    target[offset + 3] = ((value shr 24) and 0xFF).toByte()
  }

  private fun writeShortLittleEndian(target: ByteArray, offset: Int, value: Short) {
    val intVal = value.toInt()
    target[offset] = (intVal and 0xFF).toByte()
    target[offset + 1] = ((intVal shr 8) and 0xFF).toByte()
  }
}

/**
 * Raw microphone recorder built on Android's AudioRecord API.
 * Records 16kHz mono 16-bit PCM into a RIFF/WAV file with live RMS amplitude telemetry.
 */
class AudioRecordVoiceManager(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _state = MutableStateFlow(AudioRecordUiState())
  val state: StateFlow<AudioRecordUiState> = _state.asStateFlow()

  private val recordingActive = AtomicBoolean(false)
  private var audioRecord: AudioRecord? = null
  private var recordingJob: Job? = null
  private var currentOutputFile: File? = null
  private var recordingStartedAtMs: Long = 0L
  private var totalPcmBytesWritten: Int = 0

  fun hasRecordAudioPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  fun startRecording(onMaxDurationReached: (() -> Unit)? = null): Boolean {
    if (!hasRecordAudioPermission()) {
      _state.value =
        AudioRecordUiState(errorMessage = "برای ضبط صدا، مجوز میکروفون را تایید کنید.")
      return false
    }
    if (recordingActive.get()) return true

    LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, true)

    val minBuffer =
      AudioRecord.getMinBufferSize(
        WavAudioUtils.SAMPLE_RATE_HZ,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    if (minBuffer <= 0) {
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
      _state.value =
        AudioRecordUiState(errorMessage = "سخت‌افزار ضبط صدای این دستگاه در دسترس نیست.")
      return false
    }

    val bufferSize = maxOf(minBuffer * 2, 4096)
    val recorder =
      try {
        AudioRecord(
          MediaRecorder.AudioSource.MIC,
          WavAudioUtils.SAMPLE_RATE_HZ,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          bufferSize,
        )
      } catch (_: SecurityException) {
        LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
        _state.value = AudioRecordUiState(errorMessage = "دسترسی میکروفون رد شده است.")
        return false
      } catch (_: IllegalArgumentException) {
        LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
        _state.value = AudioRecordUiState(errorMessage = "راه‌اندازی AudioRecord ناموفق بود.")
        return false
      }

    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
      recorder.release()
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
      _state.value =
        AudioRecordUiState(
          errorMessage = "میکروفون آماده نشد؛ ممکن است برنامه دیگری در حال استفاده از آن باشد."
        )
      return false
    }

    val dir = File(context.cacheDir, "voice_recordings").apply { mkdirs() }
    val outputFile = File(dir, "zirak_voice_${System.currentTimeMillis()}.wav")

    try {
      recorder.startRecording()
    } catch (_: Exception) {
      recorder.release()
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
      _state.value = AudioRecordUiState(errorMessage = "شروع ضبط صدا با خطا مواجه شد.")
      return false
    }

    audioRecord = recorder
    currentOutputFile = outputFile
    totalPcmBytesWritten = 0
    recordingStartedAtMs = System.currentTimeMillis()
    recordingActive.set(true)
    _state.value = AudioRecordUiState(isRecording = true, amplitude = 0f, elapsedSeconds = 0)

    recordingJob =
      scope.launch {
        val buffer = ByteArray(bufferSize)
        var maxReached = false
        try {
          FileOutputStream(outputFile).use { fos ->
            fos.write(WavAudioUtils.createWavHeader(0))
            while (isActive && recordingActive.get()) {
              val read = recorder.read(buffer, 0, buffer.size)
              if (read > 0) {
                fos.write(buffer, 0, read)
                totalPcmBytesWritten += read
                val amp = WavAudioUtils.computeNormalizedRmsFromPcm16Le(buffer, read)
                val elapsedMs = System.currentTimeMillis() - recordingStartedAtMs
                val smoothedAmp = (_state.value.amplitude * 0.35f + amp * 0.65f).coerceIn(0f, 1f)
                _state.value =
                  AudioRecordUiState(
                    isRecording = true,
                    amplitude = smoothedAmp,
                    elapsedSeconds = (elapsedMs / 1000L).toInt(),
                  )
                if (elapsedMs >= MAX_RECORDING_MS) {
                  maxReached = true
                  recordingActive.set(false)
                  break
                }
              } else if (read < 0) {
                break
              }
            }
            fos.flush()
          }

          if (outputFile.exists() && totalPcmBytesWritten > 0) {
            RandomAccessFile(outputFile, "rw").use { raf ->
              raf.seek(0L)
              raf.write(WavAudioUtils.createWavHeader(totalPcmBytesWritten))
            }
          }
        } catch (e: Exception) {
          _state.value =
            AudioRecordUiState(errorMessage = "خطا در ذخیره جریان صدا: ${e.message.orEmpty()}")
        } finally {
          runCatching { recorder.stop() }
          runCatching { recorder.release() }
          if (audioRecord === recorder) {
            audioRecord = null
          }
          LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
        }

        if (maxReached) {
          withContext(Dispatchers.Main) { onMaxDurationReached?.invoke() }
        }
      }

    return true
  }

  suspend fun stopAndGetClip(): Result<RecordedVoiceClip> =
    withContext(Dispatchers.IO) {
      recordingActive.set(false)
      val job = recordingJob
      job?.join()
      recordingJob = null
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)

      val file = currentOutputFile
      val durationMs = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L)
      val pcmBytes = totalPcmBytesWritten
      _state.value = AudioRecordUiState(isRecording = false, amplitude = 0f, elapsedSeconds = 0)

      if (file == null || !file.exists() || pcmBytes <= 0 || durationMs < MIN_VALID_MS) {
        file?.delete()
        currentOutputFile = null
        return@withContext Result.failure(
          IllegalStateException("صدای معتبری ضبط نشد؛ لطفاً کمی طولانی‌تر صحبت کنید.")
        )
      }

      currentOutputFile = null
      Result.success(
        RecordedVoiceClip(
          filePath = file.absolutePath,
          durationMs = durationMs,
          byteSize = file.length(),
        )
      )
    }

  fun cancelRecording() {
    recordingActive.set(false)
    val job = recordingJob
    recordingJob = null
    val file = currentOutputFile
    currentOutputFile = null
    _state.value = AudioRecordUiState(isRecording = false, amplitude = 0f, elapsedSeconds = 0)
    scope.launch {
      job?.join()
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
      file?.delete()
    }
  }

  fun clearError() {
    _state.value = _state.value.copy(errorMessage = null)
  }

  fun release() {
    recordingActive.set(false)
    LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_RECORDER, false)
    runCatching { audioRecord?.stop() }
    runCatching { audioRecord?.release() }
    audioRecord = null
    currentOutputFile?.delete()
    currentOutputFile = null
    scope.cancel()
  }

  companion object {
    private const val MIC_OWNER_RECORDER = "audio_recorder"
    const val MIN_VALID_MS = 300L
    const val MAX_RECORDING_MS = 60_000L
  }
}
