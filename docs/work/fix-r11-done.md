# Fix round for QA r11: done

Commit `a2ec2af` on local main (not pushed). Code under test was b47c8d5. Paths below are under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`.

## What changed

| Finding | Change | Where |
|---|---|---|
| M-1 | With animations off, the old order is kept for 1.5 s after a flee, then the order changes and the app fades in. Quick taps on the old cell still reach the haunted app. | `home/GhostTravel.kt` (`STILL_HOLD_MS`, `flipDelayMs`), `ui/Haunted.kt` (still branch of the trip effect) |
| M-2 | Pomo's face clip is paused unless it is live. Live means the frame clock runs or the bubble is showing, animations are on, and the screen is resumed. `PomoFace` got a `live` parameter; the bubble sets `clockOn` and clears it when the 30 s idle rule stops the clock. Nothing runs with animations off. | `ui/PomoFace.kt` (`live`, `liveNow`, pause branch), `ui/PomoBubble.kt` (`clockOn`, `live =` at the `PomoFace` call) |
| m-1 | Template chips that do not fit the drawn box are greyed and not tappable. A line in the sheet says why. "Use it" is disabled when the matched template does not fit. | `ui/WidgetSheets.kt` (`AskSheet`) |
| m-2 | The quick chat list is taller (half the area, at least 240 dp), so a confirm card fits with the keyboard open. | `ui/PomoBubble.kt` (`listMax`) |
| m-3 | The four key places wrap onto two rows. No sideways scroll, "No key" is visible. Default stays "As a header". | `ui/ConnectionsScreen.kt` (`ConnectionForm`) |
| m-4 | Swipe up or down opens search after 56 dp instead of 140 px. Page swipes are horizontal and are not touched. | `ui/HomeScreen.kt` (`onDragEnd`) |
| m-5 | Save and Restore results now show as a line under the backup buttons for 15 s (saved, restored, bad file reason, could not read that file), as well as the bubble line. | `HomeViewModel.kt` (`backupNote`, `exportTo`, `importFrom`), `ui/Deck.kt` (Backup section) |
| m-6 | New "Widgets and connections" block on the Privacy tab with four plain lines: widget ideas sent for a build (after Send), connections, keys kept on the phone, tool servers. | `domain/Deck.kt` (`PrivacyCopy.widgetLines`), `ui/Deck.kt` (`PrivacyPage`) |

Test added: `app/src/test/.../home/GhostTravelTest.kt` (2 tests: the animations-off hold is at least 1.2 s; animations-on timing is unchanged).

Note: `ui/HomeScreen.kt` also holds an unrelated uncommitted edit by another session (a `tint = Green` removal in `Dock`). I committed only my line. That edit is still in the working tree and compiled into the APK I installed.

## Tests

`testDebugUnitTest`: 539 tests, 0 failures, 0 errors (537 before plus 2 new).

## Emulator checks (qa_pomo copy, port 5610, debug build of this change)

- M-2, animations on, launcher idle 45 s then `dumpsys gfxinfo` reset and read 8 s later: 1 frame (QA r11 saw 343).
- M-2, animator scale 0, app restarted, 12 s wait, then 8 s: 2 frames (QA r11 saw 335).
- M-1, animator scale 0: haunted Safety through the long-press menu, it moved to another cell, three separate taps on its new cell opened the Safety app (`SafetyHubSelectAccountActivity`). With the old build the taps opened other apps. I did not run the old build again, so the before state is QA's report.

## Redmi

Connected (serial 79orjjxczl79lj75). Installed with `adb install -r`, no uninstall. `usage.db` events 12083 before, 12098 after one launch, schema 8 before and after. The launcher was the resumed activity, the app process was running, the crash buffer was empty and there was no FATAL in the AndroidRuntime log. lastUpdateTime 16:10:15. No screenshots, no taps on the phone.

## Not checked

- M-2 battery or smoothness on the Redmi (frame counts only on the emulator). A resumed Pomo with the bubble open still plays the clip.
- M-1 with animations on (unchanged code path), the reduced-motion fade look, page 2 or a haunted app in the dock.
- m-1 to m-3, m-5 and m-6 are compiled and unit tests pass, but I did not look at them on a screen. m-2 is a sizing change from the QA screenshot, not reproduced.
- m-4: threshold only. I did not run swipes to compare with the old build or test swipe down and page swipes by hand.
- The Rive clip is paused with `pause()` on the old face file. If the file is swapped for the new face (`pomo_launcher.riv`), `live` is not applied there because that path only sets values.
