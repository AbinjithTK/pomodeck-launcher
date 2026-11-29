# QA report: PomoDeck Launcher 1.0

Tester: independent worker, 2026-11-29 (14:25 to about 15:50 IST). Nothing was edited, committed or pushed except this file.
Repo state tested: `main` at 498f65e. Release APK: `release\PomoDeckLauncher-1.0.apk` (built 14:17).

## Summary

| Area | Result |
|---|---|
| Release APK, fresh emulator install, launch as home | Pass |
| Home, dock, search, timer, remember/forget, Deck screens, delete all, haunt, usage access ask, Working on start, notification ask | Pass (details below) |
| Ask Pomo with a real cloud answer and chip label | **Fail, blocker (cloud call rejected by the Firebase project)** |
| Working on cloud plan | Blocked by the same cloud failure |
| DB upgrade v1 to v4 on a real install | Pass (events kept, user_version 4) |
| Unit tests | 100 run, 0 failed |
| Privacy: typed asks stay on the phone | **Fail, major (code sends them to the model, which falls back to the cloud)** |
| Copy scan | Minor findings |

## How it was tested

- Emulator: new AVD `qa_pomo` (Pixel 6 profile, Android 16, Google Play x86_64 image, files in `F:\DevCache\avd`). It has no Gemini Nano, so every model call takes the cloud path. The Redmi was never touched.
- Every adb call ran in a job with a hard timeout. Before each screenshot the launcher was checked as the resumed activity.
- I read the screen through `uiautomator dump` (texts, descriptions, bounds) and taps. I saved a few screenshots in `F:\DevCache\shots` but did not judge visuals from them, so **colour, grain, fonts, the Rive face and animation smoothness were not visually checked**.
- The emulator restarted once during the session (the first emulator died with the agent process). Android system logs show a `DeadSystemException` from that, not from the app.

## Findings

### F1. Cloud AI is rejected by the Firebase project (blocker)

- Where: any cloud call, `ai/HybridAi.kt` `ask` and `askCloud`.
- Steps: fresh install of the release APK, open search, type `why is the sky blue`, tap Ask. About 12 seconds later the answer bubble reads: "The Gemini Developer API is not enabled, to enable and configure, see https://firebase.google.com/docs/ai-logic/error-codes#error-genai-config-not-found" with a "Thanks" button. No chip.
- Independent check, outside the app: a plain request to `https://firebasevertexai.googleapis.com/v1beta/projects/fb-ailogic26vrt-3305/models/<model>:generateContent` with the app's API key returned HTTP 400 `FAILED_PRECONDITION: Firebase AI Logic genai config not found`, for both `gemini-3.5-flash-lite` (the app default) and `gemini-2.5-flash-lite`. So this is not the emulator and not the model name.
- Meaning: the project has no Gemini Developer API provider set up in Firebase AI Logic (or it was reset). `docs/work/release-done.md` records a working cloud answer on the Redmi earlier today, so something changed or the Redmi used a different path. Judges' phones will get this error on every ask, the home line and the Working on plan.
- Fix (owner action): in the Firebase console open AI Logic for the project and complete the Gemini Developer API setup, then retry the same steps. I could not and did not change the console.
- Not verified because of this: the cloud chip label (blue "Cloud") on a real answer, the Working on cloud plan and its later steps.

### F2. Typed asks can leave the phone (major, contradicts the privacy promise)

