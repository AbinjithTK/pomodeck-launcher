# v1.4 spec: the peek panel and its cards

Spec only. No app code was changed. Written 2026-11-30 for work item it_e9d163f8.
Inputs: `docs/research/v14-product-research.md` (ideas numbered 1 to 13, called "idea N" below), `docs/research/v14-design-refs.md` (token sheet), `docs/work/qa-r9.md`, `.kiro/steering/product.md`, `.kiro/steering/tech.md`.
Code read: `overlay/PomoOverlayService.kt`, `overlay/ChatRoute.kt`, `chat/Cards.kt`, `chat/Tools.kt`, `ui/Pause.kt`, `data/TaskRunner.kt`, `domain/CheckIn.kt`, `domain/Speech.kt`, `domain/Tasks.kt`, `domain/LimitGate.kt`, `ui/Theme.kt`, the manifest. Paths are under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`, written `src/`.
Not re-read in full: `DESIGN.md`. Nothing here was run on a device.

## 0. What the code does today (so the spec matches it)

- Floating Pomo is plain Android views in `PomoOverlayService`. A tap calls `openChat(null)`, which starts `MainActivity` with `ChatRoute.EXTRA_OPEN_CHAT`. A long press calls `toggleAsk()`, which shows a light (#E8EAED) one-line ask window and then an answer card with Close and Open chat. The service says it reads no app names.
- Cards are JSON in the `Surface` shape (`chat/Cards.kt`). Components: Text, Button, Row, Column, List, Card, AppChip, Toggle, Confirm. Kotlin builders in `object Cards` make them. The model never writes a card. A button carries an action name only.
- `ChatCore` (`chat/Tools.kt`) runs tools. A tool with `needsConfirm` always returns a Confirm card first. 13 tools exist: open_app, move_app, set_limit, usage_summary, start_task, search, remember, forget, note, set_goal, alarm, timer, call.
- `TaskRunner` (`data/TaskRunner.kt`) drives "Working on" tasks. `Surface` kinds: ASK, RESULT, NEEDS_HOME, DONE, FAILED. `TaskItem(id, goal, state, created, updated)`, steps have kind APP, THINK_SMALL, THINK_BIG, WAIT. Notifications are opt-in (`TaskNotifier`).
- `CheckIn` (`domain/CheckIn.kt`) has a daily run cap of 4, a 6 hour cooldown per rule, a queue of at most 3 lines that live 24 hours.
- `SpeechQueue` (`domain/Speech.kt`) keeps one line per `Kind` (IDLE 1, NOTICE 2, REACTION 3, REPLY 4, PROMPT 5). `SayAction` is the sealed list of bubble buttons.
- `PauseScreen(label, usedMin, limitMin, onOpenAnyway, onNotNow)` is a full screen, Instrument Serif line, Open anyway pill, Not now text. No motion.
- Tokens already in `ui/Theme.kt`: `Bg #040507`, `Surface1 #0C1017`, `Surface2 #141922`, `Separator #1C212A`, `TextMain`, `TextMuted`, `Green`. `PomoRed` and fonts `Serif`, `Mono` exist (used in `Pause.kt`).
- `MainActivity` is `singleTask`. There is no second activity.

### QA r9 leftovers: what is still open

QA r9 listed m1 to m6 and a small-target finding. The app-limits tasks file marks the limits row (3) and the raw package name (4) done, and a grep for "Instagram" in main sources finds no hit, so m1, m2 and the limits row look fixed after r9. S1 must verify each one against the running build, not trust this line.

| Item | Status to check in S1 |
|---|---|
| m1 raw package name in usage nudge | looks fixed (`ReleaseV13FixesTest`). Confirm on emulator with another launcher installed. |
| m2 brand name in chat hint | looks fixed. Re-run the copy scan. |
| M1-minor + and Remove too close | looks fixed (48dp, gap, Remove confirm). Confirm by tapping the right edge of +. |
| m3 Stop haunting cleared two ghosts | open. Decide: Stop haunting affects only the app named in the line. Add a test. |
| m4 empty "New chat" threads linger | open. Delete a thread with no messages when the user leaves it. |
| m5 Privacy copy gaps | open. Name the per-thread cloud toggle. List chats and limits under Delete everything. |
| m6 fast triple tap lands on the neighbour | docs only. Add one line to the haunt help text. |

---

## 1. Peek panel (idea 1)

### 1.1 Host route

Pick: **one shared Compose panel (`PeekPanel`), two hosts.**

- Over other apps: a new `PeekActivity`, translucent, started by the service on tap. The service has no Compose lifecycle, so the panel cannot live in a service window, and the existing card renderer is Compose, so a transparent activity reuses it. This is the route the research recommends.
- On home: the panel composable is shown inside `MainActivity` as a layer above home. No second activity. This avoids the launcher task switching to itself.

`PeekActivity` manifest entry (new, in S1):
- `android:theme` a new style `Theme.PomoLauncher.Peek`: parent `Theme.PomoLauncher`, `android:windowIsTranslucent=true`, `android:windowBackground=@android:color/transparent`, `android:windowAnimationStyle=@null` (we animate ourselves), `android:windowNoTitle=true`.
- `android:launchMode="singleInstance"`, `android:taskAffinity=""`, `android:excludeFromRecents="true"`, `android:exported="false"`.
- Started from the service with `FLAG_ACTIVITY_NEW_TASK`, same as `openChat` today. The same MIUI "Display pop-up windows while running in the background" caveat applies and the existing Deck step already asks for it. If `startActivity` throws, fall back to `openChat(null)` so a tap never does nothing.
- Edge-to-edge with `enableEdgeToEdge()`. Pad content by system bar insets.

