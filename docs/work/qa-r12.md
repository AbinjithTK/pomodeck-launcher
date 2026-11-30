# QA r12: v1.5 on local main HEAD

Tester: independent worker (wrote none of this code). No app code changed, nothing committed, owner's Redmi not touched.

Build under test: `7da27f4` (Onboarding done note), debug APK built in a clean git worktree so the uncommitted `HomeScreen.kt` dock-tint edit in the main tree is NOT in this build. Worktrees removed afterwards.
Device: emulator `qa_pomo` AVD on port 5612 (`-gpu host -no-snapshot -wipe-data`, 1080x2400, no on-device Gemini model, cloud works). A separate AVD could not be created: F: had 3 GB free and the emulator wanted 7 GB for userdata, so the existing qa_pomo AVD was wiped and reused (it was not running).
Every adb call was a child process with a hard timeout. Screenshots: one capture each, resized to 540x1200 before reading. Evidence images are in `docs/work/qa-r12/`.

Unit tests (run once, `testDebugUnitTest`): **624 tests, 0 failures, 0 skipped**.

## Check table

| ID | Check | Result | Notes |
|---|---|---|---|
| R1 | Template too big notice (widget sheet) | PASS | 3 x 1 box: Tracker, Counter, Checklist greyed, Timer enabled. Line "Greyed ones need a bigger box. Go back and draw a larger one." Tapping greyed Counter did nothing, Build it greyed. Image `w3b_s.png`. The fifth chip (Notes) is cut off at the right edge and needs a sideways scroll. |
| R2 | Confirm card title | NOT TESTED | Needs a chat limit confirm card with the keyboard open. I saw the limit set from App detail instead (see U5). |
| R3 | Connection form "No key" | PASS | Four key places on two rows, "No key" visible, no sideways scroll. `cn2_s.png`. |
| R4 | Swipe up opens search | PASS with note | 200 px (76 dp) up opens search, 140 px (53 dp) does not, 160 px (61 dp) down did not open. Real threshold is 56 dp plus touch slop, so a flick of 56 to about 75 dp is ignored. See bug m3. |
| R5 | Backup result line | PASS | "Saved. The file holds your layout and look, no usage, chats or keys." under the buttons. Bad-file and Restore result lines not tested. |
| R6 | Privacy text | PASS | "Widgets and connections" block with the two lines present on the Privacy tab, plus the may-use-cloud paragraph. No usage data in the cloud list. |
| H1 | H4 flight and landing (screen record) | PASS with notes | Real icon runs, lands in a new cell, neighbours shift, no overlap in the settled frames. Mid-flight the Files icon crosses the Settings label (labels read "SettingsFiles" for one frame). `haunt7_sheet.png`. Landing squash and bank not judged (emulator records at low fps). |
| H2 | Haunted app moves to another grid slot on each tap | NOTE | Settings changed grid position on every flight (slot 4, 5, 2, 6, 2 over the session) and neighbours were pushed. It survives restart. This matches the H3/H4 spec ("fit between apps, push others right") but the product rule says apps never move on their own. Owner to confirm it is intended. |
| H3 | Three quick taps on a haunted app, animations on | PASS | Opened Settings (`topResumedActivity` = com.android.settings). |
| H4 | Three quick taps, animations off | PARTIAL | After the first open the app is "resting": three taps show "Settings is resting for 20 more min." with Open anyway / Leave it, same with animations on. Open anyway opened Settings. A clean not-resting run with animations off was not repeated. |
| L1 | Live Pomo lines on home, side panel, chat today card | PARTIAL | No on-device model on the emulator, so every line was the plain facts fallback and its chip said `facts` (e.g. "Haunting Settings changed your mind 3 of 3 times this week."). Chat answer "How much did I use my phone today" gave a usage card ("Screen time today 2 min") with More detail. Side panel not opened. The prewritten-template rule can only be judged with a model. |
| L2 | Cloud line carries no usage data, consent, real chip | PARTIAL | Onboarding ask: "Send just this question?" with Send and Keep it here. Send gave a line with chip `cloud`. Keep it here gave a local line. The outgoing prompt was not captured, so "no usage data" rests on the unit tests and the Privacy text. |
| U1 | Usage page, no Usage Access | PASS | "To count your time I need Usage access. It stays on this phone." with Turn on Usage access and Not now. |
| U2 | Usage page, empty | PASS | "Nothing to show yet. It fills in as you use your phone." |
| U3 | Today | PASS | 1 min, by-the-hour chart, 4 opens / 4 quick checks, top apps. `u5_s.png`. |
| U4 | 7 days | PASS | Bars, "Fills in after a week.", top apps. |
| U5 | App detail, set limit, Haunt it | PASS | Opened from Top apps. Limit 10 min a day set, then "Change limit". Haunt it turned into "Stop haunting". `ad_s.png`. Pause screen with the limit not triggered. |
| U6 | Patterns | PASS | Late night, repeat opens, long sessions. |
| U7 | Chat usage card, More detail | PASS | Opens the Usage page over the chat. |
| O1 | Fresh install, full walk | PASS | Nine steps, dots are the navigation (tapping dot 2 works), no auto-advance (step 1 sat for over 10 s), no Skip/Back links. Walked name, goals, look, home apps, Pomo answers, haunt demo, ask first, your home. |
| O2 | Primer with Not now before each OS dialog | PASS | Home role, Usage access, overlay, notifications each have a primer with a "Not now". No microphone primer (Live voice is off by default). No real OS dialog was opened. |
| O3 | Decline everything, app works | PASS | Home, ask, Deck, limits all work. Setup checklist reads "Setup 3 of 6". |
| O4 | Name reaction | PASS | Header follows typing ("Hi, I'm Ravi."), then "Nice to meet you, Ravi." |
| O5 | Goals change Pomo | PARTIAL | Reaction line "Got it. I will keep that in mind." (fallback). Face change not visible in stills. |
| O6 | Haunted app chase | PASS with bug | Ringed icon runs and the line "Told you." appears. End state leaves the icon under Files at the card edge. See bug m1. |
| O7 | Celebration | NOT TESTED | Screen "This is your home" seen, motion not captured. |
| O8 | Replay intro in Deck | PASS with note | Look tab, "Replay intro", opens at step 1. Use it as it is exits to home with nothing changed. System Back at step 1 does nothing (see m5). |
| O9 | Rotation | PASS with note | Step and dots kept. Landscape is cramped, text under the preview is only reachable by scrolling. See m4. |
| O10 | Animations off during onboarding | NOT TESTED | |
| O11 | Upgrade install v1.4 to v1.5 | PASS | v1.4 (`c2e7406`, versionCode 15) fresh install, haunted Settings set in its UI, then `adb install -r` of v1.5. No onboarding, home shown at once, schema 6 to 8, haunted row kept. |
| G1 | Idle frames | PASS | `dumpsys gfxinfo` reset then 8 s idle: 0 frames (an earlier read of 276 frames was taken while a Pomo bubble was open and Gradle was running). |
| G2 | Widgets draw, place, move | PASS | Drew a box, Timer template, Place it, drag moved it up 250 px, "Undo move Focus" shown. Widget lives on its own page. |
| G3 | Delete everything | PASS | Confirm dialog lists what goes. Afterwards events, haunted, memories, limits, widgets, threads, onboarding answers all 0. Look settings, layout and haunt base are kept. The app kept working. `de3_s.png`. |
| C1 | Copy scan of 398 visible strings | PASS with note | No em dash, en dash, arrow, "->" or "---". Brand check: only the word "Android" in copy (see m6). Third-party apps appear only as installed app labels. |