- Where: `HomeViewModel.kt` `submit` (line 275): `HybridAi.ask(Pomo.askPrompt(t, cloudMemory(t)))`. `Pomo.askPrompt` (`ai/Pomo.kt` line 26) puts the user's typed words into the prompt. `HybridAi.ask` uses `PREFER_ON_DEVICE`, so on any phone without Gemini Nano (the emulator, the Redmi, most phones) the typed text goes to the cloud. Confirmed on the emulator: the ask above produced a cloud error, so the text was sent.
- Claims this breaks: README.md "Usage data, notes, facts and typed asks stay on the phone"; DESIGN.md line 56 ("the text of typed asks" stays on the phone); `docs/submission/buildhybridai.md` ("Typed asks" under Stays on the phone); `.kiro/steering/product.md`; and the Deck Privacy screen, which says under "STAYS ON THIS PHONE": "What you type into the ask box".
- Smaller points: the Privacy screen also says cloud gets "Only your goal text, and only when Pomo asks the model for a line", which is false for the same reason. Working on "small think" steps (`TaskPrompts.small`) also run PREFER_ON_DEVICE with goal text and the cloud plan text, which is allowed by the rule but the "plan so far" text is model output, not goal text.
- Fix options for the owner: (a) send typed asks with `ONLY_ON_DEVICE` and say "needs a phone with Gemini Nano" when there is none, or (b) keep the cloud fallback and change every sentence above to say typed asks that are not everyday commands go to the model, and may reach the cloud. Option (b) is the smaller change but changes the product promise.

### F3. Raw SDK error text is shown to the user (major)

- Where: `HomeViewModel.kt` `submit`: `say(reply.error ?: reply.text, ...)` and `HybridAi.kt` returns `e.message`.
- Seen: the full library message with a web address in Pomo's bubble (see F1). It names a third-party product and shows a URL, and a tester cannot tell it is temporary.
- Also: with no Firebase keys the message is "AI is not set up yet (add Firebase keys to local.properties)." (`HybridAi.kt` lines 67 and 82), which is developer text in a user bubble.
- Suggested behaviour: one warm line such as "I can't reach my helper right now. Try again in a bit." and keep details out of the UI.

### F4. Working on shows no feedback when the cloud plan fails (minor, unverified further)

- Steps: search `prepare for Friday's exam`, tap Start, answer the notification bubble with "Not now", open Deck, Helpers.
- Seen: card "Friday's exam / Step 1 of 21. Make a plan (cloud, goal text only). / Pause / Stop". After more than 35 seconds with the cloud failing there was no failure bubble and the card did not change. The task doc says a failed step waits and retries; I did not wait the full retry time. Because of F1 I could not see the plan, the daily steps or a timer offer.
- A typo on my side left a stray `6` in the goal text; it is not an app bug.

### F5. Placeholders left in README and submission files (major for submission, easy)

- `README.md` lines 40 to 54: `[SCREENSHOTS GO HERE]`, seven `TODO:` lines, `[RELEASE APK LINK GOES HERE]`, `TODO: release APK link`.
- `docs/submission/buildhybridai.md` lines 4 and 5, `docs/submission/kiroween.md` lines 5 and 6: `[VIDEO LINK HERE]`, `[APK LINK HERE]`.

### F6. Copy rules: em dashes and arrows (minor)

- App code and UI strings: none found (the scan over all `.kt` and `res` files found no em dash, en dash or arrow; the only `-->` hits are XML comment closers).
- README.md, DESIGN.md, `docs/submission/*.md`: none found.
- `AGENT_DESIGN.md` has em dashes or arrows at lines 1, 33 to 37, 60 to 63 and 73 (decision arrows and dash separators). It is a design note, not UI, but it is in the repo root.

### F7. Brand names in UI and submission text (minor, needs an owner decision)

- UI strings: `HybridAi.kt` line 67 and 82 ("Firebase"), and lines 38 to 40 "Gemini Nano ready/can be downloaded/downloading". `onDeviceStatus()` is defined but has no caller (dead code), so the Gemini Nano strings are not shown today. F3 shows "Gemini Developer API" and a firebase.google.com address in a bubble.
- Submission text: names Firebase AI Logic, Gemini, Gemini Nano, Chrome, Kiro, Redmi Note 8 Pro and research sources. The steering rule bans third-party brand names in submission text, but the hackathon needs the product names. Decide whether the rule has a technical exception.
- Code comment only: `domain/Finder.kt` line 14 mentions WhatsApp.

