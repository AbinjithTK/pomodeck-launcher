# Plan review 8: v1.6 UI overhaul (glance audit, Pomo quick menu, voice in chat, Settings at a glance)

Reviewer: worker for item it_ac11f8b2. Review only. No app code changed, no commit of app code, nothing run on a device or emulator.

Read in full: `docs/design/v16-ui-overhaul.md` (302 lines), `docs/work/plan-review-7.md`. Read for the checks: `docs/design/v16-glossary.md` (head), `docs/work/v16-s3-done.md` (test line).
Code checked on the working tree (HEAD 25eeafa, C1a committed; S1 Settings still uncommitted): `ui/PomoBubble.kt` (gesture block 340-370, pose cause 170, lift 198), `ui/HomeScreen.kt` (294, 305, 315-316, 207), `overlay/PomoOverlayService.kt` (98, 159, 190-191, 365-372), `MainActivity.kt` (43, 61-62, 112, 132-148, 168), `HomeViewModel.kt` (say 199-218, quickOpenFull 572, live functions 1199-1238, setOverlay 1279), `voice/VoiceSession.kt`, `domain/Voice.kt`, `domain/Deck.kt` (DeleteAll 104-110), `domain/SettingsMap.kt`, `ui/settings/SettingsPages.kt` (rows, 173), `ui/settings/SettingsScreen.kt` (92, 145), `data/LayoutStore.kt` (Essential), `chat/ChatScreen.kt` (96-148), `chat/Tools.kt` (237-256), `chat/PeekCards.kt` (83, 106), `domain/Onboarding.kt` (7, 71), `ui/OnboardingViewModel.kt` (149, 345).
Git: HEAD 25eeafa (C1a). Modified and uncommitted: `MainActivity.kt`, `domain/Deck.kt`, `domain/Voice.kt`, `TypeScaleTest.kt`, new `domain/SettingsMap.kt`, `ui/settings/*`, `SettingsMapTest.kt` (all S1). `ui/Deck.kt` was staged for deletion earlier and is not in the current status, so S1 may have changed course; re-read before relying on it.
Not checked: any rendered screen, MIUI behaviour, the Android member name for input transcription (the SDK docs list an input transcript option on the JS page; I did not confirm the Android name), `StartTask` internals, whether the glyph set has the needed shapes. Privacy lines are fixes to confirm, not legal advice.

What checked out: the spec has no em dashes or arrows (counted by code point). These claims are correct on HEAD: `PomoBubble.kt:345`, `HomeScreen.kt:316` and `:207`, `PomoOverlayService.kt:98,190,191`, `MainActivity.kt:43,168`, `HomeViewModel.kt:572,1211-1233,1279`, `VoiceSession.kt:50,57` (output transcript only), `PeekCards.kt:83,106`, `Tools.kt:237`, and "Settings and Search quick buttons are locked and always shown" (`LayoutStore.kt:11-24`: `Essential.locked` is true for search and deck), which is the way back after long press stops opening Settings. 673 tests is from the S3 done note, as the spec says.

Tags: P wrong premise, C collision, R rule break, M missing case, V voice, S Settings.

---

## 1. Wrong premises and stale line claims

P1. Section 4.2.3 says to add a glyph to each of the six Settings rows. `SectionGlyph(s)` already exists at `ui/settings/SettingsScreen.kt:145` (and `SettingsParts.kt:172`). Fix: drop the point; S1 only checks glyph size and that the glyph is not the only label.

P2. Section 3.5 says the `live` row is at `SettingsPages.kt:139`. It is at `:173`, inside `PomoMorePage`, and `SettingsMap.kt:46` marks it `more = true`. Text "Back or Close at `SettingsScreen.kt:75-81`" is now `:92`. Fix: cite by symbol, not line, for files S1 still edits.

P3. Section 4.2.1 says the Pomo page has six rows and needs to move two. Today the page rows are name, side (with Pomo on top as a child page), speak, checkins, helpers (5, at the cap), and More holds `live` and `memory`. Removing `live` leaves More with one row (the spec sees this). The spec's fix is right but the exact change is smaller: set `more = true` on `helpers` (`SettingsMap.kt:48`), delete the `live` entry and its `OLD_IDS` name, and update `SettingsMapTest`. Result: four rows plus More (Daily nudges, What Pomo remembers).

