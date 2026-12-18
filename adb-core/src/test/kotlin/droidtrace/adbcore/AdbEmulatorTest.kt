package droidtrace.adbcore

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdbEmulatorTest {
    @Test
    fun subprocessTransport() = verifyTransport("subprocess") { SubprocessAdbTransport() }

    @Test
    fun socketTransport() = verifyTransport("socket") { SocketAdbTransport() }

    private fun verifyTransport(
        name: String,
        create: () -> AdbTransport,
    ) {
        val serial = System.getenv("DROIDTRACE_TEST_SERIAL").orEmpty()
        assumeTrue("Set DROIDTRACE_TEST_SERIAL to run the $name integration test", serial.isNotBlank())
        val adb = create()
        runBlocking {
            withTimeout(20000) {
                if (adb is SocketAdbTransport) {
                    assertTrue(adb.serverVersion() > 0)
                    assertEquals(ShellResult("out", "err", 9), adb.shell(serial, "sh", "-c", "printf out; printf err >&2; exit 9"))
                }
                assertTrue(adb.listDevices().any { it.serial == serial && it.state == DeviceState.DEVICE })
                val literal = "it's a test; \$HOME"
                assertEquals(ShellResult(literal, "", 0), adb.shell(serial, "printf", "%s", literal))
                assertEquals(7, adb.shell(serial, "sh", "-c", "exit 7").exitCode)
                assertTrue(adb.stream(serial, "logcat", "-T", "1").first().isNotBlank())
            }
        }
    }
}
