package droidtrace.adbcore

import java.io.File
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path

object AdbExecutable {
    private val windows = File.separatorChar == '\\'
    private val filename = if (windows) "adb.exe" else "adb"

    /** Search PATH in order, then the platform-tools directories of the configured SDKs. */
    fun find(environment: Map<String, String> = System.getenv()): Path {
        fun variable(name: String): String? =
            if (windows) {
                environment.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            } else {
                environment[name]
            }

        val path = variable("PATH").orEmpty().splitToSequence(File.pathSeparatorChar).mapNotNull(::directory)
        val sdkTools =
            sequenceOf("ANDROID_HOME", "ANDROID_SDK_ROOT")
                .mapNotNull(::variable)
                .mapNotNull(::directory)
                .map { it.resolve("platform-tools") }

        return (path + sdkTools)
            .map { it.resolve(filename) }
            .firstOrNull { Files.isRegularFile(it) && Files.isExecutable(it) }
            ?.toAbsolutePath()
            ?: error(
                "Could not find $filename. Install Android SDK Platform-Tools and add platform-tools " +
                    "to PATH or set ANDROID_HOME or ANDROID_SDK_ROOT to the SDK directory.",
            )
    }

    private fun directory(value: String): Path? {
        val raw = if (windows) value.removeSurrounding("\"") else value
        if (raw.isBlank()) return null
        return try {
            Path.of(raw)
        } catch (_: InvalidPathException) {
            null
        }
    }
}
