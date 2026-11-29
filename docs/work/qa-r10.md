# QA r10: PomoDeck Launcher v1.4 (local HEAD 23c5e14)

Tester: independent worker, wrote none of this code. No code changed, nothing committed.
Date: 2026-11-30 02:25 to 02:50 IST.

## Setup
- Build: `assembleDebug testDebugUnitTest`, JDK 17 in F:\DevCache, Xmx896m, one worker, TEMP and TMP on F:. Build successful.
- Unit tests: **270 run, 0 failures, 0 errors** (matches the S1b done note).
- Emulator: copy of AVD qa_pomo started read-only on port 5588 (`-gpu host`), Android 36, 1080x2400. Ports 5580 to 5586 untouched. Emulator killed at the end.
- Debug APK installed with `install -r`. `versionName` is still **1.3** (see finding m4).
- Every adb call ran as a child process with a hard timeout. One bounded wait per screenshot. Images are 540 px wide in `docs/work/qa-r10/`.
- The emulator has no Gemini Nano, no contacts and no Google account. Animator scale was 0 at start (AVD default); I set it to 1 for one test and back to 0.

## Summary table

| # | Check | Result |
|---|---|---|
| 1a | Floating Pomo over another app opens the panel | PASS |
| 1b | Warm line | PASS ("I'm here if you need me." / "Ready when you are.") |
| 1c | Focus card and calm card | PASS |
| 1d | Start 25 min asks to confirm, then starts | PASS (Clock app resumed after Start) |
| 1e | Ask line answers | PASS (goal set locally; question gets the cloud offer) |
| 1f | Quick asks land in one thread for the day | PASS (one "Quick asks" thread held goal, question, limit) |
| 1g | Open full chat | PASS (chat list opens, panel gone) |
| 1h | Panel closes on leave and opens fresh | PASS |
| 1i | Back closes it | PASS (first Back closes keyboard, second closes panel) |
| 1j | Tap outside (scrim) and Close close it | PASS |
| 1k | **Swipe toward the edge closes it** | **FAIL** (M1) |
| 1l | Reduced motion (animator 0) gives no slide | NOT TESTED on screen; code only (see note) |
| 1m | Fallback quick ask when the panel cannot start | NOT TESTED (shell cannot disable the activity); code at PomoOverlayService.kt:372 |
| 2 | Home tap on Pomo opens the full chat | PASS (chat list opened) |
| 3a | Airplane mode gives the warm offline line | PASS in the full chat; **FAIL in the panel** (M2) |
| 3b | "Send just this question?" appears, Keep it here keeps it local | PASS (nothing sent; copy duplicated, m2) |
| 3c | Cloud answer shows the cloud chip from inferenceSource | PASS ("cloud" chip under the cloud reply) |
| 3d | Downloading and Busy lines | NOT TESTED (no Nano; unit tests only) |
| 4a | Stop haunting clears only that app | PASS (Calendar normal, Drive still a ghost) |
| 4b | Delete everything clears chats and limits | PASS (chat list empty, Deck says "No limits") |
| 4c | Delete everything clears peek settings | NOT PROVEN on screen (m3); unit test exists |
| 5a | Favourites home | PASS (seeded grid, dock, Undo bar on edit) |
| 5b | Swipe-down search with "+" | PASS |
| 5c | Ghost haunt, 3 quick taps open | PASS (third tap opened the app) |
| 5d | Limits pause with Open anyway | PASS ("3 min today, your limit is 1 min", Open anyway opened Contacts) |
| 5e | Deck opens | PASS |
| 6 | Copy scan of new strings | PASS (one old brand-name string, m5) |

Counts: PASS 22, FAIL 2 (one partial), NOT TESTED 4.

## Findings

### M1 (major): swipe toward the edge does not close the panel
Spec: `.kiro/specs/peek-panel/requirements.md:10` and `docs/design/v14-spec.md:106` say the panel closes on a swipe toward its edge (drag over 25 percent of its width or a fling).
Steps: open the panel over any app, `adb shell input swipe 400 1500 1070 1500 150` (inside the panel), then the same at y 790 (header) and at y 1000. The PeekActivity stayed resumed every time.
Cause seen in code: `ui/PeekPanel.kt` has only `clickable` handlers (lines 111, 132, 141, 159) and no drag or fling handling. `overlay/PeekActivity.kt:82` only wires Close and open chat.
Back, scrim tap and Close work, so the user is not stuck.

