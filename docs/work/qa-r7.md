# QA r7: living Pomo features on emulator (report only)

Tester: independent worker, 2026-11-29 about 18:25 to 19:00. HEAD 2a07940. Debug APK `android/app/build/outputs/apk/debug/app-debug.apk` (51,371,392 bytes, built 18:22 from HEAD; my gradle run found everything up to date). Emulator qa_pomo (no Nano), 1080x2400. Installed with `adb install -r -g`, then RECORD_AUDIO revoked so the mic prompt could be seen. usage.db was kept from earlier emulator runs (overlay switch was On, 2 pages of apps, Usage access On, 1 haunted app: Clock). Nothing in android/ was edited, nothing committed or pushed. The Redmi was never touched (every adb call used `-s emulator-5554` under a timeout). Screenshots (432x960) are in `docs/work/qa-r7/`.

## Results

| # | Check | Result | Evidence |
|---|-------|--------|----------|
| 1a | Long-press empty space enters edit mode | PASS | `e1.png`: Undo (grey), Done, quick buttons, 5 dock places |
| 1b | Drag reorder | PASS | `e4.png`: YouTube moved from slot 1 to slot 7, Undo became active (`adb input draganddrop`, 3 s) |
| 1c | Dock drop | PASS | `e5.png`: Calendar dropped on the empty 5th dock place, Drive moved up from page 2 to fill the grid |
| 1d | Hide and show quick button | PASS | `e5.png`: tap on Ask Pomo gave "Ask Pomo, hidden"; Search and Deck stayed |
| 1e | Undo | PASS, one level | `u1.png`: Undo brought back Ask Pomo only (the last change); the dock and reorder changes stayed and Undo greyed out. Matches "one level" in edit-home-done.md |
| 1f | Layout kept after restart | PASS | `e6.png`: after Done, `am force-stop`, Home: new order, 5 app dock, hidden Ask Pomo all kept |
| 1g | Move an app to another page | NOT TESTED | Two pages exist (dots), but adb cannot hold at the screen edge while dragging, so the page turn never fired (`p1.png`: icon stayed). Unit tested only |
| 2 | Layout suggestion: Usage access only, words, Apply, Undo, Not now | NOT TESTED on screen | Usage access is On here, but `meta.layout_suggest_day = 20786` (today) was already set, so no new suggestion is offered today. Seeding needs writing usage.db; I did not edit emulator state. Code-read only (see finding 6) |
| 3a | Ghost hop: copy plays, stored order unchanged | PASS | `h1.png`: after tapping haunted Clock, an outlined copy sits over Files; Clock, Contacts, Files kept their places; `layout` table rows unchanged by the hop (read from pulled usage.db) |
| 3b | Tap during hop opens the right app | PASS | Tapped Contacts about 1 s after Clock; `topResumedActivity` = Contacts (PeopleActivity) |
| 3c | No hop with animator scale 0 | PASS | `h5.png`: scale 0, tap on Clock, no copy, just the "Not so fast." line. (First try `h3.png` was void: icons had not drawn yet 6 s after a cold start, see finding 5) |
| 4a | Floating Pomo default off | NOT TESTED | Emulator state had it On (overlay_on 1 at the start). Default is only covered by `OverlayTest` |
| 4b | Opt-in via Deck switch | PARTIAL | Permission was already granted; I saw the switch On and the service running, not the first-time permission page |
| 4c | Hides over the launcher's own home, shows over another app | PASS | `dumpsys window windows`: overlay window `mViewVisibility=0x8` on home, `0x0` with Contacts in front |
| 4d | Tuck to red line and back | NOT RETESTED | Passed in qa-overlay.md; fling cannot be sent reliably here |
| 4e | Notification hide | PASS | `n1.png`: "Pomo is on top" with Hide Pomo and Hide for today. Tapped Hide Pomo: service gone (`dumpsys activity services`), `overlay_on` read 0 in usage.db afterwards |
| 5a | Check-in worker once | PARTIAL | `cmd jobscheduler run -f -n androidx.work.systemjobscheduler ... 14` ran, but WorkManager logged "executed before schedule... rescheduling", so no forced run is possible (no test hook). Evidence from earlier real runs: usage.db has `checkin.runs = 2026-11-29:2`, `checkin.last.reopen_loop` set, and on restart home showed a Pomo line with the "on phone" chip (`e6.png`, text typed out: "You've o...") then "Got it" |
| 5b | Deck switch turns it off | NOT TAPPED | Switch is On in `d6.png`. Code: `HomeViewModel.kt:647-649` clears the queue when off, `CheckIns.take` returns null when off (`CheckIns.kt:68`), `run` gates on the switch |
| 6a | Mood changes for thinking and replies | NOT OBSERVABLE | On the emulator the Pomo face is a plain dark disc with a green ring in every screenshot (`m1.png`, `m3.png`), so no mood or mouth change can be seen. The old backend ran (no `pomo_launcher.riv` in this build) |
| 6b | Speak replies | PARTIAL | Switch turned On. Typed ask got the consent prompt, I tapped Send (the one question "why is the sky blue" went to cloud), the cloud line showed with a blue "cloud" chip (`m3.png`) and logcat shows `GoogleTTSServiceImpl: Synthesis request`. Mouth movement and reset not visible (6a). Audio was not heard (emulator started with no audio) |
| 6c | Live voice default off | PASS | `d5.png`, `d6.png` Off at start, Off again after a restart |
| 6d | Mic permission asked only when turned on | PASS | `l1.png`: the dialog appears when the switch is tapped, not before |
| 6e | Deny gives a warm line | PASS | `l2.png`: switch stays Off, line "I can only listen if the microphone is allowed. You can change that in the phone's app settings." |
| 6f | Allow then Live voice | PARTIAL | `l3.png`: switch On, caption "You are talking with Pomo...", the system mic indicator showed, logcat showed audio frames being read. No error line within about 12 s. I could not speak to it, so no real reply was heard. Turning it Off cleared the switch and the mic stopped (`l6.png`) |
| 7a | Privacy page copy true to code | MOSTLY PASS | See findings 3 and 4 |
| 7b | New UI strings and docs: em dashes, arrows, brand names | PASS for strings | A scan of every `.kt` and `.xml` under `android/app/src/main` for U+2014, U+2013, U+2190, U+2192, U+21D2, U+2794 found 0 hits. Brand names: none in the screens I opened. Docs were not scanned (see not tested) |
| 8 | Unit tests | PASS | 181 tests, 0 failures, 0 errors, 0 skipped (summed from `app/build/test-results/testDebugUnitTest/*.xml`, run 18:22) |
| 9 | Battery and resources | PASS (read) | See below |

