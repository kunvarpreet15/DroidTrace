package droidtrace.collectors

import droidtrace.adbcore.AdbTransport
import droidtrace.diagnosticscore.LogLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LogcatTest {
    private class StubTransport(
        val output: Flow<String>,
    ) : AdbTransport {
        override suspend fun listDevices() = error("unexpected device query")

        override suspend fun shell(
            serial: String,
            command: String,
            vararg args: String,
        ) = error("unexpected shell command")

        override fun stream(
            serial: String,
            command: String,
            vararg args: String,
        ): Flow<String> {
            assertEquals("test-device", serial)
            assertEquals("logcat", command)
            assertEquals(listOf("-v", "threadtime"), args.toList())
            return output
        }
    }

    @Test
    fun combinesAllFiltersAndSkipsMalformedLines() {
        val output =
            flow {
                emit("--------- beginning of main")
                emit("01-01 10:00:00.000 12 1 I UI: slow 1")
                emit("01-01 10:00:00.001 12 1 W UI: slow 2")
                emit("01-01 10:00:00.002 12 1 E UIThread: slow 3")
                emit("bad data")
                emit("01-01 10:00:00.003 13 12 E UI: slow 4")
                emit("01-01 10:00:00.004 12 1 E UI: fast")
                emit("01-01 10:00:00.005 12 1 E UI: frame slow 5")
            }
        runBlocking {
            val logs = StubTransport(output).logcat("test-device")
            assertEquals(6, logs.filterLogcat().toList().size)
            val matches = logs.filterLogcat("UI", LogLevel.WARN, 12, Regex("slow \\d"))
            assertEquals(listOf("slow 2", "frame slow 5"), matches.toList().map { it.message })
        }
    }

    @Test
    fun firstMatchCancelsUpstreamAndRecollectionRestartsIt() {
        var stops = 0
        val output =
            flow {
                try {
                    emit("01-01 10:00:00.000 12 1 E UI: now")
                    error("read past first match")
                } finally {
                    stops++
                }
            }
        val logs = StubTransport(output).logcat("test-device").filterLogcat(tag = "UI")
        assertEquals(0, stops)
        runBlocking {
            repeat(2) { assertEquals("now", logs.first().message) }
        }
        assertEquals(2, stops)
    }

    @Test
    fun propagatesTransportFailures() {
        val adb = StubTransport(flow { throw IOException("disconnected") })
        assertFailsWith<IOException> { runBlocking { adb.logcat("test-device").toList() } }
    }
}
