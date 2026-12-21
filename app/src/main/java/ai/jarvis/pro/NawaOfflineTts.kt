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
        var text = Normalizer.normalize(source, Normalizer.Form.NFKC)
        text = Normalizer.normalize(text, Normalizer.Form.NFC)
        val charMap = mapOf(
            'ي' to 'ی', 'ى' to 'ی', 'ك' to 'ک', 'ه' to 'ہ', 'ە' to 'ہ',
            'ة' to 'ۃ', 'ۀ' to 'ۂ', 'ـ' to ' ', '\u200c' to ' ',
            '\u200d' to ' ', '\u200e' to ' ', '\u200f' to ' ', '\ufeff' to ' ', '\u00a0' to ' '
        )
        text = buildString { text.forEach { append(charMap[it] ?: it) } }
        val digitChars = "٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹"
        text = buildString {
            text.forEach { c ->
                val idx = digitChars.indexOf(c)
                if (idx in 0..9) append(('0'.code + idx).toChar())
                else if (idx in 10..19) append(('0'.code + idx - 10).toChar())
                else append(c)
            }
        }
        val diacritics = "ًٌٍَُِّْٰٕٖٓٗ٘"
        text = text.filterNot { it in diacritics }
        val numberPattern = Regex("\\d+(?:,\\d{3})*(?:\\.\\d+)?")
        text = numberPattern.replace(text) { match -> " ${expandNumber(match.value)} " }
        val punctuation = mapOf(
            '۔' to '۔', '.' to '۔', '؟' to '؟', '?' to '؟', '!' to '!',
            '،' to '،', ',' to '،', '؛' to '،', ';' to '،', ':' to '،',
            '٫' to '،', '–' to '،', '—' to '،', '…' to '۔'
        )
        val out = StringBuilder()
        text.forEach { c ->
            when {
                punctuation.containsKey(c) -> out.append(' ').append(punctuation[c]).append(' ')
                c in "()[]{}\"'«»“”‘’*/\\_٭﴾﴿-" -> out.append(' ')
                isUrduLetter(c) -> out.append(c)
                c.isWhitespace() -> out.append(' ')
                else -> out.append(' ')
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
            .replace(Regex(" ([۔،؟!])"), "$1")
            .replace(Regex("([۔،؟!])(?:[۔،؟!])+"), "$1")
            .trim(' ', '۔', '،', '؟', '!')
    }

    private fun isUrduLetter(c: Char): Boolean {
        val cp = c.code
        return cp in 0x0621..0x063A || cp in 0x0641..0x064A ||
            c in "ٹپچڈڑژکگںھہۂۃیےۓٴآأؤئ" ||
            (cp in 0x0671..0x06D3 && Character.getType(c) == Character.UPPERCASE_LETTER.toInt() ||
             cp in 0x0671..0x06D3 && Character.getType(c) == Character.LOWERCASE_LETTER.toInt())
    }

    private fun expandNumber(raw: String): String {
        val value = raw.replace(",", "")
        val units = listOf(
            "صفر","ایک","دو","تین","چار","پانچ","چھ","سات","آٹھ","نو","دس","گیارہ","بارہ","تیرہ",
            "چودہ","پندرہ","سولہ","سترہ","اٹھارہ","انیس","بیس","اکیس","بائیس","تئیس","چوبیس",
            "پچیس","چھبیس","ستائیس","اٹھائیس","انتیس","تیس","اکتیس","بتیس","تینتیس","چونتیس",
            "پینتیس","چھتیس","سینتیس","اڑتیس","انتالیس","چالیس","اکتالیس","بیالیس","تینتالیس",
            "چوالیس","پینتالیس","چھیالیس","سینتالیس","اڑتالیس","انچاس","پچاس","اکاون","باون",
            "ترپن","چوون","پچپن","چھپن","ستاون","اٹھاون","انسٹھ","ساٹھ","اکسٹھ","باسٹھ",
            "تریسٹھ","چونسٹھ","پینسٹھ","چھیاسٹھ","سڑسٹھ","اڑسٹھ","انہتر","ستر","اکہتر","بہتر",
            "تہتر","چوہتر","پچھتر","چھہتر","ستتر","اٹھہتر","انااسی","اسی","اکیاسی","بیاسی",
            "تراسی","چوراسی","پچاسی","چھیاسی","ستاسی","اٹھاسی","نواسی","نوے","اکانوے","بانوے",
            "ترانوے","چورانوے","پچانوے","چھیانوے","ستانوے","اٹھانوے","ننانوے"
        )
        fun words(n: Long): String {
            if (n < 100) return units[n.toInt()]
            val scales = listOf(1_000_000_000L to "ارب", 10_000_000L to "کروڑ", 100_000L to "لاکھ", 1_000L to "ہزار", 100L to "سو")
            for ((scale, word) in scales) if (n >= scale) {
                val head = n / scale
                val rest = n % scale
                return words(head) + " " + word + if (rest == 0L) "" else " " + words(rest)
            }
            return ""
        }
        return try {
            if ('.' in value) {
                val parts = value.split('.', limit = 2)
                val whole = words((parts[0].ifBlank { "0" }).toLong())
                whole + " اعشاریہ " + parts[1].map { units[it.digitToInt()] }.joinToString(" ")
            } else if (value.length > 12 || (value.length > 1 && value.startsWith('0'))) {
                value.map { units[it.digitToInt()] }.joinToString(" ")
            } else words(value.toLong())
        } catch (_: Exception) { " " }
    }}
