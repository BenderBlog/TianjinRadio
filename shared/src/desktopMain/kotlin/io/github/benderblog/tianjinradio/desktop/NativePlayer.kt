package io.github.benderblog.tianjinradio.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.nio.ByteBuffer
import java.nio.ByteOrder

class NativePlayer(scope: CoroutineScope, onEvent: (String) -> Unit, onAudio: (String, FloatArray) -> Unit) : Closeable {
    private val executable = System.getProperty("tianjin.player") ?: run {
        val directory = requireNotNull(System.getProperty("compose.application.resources.dir"))
        val name = if (System.getProperty("os.name").startsWith("Windows")) "radio-player.exe" else "radio-player"
        val source = File(directory, name)
        val temporaryDirectory = Files.createTempDirectory("tianjin-radio-").toFile().apply { deleteOnExit() }
        val copy = File(temporaryDirectory, name).apply { deleteOnExit() }
        Files.copy(source.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING)
        check(copy.setExecutable(true, true) || copy.canExecute()) { "Cannot run native player" }
        copy.absolutePath
    }
    private val process = ProcessBuilder(executable).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    private val input = process.outputStream.bufferedWriter()
    private val reader: Job = scope.launch(Dispatchers.IO) {
        process.inputStream.bufferedReader().useLines { lines -> lines.forEach { line ->
            if (line.startsWith("pcm ")) {
                val parts = line.split(' ', limit = 3)
                if (parts.size == 3) runCatching {
                    val bytes = Base64.getDecoder().decode(parts[2])
                    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                    onAudio(parts[1], FloatArray(bytes.size / 4) { buffer.float })
                }
            } else onEvent(line)
        } }
        onEvent("disconnected")
    }

    @Synchronized
    private fun send(command: String) {
        input.write(command)
        input.newLine()
        input.flush()
    }

    fun play(url: String) = send("play " + Base64.getEncoder().encodeToString(url.toByteArray()))
    fun pause() = send("pause")
    fun resume() = send("resume")
    fun speech(id: String) = send("speech $id")
    fun stopSpeech() = send("speech-off")

    override fun close() {
        runCatching { send("quit") }
        reader.cancel()
        process.destroy()
    }
}
