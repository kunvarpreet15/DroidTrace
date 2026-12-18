package droidtrace.parsers

import droidtrace.diagnosticscore.LogLevel
import droidtrace.diagnosticscore.LogLine
import java.time.DateTimeException
import java.time.LocalTime
import java.time.MonthDay

object LogcatParser {
    private val header =
        Regex(
            """(\d{2})-(\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d{1,9})\s+(\d+)\s+(\d+)\s+([VDIWEFA]) (.*?):(?: |$)(.*)""",
        )

    /** Parse one threadtime record. Buffer banners and malformed lines return null. */
    fun parse(raw: String): LogLine? {
        val fields = header.matchEntire(raw.removeSuffix("\r"))?.groupValues ?: return null
        val level =
            when (fields[6]) {
                "V" -> LogLevel.VERBOSE
                "D" -> LogLevel.DEBUG
                "I" -> LogLevel.INFO
                "W" -> LogLevel.WARN
                "E" -> LogLevel.ERROR
                "F", "A" -> LogLevel.FATAL
                else -> return null
            }
        return try {
            LogLine(
                date = MonthDay.of(fields[1].toInt(), fields[2].toInt()),
                time = LocalTime.parse(fields[3]),
                pid = fields[4].toIntOrNull() ?: return null,
                tid = fields[5].toIntOrNull() ?: return null,
                level = level,
                tag = fields[7].trim(),
                message = fields[8],
                raw = raw,
            )
        } catch (_: DateTimeException) {
            null
        }
    }
}
