package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class RecordedVoiceClip(
    val fileUri: String,
    val durationSec: Int,
)

class VoiceAudioManager(private val scope: CoroutineScope) {

    private var recorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartedAtMs: Long = 0L

    private var mediaPlayer: MediaPlayer? = null
    private var simulatedPlayJob: Job? = null
    private var currentlyPlayingId: String? = null

    fun startRecording(context: Context): Boolean {
        stopRecordingInternal(deleteFile = true)
        val outFile = File(context.cacheDir, "am_voice_${UUID.randomUUID()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return runCatching {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(44100)
            rec.setAudioEncodingBitRate(96000)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            activeRecordingFile = outFile
            recordingStartedAtMs = System.currentTimeMillis()
            true
        }.getOrElse {
            runCatching { rec.release() }
            outFile.delete()
            recorder = null
            activeRecordingFile = null
            false
        }
    }

    fun stopRecording(): RecordedVoiceClip? {
        val file = activeRecordingFile
        val elapsedSec = ((System.currentTimeMillis() - recordingStartedAtMs) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val stoppedOk = stopRecordingInternal(deleteFile = false)
        return if (stoppedOk && file != null && file.exists() && file.length() > 0L) {
            RecordedVoiceClip(
                fileUri = Uri.fromFile(file).toString(),
                durationSec = elapsedSec,
            )
        } else {
            file?.delete()
            null
        }
    }

    fun cancelRecording() {
        stopRecordingInternal(deleteFile = true)
    }

    fun togglePlayback(
        context: Context,
        messageId: String,
        mediaUri: String?,
        fallbackDurationSec: Int,
        onStateChanged: (playingMessageId: String?) -> Unit,
    ) {
        if (currentlyPlayingId == messageId) {
            stopPlayback()
            onStateChanged(null)
            return
        }

        stopPlayback()
        currentlyPlayingId = messageId
        onStateChanged(messageId)

        if (!mediaUri.isNullOrBlank()) {
            val player = MediaPlayer()
            mediaPlayer = player
            runCatching {
                player.setDataSource(context, Uri.parse(mediaUri))
                player.setOnPreparedListener { it.start() }
                player.setOnCompletionListener {
                    stopPlayback()
                    onStateChanged(null)
                }
                player.setOnErrorListener { _, _, _ ->
                    startFallbackTimer(messageId, fallbackDurationSec, onStateChanged)
                    true
                }
                player.prepareAsync()
            }.onFailure {
                startFallbackTimer(messageId, fallbackDurationSec, onStateChanged)
            }
        } else {
            startFallbackTimer(messageId, fallbackDurationSec, onStateChanged)
        }
    }

    fun stopPlayback() {
        simulatedPlayJob?.cancel()
        simulatedPlayJob = null
        currentlyPlayingId = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
        mediaPlayer = null
    }

    fun release() {
        stopRecordingInternal(deleteFile = true)
        stopPlayback()
    }

    private fun startFallbackTimer(
        messageId: String,
        durationSec: Int,
        onStateChanged: (String?) -> Unit,
    ) {
        simulatedPlayJob?.cancel()
        simulatedPlayJob = scope.launch(Dispatchers.Main) {
            delay(durationSec.coerceIn(1, 30) * 1000L)
            if (currentlyPlayingId == messageId) {
                currentlyPlayingId = null
                onStateChanged(null)
            }
        }
    }

    private fun stopRecordingInternal(deleteFile: Boolean): Boolean {
        val rec = recorder
        val file = activeRecordingFile
        recorder = null
        activeRecordingFile = null
        var ok = false
        if (rec != null) {
            ok = runCatching {
                rec.stop()
                true
            }.getOrDefault(false)
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
        if (deleteFile) {
            file?.delete()
        }
        return ok
    }
}