### M2 (major): the panel stays on "Sending just that question." when the send fails offline
Steps: airplane mode on, open the panel, ask "why is the grass green", tap Send. The panel still showed "Sending just that question." after about 25 s (screenshots t5, t6, t7). The full chat thread for the same ask held the right answer: "I can't reach my helper right now. Try again in a bit." (t8).
So the warm offline line exists but the panel does not show the final reply. Same family: the first successful Send for "what is the time" closed the panel and opened a web search (Google results page) because the cloud returned a "Searching." action. The user left the app they were in. This action path is old (Actions.kt:202), but it is now reachable from a panel that sits over another app.
Severity note: M2 first half is major (user sees a spinner-like line forever). The web-search jump is minor.

### m1 (minor): "Okay, I left it as it was." and "Sending just that question." show twice in the panel
Both the outer reply and the inner card repeat the same line (screenshots t4, t5). Looks like the line plus a chat bubble both render.

### m2 (minor): Keep it here leaves no answer
After Keep it here the panel shows only "Okay, I left it as it was." The user's question gets no on-phone answer. That matches "Keep it local", but the line could say so.

### m3 (minor): Delete everything clearing peek settings could not be seen
I tapped Not now on the focus card, then ran Delete everything. The goal was also deleted, so the focus card could not return, and the calm card was never dismissed. The reopened panel therefore proves nothing about `peek.dismissed.*`. The S1a unit test covers `clearMeta("peek.")`. Also the Delete everything dialog text lists "memories, usage history, insights, dodges, haunted apps, helpers, tasks, chats and app limits" and does not mention peek settings.

### m4 (minor): versionName is 1.3
`android/app/build.gradle.kts:26` says `versionName = "1.3"` on v1.4 code. Bump it in the release item.

### m5 (minor): old string names a platform
`overlay/OverlayMath.kt:97` ASK_PERMISSION starts with "Android needs you to allow this once." Introduced in 2ea4364 (not v1.4). Rule says no brand names; "Android" is the platform, so low risk.

### m6 (minor): focus line mismatch and keyboard clip
- After Not now on the focus card the header still says "Ready when you are." while only the calm card is left (x4).
- With the keyboard open and three cards the "Open full chat" link is clipped at the panel bottom (p2). It is reachable after closing the keyboard.
- After Start (timer started in Clock) a reopened panel still shows "Want to start with 25 quiet minutes?" for the same goal (p4 and s1). No state change is kept.

### m7 (minor, expected from the notes): Stop haunting on a package with two launcher entries
Not retested; S1a note says haunt is keyed by package, so Google and Voice Search clear together. On this emulator Calendar and Drive have one entry each and cleared independently.

## Notes on NOT TESTED items
- Reduced motion (1l): with animator scale 1 I took two screenshots 80 ms apart. The first showed no panel, the second a full panel, so the slide was not caught. With scale 0 the panel is present at the first look. Code: `reducedMotion()` reads ANIMATOR_DURATION_SCALE, and `PeekMotion.durations(false)` returns all zeros (`ui/PeekPanel.kt:75`). Needs a screen recording to prove.
- Fallback (1m): `pm disable` on PeekActivity is refused for shell (SecurityException). The 700 ms check is at `overlay/PomoOverlayService.kt:372`.
- Redmi: not connected, nothing installed there. Android 14 and 15 images not tried.
- Downloading and Busy lines: no Nano on this emulator.

## Other things seen (no action)
- A floating-Pomo-like face shows at the right edge on the launcher home. `dumpsys window` listed the overlay window with visibility 0x8 (gone) on home, so I take this as the home screen's own Pomo, not the overlay.
- Home "Pomo picks" and haunt line copy ("The ghost moves after the first tap, so aim again.") matches the S1a m6 fix.
- Haunting moved the haunted app to a ghost cell and Stop haunting put Calendar back in its first slot.
- After "limit Contacts to 1 min", Delete everything removed the limit and the Deck showed the empty-limits copy.

## Copy scan (check 6)
Scanned strings in PeekCards.kt, PeekPanel.kt, PeekActivity.kt, OnDevice.kt, AiConfig.kt, Warm.kt, Haunted.kt, Deck.kt, PomoOverlayService.kt, plus the diff since 8be1fa8 for added string literals. No em dash, en dash, arrow or brand name in any new string. Screens I read: panel lines and cards, consent card, offline line, haunt lines, Deck privacy page, limit pause. All plain.

## Evidence
Screenshots are in `docs/work/qa-r10/` (p1 to p10 panel, q1/q2 chat, t1 to t8 on-device states, u1 to u6 haunt, l1 to l6 limit, x1 to x5 and y1 to y3 delete everything, z1 to z3 after delete, sr1 search).