## Bugs

### Blocker
None found.

### Major
None found.

### Minor

**m1. Onboarding haunt demo ends with the ringed icon stuck under Files, clipped at the card bottom.**
Steps: fresh onboarding, step 7, tap the ringed Clock icon. After "Told you." the Clock sits half behind Files at the bottom edge of the demo card and its original cell stays empty (`chase_sheet.png`, frames 4 to 10). Expected: it returns to its cell with no overlap (done note says the return takes 1.4 s, I saw it still stuck after 3 s).
Cause guess: the return offset is not applied or is clamped to the card on the last row, `domain/Onboarding.kt:174` (chase physics) and the demo in `ui/OnboardingScreens.kt:303`.

**m2. First opens of Usage page showed "Nothing to show yet" although events existed.**
Steps: grant Usage access with appops, force-stop, open Deck, Usage insight, 4 apps used for 12 s each. Page said "Nothing to show yet" at 18:07 and 18:08, and the ingest cursor did not move. At 18:10 the same path worked. Not reproduced since.
Cause guess: `runCatching` in `ui/UsageViewModel.kt:34-36` turns any failure into `pages = null`, which draws the empty text at `ui/UsageScreen.kt:132`. A failed load looks like "no data".

**m3. Swipe to search ignores flicks between 56 dp and about 75 dp.**
Steps: swipe down 160 px (61 dp) on home, nothing opens. 200 px up opens. Cause: `detectVerticalDragGestures` subtracts touch slop (about 8 dp) before `pull` counts, `ui/HomeScreen.kt:213`. Use about 36 dp, or sum from the down position.

