package droidtrace.adbcore

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SubprocessAdbTransportTest {
    private val serial = "emulator-5554"
    private val java = Path.of(System.getProperty("java.home"), "bin", "java")
    private val classpath =
        listOf(FakeAdb::class.java, Unit::class.java).joinToString(File.pathSeparator) {
            File(
                it.protectionDomain.codeSource.location
                    .toURI(),
            ).path
        }
    private val adb = SubprocessAdbTransport(listOf(java.toString(), "-cp", classpath, FakeAdb::class.java.name))

    @Test
    fun listsDevicesWithOptionalMetadata() {
        runBlocking {
            assertEquals(
                listOf(
                    Device(serial, DeviceState.DEVICE, "Pixel_10", "sdk", "emu"),
                    Device("serial2", DeviceState.OFFLINE),
                    Device("serial3", DeviceState.UNAUTHORIZED),
                    Device("serial4", DeviceState.UNKNOWN),
                ),
                adb.listDevices(),
            )
        }
    }

    @Test
    fun quotesLiteralArgumentsAndPreservesOutputAndRemoteStatus() {
        runBlocking {
            val result = withTimeout(10000) { adb.shell(serial, "echo", "a b", "it's", "", "\$HOME; id") }
            assertEquals("( 'echo' 'a b' 'it'\\''s' '' '\$HOME; id' ); printf '\\n%d' \$?\n", result.stdout)
            assertEquals("e".repeat(200000), result.stderr)
            assertEquals(17, result.exitCode)
        }
    }

    @Test
    fun rejectsTransportFailuresAndMissingStatus() {
        runBlocking {
            val error = assertFailsWith<IOException> { adb.shell(serial, "missing") }
            assertContains(error.message.orEmpty(), "device offline")
            assertFailsWith<IOException> { adb.shell(serial, "truncated") }
        }
    }

    @Test
    fun streamsBlankAndUnterminatedLinesOnEachCollection() {
        runBlocking {
            val lines = adb.stream(serial, "lines")
            repeat(2) { assertEquals(listOf("one", "", "two"), lines.toList()) }
        }
    }

    @Test
    fun stoppingCollectionReapsBlockedProcess() {
        runBlocking {
            val pid = withTimeout(10000) { adb.stream(serial, "follow").first().toLong() }
            assertFalse(ProcessHandle.of(pid).map { it.isAlive }.orElse(false))
        }
    }

    @Test
    fun reportsNonzeroStreamExitEvenWithLargeStderr() {
        runBlocking {
            val error = assertFailsWith<IOException> { withTimeout(10000) { adb.stream(serial, "fail").toList() } }
            assertContains(error.message.orEmpty(), "disconnected")
        }
    }
}
