package com.sseanliu.visionclaw.gemini

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString

class GeminiLiveService {
    private val client = OkHttpClient()
    private var webSocket: WebSocket? = null
    
    private val _connectionState = MutableStateFlow("Disconnected")
    val connectionState: StateFlow<String> = _connectionState

    fun connect() {
        val request = Request.Builder()
            .url(GeminiConfig.WEBSOCKET_URL)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("GeminiLive", "Connected")
                _connectionState.value = "Connected"
                // Send initial setup message if needed
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.d("GeminiLive", "Received text: $text")
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                Log.d("GeminiLive", "Received bytes: ${bytes.size}")
                // Handle audio response
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("GeminiLive", "Closing: $code / $reason")
                _connectionState.value = "Closing"
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("GeminiLive", "Closed: $code / $reason")
                _connectionState.value = "Disconnected"
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("GeminiLive", "Failure: ${t.message}")
                _connectionState.value = "Error: ${t.message}"
            }
        })
    }

    fun disconnect() {
        webSocket?.close(1000, "User disconnected")
        webSocket = null
    }

    fun sendAudio(audioData: ByteArray) {
        webSocket?.send(ByteString.of(*audioData))
    }
    
    fun sendVideoFrame(jpegData: ByteArray) {
        // Construct multimedia message for Gemini
        // This requires implementing the specific JSON/Protobuf protocol for BidiGenerateContent
        // For now, this is a stub.
    }
}
