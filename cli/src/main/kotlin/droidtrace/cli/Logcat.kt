package droidtrace.cli

import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.validate
import droidtrace.adbcore.AdbTransport
import droidtrace.adbcore.DeviceState
import droidtrace.collectors.filterLogcat
import droidtrace.collectors.logcat
import droidtrace.diagnosticscore.LogLevel
import kotlinx.coroutines.flow.filter

internal class Logcat(
    transport: () -> AdbTransport,
) : AdbCommand("logcat", transport) {
    override fun help(context: Context) = "Stream threadtime logs from one Android device. Press Ctrl+C to stop."

    private val tag by option("--tag", help = "Match an exact, case-sensitive tag.").validate {
        require(it.isNotBlank()) { "Tag cannot be blank." }
    }
    private val level by option("--level", help = "Minimum priority: verbose, debug, info, warn, error, fatal or V/D/I/W/E/F.")
        .convert { value ->
            LogLevel.entries.firstOrNull { it.name.equals(value, true) || it.name.take(1).equals(value, true) }
                ?: fail("Expected verbose, debug, info, warn, error or fatal.")
        }
    private val packageName by option("--package", help = "Match the running package's main process at startup.").validate {
        require(Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)*").matches(it)) { "Invalid package name." }
    }

    override suspend fun run(adb: AdbTransport) {
        val devices = adb.listDevices()
        if (devices.isEmpty()) throw CliktError("No devices found. Connect a device or start an emulator.")
        val device = devices.singleOrNull() ?: throw CliktError("Multiple devices found. Connect only one device.")
        when (device.state) {
            DeviceState.UNAUTHORIZED -> throw CliktError("Device ${device.serial} is unauthorized. Accept the USB debugging prompt.")
            DeviceState.OFFLINE -> throw CliktError("Device ${device.serial} is offline. Reconnect it and try again.")
            DeviceState.UNKNOWN -> throw CliktError("Device ${device.serial} has an unknown connection state.")
            DeviceState.DEVICE -> Unit
        }

        val pids = packageName?.let { adb.packagePids(device.serial, it) }
        adb
            .logcat(device.serial)
            .filterLogcat(tag = tag, minLevel = level)
            .filter { pids == null || it.pid in pids }
            .collect { echo(it.raw) }
    }
}

private suspend fun AdbTransport.packagePids(
    serial: String,
    name: String,
): Set<Int> {
    val result = shell(serial, "pidof", name)
    val status = result.exitCode
    if ((status == null || status == 0 || status == 1) && result.stdout.isBlank() && result.stderr.isBlank()) {
        throw CliktError("No running process for $name. Start the app and try again.")
    }
    if (status != null && status != 0) {
        throw CliktError("pidof failed for $name: ${result.stderr.trim().ifEmpty { "exit $status" }}")
    }

    return result.stdout.trim().split(Regex("\\s+")).mapTo(mutableSetOf()) { token ->
        token.toIntOrNull()?.takeIf { it > 0 } ?: throw CliktError("Invalid PID from pidof for $name.")
    }
}
