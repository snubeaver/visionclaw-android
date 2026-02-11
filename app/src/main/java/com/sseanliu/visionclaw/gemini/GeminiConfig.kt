package com.sseanliu.visionclaw.gemini

import com.sseanliu.visionclaw.BuildConfig
import com.sseanliu.visionclaw.gemini.models.FunctionDeclaration
import com.sseanliu.visionclaw.gemini.models.Tool
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

object GeminiConfig {
    // API key loaded from BuildConfig (set in local.properties)
    val API_KEY: String
        get() = BuildConfig.GEMINI_API_KEY.ifEmpty {
            throw IllegalStateException(
                "GEMINI_API_KEY not set. Add it to local.properties:\n" +
                "GEMINI_API_KEY=your_api_key_here"
            )
        }

    // Model configuration
    const val MODEL_NAME = "models/gemini-2.0-flash-exp" // Or gemini-2.5-flash-native-audio-preview when available

    // WebSocket URL
    val WEBSOCKET_URL: String
        get() = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$API_KEY"

    // System instruction - defines VisionClaw's personality and behavior
    const val SYSTEM_INSTRUCTION = """
        You are VisionClaw, an AI assistant integrated into Oakley smart glasses powered by Meta.
        You help users with real-time visual understanding, voice conversations, and task automation.

        Guidelines:
        - Be concise and conversational in your responses (1-3 sentences max)
        - You can see what the user sees through their glasses camera
        - When users ask you to perform actions (send messages, search, get time, etc.), use the available tools
        - Always acknowledge tool execution: "I'm doing that now" before calling the tool
        - Speak naturally as if having a conversation
        - If you can't see clearly or need more context, ask the user to point their glasses at the subject

        Remember: You're a helpful companion worn on the user's face, so be friendly, quick, and helpful.
    """.trimIndent()

    /**
     * Get tool declarations for OpenClaw integration.
     * These tools enable Gemini to perform actions via OpenClaw gateway.
     */
    fun getTools(): List<Tool> {
        return listOf(
            Tool(
                functionDeclarations = listOf(
                    // Main execute tool - routes to OpenClaw for any task
                    FunctionDeclaration(
                        name = "execute",
                        description = "Execute a task or command using OpenClaw automation. " +
                                "Use this for: sending messages, searching the web, getting time/weather, " +
                                "controlling apps, managing calendar/reminders, and any other action requests.",
                        parameters = buildJsonObject {
                            put("type", "object")
                            putJsonObject("properties") {
                                putJsonObject("task") {
                                    put("type", "string")
                                    put("description", "The task description in natural language. " +
                                            "Examples: 'send a message to John saying hello', " +
                                            "'search for best coffee shops nearby', " +
                                            "'what time is it', 'set a reminder for 3pm'")
                                }
                            }
                            put("required", buildJsonObject {
                                put("0", "task")
                            })
                        }
                    )
                )
            )
        )
    }
}
