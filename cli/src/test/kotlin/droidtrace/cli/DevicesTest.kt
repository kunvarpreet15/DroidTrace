package droidtrace.cli

import com.github.ajalt.clikt.testing.test
import droidtrace.adbcore.AdbTransport
import droidtrace.adbcore.Device
import droidtrace.adbcore.DeviceState
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class DevicesTest {
    @Test
    fun emptyListingIsSuccessful() {
        val result = droidTrace { FakeAdb { emptyList() } }.test("devices")

        assertEquals(0, result.statusCode)
        assertEquals("No devices found.", result.stdout.trimEnd())
    }

    @Test
    fun listsAllStatesInTransportOrderWithOptionalModels() {
        val devices =
            listOf(
                Device("emulator-5554", DeviceState.DEVICE, model = "Pixel_8"),
                Device("abc", DeviceState.OFFLINE),
                Device("xyz", DeviceState.UNAUTHORIZED),
                Device("other", DeviceState.UNKNOWN),
            )
        val result = droidTrace { FakeAdb { devices } }.test("devices")

        assertEquals(0, result.statusCode)
        assertEquals(
            listOf(
                "emulator-5554  device model:Pixel_8",
                "abc            offline",
                "xyz            unauthorized",
                "other          unknown",
            ),
            result.stdout.trimEnd().lines(),
        )
    }

    @Test
    fun helpDoesNotRequireAdb() {
        val result = droidTrace { error("Missing adb") }.test("devices --help")

        assertEquals(0, result.statusCode)
        assertContains(result.stdout, "List Android devices")
    }

    @Test
    fun reportsMissingAdb() {
        val result = droidTrace { error("Could not find adb") }.test("devices")

        assertNotEquals(0, result.statusCode)
        assertContains(result.stderr, "Could not find adb")
    }

    @Test
    fun reportsListingFailure() {
        val result = droidTrace { FakeAdb { throw IOException("server unavailable") } }.test("devices")

        assertNotEquals(0, result.statusCode)
        assertContains(result.stderr, "server unavailable")
        assertEquals("", result.stdout)
    }

    private class FakeAdb(
        private val listing: () -> List<Device>,
    ) : AdbTransport {
        override suspend fun listDevices() = listing()

        override suspend fun shell(
            serial: String,
            command: String,
            vararg args: String,
        ): Nothing = error("Unexpected shell command")

        override fun stream(
            serial: String,
            command: String,
            vararg args: String,
        ): Nothing = error("Unexpected stream")
    }
}
