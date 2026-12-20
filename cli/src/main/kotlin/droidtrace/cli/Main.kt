package droidtrace.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import droidtrace.adbcore.AdbTransport
import droidtrace.adbcore.SubprocessAdbTransport
import kotlinx.coroutines.runBlocking
import java.io.IOException

fun main(args: Array<String>) = droidTrace { SubprocessAdbTransport() }.main(args)

internal fun droidTrace(transport: () -> AdbTransport): CliktCommand = DroidTrace().subcommands(Devices(transport), Logcat(transport))

private class DroidTrace : CliktCommand(name = "droidtrace") {
    override fun run() = Unit
}

internal abstract class AdbCommand(
    name: String,
    private val transport: () -> AdbTransport,
) : CliktCommand(name = name) {
    final override fun run() {
        val adb =
            try {
                transport()
            } catch (e: IllegalStateException) {
                throw CliktError(e.message ?: "Could not locate adb")
            }
        try {
            runBlocking { run(adb) }
        } catch (e: IOException) {
            throw CliktError("ADB failed: ${e.message}")
        }
    }

    protected abstract suspend fun run(adb: AdbTransport)
}

private class Devices(
    transport: () -> AdbTransport,
) : AdbCommand("devices", transport) {
    override fun help(context: Context) = "List Android devices and their ADB connection states."

    override suspend fun run(adb: AdbTransport) {
        val devices = adb.listDevices()
        if (devices.isEmpty()) {
            echo("No devices found.")
            return
        }
        val serialWidth = devices.maxOf { it.serial.length }
        for (device in devices) {
            val model = device.model?.let { " model:$it" }.orEmpty()
            echo("${device.serial.padEnd(serialWidth)}  ${device.state.name.lowercase()}$model")
        }
    }
}
