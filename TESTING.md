# VisionClaw Android - Testing Guide

## Current Implementation Status (Phase 1-2 Complete)

### ✅ Completed Features

#### Phase 1: Core Audio Infrastructure
- **AudioHandler** with 16kHz recording and 24kHz playback
- Kotlin coroutines for lifecycle management
- SharedFlow for reactive audio streaming
- Circular buffer for smooth audio playback

#### Phase 2: Gemini Live Protocol
- **Complete WebSocket protocol implementation**
- Setup message with model config and system instructions
- Audio streaming (16kHz input → Gemini → 24kHz output)
- Base64 encoding/decoding for audio data
- JSON message parsing for all server responses
- Tool call infrastructure (ready for OpenClaw)
- Automatic reconnection with exponential backoff

### 📋 Project Structure

```
visionclaw-android/
├── app/src/main/java/com/sseanliu/visionclaw/
│   ├── MainActivity.kt              # Test UI with audio controls
│   ├── gemini/
│   │   ├── AudioHandler.kt          # Audio recording & playback
│   │   ├── GeminiLiveService.kt     # WebSocket client & protocol
│   │   ├── GeminiConfig.kt          # API config & system instructions
│   │   └── models/
│   │       └── GeminiMessage.kt     # Protocol data models
│   ├── glasses/
│   │   └── MetaGlassesManager.kt    # (Stub - Phase 4)
│   ├── openclaw/
│   │   └── OpenClawClient.kt        # (Stub - Phase 5)
│   └── ui/theme/                    # Oakley branding (Red, Black, Silver)
```

## Setup Instructions

### 1. Get Gemini API Key

1. Visit https://aistudio.google.com/apikey
2. Create a free API key
3. Copy `local.properties.template` to `local.properties`:
   ```bash
   cp local.properties.template local.properties
   ```
4. Edit `local.properties` and add your API key:
   ```properties
   GEMINI_API_KEY=AIzaSy...  # Your real key here
   ```

**Note:** `local.properties` is gitignored and will never be committed to version control. Your API key stays secure on your machine only.

### 2. Build and Run

```bash
cd visionclaw-android

# Build the project
./gradlew build

# Install on connected device/emulator
./gradlew installDebug

# Or open in Android Studio and run
```

### 3. Grant Permissions

When the app launches:
- Grant **RECORD_AUDIO** permission (required)
- Grant **CAMERA** permission (for future phases)

## Testing Guide

### Test 1: Basic Connection

**Goal:** Verify WebSocket connection to Gemini Live API

1. Open the app
2. Tap **"Connect"** button
3. **Expected:** Status changes to "CONNECTED"
4. Check logcat for: `WebSocket connected` and `Setup message sent`

**If connection fails:**
- Verify API key is correct in GeminiConfig.kt
- Check internet connection
- Look for errors in logcat with tag `GeminiLiveService`

### Test 2: Audio Pipeline

**Goal:** Test bidirectional audio streaming

1. Ensure connected to Gemini
2. Tap **"Start Recording"** to capture mic input
3. Tap **"Start Playback"** to enable speaker output
4. **Speak clearly into the microphone**
5. **Expected:**
   - "You:" transcription updates with your speech
   - "AI:" transcription updates with Gemini's response
   - You hear audio response from Gemini

**Audio Flow:**
```
Microphone (16kHz) → AudioHandler → GeminiLiveService → Gemini API
Gemini API → GeminiLiveService → AudioHandler → Speaker (24kHz)
```

### Test 3: Conversation

**Goal:** Have a full conversation with VisionClaw

**Try these prompts:**

1. **"Hello, can you hear me?"**
   - Should respond with greeting

2. **"What's your name?"**
   - Should identify as VisionClaw

3. **"Tell me a joke"**
   - Should tell a short joke

4. **"What time is it?"**
   - Will attempt to use the `execute` tool (not implemented yet, so will fail gracefully)

### Test 4: Reconnection

**Goal:** Verify automatic reconnection works

1. Connect to Gemini
2. Turn on airplane mode on your device
3. **Expected:** Connection state changes to "ERROR"
4. Turn off airplane mode
5. **Expected:** Automatically reconnects within 1-30 seconds

