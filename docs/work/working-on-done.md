# Working on (long tasks): done

Commit: f930ba7 (code, tests, NOTICE).

## Built
- A task is a goal plus ordered steps (`domain/Tasks.kt`). Step kinds: app action, small think (on phone, PREFER_ON_DEVICE), big think (cloud only), wait.
- Pure state machine `TaskEngine.next`: looks at the first pending step. Big think runs any time. Small think runs only while home is showing (otherwise "needs home"). App steps always ask the user. Waits start, wait, then complete; paused, stopped and done tasks do nothing.
- Waits are "in N minutes" or "at HH:MM" (next time the clock reads it, DST safe, reusing the helper rule).
- Prompts: `TaskPrompts.big` and `.small` are built from the goal text and the step wording only, hard capped at 6,000 characters (about 1,500 tokens, under the 2,500 rule). Results are cut to 700 characters. Small think also uses goal text only, because on a phone without Gemini Nano it falls back to the cloud.
- Storage: usage.db v4. `domain/Schema.kt` holds the SQL for every step after version 1; `onUpgrade` runs `Schema.upgrade(old, new)`. v4 only creates `tasks` and `task_steps`. Nothing is dropped or rewritten.
- Runner (`data/TaskRunner.kt`): `TaskRunner.advance` does what the engine says under a lock. `TaskScheduler` uses WorkManager (one request per wake minute, plus one `ensure` at app start so waits resume after a reboot). `TaskWorker` runs waits and big thinks in the background, never small thinks, never app steps.
- Pomo bubble: starting a task, results, "Ready for X: Start a 25 minute study timer. Want to?" with Do it, Skip, Later, and failures. Nothing is saved or sent without a tap. The only app steps are clock timers and alarms, opened after the user agrees.
- Deck: a "Working on" section at the top of the Helpers page with the goal, a plain status line ("Step 3 of 9. Wait until 09:00."), the plan, the last check-in, and Do it, Skip, Pause, Resume, Stop. No chat window.
- Notifications are opt-in. POST_NOTIFICATIONS is in the manifest but only asked for from a Pomo bubble, once, when a started task has a wait step. "Not now" (or denying the system prompt) is stored as declined and never asked again. `NotifyPolicy.canNotify` needs the user's yes and, on Android 13 and later, the permission. The worker posts a notification only for a step that needs the user or home, once per step.
- Example: typing "prepare for Friday's exam" gives a plan row (parsed offline by `LocalParser`). It makes one cloud plan, then for each day left (1 to 5, from the weekday named, else 3): wait until 09:00, offer a 25 minute timer, wait 30 minutes, small check-in on the phone.
- "Delete everything" also clears tasks.
- NOTICE: the three OFL font copyright lines were added.

## Tests
100 unit tests pass (79 before, 21 new): state machine and routing, small think needs home, app step always asks, waits and DST, step argument parsing, the whole exam example run end to end with a fake clock (1 cloud plan, 2 asks, 2 check-ins), template and parser, prompt caps, notification policy, and schema upgrade (3 to 4 only creates; no drop, delete, update or insert in any step; v1 and v2 paths).

## Phone (Redmi Note 8 Pro)
- Before: user_version 3, events 9816, memories 0, helpers 0, no task tables.
- `adb install -r` over the existing app: Success. Cold start 3.6 s, MainActivity resumed.
- After: user_version 4, events 9816 kept, memories 0, helpers 0, tasks 0, task_steps 0. No FATAL or AndroidRuntime in logcat.
- No screenshot taken (nothing on the home screen changed).

## Not verified
- Every tap and screen: starting the example, the Working on cards, Do it and Skip, Pause and Stop, the permission bubble and system prompt. MIUI blocks adb taps and nothing was seen on the phone.
- A real cloud plan or on-device check-in (needs the Firebase keys in local.properties and a live run). `InferenceMode.ONLY_IN_CLOUD` compiled but was not run.
- WorkManager waking the runner at a wait end, after app close and after a reboot.
- A notification actually posting.
- Real upgrade with existing tasks (the phone had none); the v3 to v4 step is tested as SQL only, not against a real SQLite in a unit test.
- A small think failing in the background: it just waits 15 minutes and retries.

## Owner tap checklist
1. In search type "prepare for Friday's exam", tap the row, tap Start. Pomo should say it is making a plan.
2. A bubble asks about notifications. Try Allow once on one run; try Not now on another install and check it never asks again.
3. Open the Deck, Helpers page: a Working on card shows the plan and "Step 2 of 9. Wait until 09:00."
4. Change the phone clock to just before 09:00 or use Pause and Resume to test; at the wait end, open home: Pomo asks "Ready for ...: Start a 25 minute study timer. Want to?" Tap Do it and check the clock app opens a timer.
5. After the 30 minute wait, open home: a short check-in line appears with the source chip.
6. Stop removes the card. Delete everything on this phone clears tasks.

## Shortcuts
- The Alarm step type exists in the model but the example only uses timers.
- One bubble speaks at a time; other ready steps wait for the next home visit.