### F8. Ghost line differs from the doc example (minor)

- `docs/submission/kiroween.md` quotes "Shopping hasn't been opened since October." The code (`data/Ghosts.kt` lines 71 to 74) says "<App> hasn't been opened since <Month>, <N> days ago." Reword the doc or the code.

### F9. Haunted icon is hard to re-tap right after a dodge (observation, minor)

- After a dodge the icon moves 48 to 62 dp away from the finger and drifts back slowly (`ui/Haunted.kt`). Three taps 1.5 seconds apart at the same spot did not open the app three times in a row, because the icon had not returned. With about 3.5 seconds between taps it dodged twice and opened on the third. This matches the "slips away" idea. It may feel like the app cannot be opened by quick taps, so consider a longer window or a faster return.

### F10. Pomo drag moved less than the finger path (observation, minor)

- Dragging Pomo from (48, 1237) to (600, 700) moved it from y 1191 to 1123 only (68 px up) and kept it at the left edge. It may be clamped on purpose (side docking). I did not find a stated limit. Check on a real phone.

## Step by step results

Emulator is 1080x2400, fresh install, launcher set as home.

| Step | Result | What I saw |
|---|---|---|
| Release APK installs (`adb install`) | Pass | Success; app starts as the home screen; `topResumedActivity` is MainActivity. |
| Home grid and dock | Pass | 18 apps in the grid, dock Phone, Messages, Camera, Chrome. Only one page of apps, so page swiping has nothing to swipe to (swipe left did nothing; not tested with more than one page). |
| Pomo face tap | Pass | Opens search with Deck row and "Pomo picks for now". |
| Pomo drag | Partly | Moves vertically and stays on its side (see F10). |
| Search: app search | Pass | Typing filters the list; `No apps match` shows for non-app text. |
| Search: `timer 5 min` | Pass | Row "Timer for 5 min / Starts in your clock app / Start". Tapping Start opened the clock app. The timer later fired and the clock's full-screen alert took over the screen (system behaviour). |
| Search: Ask Pomo with real cloud answer and chip | **Fail** | See F1, F3. |
| Swipe-down search | Not run | I opened search by tapping Pomo. The long-press on empty home opens the Deck (Pass). |
| Deck: open (long-press empty space) | Pass | Opens with pill nav Helpers, Look, Memory, Privacy and a Close button. |
| Deck: Helpers | Pass (open only) | Shows Working on, Your helpers "None yet", New helper. I did not build or fire a helper. |
| Deck: Look | Pass | Set Original icons, 5 columns, Pomo Left. Home applied them at once (Pomo moved to the left edge). Ghost style and Turn off all haunting present. |
| Deck: Memory | Pass | Empty states, learn switch text, "remember:" hint. |
| Deck: Privacy | Pass with F2 | Real counts that moved as I used the app (events 6, 14, 17). Usage access row switches between On and Off with Manage / Turn on. |
| `remember: I like tea` | Pass | Row "Remember this / I like tea / Remember"; after tapping it Memory shows "I like tea, you told me". |
| `forget tea` | Pass | Row "Forget this / tea / Forget"; after tapping, Memory is empty again. |
| Haunt an app (long-press, Haunt it) | Pass | Dialog "Haunt Calendar? It will slip away from your finger before it opens." The tile is described as "haunted. Long-press to open now." |
| Haunt: dodge twice, open on third | Pass | See F9 for timing. The third tap opened the Calendar app. |
| Haunt: resting with Open anyway | Pass | Next tap showed "Calendar is resting for 20 more min. Open it anyway?" with Open anyway and Leave it. Open anyway opened the app. |
| Insight bubble | Pass | "Haunting Calendar changed your mind 5 of 7 times this week." with chip "on phone" and Got it. |
| Ghosts offer | Pass | Bubble "Want apps you stopped using to fade into ghosts? I'd need Usage access. It stays on this phone." with Turn on and Not now. Turn on opened Android's Usage access screen for the app. |
| Usage access state | Pass | I reset the permission with `appops`; the Privacy row changed to "Off. Ghost apps and your week stay empty." and back to On after allowing. |
| Ghost fade after 21 days | Not verified | A fresh emulator has no 21 day history. Covered only by unit tests. |
| Working on: start | Pass up to the plan | Search row "Work on: Friday's exam". Start gave the bubble "I can tap you on the shoulder when a step is ready, even when the app is closed. That needs permission to show notifications. Okay?" with Allow and Not now. Not now was accepted. |
| Working on: plan and later steps | Blocked | F1, F4. |
| Notification ask only once | Not fully verified | I saw it once. I did not start a second task to see whether it stays silent after "Not now". |
| Deck: Delete everything on this phone | Pass | Confirm dialog "Delete everything? ..." with Delete and Keep it. After Delete all counts went to 0, Memory empty, the Working on task gone, and the haunted Calendar returned to a normal tile. |

