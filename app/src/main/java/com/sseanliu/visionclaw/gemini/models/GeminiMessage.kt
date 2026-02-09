package com.sseanliu.visionclaw.gemini.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Root message types for Gemini Live API communication.
 */

// ========== Client Messages (sent to Gemini) ==========

@Serializable
data class SetupMessage(
    val setup: Setup
)

@Serializable
data class Setup(
    val model: String,
    val generationConfig: GenerationConfig? = null,
    val systemInstruction: SystemInstruction? = null,
    val tools: List<Tool>? = null,
    val realtimeInputConfig: RealtimeInputConfig? = null,
    val inputAudioTranscription: JsonElement? = null,
    val outputAudioTranscription: JsonElement? = null
)

@Serializable
data class GenerationConfig(
    val responseModalities: List<String> = listOf("AUDIO"),
    val thinkingConfig: ThinkingConfig? = null,
    val temperature: Float? = null,
    val topP: Float? = null,
    val topK: Int? = null
)

@Serializable
data class ThinkingConfig(
    val thinkingBudget: Int = 2048
)

@Serializable
data class SystemInstruction(
    val parts: List<Part>
)

@Serializable
data class Tool(
    val functionDeclarations: List<FunctionDeclaration>
)

@Serializable
data class FunctionDeclaration(
    val name: String,
    val description: String,
    val parameters: JsonElement? = null
)

@Serializable
data class RealtimeInputConfig(
    val automaticActivityDetection: AutomaticActivityDetection? = null,
    val activityHandling: String? = "ACTIVITY_HANDLING_IMPLICIT",
    val turnCoverage: String? = "TURN_COVERAGE_INTERLEAVING"
)

@Serializable
data class AutomaticActivityDetection(
    val disabled: Boolean = false,
    val startOfSpeechSensitivity: String? = "START_OF_SPEECH_SENSITIVITY_BALANCED",
    val endOfSpeechSensitivity: String? = "END_OF_SPEECH_SENSITIVITY_BALANCED",
    val silenceDurationMs: Int? = 300,
    val prefixPaddingMs: Int? = 100
)

@Serializable
data class RealtimeInputMessage(
    val realtimeInput: RealtimeInput
)

@Serializable
data class RealtimeInput(
    val audio: MediaData? = null,
    val video: MediaData? = null
)

@Serializable
data class MediaData(
    val mimeType: String,
    val data: String // base64-encoded
)

@Serializable
data class Part(
    val text: String? = null,
    val inlineData: MediaData? = null,
    val functionCall: FunctionCall? = null,
    val functionResponse: FunctionResponse? = null
)

@Serializable
data class ToolResponseMessage(
    val toolResponse: ToolResponse
)

@Serializable
data class ToolResponse(
    val functionResponses: List<FunctionResponse>
)

@Serializable
data class FunctionCall(
    val name: String,
    val id: String? = null,
    val args: JsonElement? = null
)

@Serializable
data class FunctionResponse(
    val id: String,
    val name: String,
    val response: JsonElement
)

// ========== Server Messages (received from Gemini) ==========

@Serializable
data class ServerContentMessage(
    val serverContent: ServerContent
)

@Serializable
data class ServerContent(
    val interrupted: Boolean? = null,
    val modelTurn: ModelTurn? = null,
    val turnComplete: Boolean? = null,
    val inputTranscription: Transcription? = null,
    val outputTranscription: Transcription? = null
)

@Serializable
data class ModelTurn(
    val parts: List<Part>
)

@Serializable
data class Transcription(
    val text: String
)

@Serializable
data class ToolCallMessage(
    val toolCall: ToolCall
)

@Serializable
data class ToolCall(
    val functionCalls: List<FunctionCall>
)

@Serializable
data class ToolCallCancellationMessage(
    val toolCallCancellation: ToolCallCancellation
)

@Serializable
data class ToolCallCancellation(
    val ids: List<String>
)

@Serializable
data class SetupCompleteMessage(
    val setupComplete: JsonElement = kotlinx.serialization.json.JsonObject(emptyMap())
)

@Serializable
data class GoAwayMessage(
    val goAway: GoAway
)

@Serializable
data class GoAway(
    val timeLeft: TimeLeft? = null
)

@Serializable
data class TimeLeft(
    val seconds: Int
)

// ========== Helper Classes ==========

/**
 * Union type for parsing any server message.
 * Use this to decode server messages and check which type it is.
 */
@Serializable
data class ServerMessage(
    val serverContent: ServerContent? = null,
    val toolCall: ToolCall? = null,
    val toolCallCancellation: ToolCallCancellation? = null,
    val setupComplete: JsonElement? = null,
    val goAway: GoAway? = null
) {
    fun isServerContent(): Boolean = serverContent != null
    fun isToolCall(): Boolean = toolCall != null
    fun isToolCallCancellation(): Boolean = toolCallCancellation != null
    fun isSetupComplete(): Boolean = setupComplete != null
    fun isGoAway(): Boolean = goAway != null
}

/**
 * Constants for MIME types and other protocol values.
 */
object GeminiProtocol {
    // Audio
    const val AUDIO_MIME_TYPE_INPUT = "audio/pcm;rate=16000"
    const val AUDIO_MIME_TYPE_OUTPUT = "audio/pcm"

    // Video
    const val VIDEO_MIME_TYPE_JPEG = "image/jpeg"

    // Response modalities
    const val MODALITY_AUDIO = "AUDIO"
    const val MODALITY_TEXT = "TEXT"

    // Activity handling
    const val ACTIVITY_HANDLING_IMPLICIT = "ACTIVITY_HANDLING_IMPLICIT"
    const val ACTIVITY_HANDLING_EXPLICIT = "ACTIVITY_HANDLING_EXPLICIT"

    // Turn coverage
    const val TURN_COVERAGE_INTERLEAVING = "TURN_COVERAGE_INTERLEAVING"
    const val TURN_COVERAGE_SEQUENTIAL = "TURN_COVERAGE_SEQUENTIAL"

    // Speech sensitivity
    const val SPEECH_SENSITIVITY_LOW = "START_OF_SPEECH_SENSITIVITY_LOW"
    const val SPEECH_SENSITIVITY_BALANCED = "START_OF_SPEECH_SENSITIVITY_BALANCED"
    const val SPEECH_SENSITIVITY_HIGH = "START_OF_SPEECH_SENSITIVITY_HIGH"
}