Why not a service window: no `ComposeView` lifecycle owners in a service (see the comment at the top of `PomoOverlayService`), and it would need a second card renderer in plain views.
Shortcut: `singleInstance` means a second tap while open re-delivers an intent (`onNewIntent`). It must do nothing if already open.

### 1.2 Layout (dp, from the token sheet)

Panel sits on the edge where floating Pomo sits (`OverlayState.KEY_SIDE`, passed as an intent extra `pomo_peek_side` "L" or "R"; default R). On home the side is the home Pomo side from Look settings.

| Part | Spec |
|---|---|
| Scrim | `#000000` at 52% alpha over the whole screen. Tap on scrim closes. |
| Panel width | 88% of screen width, max 360dp |
| Panel height | wraps content, max 70% of screen height. Scrolls inside if taller (only possible with the keyboard up). |
| Panel position | docked to the Pomo side edge, vertically centred between the status bar inset and the navigation bar inset. |
| Panel surface | `Surface1 #0C1017`, 1dp line `Surface2 #141922`, 0dp shadow. Radius 16dp on the inner corners, 0dp on the screen edge corners. |
| Panel padding | 16dp all sides, plus the system bar inset at the top and bottom |
| Close control | top end, 48dp by 48dp target, one-colour glyph 20dp in `TextMuted`. Content description "Close". |
| Pomo line | top, `card-title` 16sp medium, `TextMain`, max 2 lines (one or two short sentences). Left aligned. A 40dp face (the existing Rive face, or a static dot in `PomoRed` if Rive fails) sits at the start, 12dp gap. |
| Gap Pomo line to cards | 12dp |
| Cards | max 3. The panel is `Surface1`, so cards use `Surface2 #141922`, radius 16dp, padding 16dp, 8dp between cards, no border, no shadow. The primary card gets a 1dp inner line in `Green` at 40% alpha. |
| Card title | 14sp medium `TextMain`, one line, ellipsis |
| Card body | 14sp regular `TextMuted`, one line, ellipsis, full text on tap of the card |
| Card action row | 12dp above. Buttons 48dp high, pill (radius full). Main action: `Green` fill, `Bg` text, 14sp medium. Second action: text style `TextMain`. 8dp apart. Every card that proposes a change has "Not now". |
| Gap cards to ask | 12dp |
| Ask line | 48dp high, `Surface2 #141922`, full pill radius, hint "Ask Pomo" in `TextMuted`, text 14sp `TextMain`. Single line, never grows. |
| Mic | 48dp target at the end of the ask field, one-colour glyph 24dp (idea 13). See 1.5. |
| Send | 48dp target, shows only when the field has text, replaces the mic. |
| Open full chat | text link under the ask line, 14sp medium `TextMain`, 48dp high target, left aligned. |
| Answer area | the one-line ask answer replaces the cards area (see 1.4). Source chip (on phone `Green`, cloud `#3C82E6`) under the answer, 12sp, only after an answer exists. |

Rule: `Surface1` for the panel, `Surface2` for cards and the ask field.

Type uses the token sheet only: card-title 16 medium, body 14, label 14 medium, caption 12. Minimum 12sp for anything a person must read. Left aligned, no centred text.

### 1.3 Motion

All durations become 0 and nothing moves when animations are off (see 1.7).

| Moment | Duration | Easing |
|---|---|---|
| Panel in (slide from its edge, full width of itself) | 300ms | emphasized-decelerate `cubic-bezier(0.05, 0.7, 0.1, 1)` |
| Scrim in | 200ms | linear |
| Cards appear, stagger 50ms, each fades and rises 8dp | 250ms | standard-decelerate `cubic-bezier(0, 0, 0, 1)` |
| Panel out (slide back to its edge) | 200ms | emphasized-accelerate `cubic-bezier(0.3, 0, 0.8, 0.15)` |
| Scrim out | 200ms | linear |
| Card dismissed (Not now) fade and collapse | 150ms | standard-accelerate `cubic-bezier(0.3, 0, 1, 1)` |
| Press feedback on buttons | 100ms | standard `cubic-bezier(0.2, 0, 0, 1)` |

Activity close: finish the activity only after the out animation ends. Pass `overridePendingTransition(0, 0)` so the system does not add its own.
Compose: `tween(durationMillis, easing = CubicBezierEasing(...))`. Put the five curves in one `object PeekMotion` in `ui/PeekPanel.kt` so tests can read them.

### 1.4 Behaviour

1. Tap on floating Pomo: `PomoOverlayService` starts `PeekActivity` (replaces `openChat(null)` in the `onTap` lambda). The face keeps its place and hides while the panel is open (so there are never two Pomos).
2. Tap on home Pomo: `MainActivity` shows `PeekPanel` as a layer. It replaces the jump to chat. This changes the QA r9 check "Pomo tap opens chat". Update that check in the test plan.
3. Pomo line: from the ranking function (section 3). With no card, the line is "Nothing needs you. {time} on the phone so far." when Usage access is on, else "All quiet. What do you need?"
4. Close: back button, back gesture, tap on scrim, tap on Close, or swipe the panel toward its edge (drag more than 25% of its width, or fling toward the edge).
5. Ask line: runs through `ChatViewModel.quickAsk(text) { id, answer -> }` exactly as the old long press ask does. Order stays: `LocalParser`, `ToolMap`, on-device model, then the "Send just this question?" consent card inline. The answer shows in the answer area with a Close and "Open full chat" (opens that thread via `ChatRoute.EXTRA_THREAD`). A Confirm card (move, limit, remember, alarm, timer) renders inline, with the same Confirm and Cancel.
6. Open full chat: starts `MainActivity` with `EXTRA_OPEN_CHAT` (and the thread if there is one), then closes the panel.
7. Focus and the keyboard: the ask line does not take focus on open. It takes focus on tap. `windowSoftInputMode=adjustResize` so the panel lifts above the keyboard.
8. Bad state: if the card builder throws, show the Pomo line and the ask line only. The panel always opens.

