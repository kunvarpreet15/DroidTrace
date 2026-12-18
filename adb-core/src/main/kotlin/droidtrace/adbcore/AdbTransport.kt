package droidtrace.adbcore

import kotlinx.coroutines.flow.Flow

/** Device operations shared by the adb subprocess and ADB server transports. */
interface AdbTransport {
    /** Return a snapshot including offline and unauthorized devices. */
    suspend fun listDevices(): List<Device>

    /**
     * Run a command on the device identified by [serial]. Treat [args] as literal
     * arguments, preserving their boundaries when encoding the remote shell command.
     * Return nonzero remote exit codes in the result. Throw on transport failure.
     */
    suspend fun shell(
        serial: String,
        command: String,
        vararg args: String,
    ): ShellResult

    /**
     * Stream stdout lines without line terminators, using the same argument rules as [shell].
     * Each collection starts a new command. Cancellation must release the underlying
     * process or socket. Report transport failures and known nonzero exits to the collector.
     */
    fun stream(
        serial: String,
        command: String,
        vararg args: String,
    ): Flow<String>
}

/** Legacy ADB shells may merge stderr into stdout and omit the exit status. */
data class ShellResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int?,
)
