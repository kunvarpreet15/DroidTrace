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
        // The final printf succeeds even if the remote command fails. A nonzero adb
        // exit then means the transport failed, including on shells without shell v2.
        val invocation = shellArgs(serial, "( $remote ); printf '\\n%d' \$?")
        val (stdout, stderr) = runAdb(invocation) { it.readText() }
        val separator = stdout.lastIndexOf('\n')
        val status = stdout.substring(separator + 1).toIntOrNull()
        if (separator < 0 || status == null) throw IOException("Missing remote exit status from adb shell")
        return ShellResult(stdout.substring(0, separator), stderr, status)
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

// ProcessBuilder separates host arguments, but Android's shell parses the remote string again.
private fun remoteCommand(
    command: String,
    args: Array<out String>,
): String {
    require(command.isNotBlank()) { "Command must not be blank" }
    return (listOf(command) + args).joinToString(" ") {
        require('\u0000' !in it) { "Shell arguments cannot contain NUL" }
        "'" + it.replace("'", "'\\''") + "'"
    }
}

private val whitespace = Regex("\\s+")

private fun parseDevice(line: String): Device? {
    val fields = line.trim().split(whitespace)
    if (fields.size < 2 || line.startsWith("List of devices attached") || line.startsWith("*")) return null
    val metadata = fields.drop(2).associate { it.substringBefore(':') to it.substringAfter(':') }
    return Device(fields[0], DeviceState.fromAdb(fields[1]), metadata["model"], metadata["product"], metadata["device"])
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