### 1.5 Mic on the ask line (idea 13)

Reuse `voice/VoiceSession` and the Deck's Live voice switch. Rules:
- The mic is shown only when Live voice is turned on in the Deck (the switch is off at every start, per `VoiceCopy`). With it off, the mic is hidden, not greyed.
- Tap starts one ask. While listening the field shows "Listening" and the mic glyph is `Green`. Tap again or silence for 3s ends it.
- The first time per session a one-line caption sits under the field: "Voice goes to the cloud while this is on." (same line the Deck shows). The text recognised is put in the field and sent through the same ask path.
- `RECORD_AUDIO` is already declared and only asked for when Live voice is turned on. The panel never asks for it.
- Shortcut: no on-device speech recognition. When Live voice is off there is no mic. Upgrade only if an on-device recogniser is confirmed on the test phones.

### 1.6 What long press does now

Floating Pomo long press today opens the one-line ask window. With the panel, the ask lives in the panel, so long press changes to: **open the panel with the ask line focused and the keyboard up.** Same touch, faster ask, one fewer window type. `toggleAsk`, `showAsk`, `showAnswer` and the `ask` window are removed from the service in S1 (the panel replaces them). Drag to move and fling to tuck stay unchanged. Content description becomes "Pomo. Tap to open the panel, hold to ask, drag to move."
Home Pomo long press keeps opening the Deck (unchanged).

### 1.7 Reduced motion

Read both: `Settings.Global.ANIMATOR_DURATION_SCALE == 0` and the launcher's own Look setting for animations (the existing "animations off" switch used by the haunt motion). If either is off: the panel appears and disappears with no slide, no stagger, no fade (all durations 0). Cards render at once. Press feedback keeps only a colour change, no movement. Add one pure function `PeekMotion.durations(animationsOn: Boolean)` returning 0 for all when false, with a test.

### 1.8 Privacy and permissions

- The panel adds no permission. It reads the same local data the cards need (section 2).
- Showing the panel does not read the app underneath. That is card idea 2 (section 2.4) and has its own switch.
- Nothing in a cloud prompt changes. The ask path is the existing one.

### 1.9 Accessibility

- Every target at least 48dp, 8dp apart.
- Panel has a content description "Pomo panel". On open, move accessibility focus to the Pomo line. Back closes.
- Cards are one focus stop each, reading title, body, then actions.
- Text contrast: `TextMain` and `TextMuted` on `Surface1` and `Surface2`. Check `TextMuted` on `Surface2` for text under 14sp before use. Keep 12sp caption in `TextMuted` only on `Surface1`.

---

## 2. Cards for v1.4

### 2.0 How cards are built

- New file `src/chat/PeekCards.kt`: `object PeekCards` with one builder per card, returning a `Cards`-style JSON string through `CardBuilder`, plus the new action names. All builders are Kotlin, take local data only, and never take a model reply as structure. A model may only fill one reword string, which Kotlin checks (max 120 chars, no digits that were not in the facts, no em dash, no arrow) before use. On any failure the rules text is used.
- New file `src/domain/PeekRank.kt`: the pure ranking function (section 3) and the candidate data class.
- The panel renders cards through the existing `Surface` renderer (the same one the chat uses). The panel only sets the card colour layers from 1.2.
- Each card has a stable `kind` string used by the ranker: `focus`, `calm`, `catch`, `app`, `pause_alt` (pause screen only), `pick`, `recap`, `winddown`.
- Not now on a card stores `peek.dismissed.<kind>` = the local date. The same kind does not return that day.
- Copy rules: warm, one or two sentences, asks never orders, no em dashes, no arrows, no brand names, no "AI" sparkle language. "Pomo" is the name. Never says it is a person or a doctor.

### 2.1 Today's focus (idea 3)

- Data: active `TaskItem` from `store.tasks()` with `TaskState.ACTIVE`, newest `updated` first; its next step from `store.steps(task.id)` (the first step with state PENDING). The goal text also exists in `data/Memory.kt`.
- Shows when: Usage access is not needed. Shows if there is an active task or a goal in `Memory`. At most one focus card. If a task has an ASK or NEEDS_HOME surface waiting, that step text is the body.
- Copy:
  - Title: the goal, max 40 chars, ellipsis.
  - Body: the next step text, one line. With no steps yet: "Want to start with 25 quiet minutes?"
  - Buttons: **Start 25 min** (primary), **Not now**.
- Start 25 min: calls the existing `timer` tool path: `ChatCore.handle(ToolCall("timer", {minutes: 25, label: goal}))`. That returns a Confirm card (the timer tool has `needsConfirm`), shown inline in the panel. One extra tap is the rule, since the timer opens the clock app. Shortcut: uses the system clock timer, no in-app pomodoro timer. Upgrade only if the owner asks for an in-app timer.
- After the timer's end time passes (stored as `peek.focus.until` when Start was confirmed) and the panel is opened, the same card changes to: title "Done?", body "How did {goal} go?", buttons **Next step** (marks the step done through `TaskRunner.finishStep(c, stepId, skipped=false)`) and **Still going**. Both are plain actions, no AI.
- AI vs rules: rules only. Step wording is whatever the cloud plan already produced (existing Working on, consent-gated).
- Fallback: not needed, it is rules.

### 2.2 Calm card (idea 5)