## DB upgrade (task 3)

- Built the v1 debug app from commit 0d2a212 in a temporary worktree (`SQLiteOpenHelper(..., "usage.db", null, 1)`), installed it on the emulator after removing the release app there, and launched and used it. Pulled the database: `user_version 1`, tables `dodges, events, haunted, insights, meta`, 11 events.
- Built the current debug APK from the current tree (15:26) and installed it with `adb install -r`. App started with no crash. Pulled database: `user_version 4`, `events 11` (kept), new tables `helpers, memories, task_steps, tasks`, `meta 3`.
- Result: Pass for v1 to v4 with data kept. Haunted rows were not in the old data (I could not create one in the old build), so haunted-row preservation is covered by the unit test "upgrades never drop, delete or rewrite existing data" only.

## Unit tests (task 4)

`gradlew testDebugUnitTest --no-daemon --max-workers=1`, JAVA_HOME `F:\DevCache\jdk17\jdk-17.0.21.1+2`, Xmx896m: BUILD SUCCESSFUL in 4m 5s. 16 result files, 100 tests, 0 failures, 0 skipped. The upgrade tests that ran include "upgrade from 3 to 4 only creates the task tables" and "upgrades never drop, delete or rewrite existing data". The 3 to 4 step is SQL-only in tests (no real SQLite); the emulator upgrade above covers the real path from 1.

## Privacy read (task 6)

Calls to the model found in code: `HomeViewModel.kt` 253 (home line: time of day plus goal text), 275 (typed ask: **typed text plus goal text**, F2), `AgentRunner.kt` 55 via `HybridAi.phraseOnDevice` (`ONLY_ON_DEVICE`, may include notes and facts; returns nothing when no on-device model), `TaskRunner.kt` 70 (`askCloud`, goal and step text only, `ONLY_IN_CLOUD`) and 75 (`ask`, goal text, step text, plan text). No other network code (no URL, HTTP client) in the app source. Usage events, insights and notes are not part of any prompt that can reach the cloud (`Recall.pick` with `CLOUD_POSSIBLE` returns goal text only; recall prompts are capped at 600 characters). The only privacy defect is the typed ask text (F2). Logcat: the app has no `Log` calls (per the release doc); I did not inspect logcat for the App Check debug secret.

## Not tested

- Real Gemini Nano (no emulator image has it) and the green "On this device" chip.
- Any visual quality: colours, grain, fonts, Rive face, animations, the ghost and haunt effects.
- More than one home page, long app lists, icon packs, Android 13 notification system prompt (I answered Not now in Pomo's bubble, so the system prompt never appeared), helpers firing at a set time, WorkManager wake after a reboot, uninstalling via Lay to rest.
- Behaviour with App Check enforced.

Risk: the cloud failure (F1) hides everything that needs the model, so the Working on plan and chips remain unproven until the Firebase setup is fixed and the steps are rerun.