P4. Section 2.1 item 3 says Focus "starts a 25 minute round with the existing timer tool". That tool (`Tools.kt:237`, `Timer`) has `needsConfirm = true` and only opens the phone's clock app ("Opening your clock app"). Consequences the spec misses:
- The clock app owns the timer. Pomo gets no end signal, so "Ends 10:40", "End round" and "Quiet until the round ends" are Pomo's own guess. If the phone has no clock app the tool returns a note and nothing runs, but Quiet would already be on.
- Every Focus tap leaves the launcher for another app.
- A task with real state already exists: `Tools.kt:256` lists `StartTask`, and `SettingsPages.kt:396` reads `TaskState.ACTIVE` and `PAUSED`. I did not read it.
Fix: before G0 fixes the Focus contract, read `StartTask` and `TaskNotifier`. If a task can serve as the round, use it (real start, end and End round). If not, store `focus_until` yourself, set it only after the timer call reports success, and run it through the same confirm path as chat (a tap on the menu item counts as the confirm, say so in the done note).

P5. Section 2.2 gates Quiet in "the speech queue and the producers" (`domain/Speech.kt`, `agents/*`, `data/CheckIns.kt`, "one gate each"). Every unasked bubble line already passes through `HomeViewModel.say` (`:199`, `:211`) with a `Say.Kind` (IDLE, NOTICE, REACTION, REPLY, PROMPT; `Speech.kt:13`). One gate there (drop IDLE, NOTICE, REACTION when quiet) replaces four. Two cases the spec does not cover:
- PROMPT is used for confirmations that follow a typed ask (ConfirmPlan, ApplyInsight). A blanket "drop non-REPLY" would eat them. Gate by kind plus "was this started by the person" (a flag on `Say`), and test it.
- Lines that do not pass `say`: the floating Pomo (`PomoOverlayService` shows its own lines and notifications), task and limit notifications (`TaskNotifier`, the once-a-day limit reminder). Say which of these Quiet silences. Recommendation: Quiet silences bubble lines, floating lines and check-in notifications, and never the Pause screen, limit gate or a task alarm the person set.

P6. Section 2.2 stores `pomo.quiet_until` and section 3.2 stores `voice.live_seen`, and says X0 owns the prefix list. X0 is done (commit ce15ca6) and the list is now `META_PREFIXES = launch. peek. live. ob. w. chat. tidy. haunt.` (`domain/Deck.kt:106`). Neither `pomo.` nor `voice.` is in it, and `domain/Deck.kt` is S1's file today. So both keys would survive Delete everything. Also "live" is already taken twice (live lines: `live.` prefix, `LiveEngine`, `LiveAi`; and live voice), which will confuse the next worker. Fix: name the keys `pomo.quiet_until` and `pomo.voice_seen`, hand S1 one line to add `pomo.` to `META_PREFIXES`, and plant both keys in `DeleteAllTest`. Say "voice in chat" in code and copy, not "live voice".

P7. Section 2.2 ends Quiet at "the next 06:30". Plan review 7 (P8) already found three different end hours (5, 6, 7) in the tidy and agent code and asked for one constant. 06:30 is a fourth. A person who turns Quiet on at 06:20 gets ten minutes. Fix: one constant in `Quiet`, shared with tidy quiet hours; and make the default a length the person can predict. Recommendation: two hours, state line "Until 11:40", and "until tomorrow morning" only when turned on after 21:00. A Focus round never shortens a longer Quiet (the spec says the round sets Quiet to its end "if that is sooner", which shortens it); use the later of the two.

P8. Section 2.2 says Quiet "stops check-ins". Check-ins run in `PomoApp.kt:34` and the usage rows count a daily cap. If Quiet drops the line, the run and its cap are spent and the person never sees it (check-ins skip stale lines, `Helpers.kt:97`). Fix: Quiet defers the line to after Quiet ends (or skips the run before it spends the cap), and the tidy and layout suggestions do the same. Also note the word clash: Settings has "Gentle check-ins" and `VoiceCopy.CHECKINS_TITLE = "Quiet check-ins"`, and the quick menu now has "Quiet". Two different things share a word. Either rename the menu item ("Hush", "Pause Pomo") or rename the check-ins title. Put the choice in the glossary.