### Test 5: Model Speaking State

**Goal:** Verify UI updates when Gemini is speaking

1. Connect and start audio
2. Ask a question
3. Watch the "Model Speaking" indicator
4. **Expected:** Shows "Yes" while Gemini is generating audio

## Debugging

### Enable Verbose Logging

Check logcat with these filters:

```bash
# All VisionClaw logs
adb logcat | grep -E "GeminiLive|AudioHandler"

# Just WebSocket messages
adb logcat | grep GeminiLiveService

# Just audio events
adb logcat | grep AudioHandler
```

### Common Issues

#### Issue: "Connection ERROR"
**Cause:** Invalid API key or network issue
**Fix:**
- Verify API key in local.properties
- Check internet connection
- Try regenerating API key
- Ensure local.properties exists (copy from local.properties.template)

#### Issue: "GEMINI_API_KEY not set"
**Cause:** API key not configured in local.properties
**Fix:**
- Copy local.properties.template to local.properties
- Add your API key: `GEMINI_API_KEY=your_key_here`
- Rebuild the project

#### Issue: No audio output
**Cause:** Playback not started
**Fix:** Tap "Start Playback" button

#### Issue: No input transcription
**Cause:** Gemini Live API doesn't always return transcriptions
**Fix:** This is normal - transcriptions are optional

#### Issue: "Model Speaking" stuck on "Yes"
**Cause:** Audio playback queue full or stalled
**Fix:** Tap "Stop Playback" then "Start Playback" again

## Performance Metrics

**Expected Performance:**
- Audio latency: <200ms round-trip
- Memory usage: ~50-80MB
- Network: ~50KB/s during active conversation
- Reconnect time: 1-30 seconds (exponential backoff)

## What's NOT Implemented Yet

❌ **Phase 3:** Camera integration (device camera + video streaming)
❌ **Phase 4:** Meta Wearables SDK (Oakley glasses)
❌ **Phase 5:** OpenClaw integration (tool execution)
❌ **Phase 6:** State management (ViewModels)
❌ **Phase 7:** Production UI (connection cards, transcript view, settings)
❌ **Phase 8:** Testing & optimization

## Architecture Overview

### Current Component Diagram

```
┌─────────────────┐
│   MainActivity  │  - UI & user interactions
└────────┬────────┘
         │
    ┌────┴────┐
    │         │
┌───▼────┐  ┌▼──────────────┐
│ Audio  │  │  Gemini Live  │
│Handler │◄─┤   Service     │
└────────┘  └───────┬───────┘
                    │
              ┌─────▼─────┐
              │  Gemini   │
              │  Live API │
              └───────────┘
```

### Data Flow

```
1. Audio Capture:
   Mic → AudioRecord → audioDataFlow (SharedFlow)

2. Audio to Gemini:
   audioDataFlow → GeminiLiveService.sendAudio() → base64 encode → WebSocket

3. Gemini Response:
   WebSocket → parse JSON → serverAudio (SharedFlow)

4. Audio Playback:
   serverAudio → AudioHandler.queueAudio() → AudioTrack → Speaker
```

## Git Commits

Current progress is tracked with atomic commits:

1. `[Phase 1.1]` Audio playback with AudioTrack
2. `[Phase 1.2]` Coroutines refactoring
3. `[Phase 2.1]` Protocol data models
4. `[Phase 2.2]` Complete WebSocket protocol
5. `[Phase 2.3]` Audio pipeline integration

## Next Steps

After testing Phase 1-2:

1. **Phase 3:** Implement CameraX for video capture
2. **Phase 4:** Integrate Meta Wearables SDK for Oakley glasses
3. **Phase 5:** Add OpenClaw HTTP client for tool execution
4. Continue through remaining phases...

## Questions?

If you encounter any issues:
1. Check logcat output
2. Verify API key is set
3. Ensure permissions are granted
4. Try disconnecting and reconnecting
5. Restart the app

---

**Note:** This is a development build. The current UI is intentionally minimal for testing core features. Production UI will be added in Phase 7.
