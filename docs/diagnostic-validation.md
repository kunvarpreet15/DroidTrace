# Three questions for a DroidTrace report

This comparison covers the [AYA performance panel](https://github.com/liriliri/aya/blob/44c02f752a50a0f4be473ba7de452f0d2050fc83/src/renderer/main/components/performance/Performance.tsx)
and Android Studio Profiler documentation. The experiment used ADB directly.
Neither product was exercised interactively. The gaps below concern automatic
answers in a session report. An engineer can investigate these questions manually.

## 1. After returning to the same screen, did memory growth persist through idle?

AYA charts memory usage. Android Studio can [inspect heap dumps and identify
suspect Activities and Fragments](https://developer.android.com/studio/profile/capture-heap-dump).
I found no built-in summary comparing repeated returns to one screen with a
later idle sample across process memory and object counts.

| Settings homepage | Total PSS (KB) | Java heap PSS (KB) | Views | Activities |
| --- | ---: | ---: | ---: | ---: |
| Baseline | 77,392 | 13,360 | 566 | 2 |
| Return 1 | 74,158 | 10,456 | 630 | 3 |
| Return 2 | 97,106 | 19,452 | 694 | 4 |
| Return 3 | 84,779 | 14,544 | 694 | 4 |
| Later idle sample | 75,400 | 10,196 | 630 | 3 |

**Expected finding.** Total PSS ended 1,992 KB below baseline after peaking
19,714 KB above it. One extra Activity and 64 extra Views remained. Counts
partially recovered. Repeat the scenario with a fixed idle interval before
investigating retention. These counts alone cannot establish a leak.

Compare only samples from the same process and screen. If the process restarts
or the idle sample is missing, explain why persistence is unknown.

## 2. Can we call the change in slow frames a regression?

AYA displays foreground FPS. Android Studio [identifies individual janky
frames](https://developer.android.com/studio/profile/jank-detection) and lets
developers inspect related thread activity. The missing step is checking
whether two recordings represent comparable workloads before ranking a change.

| Capture | Janky frames | 95th percentile |
| --- | ---: | ---: |
| [Existing startup fixture](../fixtures/37/emulator/gfxinfo.txt) | 39/41 (95.12%) | 400 ms |
| Three Display round trips | 164/172 (95.35%) | 150 ms |

**Expected finding.** Inconclusive. The jank rate rose 0.23 percentage
points while the 95th percentile fell 250 ms. Startup and navigation measure
different work. Both used software rendering. Neither establishes a regression
or an improvement. Repeat the same actions with matched rendering, device,
warm-up and counter reset conditions. Record this context in the session file.

## 3. Can we attribute any measured battery drain to Settings?

AYA displays battery level, voltage and temperature. Android Studio's
[Power Profiler](https://developer.android.com/studio/profile/power-profiler)
provides device power measurements on supported hardware. The proposed check
combines power state, elapsed time on battery and package attribution.

**Expected finding.** App drain unavailable. AC power was present at both
ends, the level stayed at 100%, and battery stats recorded zero time on
battery. The package-filtered dump also included several system packages
under the same UID. Do not report zero consumption. For a follow-up, use an
unplugged physical device and an app with its own UID. Device discharge alone
still cannot isolate the app's contribution.

## Experiment and limits

On a read-only Pixel 10 Pro emulator (Android 17, API 37, software rendering),
open Settings with `adb shell am start -W -a android.settings.SETTINGS`.
Wait five seconds, record `dumpsys battery`, reset `dumpsys gfxinfo com.android.settings reset`
and collect baseline `dumpsys meminfo com.android.settings` through ADB.

Repeat three times. Open `android.settings.DISPLAY_SETTINGS` with the same
launch command, wait two seconds, send `adb shell input keyevent BACK`, wait
three seconds and sample memory. Confirm the Settings homepage is resumed.
All samples came from PID 1242. Read package gfxinfo, package batterystats
and device battery state at the end. Take another memory sample after idle.
The final idle delay was not timed, so the results illustrate rule behavior
and should not be used as benchmark thresholds.

For hands-on validation, repeat the workflow in both tools with the same
debuggable sample app. Record which answers each tool generates automatically,
which require manual comparison and which are unavailable. Revise the proposed
rules if either tool already supplies the same decision and evidence.
