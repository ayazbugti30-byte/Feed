package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

data class RecordedVoiceClip(
  val audioBase64: String,
  val durationMs: Long,
)

class VoiceAudioManager(private val context: Context) {
  private val appContext = context.applicationContext
  private val audioManager =
    appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private val mainHandler = Handler(Looper.getMainLooper())

  private var mediaRecorder: MediaRecorder? = null
  private var recordingFile: File? = null
  private var recordingStartTimeMs: Long = 0L

  private var mediaPlayer: MediaPlayer? = null
  private var toneGenerator: ToneGenerator? = null

  private val _isRecording = MutableStateFlow(false)
  val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

  private val _recordingElapsedMs = MutableStateFlow(0L)
  val recordingElapsedMs: StateFlow<Long> = _recordingElapsedMs.asStateFlow()

  private val _playingMessageId = MutableStateFlow<String?>(null)
  val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

  private val _playbackProgressMs = MutableStateFlow(0L)
  val playbackProgressMs: StateFlow<Long> = _playbackProgressMs.asStateFlow()

  private val _playbackDurationMs = MutableStateFlow(0L)
  val playbackDurationMs: StateFlow<Long> = _playbackDurationMs.asStateFlow()

  private val recordingTicker =
    object : Runnable {
      override fun run() {
        if (_isRecording.value) {
          val elapsed = (System.currentTimeMillis() - recordingStartTimeMs).coerceAtLeast(0L)
          _recordingElapsedMs.value = elapsed
          mainHandler.postDelayed(this, 100L)
        }
      }
    }

  private val playbackTicker =
    object : Runnable {
      override fun run() {
        val player = mediaPlayer
        if (player != null && _playingMessageId.value != null) {
          runCatching {
            if (player.isPlaying) {
              _playbackProgressMs.value = player.currentPosition.toLong()
              _playbackDurationMs.value = player.duration.toLong().coerceAtLeast(1L)
              mainHandler.postDelayed(this, 100L)
            }
          }
        }
      }
    }

  fun startRecording(): Result<Unit> {
    stopPlayback()
    cancelRecording()
    return try {
      val outFile = File(appContext.cacheDir, "voice_rec_${System.currentTimeMillis()}.m4a")
      val recorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          MediaRecorder(appContext)
        } else {
          @Suppress("DEPRECATION")
          MediaRecorder()
        }
      recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
      recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      recorder.setAudioEncodingBitRate(16000)
      recorder.setAudioSamplingRate(16000)
      recorder.setMaxDuration(MAX_VOICE_DURATION_MS)
      recorder.setOutputFile(outFile.absolutePath)
      recorder.prepare()
      recorder.start()

      mediaRecorder = recorder
      recordingFile = outFile
      recordingStartTimeMs = System.currentTimeMillis()
      _recordingElapsedMs.value = 0L
      _isRecording.value = true
      mainHandler.post(recordingTicker)
      Result.success(Unit)
    } catch (e: Exception) {
      cleanupRecorder()
      Result.failure(
        IllegalStateException(
          e.localizedMessage ?: "Unable to access microphone for voice recording",
          e,
        )
      )
    }
  }

  fun stopAndBuildVoiceClip(): Result<RecordedVoiceClip> {
    mainHandler.removeCallbacks(recordingTicker)
    val duration = (System.currentTimeMillis() - recordingStartTimeMs).coerceIn(500L, MAX_VOICE_DURATION_MS.toLong())
    val file = recordingFile
    val recorder = mediaRecorder
    mediaRecorder = null
    recordingFile = null
    _isRecording.value = false
    _recordingElapsedMs.value = 0L

    return try {
      recorder?.apply {
        runCatching { stop() }
        release()
      }
      if (file == null || !file.exists() || file.length() == 0L) {
        return Result.failure(IllegalStateException("Recording was too short or empty."))
      }
      val bytes = file.readBytes()
      file.delete()
      val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
      if (base64.length > MAX_BASE64_LENGTH) {
        return Result.failure(IllegalStateException("Voice clip exceeded maximum length."))
      }
      Result.success(RecordedVoiceClip(audioBase64 = base64, durationMs = duration))
    } catch (e: Exception) {
      file?.delete()
      Result.failure(e)
    }
  }

  fun cancelRecording() {
    mainHandler.removeCallbacks(recordingTicker)
    _isRecording.value = false
    _recordingElapsedMs.value = 0L
    cleanupRecorder()
  }

  private fun cleanupRecorder() {
    mediaRecorder?.let { rec ->
      runCatching { rec.stop() }
      runCatching { rec.release() }
    }
    mediaRecorder = null
    recordingFile?.delete()
    recordingFile = null
  }

  fun togglePlayback(messageId: String, audioBase64: String?): Result<Unit> {
    if (_playingMessageId.value == messageId) {
      stopPlayback()
      return Result.success(Unit)
    }
    stopPlayback()
    if (audioBase64.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Voice clip audio is unavailable."))
    }
    return try {
      val audioBytes = Base64.decode(audioBase64, Base64.DEFAULT)
      val safeName = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
      val cachedFile = File(appContext.cacheDir, "voice_play_$safeName.m4a")
      cachedFile.writeBytes(audioBytes)

      val player =
        MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          setDataSource(cachedFile.absolutePath)
          prepare()
          setOnCompletionListener {
            stopPlayback()
          }
          start()
        }

      mediaPlayer = player
      _playingMessageId.value = messageId
      _playbackDurationMs.value = player.duration.toLong().coerceAtLeast(1L)
      _playbackProgressMs.value = 0L
      mainHandler.post(playbackTicker)
      Result.success(Unit)
    } catch (e: Exception) {
      stopPlayback()
      Result.failure(IllegalStateException("Could not play voice clip", e))
    }
  }

  fun stopPlayback() {
    mainHandler.removeCallbacks(playbackTicker)
    mediaPlayer?.let { player ->
      runCatching {
        if (player.isPlaying) player.stop()
      }
      runCatching { player.release() }
    }
    mediaPlayer = null
    _playingMessageId.value = null
    _playbackProgressMs.value = 0L
    _playbackDurationMs.value = 0L
  }

  fun configureCallAudio(inCall: Boolean, isMuted: Boolean, isSpeakerOn: Boolean) {
    runCatching {
      audioManager?.let { am ->
        am.mode = if (inCall) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
        am.isMicrophoneMute = if (inCall) isMuted else false
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = if (inCall) isSpeakerOn else false
      }
    }
  }

  fun playCallTone(ringing: Boolean) {
    stopCallTone()
    runCatching {
      val gen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 65)
      toneGenerator = gen
      if (ringing) {
        gen.startTone(ToneGenerator.TONE_SUP_RINGTONE, 900)
      } else {
        gen.startTone(ToneGenerator.TONE_PROP_ACK, 240)
      }
    }
  }

  fun stopCallTone() {
    toneGenerator?.let { gen ->
      runCatching { gen.stopTone() }
      runCatching { gen.release() }
    }
    toneGenerator = null
  }

  fun release() {
    cancelRecording()
    stopPlayback()
    stopCallTone()
    configureCallAudio(inCall = false, isMuted = false, isSpeakerOn = false)
  }

  companion object {
    const val MAX_VOICE_DURATION_MS = 30_000
    const val MAX_BASE64_LENGTH = 155_000

    fun formatDuration(durationMs: Long): String {
      val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
      val mins = totalSec / 60L
      val secs = totalSec % 60L
      return String.format(Locale.US, "%d:%02d", mins, secs)
    }
  }
}