**m4. Onboarding step 1 in landscape: headline and subtitle are below the fold.**
Rotate on step 1: only greeting, preview and buttons show, "A home screen that helps you get things done" needs a scroll (`rot1_s.png`). Cause: content column is taller than the area above the pinned buttons, `ui/OnboardingScreens.kt` (step 1).

**m5. Replay: system Back at step 1 does nothing.** Back steps down to step 1, then is ignored (`ui/OnboardingScreen.kt:85`, `enabled = Onboarding.prev(...) != null`). The visible "Use it as it is" still exits, so no trap, but Back is dead.

**m6. Copy: the platform name "Android" appears in UI text** ("Choose in Android", "Open Android settings", Deck "Android asks you first", `domain/OnboardingCopy.kt:76`, `ui/Deck.kt:355`). Rule says no brand names. A plain "your phone's settings" would comply. Owner call.

**m7. Fallback fact line grammar: "opened 1 times today."** `domain/PageFacts.kt:41`. The Today list says "1 opens" too.

**m8. Haunted app changes grid slot on every flight** (see H2). Not a defect if intended, but it conflicts with "never move the user's apps on its own" in `.kiro/steering/product.md`.

**m9. Mid-flight label collision.** One frame shows the "Settings" and "Files" labels printed on top of each other during a neighbour nudge. Cosmetic.

## Not tested
- On-device model lines (no Nano on the emulator): quality, `on phone` chip, reject rules, name/goal/haunt/home lines, side panel line.
- What the cloud prompt contains (no network capture); the no-usage rule was read from the Privacy text and unit tests only.
- Real OS dialogs (home role, usage access, overlay, notifications, microphone) and return from settings.
- Chat confirm card title with keyboard open (R2), Restore and bad-file result lines.
- Onboarding with animations off, font scale 1.3, TalkBack, process death resume, celebration motion, face change per goal.
- Three quick taps on a haunted app with animations off when the app is not resting.
- Landing squash and bank, 360 dp width, two pages, haunted app in the dock, icon crowding at largest nudge.
- Usage pages at 200 percent text, animations off, or with a week of real data (only about 1 min of emulator data).
- Pause screen from a limit, check-ins, insight and layout lines.
- Phone behaviour of anything (Redmi not used by instruction).
- Release (non-debug) build.

## Risks
Emulator only. The qa_pomo AVD was wiped, so the earlier QA seed data on it is gone. A stale uncommitted edit (`HomeScreen.kt`, dock tint) in the main working tree was deliberately excluded from this build.
