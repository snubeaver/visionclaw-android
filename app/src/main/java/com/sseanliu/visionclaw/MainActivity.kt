package com.sseanliu.visionclaw

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sseanliu.visionclaw.gemini.AudioHandler
import com.sseanliu.visionclaw.gemini.GeminiLiveService
import com.sseanliu.visionclaw.ui.theme.VisionClawTheme

class MainActivity : ComponentActivity() {
    private val geminiService = GeminiLiveService()
    // AudioHandler requires permission check before use
    
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Handle permissions granted/rejected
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
                    MainScreen(geminiService)
                }
            }
        }
    }

    private fun requestPermissions() {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        // Simple request, in real app handle rationale
        requestPermissionLauncher.launch(permissions)
    }
}

@Composable
fun MainScreen(geminiService: GeminiLiveService) {
    val connectionState by geminiService.connectionState.collectAsState()
    
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "VisionClaw Oakley Edition", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(text = "Status: $connectionState")
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(onClick = { geminiService.connect() }) {
            Text("Connect to Gemini Live")
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Button(onClick = { geminiService.disconnect() }) {
            Text("Disconnect")
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(text = "Glasses: Disconnected", style = MaterialTheme.typography.bodyLarge)
        // Sync with MetaGlassesManager later
    }
}
