package com.ntsa.ntsakoai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingWakeStart = false
    private val chat = mutableStateListOf(ChatMessage("assistant", "Hello! I'm Ntsako AI. Tap the microphone, type a message, or enable Hey Ntsako wake listening."))
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted && pendingWakeStart) startWakeService()
        else if (micGranted) listenOnce()
        else Toast.makeText(this, "Microphone permission is required for voice features.", Toast.LENGTH_LONG).show()
        pendingWakeStart = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            AssistantScreen(
                messages = chat,
                onListen = { requestMicAndListen() },
                onSend = { handleCommand(it) },
                onClear = { chat.clear() },
                onWakeOn = { requestWakePermissionAndStart() },
                onWakeOff = { stopService(Intent(this, WakeWordService::class.java)) }
            )
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) tts?.language = Locale("en", "ZA")
    }

    private fun requestMicAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingWakeStart = false
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            return
        }
        listenOnce()
    }

    private fun requestWakePermissionAndStart() {
        val missing = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            missing.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        if (missing.isNotEmpty()) {
            pendingWakeStart = true
            permissionLauncher.launch(missing.toTypedArray())
        } else startWakeService()
    }

    private fun startWakeService() {
        try {
            ContextCompat.startForegroundService(this, Intent(this, WakeWordService::class.java))
            Toast.makeText(this, "Hey Ntsako listening is enabled. A persistent notification will be shown.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Android could not start wake listening: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun listenOnce() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Install or enable a speech recognition service on Android.", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-ZA")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Ntsako AI")
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, 101)
    }

    @Deprecated("Android speech prompt compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 101 && resultCode == Activity.RESULT_OK) {
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { handleCommand(it) }
        }
    }

    private fun handleCommand(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        chat.add(ChatMessage("you", input))
        val lower = input.lowercase(Locale.getDefault())
        val answer = when {
            "time" in lower -> "The time is " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            "date" in lower || "day is it" in lower -> "Today is " + SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
            lower.startsWith("search ") -> {
                val q = input.substringAfter("search ").trim()
                openUrl("https://www.google.com/search?q=" + android.net.Uri.encode(q))
                "Here are the search results for $q."
            }
            "open youtube" in lower -> { openUrl("https://www.youtube.com"); "Opening YouTube." }
            "open google" in lower -> { openUrl("https://www.google.com"); "Opening Google." }
            lower == "hi" || lower.contains("hello") -> "Hello! What can I do for you?"
            "your name" in lower -> "I'm Ntsako AI, your Android voice assistant."
            "thank" in lower -> "You're welcome. I'm here whenever you need me."
            else -> "I heard you say: $input. I can tell the time and date, open Google or YouTube, and search the web. Rich AI conversations can be added through a secure backend."
        }
        chat.add(ChatMessage("assistant", answer))
        if (ttsReady) tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "ntsako_reply")
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "No app available to open this link.", Toast.LENGTH_SHORT).show() }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

data class ChatMessage(val role: String, val text: String)

@Composable
fun AssistantScreen(
    messages: List<ChatMessage>,
    onListen: () -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onWakeOn: () -> Unit,
    onWakeOff: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val navy = Color(0xFF080D1B)
    val cyan = Color(0xFF57D7F2)
    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = navy) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("NTSAKO AI", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("YOUR ANDROID VOICE ASSISTANT", color = cyan, fontSize = 10.sp, letterSpacing = 1.sp)
                    }
                    IconButton(onClick = onClear) { Icon(Icons.Default.Delete, contentDescription = "Clear chat", tint = Color.LightGray) }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onWakeOn, modifier = Modifier.weight(1f)) { Text("Enable Hey Ntsako", fontSize = 11.sp) }
                    OutlinedButton(onClick = onWakeOff, modifier = Modifier.weight(1f)) { Text("Disable wake", fontSize = 11.sp) }
                }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF101A2E), RoundedCornerShape(22.dp)).padding(14.dp)) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(messages) { msg ->
                            val mine = msg.role == "you"
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                                Text(if (mine) "YOU" else "NTSAKO AI", color = if (mine) cyan else Color(0xFFB7A7FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(msg.text, color = Color.White, modifier = Modifier.widthIn(max = 290.dp).padding(top = 4.dp).background(if (mine) Color(0xFF173B54) else Color(0xFF202B42), RoundedCornerShape(14.dp)).padding(12.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = onListen, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = cyan), modifier = Modifier.size(82.dp).align(Alignment.CenterHorizontally)) {
                    Icon(Icons.Default.Mic, contentDescription = "Tap to speak", tint = navy, modifier = Modifier.size(34.dp))
                }
                Text("TAP TO SPEAK", color = Color(0xFFB7C5D9), fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 7.dp))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = draft, onValueChange = { draft = it }, placeholder = { Text("Ask Ntsako AI...", color = Color.Gray) }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF34445D)))
                    IconButton(onClick = { if (draft.isNotBlank()) { onSend(draft); draft = "" } }) { Icon(Icons.Default.Send, contentDescription = "Send", tint = cyan) }
                }
            }
        }
    }
}
