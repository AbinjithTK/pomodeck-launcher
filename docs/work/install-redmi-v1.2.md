# Install v1.2 on the Redmi (2026-11-29)

- Commit built: fb77534 (branch submission; code is the same as v1.2 release 0ec9cf6, fb77534 adds only a doc). Gradle assembleDebug succeeded (all 37 tasks up to date, APK from 21:41).
- APK: android/app/build/outputs/apk/debug/app-debug.apk (debug-signed, same key as the phone's app).
- Device: Redmi 79orjjxczl79lj75, `adb install -r` printed Success. No uninstall.
- Package com.ajstudio.pomodecklauncher, versionName 1.2.
- lastUpdateTime: before 2026-11-29 21:44:38, after 2026-11-29 22:25:13 (changed).
- usage.db events (read with run-as): before 10797, after 10797, schema version 5 both times. Data kept. No new event was written in the short window, so this shows the file survived, not that new events record.
- Launch: started as home once. Process id present, resumed activity was the launcher.
- FATAL check: crash buffer empty, 5000-line logcat has 0 "FATAL EXCEPTION" and 0 AndroidRuntime lines for the app.
- Screenshots: none taken. Temp copies of usage.db on the PC were deleted.
- Nothing committed or pushed. The tap-level behaviour of v1.2 on the phone was not tested.
