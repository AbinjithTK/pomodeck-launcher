# New Pomo face in the app: done

## Commits
- Face commit: `4584a49` (on top of 6cf77f3 and 43a686c, which were local only and are now pushed too).
- Pushed with `git push origin HEAD:submission`. `git ls-remote origin refs/heads/submission`: `4584a4906b97f33ebd85d774555811a8a9249d78`, the same as local HEAD.
- This report and the two screenshots are left untracked, like the other notes in docs/work.
- Read back with gh: release v1.1 asset PomoDeckLauncher-1.1.apk still 35,581,917 bytes, v1.0 asset PomoDeckLauncher-1.0.apk still 35,530,689 bytes.

## What changed
- `android/app/src/main/res/raw/pomo_launcher.riv` is a copy of `design/rive/pomo-launcher/build/pomo_launcher.riv` (19,856 bytes).
- Home Pomo (`ui/PomoFace.kt`) already switched to the new face when the file exists. Names in code match the file: artboard `PomoLauncher`, state machine `State Machine 1`, auto-bound `ViewModel1` with `mood`, `mouth`, `talking`. Checked on the device with a one-off log (removed again): artboards `PomoLauncher, NuRiveWordmark01, NuRiveBrandmark01, Watermark`, active artboard PomoLauncher 400x400, state machine found, view model instance present.
- Each property is now set on its own, so a later file with more properties (blink, gaze) or one missing a property does not stop the others. Extra properties in the file are never read, so they cannot break loading. If the file is missing, the earlier face is used.
- Floating Pomo (`overlay/PomoOverlayService.kt`) now uses the same file: no dark circle behind it, the face fills the 56dp window, thinking look while the ask card is open, neutral otherwise. Floating Pomo does not lip-sync (it never speaks; the launcher speaks).
- versionCode 11 to 12, versionName still 1.1 (the Redmi now has code 12, so the next build must be 12 or higher).
- README, DESIGN and both submission texts: the lines that said the face is not in the app now say the app has it, and that the 1.1 download was built before it.

## Watermark finding
The file has a hidden `Watermark` artboard (the free plan splash). On screen I saw no watermark or splash, on the home Pomo or the floating Pomo, on the Redmi or the emulator. Screenshot (360x360, Redmi home): `F:\Abin\Buildhybridai\docs\work\face-v2-redmi.png`. A web render of the file (Rive canvas runtime in headless Edge, after 6 s) also showed only Pomo. I did not watch the first frames after a cold start frame by frame, so a very short splash at load cannot be fully ruled out.

## On-screen checks
| Check | Where | Result |
|---|---|---|
| New face draws, clear background | Redmi home | PASS (face-v2-redmi.png) |
| New face draws, clear background | Emulator qa_pomo, `-gpu host` | PASS |
| New face draws | Emulator with `-gpu swiftshader_indirect` | FAIL: nothing drawn, no error. Rive logs that it falls back to MSAA; the software GPU cannot draw this file. Real phones and the host GPU are fine. |
| Thinking while waiting | Emulator | PASS: frame 0 of `F:\Abin\Buildhybridai\docs\work\face-v2-emu-sheet.png` shows eyes up and a tilted head right after Send |
| Reply mood and mouth while speaking | Emulator, Speak replies on, typed question sent to cloud after Send | PASS: frames 1 to 4 show different open mouth shapes during speech (phone voice spoke from 20:35:19 to about 20:35:26), frames 5 to 7 show the closed rest mouth after |
| Floating Pomo uses the new face | Emulator, over the browser | PASS, clear background, no circle |
| No crash | Emulator logcat after launch, browser and back | 0 FATAL EXCEPTION, 0 AndroidRuntime errors |

Frames were taken about 1.9 s apart, so this shows the mouth changing and coming back to rest, not smoothness. Audio was not listened to.

## Tests
`testDebugUnitTest`: 188 tests, 0 failures, 0 errors. Gradle ran with the small-heap settings in gradle.properties, one run at a time, never next to an edit.

## Redmi (79orjjxczl79lj75, debug build, every adb call under a timeout)
- First install: usage.db user_version 5, events 10,572 before, 10,669 after.
- Final build install: events 10,669 before, 10,699 after, user_version 5. Package versionCode 12, versionName 1.1. No FATAL or AndroidRuntime lines in logcat.
- The screenshot was taken only after checking that the launcher was the resumed activity.

## Release
Intentionally not rebuilt and not replaced, on the owner's change of plan (a redesigned face and more Android changes come next). GitHub release v1.1 and its APK were not touched; v1.0 was not touched. So no new APK bytes or SHA-256 here.

## Not verified
- Mood changes and lip-sync on the Redmi itself (MIUI blocks adb taps); only that the face draws there.
- Live voice, the listening look, and moods other than thinking and the reply look.
- Smooth motion of the transitions (only still frames).
- The software-GPU emulator cannot draw the face, so any phone that falls back to a software renderer would show an empty spot instead of Pomo. Not seen on real hardware.
- The untracked `design/rive/pomo-v3/` folder is someone else's work and was left alone.