- Data: `LimitCheck.todayMs(c)` summed (needs Usage access), `LimitGate` and the limits list for near-limit apps, `CheckIn` queue for a waiting line, `TimeWaste` hits for late use.
- Shows when: always as the fallback when no other card qualifies. Also shows as the first card when something needs a look.
- Two states:
  - All clear (Usage access on, no near-limit, no waiting line, no late use): title "Nothing needs you", body "{h}h {m}m on the phone so far." (or "{m} min" under an hour). No buttons.
  - Needs a look: one thing only, picked in this order: a limit at 90% or more of today's minutes ("{App} is close to its limit. {used} of {limit} min."), a queued check-in line (its text, from `CheckIn.take`), a late-use hit ("It's late and {App} has had about {n} minutes tonight."). Button: **See details** opens the Insight screen (`OPEN_INSIGHT` action already exists). **Not now** hides it for the day.
  - Usage access off: title "All quiet", body "Turn on Usage access and I can show your day." Buttons **Turn on** (`OPEN_ACCESS` exists) and **Not now**. After Not now, do not ask again for 7 days.
- Label for an app with no label: "an app" (the existing rule from `app-limits`). Never a package name. Never a home launcher.
- AI vs rules: rules choose and write. On-device model may reword the single line when available (prompt: the facts as numbers, under 2,500 tokens, ask for one sentence under 256 tokens, single turn). Rules text is used when there is no Nano, the model errors, or the reply fails the check in 2.0.

### 2.3 Catch (idea 4)

- Data: the ask line text, `LocalParser` (`actions/Actions.kt`: Alarm, Timer, Note, Dial, WebSearch, OpenApp, MoveApp, StartTask, SetGoal, Remember, Forget) and `ToolMap`.
- Shows when: the user submits a line to the panel's ask field that contains more than one thing (joined by "and", "also", "then", a comma plus a verb, or a semicolon) or that `ToolMap`/`LocalParser` cannot read as one action.
- Splitter: new pure function `Catch.split(text): List<String>` in `src/domain/Catch.kt` (at most 3 pieces, each trimmed, empty pieces dropped, a piece under 3 characters dropped). Each piece goes through `ToolMap.fromText` then `LocalParser`. Pieces that map to a tool become `ToolCall`s. Pieces that do not map become a **note** call (so nothing is lost), except a piece that looks like a question, which is left for the normal ask path.
- Output: **one Confirm card** (the existing `CONFIRM` component, one confirm and one cancel for the whole set) with title "Catch these?" and a detail that lists up to 3 lines, for example "Remind: call the bank at 5. Note: renew the pass." Buttons **Confirm** (label "Catch it") and **Cancel**. Confirm runs each call through `ChatCore.confirmed` in order, stops at the first one that fails validation and says which one.
- After Confirm: one line, "Caught. {n} things saved." (n counts the ones that ran). If one failed: "Caught {n}. I could not do {k}: {reason}."
- Messy lines with no clean split: if the on-device model is available, it may return one JSON object per `ToolJson` rules (existing parser, unknown tools rejected). Kotlin validates every call with `ToolRegistry.validate`. The model never writes the card. Without Nano, Pomo says: "I could only split that part. Want me to save the rest as a note?" with **Save note** and **Not now**. Nothing leaves the phone unless the person taps Send on the existing consent card.
- Privacy: text stays on the phone. No usage data is used.
- Reminder at a time: the existing tools have `alarm` and `timer` (system clock app). "Remind me at 5" maps to `alarm`. No new reminder system in v1.4. Shortcut: a reminder is a clock-app alarm, no in-app reminder list. Upgrade when the owner wants reminders inside Pomo.

### 2.4 App underneath (idea 2), behind a new opt-in switch

- New switch: **"Pomo knows which app is open"**, in Deck Privacy, off by default. Meta key `peek.fg.on` ("1" or absent).
- Turning it on needs Usage access (already opt-in). If access is off, the switch row says "Needs Usage access" and its button opens the existing access settings page. The switch never turns on without access.
- Privacy line, shown under the switch (exact text): "When this is on, Pomo can see which app is open when you tap it, only to show your own time and limit for that app. It stays on this phone. It is never sent anywhere."
- Data: when the panel opens over another app (not on home), `PeekActivity` asks a new helper `ForegroundApp.current(c)` (new file `src/data/ForegroundApp.kt`) for the package that was in front just before the panel. It uses `UsageStatsManager.queryEvents` for the last 10 seconds and returns the most recent `ACTIVITY_RESUMED` package that is not our own and not a home launcher. Returns null on any failure or when the switch or access is off. It is read once, on open, not polled, and not stored. The package is held in memory only for the life of the panel.
- Then `LimitCheck.todayMs(c)[pkg]` gives today's minutes, and the limits list gives the limit if any. The label comes from the app list (`ToolEnv.apps()` equivalent). No label means no card.
- Shows when: switch on, access on, a package and label found, and either today's use is 10 minutes or more or the app has a limit. Otherwise no card.
- Copy:
  - No limit: title "{App}: {n} min today", body "Want a limit of {m} min a day?" where m = the next round number above today's minutes, rounded up to the next 5, minimum 15, maximum 120. Buttons **Set {m} min** (primary) and **Not now**.
  - Has a limit, under it: title "{App}: {n} of {limit} min", body "You have {left} min left today." Buttons **Remind me in 10** and **Not now**.
  - Has a limit, over it: title "{App}: {n} min, over your {limit}", body "Want a short break from it?" Buttons **Remind me in 10** and **Not now**.
- Set {m} min: runs `ToolCall("set_limit", {app, minutes})` through `ChatCore.handle`, so the existing Confirm card appears inline. One Confirm. After it, the existing limit card with the Limit on toggle shows.
- Remind me in 10: `ToolCall("timer", {minutes: 10, label: "Back to {goal or Pomo}"})`, Confirm first.
- AI vs rules: rules only. The model is never given the app name.
- Fallback: nothing to fall back to. Without the switch the card does not exist.
- Never sent to the cloud. The foreground package is not in any prompt, not in `PomoOverlayService` state, and is not written to `usage.db`.
- Delete everything on this phone clears `peek.*` meta keys.

