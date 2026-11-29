# Release v1.2: done

## Fixes (QA r8)
1. **Speaking cue on the original face.** The original `pomo.riv` has only four clips (sleep, wake, done, work) and no mouth, talking or other input, so nothing in it can show speech. The file was not touched. While the bubble types, the whole face now swells a little with each letter (`SpeakCue`, open vowels most, rest not at all, 70 ms tween), so it moves in step with the words. It is off when animations are off. **True mouth shapes need a new face file without the splash.**
2. **Undo line.** The "is on your home screen now" and "is off home" lines now last 10 s (were 6 s) and a touch elsewhere closes them. The full-screen catcher behind the bubble stays while the line shows, so a tap never reaches the app below. Emulator: the line and its Undo were still there after more than 8 s, and tapping Undo stayed in the launcher.
3. **Home page.** Cause found by reading: the pager was rebuilt with page 0 whenever the screen rebuilt, and nothing remembered the page. The page the person swiped to is now saved and restored, and it is only clamped when the page no longer exists. The report's page 2 case was never reproduced, so this is a fix from the code, not from a repro.
4. **Welcome line cut.** A line with equal or lower priority that arrives while the current one is still typing now waits until typing is done, then shows.

## Tests
- `testDebugUnitTest`: 193 tests, 0 failures, 0 errors (191 before, 2 new in `SpeakCueTest`).
- Redmi (79orjjxczl79lj75), `adb install -r` of the debug build: versionCode 13, versionName 1.2, usage.db version 5, events 10,730 (10,728 before), no FATAL in logcat, crash buffer empty.
- Emulator qa_pomo with -gpu host: remove from home and add back showed Pomo's lines with Undo kept for more than 8 s; Undo tap stayed in the launcher and nothing fell through. No FATAL.

## Release
- Commit: 534e808 (code, tests, docs). The commit with this note is the pushed head, see the remote head below.
- APK: `release/PomoDeckLauncher-1.2.apk` (git-ignored), 35,598,301 bytes, versionCode 13.
- SHA-256: `E062C1349F50FFA085B67B5684C2D9AFC2D7A0FD27B988B13B62201B2F621CAE`
- `apksigner verify`: Verifies (v2). Signer certificate SHA-256 `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476`, the same as v1.0 and v1.1.
- Docs updated: README, DESIGN, both submission texts (face, haunt path, test count).

## Not verified
- The speaking pulse in motion (still frames only) and its look on the Redmi. The typed reply pace.
- Fix 3 on a device: the page jump was not reproduced. Fix 4: not seen on screen, only covered by the typing-time unit test and the code path.
- The release APK was not installed or run (the Redmi has the debug-signed build).
- Undo restoring "+" in search after Undo was not checked: after the Undo tap the search row showed no "+" for YouTube; whether that is a stale search list or the stored undo state was not looked into.

## Pushed
- Remote head (git ls-remote, branch submission): 0ec9cf6c993c55a59a84a49063e0326d7a8ab533
- Release: https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.2 (not draft, target 0ec9cf6, asset PomoDeckLauncher-1.2.apk 35,598301 bytes uploaded). v1.0 and v1.1 untouched (v1.1 asset still 35,581,917 bytes).
