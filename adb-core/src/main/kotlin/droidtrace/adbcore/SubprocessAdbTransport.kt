package droidtrace.adbcore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.IOException
import java.nio.file.Path

/** Runs one platform-tools adb client per operation. The shared ADB server stays running. */
class SubprocessAdbTransport internal constructor(
    private val prefix: List<String>,
) : AdbTransport {
    constructor(executable: Path = AdbExecutable.find()) : this(listOf(executable.toString()))

    override suspend fun listDevices(): List<Device> =
        capture(listOf("devices", "-l"))
            .lineSequence()
            .mapNotNull(::parseDevice)
            .toList()

    override suspend fun shell(
        serial: String,
        command: String,
        vararg args: String,
    ): ShellResult {
        val remote = remoteCommand(command, args)
        val invocation = shellArgs(serial, withExitStatus(remote))
        val (stdout, stderr) = runAdb(invocation) { it.readText() }
        return parseShellResult(stdout, stderr)
    }

    override fun stream(
        serial: String,
        command: String,
        vararg args: String,
    ): Flow<String> =
        channelFlow {
            runAdb(shellArgs(serial, remoteCommand(command, args)), streaming = true) { reader ->
                while (true) send(reader.readLine() ?: break)
            }
        }

    private suspend fun capture(args: List<String>): String = runAdb(args) { it.readText() }.first

    private suspend fun <T> runAdb(
        args: List<String>,
        streaming: Boolean = false,
        readOutput: suspend (BufferedReader) -> T,
    ): Pair<T, String> =
        withContext(Dispatchers.IO) {
            val process = ProcessBuilder(prefix + args).start()
            try {
                process.outputStream.close()
                // Await readers from the parent so cancellation can kill adb even
                // when a blocking read is waiting for the next logcat line.
                val errors =
                    async {
                        process.errorStream.bufferedReader().use {
                            if (streaming) it.readTail() else it.readText()
                        }
                    }
                val output = async { process.inputStream.bufferedReader().use { readOutput(it) } }
                val result = output.await()
                val stderr = errors.await()
                val exit = runInterruptible { process.waitFor() }
                if (exit != 0) throw IOException("adb exited with code $exit: ${stderr.trim()}")
                result to stderr
            } finally {
                if (process.isAlive) process.destroyForcibly().waitFor()
            }
        }
}

private fun shellArgs(
    serial: String,
    remote: String,
): List<String> {
    require(serial.isNotBlank()) { "Device serial must not be blank" }
    return listOf("-s", serial, "shell", "-T", "-n", remote)
}

// Keep diagnostics bounded for long-running streams while draining the entire pipe.
private fun BufferedReader.readTail(): String {
    val buffer = CharArray(4096)
    val tail = StringBuilder()
    while (true) {
        val count = read(buffer)
        if (count < 0) return tail.toString()
        tail.append(buffer, 0, count)
        if (tail.length > buffer.size) tail.delete(0, tail.length - buffer.size)
    }
}
