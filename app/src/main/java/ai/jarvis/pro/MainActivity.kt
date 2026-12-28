package ai.jarvis.pro

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.widget.EditText
import android.text.InputType
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.app.SearchManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.media.MediaPlayer
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.Manifest.permission.RECORD_AUDIO
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.util.concurrent.Executors
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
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

private data class ChatLine(val fromJarvis: Boolean, val text: String)
private data class ExpenseLine(val title: String, val amount: Double, val category: String, val createdAt: Long)
private data class NoteLine(val title: String, val body: String, val createdAt: Long)
private data class CodeSnippet(val title: String, val language: String, val code: String, val updatedAt: Long)
private data class ReminderLine(val id: Int, val title: String, val triggerAt: Long)
private data class JarvisTool(val title: String, val detail: String, val action: String)

private val toolGroups = listOf(
    "VOICE & AI" to listOf(
        JarvisTool("Voice chat", "Speak to JARVIS", "voice"),
        JarvisTool("Text chat", "Conversation screen", "chat"),
        JarvisTool("Speech output", "Read replies aloud", "tts"),
        JarvisTool("Language", "Android language settings", "language"),
        JarvisTool("AI provider setup", "Provider setup guide", "ai_setup"),
        JarvisTool("TikTok LIVE Assistant", "Host coach + comment reply drafts", "tiktok_live_assistant"),
        JarvisTool("TikTok Settings Autopilot", "Explain settings and apply safe screen steps", "tiktok_settings_assistant"),
        JarvisTool("Screen Agent", "Read screen, click, type, swipe and scroll", "screen_agent"),
        JarvisTool("Joyride Live Voice", "Start or stop free Gemini Live voice session (10-minute limit)", "joyride_live"),
        JarvisTool("Joyride microphone mute", "Mute or resume live microphone upload", "joyride_mute"),
        JarvisTool("Joyride speaker mute", "Mute or resume JARVIS voice output independently", "joyride_speaker_mute"),
        JarvisTool("Joyride audio route", "Switch between phone speaker and earpiece/headset", "joyride_audio_route"),
        JarvisTool("Joyride reconnect", "Restart the live connection after a network interruption", "joyride_reconnect"),
        JarvisTool("Joyride session status", "Check live connection, mic, speaker and screen-share state", "joyride_status"),
        JarvisTool("Joyride live screen share", "Share screen frames with active Live session (1 FPS)", "joyride_screen_share"),
        JarvisTool("JARVIS Quick Settings tile", "Add the JARVIS shortcut from Android tile editor", "joyride_tile_help"),
        JarvisTool("Joyride controls", "Enable JARVIS navigation accessibility", "joyride"),
        JarvisTool("Joyride: Back", "Perform Android Back action", "joyride_back"),
        JarvisTool("Joyride: Home", "Go to Android Home", "joyride_home"),
        JarvisTool("Joyride: Notifications", "Open notification shade", "joyride_notifications"),
        JarvisTool("Joyride: Quick Settings", "Open Android Quick Settings", "joyride_quick_settings")
    ),
    "AUTOMATION" to listOf(
        JarvisTool("Web search", "Search the internet", "search"),
        JarvisTool("Open browser", "Open a website", "browser"),
        JarvisTool("WhatsApp", "Open WhatsApp", "whatsapp"),
        JarvisTool("Send message", "Open SMS composer", "sms"),
        JarvisTool("Phone dialer", "Place a call with confirmation", "dial"),
        JarvisTool("Call assistant setup", "Request default phone app role", "call_role"),
        JarvisTool("YouTube", "Open YouTube", "youtube"),
        JarvisTool("Email", "Open email app", "email"),
        JarvisTool("Calendar", "Create a calendar event", "calendar"),
        JarvisTool("Maps & GPS", "Open map search", "maps")
    ),
    "POWER FEATURES" to listOf(
        JarvisTool("Set alarm", "Create an alarm", "alarm"),
        JarvisTool("Set timer", "Start a timer", "timer"),
        JarvisTool("Camera", "Open camera app", "camera"),
        JarvisTool("QR / barcode", "Open visual search scanner", "qr"),
        JarvisTool("Share", "Share text or links", "share"),
        JarvisTool("Wi-Fi settings", "Manage network connection", "wifi"),
        JarvisTool("App settings", "Manage JARVIS permissions", "app_settings"),
        JarvisTool("Location settings", "Manage location access", "location"),
        JarvisTool("Ask about screen", "Share one screen snapshot with your chosen AI", "screen"),
        JarvisTool("Calculator", "Open calculator app", "calculator")
    ),
    "TOOLS & STUDIO" to listOf(
        JarvisTool("Coding studio", "Code notes and editor roadmap", "coding"),
        JarvisTool("Terminal", "Safe command reference", "terminal"),
        JarvisTool("AI memory", "Local conversation memory", "memory"),
        JarvisTool("Reminders", "Create a calendar reminder", "reminder"),
        JarvisTool("Weather", "Search current local weather", "weather"),
        JarvisTool("Translator", "Open online translation", "translate"),
        JarvisTool("Expense tracker", "Open local expense notes", "expenses"),
        JarvisTool("Notes", "Create and manage private notes", "notes"),
        JarvisTool("Themes", "Change JARVIS appearance", "themes")
    )
)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    companion object { const val EXTRA_WIDGET_ACTION = "ai.jarvis.pro.EXTRA_JOYRIDE_WIDGET_ACTION" }
    private var recognizer: SpeechRecognizer? = null
    private var joyrideLive: JoyrideLiveSession? = null
    private var pendingJoyrideLiveStart = false
    @Volatile private var pendingScreenShareConsent = false
    @Volatile private var pendingScreenConsent = false
    @Volatile private var joyrideScreenSharing = false
    @Volatile private var screenFrameErrorReported = false
    @Volatile private var screenSharePromptSent = false
    private var tts: TextToSpeech? = null
    private val voiceExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var pendingScreenQuestion = "Please describe and explain what is visible on my phone screen. Reply in the user language."
    private val screenCaptureReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == JoyrideScreenCaptureService.ACTION_STOPPED) {
                val wasSharing = joyrideScreenSharing
                joyrideScreenSharing = false
                screenSharePromptSent = false
                if (wasSharing) speakWithPreferredVoice("Live screen sharing band ho gayi hai.")
                return
            }
            val image = intent.getByteArrayExtra(JoyrideScreenCaptureService.EXTRA_JPEG)
            if (image == null || image.isEmpty()) {
                speakWithPreferredVoice("Screen capture nahi ho saka. Dobara koshish karein.")
            } else if (joyrideScreenSharing) {
                val sent = joyrideLive?.sendScreenFrame(image,
                    "Describe the current screen and help with what the user is doing.",
                    includeQuestion = !screenSharePromptSent) == true
                if (sent) screenSharePromptSent = true
                if (!sent && !screenFrameErrorReported) {
                    screenFrameErrorReported = true
                    speakWithPreferredVoice("Live screen frame send nahi ho saka. Screen sharing stop kar di gayi hai.")
                    stopJoyrideScreenShare()
                }
            } else if (joyrideLive?.sendScreenFrame(image, pendingScreenQuestion) == true) {
                speakWithPreferredVoice("Aapki ijazat se screen ka aik frame live JARVIS session ko bhej diya gaya hai.")
            } else {
                askAiWithImage(pendingScreenQuestion, image) { answer ->
                    speakWithPreferredVoice(answer)
                }
            }
        }
    }
    private val nawaTts by lazy { NawaOfflineTts(applicationContext) }
    @Volatile private var nawaInitialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(this, screenCaptureReceiver, IntentFilter().apply {
            addAction(JoyrideScreenCaptureService.ACTION_RESULT)
            addAction(JoyrideScreenCaptureService.ACTION_STOPPED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        tts = TextToSpeech(this, this)
        setContent {
            JarvisScreen(
                onSpeak = { speakWithPreferredVoice(it) },
                nawaEnabled = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getBoolean("nawa_enabled", false),
                nawaSpeaker = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("nawa_speaker", "female").orEmpty(),
                onNawaEnabledChange = { enabled -> getSharedPreferences("jarvis_voice", MODE_PRIVATE).edit().putBoolean("nawa_enabled", enabled).apply() },
                onNawaSpeakerChange = { speaker -> getSharedPreferences("jarvis_voice", MODE_PRIVATE).edit().putString("nawa_speaker", speaker).apply() },
                savedMessages = loadSavedMessages(),
                savedExpenses = loadSavedExpenses(),
                savedNotes = loadSavedNotes(),
                savedSnippets = loadSavedSnippets(),
                savedReminders = loadSavedReminders(),
                onRefreshReminders = { loadSavedReminders() },
                onSaveReminders = { saveReminders(it) },
                onCancelReminder = { id -> ReminderReceiver.cancel(this, id) },
                onSaveSnippets = { saveSnippets(it) },
                onSaveExpenses = { saveExpenses(it) },
                onSaveNotes = { saveNotes(it) },
                onSaveMessages = { saveMessages(it) },
                onClearMessages = { saveMessages(emptyList()) },
                onAskAi = { prompt, result -> askAi(prompt, result) },
                elevenLabsKey = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("elevenlabs_api_key", "").orEmpty(),
                onElevenLabsKeyChange = { key -> getSharedPreferences("jarvis_voice", MODE_PRIVATE).edit().putString("elevenlabs_api_key", key.trim()).apply() },
                providerApiKeys = listOf("Gemini", "Groq", "OpenRouter", "DeepSeek", "Hugging Face").associateWith { provider ->
                    getSharedPreferences("jarvis_ai", MODE_PRIVATE).getString("key_$provider", "").orEmpty()
                },
                onProviderKeyChange = { provider, key ->
                    getSharedPreferences("jarvis_ai", MODE_PRIVATE).edit().putString("key_$provider", key.trim()).apply()
                },
                initialPreferredProvider = getSharedPreferences("jarvis_ai", MODE_PRIVATE).getString("selected_provider", "Auto").orEmpty(),
                onPreferredProviderChange = { provider -> getSharedPreferences("jarvis_ai", MODE_PRIVATE).edit().putString("selected_provider", provider).apply() },
                initialVoiceLanguage = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("recognition_language", "ur-PK").orEmpty(),
                onVoiceLanguageChange = { language -> getSharedPreferences("jarvis_voice", MODE_PRIVATE).edit().putString("recognition_language", language).apply() },
                onListen = { language, callback -> startListening(language, callback) },
                onTool = { action -> runTool(action) },
                onScheduleReminder = { id, title, triggerAt ->
                    if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2027)
                    }
                    ReminderReceiver.scheduleAt(this, id, title, triggerAt)
                },
                callAssistantEnabled = getSharedPreferences("jarvis_call_assistant", MODE_PRIVATE).getBoolean("speaker_route_enabled", false),
                onCallAssistantChange = { enabled -> getSharedPreferences("jarvis_call_assistant", MODE_PRIVATE).edit().putBoolean("speaker_route_enabled", enabled).apply() },
                initialTheme = getSharedPreferences("jarvis_settings", MODE_PRIVATE).getString("theme", "Neon").orEmpty(),
                onThemeChange = { theme -> getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit().putString("theme", theme).apply() }
            )
        }
        window.decorView.post { handleJoyrideLaunchIntent(intent) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        window.decorView.post { handleJoyrideLaunchIntent(intent) }
    }

    private fun handleJoyrideLaunchIntent(launchIntent: Intent?) {
        val action = launchIntent?.getStringExtra(EXTRA_WIDGET_ACTION) ?: return
        launchIntent.removeExtra(EXTRA_WIDGET_ACTION)
        if (action == "live") runTool("joyride_live")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.getDefault()
        }
    }

    private fun loadSavedMessages(): List<ChatLine> {
        val raw = getSharedPreferences("jarvis_memory", MODE_PRIVATE).getString("chat_history", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                ChatLine(item.optBoolean("jarvis"), item.optString("text"))
            }.takeLast(50)
        } catch (_: Exception) { emptyList() }
    }

    private fun loadSavedExpenses(): List<ExpenseLine> {
        val raw = getSharedPreferences("jarvis_expenses", MODE_PRIVATE).getString("items", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                ExpenseLine(item.optString("title"), item.optDouble("amount"), item.optString("category"), item.optLong("createdAt"))
            }.takeLast(300)
        } catch (_: Exception) { emptyList() }
    }

    private fun loadSavedNotes(): List<NoteLine> {
        val raw = getSharedPreferences("jarvis_notes", MODE_PRIVATE).getString("items", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                NoteLine(item.optString("title"), item.optString("body"), item.optLong("createdAt"))
            }.takeLast(500)
        } catch (_: Exception) { emptyList() }
    }

    private fun loadSavedSnippets(): List<CodeSnippet> {
        val raw = getSharedPreferences("jarvis_code_snippets", MODE_PRIVATE).getString("items", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                CodeSnippet(item.optString("title"), item.optString("language", "Text"), item.optString("code"), item.optLong("updatedAt"))
            }.takeLast(200)
        } catch (_: Exception) { emptyList() }
    }

    private fun loadSavedReminders(): List<ReminderLine> {
        val raw = getSharedPreferences("jarvis_reminders", MODE_PRIVATE).getString("items", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                ReminderLine(item.optInt("id"), item.optString("title"), item.optLong("triggerAt"))
            }.filter { it.triggerAt > System.currentTimeMillis() }
        } catch (_: Exception) { emptyList() }
    }

    private fun saveReminders(items: List<ReminderLine>) {
        val array = org.json.JSONArray()
        items.filter { it.triggerAt > System.currentTimeMillis() }.take(100).forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title).put("triggerAt", item.triggerAt))
        }
        getSharedPreferences("jarvis_reminders", MODE_PRIVATE).edit().putString("items", array.toString()).apply()
    }

    private fun saveSnippets(items: List<CodeSnippet>) {
        val array = org.json.JSONArray()
        items.takeLast(200).forEach { item ->
            array.put(JSONObject().put("title", item.title).put("language", item.language).put("code", item.code).put("updatedAt", item.updatedAt))
        }
        getSharedPreferences("jarvis_code_snippets", MODE_PRIVATE).edit().putString("items", array.toString()).apply()
    }

    private fun saveNotes(items: List<NoteLine>) {
        val array = org.json.JSONArray()
        items.takeLast(500).forEach { item ->
            array.put(JSONObject().put("title", item.title).put("body", item.body).put("createdAt", item.createdAt))
        }
        getSharedPreferences("jarvis_notes", MODE_PRIVATE).edit().putString("items", array.toString()).apply()
    }

    private fun saveExpenses(items: List<ExpenseLine>) {
        val array = org.json.JSONArray()
        items.takeLast(300).forEach { item ->
            array.put(JSONObject().put("title", item.title).put("amount", item.amount).put("category", item.category).put("createdAt", item.createdAt))
        }
        getSharedPreferences("jarvis_expenses", MODE_PRIVATE).edit().putString("items", array.toString()).apply()
    }

    private fun saveMessages(lines: List<ChatLine>) {
        val array = org.json.JSONArray()
        lines.takeLast(50).forEach { line ->
            array.put(JSONObject().put("jarvis", line.fromJarvis).put("text", line.text))
        }
        getSharedPreferences("jarvis_memory", MODE_PRIVATE).edit().putString("chat_history", array.toString()).apply()
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun speakWithPreferredVoice(text: String) {
        val prefs = getSharedPreferences("jarvis_voice", MODE_PRIVATE)
        val enabled = prefs.getBoolean("nawa_enabled", false)
        val hasUrduScript = text.any { it.code in 0x0600..0x06FF }
        if (!enabled || !hasUrduScript) {
            speakWithElevenLabs(text)
            return
        }
        val speaker = prefs.getString("nawa_speaker", "female").orEmpty()
        voiceExecutor.execute {
            try {
                nawaInitialized = true
                val audio = nawaTts.synthesize(text, if (speaker == "male") "male" else "female")
                if (audio.isEmpty()) throw IllegalStateException("Nawa returned empty audio")
                val pcm = ShortArray(audio.size) { i -> (audio[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
                val minBuffer = AudioTrack.getMinBufferSize(22050, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(22050).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(maxOf(pcm.size * 2, minBuffer))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep((pcm.size * 1000L / 22050L) + 250L)
                } finally {
                    track.stop()
                    track.release()
                }
            } catch (_: Exception) {
                runOnUiThread { speakWithElevenLabs(text) }
            }
        }
    }

    private fun speakWithElevenLabs(text: String) {
        val key = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("elevenlabs_api_key", "").orEmpty()
        if (key.isBlank()) { speak(text); return }
        voiceExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                val voiceId = "21m00Tcm4TlvDq8ikWAM"
                connection = (URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId?output_format=mp3_44100_128").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    doOutput = true
                    setRequestProperty("xi-api-key", key)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "audio/mpeg")
                }
                val body = JSONObject().put("text", text).put("model_id", "eleven_turbo_v2_5")
                    .put("voice_settings", JSONObject().put("stability", 0.5).put("similarity_boost", 0.75)).toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (connection.responseCode !in 200..299) throw IllegalStateException("ElevenLabs HTTP ${connection.responseCode}")
                val audio = File(cacheDir, "jarvis_elevenlabs_reply.mp3")
                connection.inputStream.use { input -> audio.outputStream().use { output -> input.copyTo(output) } }
                runOnUiThread {
                    try {
                        MediaPlayer().apply {
                            setDataSource(audio.absolutePath)
                            setOnPreparedListener { it.start() }
                            setOnCompletionListener { it.release(); audio.delete() }
                            setOnErrorListener { player, _, _ -> player.release(); audio.delete(); speak(text); true }
                            prepareAsync()
                        }
                    } catch (_: Exception) { speak(text) }
                }
            } catch (_: Exception) {
                runOnUiThread { speak(text) }
            } finally { connection?.disconnect() }
        }
    }

    private fun askAi(prompt: String, callback: (String) -> Unit) {
        val prefs = getSharedPreferences("jarvis_ai", MODE_PRIVATE)
        val providers = listOf(
            Triple("Gemini", "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent", "gemini"),
            Triple("Groq", "https://api.groq.com/openai/v1/chat/completions", "openai"),
            Triple("OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "openai"),
            Triple("DeepSeek", "https://api.deepseek.com/chat/completions", "openai"),
            Triple("Hugging Face", "https://router.huggingface.co/v1/chat/completions", "openai")
        )
        val preferred = prefs.getString("selected_provider", "Auto").orEmpty()
        val orderedProviders = if (preferred == "Auto") providers else providers.sortedBy { if (it.first == preferred) 0 else 1 }
        val available = orderedProviders.mapNotNull { p ->
            val key = prefs.getString("key_${p.first}", "").orEmpty()
            if (key.isBlank()) null else Triple(p, key, p.first)
        }
        if (available.isEmpty()) {
            callback("AI key missing hai. Settings mein kisi AI provider ki API key save karein.")
            return
        }
        voiceExecutor.execute {
            var answer: String? = null
            val failures = mutableListOf<String>()
            for ((provider, key, name) in available) {
                var connection: HttpURLConnection? = null
                try {
                    val (config, mode) = provider
                    val requestUrl = if (mode == "gemini") URL(config + "?key=" + Uri.encode(key)) else URL(config)
                    connection = (requestUrl.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"; connectTimeout = 15000; readTimeout = 45000; doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        if (mode == "openai") setRequestProperty("Authorization", "Bearer $key")
                    }
                    val body = if (mode == "gemini") {
                        JSONObject().put("contents", org.json.JSONArray().put(JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt)))))
                            .put("generationConfig", JSONObject().put("temperature", 0.7).put("maxOutputTokens", 700)).toString()
                    } else {
                        val model = when (name) {
                            "Groq" -> "llama-3.3-70b-versatile"
                            "OpenRouter" -> "openrouter/auto"
                            "DeepSeek" -> "deepseek-chat"
                            else -> "Qwen/Qwen2.5-7B-Instruct"
                        }
                        JSONObject().put("model", model)
                            .put("messages", org.json.JSONArray()
                                .put(JSONObject().put("role", "system").put("content", "You are JARVIS, a helpful assistant. Reply in the user's language, including Urdu or Roman Urdu when appropriate."))
                                .put(JSONObject().put("role", "user").put("content", prompt)))
                            .put("temperature", 0.7).put("max_tokens", 700).toString()
                    }
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) throw IllegalStateException("HTTP $code")
                    val json = JSONObject(response)
                    val text = if (mode == "gemini") {
                        json.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")
                            ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
                    } else {
                        json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
                    }
                    if (text.isNotBlank()) { answer = text.trim(); break }
                    throw IllegalStateException("Empty response")
                } catch (e: Exception) {
                    failures.add("$name: ${e.message ?: "request failed"}")
                } finally { connection?.disconnect() }
            }
            runOnUiThread { callback(answer ?: "AI response nahi mila. " + failures.joinToString(" | ")) }
        }
    }

    private fun askAiWithImage(prompt: String, jpeg: ByteArray, callback: (String) -> Unit) {
        val key = getSharedPreferences("jarvis_ai", MODE_PRIVATE).getString("key_Gemini", "").orEmpty()
        if (key.isBlank()) {
            callback("Screen samajhne ke liye Settings mein Gemini API key add karein. Aapki screen capture hui hai, lekin image AI ko nahi bheji gayi.")
            return
        }
        voiceExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + Uri.encode(key))
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 45000; doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val parts = org.json.JSONArray()
                    .put(JSONObject().put("text", prompt))
                    .put(JSONObject().put("inline_data", JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP))))
                val body = JSONObject().put("contents", org.json.JSONArray().put(JSONObject().put("parts", parts)))
                    .put("generationConfig", JSONObject().put("temperature", 0.4).put("maxOutputTokens", 700)).toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException("Gemini HTTP $code")
                val answer = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")
                    ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
                if (answer.isBlank()) throw IllegalStateException("Empty vision response")
                runOnUiThread { callback(answer.trim()) }
            } catch (e: Exception) {
                runOnUiThread { callback("Screen AI analysis failed: ${e.message ?: "request error"}") }
            } finally { connection?.disconnect() }
        }
    }

    private fun startListening(language: String, callback: (String) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1001)
            callback("Microphone permission is required. Allow it and tap the microphone again.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            callback("Speech recognition is not available on this device.")
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { callback("I couldn't hear that. Please try again.") }
            override fun onResults(results: Bundle?) {
                callback(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty())
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            if (language != "auto") { putExtra(RecognizerIntent.EXTRA_LANGUAGE, language); putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language) }
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, language != "auto")
        }
        recognizer?.startListening(intent)
    }

    private fun openIntent(intent: Intent, fallback: Intent? = null) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            if (fallback != null) {
                try { startActivity(fallback) } catch (_: Exception) { speak("This feature is not available on this device.") }
            } else speak("This feature is not available on this device.")
        }
    }

    private fun runTool(action: String) {
        when (action) {
            "search", "weather" -> {
                val query = if (action == "weather") "weather near me" else "Search with JARVIS"
                openIntent(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query),
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
            }
            "browser" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
            "whatsapp" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/")))
            "sms" -> openIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
            "dial" -> openIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:")))
            "youtube" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")))
            "email" -> openIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")))
            "calendar", "reminder" -> openIntent(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, "JARVIS reminder"))
            "maps", "location" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode("near me"))),
                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            "alarm" -> openIntent(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI, false))
            "timer" -> openIntent(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, 300).putExtra(AlarmClock.EXTRA_SKIP_UI, false))
            "camera", "qr" -> openIntent(Intent("android.media.action.IMAGE_CAPTURE"),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/")))
            "share" -> openIntent(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Shared from JARVIS PRO"), "Share with"))
            "wifi" -> openIntent(Intent(Settings.ACTION_WIFI_SETTINGS))
            "app_settings" -> openIntent(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            "joyride_mute" -> {
                val session = joyrideLive
                if (session?.isRunning() == true) {
                    val nextMuted = !session.isMuted()
                    session.setMuted(nextMuted)
                } else speakWithPreferredVoice("Pehle Joyride Live Voice session start karein.")
            }
            "joyride_speaker_mute" -> {
                val session = joyrideLive
                if (session?.isRunning() == true) session.setPlaybackMuted(!session.isPlaybackMuted())
                else speakWithPreferredVoice("Pehle Joyride Live Voice session start karein.")
            }
            "joyride_audio_route" -> {
                val session = joyrideLive
                if (session?.isRunning() == true) session.setSpeakerphone(!session.isSpeakerphoneOn())
                else speakWithPreferredVoice("Pehle Joyride Live Voice session start karein.")
            }
            "joyride_reconnect" -> {
                if (joyrideLive?.isRunning() == true) {
                    speakWithPreferredVoice("JARVIS Live connection dobara shuru kar raha hai. Microphone stream reconnect ke baad chalegi.")
                    startJoyrideLiveSession()
                } else speakWithPreferredVoice("Koi active Live session nahi. Pehle Joyride Live Voice start karein.")
            }
            "joyride_status" -> {
                val session = joyrideLive
                val liveState = when {
                    session?.isRunning() != true -> "Live voice band hai."
                    !session.isReady() -> "Live voice connection abhi connect ho rahi hai."
                    else -> "Live voice connected hai."
                }
                val micState = if (session?.isMuted() == true) "Microphone muted hai." else "Microphone unmuted hai."
                val speakerState = if (session?.isPlaybackMuted() == true) "Speaker muted hai." else "Speaker unmuted hai."
                val routeState = if (session?.isSpeakerphoneOn() == true) "Phone loudspeaker selected hai." else "Earpiece ya connected headset selected hai."
                val screenState = if (joyrideScreenSharing) "Screen sharing on hai." else "Screen sharing off hai."
                speakWithPreferredVoice(liveState + " " + micState + " " + speakerState + " " + routeState + " " + screenState)
            }
            "joyride_tile_help" -> speakWithPreferredVoice("Android Quick Settings panel ko neeche khol kar Edit dabayein, phir available tiles mein JARVIS PRO add karein.")
            "joyride_screen_share" -> toggleJoyrideScreenShare()
            "joyride_live" -> {
                if (joyrideLive?.isRunning() == true) {
                    joyrideLive?.stop()
                    joyrideLive = null
                    speakWithPreferredVoice("JARVIS Live session band kar di gayi hai. Microphone aur network stream stop ho gaye.")
                } else {
                    val key = getSharedPreferences("jarvis_ai", MODE_PRIVATE).getString("key_Gemini", "").orEmpty()
                    if (key.isBlank()) {
                        speakWithPreferredVoice("Live voice ke liye Settings mein Gemini API key add karein. Free tier par Gemini 4 Live use hoga.")
                    } else {
                        AlertDialog.Builder(this)
                            .setTitle("JARVIS — Live Voice")
                            .setMessage("Live session mein microphone ka audio real time Gemini 4 Live ko bheja jayega aur jawab speaker par chalega. Screen share is se alag hai; screen dekhne ke liye Ask about screen use karein. Session sirf aap Start dabane par chalega. Bystanders ki raza mandi lein.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Start") { _, _ ->
                                if (ContextCompat.checkSelfPermission(this, RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                    pendingJoyrideLiveStart = true
                                    requestPermissions(arrayOf(RECORD_AUDIO), 4411)
                                } else startJoyrideLiveSession()
                            }
                            .show()
                    }
                }
            }
            "screen" -> {
                val questionInput = EditText(this).apply {
                    setText("Please describe and explain what is visible on my phone screen. Reply in the user language.")
                    hint = "Ask JARVIS about this screen"
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    minLines = 2
                    maxLines = 4
                }
                AlertDialog.Builder(this)
                    .setTitle("Joyride — Ask about screen")
                    .setMessage("Aik screenshot capture hoga. Android ki screen-sharing permission alag se confirm karni hogi. Image sirf configured Gemini API ko analysis ke liye bheji jayegi.")
                    .setView(questionInput)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Continue") { _, _ ->
                        pendingScreenConsent = true
                        pendingScreenQuestion = questionInput.text.toString().trim().ifBlank {
                            "Please describe and explain what is visible on my phone screen. Reply in the user language."
                        }
                        val manager = getSystemService(MediaProjectionManager::class.java)
                        startActivityForResult(manager.createScreenCaptureIntent(), 4410)
                    }
                    .show()
            }
            "calculator" -> openIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR))
            "language" -> openIntent(Intent(Settings.ACTION_LOCALE_SETTINGS))
            "translate" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://translate.google.com")))
            "ai_setup" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Ashfaq61/JARVIS--PRO")))
            "joyride" -> {
                speak("Enable JARVIS Joyride Controls in Android Accessibility settings. JARVIS only uses navigation actions you request.")
                openIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            JoyrideControlsService.ACTION_BACK,
            JoyrideControlsService.ACTION_HOME,
            JoyrideControlsService.ACTION_NOTIFICATIONS,
            JoyrideControlsService.ACTION_QUICK_SETTINGS -> {
                if (!JoyrideControlsService.perform(action)) {
                    speak("Joyride Controls is not enabled. Opening Accessibility settings.")
                    openIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
            "call_role" -> { if (android.os.Build.VERSION.SDK_INT >= 29) { val manager = getSystemService(RoleManager::class.java); if (manager.isRoleAvailable(RoleManager.ROLE_DIALER) && !manager.isRoleHeld(RoleManager.ROLE_DIALER)) startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_DIALER), 2026) else speak("JARVIS is already the default phone app, or this role is unavailable.") } else openIntent(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
            "coding" -> speak("Open Coding Studio from the Tools menu to write and save code snippets.")
            "terminal" -> speak("Safe terminal is not enabled. JARVIS will not execute shell commands on your phone.")
            "memory" -> speak("The last 50 chat messages are stored locally in app preferences. Cloud sync and encrypted storage are not enabled.")
            "expenses" -> speak("Opening your local expense tracker. Use the Tools menu to open Expenses.")
            "themes", "chat", "voice", "tts" -> speak("Open the relevant JARVIS section from the dashboard.")
            else -> speak("This module is not available yet.")
        }
    }

    private fun toggleJoyrideScreenShare() {
        if (joyrideScreenSharing) {
            stopJoyrideScreenShare()
            speakWithPreferredVoice("Live screen sharing band kar di gayi hai.")
            return
        }
        if (joyrideLive?.isRunning() != true) {
            speakWithPreferredVoice("Pehle Joyride Live Voice session start karein.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("JARVIS — Live screen share")
            .setMessage("Aapki ijazat ke baad JARVIS screen ka taqreeban aik frame per second Gemini Live ko bhejega. Screen par nazar aane wali private information bhi share ho sakti hai. Android ka screen-sharing prompt confirm karna zaroori hai. Stop karne ke liye yahi control dobara tap karein.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Share screen") { _, _ ->
                pendingScreenShareConsent = true
                screenFrameErrorReported = false
                screenSharePromptSent = false
                val manager = getSystemService(MediaProjectionManager::class.java)
                startActivityForResult(manager.createScreenCaptureIntent(), 4412)
            }
            .show()
    }

    private fun stopJoyrideScreenShare() {
        joyrideScreenSharing = false
        screenSharePromptSent = false
        try { stopService(Intent(this, JoyrideScreenCaptureService::class.java)) } catch (_: Exception) {}
    }

    private fun startJoyrideLiveSession() {
        val key = getSharedPreferences("jarvis_ai", MODE_PRIVATE).getString("key_Gemini", "").orEmpty()
        if (key.isBlank()) { speakWithPreferredVoice("Gemini API key missing hai."); return }
        joyrideLive?.stop()
        joyrideLive = JoyrideLiveSession(
            context = applicationContext,
            apiKey = key,
            onStatus = { status -> runOnUiThread { speakWithPreferredVoice(status) } }
        )
        joyrideLive?.start()
        speakWithPreferredVoice("JARVIS Live voice connect ho raha hai. Baat shuru karein. Band karne ke liye Joyride Live Voice dobara tap karein.")
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 4411) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            pendingJoyrideLiveStart = false
            if (granted) startJoyrideLiveSession()
            else speakWithPreferredVoice("Microphone permission nahi mili. Live voice start nahi hui.")
        }
    }

    @Deprecated("Deprecated in Android API; retained for MediaProjection consent result compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 4410 || requestCode == 4412) {
            pendingScreenShareConsent = false
            if (requestCode == 4410) pendingScreenConsent = false
            if (resultCode == Activity.RESULT_OK && data != null) {
                val serviceIntent = Intent(this, JoyrideScreenCaptureService::class.java)
                    .putExtra(JoyrideScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                    .putExtra(JoyrideScreenCaptureService.EXTRA_RESULT_DATA, data)
                    .putExtra(JoyrideScreenCaptureService.EXTRA_CONTINUOUS, requestCode == 4412)
                if (requestCode == 4412) joyrideScreenSharing = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ContextCompat.startForegroundService(this, serviceIntent)
                else startService(serviceIntent)
            } else {
                pendingScreenConsent = false
                speakWithPreferredVoice("Screen share permission cancel kar di gayi.")
            }
        }
    }

    override fun onStop() {
        // Privacy-first: microphone streaming ends whenever JARVIS leaves the foreground.
        if (!pendingScreenShareConsent && !pendingScreenConsent) {
            joyrideLive?.stop()
            joyrideLive = null
            stopJoyrideScreenShare()
        }
        super.onStop()
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenCaptureReceiver) } catch (_: Exception) {}
        recognizer?.destroy()
        joyrideLive?.stop()
        joyrideLive = null
        stopJoyrideScreenShare()
        tts?.shutdown()
        voiceExecutor.shutdownNow()
        if (nawaInitialized) nawaTts.close()
        super.onDestroy()
    }
}