## Check 9 notes (code read)

- `CheckInWorker`: periodic 3 h, constraint battery not low only (`CheckIns.kt:36-38`), no network constraint. Rules only, no model call. Daily cap 4, skips when the switch is off or Usage access is missing. Confirmed in `dumpsys jobscheduler`: job 14 needs BATTERY_NOT_LOW, latency about 3 h.
- `AgentWorker`: periodic 6 h, no constraints at all (`AgentRunner.kt:79-81`), runs with `foreground=false`, so the on-device phrasing (`HybridAi.phraseOnDevice`) is skipped (`AgentRunner.kt:55`). No model in the background.
- The only background model call: `TaskWorker` calls `TaskRunner.advance(homeShowing=false)`, which calls `HybridAi.askCloud` and `HybridAi.ask` (`TaskRunner.kt:72`, `:77`). That runs only for a "Working on" task the user started, and the Privacy page says so. It is the one place a model runs outside the app.
- Overlay: foreground service only while the switch is On; Rive stops while the screen is off or the bubble is tucked (overlay-done.md). Battery use was not measured.

## Findings

**Blocker:** none.

**Major:** none.

**Minor**

1. Face cannot be judged on the emulator. Moods, mouth, lip-sync and its reset (check 6) were not seen. The new Rive face file does not exist in this build, so the new backend has still never run against a real file. Needs a phone or a build with `pomo_launcher.riv`.
2. Quiet check-ins is On by default (`Deck.kt:444`), while the product rule says anything that reads usage is opt-in. It does nothing without Usage Access (`CheckIns.kt:45`), so the opt-in is Usage Access, but the Deck line "A few times a day Pomo looks at your usage" shows as On for someone who has never opted in. Suggest default Off, or show the "Needs Usage Access" line more prominently.
3. `PrivacyCopy.CLOUD` says "a check-in may add the plan Pomo wrote" (`domain/Deck.kt:71`). The check-in worker never calls a model or sends anything (`CheckIns.kt:26-28`). The sentence is confusing and, read with "No cloud" in the check-in line, looks contradictory. Rephrase or drop.
4. `VoiceCopy.CHECKINS_LINE` (`Voice.kt:29`) and `OVERLAY_LINE` (`Voice.kt:31`) are not used by the Deck; `Deck.kt:447` has its own longer text. Dead copy that can drift.
5. Cold start after `force-stop` shows empty icon tiles with a half-typed Pomo bubble for 6+ s on the emulator (`h3.png`). Taps in that window do nothing. Emulator is slower than the phone, but worth a look.
6. Layout suggestion (check 2) is shown at most once a day (`meta layout_suggest_day`) and is set to today here, so a tester cannot see it a second time without clearing that key. Add a note to the QA doc or a debug reset.
7. "Hide for today" and Deck switch mismatch from qa-overlay.md was not rechecked.
8. One-level Undo reverted only the last of three edits in one session (by design). The Undo label does not say which change it will reverse.

## What I could not test

- Page turn by dragging at the screen edge, moving an app to page 2 by touch (adb cannot hold at the edge).
- Layout suggestion with Apply, Undo, Not now, and the "no suggestion without Usage Access" case on screen.
- A real check-in worker run on demand (WorkManager refuses a forced early run) and the Deck switch Off tap.
- Overlay default-off on a fresh install, first-time permission page, tuck by drag past the edge.
- Face moods, mouth shapes, TTS lip-sync and its reset; audio was not heard.
- A real Live voice reply (no way to speak into the emulator); model id and App Check path for Live were not confirmed.
- Docs scan for dashes and brand names (only app sources were scanned).
- Redmi and MIUI behaviour, battery use, rotation, lock screen.

Not checked for tidiness: untracked files in the repo (`android/a7.err`, `android/t7.err`, `docs/review/`) are not mine and were left alone.
