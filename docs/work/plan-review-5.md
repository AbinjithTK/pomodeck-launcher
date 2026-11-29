# Plan review 5: v1.4 spec (peek panel, cards, slices)

Review only. No code changed, nothing run on a device. Written 2026-11-30 for work item it_18f1804d.

Read: `docs/design/v14-spec.md` (all), `.kiro/specs/peek-panel/*`, `.kiro/steering/*`, `docs/research/v14-product-research.md` (sections 1.2, 3, 4 headings and the AI limits), `docs/research/v14-design-refs.md` (panel and type rules), and the real code the spec names. Paths below are under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`, written `src/`. Not read in full: the rest of the research file, `DESIGN.md`, `ui/Deck.kt` beyond the Privacy page, `HomeViewModel.kt` beyond the lines quoted.

Points 1 to 8 would break the build or the feature as written. Points 9 to 16 are wrong names, ownership and product-rule gaps. Points 17 to 24 are smaller.

---

## A. Would break things

### 1. Cards in the panel cannot run their buttons: card actions need an open chat thread

Problem. The spec renders Confirm cards inline in the panel for Start 25 min, Set {m} min, Remind me in 10, Catch, Pick and the pause tiles. The only code that runs a card button is `ChatViewModel.onCardAction`, and its first line returns when no thread is open. `core` (the `ChatCore`) and `AndroidEnv` are private to that class, so `PeekCards` and `PeekPanel` cannot call them. Also `ChatCore.handle` takes two arguments `(call, chip)`; the spec writes `ChatCore.handle(ToolCall(...))`.

Evidence. `src/chat/ChatViewModel.kt:232-233` (`fun onCardAction ... val tid = _ui.value.threadId ?: return`), `:65` (`private val core`), `:285` (`private inner class AndroidEnv`), `src/chat/Tools.kt:348` (`fun handle(call: ToolCall, chip: String?)`). Spec 2.1, 2.4, 2.5, 2.6 and 1.4 item 5.

Fix. Add to S1 one small public entry on `ChatViewModel` (or a new `PanelActions` class that wraps the same `ChatCore`): `fun panelCall(call: ToolCall, chip: String): Flow/callback of ChatCore.Step` and `fun panelConfirm(call, chip)`, with no thread needed. Cards built by `PeekCards` carry the tool and args in the existing `Cards.confirm` context, and the panel routes `CONFIRM_ACT`, `CANCEL`, `OPEN_APP`, `OPEN_ACCESS`, `OPEN_INSIGHT` to it itself. Only the ask line uses a thread (through `quickAsk`). Put this in the S1 task list and S1 tests, because S2 and S3 depend on it. Correct the spec call to `handle(call, chip)`.

### 2. The mic on the ask line (spec 1.5) does not match `VoiceSession`

Problem. The spec says tap the mic, the recognised text goes in the field, then through `quickAsk`, and silence for 3 s ends it. `VoiceSession` is a continuous speech-to-speech cloud conversation. It exposes only the model's output transcript, never the person's words, and the only controls are `start()` and `stop()`. There is no one-shot ask, no input text, and nothing goes through `LocalParser`, the Confirm cards or the "Send just this question?" gate. It also needs RECORD_AUDIO granted already (the panel is not allowed to ask), and the Deck switch is the only consent. Audio goes to the cloud while the session runs.

Evidence. `src/voice/VoiceSession.kt:34-60` (`startAudioConversation`, `transcriptHandler = { _, out -> ... driver.say(it) }`, class comment "The microphone audio goes to the cloud"). Spec 1.5.

Fix. Remove the mic from S1. If wanted later, make it a plain "Talk to Pomo" toggle that starts and stops the existing live session (same as the Deck switch, same cloud caption, no text in the field) and say so honestly. A real one-shot mic needs an on-device recogniser (`SpeechRecognizer`), which the spec itself says is unconfirmed. Delete requirement 7 and the mic rows from section 1.2 for S1.

### 3. `ForegroundApp` reads the last 10 seconds, so it finds nothing for any app open longer than 10 seconds

Problem. The spec returns "the most recent ACTIVITY_RESUMED package ... in the last 10 seconds". An app's resume event is written once, when it comes to the front. A person who has been in one app for 5 minutes has no resume event in the last 10 seconds, so the card never shows in the main case. The 10 second figure is also marked "not verified" in section 8, but the design depends on it.

Evidence. Spec 2.4 ("`UsageStatsManager.queryEvents` for the last 10 seconds"). Existing reader for comparison: `src/data/UsageIngestor.kt:18-29` reads from a stored cursor and maps `ACTIVITY_RESUMED`/`ACTIVITY_PAUSED`.

Fix. Query from about 2 hours back (or since the last screen-off), walk the events in order, and keep the last `ACTIVITY_RESUMED` for a package that is not ours and not a home app. Skip a package whose last event is `ACTIVITY_PAUSED` only if a different package was resumed after it. Add the pure walker to the unit tests with a long-running-app case and an app-switch case. Keep the read to one call, on a background dispatcher.

Related: "not a home launcher" needs the list of home apps, and Android 11+ hides other apps unless the manifest says so. `AndroidManifest.xml` `<queries>` has MAIN/LAUNCHER but no `MAIN` + `HOME` intent. Add it in S2 or the filter silently does nothing.

### 4. `PeekActivity` lifecycle: it can stay alive, stale, in its own task

Problem. `singleInstance` + `taskAffinity=""` + `excludeFromRecents` gives a task of its own. If the person presses Home or switches apps while the panel is open, nothing finishes it. The next tap re-delivers an intent and spec says "do nothing if already open", so the person sees an old panel (old cards, old answer, maybe an old Confirm) or nothing. The service also needs to hide its face while the panel is open, but the only existing signal is `launcherInFront`, which is for `MainActivity`.

Evidence. Spec 1.1 (manifest entry and the `onNewIntent` shortcut), 1.4 item 1. `src/overlay/PomoOverlayService.kt:505-507` (`launcherInFront`, `onLauncherFront`), `src/overlay/OverlayControl.kt` (only `setLauncherInFront`).

Fix. Finish the activity in `onStop` (call `finishAndRemoveTask()`), and make `onNewIntent` rebuild the panel from fresh data rather than ignore. Add `OverlayControl.setPanelOpen(Boolean)` and have `applyFront()` hide the face for either flag. Put both in the S1 file list (`OverlayControl.kt` is not listed). Add an emulator check: open the panel, press Home, tap Pomo again, the panel is fresh.

### 5. "If `startActivity` throws, fall back to chat" does not catch the real failure, and S1 deletes the only working ask path before the Redmi is checked

Problem. A blocked background activity start (Android 15 overlay rules, or MIUI "Display pop-up windows while running in the background") usually does not throw. The call returns and nothing opens, so the person's tap does nothing, which is what requirement 15 forbids. The current code wraps `startActivity` in `runCatching` and has the same hole, but today the full chat is the same kind of start, so there is no worse fallback. The spec removes `toggleAsk`, `showAsk`, `showAnswer` and the ask window in S1, which is the only path that works without starting an activity. The Redmi check is task 6, last.

Evidence. Spec 1.1, 1.6, 8 (MIUI line, marked unverified), `.kiro/specs/peek-panel/tasks.md` task 6. `src/overlay/PomoOverlayService.kt:333-340` (`openChat` with `runCatching`), `:176-177` (`onTap`, `onLongPress`).

Fix. Do not delete the service ask window in S1. Keep it behind a fallback: `PeekActivity.onCreate` sets a process flag; the service posts a 700 ms check after the tap; if the flag is not set, it shows the old ask window (long press path) or opens chat. Remove the old ask code in S4 only after the Redmi check passes. Move task 6 (Redmi check) to run inside S1, before S2 starts. Also check Android 14 and 15 emulators, not only the default one.

### 6. Home tap: the spec adds a third ask surface, and conflicts with the v1.2 decision

Problem. Home already has the bubble ask and the full chat. The v1.2 plan fixed the Pomo bubble as the only chat surface, and the spec now puts a panel layer on home next to it. `HomeViewModel.openAsk()` already opens the chat when `onOpenChat` is set, which MainActivity always sets, so today a home tap goes to chat. The bubble ask field state (`askOpen`) is mostly dead. The panel layer on home adds back-handling and layer logic in `MainActivity` (the `BackHandler` enable condition lists `deckOpen`, `chatOpen`, `insightOpen`, `pause`) for little gain, since on home the person already sees the home screen.

Evidence. `src/HomeViewModel.kt:371-375` (comment "The only place to chat", then `if (open != null) open()`), `src/MainActivity.kt:54,61`. Spec 1.1 and requirement 2.

Fix. Keep S1 to the over-other-apps panel only. Leave the home tap as it is (chat). If the owner wants the panel on home, do it in S4 as a separate small change, with the BackHandler condition updated and the stale bubble ask comment cleaned. This also shrinks S1.

### 7. The panel is slow to open as specified

Problem. A new activity in a new task, a Compose cold start, a Rive 40 dp face, `todayMs()` (a full `queryAndAggregateUsageStats` for the day), `queryEvents`, `store.tasks()` and `store.steps()` per task, and the ranker all sit in the open path. The spec has no budget and no rule about what blocks the first frame. On the Redmi this reads as a lag after the tap.

Evidence. Spec 1.2 (face), 1.4, 2.1 to 2.4. `src/data/LimitCheck.kt:24-31` (`todayMs`, not cached). `src/PomoApp.kt:25` (Rive init at app start, ok). `src/chat/ChatViewModel.kt:94-103` (`Apps.load` on each quick ask).

Fix. Set a budget: scrim and panel shell with the ask line drawn in the first frame, no data. Cards load on `Dispatchers.IO` and fade in (the stagger is already specified). Use a static face image in the panel, not a second Rive view. Cache `todayMs` for 30 s in memory. Never call `Apps.load` before the first frame (load it on first ask). Add an emulator check that logs time from tap to first frame and to cards (`am start -W` for the activity), and put the number in the done note.

### 8. "Delete everything" does not clear `peek.*` keys, and no slice owns the fix

Problem. Requirement 16 and the spec say Delete everything clears every `peek.*` meta key. `DeleteAll.run` calls `clearAll`, `wipe`, `clearHelpers`, `clearTasks`. `UsageStore.wipe` is documented "Settings (meta) stay". There is no prefix delete for meta. `Store.kt`, `SqliteUsageStore.kt` and `domain/Deck.kt` (where `DeleteAll` and `PrivacyCopy.DELETE_WARNING` live) are in no slice's owner list.

Evidence. `src/domain/Deck.kt:84-90`, `src/domain/Store.kt:20-21`, `src/data/SqliteUsageStore.kt:318`. Spec 2.4 last line and test table row "Delete everything".

Fix. In S1 add `UsageStore.clearMeta(prefix)` (and the in-memory fake), call it with `"peek."` in `DeleteAll.run`, and put `Store.kt`, `SqliteUsageStore.kt`, `domain/Deck.kt` in S1 ownership. S1 also owns the m5 delete-dialog copy, which is the same constant. Test that dismissed, focus and fg switch keys are gone while `checkin.enabled` stays.

---

## B. Wrong premises, wrong names and ownership

### 9. File names in the spec and slices do not exist

- `ui/Deck*.kt` and `ui/DeckPrivacy*.kt`: there is one file, `src/ui/Deck.kt` (518 lines). The Privacy page and the Delete dialog are at about `:490-520`.
- `home/*.kt` for tile, dock and bubble polish (spec 4.1, S4): the home screen is `src/ui/HomeScreen.kt` (458 lines), the bubble is `src/ui/PomoBubble.kt`, and `src/home/` holds `EditMode.kt`, `Reorder.kt`, `RunAway.kt` and similar.
- `ui/` "chat renderer" (spec 4.2, S4): it is `src/chat/ChatScreen.kt` plus the card drawing in the chat package, not `ui/`.
- `data/Ghosts.kt` for the haunt Stop fix (m3) is a store/prefs file; the Stop action is in `HomeViewModel.act` (`SayAction.Unhaunt`, `:226`) and `ui/Haunted.kt`.

Fix. Rewrite the owner lists with real paths. The spec already says patterns must be confirmed, so do it now, in this spec, so that the slice owners are not guessing.

### 10. S2 and S4 need `HomeViewModel.kt` and `domain/Deck.kt`, which they do not own

Problem. The new switch (`peek.fg.on`) and bedtime row must be state in the Deck, which is built in `HomeViewModel` (the `DeckState` copy near line 720: `overlay`, `checkins`, `speak`, `live`) and defined in `domain/Deck.kt`. HomeViewModel is 992 lines, touched by S1 only for "the Pomo tap handler line".

Evidence. `src/HomeViewModel.kt:716-723`, `src/domain/Deck.kt`.

Fix. List `HomeViewModel.kt` (one block) and `domain/Deck.kt` under S2 and S4, in order, never in parallel with any other slice that edits them. Or put all new switches in a small `PeekSettings` object read straight from meta by the Deck row, with no `DeckState` change. The second is smaller.

### 11. S3 touches `MainActivity.kt` even though the spec says it does not

Problem. The spec says S3 avoids `MainActivity.kt` by passing a provider through `LimitsViewModel`. But `PauseScreen(label, usedMin, limitMin, onOpenAnyway, onNotNow)` is called at one place, `MainActivity.kt:89`, and the new tiles need new parameters and callbacks there. The rationale is wrong. It is not a conflict with S2, because S2 does not edit `MainActivity`, but the slice table is misleading.

Evidence. `src/MainActivity.kt:88-91`, `src/ui/Pause.kt:35`.

Fix. State plainly that S3 edits one call site in `MainActivity.kt` after S1 has merged. Say S2 must not edit `MainActivity.kt`.

### 12. S1 and S3 hand work to later slices

Problem. S1 "leaves a marked extension point" in `PeekPanel.kt` for S2's `Catch.split` hook. S1 "leaves a one-line hook" for Pick that S4 wires, while S3 builds `PickOne` and `PickCards`. S3 pause tiles need the thread-less Confirm path from S1 (point 1) and the focus timer helper. That is three hand-offs through a file that S1 owns.

Fix. S1 ships `PeekPanel` with a small `PeekHooks` interface (ask pre-processor, extra card sources) so later slices add a class, not edit the panel. Or S3 owns the pick button end to end (pick lives on the focus card, so S3 edits `PeekCards.focus`; then S3 must run after S1 and not beside S2 if S2 also edits `PeekCards.kt`, which it does). Choose one. Simplest: run S2 and S3 one after the other, S3 first (smaller, fewer hooks).

### 13. S1 is too big

S1 holds: four QA leftovers (m3 to m6), tokens, a new activity, manifest and theme, the panel, motion object, the ranker, copy check, two card builders, the service rewrite, the thread-less confirm path (point 1), the delete-everything fix (point 8) and, per the spec, the mic. It is the slice everything else waits for, and it has a service rewrite, a new task, and a new window type, which are the riskiest pieces.

Fix. Split: S1a QA leftovers and tokens (small, no new window, lands first). S1b the panel shell with the ask line, the thread-less confirm path, focus and calm cards, and the service change with the fallback from point 5. Rank and cap can move to S1c, because with two cards the panel does not need it yet.

### 14. The "Look setting for animations" does not exist

Problem. Spec 1.7 reads the system animator scale and "the launcher's own Look setting for animations (the existing 'animations off' switch used by the haunt motion)". `domain/Look.kt` has no such field, and a grep for an animation setting finds only the system scale. The haunt code uses `reducedMotion()`, which reads `ANIMATOR_DURATION_SCALE == 0f` once.

Evidence. `src/ui/HomeScreen.kt:450-457` (`internal fun reducedMotion()`), `src/ui/Haunted.kt:53` (comment "With animations off"). Spec 1.7.

Fix. Use `reducedMotion()` only and say so. Do not add a Look switch (not asked). Reduced motion reads at composition with `remember`, so changing the setting needs a reopen of the panel; that is fine for an activity that finishes in `onStop`.

### 15. m4 may already be fixed, and the new panel creates the same junk threads

Problem. The spec lists m4 (empty "New chat" threads linger) as open. The code calls `store.dropEmptyThreads()` in `open()`, `newThread()`, `openThread()` and `backToList()`. Separately, every panel ask goes through `quickAsk`, which creates a thread per question and never deletes it; a person who uses the panel often fills the chat list with one-line threads, and a Catch or an ask that only needed a Confirm leaves a thread behind.

Evidence. `src/chat/ChatViewModel.kt:81,121,...` (`dropEmptyThreads`), `:94-103` (`quickAsk` creates a thread each time).

Fix. First check m4 against the running build before writing a task for it. For the panel, decide: reuse one rolling "Quick asks" thread per day, or keep the thread only when the answer or card needs the chat. Say which in the spec, and add a test.

### 16. Check-in queue: two readers, one line

Problem. The calm card reads a queued check-in line with `CheckIn.take`. Home already consumes the same queue on each home show and removes the line. If the panel takes it, home never says it; if home takes it first, the panel never shows it. Also, `CheckIns.run` already posts a notification when notifications are allowed, so a check-in line can be pushed once as a notification, again as a card, and a third time in the bubble, none of which is counted by the new "3 a day" cap.

Evidence. `src/data/CheckIns.kt:59-61` (queue and `post`), `:66-72` (`take`), `src/HomeViewModel.kt:795-798` (`sayQueuedCheckin`). Spec 2.2 and 3.4.

Fix. Peek the queue without removing (`CheckIn.live` on the decoded list), and mark a line shown in a `peek.shown.<rule>` key. Count notifications posted by `CheckIns.post`, `LimitNotifier` and wind-down in one counter, or say in the spec that the cap covers only the panel's own lines. State which. Also fix the contradiction in 3.4: `app` is listed as proactive but "never a push", so it is not proactive; remove it from the proactive list.

---

## C. Product rules and research

### 17. Wind-down uses a default-importance channel; research says to use a quiet one

Problem. Spec 2.8 posts the wind-down line "on the existing Working on channel". That channel is created with `IMPORTANCE_DEFAULT` (sound and heads-up). Research 1.2 says Pomo should own one small, quiet channel and that a notification alone worsens attention.

Evidence. `src/data/CheckIns.kt:77` (`NotificationChannel("pomo-tasks", "Working on", NotificationManager.IMPORTANCE_DEFAULT)`), `docs/research/v14-product-research.md` section 1.2 (last bullet).

Fix. Wind-down is a panel card only in v1.4, no notification. If a notification is wanted later, use a new `IMPORTANCE_LOW` channel, and remember a channel's importance cannot be changed after creation.

### 18. Usage reading outside the opt-in switch

Problem. Product rule: opt-in for anything that reads usage. The calm card and the Pomo line read today's total (`todayMs`) on every panel open whenever Usage access is already granted. Granting Usage access is an opt-in, but the spec says the panel reads no usage "unless a card needs it and its switch is on" (requirement 8), and the calm card has no switch of its own. Also "Turn on Usage access" is shown as a card when access is off, then asked again after 7 days: a repeated ask for a permission.

Evidence. Spec 1.4 item 3, 2.2, requirement 8. `.kiro/steering/product.md` ("Opt-in for anything that reads usage").

Fix. Say in requirement 8 that Usage access itself is the opt-in for the calm card and recap, and that only the foreground-app read has its own switch (that is true to the code). Ask for Usage access once, not on a 7 day repeat; after Not now, show nothing about it.

### 19. Catch: the split rule will split lists, the one Confirm for a set does not exist, and two clock launches collide

Problem. (a) "buy milk and bread" splits into two notes under the spec's "and, also, then, comma plus a verb" rule. The tests only cover "and" inside a word. (b) The spec says one `CONFIRM` card for the whole set. `Cards.confirm` takes one tool and one args string, and `CONFIRM_ACT` runs one call. A set card is new card JSON and a new action. (c) Confirming a set that holds an alarm and a timer starts the clock app twice in a row from `env.alarm` and `env.timer`; the second launch lands on top of the first and the first is lost. (d) The result line "Caught. {n} things saved." counts clock launches as "saved". (e) Unmatched pieces become notes, so any spoken text is stored.

Evidence. `src/chat/Cards.kt:127-131` (`Cards.confirm(title, detail, button, tool, argsJson, chip)`), `src/chat/ChatViewModel.kt:~240` (single `core.confirmed`), `:303-304` (`alarm`, `timer` via `ActionRunner.run`). Spec 2.3.

Fix. Split only when each side parses as a tool call or starts with a verb `LocalParser` knows; otherwise keep the whole line as one note. At most one clock-launching call per set (the first), the rest are listed as "set it yourself" or skipped with a line. Add a `Cards.confirmSet` with a list in the context, or show one Confirm per piece (up to 3), which needs no new card. Say "Done. 2 of 3." and name the one that did not run. Add tests for list-with-and and for two clock calls.

### 20. Features that need Gemini Nano

Problem. The test phones have no Nano. The spec handles this for most cards (rules first), but three places still rely on it or are untestable: the "messy line" Catch model path, rewording of calm and recap lines, and the S2/S4 emulator checks of "wording". Catch without Nano says "I could only split that part. Want me to save the rest as a note?", which is the same thing as the fallback and adds a prompt for every messy line.

Fix. Declare in the spec: v1.4 ships rules only on both test phones; model reword is optional code that cannot be verified here and goes behind a clear flag, off in the demo build. Drop the extra "Save note" question; for an unparsed line, let the ask path run as today.

### 21. Copy that reads generic or argues with itself

- "Nothing needs you." / "All quiet. What do you need?" are filler. A line with a fact reads better: the time, or the one next step. The all-clear card has no button and no reason to open; consider showing no card and only the Pomo line.
- "That's all for now. Want to take a break?" after three "Not this one" nudges the person who said no three times. Ask nothing: close the card.
- "Caught. {n} things saved." and the title "Catch these?" use a made-up verb. Use "Save these?" and "Saved 2."
- "Done?" / "How did {goal} go?" appears after the timer time passes, even when the person cancelled the timer in the clock app. Pomo cannot see the timer; say "Time's up on the 25 minutes. Next step?" only if the card was started from Pomo and ask once.
- Wind-down: "Want me to set tomorrow's alarm?" assumes the person wants an alarm. Show it only when a wake time is already saved; otherwise show nothing.
- The Pomo-knows switch label "Pomo knows which app is open" is accurate but the Privacy line is long; split it into the switch line (what it does) and the second line (stays on phone), per the store-copy glance rule.

### 22. Things research said to leave alone that crept in

- Research 1.3 says not to build a feature on the "phone nearby" effect, and ideas 9, 11, 12 stay out. The spec honours that. It does add Pick one for me (idea 8) as a button on the focus card and recap (idea 10); both were ranked as small, fine.
- The recap chart is the only visual item in the panel and it has no research source for bars; keep, but it is the first cut if S4 is late.
- The spec says "no streaks" and means it; but the focus card stores `peek.focus.count.<week>` and the recap says "You finished {k} focus rounds". That count is a score. Cut the rounds line, or keep it only as a plain fact with no comparison. Say which.

---

## D. Smaller points

### 23. Android and layout pitfalls not in the spec

- `windowSoftInputMode=adjustResize` is mentioned in 1.4 item 7 but missing from the manifest entry list in 1.1. With edge-to-edge and a translucent window, add `imePadding()` too, or the ask line hides under the keyboard on MIUI.
- `android:windowAnimationStyle=@null` hides the system transition, but `overridePendingTransition(0, 0)` is deprecated on Android 14; use `overrideActivityTransition` with a version check. Predictive back: finish after the out animation only on a normal back; on a back gesture preview, do not run the 200 ms exit twice.
- Panel docked "to the side where Pomo sits" with 88% width leaves a 12% strip of the underlying app that looks tappable but is the scrim. Say the scrim takes every touch outside the panel (it does close).
- Every ask from the panel runs in a `ChatViewModel` created with `viewModels()` in `PeekActivity`, separate from the one in `MainActivity` (`:chatVm`). The Deck chat list shows threads from the database, so it is fine, but a Confirm still open in the panel is unknown to the chat screen. Say so.
- A good side effect to keep: the on-device model only runs in the foreground, and the old overlay ask ran in a service. The panel as an activity makes on-device asks possible over other apps. Note it in the spec, and check on a phone that has Nano (none of the test phones do).
- `ChatCore.handle` can return `Step.Ask` with a card for `usage_summary` ("More detail" opens the Insight screen through `chatVm.onOpenInsight`, which exists only in `MainActivity`). In the panel that action has no target; open `MainActivity` with an Insight extra, or hide the button.

### 24. Tests that are missing

- A test that every `PeekCards` string passes the same scan as spec 5.1 is listed. Missing: a test that `PeekCards` never takes a package name, app label or usage number into a string that can reach `ChatPrompts` (the spec asks for it under "Privacy" but only for the foreground app).
- Thread-less confirm path (point 1): confirm runs the tool, cancel runs nothing, a stale card does nothing.
- `ForegroundApp` walker with a long-running app and with our own package last.
- Delete everything clears `peek.*` and keeps other keys (point 8).
- Panel opened twice in a row, and after Home (point 4); a tap with the activity start blocked shows the fallback (point 5). The last two are emulator checks, not unit tests.
- Pause tiles never remove or reorder "Open anyway" and "Not now" (a test on the tile list builder plus a visual check).
- The spec asks for "239 tests"; the count should be read from the build at the start of S1, not copied.

---

## Recommended slice order and file owners

Order. Each step starts only after the previous one is merged, except where noted.

1. **S1a: leftovers and tokens.** Check m1, m2, m4 against the running build (m4 may already be done). Fix m3, m5, m6 copy and tests. Add `clearMeta(prefix)` and the Delete everything change.
   Owners: `HomeViewModel.kt` (Unhaunt handling only), `ui/Haunted.kt`, `ui/Deck.kt` (Privacy page and Delete dialog), `domain/Deck.kt`, `domain/Store.kt`, `data/SqliteUsageStore.kt`, tests.
2. **S1b: panel shell over other apps.** `PeekActivity`, theme style, manifest, service tap and long press with the fallback kept (point 5), `OverlayControl.setPanelOpen`, thread-less confirm path, ask line through `quickAsk`, focus and calm cards (rules only), `PeekMotion` with `reducedMotion()`. No mic. No home layer.
   Owners: `overlay/PeekActivity.kt` (new), `overlay/PomoOverlayService.kt`, `overlay/OverlayControl.kt`, `overlay/ChatRoute.kt`, `AndroidManifest.xml`, `res/values/themes.xml`, `ui/PeekPanel.kt` (new), `chat/PeekCards.kt` (new), `chat/ChatViewModel.kt` (add the public panel entry only), `domain/PeekCopy.kt` (new), tests. `MainActivity.kt` is not touched.
   Gate: Redmi check of the panel over another app, and the tap-to-cards time (point 7), before S1c.
3. **S1c: ranking and cap.** `domain/PeekRank.kt`, `PeekCards` ranking wiring, queue peek (point 16), tests. Owners: `domain/PeekRank.kt`, `chat/PeekCards.kt`, `data/CheckIns.kt` (read only function), tests.
4. **S3: pause alternatives and pick one.** Owners: `ui/Pause.kt`, `domain/PauseAlts.kt`, `domain/PickOne.kt`, one call site in `MainActivity.kt`, `chat/PeekCards.kt` (pick button on focus). Runs before S2 so that two slices do not share `PeekCards.kt`.
5. **S2: catch, app underneath, switch.** Owners: `domain/Catch.kt`, `data/ForegroundApp.kt`, `AndroidManifest.xml` (the `HOME` query), `ui/PeekPanel.kt` (one hook), `chat/PeekCards.kt` (catch, app), `ui/Deck.kt` (switch row and its line), `HomeViewModel.kt` or a `PeekSettings` object (point 10), tests.
6. **S4: recap, wind-down (card only), home polish.** Owners: `domain/Recap.kt`, `domain/WindDown.kt`, `chat/RecapCards.kt`, `ui/Deck.kt` (bedtime row), `ui/HomeScreen.kt`, `ui/PomoBubble.kt`, chat card drawing, and, only if wanted, the home panel layer in `MainActivity.kt`. Remove the old service ask window here, after the Redmi check.

S2 and S3 should not run at the same time (they both edit `PeekCards.kt` and `PeekPanel.kt` hooks). If the owner insists on parallel, give S3 its own `PickCards.kt` and keep the pick button as a flag on focus that S1b already renders.

## Not verified in this review

Nothing was run. I did not confirm: Android 15 background-start behaviour for overlay windows, MIUI pop-up behaviour, `UsageStatsManager.queryEvents` timing on the Redmi, whether m1 to m3 still fail on the current build, the exact line numbers in `HomeViewModel.kt` beyond those quoted, or `ChatScreen.kt` card drawing. Line numbers are from files read in this session and may move when S1a lands.