P9. Section 2.4(4) claims 20 dp between labels on the arc. At radius 128 dp and 150 degrees the arc is about 335 dp long, so neighbours are about 67 dp apart, not 62. State lines such as "Until 06:30" and "Ends 10:40" at 13 sp are about 70 dp wide, wider than the spacing, so neighbouring state lines overlap on a near-vertical arc. The spec's own geometry test only checks inside-the-screen and touch rects, not label collisions. Fix: add label-rect overlap to `QuickMenuLayoutTest`; show the state line only for the item under the finger, or put the state inside the ring (on or off dot) and a word only in the list layout; or make the list the default (see section 2 point Q3).

P10. Section 3.4 says voice turns "appear as normal Pomo bubbles ... using the output transcript the session already receives". `transcriptHandler` (`VoiceSession.kt:57`) receives small pieces (the SDK docs say transcripts arrive broken across messages). Today they feed `driver.say` for lip-sync only. Turning each piece into a bubble gives dozens of one-word bubbles. Fix: collect pieces per turn and write one message when the turn ends (turn-complete or a short silence); test with a fake stream. The same applies to the input transcript if it exists.

---

## 2. Long press on Pomo: what the quick menu would break and how to keep it

Current behaviour of a long press on Pomo, from the code:

| # | Today | Where | With the menu |
|---|---|---|---|
| L1 | Home: opens Settings | `PomoBubble.kt:345`, `HomeScreen.kt:316` | Moved to menu item 6. Way back exists: the Settings quick button is locked and always shown (`LayoutStore.kt:11`). Keep, and keep a first-use tip. |
| L2 | Pose and lift: `longHeld` feeds `PomoPoseRules.cause(...)` (`:170`) and a 2 dp lift (`:198`) | `PomoBubble.kt:164-198` | Keep `longHeld = true` exactly as now; the menu opening is an extra, not a replacement. The spec's "Pomo lifts 2 dp" is the existing lift, not new work (G1 should reuse it, not add a second). |
| L3 | Press and drag to move Pomo: second `pointerInput` on the same Box (`:350-365`) | same | After the long press fires, the drag detector still sees moves and would move Pomo under the open menu. Gate the drag with `!menuOpen`. Test: long press then small move does not change `x`. |
| L4 | Floating Pomo: tap opens the side panel, long press opens the panel with the keyboard focused (`PomoOverlayService.kt:190-191`, `EXTRA_FOCUS_ASK`). The service's own description says "hold to ask" (`:159`). If the panel fails to open after 700 ms the old one-line ask box shows (`:371-372`). | overlay | Spec 2.7 says tap still opens the panel but never says what happens to "hold to ask". It is lost. Fix: the floating menu's Chat item opens the panel with `EXTRA_FOCUS_ASK = true` (one tap, keyboard up), the 700 ms fallback to `showAsk()` stays, and `:159` becomes "Tap to open the panel, hold for the menu, drag to move". Keep this ask path in the menu test list. |
| L5 | Accessibility: the Pomo node exposes only `onClick` (`PomoBubble.kt:355`) | `PomoBubble.kt` | Spec 2.6 adds custom actions; good. It must also add them on the floating View (`contentDescription` and `AccessibilityAction`s). |
| L6 | Long press on an app, on empty home (edit mode), on a search result | `HomeScreen.kt:146,207,278,284,378` | Unchanged. The menu is on Pomo only. Say so in the done note so no one adds a menu to the face's parent Box. |
| L7 | Pomo tucked half off the screen (drag allows `-tuck..maxX+tuck`) | `PomoBubble.kt:362` | The spec handles the floating tuck (`pullOut`) but not home. Anchor the menu to the clamped visible centre, and test Pomo at the tucked position on both edges. |
| L8 | Pomo bubble open (`showing`) when the long press fires | `PomoBubble.kt:346-347` | Close the bubble first, then show the menu. Not in the spec. |
| L9 | Docs and copy that name the gesture | `docs/submission/buildhybridai.md`, `PomoOverlayService.kt:159` | Check the submission text for any claim about holding Pomo before the next submission edit. I found none that says "opens Settings", but grep again at G1. |

