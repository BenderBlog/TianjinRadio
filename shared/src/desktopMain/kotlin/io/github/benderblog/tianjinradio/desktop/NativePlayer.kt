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

class NativePlayer(scope: CoroutineScope, onEvent: (String) -> Unit) : Closeable {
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
        process.inputStream.bufferedReader().useLines { lines -> lines.forEach(onEvent) }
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

    override fun close() {
        runCatching { send("quit") }
        reader.cancel()
        process.destroy()
    }
}