### 2.5 Pause alternatives (idea 6)

Lives on `ui/Pause.kt` (full screen), not in the panel. Kind `pause_alt`.
- Data: goal and memories from `data/Memory.kt`, active task from `store.tasks()`, `LimitCopy`.
- Shows when: the pause screen shows (existing rule: limited app, opened from home, over the limit).
- Layout: under the minutes line, up to 3 tiles (`Surface2`, 56dp high, radius 12dp, label only, 16dp side padding, 8dp between). Open anyway stays the large green pill, same size as today. Not now stays below it.
- The tiles, in order, only those that exist:
  1. Focus: label "Start 25 min on {goal, 24 chars}" if there is an active task or goal. Action: opens home and the timer Confirm card (the same as 2.1).
  2. Person: label "Call {name}" only if a memory says "mum", "dad" or a name the person told Pomo to call (use a `call` memory if present). Else skipped. Action: `ToolCall("call", {who})`, which opens the phone app after a Confirm card. Shortcut: calls only, no messaging app lookup. Skip the tile when no name is known.
  3. Rest: label "Take 2 minutes". Action: timer 2 min through the Confirm path.
  Always at least one tile: tile 3 always exists.
- Copy line above (existing `pauseLine`) stays: "You've had {n} minutes of {App} today. Want to do something else for a bit?" Left align the new block, keep the serif line as is.
- Rules: Open anyway always opens the app. A tile never blocks. No countdown.
- AI vs rules: rules only. No fallback needed.

### 2.6 Pick one for me (idea 8)

- Data: pending steps and tasks (`store.tasks()`, `store.steps()`), `Memory` goal.
- Shows when: on the focus card as a third button when there is more than one active task or more than 3 pending steps in the active task. Not a separate card.
- Behaviour: **Pick one for me** replaces the card content with one choice. Pick order (pure function `PickOne.next(items, skipped)`): the task with the earliest due wait step; else the oldest `updated`; skipping ones the person said "Not this one" to in this panel session. Shows: title the item, body "Want to give it 10 minutes?", buttons **Start 10 min** (timer 10, Confirm first), **Not this one**.
- Never more than one at a time. After 3 "Not this one" in a row: "That's all for now. Want to take a break?" with **Take 2 minutes** and **Close**.
- AI vs rules: rules only. No model, no fallback.

### 2.7 Weekly recap (idea 10), no streaks

- Data: `domain/Analytics.kt` and `domain/Sessionizer.kt` totals per day from `usage.db`, `ui/Insight.kt` math. Focus rounds: count of timers confirmed from the focus card (`peek.focus.count.<yyyy-ww>` meta) plus tasks marked DONE this week.
- Shows when: Usage access on, at least 7 days of usage events exist, and it is the first panel open of a new week (Monday, local time) or later that week. Once per ISO week (`peek.recap.week` meta). Only inside the panel. Never a notification.
- Copy:
  - Title: "Your week".
  - Body, only the lines that are true, max 2: "About {n} min less a day than the week before." only if the drop is 5 min a day or more. "More time than last week." is NOT shown, ever: if use went up, the card says "Your week was {h}h {m}m a day on average." and nothing else. "You finished {k} focus rounds." only if k is 1 or more.
  - A 7 bar chart of the days: bars `Surface2`, today green, no axes, day letters 11sp medium `TextMuted`, bar tops radius 8dp. Height 56dp.
  - Buttons **Got it** and **See more** (opens Insight).
- No streaks, no XP, no score, no ranking, no red. No "best week".
- AI vs rules: rules compute. On-device model may reword the body, same check as 2.0. Fallback is the fixed lines above.

### 2.8 Wind-down note (idea 7)

- Setting: new row in Deck Look or Privacy page: **Bedtime** (off by default), a time picker. Meta `peek.bedtime` = "HH:MM" or absent. Pomo never sets a bedtime by itself.
- Data: the bedtime, `CheckIn` rules and cooldown, `TaskNotifier.canNotify`.
- Shows when: bedtime is set, and now is within 45 minutes before bedtime. Appears as a card in the panel when opened in that window. It is a proactive notification only if notifications were already allowed (`TaskNotifier.canNotify`), as one line on the existing Working on channel. Max one per night. Not now stops it for that night.
- Copy:
  - Title: "Winding down soon?"
  - Body: "Your bedtime is {time}. Want me to set tomorrow's alarm?"
  - Buttons: **Set alarm** (primary), **Not now**.
- Set alarm: `ToolCall("alarm", {hour, minute})` where the time is the wake time the person has saved (`peek.waketime`) or, if none, the card first asks "What time tomorrow?" with a one-line field (rules parse "7", "7:30", "7am"). Confirm card first.
- No Do Not Disturb or greyscale toggles in v1.4. A plain link line is allowed: **Open sleep settings** opens `Settings.ACTION_SETTINGS` page only if the person taps it. Shortcut: opens the top Settings page, not a deep link, since deep links differ by brand.
- AI vs rules: rules only.
- Not a health claim. No "you will sleep better" text.

---

## 3. Card ranking and the daily cap

### 3.1 Candidate and context

```kotlin
// src/domain/PeekRank.kt (pure, no Android types)
data class PeekCandidate(
    val kind: String,          // focus, calm, catch, app, pick, recap, winddown
    val urgency: Int,          // 0..100, set by the builder rules (see table)
    val proactive: Boolean,    // true if it may also be pushed as a bubble line or notification
)
data class PeekContext(
    val now: Long,
    val dismissedToday: Set<String>,   // kinds with Not now today
    val shownToday: Map<String, Int>,  // kind to times already shown in the panel today
    val lastProactiveAt: Long?,        // ms of the last pushed line or notification
    val proactiveToday: Int,
)
object PeekRank {
    const val MAX_CARDS = 3
    fun rank(c: List<PeekCandidate>, ctx: PeekContext): List<PeekCandidate>
    fun mayPush(cand: PeekCandidate, ctx: PeekContext): Boolean
}
```

