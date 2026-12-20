# DroidTrace

DroidTrace is a Kotlin/JVM project for diagnosing Android app performance. The
goal is to record a short session over Android Debug Bridge (ADB) and show
where memory grew, when frames slowed down, and whether the battery data
supports a drain estimate. Each finding will link back to the device output
that explains it.

**Current status.** The CLI can list devices and stream filtered logcat records.
The desktop app still prints a startup message.
Recording and analysis are still in development.

## Build and test

Install JDK 21 and run the Gradle wrapper from the project root. The first
build downloads dependencies. The default tests run without an Android SDK,
emulator or connected device.

```sh
./gradlew build
```

On Windows, run `.\gradlew.bat build` from PowerShell. The build runs unit
tests and ktlint across all eight modules.

| Command | Purpose |
| --- | --- |
| `./gradlew test` | Run unit tests |
| `./gradlew ktlintCheck` | Check Kotlin source and Gradle Kotlin DSL formatting |
| `./gradlew ktlintFormat` | Apply automatic formatting fixes |
| `./gradlew :cli:run` | Check the CLI entry point |
| `./gradlew :desktop:run` | Check the desktop entry point |

## Use the CLI

Install Android SDK Platform-Tools and put `adb` on PATH or set `ANDROID_HOME`
or `ANDROID_SDK_ROOT`. Connect one authorized device or start an emulator.
Open Settings before running this example.

```sh
./gradlew -q :cli:run --args="devices"
./gradlew -q :cli:run --args="logcat --package com.android.settings --tag SettingsHomepageActivity --level info"
```

All three filters are optional and combine with AND. `--tag` matches exactly,
including case. `--level` sets the minimum severity (V, D, I, W, E, F or the
full name, case-insensitive). `--package` looks up the main process by name
once at startup. Restart the command after the app restarts. Tags vary by
device, so omit `--tag` to see more output. Press Ctrl+C to stop.

## ADB transports

`SubprocessAdbTransport` invokes the installed `adb` executable.
`SocketAdbTransport` connects directly to an existing ADB server at
`127.0.0.1:5037`. Start the server with `adb start-server` if needed.
Both implement `AdbTransport`.

```kotlin
import droidtrace.adbcore.SocketAdbTransport

suspend fun listSerials(): List<String> =
    SocketAdbTransport().listDevices().map { it.serial }
```

The socket client uses shell v2 when available. Legacy shells merge stdout
and stderr. For those devices, `shell()` captures the exit status using a
marker, while `stream()` ends at EOF without a remote exit code.

To test both transports on an authorized emulator, replace the example
serial with one from `adb devices` and run in a POSIX shell.

```sh
DROIDTRACE_TEST_SERIAL=emulator-5554 ./gradlew :adb-core:test
```

## Explore a capture

The [Android 17 emulator fixtures](fixtures/37/emulator/README.md) show what
ADB returned after opening Settings on a Pixel 10 Pro emulator.

| Raw output | Observation |
| --- | --- |
| [meminfo](fixtures/37/emulator/meminfo.txt) | Total proportional set size (PSS) was 64,362 KB. A single reading cannot show growth. |
| [gfxinfo](fixtures/37/emulator/gfxinfo.txt) | Android classified 39 of 41 frames as janky during startup with software rendering. |
| [batterystats](fixtures/37/emulator/batterystats.txt) | The emulator spent zero time on battery, so this capture cannot establish battery drain. |

These samples are for testing parsers. Startup and software rendering make
the frame timings unsuitable as performance thresholds.

## Planned architecture

The CLI and desktop viewer will share one collection and analysis pipeline.
Only `adb-core` will communicate directly with ADB.

| Module | Responsibility |
| --- | --- |
| [adb-core](adb-core/) | Discover devices, run shell commands and stream logcat |
| [diagnostics-core](diagnostics-core/) | Define shared scenario and session models |
| [collectors](collectors/) | Schedule samples and collect device output |
| [parsers](parsers/) | Convert raw output into typed samples and flag unfamiliar formats |
| [insight-engine](insight-engine/) | Apply diagnostic rules and explain the evidence for each finding |
| [report](report/) | Save JSON sessions and generate HTML reports |
| [cli](cli/) | Record and analyze sessions from the command line |
| [desktop](desktop/) | Display timelines and findings in Compose Desktop |
