package ai.jarvis.pro

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.text.Normalizer

/** Offline Urdu TTS adapter for the public MIT-licensed Nawa model. */
class NawaOfflineTts(context: Context) {
    private val appContext = context.applicationContext
    private val modelFile = File(appContext.filesDir, "nawa_int8.onnx")
    private val tokenizerFile = File(appContext.filesDir, "nawa_tokenizer.json")
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
    @Volatile private var session: OrtSession? = null
    @Volatile private var symbolIds: Map<String, Long>? = null
    @Volatile private var strategy = "grapheme"

    @Synchronized
    fun synthesize(text: String, speaker: String): FloatArray {
        require(speaker == "male" || speaker == "female")
        ensureAssets()
        val normalized = normalizeUrdu(text)
        require(normalized.isNotBlank()) { "No Urdu-script text to synthesize" }
        val ids = encode(normalized)
        require(ids.isNotEmpty()) { "No supported Urdu tokens" }
        val current = session ?: createSession().also { session = it }
        val tokens = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong()))
        val speakerTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(if (speaker == "female") 0L else 1L)), longArrayOf(1))
        val pace = OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(1.0f)), longArrayOf(1))
        tokens.use { t -> speakerTensor.use { s -> pace.use { p ->
            current.run(mapOf("tokens" to t, "speaker" to s, "pace" to p)).use { result ->
                val output = result[0] as OnnxTensor
                val buffer = output.floatBuffer
                val audio = FloatArray(buffer.remaining())
                buffer.get(audio)
                return audio
            }
        } } }
    }

    private fun createSession(): OrtSession {
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        options.setInterOpNumThreads(1)
        return env.createSession(modelFile.absolutePath, options)
    }

    private fun ensureAssets() {
        if (!tokenizerFile.exists() || tokenizerFile.length() < 100) {
            download("https://huggingface.co/mahwizzzz/Nawa-TTS/resolve/main/tokenizer.json?download=true", tokenizerFile)
        }
        if (!modelFile.exists() || modelFile.length() < 1_000_000) {
            download("https://huggingface.co/mahwizzzz/Nawa-TTS/resolve/main/nawa_int8.onnx?download=true", modelFile)
        }
        if (symbolIds == null) {
            val json = JSONObject(tokenizerFile.readText(Charsets.UTF_8))
            strategy = json.optString("strategy", "grapheme")
            val array = json.getJSONArray("symbols")
            symbolIds = (0 until array.length()).associate { array.getString(it) to it.toLong() }
        }
    }

    private fun download(url: String, destination: File) {
        val temp = File(destination.parentFile, destination.name + ".part")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000
                readTimeout = 120000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "JARVIS-PRO-Android")
            }
            if (connection.responseCode !in 200..299) throw IllegalStateException("Nawa download HTTP ${connection.responseCode}")
            connection.inputStream.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
            if (!temp.exists() || temp.length() < 100) throw IllegalStateException("Nawa download incomplete")
            if (destination.exists()) destination.delete()
            if (!temp.renameTo(destination)) throw IllegalStateException("Could not save Nawa model")
        } finally {
            connection?.disconnect()
            if (temp.exists()) temp.delete()
        }
    }

    private fun encode(text: String): LongArray {
        val vocab = symbolIds ?: error("Tokenizer not loaded")
        val units = ArrayList<String>()
        if (strategy == "aspirate") {
            val bases = "بپتٹجچدڈڑکگلمنرو"
            text.forEach { c ->
                if (c == 'ھ' && units.isNotEmpty() && units.last().length == 1 && units.last()[0] in bases) {
                    units[units.lastIndex] = units.last() + c
                } else units.add(c.toString())
            }
        } else text.forEach { units.add(it.toString()) }
        return units.map { vocab[it] ?: 1L }.toLongArray()
    }

    private fun normalizeUrdu(source: String): String {
        val text = Normalizer.normalize(source, Normalizer.Form.NFKC)
            .replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('ه', 'ہ')
            .replace('ە', 'ہ').replace('ـ', ' ')
            .replace('\u200c', ' ').replace('\u200d', ' ')
        val out = StringBuilder()
        text.forEach { c ->
            when {
                c in '۰'..'۹' -> out.append(' ').append(('۰'..'۹').indexOf(c)).append(' ')
                c in '٠'..'٩' -> out.append(' ').append(('٠'..'٩').indexOf(c)).append(' ')
                c in "۔.!؟?,،؛:;" -> out.append(if (c == '?' || c == '؟') " ؟ " else if (c == '!') " ! " else " ۔ ")
                c.isWhitespace() -> out.append(' ')
                c.code in 0x0621..0x063A || c.code in 0x0641..0x064A || c in "ٹپچڈڑژکگںھہۂۃیےۓآؤئ" -> out.append(c)
                c in '0'..'9' -> out.append(' ')
                else -> out.append(' ')
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }
}