### 3.2 Urgency table

| Kind | Urgency |
|---|---|
| app (over limit) | 90 |
| app (90% or more of limit) | 80 |
| winddown (inside its window) | 75 |
| catch (an unfinished catch Confirm waiting) | 70 |
| focus (a step waiting on the person, ASK or NEEDS_HOME) | 65 |
| calm (needs a look) | 60 |
| focus (active task, nothing waiting) | 50 |
| app (10+ min, no limit) | 40 |
| pick | 35 |
| recap | 30 |
| calm (all clear) | 10 |

### 3.3 `rank` rules (in order)

1. Drop any candidate whose kind is in `dismissedToday`.
2. Drop duplicates: one per kind, keep the highest urgency.
3. Sort by urgency descending. Ties: lower `shownToday` first, then kind name for a stable order.
4. Cap at `MAX_CARDS` (3).
5. If nothing is left, return the single calm all-clear card.
6. Calm all-clear is never shown beside other cards. If any other card remains, remove the all-clear.
7. `pick` is not a separate card in the list. It only exists as a button on `focus` (2.6), so drop a `pick` candidate and set the flag on `focus`.
8. `recap` is shown at most once per ISO week, enforced by the builder (a candidate only exists when due).

Same inputs always give the same output.

### 3.4 Daily cap on proactive lines

A proactive line is anything Pomo says or posts without a tap: a bubble line from the `SpeechQueue` of kind NOTICE, REACTION or IDLE that came from a check-in or card rule, and any notification.
- **At most 3 proactive lines per local day** in total (`PROACTIVE_CAP = 3`). Replies to the person (kind REPLY and PROMPT) do not count.
- **At most 1 per hour** (`PROACTIVE_GAP_MS = 3_600_000`).
- **The same kind at most once a day.**
- `mayPush(cand, ctx)` returns true only when `cand.proactive`, `proactiveToday < 3`, `now - lastProactiveAt >= 1h`, and the kind is not in `dismissedToday` or `shownToday` as pushed.
- Only these kinds may be proactive: `app` (only over limit, and only when the app-underneath switch is on, and only as the bubble line when the panel is opened, never a push while another app is in front), `winddown`, `calm` (needs a look, from the existing `CheckIn` queue), `recap` (the line only, never a notification). `focus`, `catch`, `pick` never push.
- Storage: meta keys `peek.proactive.day` ("yyyy-MM-dd:count") and `peek.proactive.last` (ms). A new day reads as zero, the same way `CheckIn.runsToday` works.
- This cap sits on top of the existing `CheckIn.DAILY_CAP = 4` runs and 6 hour cooldown. Those limit work, this limits what the person sees. The lower limit wins.

---

## 4. Visual polish of existing screens (concrete)

Tokens are the v1.4 sheet. Changes only where a screen differs. Each item says file and change. Do not change behaviour.

### 4.1 Home (`src/home/`, `HomeViewModel.kt` state unchanged)

1. Grid tile: 12dp radius tile in `Surface2`, glyph 24dp one colour `TextMain`, label 12sp `TextMuted` below, 4dp between glyph and label. Whole cell is a 48dp or larger target.
2. Dock: glyphs `Green`, 12sp labels `TextMuted`, 8dp minimum between items.
3. Clock hero: keep Instrument Serif. Date in 12sp `TextMuted`.
4. Pad the first row and the dock by the status and navigation bar insets (edge-to-edge).
5. Pomo bubble: card layer `Surface1`, 16dp radius, 16dp padding, text 14sp, dismiss target 48dp, entrance 250ms standard-decelerate, text left aligned. Remove any glow.
6. Home Pomo tap now opens the panel (1.4). Long press unchanged.
7. No new widgets or panels on home.

### 4.2 Chat cards (`ui/` chat renderer, `chat/Cards.kt` data unchanged)

1. Card color `Surface2` on a `Bg` thread, radius 16dp, padding 16dp, 8dp gap, no border.
2. `Text`: 14sp, muted variant `TextMuted`. `Button`: 48dp high, pill. `primary` = `Green` fill, `Bg` text. Others = text style.
3. `Confirm`: confirm and cancel at equal height (48dp), confirm `Green`, cancel text style. Same size as each other (the "Not now at equal size" rule).
4. `AppChip`: `Surface1` pill, 12sp label, 32dp visual with a 48dp touch box.
5. `Toggle`: 48dp row.
6. Source chip after an answer: 12sp, on phone `Green` at 16% fill with `Green` text, cloud `#3C82E6` at 16% fill with `#3C82E6` text. Never before an answer.

### 4.3 Deck (`src/ui/Deck*.kt`)

1. Page title 22sp regular. Section labels 12sp `TextMuted`, JetBrains Mono kept.
2. Rows 56dp high, text 14sp, left aligned, `Separator #1C212A` 1dp line between rows, no cards inside cards.
3. Pill nav (Helpers, Look, Memory, Privacy): 48dp targets, active pill `Green` text on `Surface2`, inactive `TextMuted`.
4. Privacy page: add the app-underneath switch row and the bedtime row (Look). Fix the m5 copy: name the per-thread cloud toggle, and list chats and limits under Delete everything.
5. Limits list: keep the 48dp targets and Remove confirm from v1.3.

### 4.4 Pause (`ui/Pause.kt`)

