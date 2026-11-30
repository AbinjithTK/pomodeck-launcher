# v1.6 C1a: widget card in chat

Code commit 25eeafa on local main (not pushed). Shots in `docs/work/c1a/` (each 630x1400).

## Added scope (agreed with the conductor)
C0a had done only schema v9. The rest of step 2 is in this slice, with tests: `widget/WidgetPatch.kt` (closed op list: set_size, rename, set_var_init, add/set/remove component, add/set calc; 2 KB, 12 ops, all or nothing, whole result re-validated), `ChangeCheck` (retype refused, hidden entries listed, shadow run on a copy; same file), compare-and-swap `applyChange` plus version prune (keep 10) in `SqliteUsageStore`, `versions` and `oldSpec`, states `draft` and `saved`, `WidgetLimits` (12 placed vs 30 kept vs 5 drafts, tested), `WidgetRec.thread`. No schema change beyond v9. `saveState` now replaces only the vars and tables the state holds, so entries of a table a change hid are kept.

## Built
- Chat `Widget` card (one component in `chat/Cards.kt`, stores only the widget id). Live widget at true cell size, version chips, Viewing band with Use this one and Back to latest, Save, More (Clear test entries, Remove), up to 3 try chips, removed and gone states, build placeholder with Cancel, failure with Try again and Use a template.
- Lane R (`widget/WidgetChange.kt`): bigger, smaller, wider, taller, 2x3, call it X, change the goal to N (one match only), remove the X (one match only), undo that. Never guesses.
- Lane C: build and change ask for Send first. The Send card shows the exact words. A change sends the request text and the layout (cut to 6 KB), never entries. Patch under 2 KB, 1 repair, `CloudGuard` 30 s, 20 changes a day, builds use the existing daily cap. Failure offers a rebuild through the same Send card.
- Template asks build instantly on the phone. Drafts last 7 days, go with their chat, are never on a home page.
- Going back makes a new version. If it would hide entries, a confirm card asks first.
- `chat/ChatScreen.kt` got one hook (provider and Widget branch). It is not in the C1a owner list but the card cannot draw without it.

## Tests
`:app:testDebugUnitTest`: 711 tests, 0 failed (new: WidgetPatchTest, ChangeCheckTest, WidgetLimitsTest, WidgetChangeTest, WidgetCardTest). `assembleDebug` built.

## Seen on the emulator (qa_pomo on port 5600, install -r over the existing app, no crash in the crash log)
- "make me a water tracker widget": card appears at once (chat0/chat2), tapped + twice, count 2.
- "bigger" (offline): v2, 3 by 2, entries kept (polish.png). Version chips v1 v2 (chips.png). Viewing version 1 (viewv1.png). Use this one gave v3 "Went back to version 1", 2 by 2, count still 2 (useone.png).
- Custom ask: Send card with exact words (sendcard.png), Send, a real cloud build gave "Mood Log" (cloud.png, bottom of screen).

## Not seen
- Lane C change (cloud patch) on a device; only unit tests with a fake model.
- Confirm card for hidden entries on a device; CAS stale path and version prune on SQLite (JVM has no SQLite; the SQL ran only through the emulator happy path).
- Widget scroll inside chat scroll, a 4 wide card on a small phone, TalkBack, bubble (shows "Open the full chat to see your widget"), the floating overlay.
- Redmi (not touched).

## Known limits and skipped
- Lane D (on-device) not built; builds and patches are cloud only after Send.
- The Send card does not yet have a "Show the text" view of the full prompt; it shows the request words and says the layout is included.
- No per chat "send changes without asking" box (cut, plan review R3). No Put on home, no library (later slices).
- Cloud build runs in an app scope, not WorkManager: leaving the chat keeps it going while the app is alive; after a restart the card times out (3 min) and offers Try again.
- Widgets that fetch from a connection do nothing from the chat card (they run on home).
- The 2x2 counter template clips its Reset button inside the card (it scrolls); that is the template, not this slice.
