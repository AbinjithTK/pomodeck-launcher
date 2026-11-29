# QA r9: v1.3 on emulator qa_pomo (independent test, no code changes)

Tester: worker session, 2026-11-30 00:20 to 00:52. HEAD 6d42608 (local, main). Emulator qa_pomo, -gpu host, no Nano, 1080x2400.
Screenshots (540x1200, F:\DevCache\shots\): home1.png, h3.png, h6.png, h7.png, h8.png, c1.png to c8.png, d4.png, l2.png, l3.png, v1.png, w1.png, y1.png, z1.png, z3.png.

## Build and tests
- `testDebugUnitTest`: 239 tests, 0 failures (counted from build/test-results XML). Gradle reported the tasks up to date, so this is the result of the run at 00:09 on the same sources, not a fresh re-run.
- `assembleDebug` passes. versionName 1.3, versionCode 14.
- Env: JDK17 on F:, GRADLE_USER_HOME F:\DevCache\gradle, TEMP on F:, Xmx896m, one worker.
- Note: the emulator already had an older debug build installed (pause screen read "your limit is 1" with no unit). I installed the fresh APK with `adb install -r` at 00:43 and re-checked the pause screen (fixed, reads "1 min"). Everything before 00:43 ran on the older install; items marked (old build) below were not repeated.

## Upgrade path
- v1.2 release APK cannot be installed over the debug build (signature, and versionCode 13 < 14). Not testable in place.
- I tried to downgrade a copy of usage.db to v5 by hand (pull, drop the four new tables, set user_version 5, push). The shell policy blocked the SQL text, so I did not do it.
- Evidence kept: the `-r` install of the fresh debug build over the previous one kept usage data (Deck Privacy showed Usage events 191 afterwards, limits and threads intact). The v5 to v6 statements are unit tested, and the agent-core note records a real Redmi v5 upgrade with 10,953 events kept. Result: PARTIAL (no v5 file on emulator).

## Results

| # | Check | Result | Evidence |
|---|-------|--------|----------|
| 1 | Home: bigger tiles, labels under every app and dock icon, glyph pills, clock hero, no chat box | PASS | home1.png. 4x4 grid, labels under all apps and the 4 dock icons (Search, Ask Pomo, Deck pills with glyphs, clock 00:22 hero). No chat box on home. Long-name ellipsis not seen: no installed app had a long label. |
| 2a | Haunt: tap haunted app, ghost moves, settles in neighbour cell, both labelled | PASS (stills only) | h3.png: after a tap, Google (ghost) and pluuto swapped cells, both labelled. The run itself and the morph were not captured (no screenrecord). |
| 2b | Stays after force-stop and relaunch | PASS | h6.png, h7.png: ghost for Voice Search still there after force-stop. |
| 2c | Three quick taps open it | PASS | Three `input tap` in a row on the ghost opened com.google.android.googlequicksearchbox. (The first test taps went to the neighbour that swapped in, which is by design.) |
| 2d | Stop haunting returns it, order and Undo unchanged | PASS | Long press showed "Google is haunted. Open now / Stop haunting / Cancel / Remove from home / Edit home". After Stop haunting: "Google is back to normal." (h8.png), and both ghosts became normal icons in their original cells. See finding m3. |
| 3a | Pomo tap opens chat; create, open, delete thread, delete all | PASS / PARTIAL | c1.png thread list. New chat made a thread named after the first message. Delete on one thread removed it. Delete all chats button seen, not pressed (Deck wipe cleared threads, see 6). |
| 3b | open_app | PASS | "open Contacts" showed "Opening Contacts.", Contacts became topResumedActivity. |
| 3c | move_app: Confirm, then Undo | PASS | c3.png card "Move Maps / To the start of page 2 / Move / Cancel". After Move: "Moved Maps." with Undo (c4.png). Undo answered "Put it back." and home shows Maps in its old cell. |
| 3d | set_limit Confirm | PASS | c5.png: "Limit YouTube to 1 min a day, Set limit / Cancel", then limit card with Limit on toggle. |
| 3e | usage_summary card, More detail opens Insight | PASS | c6.png card with app chips and minutes, More detail opened Usage insight (c7.png). See finding m1 (raw package name). |
| 3f | remember / forget | PARTIAL | c8.png: "Remember this / Remember, Cancel" Confirm card shown. I did not press Remember or try forget. |
| 3g | start_task | NOT TESTED | no phrase tried. |
| 3h | No-Nano typed question: Send just this question, cloud toggle off | PASS | "why is the sky blue" gave "Send just this question? ... Send / Keep it here". Keep it here answered "Okay, I left it as it was." |
| 3i | Toggle on, cloud answer shows cloud chip | PASS | d4.png: with the thread toggle on, "open the clock app" returned "Opening Clock." with chip "cloud", and the Clock app opened (Timer tab). |
| 3j | Cloud tool call: did a tool card come back | PASS (no card, by design) | The cloud call was a function call to open_app. open_app is read-only so no card appears, just the text line and the app opening. A mutating cloud tool (set_limit) was not tried. |
| 4a | 1-minute limit, pause screen | PASS | l2.png and u2.png: "You've had 2 minutes of YouTube today. Want to do something else for a bit?", "2 min today · your limit is 1 min", big green Open anyway, Not now below. The pause only appeared once the day's use passed the limit (first open at 1 min limit went straight through). |
| 4b | Open anyway opens the app, Not now returns home | PASS | Not now: topResumedActivity was the launcher. Open anyway: YouTube opened. |
| 4c | Deck limits list: +, -, Remove | PARTIAL | + worked (5 min to 10 min at the + glyph). Remove removed the row. See finding M1 for the + tap that removed a limit. Minus not pressed. Usage insight screen: PASS (c7.png: summary, Worth a look, per-app 7-day bars, Change limit / Set a limit). |
| 5 | Floating Pomo: turn on, tap over another app opens chat | PASS | Deck > Privacy > Show Pomo over other apps on (overlay permission granted with appops). Over the dialer (y1.png) Pomo showed; tap opened MainActivity (topResumedActivity). |
| 5b | Quick ask with Open chat | NOT TESTED | long press attempt landed back on the chat (the dialer task was behind the launcher task), so I did not see the ask field. The previous worker's note records it passing. |
| 6a | Privacy: no usage, package names, labels from usage in a cloud request | PASS by code and unit test, NOT seen on the wire | ChatPrompts.kt: a model call = new message + at most 2 earlier typed user lines + goal text; "Nothing from usage, the app list, limits or Pomo's own earlier replies goes in"; cloud declarations are static text. ChatTest has a privacy test. I did not capture the outgoing request. Note: the typed message itself goes (e.g. "limit YouTube to 1 min"), which is the user's own text. |
| 6b | Delete everything in Deck clears threads and limits | PASS | Deck > Privacy > Delete everything on this phone > Delete. Afterwards the chat list was empty (z3.png: a fresh empty chat) and YouTube opened with no pause even though it was past its 1 min limit. |
| 7 | Copy: no em dashes, arrows, brand names | FAIL (1 item) | Scan of all .kt and .xml under src/main for U+2014, U+2013, U+2192, U+2190, U+21D2: none. Brand names in string literals: ChatViewModel.kt:347 HINT names "Instagram". See m2. |