1. Keep the serif line. Change `TextAlign.Center` to start aligned, and change the column to `Alignment.Start`. (Token rule: no centred walls of text.)
2. Keep the red "POMO" label (red is for Pomo only).
3. Minutes line: replace the `·` separator with a plain comma: "{n} min today, your limit is {m} min". (Copy rule: plain words.) Keep Mono 13sp. Raise to 14sp, the 12sp floor is met either way.
4. Add the alternatives block (2.5).
5. Fade in 150ms linear. With animations off, no fade. Update the file comment, it says nothing moves.
6. Open anyway: stays 18sp semibold, full width, 20dp vertical padding. Not now: 48dp minimum height (it is 16dp padding plus 15sp text today, about 51dp, so keep).

---

## 5. Test plan

### 5.1 Unit tests (JVM, in `app/src/test/`, one file per slice)

| Function | Tests |
|---|---|
| `PeekRank.rank` | empty input returns the calm all-clear; dismissed kinds are dropped; duplicates keep the higher urgency; cap is 3; all-clear never beside another card; order is stable on ties; `pick` becomes a flag on `focus`; same input twice gives the same output |
| `PeekRank.mayPush` | cap 3 per day; 1 hour gap; same kind once a day; non-proactive kinds never push; new day resets |
| `PeekMotion.durations` | all zero when animations are off; the five curves match the table |
| `Catch.split` | "call the bank and renew the pass" gives 2; three pieces max; the fourth is dropped; empty and 1 to 2 char pieces dropped; a question stays whole; "and" inside a word does not split |
| `PeekCards` builders | each builder output parses with `CardJson.parse`; no component dropped; no em dash, arrow or brand in any string (scan); title and body within length |
| Rules copy check (`PeekCopy.check`) | rejects em dash, arrow, a digit not in the facts, over 120 chars; accepts the fixed lines |
| `ForegroundApp` choice (pure part) | picks the latest resumed package; skips our own and home launchers; null on empty events |
| `PickOne.next` | oldest first; earliest due first; skips the skipped set; empty returns null |
| Recap lines | a drop under 5 min a day says nothing about a drop; an increase never says "more"; k = 0 hides the rounds line; once per ISO week |
| Wind-down window | inside 45 min before bedtime true; across midnight works; unset bedtime false |
| App card limit suggestion | next round number above today's minutes, min 15, max 120, step 5 |
| Pause tile list | always includes Rest; Focus only with a goal; at most 3 |
| Haunt m3 | Stop haunting one app leaves the other haunted |
| Empty thread cleanup m4 | a thread with 0 messages is deleted when left |
| Privacy copy m5 | strings contain the per-thread toggle line and "chats" and "limits" in the delete dialog |
| Privacy | no peek meta key, package name or app label ends up in `ChatPrompts` output (extend the existing privacy test) |
| Delete everything | clears every `peek.*` key |

Target: all existing 239 tests still pass, plus the above. Report the count from a forced re-run (`--rerun-tasks`), not a cached one (QA r9 noted the cached run).

### 5.2 Emulator checks (qa_pomo, no Nano, `-gpu host`; every adb call with a hard timeout and detached long runs; one bounded wait then one capture for screenshots)

Per slice:

S1:
- Floating Pomo over the dialer: tap opens the panel, not the chat. Panel is 88% wide (max 360dp), docked to Pomo's side, scrim visible, status and nav bars not covered by buttons.
- Back, tap outside, Close, swipe toward the edge each close it. Pomo face returns.
- Long press opens the panel with the ask line focused and keyboard up.
- Ask "open Clock" in the panel: Clock opens. Ask "limit Maps to 5 min": Confirm card inline, Confirm sets it.
- Ask "why is the sky blue" with no Nano: "Send just this question?" inline; Keep it here answers "Okay, I left it as it was."
- Open full chat opens the chat on the right thread.
- Home Pomo tap opens the panel on home.
- Animations off (Settings > Developer options > animator scale off, and the Look switch): the panel appears with no slide.
- Mic hidden with Live voice off.
- Focus card with a real task: Start 25 min shows the timer Confirm, Confirm opens the clock.
- Calm card with Usage access off and on.
- Copy scan of `src/main` for U+2014, U+2013, arrows and brand strings.
- Remaining r9 items m3, m4, m5 seen.

S2:
- Catch: "call the bank and renew the pass before Friday" shows one Confirm card with 2 or 3 lines; Confirm gives "Caught. 2 things saved."; Cancel saves nothing.
- App underneath: switch off, panel over YouTube shows no app card and `dumpsys` shows no `UsageEvents` read by us (check logcat for our tag, none). Switch on with access: the card shows that app's minutes. Set {m} min shows Confirm. Switch off again hides it.
- Privacy switch row and exact line visible.

S3:
- Pause: a 1 minute limit, past it, shows up to 3 tiles, Open anyway same size as before, Not now returns home. Tile Take 2 minutes shows the timer Confirm.
- Pick one for me with 2 active tasks shows one at a time; 3 "Not this one" ends with the break line.

S4:
- Recap: set `peek.recap.week` to an old week through a debug-only meta write (unit test is the proof; emulator data is limited), the card shows once and not again.
- Wind-down: set bedtime 10 minutes ahead, the card shows; Not now hides it for the night.
- Screens polish: capture home, a chat with a Confirm card, Deck pages, pause. Check 48dp targets with the accessibility scanner or by tap tests, check the left aligned pause.

Not testable on the emulator, to be listed as not verified: MIUI pop-up permission, the Redmi, on-device model wording, lip-sync and motion smoothness.

---

## 6. Build slices, owners and order

"Owner" means the only slice allowed to edit that file while the slice is open. A file listed in two slices is touched in different slices that run one after the other, never at once.

### S1: leftovers, tokens, panel shell, focus and calm cards, ask line