@Composable
private fun JarvisScreen(
    onSpeak: (String) -> Unit,
    savedMessages: List<ChatLine>,
    savedExpenses: List<ExpenseLine>,
    savedNotes: List<NoteLine>,
    savedSnippets: List<CodeSnippet>,
    savedReminders: List<ReminderLine>,
    onRefreshReminders: () -> List<ReminderLine>,
    onSaveReminders: (List<ReminderLine>) -> Unit,
    onCancelReminder: (Int) -> Unit,
    onSaveSnippets: (List<CodeSnippet>) -> Unit,
    onSaveExpenses: (List<ExpenseLine>) -> Unit,
    onSaveNotes: (List<NoteLine>) -> Unit,
    onSaveMessages: (List<ChatLine>) -> Unit,
    onClearMessages: () -> Unit,
    onAskAi: (String, (String) -> Unit) -> Unit,
    elevenLabsKey: String,
    onElevenLabsKeyChange: (String) -> Unit,
    nawaEnabled: Boolean,
    nawaSpeaker: String,
    onNawaEnabledChange: (Boolean) -> Unit,
    onNawaSpeakerChange: (String) -> Unit,
    providerApiKeys: Map<String, String>,
    onProviderKeyChange: (String, String) -> Unit,
    initialPreferredProvider: String,
    onPreferredProviderChange: (String) -> Unit,
    initialVoiceLanguage: String,
    onVoiceLanguageChange: (String) -> Unit,
    onListen: (String, (String) -> Unit) -> Unit,
    onTool: (String) -> Unit,
    onScheduleReminder: (Int, String, Long) -> Unit,
    callAssistantEnabled: Boolean,
    onCallAssistantChange: (Boolean) -> Unit,
    initialTheme: String,
    onThemeChange: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var codeTitle by remember { mutableStateOf("") }
    var codeLanguage by remember { mutableStateOf("Kotlin") }
    var codeText by remember { mutableStateOf("") }
    val snippets = remember { mutableStateListOf<CodeSnippet>().apply { addAll(savedSnippets) } }
    var reminderTitle by remember { mutableStateOf("") }
    var reminderMinutes by remember { mutableStateOf("10") }
    var reminderStatus by remember { mutableStateOf("") }
    var reminderTriggerAt by remember { mutableStateOf<Long?>(null) }
    val reminderPickerContext = androidx.compose.ui.platform.LocalContext.current
    val reminders = remember { mutableStateListOf<ReminderLine>().apply { addAll(savedReminders) } }
    var showClearRemindersDialog by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    val notes = remember { mutableStateListOf<NoteLine>().apply { addAll(savedNotes) } }
    var expenseTitle by remember { mutableStateOf("") }
    var expenseAmount by remember { mutableStateOf("") }
    var expenseCategory by remember { mutableStateOf("General") }
    val expenses = remember { mutableStateListOf<ExpenseLine>().apply { addAll(savedExpenses) } }
    var page by remember { mutableStateOf("Home") }
    var themeName by remember { mutableStateOf(initialTheme) }
    var listening by remember { mutableStateOf(false) }
    var voiceLanguage by remember { mutableStateOf(initialVoiceLanguage) }
    var speakerRouteEnabled by remember { mutableStateOf(callAssistantEnabled) }
    var elevenKeyInput by remember { mutableStateOf(elevenLabsKey) }
    var nawaVoiceEnabled by remember { mutableStateOf(nawaEnabled) }
    var nawaVoiceSpeaker by remember { mutableStateOf(nawaSpeaker) }
    var providerKeys by remember { mutableStateOf(providerApiKeys) }
    var preferredProvider by remember { mutableStateOf(initialPreferredProvider) }
    val providerModels = mapOf("Gemini" to "gemini-2.5-flash", "Groq" to "llama-3.3-70b-versatile", "OpenRouter" to "openrouter/auto", "DeepSeek" to "deepseek-chat", "Hugging Face" to "auto (provider-routed)")
    val selectedProvider = if (preferredProvider != "Auto" && !providerKeys[preferredProvider].isNullOrBlank()) preferredProvider else listOf("Gemini", "Groq", "OpenRouter", "DeepSeek", "Hugging Face").firstOrNull { !providerKeys[it].isNullOrBlank() }
    val messages = remember { mutableStateListOf<ChatLine>().apply {
        addAll(savedMessages.ifEmpty { listOf(ChatLine(true, "Hello. I am JARVIS PRO. Tap the microphone or choose a tool.")) })
    } }
    fun addMessage(line: ChatLine) {
        messages.add(line)
        while (messages.size > 50) messages.removeAt(0)
        onSaveMessages(messages.toList())
    }
    val palette = when (themeName) {
        "Red" -> Color(0xFFFF4D64)
        "White" -> Color(0xFFE8F3FF)
        "Emerald" -> Color(0xFF39D98A)
        "Rose Gold" -> Color(0xFFE7A1B5)
        "Sunset" -> Color(0xFFFF9B54)
        else -> Cyan
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        addMessage(ChatLine(false, clean))
        val lower = clean.lowercase(Locale.getDefault())
        val command = when {
            "analyze screen" in lower || "read screen" in lower || "screen dekh" in lower || "what is on my screen" in lower -> "screen"
            "open youtube" in lower -> "youtube"
            "open whatsapp" in lower -> "whatsapp"
            "open browser" in lower || "internet" in lower -> "browser"
            "set alarm" in lower -> "alarm"
            "set timer" in lower || "timer" in lower -> "timer"
            "remind me" in lower || "reminder" in lower -> "reminder"
            "weather" in lower -> "weather"
            "open camera" in lower -> "camera"
            "open maps" in lower || "location" in lower -> "maps"
            "open calculator" in lower -> "calculator"
            "tiktok settings" in lower || "tik tok settings" in lower || "tiktok ki setting" in lower -> "tiktok_settings_assistant"
            "call assistant" in lower || "default phone" in lower -> "call_role"
            "expense" in lower || "kharcha" in lower -> "expenses"
            "open notes" in lower || lower == "notes" || "new note" in lower -> "notes"
            "coding studio" in lower || "code editor" in lower || lower == "coding" -> "coding"
            "translate" in lower -> "translate"
            else -> null
        }
        if (command != null) {
            addMessage(ChatLine(true, "Opening $command."))
            if (command == "expenses") page = "Expenses" else if (command == "notes") page = "Notes" else if (command == "coding") page = "Coding Studio" else if (command == "reminder") page = "Reminders" else if (command == "tiktok_settings_assistant") page = "TikTok Settings Assistant" else onTool(command)
        } else {
            onAskAi(clean) { reply ->
                addMessage(ChatLine(true, reply))
                onSpeak(reply)
            }
        }
        input = ""
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = palette, secondary = Purple,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(Modifier.fillMaxSize().background(Night).padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (page != "Home") {
                    IconButton(onClick = { page = "Home" }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = palette)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("JARVIS PRO", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("PERSONAL AI • VOICE • AUTOMATION", color = palette, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
                IconButton(onClick = { page = "Settings" }) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = palette)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (page == "Home") {
                Card(Modifier.fillMaxWidth().height(170.dp), colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(24.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(100.dp).background(
                                Brush.radialGradient(listOf(Purple, Color(0xFF3B164F), Night)), CircleShape
                            ), contentAlignment = Alignment.Center) {
                                Text("J", color = Color.White, fontSize = 54.sp, fontWeight = FontWeight.Light)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(if (listening) "LISTENING..." else "JARVIS READY", color = palette, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Chat", "Tools", "Themes").forEach { label ->
                        Surface(Modifier.weight(1f).clickable { page = label }, color = Panel, shape = RoundedCornerShape(14.dp)) {
                            Text(label, Modifier.padding(12.dp), color = palette, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("QUICK TOOLS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                val quick = listOf(
                    JarvisTool("Browser", "Open web", "browser"),
                    JarvisTool("WhatsApp", "Open chat app", "whatsapp"),
                    JarvisTool("Alarm", "Set alarm", "alarm"),
                    JarvisTool("Camera", "Take photo", "camera"),
                    JarvisTool("Weather", "Check weather", "weather"),
                    JarvisTool("Maps", "Find places", "maps")
                )
                LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.height(170.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    gridItems(quick) { tool -> ToolCard(tool, palette) { onTool(tool.action) } }
                }
                Text("VOICE CHAT", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(messages) { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromJarvis) Arrangement.Start else Arrangement.End) {
                            Surface(color = if (line.fromJarvis) Panel else Color(0xFF123348),
                                shape = RoundedCornerShape(15.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                                Text(line.text, Modifier.padding(10.dp), color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(26.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(input, { input = it }, Modifier.weight(1f).padding(10.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                        decorationBox = { inner -> if (input.isEmpty()) Text("Ask JARVIS...", color = Muted); inner() })
                    IconButton(onClick = {
                        listening = true
                        onListen(voiceLanguage) { result -> listening = false; if (result.isNotBlank()) send(result) }
                    }) { Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = palette) }
                    IconButton(onClick = { send(input) }) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Purple) }
                }
            } else if (page == "Tools") {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    toolGroups.forEach { group ->
                        item { Text(group.first, color = palette, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        items(group.second) { tool -> ToolCard(tool, palette) { if (tool.action == "expenses") page = "Expenses" else if (tool.action == "notes") page = "Notes" else if (tool.action == "coding") page = "Coding Studio" else if (tool.action == "reminder") page = "Reminders" else if (tool.action == "tiktok_live_assistant") page = "TikTok LIVE Assistant" else if (tool.action == "tiktok_settings_assistant") page = "TikTok Settings Assistant" else if (tool.action == "screen_agent") page = "Screen Agent" else onTool(tool.action) } }
                    }
                }
            } else if (page == "TikTok LIVE Assistant") {
                TikTokLiveAssistantScreen(onAskAi = onAskAi, onSpeak = onSpeak)
            } else if (page == "TikTok Settings Assistant") {
                TikTokSettingsAssistantScreen(onAskAi = onAskAi, onSpeak = onSpeak, onTool = onTool)
            } else if (page == "Screen Agent") {
                ScreenAgentScreen(onAskAi = onAskAi, onSpeak = onSpeak, onVisionScreen = { onTool("screen") })
            } else if (page == "Themes" || page == "Settings") {
                Text("APPEARANCE", color = palette, fontWeight = FontWeight.Bold)
                listOf("Neon", "Red", "White", "Sunset", "Emerald", "Rose Gold").forEach { name ->
                    Row(Modifier.fillMaxWidth().clickable { themeName = name; onThemeChange(name) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), color = Color.White)
                        Text(if (themeName == name) "ACTIVE" else "APPLY", color = palette, fontSize = 11.sp)
                    }
                    Divider(color = Panel)
                }
                Spacer(Modifier.height(12.dp))
                Text("ELEVENLABS AI VOICE", color = palette, fontWeight = FontWeight.Bold)
                Text("Add your ElevenLabs API key to use natural AI speech. If empty or unavailable, JARVIS uses Android's built-in voice.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(value = elevenKeyInput, onValueChange = { elevenKeyInput = it }, label = { Text("ElevenLabs API key") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                Button(onClick = { onElevenLabsKeyChange(elevenKeyInput); onSpeak("ElevenLabs voice settings saved") }) { Text("Save ElevenLabs key") }
                Text("ElevenLabs usage may have free-tier limits and can require a paid plan or credits. API key is stored locally in app preferences; do not share it.", color = Muted, fontSize = 10.sp)
                Spacer(Modifier.height(18.dp))
                Text("VOICE RECOGNITION LANGUAGE", color = palette, fontWeight = FontWeight.Bold)
                Text("Choose Urdu Pakistan, English Pakistan, English US, or automatic recognition.", color = Muted, fontSize = 11.sp)
                listOf("ur-PK" to "Urdu (Pakistan)", "en-PK" to "English (Pakistan)", "en-US" to "English (US)", "auto" to "Automatic").forEach { option ->
                    Row(Modifier.fillMaxWidth().clickable { voiceLanguage = option.first; onVoiceLanguageChange(option.first) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = voiceLanguage == option.first, onClick = { voiceLanguage = option.first; onVoiceLanguageChange(option.first) })
                        Text(option.second, color = Color.White, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("AI PROVIDER API KEYS", color = palette, fontWeight = FontWeight.Bold)
                Text("Har provider ki key alag save hoti hai. Auto-select pehli configured key ko priority order mein choose karta hai. Key validity network test ke baghair confirm nahi hoti.", color = Muted, fontSize = 11.sp)
                Text("PREFERRED AI PROVIDER", color = palette, fontWeight = FontWeight.Bold)
                Text("Auto uses the existing fallback order. Choosing a provider tries it first, then falls back to other saved keys if it fails.", color = Muted, fontSize = 11.sp)
                listOf("Auto", "Gemini", "Groq", "OpenRouter", "DeepSeek", "Hugging Face").forEach { provider ->
                    Row(Modifier.fillMaxWidth().clickable { preferredProvider = provider; onPreferredProviderChange(provider) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = preferredProvider == provider, onClick = { preferredProvider = provider; onPreferredProviderChange(provider) })
                        Text(provider, color = Color.White, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                listOf("Gemini", "Groq", "OpenRouter", "DeepSeek", "Hugging Face").forEach { provider ->
                    OutlinedTextField(value = providerKeys[provider].orEmpty(), onValueChange = { value ->
                        providerKeys = providerKeys.toMutableMap().also { it[provider] = value }
                        onProviderKeyChange(provider, value)
                    }, label = { Text("$provider API key") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("AUTO MODEL SELECTION", color = palette, fontWeight = FontWeight.Bold)
                        if (selectedProvider == null) Text("No AI key saved. Add a provider key to select its model.", color = Muted, fontSize = 11.sp)
                        else { Text("Selected provider: $selectedProvider", color = Color.White, fontSize = 13.sp); Text("Default model: ${providerModels[selectedProvider]}", color = Muted, fontSize = 11.sp) }
                        Text("Priority: Gemini → Groq → OpenRouter → DeepSeek → Hugging Face. AI chat uses the configured providers in priority order and falls back when a request fails.", color = Muted, fontSize = 10.sp)
                    }
                }
                Text("LOCAL AI MEMORY", color = palette, fontWeight = FontWeight.Bold)
                Text("Last 50 chat messages are saved on this device and restored when JARVIS reopens. They are not synced to a cloud account.", color = Muted, fontSize = 11.sp)
                OutlinedButton(onClick = {
                    messages.clear()
                    onClearMessages()
                    addMessage(ChatLine(true, "Chat memory cleared. I am ready for a new conversation."))
                }) { Text("Clear saved chat memory") }
                Spacer(Modifier.height(12.dp))
                Text("OFFLINE PAKISTANI URDU VOICE • NAWA", color = palette, fontWeight = FontWeight.Bold)
                Text("Nawa model downloads once from its public MIT-licensed Hugging Face release (about 8.6 MB). Speech is then generated offline on this phone. Best for Urdu script; Roman Urdu and mixed English use the regular voice fallback.", color = Muted, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use free offline Urdu voice", color = Color.White)
                        Text("Downloads model on first Urdu reply; no API key.", color = Muted, fontSize = 10.sp)
                    }
                    Switch(checked = nawaVoiceEnabled, onCheckedChange = {
                        nawaVoiceEnabled = it
                        onNawaEnabledChange(it)
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Voice", color = Color.White, modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = nawaVoiceSpeaker == "female", onClick = {
                            nawaVoiceSpeaker = "female"; onNawaSpeakerChange("female")
                        })
                        Text("Female", color = Muted, fontSize = 11.sp)
                        RadioButton(selected = nawaVoiceSpeaker == "male", onClick = {
                            nawaVoiceSpeaker = "male"; onNawaSpeakerChange("male")
                        })
                        Text("Male", color = Muted, fontSize = 11.sp)
                    }
                }
                Text("Source: github.com/mwzkhalil/nawa-tts • Hugging Face: mahwizzzz/Nawa-TTS. First download needs internet; later synthesis is offline. If download or inference fails, JARVIS falls back to ElevenLabs (if configured) or Android TTS.", color = Muted, fontSize = 10.sp)
                OutlinedButton(onClick = { onSpeak("السلام علیکم، میں جاروِس ہوں۔ یہ مفت آف لائن اردو آواز کا ٹیسٹ ہے۔") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Test Urdu voice")
                }
                Text("CALL AUDIO • EXPERIMENTAL MODE", color = palette, fontWeight = FontWeight.Bold)
                Button(onClick = { onTool("call_role") }, modifier = Modifier.fillMaxWidth()) { Text("Set JARVIS as default phone app") }
                Text("Android will show its own confirmation. You can decline or switch back to your previous phone app in system settings.", color = Muted, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Request speakerphone on active calls", color = Color.White)
                        Text("Only changes audio route; it does not answer calls.", color = Muted, fontSize = 10.sp)
                    }
                    Switch(checked = speakerRouteEnabled, onCheckedChange = { enabled -> speakerRouteEnabled = enabled; onCallAssistantChange(enabled) })
                }
                Text("LIMITATION: This prototype only requests speaker routing after a call is active. It does not capture cellular-call audio, transcribe the caller, speak AI replies, or auto-answer. Android may reject speaker routing unless JARVIS is the eligible default phone app. A caller-disclosure and consent step must be built before any AI conversation can start.", color = Muted, fontSize = 11.sp)
                Text("Permissions are requested by Android when a feature needs them. Screen control, background listening, phone actions and private data access are not enabled silently.", color = Muted, fontSize = 12.sp)
                Text("AI provider and Joyride/Skydive access must be configured separately. No paid service is bundled.", color = Muted, fontSize = 12.sp)
            } else if (page == "Coding Studio") {
                Text("CODING STUDIO", color = palette, fontWeight = FontWeight.Bold)
                Text("Local code editor and snippet library. Code is saved on this phone; nothing is executed.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(value = codeTitle, onValueChange = { codeTitle = it }, label = { Text("Snippet name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = codeLanguage, onValueChange = { codeLanguage = it }, label = { Text("Language (Kotlin, Python, Java, HTML...)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = codeText, onValueChange = { codeText = it }, label = { Text("Write or paste code") }, modifier = Modifier.fillMaxWidth(), minLines = 8, maxLines = 16)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (codeTitle.isNotBlank() && codeText.isNotBlank()) {
                            val title = codeTitle.trim()
                            val existing = snippets.indexOfFirst { it.title.equals(title, ignoreCase = true) }
                            val item = CodeSnippet(title, codeLanguage.trim().ifBlank { "Text" }, codeText, System.currentTimeMillis())
                            if (existing >= 0) snippets[existing] = item else snippets.add(item)
                            while (snippets.size > 200) snippets.removeAt(0)
                            onSaveSnippets(snippets.toList())
                        }
                    }, modifier = Modifier.weight(1f)) { Text("Save snippet") }
                    OutlinedButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(codeText))
                    }, modifier = Modifier.weight(1f), enabled = codeText.isNotBlank()) { Text("Copy code") }
                }
                Text("SAVED SNIPPETS (${snippets.size}/200)", color = palette, fontWeight = FontWeight.Bold)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(snippets.toList().asReversed()) { snippet ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable {
                                        codeTitle = snippet.title; codeLanguage = snippet.language; codeText = snippet.code
                                    }) {
                                        Text(snippet.title, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(snippet.language, color = palette, fontSize = 10.sp)
                                    }
                                    Text("Delete", color = Color(0xFFFF6B7A), fontSize = 11.sp, modifier = Modifier.clickable {
                                        snippets.remove(snippet); onSaveSnippets(snippets.toList())
                                    })
                                }
                                Text(snippet.code.take(180), color = Muted, fontSize = 10.sp, maxLines = 3)
                            }
                        }
                    }
                }
            } else if (page == "Reminders") {
                Text("LOCAL REMINDERS", color = palette, fontWeight = FontWeight.Bold)
                Text("Create a reminder on this phone. JARVIS schedules a local Android notification; internet and paid APIs are not needed. Android battery settings may affect delivery timing.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(value = reminderTitle, onValueChange = { reminderTitle = it }, label = { Text("What should I remind you?") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = reminderMinutes, onValueChange = { reminderMinutes = it.filter { ch -> ch.isDigit() }.take(6) }, label = { Text("Or remind me in minutes (1–525600)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedButton(onClick = {
                    val now = java.util.Calendar.getInstance()
                    val dateDialog = android.app.DatePickerDialog(
                        reminderPickerContext,
                        { _, year, month, day ->
                            val chosen = java.util.Calendar.getInstance().apply {
                                set(java.util.Calendar.YEAR, year)
                                set(java.util.Calendar.MONTH, month)
                                set(java.util.Calendar.DAY_OF_MONTH, day)
                            }
                            android.app.TimePickerDialog(
                                reminderPickerContext,
                                { _, hour, minute ->
                                    chosen.set(java.util.Calendar.HOUR_OF_DAY, hour)
                                    chosen.set(java.util.Calendar.MINUTE, minute)
                                    chosen.set(java.util.Calendar.SECOND, 0)
                                    chosen.set(java.util.Calendar.MILLISECOND, 0)
                                    reminderTriggerAt = chosen.timeInMillis
                                },
                                now.get(java.util.Calendar.HOUR_OF_DAY),
                                now.get(java.util.Calendar.MINUTE),
                                true
                            ).show()
                        },
                        now.get(java.util.Calendar.YEAR),
                        now.get(java.util.Calendar.MONTH),
                        now.get(java.util.Calendar.DAY_OF_MONTH)
                    )
                    dateDialog.datePicker.minDate = System.currentTimeMillis()
                    dateDialog.show()
                }, modifier = Modifier.fillMaxWidth()) { Text("Choose date and time") }
                reminderTriggerAt?.let { selected ->
                    Text("Selected: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(selected))}", color = palette, fontSize = 11.sp)
                }
                Button(onClick = {
                    val selectedAt = reminderTriggerAt
                    val minutes = reminderMinutes.toIntOrNull()
                    val triggerAt = when {
                        selectedAt != null && selectedAt > System.currentTimeMillis() -> selectedAt
                        selectedAt == null && minutes != null && minutes in 1..525600 -> System.currentTimeMillis() + minutes * 60_000L
                        else -> null
                    }
                    if (reminderTitle.isNotBlank() && triggerAt != null) {
                        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
                        val entry = ReminderLine(id, reminderTitle.trim(), triggerAt)
                        onScheduleReminder(entry.id, entry.title, triggerAt)
                        reminders.add(entry)
                        onSaveReminders(reminders.toList())
                        reminderStatus = "Scheduled: ${entry.title} for ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(triggerAt))}."
                        reminderTitle = ""
                        reminderTriggerAt = null
                    } else reminderStatus = "Choose a future date/time or enter a delay from 1 to 525600 minutes."
                }, modifier = Modifier.fillMaxWidth()) { Text("Schedule reminder") }
                if (reminderStatus.isNotBlank()) Text(reminderStatus, color = palette, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("SAVED REMINDERS (${reminders.size})", Modifier.weight(1f), color = palette, fontWeight = FontWeight.Bold)
                    Text("Refresh", color = palette, fontSize = 11.sp, modifier = Modifier.clickable {
                        reminders.clear()
                        reminders.addAll(onRefreshReminders())
                        reminderStatus = "Reminder list refreshed."
                    }.padding(6.dp))
                    Text("Clear all", color = Color(0xFFFF6B7A), fontSize = 11.sp,
                        modifier = Modifier.clickable { if (reminders.isNotEmpty()) showClearRemindersDialog = true }.padding(6.dp))
                }
                if (showClearRemindersDialog) {
                    AlertDialog(
                        onDismissRequest = { showClearRemindersDialog = false },
                        title = { Text("Clear all reminders?") },
                        text = { Text("This will cancel all ${reminders.size} upcoming reminders on this phone.") },
                        confirmButton = {
                            TextButton(onClick = {
                                reminders.toList().forEach { onCancelReminder(it.id) }
                                reminders.clear()
                                onSaveReminders(emptyList())
                                reminderStatus = "All reminders cancelled."
                                showClearRemindersDialog = false
                            }) { Text("Clear all") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showClearRemindersDialog = false }) { Text("Keep reminders") }
                        }
                    )
                }
                if (reminders.isEmpty()) Text("No upcoming reminders.", color = Muted, fontSize = 11.sp)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reminders.sortedBy { it.triggerAt }) { item ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(item.triggerAt)), color = Muted, fontSize = 10.sp)
                                }
                                Text("Delete", color = Color(0xFFFF6B7A), fontSize = 11.sp, modifier = Modifier.clickable {
                                    onCancelReminder(item.id)
                                    reminders.remove(item)
                                    onSaveReminders(reminders.toList())
                                })
                            }
                        }
                    }
                }
                Text("Notification permission is required to display reminders. Exact-minute delivery is not guaranteed in battery-saving modes.", color = Muted, fontSize = 10.sp)
            } else if (page == "Notes") {
                Text("PRIVATE NOTES", color = palette, fontWeight = FontWeight.Bold)
                Text("Notes are stored locally on this phone. Maximum 500 notes.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(value = noteTitle, onValueChange = { noteTitle = it }, label = { Text("Note title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = noteBody, onValueChange = { noteBody = it }, label = { Text("Write your note") }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6)
                Button(onClick = {
                    if (noteTitle.isNotBlank() || noteBody.isNotBlank()) {
                        notes.add(NoteLine(noteTitle.trim().ifBlank { "Untitled" }, noteBody.trim(), System.currentTimeMillis()))
                        while (notes.size > 500) notes.removeAt(0)
                        onSaveNotes(notes.toList())
                        noteTitle = ""; noteBody = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Save note") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("SAVED NOTES (${notes.size})", color = palette, fontWeight = FontWeight.Bold)
                    Text("Clear all", color = Muted, fontSize = 11.sp, modifier = Modifier.clickable { notes.clear(); onSaveNotes(emptyList()) })
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(notes.toList().asReversed()) { note ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(note.title, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("Delete", color = Color(0xFFFF6B7A), fontSize = 11.sp, modifier = Modifier.clickable {
                                        notes.remove(note); onSaveNotes(notes.toList())
                                    })
                                }
                                if (note.body.isNotBlank()) Text(note.body, color = Muted, fontSize = 12.sp)
                                Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(note.createdAt)), color = Muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            } else if (page == "Expenses") {
                Text("LOCAL EXPENSE TRACKER", color = palette, fontWeight = FontWeight.Bold)
                Text("Data stays on this phone. Currency: PKR.", color = Muted, fontSize = 11.sp)
                val expenseContext = androidx.compose.ui.platform.LocalContext.current
                val total = expenses.sumOf { it.amount }
                val csvCell: (String) -> String = { value -> "\"" + value.replace("\"", "\"\"") + "\"" }
                OutlinedButton(
                    onClick = {
                        val rows = buildString {
                            append("Date,Expense,Category,Amount PKR\n")
                            expenses.sortedBy { it.createdAt }.forEach { item ->
                                val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(item.createdAt))
                                append(csvCell(date)).append(',')
                                append(csvCell(item.title)).append(',')
                                append(csvCell(item.category)).append(',')
                                append(item.amount).append('\n')
                            }
                        }
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "JARVIS expense report")
                            putExtra(Intent.EXTRA_TEXT, rows)
                        }
                        expenseContext.startActivity(Intent.createChooser(share, "Export expense CSV"))
                    },
                    enabled = expenses.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Export / share CSV") }
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("TOTAL SPENDING", color = Muted, fontSize = 10.sp)
                        Text("Rs ${"%.2f".format(total)}", color = palette, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Text("${expenses.size} saved entries", color = Muted, fontSize = 10.sp)
                    }
                }
                OutlinedTextField(value = expenseTitle, onValueChange = { expenseTitle = it }, label = { Text("Expense name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = expenseAmount, onValueChange = { expenseAmount = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Amount (PKR)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = expenseCategory, onValueChange = { expenseCategory = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = {
                    val amount = expenseAmount.toDoubleOrNull()
                    if (expenseTitle.isNotBlank() && amount != null && amount > 0.0) {
                        expenses.add(ExpenseLine(expenseTitle.trim(), amount, expenseCategory.trim().ifBlank { "General" }, System.currentTimeMillis()))
                        while (expenses.size > 300) expenses.removeAt(0)
                        onSaveExpenses(expenses.toList())
                        expenseTitle = ""; expenseAmount = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Save expense") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("RECENT EXPENSES", color = palette, fontWeight = FontWeight.Bold)
                    Text("Clear all", color = Muted, fontSize = 11.sp, modifier = Modifier.clickable { expenses.clear(); onSaveExpenses(emptyList()) })
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(expenses.toList().asReversed()) { item ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(item.category, color = Muted, fontSize = 10.sp)
                                }
                                Text("Rs ${"%.2f".format(item.amount)}", color = palette, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (page == "Chat") {
                Text("Use the home screen chat field to talk to JARVIS.", color = Muted)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Home", "Chat", "Tools", "Themes").forEach { item ->
                    Text(item, Modifier.clickable { page = item }.padding(8.dp), color = if (page == item) palette else Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ToolCard(tool: JarvisTool, accent: Color, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), color = Panel, shape = RoundedCornerShape(13.dp)) {
        Column(Modifier.padding(11.dp)) {
            Text(tool.title, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(tool.detail, color = Muted, fontSize = 10.sp)
        }
    }
}