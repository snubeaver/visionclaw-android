package com.sseanliu.visionclaw.gemini

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.LinkedBlockingQueue

class AudioHandler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Config for Gemini Live input (16kHz PCM)
    private val inputSampleRate = 16000
    private val inputChannelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val inputBufferSize = AudioRecord.getMinBufferSize(inputSampleRate, inputChannelConfig, audioFormat)

    // Config for Gemini Live output (24kHz PCM)
    private val outputSampleRate = 24000
    private val outputChannelConfig = AudioFormat.CHANNEL_OUT_MONO
    private val outputBufferSize = AudioTrack.getMinBufferSize(
        outputSampleRate,
        outputChannelConfig,
        audioFormat
    )

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var recordingJob: Job? = null
    private var playbackJob: Job? = null

    // Flow for audio data stream
    private val _audioDataFlow = MutableSharedFlow<ByteArray>(replay = 0, extraBufferCapacity = 10)
    val audioDataFlow: SharedFlow<ByteArray> = _audioDataFlow.asSharedFlow()

    // Circular buffer for audio playback queue (max ~10 seconds of audio)
    private val playbackQueue = LinkedBlockingQueue<ByteArray>(100)

    /**
     * Start recording audio at 16kHz.
     * Audio data is emitted via audioDataFlow.
     */
    fun startRecording() {
        if (recordingJob?.isActive == true) return

        try {
            // Permission check should be done before calling this
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                inputSampleRate,
                inputChannelConfig,
                audioFormat,
                inputBufferSize
            )

            audioRecord?.startRecording()

            recordingJob = scope.launch {
                val buffer = ByteArray(inputBufferSize)
                while (isActive) {
                    val read = audioRecord?.read(buffer, 0, inputBufferSize) ?: 0
                    if (read > 0) {
                        // Emit to Flow
                        _audioDataFlow.emit(buffer.copyOf(read))
                    }
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Stop recording audio.
     */
    fun stopRecording() {
        recordingJob?.cancel()
        recordingJob = null

        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }

    /**
     * Start audio playback at 24kHz.
     * Must be called before queueAudio().
     */
    fun startPlayback() {
        if (playbackJob?.isActive == true) return

        try {
            // Initialize AudioTrack for 24kHz playback
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(audioFormat)
                        .setSampleRate(outputSampleRate)
                        .setChannelMask(outputChannelConfig)
                        .build()
                )
                .setBufferSizeInBytes(outputBufferSize * 2) // Double buffer for smoother playback
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack?.play()

            // Start playback coroutine that consumes from queue
            playbackJob = scope.launch {
                while (isActive) {
                    try {
                        // Block until audio data is available (with timeout)
                        val audioData = playbackQueue.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS)
                        if (audioData != null && audioData.isNotEmpty()) {
                            audioTrack?.write(audioData, 0, audioData.size)
                        }
                    } catch (e: Exception) {
                        if (isActive) {
                            e.printStackTrace()
                        }
                        break
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Queue audio data (PCM 16-bit at 24kHz) for playback.
     * Audio will be played as soon as possible.
     */
    fun queueAudio(audioData: ByteArray) {
        if (playbackJob?.isActive != true) return
        if (audioData.isEmpty()) return

        // Add to queue, dropping oldest if queue is full
        if (!playbackQueue.offer(audioData)) {
            // Queue is full, drop oldest and try again
            playbackQueue.poll()
            playbackQueue.offer(audioData)
        }
    }

    /**
     * Stop audio playback and clear the queue.
     */
    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null

        playbackQueue.clear()

        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
    }

    /**
     * Clear any buffered audio in the playback queue.
     * Useful for handling interruptions.
     */
    fun clearPlaybackQueue() {
        playbackQueue.clear()
    }

    /**
     * Clean up all audio resources and cancel all coroutines.
     */
    fun release() {
        stopRecording()
        stopPlayback()
        scope.cancel()
    }
}
