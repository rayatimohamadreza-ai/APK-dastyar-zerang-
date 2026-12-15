package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight PCM energy monitor using VOICE_COMMUNICATION (with hardware AEC/NS when available)
 * to detect when the user speaks over assistant TTS output for immediate barge-in interruption.
 */
class BargeInAudioMonitor(private val context: Context) {

  private var monitorJob: Job? = null

  fun start(
    scope: CoroutineScope,
    sensitivity: Float,
    onMonitorStatusChanged: (isHardwareActive: Boolean) -> Unit,
    onSpeechDetected: () -> Unit,
  ) {
    stop()
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      onMonitorStatusChanged(false)
      return
    }

    monitorJob =
      scope.launch(Dispatchers.IO) {
        val sampleRate = 16_000
        val minBuf =
          AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        if (minBuf <= 0) {
          onMonitorStatusChanged(false)
          return@launch
        }

        val bufferSize = maxOf(minBuf, 2048)
        var record: AudioRecord? = null
        var aec: AcousticEchoCanceler? = null
        var noiseSuppressor: NoiseSuppressor? = null
        try {
          record =
            createAudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, sampleRate, bufferSize)
              ?: createAudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, bufferSize)

          if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            record?.release()
            onMonitorStatusChanged(false)
            return@launch
          }

          if (AcousticEchoCanceler.isAvailable()) {
            aec =
              runCatching {
                  AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
                }
                .getOrNull()
          }
          if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor =
              runCatching {
                  NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true }
                }
                .getOrNull()
          }

          record.startRecording()
          onMonitorStatusChanged(true)

          val samples = ShortArray(1024)
          val startedAtMs = System.currentTimeMillis()
          // Higher sensitivity -> lower RMS threshold needed to interrupt TTS
          val thresholdRms =
            (0.24f - sensitivity.coerceIn(0.25f, 0.90f) * 0.19f).coerceIn(0.05f, 0.22f)
          var consecutiveHits = 0

          while (isActive) {
            val read = record.read(samples, 0, samples.size)
            if (read > 0) {
              // Ignore initial speaker/AEC warm-up burst so TTS onset doesn't self-interrupt
              if (System.currentTimeMillis() - startedAtMs < WARMUP_SETTLE_MS) {
                continue
              }
              var sumSquares = 0.0
              for (i in 0 until read) {
                val norm = samples[i] / 32768.0
                sumSquares += norm * norm
              }
              val rms = sqrt(sumSquares / read).toFloat()
              if (rms >= thresholdRms) {
                consecutiveHits++
                if (consecutiveHits >= 4) {
                  onSpeechDetected()
                  break
                }
              } else {
                consecutiveHits = 0
              }
            } else if (read < 0) {
              break
            }
          }
        } catch (_: SecurityException) {
          onMonitorStatusChanged(false)
        } catch (_: IllegalStateException) {
          onMonitorStatusChanged(false)
        } finally {
          runCatching { aec?.release() }
          runCatching { noiseSuppressor?.release() }
          runCatching { record?.stop() }
          runCatching { record?.release() }
          onMonitorStatusChanged(false)
        }
      }
  }

  fun stop() {
    monitorJob?.cancel()
    monitorJob = null
  }

  suspend fun stopAndWait() {
    val job = monitorJob
    monitorJob = null
    job?.cancelAndJoin()
  }

  private fun createAudioRecord(source: Int, sampleRate: Int, bufferSize: Int): AudioRecord? {
    return try {
      val ar =
        AudioRecord(
          source,
          sampleRate,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          bufferSize,
        )
      if (ar.state == AudioRecord.STATE_INITIALIZED) ar else {
        ar.release()
        null
      }
    } catch (_: SecurityException) {
      null
    } catch (_: IllegalArgumentException) {
      null
    }
  }

  companion object {
    private const val WARMUP_SETTLE_MS = 650L
  }
}
