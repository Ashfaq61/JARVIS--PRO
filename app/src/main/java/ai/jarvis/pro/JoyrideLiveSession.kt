package ai.jarvis.pro

import android.content.Context
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.media.AudioAttributes
import android.os.Build
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.atomic.AtomicBoolean

/**
 * User-started, foreground-activity live voice session using Gemini 4 Live's
 * free-tier BidiGenerateContent WebSocket surface. No audio is saved locally.
 * Screen capture remains a separate, one-shot Android MediaProjection action.
 */
class JoyrideLiveSession(
    private val context: Context,
    private val apiKey: String,
    private val onStatus: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private val ready = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private val playbackMuted = AtomicBoolean(false)
    private val focusMuted = AtomicBoolean(false)
    private val timeoutExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "JoyrideSessionLimit").apply { isDaemon = true } }
    @Volatile private var sessionTimeout: ScheduledFuture<*>? = null
    @Volatile private var connectionTimeout: ScheduledFuture<*>? = null
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var player: AudioTrack? = null
    @Volatile private var captureThread: Thread? = null
    @Volatile private var echoCanceler: AcousticEchoCanceler? = null
    @Volatile private var noiseSuppressor: NoiseSuppressor? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @Volatile private var previousAudioMode = AudioManager.MODE_NORMAL
    @Volatile private var previousSpeakerphone = false
    @Volatile private var audioFocusRequest: AudioFocusRequest? = null
    @Volatile private var audioFocusHeld = false
    @Volatile private var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null

    fun isRunning(): Boolean = running.get()
    fun isMuted(): Boolean = muted.get()
    fun isReady(): Boolean = ready.get()
    fun isPlaybackMuted(): Boolean = playbackMuted.get()
    fun isSpeakerphoneOn(): Boolean = audioManager.isSpeakerphoneOn

    /** Switch between loudspeaker and handset route while preserving the live session. */
    fun setSpeakerphone(value: Boolean): Boolean {
        if (!running.get()) return false
        return try {
            audioManager.isSpeakerphoneOn = value
            onStatus(if (value) "Audio output routed to phone speaker." else "Audio output routed to earpiece or connected headset.")
            true
        } catch (e: Exception) {
            onStatus("Could not change audio route: " + (e.message ?: "audio route unavailable"))
            false
        }
    }

    private fun acquireVoiceAudioFocus() {
        previousAudioMode = audioManager.mode
        previousSpeakerphone = audioManager.isSpeakerphoneOn
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = true
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val listener = AudioManager.OnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    muted.set(true)
                    focusMuted.set(true)
                    try { player?.setVolume(0f) } catch (_: Exception) {}
                    onStatus("Audio focus lost. JARVIS microphone and speaker paused for another audio app.")
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    focusMuted.set(true)
                    try { player?.setVolume(0f) } catch (_: Exception) {}
                    onStatus("Another app needs audio focus. JARVIS speaker temporarily muted.")
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focusMuted.set(false)
                    try { player?.setVolume(if (playbackMuted.get()) 0f else 1f) } catch (_: Exception) {}
                    onStatus("JARVIS audio focus restored. Use microphone mute if you want to pause input.")
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 26) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(listener)
                .setAcceptsDelayedFocusGain(false)
                .setWillPauseWhenDucked(true)
                .build()
            audioFocusRequest = request
            audioFocusHeld = audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            legacyFocusListener = listener
            @Suppress("DEPRECATION")
            audioFocusHeld = audioManager.requestAudioFocus(listener, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (!audioFocusHeld) onStatus("Could not obtain audio focus; another app may be using audio.")
    }

    private fun releaseVoiceAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= 26) audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(legacyFocusListener)
            }
        } catch (_: Exception) {}
        audioFocusRequest = null
        legacyFocusListener = null
        audioFocusHeld = false
        focusMuted.set(false)
        try { audioManager.isSpeakerphoneOn = previousSpeakerphone } catch (_: Exception) {}
        try { audioManager.mode = previousAudioMode } catch (_: Exception) {}
    }

    /** Mute only JARVIS speaker output; microphone upload remains unchanged. */
    fun setPlaybackMuted(value: Boolean): Boolean {
        if (!running.get()) return false
        playbackMuted.set(value)
        try { player?.setVolume(if (value || focusMuted.get()) 0f else 1f) } catch (_: Exception) {}
        onStatus(if (value) "JARVIS speaker muted. Microphone input is unchanged." else "JARVIS speaker unmuted.")
        return true
    }

    /** Mute pauses microphone upload while keeping the live conversation connected. */
    fun setMuted(value: Boolean): Boolean {
        if (!running.get()) return false
        muted.set(value)
        onStatus(if (value) "Microphone muted. No microphone audio is being sent." else "Microphone unmuted. Live voice input resumed.")
        return true
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        acquireVoiceAudioFocus()
        connectionTimeout = timeoutExecutor.schedule({
            if (running.get() && !ready.get()) {
                onStatus("Live connection timed out. Check internet and Gemini API access, then try again.")
                stop()
            }
        }, 25, TimeUnit.SECONDS)
        sessionTimeout = timeoutExecutor.schedule({
            if (running.get()) {
                onStatus("10-minute Joyride session limit reached. Live microphone session stopped.")
                stop()
            }
        }, 10, TimeUnit.MINUTES)
        val request = Request.Builder()
            .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=" + java.net.URLEncoder.encode(apiKey, "UTF-8"))
            .build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = JSONObject()
                    .put("model", "models/gemini-4-live")
                    .put("generation_config", JSONObject()
                        .put("response_modalities", org.json.JSONArray().put("AUDIO"))
                        .put("speech_config", JSONObject().put("voice_config",
                            JSONObject().put("prebuilt_voice_config", JSONObject().put("voice_name", "Aoede")))))
                    .put("system_instruction", JSONObject().put("parts", org.json.JSONArray().put(
                        JSONObject().put("text", "You are JARVIS, a concise and helpful real-time voice assistant. Understand Urdu, Roman Urdu and English. Reply naturally in the language the user speaks. Do not claim to see the screen; screen images are shared separately only after explicit permission.")
                    )))
                webSocket.send(JSONObject().put("setup", setup).toString())
                onStatus("Gemini Live connection opened; waiting for session setup.")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    if (root.has("setupComplete")) {
                        ready.set(true)
                        connectionTimeout?.cancel(false)
                        connectionTimeout = null
                        startAudio()
                        onStatus("JARVIS Live voice connected. Microphone streaming is active.")
                        return
                    }
                    val error = root.optJSONObject("error")
                    if (error != null) {
                        onStatus("Gemini Live error: " + error.optString("message", "request rejected"))
                        stop()
                        return
                    }
                    val server = root.optJSONObject("serverContent") ?: return
                    val modelTurn = server.optJSONObject("modelTurn")
                    val parts = modelTurn?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                            val encoded = inline.optString("data")
                            if (encoded.isNotBlank()) playAudio(encoded)
                        }
                    }
                    val transcript = server.optJSONObject("outputTranscription")?.optString("text").orEmpty()
                    if (transcript.isNotBlank()) onStatus("JARVIS: " + transcript)
                } catch (e: Exception) {
                    onStatus("Live response parse error: " + (e.message ?: "unknown"))
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                ready.set(false)
                onStatus("Live connection failed: " + (t.message ?: "network/API error"))
                stop()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                ready.set(false)
                if (running.get()) onStatus("Live session closed: " + reason)
                stop()
            }
        })
    }


    /** Send one user-approved screenshot into the active live conversation. */
    fun sendScreenFrame(jpeg: ByteArray, question: String, includeQuestion: Boolean = true): Boolean {
        if (!running.get() || !ready.get() || jpeg.isEmpty()) return false
        return try {
            val frame = JSONObject().put("realtime_input", JSONObject().put("video",
                JSONObject().put("mime_type", "image/jpeg")
                    .put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP))))
            val sentFrame = socket?.send(frame.toString()) == true
            if (!sentFrame || !includeQuestion) sentFrame else {
                val prompt = JSONObject().put("realtime_input", JSONObject().put("text", question))
                socket?.send(prompt.toString()) == true
            }
        } catch (_: Exception) { false }
    }

    private fun startAudio() {
        if (!running.get() || !ready.get()) return
        try {
            val minIn = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minIn <= 0) throw IllegalStateException("Microphone format unsupported")
            val input = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                16000,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minIn * 2, 6400)
            )
            if (input.state != AudioRecord.STATE_INITIALIZED) {
                input.release()
                throw IllegalStateException("Microphone could not be initialized")
            }
            recorder = input
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(input.audioSessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(input.audioSessionId)?.apply { enabled = true }
            }
            input.startRecording()
            captureThread = Thread({
                val samples = ShortArray(1600) // 100 ms, 16 kHz mono PCM
                while (running.get() && ready.get()) {
                    val count = input.read(samples, 0, samples.size)
                    if (count > 0) {
                        // Continue draining the microphone buffer while muted, but never upload samples.
                        if (muted.get()) continue
                        val bytes = ByteArray(count * 2)
                        for (i in 0 until count) {
                            val sample = samples[i].toInt()
                            bytes[i * 2] = sample.toByte()
                            bytes[i * 2 + 1] = (sample shr 8).toByte()
                        }
                        val data = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        val packet = JSONObject().put("realtime_input", JSONObject().put(
                            "audio", JSONObject().put("mime_type", "audio/pcm;rate=16000").put("data", data)
                        ))
                        if (socket?.send(packet.toString()) != true) break
                    } else if (count < 0) {
                        onStatus("Microphone read error: $count")
                        break
                    }
                }
            }, "JoyrideLiveMic").also { it.start() }
        } catch (e: Exception) {
            onStatus("Could not start microphone: " + (e.message ?: "unknown error"))
            stop()
        }
    }

    private fun playAudio(encoded: String) {
        try {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.isEmpty()) return
            var output = player
            if (output == null) {
                val minOut = AudioTrack.getMinBufferSize(
                    24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                output = AudioTrack.Builder()
                    .setAudioFormat(AudioFormat.Builder()
                        .setSampleRate(24000)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                    .setBufferSizeInBytes(maxOf(minOut, 9600))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                player = output
                output.setVolume(if (playbackMuted.get() || focusMuted.get()) 0f else 1f)
                output.play()
            }
            output.write(bytes, 0, bytes.size)
        } catch (e: Exception) {
            onStatus("Speaker playback error: " + (e.message ?: "unknown"))
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        ready.set(false)
        muted.set(false)
        playbackMuted.set(false)
        focusMuted.set(false)
        sessionTimeout?.cancel(true)
        sessionTimeout = null
        connectionTimeout?.cancel(true)
        connectionTimeout = null
        timeoutExecutor.shutdownNow()
        releaseVoiceAudioFocus()
        try { socket?.close(1000, "User ended JARVIS Live session") } catch (_: Exception) {}
        socket = null
        try { recorder?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        recorder = null
        try { player?.pause(); player?.flush(); player?.stop(); player?.release() } catch (_: Exception) {}
        player = null
        try { echoCanceler?.release() } catch (_: Exception) {}
        try { noiseSuppressor?.release() } catch (_: Exception) {}
        echoCanceler = null
        noiseSuppressor = null
        captureThread = null
    }
}