"Lift to choose" (spec 2.4.5) is harder than it reads. The long press is detected by `detectTapGestures` on Pomo's Box; the menu buttons are other composables, so the same finger keeps sending events to Pomo's Box, not to a button. Choosing by lift needs a custom pointer loop that hit-tests button rects, and on the floating View the same through `DragTouch`. Fix: G1 and G3 ship tap-to-choose only (the spec's own fallback: a lift on Pomo keeps the menu open). Drag-to-choose becomes a later polish, one switch in the layout function.

Q1. The menu repeats routes that already exist: Chat (Ask button, face tap), Settings (locked quick button). That is fine as a shortcut, but then Talk and Chat are the same destination with different intent. Fix: show Talk only when the voice is configured (`HybridAi.configured`, else `VoiceCopy.LIVE_NOT_SET_UP` dead end) and microphone permission is not permanently denied; otherwise hide the item and say nothing.

Q2. "On top" flips the same switch as Settings (`setOverlay`, `HomeViewModel.kt:1279`), which can open a system permission page. The spec shows the green ring, holds 700 ms, then closes. If permission is denied the ring would lie. Fix: the ring changes only after the result; denied leaves it grey and Pomo says one line. Test: grant, deny, and "already granted".

Q3. Six items with state lines on a 56 dp arc is the weakest part of the design (P9). The spec already allows a list layout. Recommend the list as the only layout in 1.6 and the arc as a v1.7 option: one layout function, no rotation rule, no label-overlap test, no tucked-edge geometry, TalkBack and font scale 1.3 handled by default. The owner decides; the plan should say which is the default.

Q4. The floating menu replaces "On top" with "Hide today" (`ACTION_HIDE_TODAY`, `:98`, which calls `stopNow()`). That makes the two menus differ and the item count test says "six on both", so it passes but means different things. Fix: say in the glossary that the floating menu's item is "Hide today", and order `stopNow()` after the menu window is removed.

Q5. G3 says it can start now, but Talk needs `EXTRA_START_VOICE` on `ChatRoute`, parsed in `MainActivity.takeChatRoute` (`MainActivity.kt:187-196`). `MainActivity.kt` is S1's file today. G3 can build everything except Talk and Settings; those wait for the MainActivity slice (spec says this, keep it).

Q6. When Talk opens the chat from outside, it must not start the microphone before the first-use card. `EXTRA_START_VOICE` should mean "open chat and arm", and the card shows first if `pomo.voice_seen` is missing. Also `MainActivity.onPause` calls `vm.stopLive()` (`:168`); the microphone permission dialog pauses the activity, so arm after the permission result, not before.

---

## 3. Voice moves into the full chat: what removal elsewhere loses

V1. Lip-sync and listening look. `VoiceSession` drives the Pomo face (`driver.say`, `FaceSignal.listening` and `.talking`). The face lives in the home layer, which is behind the full-screen chat. While talking in chat, the face the person built the visemes for is not on screen. The spec keeps `FaceSignal` but gives the voice bar only three dots. Fix: put a small `PomoFace` (about 40 dp, `live = true`) at the left of the voice bar instead of the three dots. It reuses the existing face, costs one composable, and keeps the motion work from v1.2 visible. If not, say the loss in the done note.

V2. Error and status line. Settings showed `liveNote` (needs microphone, cannot start, not set up). In chat there is no bubble. Fix: errors become one Pomo message in the thread and the mic returns to idle. Test each of `LIVE_NEEDS_MIC`, `LIVE_CANT`, `LIVE_NOT_SET_UP`.

V3. Thread cloud switch. Each thread has `chat.cloud.<id>` (`ChatScreen.kt:125-130`), off by default, and typed asks follow it. Voice is cloud only. The spec makes the switch one line but never says what the mic does when the switch is off. Fix: the consent card is the consent for voice only; it does not turn the thread switch on, and the card says "typed messages stay on this phone unless you turn the switch on". The cloud chip on a spoken turn is always cloud.

V4. Microphone leaving points. The spec lists onPause, Back, close, phone call, screen off. Add: chat `backToList()` and `deleteThread` while voice is on (`ChatScreen.kt:96,115`), a new thread, and a Live session closed by the server (the spec's 10 minute limit is the app's own; the service can also close earlier). Each ends with `stopLive()` and one muted line.

V5. Mic/Send swap. One trailing button that changes role needs distinct `contentDescription`s ("Talk" and "Send"), a live-region announcement on swap, and the existing test tags (`chat_send` is used by tests and emulator scripts; keep it on Send, add `chat_mic`). The IME Send action on an empty field must do nothing.

V6. Plumbing. `hasMic`, `onRequestMic`, `micAnswered`, `startLive`, `stopLive` live in `HomeViewModel` (`:1199-1238`) and `MainActivity` (`:43,61-62`), and `ChatViewModel` is a separate class. The spec says "a small interface". Name it: `VoiceHost { start(), stop(), active: StateFlow<Boolean>, note: StateFlow<String?> }`, implemented by `HomeViewModel`, passed to `ChatViewModel` in `MainActivity`. Otherwise the chat will own a second `VoiceSession`.

V7. Onboarding mic primer removal. `Primer.MIC` is in `domain/Onboarding.kt:7,71`, `OnboardingViewModel.kt:149,154,345`, `OnboardingScreens.kt:421`, and tests `OnboardingTest.kt:74-77`, `FaceTest.kt:82-85`. `RECORD_AUDIO` is used only by voice (grep: `VoiceSession.kt`, `MainActivity.kt`), so removing the primer loses nothing else. But the spec's G6 file list omits `domain/Onboarding.kt` and the two tests. Add them. Keep `hasMic` for chat.

V8. What the person loses: they can no longer start voice from Settings or from home without opening chat. That is the ask; the quick menu Talk and the Ask button cover it. They also lose the onboarding prompt that used to tell people with the goals "tasks" or "find" that voice exists. The first-use tip ("Hold Pomo for a quick menu") must also mention Talk once, or voice becomes undiscoverable.

V9. Privacy copy. `LivePrompt.TEXT` is the only system text (`VoiceSession.kt:52`); no usage, notes or goals are sent, which matches the product rule. Keep the card's three lines, but "Words from a voice chat are kept in this chat on this phone" must be confirmed against the thread store in the same slice (learned rule: check copy claims against code). Also add the line to `PrivacyCopy`, which is S1's file.

V10. Tech rule "single turn only, short output" is for the on-device model and does not apply to a cloud live session; the spec says this. Keep that sentence in the done note so a reviewer does not flag it.

---

## 4. Collisions with C1a and S1 and the plan-review-7 order

C1. C1a has landed (HEAD 25eeafa). Section 6 says chat, widget and `WidgetCard.kt` files are owned by a running chat. That is out of date: `chat/*` is free now. Only S1 is still running. Update the ownership table before dispatch.

C2. S1's uncommitted files overlap the spec's G5 and G6: `MainActivity.kt`, `domain/Deck.kt`, `domain/Voice.kt`, `domain/SettingsMap.kt`, `ui/settings/*`. G5 and G6 both wait on S1; run them as one slice, one worker, one commit, because they edit the same four files in sequence anyway.

C3. G1 needs callbacks (Chat, Talk, Focus, Quiet, On top, Settings) in `HomeScreen`, which is called from `MainActivity.kt:105-148` (S1 and G6 file). "Pass existing callbacks as parameters" still needs the call site. `HomeScreen` already has about 25 parameters. Fix: G1 adds one `QuickMenuActions` data class with defaults and one parameter; `HomeViewModel` builds it; the MainActivity change is three lines done in the merged G5/G6 slice. Until then G1 compiles and unit tests run, but the menu cannot be driven on the emulator, so G1's acceptance is "compiles, layout and state tests pass".

C4. `HomeViewModel.kt` is edited by G2 (Quiet gate and state), G5/G6 (`liveNote`, `DeckState.live` removal), G7 (voice interface), and tidy T2 (apply, Undo, journal). The spec's owner table does not list it. Serialise: G2, then G5/G6, then G7, then T2. Each commit must leave the tree green.

C5. `domain/Deck.kt`: S1 (PrivacyCopy, rows), G5 (voice line, `pomo.` prefix), T2 (tidy copy). One owner at a time, S1 first; the prefix line goes into S1 now (P6).

C6. `ui/PomoBubble.kt`: S3 done; G1 (long press) then G4 (chips, Close). `ui/AllApps.kt`, `ui/PeekPanel.kt`: G4 only. These are free now.

C7. G4 includes `ui/OnboardingScreens.kt` (ObChecklist chip) and plan-review-7 step 12 has S6 (onboarding type and copy) on the same files. Merge them: one onboarding slice that does the checklist chip, the MIC primer removal (V7) and the S6 type and copy pass.

C8. G8 is S4 from plan-review-7 step 11, which said "needs S1" because the limits list opens from Settings. The spec says it can start now. That is true only if the signatures that `SettingsPages.kt` calls (`UsageScreen`, `Insight` with `onOpenInsight`) do not change. Allow G8 to start now with that rule written in its task.

C9. Spec row "Pomo bubble: Close is the system Back and a tap outside" and "Search: Close becomes system Back plus the swipe that opened it" and "Chat list: Close is Back". Product rule: never hide without a visible way back. Back and outside taps exist but are invisible to many people. Fix: keep a visible close glyph (48 dp) on the bubble, All apps and the side panel header; remove only the text "Close" link where a glyph replaces it. Pause already keeps Open anyway.

C10. Chips under the bubble: spec sets 2 chips ("What's next?" and "5 min break"), S3 just capped at 3 and `v16-simple-ui.md` says 3. State which wins, and note "Quick note moves behind a typed hint after first use" is new behaviour with no storage key. Cut it: keep the three, drop "Quick note" only if S3's cap needs room.

C11. Spec 5.3 says "L (16) retired from new work" and uses "XL 28". Live code has raw radii (`RoundedCornerShape(14.dp)`, `24.dp` at `ChatScreen.kt:112,118`). The `TypeScaleTest` guard covers `.sp` only. Add a dp-radius guard to the same test for new files, or the rule is unenforced.

C12. Section 5.6 empty state example "limit Maps to 30 min" is a third-party product name in UI copy (product rule, same finding as plan-review-7 R5). Use "limit Notes to 30 min" or `<an app name from the list>` in code and a generic word in the spec. Run it through `CopyLintTest`.

C13. Glyphs: `ui/Glyphs.kt` is edited by G1 (six menu glyphs) and `SectionGlyph` lives in `SettingsParts.kt` (S1). New file `ui/QuickMenuGlyphs.kt` avoids the clash.

C14. The overlay is its own window; the second full-screen window (spec 2.8) sits over other apps. Android 12 and later pass touches through only when the window is below 0.8 alpha; the 40 percent dim is fine, but state this in the G3 done note and test on API 31 and above.

---

## 5. Missing cases

M1. First-run tip "Hold Pomo for a quick menu": where is "shown once" stored? Use `pomo.menu_tip` and cover it in `DeleteAllTest`.
M2. Config change and process death while the menu is open: state is local; on rotation close the menu. Say so.
M3. Edit mode: long press on Pomo while editing home. Open the menu, or ignore. Pick one (recommend ignore; Done is the only action).
M4. Pause screen and Insight are full-screen routes: no Pomo face, no menu. Say so, so the test list does not expect it.
M5. Quiet and read-aloud: spec says read aloud reads typed answers only. `speakOn` is checked in `say` for `Kind.REPLY` (`HomeViewModel.kt:208`), so this holds if the Quiet gate drops the other kinds before `speak`.
M6. Quiet shown where: bubble status row in Settings, plus the menu. Also show a one-line chip on the Pomo face while Quiet is on (small "z" glyph) or the person cannot see why Pomo went silent when the menu is closed. The spec's "not hidden" claim rests on opening Settings.
M7. Chat list: "Delete" moved behind a long press; a long press is a hidden gesture. Keep a visible overflow glyph on each row (48 dp) that opens Delete. `ChatScreen.kt:96` today is a visible text link, so this is a step back for discovery.
M8. Voice turns are saved in the thread, so `deleteThread` and "Delete all chats" remove them (spec says so); Delete everything also (`chat.` prefix). No change needed beyond the test.
M9. A person who already has voice on in Settings when the app updates: `live` meta value (if stored) is ignored. Check `setLive` does not persist a boolean that later turns the mic on at start. I read `startLive` only through `setLive`; confirm no auto start in `HomeViewModel` init.

---

## 6. Settings points S1 must still change after it lands

(Complete S1 first; none of these should be in S1's own acceptance.)

1. Remove the `live` row: `SettingsPages.kt:173`, `SettingsMap.kt:46` and `OLD_IDS`, `SettingsMapTest`. Keep a comment "moved to chat".
2. Set `more = true` on `helpers`. Pomo page: name, side, speak, checkins, More (Daily nudges, What Pomo remembers).
3. Add `pomo.` to `META_PREFIXES` (`domain/Deck.kt:106`) and a `DeleteAllTest` case for `pomo.quiet_until`, `pomo.voice_seen`, `pomo.menu_tip`.
4. Pomo section status (`SettingsScreen.kt:133` area): add ", quiet until 11:40" when Quiet is on. Needs `DeckState.quietUntil`.
5. One muted line under the Pomo page title: "Hold Pomo on home for a quick menu." It is help text, not a row, so it does not count against the five-row cap.
6. About and help: "Show setup again" row. It clears the checklist-hidden key that `obVm.hideChecklist` sets; confirm the key name and add its prefix to `META_PREFIXES` if it is not covered.
7. `PrivacyCopy`: add "Your voice, while you talk with Pomo in chat." Wording for the owner to confirm.
8. Back and Close at `SettingsScreen.kt:92` are 15 sp muted text. The spec wants a 48 dp glyph. Check the target is 48 dp now (not measured). If S1 already did it, drop.
9. Glossary: add Quiet (or its rename, P8), On top, Talk, Focus, Hide today, and keep the avoid list in sync with `CopyLintTest`.
10. `SettingsMapTest`: a page limit test (at most five rows plus More) and the 90-character help limit; the spec lists both and they are small.

---

## 7. Final slice order, merged with plan-review-7

Done on HEAD: X0 (ce15ca6), S0, S2, S3, C0a (18e4743), T1 (2251a45), C1a (25eeafa). In flight: S1 (uncommitted).

Rules: one Gradle build at a time; a slice starts with `git status` and a grep of its own files; the board saying "complete" is not evidence.

| # | Slice | Owner files | Starts when | Notes |
|---|---|---|---|---|
| 1 | S1 Settings shell (finish) plus hand-off lines | `ui/settings/*`, `domain/SettingsMap.kt`, `domain/Deck.kt`, `domain/Voice.kt`, `MainActivity.kt` (route), delete `ui/Deck.kt` | running | Add `pomo.` to `META_PREFIXES` now (P6). Commit before 5. |
| 2 | G0 quick menu pure core and `Quiet` helper, glossary words | new `domain/QuickMenu.kt`, `domain/Quiet.kt`, tests, `docs/design/v16-glossary.md` | now, parallel to 1 | List layout first; arc optional (Q3). Focus contract decided after reading `StartTask` (P4). Label-overlap test (P9). |
| 3 | G2 Quiet gate | `HomeViewModel.kt` (`say`), overlay lines, check-in and notification gates | now, after 2 | One gate at `say` plus overlay and notification; defer, do not spend caps (P5, P8). Serialise with HomeViewModel owners (C4). |
| 4 | G8 Usage first view, Pause, Limits (S4) | `ui/UsageScreen.kt`, `ui/Pause.kt`, `ui/Insight.kt`, `domain/UsagePages.kt`, `domain/LimitGate.kt` | now | Only if signatures called from `SettingsPages.kt` do not change (C8). |
| 5 | G5+G6 Settings changes and MainActivity wiring | `ui/settings/*`, `domain/SettingsMap.kt`, `domain/Deck.kt`, `domain/Voice.kt`, `MainActivity.kt`, `HomeViewModel.kt` (`DeckState`, `liveNote`) | after 1 | Section 6 list plus quick menu actions, Talk route, checklist chip call site, mic route to `VoiceHost`. One worker, one commit. |
| 6 | C2a Put on home by button | `ui/WidgetsViewModel.kt`, `ui/WidgetsPage.kt`, `home/EditMode.kt` hooks | now (C1a landed) | Independent of the rest. |
| 7 | G1 Compose quick menu on home | new `ui/QuickMenu.kt`, `ui/QuickMenuGlyphs.kt`, `ui/PomoBubble.kt`, `ui/HomeScreen.kt` | after 2, 5 | Keep `longHeld` and lift (L2), gate drag (L3), close bubble first (L8), tap to choose only. |
| 8 | G7 Voice in chat | `chat/ChatScreen.kt`, `chat/ChatViewModel.kt`, `voice/VoiceSession.kt`, `HomeViewModel.kt` (`VoiceHost`) | after 5 | Per-turn transcripts (P10), face in bar (V1), `chat_mic` tag (V5), all stop points (V4). |
| 9 | G3 Floating menu | `overlay/PomoOverlayService.kt`, new `overlay/QuickMenuView.kt`, `overlay/ChatRoute.kt` | after 2, 3; Talk and Settings after 5 | Keep panel-with-focus ask (L4), update `:159`. |
| 10 | T2 Tidy data, apply, Undo, history row (schema v10) | `Schema.kt`, store files, `data/AutoTidy.kt`, `HomeViewModel.kt`, `AppMenu.kt`, `ui/TidyHistory.kt`, settings page | after 3, 5 | Needs the Quiet gate for tidy lines. |
| 11 | G4 plus S6 Glance trims and onboarding | `ui/PomoBubble.kt` (after 7), `ui/PeekPanel.kt`, `ui/AllApps.kt`, `ui/OnboardingScreens.kt`, `ui/OnboardingViewModel.kt`, `domain/Onboarding.kt`, `OnboardingTest.kt`, `FaceTest.kt` | after 7 | Checklist chip, mic primer removal (V7), visible close glyphs (C9), chat list overflow (M7). |
| 12 | C3a Widget library list | `ui/WidgetLibrary.kt`, settings row | after 1, 6 | |
| 13 | G9 plus S5 Widget screens token swap | `ui/Widget*.kt`, `ui/ConnectionsScreen.kt` | after 6, 12 | Mechanical pass, last of the UI. |
| 14 | G10 QA | tests, `docs/work/v16-qa.md` | after all | Emulator checks from spec 7.2, with: tucked Pomo, edit mode, deny paths for On top and mic, font scale 1.3 then reset to 1.0, API 31 and above overlay. Redmi hand test for long press (MIUI blocks injected taps). |

Parallel after step 1: steps 2, 3, 4 and 6 touch disjoint files. Steps 7 and 8 can run in parallel after 5 (G1 touches home files, G7 chat files). Steps 10 and 11 can run in parallel after 7 and 5 respectively if T2 does not touch the onboarding files.

---

## 8. Not checked and risks

- Nothing was rendered or run. Arc geometry, label collisions and the long press with drag are reasoned from code, not seen.
- `StartTask` and `TaskNotifier` were not read, so the Focus recommendation in P4 is a pointer, not a finding.
- Whether `chat/*` voice storage keeps voice turns as normal messages was not read; the "kept in this chat" line is unconfirmed (V9).
- The Android name of the input transcript option was not checked.
- Risk: the spec adds six menu glyphs, a floating View implementation, a Quiet state and a voice bar in one release. The cheapest cut that keeps the owner's ask: list layout only (Q3), tap to choose only, no floating menu in 1.6 (floating Pomo keeps tap to open the panel, and hold opens the panel with the keyboard as today).
