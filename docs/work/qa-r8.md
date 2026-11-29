# QA round 8: HEAD cd92e4a on emulator qa_pomo (-gpu host)

Tester made no code changes, commits or pushes. Debug APK built with JDK 17, small heap. 191 unit tests, 0 failures (from the test result XML). Fresh install (old package uninstalled first), set as home app, 1080x2400. Screenshots in F:\DevCache\shots (s1 to s16, not committed). The dashboard accessibility dump does not work here (uiautomator cannot get idle state because Pomo never stops moving), so all taps were by coordinates from screenshots.

## Checks

| # | Check | Result | Evidence |
|---|-------|--------|----------|
| 1 | Favourites-only home | PARTIAL | Fresh install showed one page of 16 apps (Calendar to Voice Search) and the dock (Phone, Messages, Camera, Chrome), seeded from the old layout. "+" add put YouTube on a second page (dots went to 2). Not checked: reorder by long-press, Undo restore, the "All apps are one swipe down" line and its switch-back button (the first capture showed the welcome line, the seed line was gone before I looked). Undo tap on "YouTube is on your home screen now" missed: see bug 1. |
| 2 | Swipe down | PASS | Swipe down opened Search apps, a Deck row and All apps only. Apps not on home (YouTube, YT Music) carry a green "+"; apps on home have none. "open <app>" was not typed, so not tested. |
| 3 | Chat only in Pomo's bubble | PASS | Ask Pomo opened "What do you need?" with the ask box inside the bubble (chips What's next, 5 min break, Quick note, Close). The search box has no Ask row or face. Typed question on a no-Nano device first showed "I'd need my cloud helper for this. Send just this question?" with Send and Keep it here, then "Let me think...", then a reply with the cloud chip. |
| 4 | Text lip-sync | NOT VERIFIED | The face file has no mouth property, so mouth shapes cannot show (the done note says the same). The reply typing pace was not measured from still frames. |
| 5 | Haunted app | PASS, with caveats | Long-press Clock gave "Haunt Clock?" with Haunt it, Cancel, Remove from home, Edit home. After a tap the real Clock icon was drawn displaced up and to the right over Contacts, its own slot empty, with the bubble "Boo. Sure about this one?" (s13, 0.4 s after tap). The icon was back in its slot afterwards and grid order was unchanged (s15). Three taps 250 ms apart opened the Clock app. Not verified: the full path length of 2 to 4 cells, the pause, the 1.6 s timing and absence of wiggle (still frames only). Taps spaced more than a second apart (adb call gaps) did not open the app, as expected from a tap window. |
| 6 | Pomo motion and polish | NOT VERIFIED | Cannot judge smoothness or jitter from stills. With the system animator scale at 0, no dart appeared at 0.4 s after a tap on the haunted icon (s16). The app's own animations-off switch was not tested. |
| 7 | Original face, no Rive splash | PASS | The red tomato face with eyes showed in every capture, with no splash or branded overlay. |
| 8 | No crash, copy | PASS | Crash log buffer empty, no AndroidRuntime errors. A search of .kt and .xml under app/src/main for em dashes and arrows found none outside comments. Brand names were not searched in code. The visible copy seen (welcome, consent, haunt, undo, usage offer) has none. The visible app labels are the device's own. |

## Bugs

Minor
1. The Undo button in "X is on your home screen now" disappears within about 2 s (the bubble was gone when my tap landed, and the tap fell through to the app under it, opening Google search). Steps: swipe down, scroll to YouTube, tap "+", tap Undo a couple of seconds later. Suggest a longer window or keep until the next touch. The Undo may well work if tapped faster.
2. Home opened on page 2 after the typed question and Send (page dots 2, YouTube on page 2). Cause unclear; probably the earlier Back key, not confirmed. Not reproduced.
3. After a few seconds the first welcome bubble text ("Hi, I'm Pomo. Type goal: and") was cut short in the first capture, probably mid-typing. Not a defect unless it stays.

No blockers, no majors found.

## Not tested
- Reorder by long-press drag and edit mode (adb cannot hold and drag reliably); Remove from home; Undo of the seed.
- The one-time "All apps are one swipe down" line and its switch-back button.
- "open <app>" for an app not on home.
- Real lip-sync motion, reply typing pace, Pomo float and settle, bubble open and close, press feedback, page and search transitions, and reduced-motion handling inside the app.
- Haunt path length, pause and timing, "no wiggle", and the app's own animations-off toggle.
- Brand names across all copy (only visible strings were read).
- Redmi device (MIUI blocks adb taps).
