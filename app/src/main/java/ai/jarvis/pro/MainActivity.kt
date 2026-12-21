package ai.jarvis.pro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

private val Night = Color(0xFF050914)
private val Panel = Color(0xFF0B1728)
private val Cyan = Color(0xFF22D3EE)
private val Purple = Color(0xFFB34CFF)
private val Muted = Color(0xFF9BB0C8)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var onSpeechResult: ((String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            JarvisScreen(
                onSpeak = { speak(it) },
                onListen = { callback -> startListening(callback) },
                onPermissionNeeded = { requestAudioPermission() }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun requestAudioPermission() {
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1001)
    }

    private fun startListening(callback: (String) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            onSpeechResult = callback
            requestAudioPermission()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            callback("Speech recognition is not available on this device.")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { callback("I couldn't hear that. Please try again.") }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                callback(words?.firstOrNull().orEmpty())
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer?.startListening(intent)
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

private data class ChatLine(val fromJarvis: Boolean, val text: String)

@Composable
private fun JarvisScreen(
    onSpeak: (String) -> Unit,
    onListen: ((String) -> Unit) -> Unit,
    onPermissionNeeded: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(ChatLine(true, "Good day. I am JARVIS PRO. How may I assist you?"))
    }

    fun submit(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        messages.add(ChatLine(false, clean))
        val reply = when {
            clean.contains("time", true) -> "I can help with reminders and time tools. The full utility module is coming next."
            clean.contains("hello", true) || clean.contains("salam", true) -> "Hello! I am online and ready."
            clean.contains("help", true) -> "Try voice input, chat, or open Tools. More assistant modules will be added in upcoming builds."
            else -> "I received: $clean. The current build is the offline starter; connect an AI provider in a future secure setup to enable intelligent answers."
        }
        messages.add(ChatLine(true, reply))
        onSpeak(reply)
        input = ""
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Cyan, secondary = Purple,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            Modifier.fillMaxSize().background(Night).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("JARVIS PRO", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    Text("YOUR PERSONAL AI ASSISTANT", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                IconButton(onClick = { showTools = !showTools }) {
                    Icon(Icons.Default.Settings, contentDescription = "Tools and settings", tint = Cyan)
                }
            }
            Spacer(Modifier.height(14.dp))
            Card(
                Modifier.fillMaxWidth().height(188.dp),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(24.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(112.dp).background(
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(Purple, Color(0xFF3B164F), Night)),
                                shape = CircleShape
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("J", color = Color.White, fontSize = 58.sp, fontWeight = FontWeight.Thin)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(if (listening) "LISTENING..." else "READY • TAP MIC TO SPEAK", color = Cyan, fontSize = 11.sp)
                    }
                }
            }
            if (showTools) {
                Spacer(Modifier.height(10.dp))
                Text("TOOLS & STUDIO", color = Cyan, fontWeight = FontWeight.Bold)
                Text("Voice • Chat • Browser • Automation • Memory • Themes • Coding", color = Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile("VOICE", "Speech input", Modifier.weight(1f))
                QuickTile("MEMORY", "Local chat", Modifier.weight(1f))
                QuickTile("TOOLS", "More modules", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text("CONVERSATION", Modifier.fillMaxWidth(), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { item ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement =
                        if (item.fromJarvis) Arrangement.Start else Arrangement.End) {
                        Surface(
                            color = if (item.fromJarvis) Panel else Color(0xFF123348),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Text(item.text, Modifier.padding(12.dp), color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(28.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.weight(1f).padding(10.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    decorationBox = { inner ->
                        if (input.isEmpty()) Text("Ask JARVIS...", color = Muted, fontSize = 14.sp)
                        inner()
                    }
                )
                IconButton(onClick = {
                    listening = true
                    onListen { result ->
                        input = result
                        listening = false
                        if (result.isNotBlank()) submit(result)
                    }
                }) { Icon(Icons.Default.Mic, contentDescription = "Speak", tint = Cyan) }
                IconButton(onClick = { submit(input) }) {
                    Icon(Icons.Default.Send, contentDescription = "Send", tint = Purple)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("JUST SPEAK • JARVIS LISTENS", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun QuickTile(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = Panel, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text(subtitle, color = Muted, fontSize = 9.sp)
        }
    }
}
