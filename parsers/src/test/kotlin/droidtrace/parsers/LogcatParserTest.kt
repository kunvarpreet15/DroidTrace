package droidtrace.parsers

import droidtrace.diagnosticscore.LogLevel
import java.time.LocalTime
import java.time.MonthDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogcatParserTest {
    @Test
    fun parsesEmulatorRecordsAndPreservesStackFrames() {
        val fixture = checkNotNull(javaClass.getResourceAsStream("/37/emulator/logcat-threadtime.txt"))
        val raw = fixture.bufferedReader().use { it.readLines() }
        val lines = raw.mapNotNull(LogcatParser::parse)
        assertEquals(9, lines.size)
        assertEquals(raw.filterNot { it.startsWith("---------") }, lines.map { it.raw })
        assertEquals(listOf("VERBOSE", "DEBUG", "INFO", "WARN"), lines.take(4).map { it.level.name })
        assertEquals("skia", lines[3].tag)
        val error = lines[6]
        assertEquals(MonthDay.of(12, 18), error.date)
        assertEquals(LocalTime.of(18, 44, 36, 962000000), error.time)
        assertEquals(685, error.pid)
        assertEquals(786, error.tid)
        assertEquals(LogLevel.ERROR, error.level)
        assertEquals("SystemServiceRegistry", error.tag)
        assertTrue(error.message.endsWith("Exception: No service published for: jobscheduler"))
        assertTrue(lines.takeLast(2).all { it.message.startsWith("\tat android.") && it.tag == error.tag })
    }

    @Test
    fun handlesFatalMessagesEmptyMessagesAndFractionalSeconds() {
        val line = assertNotNull(LogcatParser.parse("02-29 00:00:00.123456 0 1 F tag:part:  hello: world\r"))
        assertEquals(LogLevel.FATAL, line.level)
        assertEquals(123456000, line.time.nano)
        assertEquals("tag:part", line.tag)
        assertEquals(" hello: world", line.message)
        assertEquals("", LogcatParser.parse("12-31 23:59:59.999 1 1 I Test: ")?.message)
    }

    @Test
    fun rejectsMalformedInputWithoutThrowing() {
        listOf(
            "",
            "--------- beginning of main",
            "02-30 00:00:00.000 1 2 D Test: invalid day",
            "01-01 24:00:00.000 1 2 D Test: invalid time",
            "01-01 00:00:00.000 99999999999 1 D Test: overflow",
            "01-01 00:00:00.000 1 2 X Test: invalid level",
            "01-01 00:00:00.000 1 2 D truncated",
        ).forEach { assertNull(LogcatParser.parse(it), it) }
    }
}
