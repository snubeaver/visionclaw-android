package com.sseanliu.visionclaw.gemini

import android.util.Base64
import android.util.Log
import com.sseanliu.visionclaw.gemini.models.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Gemini Live API WebSocket service for real-time audio + vision AI.
 *
 * Implements the complete BidiGenerateContent protocol including:
 * - Setup message with model config, system instructions, and tools
 * - Audio streaming (16kHz PCM input)
 * - Video frame streaming (JPEG images)
 * - Server response parsing (audio, text, tool calls)
 * - Automatic reconnection with exponential backoff
 *
 * @param audioHandler The AudioHandler for recording and playback integration
 */
class GeminiLiveService(
    private val audioHandler: AudioHandler
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var audioStreamJob: Job? = null
    private var playbackStreamJob: Job? = null

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS) // No timeout for long-lived connections
        .connectTimeout(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    // JSON serializer with lenient mode for robustness
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
    }

    // Connection state
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    // Events
    private val _serverAudio = MutableSharedFlow<ByteArray>(replay = 0, extraBufferCapacity = 10)
    val serverAudio: SharedFlow<ByteArray> = _serverAudio.asSharedFlow()

    private val _serverText = MutableSharedFlow<String>(replay = 0, extraBufferCapacity = 10)
    val serverText: SharedFlow<String> = _serverText.asSharedFlow()

    private val _inputTranscription = MutableSharedFlow<String>(replay = 0, extraBufferCapacity = 10)
    val inputTranscription: SharedFlow<String> = _inputTranscription.asSharedFlow()

    private val _outputTranscription = MutableSharedFlow<String>(replay = 0, extraBufferCapacity = 10)
    val outputTranscription: SharedFlow<String> = _outputTranscription.asSharedFlow()

    private val _toolCalls = MutableSharedFlow<ToolCall>(replay = 0, extraBufferCapacity = 10)
    val toolCalls: SharedFlow<ToolCall> = _toolCalls.asSharedFlow()

    private val _modelSpeaking = MutableStateFlow(false)
    val modelSpeaking: StateFlow<Boolean> = _modelSpeaking.asStateFlow()

    /**
     * Connect to Gemini Live API and send setup message.
     */
    fun connect() {
        if (_connectionState.value == ConnectionState.CONNECTED ||
            _connectionState.value == ConnectionState.CONNECTING) {
            return
        }

        _connectionState.value = ConnectionState.CONNECTING
        reconnectAttempts = 0

        val request = Request.Builder()
            .url(GeminiConfig.WEBSOCKET_URL)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(TAG, "WebSocket connected")
                _connectionState.value = ConnectionState.CONNECTED
                reconnectAttempts = 0

                // Send setup message immediately after connection
                sendSetupMessage()

                // Start audio streaming pipelines
                startAudioStreaming()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.d(TAG, "Received message: ${text.take(200)}...") // Log first 200 chars
                handleServerMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WebSocket closing: $code / $reason")
                _connectionState.value = ConnectionState.DISCONNECTING
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WebSocket closed: $code / $reason")
                _connectionState.value = ConnectionState.DISCONNECTED

                // Auto-reconnect if not intentionally disconnected
                if (code != 1000) {
                    scheduleReconnect()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket failure", t)
                _connectionState.value = ConnectionState.ERROR

                // Schedule reconnection with exponential backoff
                scheduleReconnect()
            }
        })
    }

    /**
     * Disconnect from Gemini Live API.
     */
    fun disconnect() {
        stopAudioStreaming()

        reconnectJob?.cancel()
        reconnectJob = null

        webSocket?.close(1000, "User disconnected")
        webSocket = null

        _connectionState.value = ConnectionState.DISCONNECTED
    }

    /**
     * Send audio data (PCM 16-bit at 16kHz) to Gemini.
     */
    fun sendAudio(audioData: ByteArray) {
        if (_connectionState.value != ConnectionState.CONNECTED) return
        if (audioData.isEmpty()) return

        try {
            val base64Audio = Base64.encodeToString(audioData, Base64.NO_WRAP)

            val message = RealtimeInputMessage(
                realtimeInput = RealtimeInput(
                    audio = MediaData(
                        mimeType = GeminiProtocol.AUDIO_MIME_TYPE_INPUT,
                        data = base64Audio
                    )
                )
            )

            val jsonString = json.encodeToString(message)
            webSocket?.send(jsonString)
        } catch (e: Exception) {
            Log.e(TAG, "Error sending audio", e)
        }
    }

    /**
     * Send video frame (JPEG) to Gemini for visual understanding.
     */
    fun sendVideoFrame(jpegData: ByteArray) {
        if (_connectionState.value != ConnectionState.CONNECTED) return
        if (jpegData.isEmpty()) return

        try {
            val base64Image = Base64.encodeToString(jpegData, Base64.NO_WRAP)

            val message = RealtimeInputMessage(
                realtimeInput = RealtimeInput(
                    video = MediaData(
                        mimeType = GeminiProtocol.VIDEO_MIME_TYPE_JPEG,
                        data = base64Image
                    )
                )
            )

            val jsonString = json.encodeToString(message)
            webSocket?.send(jsonString)
        } catch (e: Exception) {
            Log.e(TAG, "Error sending video frame", e)
        }
    }

    /**
     * Send tool response back to Gemini after executing a function call.
     */
    fun sendToolResponse(responses: List<FunctionResponse>) {
        if (_connectionState.value != ConnectionState.CONNECTED) return
        if (responses.isEmpty()) return

        try {
            val message = ToolResponseMessage(
                toolResponse = ToolResponse(
                    functionResponses = responses
                )
            )

            val jsonString = json.encodeToString(message)
            webSocket?.send(jsonString)
            Log.d(TAG, "Sent tool response")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending tool response", e)
        }
    }

    /**
     * Send initial setup message to configure the Gemini session.
     */
    private fun sendSetupMessage() {
        try {
            val message = SetupMessage(
                setup = Setup(
                    model = GeminiConfig.MODEL_NAME,
                    generationConfig = GenerationConfig(
                        responseModalities = listOf(GeminiProtocol.MODALITY_AUDIO),
                        temperature = 0.7f
                    ),
                    systemInstruction = SystemInstruction(
                        parts = listOf(
                            Part(text = GeminiConfig.SYSTEM_INSTRUCTION)
                        )
                    ),
                    tools = GeminiConfig.getTools(),
                    realtimeInputConfig = RealtimeInputConfig(
                        automaticActivityDetection = AutomaticActivityDetection(
                            disabled = false,
                            startOfSpeechSensitivity = GeminiProtocol.SPEECH_SENSITIVITY_BALANCED,
                            silenceDurationMs = 300,
                            prefixPaddingMs = 100
                        )
                    )
                )
            )

            val jsonString = json.encodeToString(message)
            webSocket?.send(jsonString)
            Log.d(TAG, "Setup message sent")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending setup message", e)
        }
    }

    /**
     * Handle incoming server messages.
     */
    private fun handleServerMessage(text: String) {
        try {
            val serverMessage = json.decodeFromString<ServerMessage>(text)

            when {
                serverMessage.isSetupComplete() -> {
                    Log.d(TAG, "Setup complete")
                }

                serverMessage.isServerContent() -> {
                    handleServerContent(serverMessage.serverContent!!)
                }

                serverMessage.isToolCall() -> {
                    handleToolCall(serverMessage.toolCall!!)
                }

                serverMessage.isToolCallCancellation() -> {
                    Log.d(TAG, "Tool call cancelled: ${serverMessage.toolCallCancellation?.ids}")
                }

                serverMessage.isGoAway() -> {
                    val timeLeft = serverMessage.goAway?.timeLeft?.seconds ?: 0
                    Log.w(TAG, "Server going away in $timeLeft seconds")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing server message", e)
        }
    }

    /**
     * Handle ServerContent message (audio, text, transcriptions).
     */
    private fun handleServerContent(content: ServerContent) {
        scope.launch {
            // Handle interruption
            if (content.interrupted == true) {
                Log.d(TAG, "Model interrupted")
                _modelSpeaking.value = false
            }

            // Handle model turn (audio and text parts)
            content.modelTurn?.parts?.forEach { part ->
                part.inlineData?.let { data ->
                    if (data.mimeType.contains("audio")) {
                        // Decode base64 audio
                        val audioBytes = Base64.decode(data.data, Base64.NO_WRAP)
                        _serverAudio.emit(audioBytes)
                        _modelSpeaking.value = true
                    }
                }

                part.text?.let { text ->
                    _serverText.emit(text)
                }
            }

            // Handle turn complete
            if (content.turnComplete == true) {
                Log.d(TAG, "Turn complete")
                _modelSpeaking.value = false
            }

            // Handle transcriptions
            content.inputTranscription?.text?.let { text ->
                _inputTranscription.emit(text)
            }

            content.outputTranscription?.text?.let { text ->
                _outputTranscription.emit(text)
            }
        }
    }

    /**
     * Handle tool call message.
     */
    private fun handleToolCall(toolCall: ToolCall) {
        scope.launch {
            Log.d(TAG, "Tool call received: ${toolCall.functionCalls.size} calls")
            _toolCalls.emit(toolCall)
        }
    }

    /**
     * Start audio streaming from AudioHandler to Gemini and back.
     */
    private fun startAudioStreaming() {
        // Stop any existing streams
        stopAudioStreaming()

        // Stream audio from AudioHandler to Gemini
        audioStreamJob = scope.launch {
            audioHandler.audioDataFlow.collect { audioData ->
                if (_connectionState.value == ConnectionState.CONNECTED) {
                    sendAudio(audioData)
                }
            }
        }

        // Stream audio from Gemini to AudioHandler
        playbackStreamJob = scope.launch {
            serverAudio.collect { audioData ->
                audioHandler.queueAudio(audioData)
            }
        }

        Log.d(TAG, "Audio streaming started")
    }

    /**
     * Stop audio streaming.
     */
    private fun stopAudioStreaming() {
        audioStreamJob?.cancel()
        audioStreamJob = null
        playbackStreamJob?.cancel()
        playbackStreamJob = null
        Log.d(TAG, "Audio streaming stopped")
    }

    /**
     * Schedule reconnection with exponential backoff.
     */
    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) return

        reconnectAttempts++
        val delayMs = minOf(1000L * (1 shl (reconnectAttempts - 1)), 30000L) // Max 30s

        Log.d(TAG, "Scheduling reconnect attempt $reconnectAttempts in ${delayMs}ms")

        reconnectJob = scope.launch {
            delay(delayMs)
            if (isActive && _connectionState.value != ConnectionState.CONNECTED) {
                Log.d(TAG, "Attempting reconnect")
                connect()
            }
        }
    }

    /**
     * Clean up resources.
     */
    fun release() {
        disconnect()
        scope.cancel()
    }

    enum class ConnectionState {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
        DISCONNECTING,
        ERROR
    }

    companion object {
        private const val TAG = "GeminiLiveService"
    }
}
