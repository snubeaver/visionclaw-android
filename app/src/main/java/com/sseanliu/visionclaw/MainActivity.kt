package com.sseanliu.visionclaw

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.sseanliu.visionclaw.gemini.AudioHandler
import com.sseanliu.visionclaw.gemini.GeminiLiveService
import com.sseanliu.visionclaw.ui.theme.VisionClawTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var audioHandler: AudioHandler
    private lateinit var geminiService: GeminiLiveService

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            // Permissions granted, initialize services
            initializeServices()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestPermissions()

        setContent {
            VisionClawTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (::geminiService.isInitialized) {
                        MainScreen(
                            geminiService = geminiService,
                            audioHandler = audioHandler
                        )
                    } else {
                        // Show loading while waiting for permissions
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Waiting for permissions...")
                        }
                    }
                }
            }
        }
    }

    private fun initializeServices() {
        audioHandler = AudioHandler()
        geminiService = GeminiLiveService(audioHandler)
    }

    private fun requestPermissions() {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA
        )
        requestPermissionLauncher.launch(permissions)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::audioHandler.isInitialized) {
            audioHandler.release()
        }
        if (::geminiService.isInitialized) {
            geminiService.release()
        }
    }
}

@Composable
fun MainScreen(
    geminiService: GeminiLiveService,
    audioHandler: AudioHandler
) {
    val connectionState by geminiService.connectionState.collectAsState()
    val modelSpeaking by geminiService.modelSpeaking.collectAsState()

    // Collect transcriptions
    var inputTranscription by remember { mutableStateOf("") }
    var outputTranscription by remember { mutableStateOf("") }
    var serverText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        launch {
            geminiService.inputTranscription.collect { text ->
                inputTranscription = text
            }
        }
        launch {
            geminiService.outputTranscription.collect { text ->
                outputTranscription = text
            }
        }
        launch {
            geminiService.serverText.collect { text ->
                serverText = text
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Text(
            text = "VisionClaw",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Oakley Edition",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Connection Status Card
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Connection Status",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Gemini: $connectionState",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Model Speaking: ${if (modelSpeaking) "Yes" else "No"}",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Gemini Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { geminiService.connect() },
                enabled = connectionState == GeminiLiveService.ConnectionState.DISCONNECTED
            ) {
                Text("Connect")
            }

            Button(
                onClick = { geminiService.disconnect() },
                enabled = connectionState == GeminiLiveService.ConnectionState.CONNECTED
            ) {
                Text("Disconnect")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Audio Controls
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Audio Controls",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(onClick = { audioHandler.startRecording() }) {
                        Text("Start Recording")
                    }
                    Button(onClick = { audioHandler.stopRecording() }) {
                        Text("Stop Recording")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(onClick = { audioHandler.startPlayback() }) {
                        Text("Start Playback")
                    }
                    Button(onClick = { audioHandler.stopPlayback() }) {
                        Text("Stop Playback")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Transcriptions Card
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Transcriptions",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "You: $inputTranscription",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "AI: $outputTranscription",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                if (serverText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Text: $serverText",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Instructions Card
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Quick Start",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = """
                        1. Add your Gemini API key to GeminiConfig.kt
                        2. Tap "Connect" to connect to Gemini Live
                        3. Tap "Start Recording" and "Start Playback"
                        4. Speak to have a conversation with AI

                        Note: This is a test UI for Phase 1-2 features.
                        Camera and Meta glasses integration coming in later phases.
                    """.trimIndent(),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
