package droidtrace.adbcore

import java.io.IOException

// The Android shell parses the remote command as a single string.
internal fun remoteCommand(
    command: String,
    args: Array<out String>,
): String {
    require(command.isNotBlank()) { "Command must not be blank" }
    return (listOf(command) + args).joinToString(" ") {
        require('\u0000' !in it) { "Shell arguments cannot contain NUL" }
        "'" + it.replace("'", "'\\''") + "'"
    }
}

private val whitespace = Regex("\\s+")

internal fun parseDevice(line: String): Device? {
    val fields = line.trim().split(whitespace)
    if (fields.size < 2 || line.startsWith("List of devices attached") || line.startsWith("*")) return null
    val metadata = fields.drop(2).associate { it.substringBefore(':') to it.substringAfter(':') }
    return Device(fields[0], DeviceState.fromAdb(fields[1]), metadata["model"], metadata["product"], metadata["device"])
}

// Capture remote status even when the transport merges stderr and stdout.
internal fun withExitStatus(remote: String): String = "( $remote ); printf '\\n%d' \$?"

internal fun parseShellResult(
    stdout: String,
    stderr: String,
): ShellResult {
    val separator = stdout.lastIndexOf('\n')
    val status = stdout.substring(separator + 1).toIntOrNull()
    if (separator < 0 || status == null) throw IOException("Missing remote exit status from adb shell")
    return ShellResult(stdout.substring(0, separator), stderr, status)
}
