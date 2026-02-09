package com.sseanliu.visionclaw.gemini

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import java.util.concurrent.LinkedBlockingQueue

class AudioHandler {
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
    private var isRecording = false
    private var isPlaybackActive = false

    // Circular buffer for audio playback queue (max ~10 seconds of audio)
    private val playbackQueue = LinkedBlockingQueue<ByteArray>(100)
    private var playbackThread: Thread? = null

    fun startRecording(onAudioData: (ByteArray) -> Unit) {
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
            isRecording = true

            Thread {
                val buffer = ByteArray(inputBufferSize)
                while (isRecording) {
                    val read = audioRecord?.read(buffer, 0, inputBufferSize) ?: 0
                    if (read > 0) {
                        onAudioData(buffer.copyOf(read))
                    }
                }
            }.start()
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    fun stopRecording() {
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }

    /**
     * Start audio playback at 24kHz.
     * Must be called before queueAudio().
     */
    fun startPlayback() {
        if (isPlaybackActive) return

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
            isPlaybackActive = true

            // Start playback thread that consumes from queue
            playbackThread = Thread {
                while (isPlaybackActive) {
                    try {
                        // Block until audio data is available (with timeout)
                        val audioData = playbackQueue.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS)
                        if (audioData != null && audioData.isNotEmpty()) {
                            audioTrack?.write(audioData, 0, audioData.size)
                        }
                    } catch (e: InterruptedException) {
                        break
                    }
                }
            }
            playbackThread?.start()
        } catch (e: Exception) {
            e.printStackTrace()
            isPlaybackActive = false
        }
    }

    /**
     * Queue audio data (PCM 16-bit at 24kHz) for playback.
     * Audio will be played as soon as possible.
     */
    fun queueAudio(audioData: ByteArray) {
        if (!isPlaybackActive) return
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
        isPlaybackActive = false
        playbackThread?.interrupt()
        playbackThread?.join(500) // Wait up to 500ms for thread to finish
        playbackThread = null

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
     * Clean up all audio resources.
     */
    fun release() {
        stopRecording()
        stopPlayback()
    }
}
