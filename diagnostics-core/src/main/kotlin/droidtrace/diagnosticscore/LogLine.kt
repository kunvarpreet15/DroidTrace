package droidtrace.diagnosticscore

import java.time.LocalTime
import java.time.MonthDay

/** Default threadtime carries neither a year nor a time zone. */
data class LogLine(
    val date: MonthDay,
    val time: LocalTime,
    val pid: Int,
    val tid: Int,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val raw: String,
)

/** Ordered from least to most severe for minimum-level filters. */
enum class LogLevel {
    VERBOSE,
    DEBUG,
    INFO,
    WARN,
    ERROR,
    FATAL,
}
