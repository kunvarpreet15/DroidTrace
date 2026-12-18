package droidtrace.adbcore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

/** Connects to an already running local ADB server. Each operation owns its socket. */
class SocketAdbTransport(
    port: Int = 5037,
) : AdbTransport {
    private val address = InetSocketAddress("127.0.0.1", port)

    suspend fun serverVersion(): Int = parseHex(query("host:version"))

    override suspend fun listDevices(): List<Device> = query("host:devices-l").lineSequence().mapNotNull(::parseDevice).toList()

    override suspend fun shell(
        serial: String,
        command: String,
        vararg args: String,
    ): ShellResult =
        openShell(serial, remoteCommand(command, args), streaming = false) { input, protocol ->
            val stdout = input.bufferedReader().readText()
            if (protocol == null) {
                parseShellResult(stdout, "")
            } else {
                ShellResult(stdout, protocol.stderr(), protocol.exitCode)
            }
        }

    override fun stream(
        serial: String,
        command: String,
        vararg args: String,
    ): Flow<String> =
        channelFlow {
            openShell(serial, remoteCommand(command, args), streaming = true) { input, protocol ->
                val reader = input.bufferedReader()
                while (true) send(reader.readLine() ?: break)
                if (protocol != null && protocol.exitCode != 0) {
                    throw IOException("Remote command exited with code ${protocol.exitCode}: ${protocol.stderr().trim()}")
                }
            }
        }

    private suspend fun query(service: String): String =
        connected { socket ->
            socket.request(service)
            socket.input.readPayload()
        }

    private suspend fun <T> openShell(
        serial: String,
        remote: String,
        streaming: Boolean,
        block: suspend (InputStream, ShellV2InputStream?) -> T,
    ): T {
        require(serial.isNotBlank() && '\u0000' !in serial) { "Invalid device serial" }
        val v2 = "shell_v2" in query("host-serial:$serial:features").split(',')
        return connected { socket ->
            socket.request("host:transport:$serial")
            val service =
                when {
                    v2 -> "shell,v2,raw:$remote"
                    streaming -> "shell:$remote"
                    else -> "shell:${withExitStatus(remote)}"
                }
            socket.request(service)
            socket.allowIdle()
            val protocol = if (v2) socket.startShellV2(streaming) else null
            block(protocol ?: socket.input, protocol)
        }
    }

    private suspend fun <T> connected(block: suspend (AdbConnection) -> T): T =
        withContext(Dispatchers.IO) {
            // Await in the parent so cancellation closes the socket before joining a blocked reader.
            Socket().use { socket ->
                async {
                    try {
                        socket.connect(address, 5000)
                        socket.soTimeout = 10000
                        block(AdbConnection(socket))
                    } catch (failure: IOException) {
                        // Closing a blocked socket during cancellation also throws IOException.
                        ensureActive()
                        throw failure
                    }
                }.await()
            }
        }
}

private class AdbConnection(
    private val socket: Socket,
) {
    val input = DataInputStream(socket.getInputStream().buffered())
    private val output = socket.getOutputStream().buffered()

    fun request(service: String) {
        val bytes = service.encodeToByteArray()
        require(bytes.size in 1..0xffff) { "ADB service must fit a four-digit hex length" }
        output.write(
            bytes.size
                .toString(16)
                .padStart(4, '0')
                .encodeToByteArray(),
        )
        output.write(bytes)
        output.flush()
        when (val status = input.readText(4)) {
            "OKAY" -> Unit
            "FAIL" -> throw IOException("ADB server: ${input.readPayload()}")
            else -> throw IOException("Invalid ADB status: $status")
        }
    }

    fun allowIdle() {
        socket.soTimeout = 0
    }

    fun startShellV2(streaming: Boolean): ShellV2InputStream {
        // CLOSE_STDIN packet with a zero-length payload.
        output.write(byteArrayOf(4, 0, 0, 0, 0))
        output.flush()
        return ShellV2InputStream(input, streaming)
    }
}

private fun DataInputStream.readText(size: Int): String = ByteArray(size).also { readFully(it) }.decodeToString()

private fun DataInputStream.readPayload(): String = readText(parseHex(readText(4)))

private fun parseHex(value: String): Int {
    if (value.length != 4 || value.any { it !in "0123456789abcdefABCDEF" }) {
        throw IOException("Invalid ADB hexadecimal field: $value")
    }
    return value.toInt(16)
}
