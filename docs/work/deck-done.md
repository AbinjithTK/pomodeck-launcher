# Fonts, grain and the Deck: done

Item: Android fonts and grain, then the Deck app (helpers, look, memory, privacy). DB v3.

## Built
- Type and texture: Instrument Serif (clock, Deck headings), Mona Sans (body, set once with ProvideTextStyle), JetBrains Mono (chips, labels) as `res/font`. Background is near-black with a faint radial light and a static 128 px noise tile (`drawable-nodpi/grain.png`) drawn once with an ImageShader, no shader program. Used on home, search and the Deck. Layout did not move.
- Deck (`ui/Deck.kt`): full-screen, opened by long-press on Pomo's face, long-press on empty home space, or the "Deck" row in search. Back closes it. Floating pill nav: Helpers, Look, Memory, Privacy.
  - Helpers: rules read as a sentence ("At 22:00 on weekdays, Pomo will say ..."). Builder uses a time stepper, day chips and action chips. Closed action set: say a line, show a card, ask to rest an app (offers "Give it a rest", which is the existing haunt action, only if you tap it). No hide, lock or auto-haunt action exists.
  - Look: icon style (one colour / original), columns (4 / 5), Pomo side, ghost apps (fade / leave), Halloween ghost style toggle, "Turn off all haunting". Saved in the meta table and applied live.
  - Memory: About you, Your goals, What works, each row with "you told me" or "learned from your week". Tap to edit (told items) or forget (any). "Let Pomo learn from my week" toggle: off stops new learning and agents ignore learned weights.
  - Privacy: what stays on the phone, cloud line (goal text only), real counts, Usage access row, "Delete everything on this phone" with a confirm dialog (memories, usage events, insights, dodges, haunted, helpers, kept-solid list). Look settings and meta are kept.
- DB v3: `helpers` table, real `onUpgrade` step (`oldVersion < 3`). `MemoryStore` gained `update` and `remove`; `UsageStore` gained `wipe`.
- Pure code in `domain/`: `Helpers` (nextFire, nextWake, check, sentence), `Look`, `Deck` (MemoryView, DataCounts, PrivacyCopy, DeleteAll, LearnSwitch).

## Scheduling (deviation)
No WorkManager job for helpers. A bubble can only show while home is shown (no notification permission, by plan point 8), so a background job would have nothing to do. Instead the view model sleeps until the next rule time while the app is alive, and every home-shown call checks rules whose time passed since they last fired (skipped quietly if more than 6 hours late). One line speaks at a time; others speak next time home is shown.

## Tests
79 unit tests pass (55 before, 24 new): next fire (weekdays, rollover, exact time, no days), DST spring forward and fall back (New York), no retroactive fire, stale skip, disabled, sentence and day labels, mask round trip, validity, closed action set, store, look round trip and defaults, haunting off, memory groups and sources, edit and forget, learn switch, delete all with real counts, privacy copy, and a scan that no Kotlin source has an em dash, arrow or "-->".

## Phone (Redmi Note 8 Pro)
- Before: user_version 2, 9768 events, 0 memories, no helpers table (pulled with run-as).
- `adb install -r` over the existing app: Success. Launch: Status ok, cold 2.6 s, MainActivity resumed.
- After: user_version 3, `helpers` table exists, events 9816 (9768 kept plus new ingest), memories 0. No FATAL or AndroidRuntime in logcat.
- One screenshot of home while the launcher was resumed: serif clock, grain and gradient visible, grid and dock unchanged.

## Not verified
- Every tap flow (MIUI blocks adb input): opening the Deck by long-press or search row, the builder, toggles, Look chips applying live, Memory edit and forget, Delete everything.
- The Deck screens were never seen on the phone, only compiled. No screenshot of any Deck page.
- A helper actually firing at its time, and the 6 hour skip, on device (only the pure engine is tested).
- Upgrade with real memories and helpers (the phone had none).
- Original icon style and 5 columns visually.
- Font weights: Mona Sans and JetBrains Mono are variable fonts set per weight; only the home screen was checked.
- APK is 51 MB debug.

## Owner tap checklist
1. Long-press empty space on home: Deck opens. Back closes. Repeat with long-press on Pomo's face and with the Deck row in search.
2. Helpers: New helper, set 1 or 2 minutes ahead, Every day, Say a line, Add. Stay on home: Pomo speaks at that time. Toggle off and Remove work.
3. Helpers: Ask to rest an app, pick an app, check the sentence reads right.
4. Look: Original icons, 5 columns, Pomo Left, Leave ghosts, Halloween off. Each changes home at once. Turn off all haunting after haunting an app.
5. Memory: send "remember: I like tea" in search, open Memory, edit it, forget it. Flip the learn switch.
6. Privacy: counts look right, Usage access opens Settings, Delete everything asks first, then counts go to zero.

## NOTICE lines needed
- Instrument Serif, Copyright 2022 The Instrument Serif Project Authors, SIL Open Font License 1.1 (github.com/Instrument/instrument-serif)
- Mona Sans, Copyright 2023 GitHub Inc., SIL Open Font License 1.1 (github.com/github/mona-sans)
- JetBrains Mono, Copyright 2020 The JetBrains Mono Project Authors, SIL Open Font License 1.1 (github.com/JetBrains/JetBrainsMono)
The grain tile is generated noise, no licence needed. Font files were taken from the google/fonts repository.

## Commit
See `git log` on the current branch (sha recorded below).
