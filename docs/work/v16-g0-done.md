# v1.6 G0 done: Pomo quick menu (core and home wiring)

Worktree `F:\Abin\bh-wt-qm`, branch `feat/v16-quickmenu`, based on origin/submission 6513eff (v1.7).

## What is in it

- `domain/QuickMenu.kt` (pure): items in fixed order Chat, Talk, Focus, Quiet, On top, Settings (floating version: Hide today in place of On top). Each item has a label, a state line in words ("25 min", "Ends 10:40", "Off", "Until 11:40", "On"), a kind (switch or go) and one TalkBack description. Talk is hidden when voice is not set up. Layouts: `list` (56 dp rows, 8 dp gaps, inside the insets, rows grow with font scale, scrolls on a short window) and `arc`. `hit` finds the item under a point. `hasOverlap` checks button plus label rects.
- The arc is a curved column of 56 dp round buttons beside Pomo, bowing out toward the screen centre, label and state on one line beside each button. A true 150 degree arc at radius 128 dp cannot hold six labels without overlap (plan review 8 P9); the overlap test proved it. The arc falls back to the list at font scale 1.3 or more, with TalkBack (touch exploration) on, or when it does not fit.
- `domain/Quiet.kt` (pure): `pomo.quiet_until`; two hours by day, until 07:00 the next morning when turned on at 21:00 or later (one constant, `MORNING_HOUR`); toggle; a Focus round sets Quiet to the later of the two ends, never shorter; state line; channels it silences (bubble lines, floating lines, check-ins, tidy and layout suggestions, unasked read aloud) and never (typed answers, Pause screen, limit gate, task alarms); `allowsLine` lets anything the person started through; `runDecision` defers a producer to the end of Quiet instead of spending its cap.
- `ui/QuickMenuUi.kt`: the Compose menu with a dim scrim. Closes on tap outside, tap Pomo, Back, a choice, or 8 s idle (not while TalkBack is on). Switches show a green ring and their state in words, then close after 700 ms. Reduced motion: no scale or fade.
- `ui/PomoBubble.kt`: long press on Pomo opens the menu (haptic, existing lift kept). Choose by releasing the finger over an item, or tap an item while it is open. While open, drag does not move Pomo. The Pomo bubble closes first. The anchor is where Pomo sits once slid out, so a tucked Pomo still gets an on-screen menu. TalkBack: a custom action "Open quick menu" on Pomo, `Role.Switch` plus on/off state on the two switches.
- `HomeViewModel.kt`: `quickMenu` state, `quickPick`, Quiet toggle, Focus round, and one Quiet gate in `say` (IDLE, NOTICE, REACTION lines are dropped while Quiet is on; REPLY and PROMPT pass).
- `MainActivity.kt`: passes a `QuickMenuHost`; Settings opens the existing Settings screen.
- `domain/Deck.kt`: `pomo.` added to `META_PREFIXES`, so Delete everything wipes Quiet and Focus keys (DeleteAllTest updated).
- Glossary: quick menu words added.

## Focus contract

Focus uses PomoDeck's own task timer, not the clock app.
- Start: `store.create("Focus round", [NewStep(WAIT, "Wait 25 min", WaitSpec.inMinutes(25))])`, then `runTasks()`. TaskRunner starts the wait and WorkManager wakes when it ends, so the round lives in the Working on list and survives the app closing.
- Stored: `pomo.focus_until` (end, epoch ms) and `pomo.focus_task` (task id).
- Quiet: set to `Quiet.withFocus(quiet, end)`, the later end.
- State line: "Ends HH:mm" while `focus_until` is in the future, else "25 min".
- End round: a tap while it runs marks the task CANCELLED and clears `focus_until`.
- Pomo says "25 minutes. I will stay quiet." or "Round ended." as a REPLY.
- Not done: a "round done" line when the wait ends comes from the task runner's normal DONE surface ("Focus round is done. Nice work."); that line is a REACTION-like surface and may be dropped if Quiet is still on later than the round.

## Long-press table (plan review 8 L1 to L9)

- L1 Settings: now the last item; the locked Settings quick button stays as the other way in.
- L2 pose and lift: `longHeld` and the 2 dp lift unchanged.
- L3 drag: ignored while the menu is open.
- L4 floating Pomo: unchanged (tap opens the panel, long press opens it with the keyboard). The floating menu (G3) is not built.
- L5 TalkBack: custom action on the home Pomo only; the floating View is not changed.
- L6 long press on apps, empty home, search results: unchanged. The menu is on the Pomo face only.
- L7 tucked Pomo: anchor uses the slid-out position.
- L8 bubble open: dismissed before the menu opens.
- L9 copy: Pomo's content description now says "hold for the quick menu".

## Checks

- Unit tests: 814 run, 0 failed (`:app:testDebugUnitTest`), new `QuickMenuTest` (items, list at font 1.0 to 2.0, insets, short window, tucked Pomo, arc on 3 screen sizes at 10 positions, hit, overlap) and `QuietTest`.
- Debug build: `:app:assembleDebug` passed (`android/app/build/outputs/apk/debug/app-debug.apk`, 00:11 IST).
- Not checked on screen: the conductor assigned no emulator to this chat (memory), so open, each item, release-to-choose and 1.3 text size are untested. The release chat checks them when it merges.

## Not done

- Voice in the full chat (step 3): no time. Talk in the menu starts the existing voice session from home (the same as the old Settings switch); with a voice already running, Talk stops it.
- Floating Pomo menu (G3), Quiet gate on overlay lines and check-in runs (G2), the first-use tip, a Quiet mark on Pomo's face, Settings status line "quiet until".
- Glyphs: the round buttons show the first letter of the label, not drawn glyphs.
- Risk: release-to-choose reads the pointer with an Initial-pass observer on Pomo's box; on some phones the long-press detector may consume the up event first. Tapping an item always works.
