package droidtrace.collectors

import droidtrace.adbcore.AdbTransport
import droidtrace.diagnosticscore.LogLevel
import droidtrace.diagnosticscore.LogLine
import droidtrace.parsers.LogcatParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull

/** Each collection starts a threadtime stream. Stack frames retain their individual headers. */
fun AdbTransport.logcat(serial: String): Flow<LogLine> = stream(serial, "logcat", "-v", "threadtime").mapNotNull(LogcatParser::parse)

/** All supplied conditions must match. Tag matching is exact and regex searches the message. */
fun Flow<LogLine>.filterLogcat(
    tag: String? = null,
    minLevel: LogLevel? = null,
    pid: Int? = null,
    regex: Regex? = null,
): Flow<LogLine> =
    filter { line ->
        (tag == null || line.tag == tag) &&
            (minLevel == null || line.level >= minLevel) &&
            (pid == null || line.pid == pid) &&
            (regex == null || regex.containsMatchIn(line.message))
    }
