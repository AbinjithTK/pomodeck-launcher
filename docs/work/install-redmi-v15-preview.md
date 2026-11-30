# v1.5 preview install on the Redmi

- Commit built: d4e692b "v1.5 widgets W2a: quick chat inside the Pomo bubble" (committed local main, built in a detached worktree F:\Abin\pomo-preview so the other worker's uncommitted android/ tree was untouched)
- APK: F:\Abin\pomo-preview\android\app\build\outputs\apk\debug\app-debug.apk, 51,955,645 bytes (debug). The worktree was removed after install, so the APK file is gone; rebuild from d4e692b if needed.
- Build: JDK 17 (F:\DevCache\jdk17), GRADLE_USER_HOME F:\DevCache\gradle, -Xmx1536m, --no-daemon, BUILD SUCCESSFUL in 1m 56s
- Install: `adb install -r` on device 79orjjxczl79lj75, result Success. No uninstall, no data clear.
- Package com.ajstudio.pomodecklauncher: versionName 1.3 -> 1.5
- lastUpdateTime: 2026-11-29 23:49:30 -> 2026-11-30 09:40:48
- usage.db schema: v6 -> v7
- usage.db events: 11,444 before -> 11,749 after (nothing lost; the rise is normal usage logging between the two reads)
- Launch as home: MainActivity is the resumed activity. FATAL lines in logcat: 0.
- No screenshots taken. No commits or pushes.

## What to try on the phone (v1.5 so far)

- Ghost haunt: a haunted app's icon turns into a ghost and really swaps places with another app. Three quick taps open the app. "Stop haunting" restores the original place.
- Widgets on home: enter edit mode, tap "Add a widget", draw a frame, or pick a template such as calorie tracker or counter. Move, resize, rename, frame and delete a widget, each with Undo.
- Quick chat in Pomo's bubble: ask and follow up without opening the full chat. "Open full chat" keeps the same thread.

Not in this build: the custom cloud widget builder (still uncommitted work by another worker).

Not checked: any tap behaviour on the phone (MIUI blocks adb input), and no screenshots by design.
