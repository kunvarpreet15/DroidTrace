package droidtrace.adbcore

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AdbExecutableTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val windows = File.separatorChar == '\\'
    private val filename = if (windows) "adb.exe" else "adb"

    private fun executable(directory: Path): Path {
        val file = Files.createFile(Files.createDirectories(directory).resolve(filename))
        if (!windows) check(file.toFile().setExecutable(true))
        return file
    }

    @Test
    fun firstExecutableOnPathWinsOverBothSdks() {
        val first = executable(temp.newFolder("tools with spaces").toPath())
        val second = executable(temp.newFolder("other").toPath())
        val sdk = temp.newFolder("sdk").toPath()
        executable(sdk.resolve("platform-tools"))
        val environment =
            mapOf(
                (if (windows) "Path" else "PATH") to
                    listOf(first.parent, second.parent).joinToString(File.pathSeparator),
                "ANDROID_HOME" to sdk.toString(),
                "ANDROID_SDK_ROOT" to sdk.toString(),
            )
        assertEquals(first, AdbExecutable.find(environment))
    }

    @Test
    fun skipsMalformedEntriesDirectoriesAndNonExecutableFiles() {
        val invalid = temp.newFolder("invalid").toPath()
        Files.createDirectory(invalid.resolve(filename))
        val blocked = temp.newFolder("blocked").toPath()
        if (!windows) Files.createFile(blocked.resolve(filename))
        val valid = executable(temp.newFolder("valid").toPath())
        val last = if (windows) "\"${valid.parent}\"" else valid.parent.toString()
        val path = listOf("", "bad\u0000path", invalid, blocked, last).joinToString(File.pathSeparator)
        assertEquals(valid, AdbExecutable.find(mapOf("PATH" to path)))
    }

    @Test
    fun prefersAndroidHomeWhenBothSdksAreValid() {
        val home = temp.newFolder("home").toPath()
        val root = temp.newFolder("root").toPath()
        val expected = executable(home.resolve("platform-tools"))
        executable(root.resolve("platform-tools"))
        val environment = mapOf("ANDROID_HOME" to home.toString(), "ANDROID_SDK_ROOT" to root.toString())
        assertEquals(expected, AdbExecutable.find(environment))
    }

    @Test
    fun fallsBackToSdkRootWhenHomeHasNoPlatformTools() {
        val root = temp.newFolder("sdk root").toPath()
        val expected = executable(root.resolve("platform-tools"))
        val environment =
            mapOf(
                "PATH" to " ",
                "ANDROID_HOME" to temp.newFolder("empty").absolutePath,
                "ANDROID_SDK_ROOT" to root.toString(),
            )
        assertEquals(expected, AdbExecutable.find(environment))
    }

    @Test
    fun explainsHowToFixMissingAdb() {
        val failure = assertFailsWith<IllegalStateException> { AdbExecutable.find(emptyMap()) }
        assertContains(failure.message.orEmpty(), "Platform-Tools")
        assertContains(failure.message.orEmpty(), "PATH")
        assertContains(failure.message.orEmpty(), "ANDROID_HOME")
        assertContains(failure.message.orEmpty(), "ANDROID_SDK_ROOT")
    }
}
