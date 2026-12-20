package droidtrace.cli

import com.github.ajalt.clikt.testing.test
import droidtrace.adbcore.AdbTransport
import droidtrace.adbcore.Device
import droidtrace.adbcore.DeviceState
import droidtrace.adbcore.ShellResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class LogcatTest {
    private val online = Device("test", DeviceState.DEVICE)
    private val warning = "12-20 09:00:00.001 42 12 W Example: warning"
    private val errorLine = "12-20 09:00:00.002 43 13 E Example: error"

    @Test
    fun combinesFiltersAndMatchesAllReturnedPids() {
        val adb =
            FakeAdb(
                lookup = ShellResult("42  43\n", "", 0),
                logs =
                    flowOf(
                        warning,
                        warning.replace(" W ", " I "),
                        warning.replace("Example", "example"),
                        warning.replace("42", "44"),
                        errorLine,
                    ),
            )
        val result = droidTrace { adb }.test("logcat --package com.example --level Warn --tag Example")
        assertEquals(0, result.statusCode)
        assertEquals(listOf(warning, errorLine), result.stdout.trimEnd().lines())
    }

    @Test
    fun optionalFiltersSkipPidLookup() {
        val adb = FakeAdb(logs = flowOf("--------- beginning of main", warning, errorLine))
        val all = droidTrace { adb }.test("logcat")
        assertEquals(listOf(warning, errorLine), all.stdout.trimEnd().lines())
        assertEquals(errorLine, droidTrace { adb }.test("logcat --level E").stdout.trimEnd())
    }

    @Test
    fun rejectsInvalidOptionsBeforeOpeningAdb() {
        for (args in listOf("--level noisy", "--package -bad", "--package com..example")) {
            val result = droidTrace { throw AssertionError("Unexpected ADB lookup") }.test("logcat $args")
            assertNotEquals(0, result.statusCode)
        }
    }

    @Test
    fun reportsMissingAdb() {
        val result = droidTrace { error("Could not find adb") }.test("logcat")
        assertNotEquals(0, result.statusCode)
        assertContains(result.stderr, "Could not find adb")
    }

    @Test
    fun requiresOneOnlineDevice() {
        val cases =
            listOf(
                emptyList<Device>() to "No devices",
                listOf(online, online.copy(serial = "second")) to "Multiple devices",
                listOf(online.copy(state = DeviceState.OFFLINE)) to "offline",
                listOf(online.copy(state = DeviceState.UNAUTHORIZED)) to "unauthorized",
                listOf(online.copy(state = DeviceState.UNKNOWN)) to "unknown",
            )
        for ((devices, reason) in cases) {
            val result = droidTrace { FakeAdb(devices) }.test("logcat")
            assertNotEquals(0, result.statusCode)
            assertContains(result.stderr, reason)
        }
    }

    @Test
    fun failedLookupNeverStreamsUnfilteredLogs() {
        val cases =
            listOf(
                ShellResult("", "", 1) to "No running process",
                ShellResult("", "pidof: not found", 127) to "pidof: not found",
                ShellResult("42 bad", "", 0) to "Invalid PID",
            )
        for ((lookup, reason) in cases) {
            val result = droidTrace { FakeAdb(lookup = lookup) }.test("logcat --package com.example")
            assertNotEquals(0, result.statusCode)
            assertContains(result.stderr, reason)
        }
    }

    @Test
    fun reportsStreamFailure() {
        val result = droidTrace { FakeAdb(logs = flow { throw IOException("disconnected") }) }.test("logcat")
        assertNotEquals(0, result.statusCode)
        assertContains(result.stderr, "disconnected")
    }

    @Test
    fun propagatesCancellation() {
        val adb = FakeAdb(logs = flow { throw CancellationException("cancelled") })
        assertFailsWith<CancellationException> { droidTrace { adb }.test("logcat") }
    }

    private inner class FakeAdb(
        val devices: List<Device> = listOf(online),
        val lookup: ShellResult? = null,
        val logs: Flow<String>? = null,
    ) : AdbTransport {
        override suspend fun listDevices() = devices

        override suspend fun shell(
            serial: String,
            command: String,
            vararg args: String,
        ): ShellResult {
            assertEquals(online.serial, serial)
            assertEquals("pidof", command)
            assertEquals(listOf("com.example"), args.toList())
            return checkNotNull(lookup)
        }

        override fun stream(
            serial: String,
            command: String,
            vararg args: String,
        ): Flow<String> {
            assertEquals(online.serial, serial)
            assertEquals("logcat", command)
            assertEquals(listOf("-v", "threadtime"), args.toList())
            return checkNotNull(logs)
        }
    }
}
