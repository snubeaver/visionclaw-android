package com.sseanliu.visionclaw.gemini

object GeminiConfig {
    // TODO: Ideally fetch this from BuildConfig or a secure store
    const val API_KEY = "YOUR_GEMINI_API_KEY" 
    const val MODEL_NAME = "models/gemini-2.0-flash-exp" // Or appropriate Live model
    const val WEBSOCKET_URL = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$API_KEY"
}
