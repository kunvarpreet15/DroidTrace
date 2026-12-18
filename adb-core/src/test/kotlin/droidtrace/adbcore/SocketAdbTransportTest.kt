package droidtrace.adbcore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SocketAdbTransportTest {
    @Test
    fun readsFragmentedVersionAndLongDeviceListing() =
        exercise(
            server = {
                serve("host:version") {
                    for (byte in "OKAY0004002a".encodeToByteArray()) getOutputStream().write(byte.toInt())
                }
                serve("host:devices-l") {
                    reply("usb device model:Pixel device:emu product:sdk\r\nwifi offline\n")
                }
            },
        ) {
            assertEquals(42, serverVersion())
            assertEquals(
                listOf(Device("usb", DeviceState.DEVICE, "Pixel", "sdk", "emu"), Device("wifi", DeviceState.OFFLINE)),
                listDevices(),
            )
        }

    @Test
    fun exposesFailureReasonAndRejectsInvalidOrTruncatedResponses() =
        exercise(
            server = {
                for (response in listOf("FAIL0007offline", "NOPE", "OKAY00x1", "OKAY0004ab")) {
                    serve("host:devices-l") { writeText(response) }
                }
            },
        ) {
            val error = assertFailsWith<IOException> { listDevices() }
            assertContains(error.message.orEmpty(), "offline")
            repeat(2) { assertFailsWith<IOException> { listDevices() } }
            assertFailsWith<EOFException> { listDevices() }
        }

    @Test
    fun legacyShellUsesUtf8ByteLengthAndRestoresExitStatus() =
        exercise(
            server = {
                serve("host-serial:usb:features") { reply("cmd,stat_v2") }
                serve("host:transport:usb") {
                    writeText("OKAY")
                    expect("shell:( 'echo' 'hé llo' ); printf '\\n%d' \$?")
                    writeText("OKAYhé llo\n\n23")
                }
            },
        ) {
            assertEquals(ShellResult("hé llo\n", "", 23), shell("usb", "echo", "hé llo"))
        }

    @Test
    fun decodesUtf8AcrossPacketsAndKeepsStderrSeparate() =
        exercise(
            server = {
                shellV2 {
                    packet(1, byteArrayOf(0xc3.toByte()))
                    packet(2, "warning".encodeToByteArray())
                    packet(1, byteArrayOf(0xa9.toByte()))
                    packet(3, byteArrayOf(255.toByte()))
                }
            },
        ) {
            assertEquals(ShellResult("é", "warning", 255), shell("usb", "logcat"))
        }

    @Test
    fun reportsStreamExitAndHandlesSplitLines() =
        exercise(
            server = {
                shellV2 {
                    packet(1, "one\r".encodeToByteArray())
                    packet(1, "\n\ntwo".encodeToByteArray())
                    packet(3, byteArrayOf(0))
                }
                shellV2 {
                    packet(2, "denied".encodeToByteArray())
                    packet(3, byteArrayOf(1))
                }
            },
        ) {
            val logs = stream("usb", "logcat")
            assertEquals(listOf("one", "", "two"), logs.toList())
            val error = assertFailsWith<IOException> { logs.toList() }
            assertContains(error.message.orEmpty(), "denied")
        }

    @Test
    fun cancellationClosesSocketWhileWaitingForNextPacket() =
        exercise(
            server = {
                shellV2 {
                    packet(1, "ready\n".encodeToByteArray())
                    assertEquals(-1, getInputStream().read())
                }
            },
        ) {
            assertEquals("ready", stream("usb", "logcat").first())
        }

    @Test
    fun rejectsInvalidPacketSizesAndMissingExit() =
        exercise(
            server = {
                shellV2 { getOutputStream().write(byteArrayOf(1, -1, -1, -1, -1)) }
                shellV2 { packet(1, "partial".encodeToByteArray()) }
            },
        ) {
            assertFailsWith<IOException> { shell("usb", "logcat") }
            assertFailsWith<EOFException> { shell("usb", "logcat") }
        }

    private fun exercise(
        server: ServerSocket.() -> Unit,
        client: suspend SocketAdbTransport.() -> Unit,
    ) {
        ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 5000
            runBlocking {
                withTimeout(10000) {
                    launch(Dispatchers.IO) { listener.server() }
                    SocketAdbTransport(listener.localPort).client()
                }
            }
        }
    }

    private fun ServerSocket.serve(
        service: String,
        respond: Socket.() -> Unit,
    ) {
        accept().use {
            it.soTimeout = 5000
            it.expect(service)
            it.respond()
        }
    }

    private fun ServerSocket.shellV2(respond: Socket.() -> Unit) {
        serve("host-serial:usb:features") { reply("cmd,shell_v2,stat_v2") }
        serve("host:transport:usb") {
            writeText("OKAY")
            expect("shell,v2,raw:'logcat'")
            writeText("OKAY")
            assertContentEquals(byteArrayOf(4, 0, 0, 0, 0), getInputStream().readNBytes(5))
            respond()
        }
    }

    private fun Socket.expect(service: String) {
        val input = DataInputStream(getInputStream())
        val size = input.readNBytes(4).decodeToString().toInt(16)
        assertEquals(service.encodeToByteArray().size, size)
        assertEquals(service, input.readNBytes(size).decodeToString())
    }

    private fun Socket.reply(value: String) {
        writeText("OKAY%04x%s".format(value.encodeToByteArray().size, value))
    }

    private fun Socket.writeText(value: String) = getOutputStream().write(value.encodeToByteArray())

    private fun Socket.packet(
        id: Int,
        bytes: ByteArray,
    ) {
        val output = DataOutputStream(getOutputStream())
        output.writeByte(id)
        output.writeInt(Integer.reverseBytes(bytes.size))
        output.write(bytes)
    }
}