Owner files (S1 exclusive until S1 merges):
- `ui/Theme.kt` (add `PomoRed` if missing, panel tokens `PeekTokens`: spacing, radii, type sizes)
- `ui/PeekPanel.kt` (new: panel composable, `PeekMotion`)
- `overlay/PeekActivity.kt` (new), `AndroidManifest.xml`, `res/values/themes.xml` (new style)
- `overlay/PomoOverlayService.kt` (tap and long press, remove ask windows)
- `overlay/ChatRoute.kt` (peek extras)
- `MainActivity.kt` (panel layer on home, home Pomo tap)
- `chat/PeekCards.kt` (new: `focus`, `calm` builders only)
- `domain/PeekRank.kt` (new, whole ranking and cap)
- `domain/PeekCopy.kt` (new: reword check)
- `HomeViewModel.kt` only the Pomo tap handler line
- QA r9 fixes: haunt Stop (m3) in `data/Ghosts.kt` or the haunt handler, empty thread cleanup (m4) in `chat/ChatViewModel.kt` and the thread store, Privacy copy (m5) in the Deck Privacy file, help line (m6)
- Tests: `PeekRankTest`, `PeekMotionTest`, `PeekCardsTest`, `PeekCopyTest`, m3/m4/m5 tests
- Mic wiring in the panel (`voice/` read only)

### S2: catch, app-underneath card, Privacy switch

Starts after S1 merges (needs `PeekPanel`, `PeekCards`, `PeekRank`).
Owner files:
- `domain/Catch.kt` (new)
- `data/ForegroundApp.kt` (new)
- `chat/PeekCards.kt` (add `catch` and `app` builders) 
- `ui/DeckPrivacy*.kt` (the new switch row and its line)
- `data/` meta key helpers for `peek.fg.on`
- The ask path in `ui/PeekPanel.kt` (call `Catch.split` before `quickAsk`): only a single hook, S1 leaves a marked extension point
- Tests: `CatchTest`, `ForegroundAppTest`, `AppCardTest`, privacy extension

### S3: pause alternatives, pick one

Can run at the same time as S2 (no shared files, see below).
Owner files:
- `ui/Pause.kt`
- `domain/PauseAlts.kt` (new)
- `domain/PickOne.kt` (new)
- `chat/PeekCards.kt`: **not** edited here. The pick button is a flag on the focus card; S3 adds `PickOne` and its card text in a new file `chat/PickCards.kt`, and S1 leaves a one-line hook in `PeekPanel.kt` that S4 wires. So S3 touches no S1 or S2 file except `ui/Pause.kt`.
- `MainActivity.kt` line that builds `PauseScreen` params (one call site): to avoid sharing `MainActivity.kt` with S1, S1 passes a `PauseAlts` provider through `LimitsViewModel`; S3 edits `ui/LimitsViewModel.kt` instead. S3 owns `ui/LimitsViewModel.kt`.
- Tests: `PauseAltsTest`, `PickOneTest`

### S4: recap, wind-down, polish of other screens

Starts after S1, S2 and S3 have merged (touches files they own).
Owner files:
- `domain/Recap.kt`, `domain/WindDown.kt` (new)
- `chat/RecapCards.kt` (new, so S1/S2 `PeekCards.kt` is not touched)
- `ui/Deck*.kt` (Look and Privacy rows for bedtime, polish)
- `home/*.kt` tile, dock and Pomo bubble polish
- chat renderer polish in `ui/` (card colours and sizes)
- `data/CheckIns.kt` (wind-down line into the queue)
- Final wiring of pick and recap into `PeekPanel.kt`
- Tests: `RecapTest`, `WindDownTest`, copy scan test

### Order and parallelism

1. S1 alone.
2. S2 and S3 in parallel (disjoint files, listed above).
3. S4 alone after both.

Do not merge two slices that edit `ui/PeekPanel.kt` or `MainActivity.kt` at once. S1 owns both until it merges. After that, only S2 (one hook in `PeekPanel.kt`) and S4 (final wiring) touch `PeekPanel.kt`, and they never overlap because S4 starts after S2.

Each slice ends with: full unit tests green from a forced re-run, a debug build installed with `adb install -r` over the previous build, upgrade check (usage events kept), the emulator checks in 5.2 for that slice, a done note in `docs/work/`, a commit. No push without the owner.

---

## 7. Decisions made in this spec (change if you disagree)

- Peek host is a translucent `PeekActivity` over other apps and an in-app layer on home.
- Long press on floating Pomo opens the panel with the ask focused. The old ask windows are removed.
- Start 25 min uses the system clock timer with a Confirm card. No in-app timer.
- Reminders are clock-app alarms. No in-app reminder list.
- App-underneath reads the foreground package once on open, in memory only, behind a new default-off switch that also needs Usage access.
- Wind-down has no Do Not Disturb or greyscale toggles.
- Ideas 9, 11 and 12 (meaning search, notification digest, mood tap) stay out of v1.4, as the research suggests.

## 8. Not verified

- No device or emulator run. Every dp and ms value comes from the token sheet or is marked as a choice there. The panel width, scrim and 7 day wait need a look on the Redmi and the emulator.
- `UsageStatsManager.queryEvents` behaviour for the foreground app on the test phones, and whether it needs a different window than 10 seconds.
- Whether `singleInstance` plus `taskAffinity=""` opens over every app on MIUI without extra permission. A fallback to `openChat` is specified.
- File names marked "new" are proposals. `ui/Deck*.kt`, `ui/DeckPrivacy*.kt` and `home/*.kt` are patterns, not read. The slice owner must confirm the real names before starting.
- `DESIGN.md` was not re-read in full. If it conflicts with the token sheet, the token sheet wins for v1.4 only after the owner agrees.
- This is design guidance, not medical advice. Pomo is not a doctor.
