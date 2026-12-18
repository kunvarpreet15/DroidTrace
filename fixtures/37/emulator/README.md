# Android 17 (API 37) · Pixel 10 Pro emulator

Captured on 2026-12-18 using the x86_64 Google APIs 16 KB page image
(android-37.2), a cold boot and software rendering. The target was the
Settings homepage. The text files preserve stdout byte for byte.

With the emulator selected as the ADB target, run the following commands
from an empty directory to collect another sample.

```sh
adb shell am start -W -a android.settings.SETTINGS
sleep 4
adb shell dumpsys meminfo com.android.settings > meminfo.txt
adb shell dumpsys gfxinfo com.android.settings > gfxinfo.txt
adb shell dumpsys batterystats com.android.settings > batterystats.txt
```

Both memory and graphics dumps identify PID 1247. The memory summary reports
64,362 KB total PSS. The graphics dump contains 41 frames, including 39 janky
frames. Software rendering and startup activity make these numbers unsuitable
as performance thresholds.

The emulator was plugged in with zero time on battery. Settings shares UID
1000 with other system components, so the battery dump contains system jobs
and packages. Use it to test parsing and unavailable drain estimates. It
cannot establish power use by Settings alone.

## Logcat

The separate [threadtime excerpt](logcat-threadtime.txt) comes from a later
boot of the same emulator image. It contains selected lines in capture order
from `adb shell logcat -d -v threadtime -t 3000`, including two buffer banners
and the beginning of a system service exception with two stack frames.
