package io.github.benderblog.tianjinradio.desktop

import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

class DesktopSpeech(private val scope: CoroutineScope,
                    private val onUpdate: (String, String?, Int, String) -> Unit) {
    private val directory = File(System.getProperty("user.home"),
        if (System.getProperty("os.name").startsWith("Mac")) "Library/Caches/TianjinRadio/speech-model"
        else ".cache/tianjinradio/speech-model").resolve("paraformer-trilingual")
    private val dispatcher = scope.coroutineContext.minusKey(Job)
    @Volatile private var audio: Channel<FloatArray>? = null
    @Volatile private var generation = 0
    private var job: Job? = null

    fun accept(id: String, samples: FloatArray) {
        if (id == generation.toString()) audio?.trySend(samples)
    }

    fun start() {
        stop()
        val current = generation
        val channel = Channel<FloatArray>(16)
        audio = channel
        job = scope.launch {
            try {
                update(current, "downloading", null, 0)
                val encoder = withContext(Dispatchers.IO) { download("encoder.int8.onnx", ENCODER_HASH, ENCODER_SIZE, 0, current) }
                val decoder = withContext(Dispatchers.IO) { download("decoder.int8.onnx", DECODER_HASH, DECODER_SIZE, ENCODER_SIZE, current) }
                val tokens = withContext(Dispatchers.IO) { download("tokens.txt", TOKENS_HASH, TOKENS_SIZE, ENCODER_SIZE + DECODER_SIZE, current) }
                withContext(Dispatchers.IO) {
                    val modelConfig = OnlineModelConfig.builder()
                        .setParaformer(OnlineParaformerModelConfig.builder().setEncoder(encoder.absolutePath)
                            .setDecoder(decoder.absolutePath).build())
                        .setTokens(tokens.absolutePath).setNumThreads(2).setDebug(false).build()
                    val config = OnlineRecognizerConfig.builder().setOnlineModelConfig(modelConfig).build()
                    val recognizer = OnlineRecognizer(config)
                    val stream = recognizer.createStream()
                    try {
                        update(current, "listening", null, 100)
                        var lastText = ""
                        var lastUpdate = 0L
                        for (samples in channel) {
                            stream.acceptWaveform(samples, 16000)
                            while (recognizer.isReady(stream)) recognizer.decode(stream)
                            val text = recognizer.getResult(stream).text
                            val now = System.nanoTime()
                            if (text.isNotEmpty() && text != lastText && now - lastUpdate >= 250_000_000) {
                                lastText = text
                                lastUpdate = now
                                update(current, "listening", text.takeLast(120), 100)
                            }
                            if (recognizer.isEndpoint(stream)) recognizer.reset(stream)
                        }
                    } finally {
                        stream.release()
                        recognizer.release()
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                update(current, "error", null, 0)
            } catch (error: LinkageError) {
                update(current, "error", null, 0)
            } finally {
                channel.close()
                if (audio === channel) audio = null
            }
        }
    }

    fun stop() {
        generation++
        audio?.close()
        audio = null
        job?.cancel()
        job = null
    }

    private suspend fun update(current: Int, status: String, text: String?, progress: Int) {
        withContext(dispatcher) {
            if (current == generation) onUpdate(status, text, progress, current.toString())
        }
    }

    private suspend fun download(name: String, hash: String, size: Long, offset: Long, current: Int): File {
        directory.mkdirs()
        val file = File(directory, name)
        if (file.isFile && digest(file) == hash) {
            update(current, "downloading", null, ((offset + size) * 100 / TOTAL_SIZE).toInt())
            return file
        }
        val temporary = File.createTempFile("$name-", ".part", directory)
        val connection = URL("$MODEL_URL/$name").openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK)
            var count = 0L
            var progress = -1
            connection.inputStream.use { input -> temporary.outputStream().use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    count += read
                    val next = ((offset + count.coerceAtMost(size)) * 100 / TOTAL_SIZE).toInt()
                    if (next != progress) {
                        progress = next
                        update(current, "downloading", null, next)
                    }
                }
            } }
            check(digest(temporary) == hash)
            currentCoroutineContext().ensureActive()
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            return file
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }

    private fun digest(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MODEL_URL = "https://modelscope.cn/models/pengzhendong/streaming-paraformer-zh-yue-en/resolve/69b92385edfcf0fea8b9ac685b2b61e11c2e378c"
        private const val ENCODER_HASH = "6047a644b41b236d9d8e89e3b94ef39d1b7037daab028131b722ca52e10b0357"
        private const val DECODER_HASH = "545427acf508452b7d89969be082c8128c681e3432ff43aef09f6159f4b61a7e"
        private const val TOKENS_HASH = "45b31504211675dd52aa88f998a6f6161703a2834e86760c1cda645a22538085"
        private const val ENCODER_SIZE = 166362800L
        private const val DECODER_SIZE = 72062549L
        private const val TOKENS_SIZE = 81289L
        private const val TOTAL_SIZE = ENCODER_SIZE + DECODER_SIZE + TOKENS_SIZE
    }
}