## Findings

### Blocker
None.

### Major
None found. (Candidate, M1 below, is rated minor because it is reversible.)

### Minor
- m1 (copy bug) Raw package name in the usage nudge. `domain/TimeWaste.kt:32` builds "It's late and ${label(best.key)} has had about N minutes tonight." and on the emulator it printed "com.google.android.apps.nexuslauncher" (c6.png, c7.png), because that other launcher has no label. Shown in the usage_summary card and the Insight screen. Suggest fall back to a plain word ("an app") or skip home launchers.
- m2 (copy rule) `chat/ChatViewModel.kt:347` HINT: "I didn't quite get that. Try: open Maps, limit Instagram to 30 min, ..." names a third-party brand in UI copy, against the product rule. Use a neutral example (for example the Clock or Maps).
- M1-minor Deck limits row: the + and Remove controls sit next to each other (about 30 px apart in the 540 px shot) and small. A tap at the right edge of the + glyph (x=216 in the shot, + is at about x=207) removed the YouTube limit twice, with no confirm. Tapping at the glyph centre worked. Suggest bigger touch targets and a gap. Seen in DeckScreen limits list (not read, file:line not given).
- m3 Stop haunting on one app also turned the second haunted app (Voice Search) back to a normal icon. I could not tell whether Stop haunting is meant to clear all or whether Voice Search was a stale haunt state. Please check against the intended behaviour.
- m4 An empty "New chat" thread stays in the list after opening a new chat and leaving without typing (m4 screenshot in thread list showed "New chat").
- m5 Privacy copy does not mention the per-thread cloud toggle ("A typed question only when you tap Send on that one question"), but with the toggle on every typed message and up to 2 earlier typed lines go to the cloud. The toggle's own line says it, so this is a gap, not a lie. The Delete everything dialog also does not list chats and limits, though they are cleared.
- m6 After the first tap on a haunted app the ghost has moved, so a fast triple tap by a person lands on the app that swapped in (I made this mistake in testing). By design but worth a line in the guide.

## Could not test or only partly
- Upgrade from a real v5 database (see above).
- Haunt run and morph in motion (no screenrecord made), timing, and animations-off.
- Long-name ellipsis on tiles.
- Nano on-device lane (no Nano on the emulator), set_limit through the cloud lane, a cloud text answer to a typed question, "Send" on Send just this question.
- start_task, forget, Remember button, Delete all chats button, minus button in Deck limits.
- Floating Pomo quick ask and Open chat.
- Outgoing cloud request contents (checked code and unit test only).
- Redmi (not connected). MIUI pop-up permission.

## Skipped or at risk
The unit-test count came from the 00:09 run, not a forced re-run. Taps used screenshot coordinates doubled to the 1080x2400 screen. The emulator data was modified by this test (limits, threads, then Delete everything).
