package com.sseanliu.visionclaw.openclaw

import android.util.Log
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

class OpenClawClient {
    private val client = OkHttpClient()
    // Default OpenClaw local address (from README)
    // Note: On Android emulator, localhost is 10.0.2.2
    // On real device, user needs to provide the Mac's IP
    private var baseUrl = "http://10.0.2.2:18789" 
    private var authToken = ""

    fun configure(url: String, token: String) {
        baseUrl = url
        authToken = token
    }

    fun executeTool(toolName: String, parameters: String, onResult: (String) -> Unit) {
        val json = """
            {
                "tool": "$toolName",
                "parameters": $parameters
            }
        """.trimIndent()

        val request = Request.Builder()
            .url("$baseUrl/v1/tools/execute") // Hypothetical endpoint
            .header("Authorization", "Bearer $authToken")
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e("OpenClaw", "Request failed", e)
                onResult("Error: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: "No response"
                Log.d("OpenClaw", "Response: $body")
                onResult(body)
            }
        })
    }
}
