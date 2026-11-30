# v1.5 Live AI lines and usage pages (spec only)

Status: spec. No app code, no builds, no commits were made for this document.
Written 2026-11-30 from a read of `android/app/src/main/java/com/ajstudio/pomodecklauncher` (called `src` below), `docs/work/v14-t1-done.md`, `docs/work/widgets-w2b-done.md` and the steering files in `.kiro/steering`.

The owner's ask: Pomo never says a prewritten sentence. Every line it speaks is written live by the AI from real usage and behaviour, like a real conversation. The app also gets proper usage analysis pages.

Read this first, because it changes the ask a little: some text must stay fixed (button labels, permission primers, privacy and consent text, error states). A model must never write those. Part 1 draws that line. Everything on the Pomo side of the line moves to live lines, and a line that cannot be written live is not replaced by a canned one. It is replaced by a plain fact line with real numbers, or by silence (Part 2.5).

---

## 1. Audit

Method: I read the files named in the brief plus every file that builds a `Say(...)`, a card, a notification or a screen label. Line numbers are from the current tree (HEAD e02473c). Counts are of distinct sentence templates. Screens that are only labels (Deck tabs, widget studio, connection setup, Insight buttons) were counted by screen, not by sentence, so the class B total is approximate (about 220). The class A total (45) is exact for what I found. If a new sentence turns up during build, it gets a class before it ships (Part 4, test 14).

Two facts that shape the design:

- Every Pomo line already flows through one place: `HomeViewModel.say(...)` (src/HomeViewModel.kt:194 to 209) and the `Kind` queue in `domain/Speech.kt`. So live lines can be added in one seam without touching the bubble.
- Background workers never run a model. `agents/AgentRunner.kt:49` only phrases in the foreground, and `data/CheckIns.kt` stores finished sentence text in the queue (`QueuedLine.text`). That stored text is the main prewritten text to remove.

### 1.1 Class A: Pomo talking (should become live model lines)

Columns: id, file:line, where it shows, trigger, data it could use, templates.

| id | file:line | Where it shows | Trigger | Data it could use | n |
|---|---|---|---|---|---|
| A1 | ai/Pomo.kt:31 to 37 (`localLine`), used at HomeViewModel.kt:422 | Home bubble, first line | Home shown, at most every 30 min (HomeViewModel.kt:416) | Part of day, goal, today vs usual, late night minutes, what changed since the last line | 5 |
| A1b | ai/Pomo.kt:15 (`lineFor`), HomeViewModel.kt:424 | Home bubble, replaces A1 when the model answers | Same | Today: time of day and goal text only, may go to the cloud (Job.LINE) | already live |
| A2 | domain/Speech.kt:100 and 101 (`HauntLines.dodge`) | Bubble after tap 1 and tap 2 on a haunted app (HomeViewModel.kt:876) | Tap on a haunted app | Tap count, app name, how often this app was opened today, time of day | 6 |
| A3 | Speech.kt:105 `opened` | Bubble after the third tap (HomeViewModel.kt:887) | App opens through the haunt | App name, opens today, minutes today | 1 |
| A4 | Speech.kt:107 `gaveUp` | Bubble when the person walked away (HomeViewModel.kt:1028) | No third tap came | App name, how many times they gave up this week | 1 |
| A5 | Speech.kt:109 to 112 `resting` | Prompt with Open anyway (HomeViewModel.kt:881) | Tap during the rest window | App name, minutes left | 1 |
| A6 | Speech.kt:114 `offerHaunt` | Long-press prompt (HomeViewModel.kt:593) | Long-press on a normal app | App name, today minutes, repeat opens | 1 |
| A7 | Speech.kt:116 `haunted` | Long-press prompt on a haunted app (HomeViewModel.kt:587) | Long-press | App name, dodges this week | 1 |
| A8 | ui/Haunted.kt:149 `HauntCopy.on`, HomeViewModel.kt:926 ("back to normal") | Bubble after Haunt it or Stop haunting (HomeViewModel.kt:925) | The person turned haunting on or off | App name | 2 |
| A9 | data/Ghosts.kt:71 and 73 (`line`), used at HomeViewModel.kt:581 | Prompt on a faded app | Tap on a ghost | App name, last opened month | 2 |
| A10 | domain/Agents.kt:54, 73, 87, 105, 121, 134 | Notice bubble (HomeViewModel.kt:1324), optional rewrite by the on-device model in the foreground (AgentRunner.kt:49) | Agent run on home shown, throttled 15 min | Checks per day, peak hour, minutes after wind-down hour, longest focus week on week, haunt results, ghost count | 6 |
| A11 | domain/TimeWaste.kt:45, 55, 65, 81 | Queued by the 3 hour worker (data/CheckIns.kt:60 to 63) and said at HomeViewModel.kt:1142; also listed as "Worth a look" in ui/Insight.kt:153 | Late night scroll, reopen loop, long session, heavy day | Minutes tonight, opens in a short while, session minutes, today vs average | 4 |
| A12 | home/LayoutSuggest.kt:14 and 18 | Notice bubble with Apply (HomeViewModel.kt:819) | Once a day on home shown, Usage access on | Week minutes per app, roles | 2 |
| A13 | domain/LimitGate.kt:35 (`pauseLine`), shown by ui/Pause.kt:45 | Pause screen headline | App opened from home after the limit | Minutes used, limit, opens today, time of day | 1 |
| A14 | domain/LimitGate.kt:41 (`noteText`), data/LimitCheck.kt:74 | Notification text when a limit is crossed | Background check | Minutes used | 1 |
| A15 | chat/PeekCards.kt:82, 83, 86, 93, 94, 95, 96, 97 and overlay/PeekActivity.kt:57 | Floating Pomo panel: card bodies and the greeting line | Panel opens | Round running, next step, minutes today, time of day | 9 |
| A16 | domain/Helpers.kt:64 | Ask-to-rest helper line (HomeViewModel.kt:1301) | The helper's time | App name, week minutes | 1 |
| A17 | chat/Tools.kt:162, chat/Cards.kt:171 ("Here is today.") | Chat reply that wraps the usage card | The person asks for screen time | Same digest as the pages | 1 |

Total class A templates: 45 (5 + 6 + 1 + 1 + 1 + 1 + 1 + 2 + 2 + 6 + 4 + 2 + 1 + 1 + 9 + 1 + 1). Already live today and kept as live: typed asks and chat replies (HomeViewModel.kt:513, 533; chat lanes in chat/ChatViewModel.kt:189 to 225), THINK_SMALL check-ins in tasks, and the home line A1b. These stay, with the new rules in Part 2.

Not found: there is no onboarding code in `android/` yet (grep for Welcome, FirstRun and similar found none). `docs/design/v15-onboarding.md` is a spec only. When onboarding is built, its Pomo sentences get a class under the same rule: first-run instructions are class B, anything that reads the person's data is class A.

### 1.2 Class B: system copy that must stay fixed (about 220)

Kept fixed on purpose. Grouped, with the main places. B1 to B6 are what a model must never write. B7 is the one owner decision in this class.

| id | What | Where | Why it stays fixed |
|---|---|---|---|
| B1 Button labels | "Apply", "Not now", "Open anyway", "Haunt it", "Undo", "Send", "Keep it here", "Do it", "Got it", "Thanks" and about 60 more | HomeViewModel.kt (many), ui/Pause.kt:50 and 54, chat/Cards.kt, ui/Deck.kt | A button must say exactly what it does |
| B2 Permission primers | Home app ask (domain/LauncherBasics.kt:17), ghost offer needing Usage access (HomeViewModel.kt:339), notification ask (HomeViewModel.kt:1207), overlay steps (overlay/OverlayMath.kt OverlayCopy ASK_PERMISSION, PHONE_STEPS, KILLED), Usage access notes (LimitCopy.NEEDS_ACCESS, VoiceCopy.CHECKINS_NEEDS_ACCESS, Insight AccessNote) | as listed | The person is deciding about a permission. Wording must be stable and checkable |
| B3 Privacy and consent | domain/Deck.kt:65 to 74 (what stays, what may use the cloud, delete warning), the consent card (chat/Cards.kt:137), Warm.ASK_CLOUD, VoiceCopy LIVE_* and SPEAK_*, Warm.KEPT_LOCAL | as listed | Legal and trust text. Must not drift |
| B4 Error and state lines | domain/Warm.kt:5 to 12 (can't reach, not set up, getting ready, busy, cloud paused, retry), BuildCopy lines, ChatViewModel.HINT (chat/ChatViewModel.kt:395), tool validation lines (chat/Tools.kt:103 to 264) | as listed | A failure message must be true and the same every time |
| B5 Action confirmations (B-ack) | "Saved. That's N notes so far." (HomeViewModel.kt:545), "I'll remember that." (549), "Forgotten..." (554), "Got it: goal" (560), "On it. I'm making a plan" (1204), "Ready for goal: step. Want to?" (1244), "Moved X. To put it back..." (756), "X is on your home screen now." (767), hide and unhide lines (645), save and restore file lines (669, 684), "Done. Everything I knew is gone" (1171), planReady (domain/Tasks.kt:191), chat tool results (chat/Tools.kt:107 to 249) | as listed | They confirm a state change and often say how to Undo. About 24 lines |
| B6 Screen labels and settings text | Deck, Look, Memory, Helpers, Privacy rows (ui/Deck.kt), Insight headings (ui/Insight.kt), widget studio, connection setup, chat chrome, the floating Pomo panel's field hints and "Thinking..." (ui/PeekPanel.kt:191, 256; overlay/PomoOverlayService.kt:283, 323, 379), "Let me think..." (HomeViewModel.kt:1089) | as listed | Interface text |
| B7 First-run tips | "All apps are one swipe down." (HomeViewModel.kt:349) | HomeViewModel.kt | A how-to instruction. Fixed |

Owner decision on B5: confirmations could carry a live remark after the fixed fact, for example "Moved Maps. To put it back, press Undo." stays and a second live sentence is added only when it has something real to say. I recommend not doing it in v1.5: it adds a model call per tap for little value and it can contradict the fixed fact. If the owner wants it, it fits the same seam with kind ACK_REMARK.

Counts: class A 45, class B about 220. About one in six of the sentences Pomo or the app says to the person is Pomo's own voice.

### 1.3 What is wrong with the current Pomo lines, from the audit

1. `CheckIns.kt` and the agents store finished English text. Text made when the data was real is shown later, sometimes a day later (`LINE_LIFE_MS` 24 hours). The numbers can be stale when the person reads them.
2. Haunt lines pick from a list of three with `seed % 3` (Speech.kt:103). The same three sentences repeat.
3. The only live line is the home greeting, and it knows nothing about behaviour (Pomo.kt:15: time of day and goal only).
4. `AgentRunner.run` rewrites an insight on-device only when a model exists (AgentRunner.kt:49 and `HybridAi.phraseOnDevice`); neither test phone has the model, so every shipped insight on these phones is the stored template.
5. The Pause screen, the panel and the layout suggestion are all plain code strings.

---

## 2. Design: live lines for class A

### 2.1 Principle: function text now, voice when ready

Anything the person needs to act (buttons, the app name, minutes left) shows at once as fixed class B text. Pomo's sentence arrives when the model answers, or not at all. A late or failed line is dropped, never replaced by a canned sentence. This also means the UI never waits on a model.

The only exception is a plain fact line (option a in 2.5), which is built from the real numbers and marked on the chip as `facts`.

### 2.2 The behaviour summary (UsageDigest)

New pure Kotlin object `domain/UsageDigest.kt`, built from `store.events(now - 15 days, now)` through `Sessionizer.build` and `Analytics` (all of which already exist and have tests). No new permission. Fields:

| Field | Meaning | Source |
|---|---|---|
| `todayMin` | Screen time today so far | sessions, `Analytics.daily` |
| `avg7Min` | Average of the 7 full days before today | `Analytics.daily` |
| `deltaPct` | (today at the same clock time vs average at that time) as a rounded percent, or null when under 2 hours of data | `Analytics.hourly` |
| `lateNightMin` | Minutes between 23:00 and 05:00 in the last night, and the last 7 nights count | `Analytics.lateNightMs` |
| `repeat` | Top app with a burst (4 opens within 10 min), opens and window | `Analytics.bursts` |
| `checksToday` | Opens under 60 s, and share of all opens | `AppDay.checks` |
| `longest` | Longest session today: app label and minutes | sessions |
| `top` | Top 3 apps today: label and minutes, with share | `UsageInsight.build` |
| `pickups` | Estimated phone pickups today and the 7 day average. A pickup is the first foreground event after a screen off or a gap of 2 minutes or more. No new event type and no schema change. Marked "about" in text | sessions plus SCREEN_OFF events already ingested |
| `sinceLast` | What changed since the last live line: minutes added, top app changed or not, new late-night time. From a small snapshot in `meta` (`live.snap`) | `store.meta` |
| `partOfDay`, `dayType` | morning, afternoon, evening, late night; weekday or weekend | clock |

Compact text form, key=value, one per line, with a hard cap of 700 characters (about 175 tokens):

```
today=212m usual=140m (+51%)
late=38m after 23:00, nights=3/7
repeat=Maps x6 in 20m
quick_checks=31 of 64 opens
longest=Video 54m
top=Video 80m, Chat 55m, Maps 31m
pickups=about 64 (usual 48)
since_last=+25m, Video still top
```

App labels in the digest come from the launcher's own label list (`labels[pkg]`), never the package name (same rule as `TimeWaste.name`). A label that looks like a package becomes "an app".

Cost: one pass over at most 15 days of events. Run on `Dispatchers.IO`, memoised in memory for 60 seconds and invalidated by `UsageIngestor.ingest`. Under 100 ms for 10,000 events (to be measured in test 3, not assumed).

Token budget for a usage line, using the real persona (`Persona.TEXT` is about 1,750 characters, so about 440 tokens by the project's own 4 characters per token rule; `Persona.MAX_TOKENS` allows 600):

| Part | Tokens (upper bound) |
|---|---|
| Persona | 600 |
| Part of day and day type | 10 |
| Digest | 175 |
| Goal and notes from `Recall.pick(..., ON_DEVICE_ONLY)` (cap 600 characters) | 150 |
| Last 3 lines Pomo said, for no repeats | 90 |
| Task instruction (kind, one sentence, max words, keep numbers exact) | 80 |
| Total | about 1,105 (limit 2,500) |

Output: one sentence, at most 25 words. The call sets `maxOutputTokens` to 96 for lines and 160 for page readings (limit is 256). The steering rule "single turn" holds: one `generateContent`, no chat session, no tools.

### 2.3 Lanes, and exactly what each one sends

| Lane | Model | Allowed inputs | Never | Chip |
|---|---|---|---|---|
| D (device, full) | `ONLY_ON_DEVICE`, never falls back | Persona, digest, goal, notes and facts (Recall ON_DEVICE_ONLY), last lines, event details, app labels | Nothing leaves the phone, by construction | `on phone` from the real `inferenceSource` |
| C (cloud, no usage) | `ONLY_IN_CLOUD`, only when `Job.LINE` is allowed by Remote Config | Persona, part of day, day type, goal text (`Recall CLOUD_POSSIBLE`, goal kind only), the event kind from a closed list, the person's own typed words after they tapped Send, placeholders such as `{app}` and `{min}` | Digest, app names, minutes, counts, notes, facts, earlier Pomo lines (they can hold numbers) | `cloud` from the real `inferenceSource` |
| F (facts) | none | The digest numbers | Anything model made | `facts` (new label, shown like `on phone`) |

Placeholders keep names and numbers on the phone even in the cloud lane. The cloud prompt says "write one sentence and use {app} for the app name and {min} for minutes". The reply is accepted only if every `{...}` in it is from the allowed list; the phone then fills them in locally. The model never sees the real name or number.

`HybridAi` today builds three models (`model` PREFER_ON_DEVICE, `deviceOnly`, `cloudOnly`). The existing `ask` uses PREFER_ON_DEVICE, which on a phone with no model silently goes to the cloud. That is fine for a prompt with only goal text, and unsafe for a digest. So the design adds two small functions and makes the type system carry the rule:

```kotlin
// ai/LiveAi.kt (new). Two prompt types, so a usage prompt cannot be passed to the cloud call.
@JvmInline value class DevicePrompt(val text: String)   // may hold usage
@JvmInline value class CloudPrompt(val text: String)    // built only by CloudPromptBuilder

HybridAi.lineDevice(p: DevicePrompt): AiReply   // ONLY_ON_DEVICE, maxOutputTokens 96
HybridAi.lineCloud(p: CloudPrompt): AiReply     // ONLY_IN_CLOUD, Job.LINE gate, maxOutputTokens 96
```

`CloudPromptBuilder` takes a `CloudContext(partOfDay, dayType, goalText, kind, typed)` and nothing else. It has no parameter that can carry a digest, a label or a number, so a test cannot be fooled by a future edit that forgets a filter (Part 4).

Per kind: lane and what is sent.

| Kind | Replaces | Lane order | Cloud lane sends | Device lane sends |
|---|---|---|---|---|
| GREETING | A1, A1b | D, else C, else silence | part of day, day type, goal | digest, goal, notes, last lines |
| CHECKIN | A11 | D, else F | none | the rule hit facts and digest |
| INSIGHT | A10 | D, else F | none | insight facts and digest |
| LAYOUT | A12 | D, else F | none | moves list and week minutes per app (words only; buttons stay B) |
| PAUSE | A13 | D, else F | none | minutes, limit, opens today, part of day |
| PEEK_CARDS and PEEK_GREETING | A15 | D, else F for the numbers, else silence | none | today minutes, round state, next step, goal |
| GHOST | A9 | D, else F | none | label, last opened month |
| HELPER_REST | A16 | D, else F | none | label, week minutes |
| USAGE_REPLY | A17 | D, else F | none | digest |
| HAUNT_DODGE, HAUNT_OFFER, HAUNT_HAUNTED, HAUNT_RESTING, HAUNT_OPENED, HAUNT_GAVE_UP, HAUNT_ON, HAUNT_OFF | A2 to A8 | D, else C if the owner allows it (2.5), else silence | event kind, tap number, placeholders `{app}`, `{min}`, part of day | label, tap number, opens today, dodges this week |
| PAGE_READING | Part 3 | D, else F | none | digest scoped to the page |
| LIMIT_NOTIF (A14) | background | none, F only | none | none. Runs without a model |

Rule: usage lines are D or F, never C. Event lines about Pomo's own surfaces (haunt taps) can use C because the cloud sees only an event kind, a tap number and placeholders. The owner must confirm that an event kind such as "the person tapped a haunted app a second time" is not "usage data" under the product rule (2.5, decision 2).

Note on lines that mix both. A haunt line on a phone with the model (lane D) may use "opened 9 times today", which is usage data. That is allowed in D because it stays on the phone.

### 2.4 The prompt shape (lane D, check-in example)

```
<Persona.TEXT>
It is late night. Weekday.
Use only these facts. They stay on this phone.
today=212m usual=140m (+51%)
late=38m after 23:00, nights=3/7
top=Video 80m, Chat 55m, Maps 31m
since_last=+25m, Video still top
Goal: Finish the thesis.
Pomo said recently (do not repeat): "Quiet night so far." / "Maps again?"
Moment: check-in about late night use.
Write ONE sentence, 25 words at most, that asks a gentle question. Keep every number exactly. Text only.
```

Rules baked into the instruction: ask, never order (persona already says so); no medical or guilt wording; mention at most one number.

### 2.5 No on-device model on the phone (both test phones)

On these phones lane D always fails with `unavailable` (src/ai/HybridAi.kt:123 to 141, `OnDevice.Unsupported`). Options for usage lines:

| Option | What the person sees | Privacy | Owner decision |
|---|---|---|---|
| (a) Fact line from real numbers | One plain sentence built from the digest, no personality, chip `facts`. Example: "212 min today. Usual is 140." | Fully on the phone | No. Fits the current rules. Note: it is still a sentence frame with numbers filled in. It is not the AI writing it. I call it out so the owner is not surprised |
| (b) Cloud line from non-usage context only | A live sentence from time of day, day type and goal. Cannot mention minutes, apps or habits | Cloud sees time of day, day type, goal (already disclosed in Deck privacy text, domain/Deck.kt:71) | No for greeting. Yes for haunt event lines (decision 2 below) because they are new automatic cloud calls |
| (c) Cloud line from a summary of usage | A live sentence that knows the person's habits, written by the cloud model | Usage digest would leave the phone | Yes. It breaks the product rule "Usage data, notes and facts never leave the phone". Needs the owner to change the rule, a clear opt-in switch with its own consent text, and a Deck privacy text change. I do not choose it and the design does not include it |

Recommendation: (a) for every usage line plus (b) for the home greeting only, and (b) for haunt event lines if the owner agrees. Do not build (c) in v1.5.

What each phone class gets under the recommendation:

| Line | Phone with model | Phone without model, cloud on | Phone without model, offline or cloud paused |
|---|---|---|---|
| Greeting | D with digest | C, time of day and goal | Silence |
| Check-in, insight, pause, panel, ghost, helper, layout, usage reply | D | F (facts) | F (facts) |
| Haunt events | D | C if allowed, else silence | Silence |
| Page reading | D | F | F |

Silence is a valid result. The bubble just does not show an A line and the class B buttons still work.

Owner decisions needed (I did not choose any of these):

1. Option (c): confirm it stays out (recommended), or ask for it as a separate opt-in. It needs a change to `.kiro/steering/product.md` and `domain/Deck.kt` privacy copy.
2. Haunt event lines through the cloud on phones with no model: yes or no. Recommended yes, with the Deck cloud text extended by one sentence ("the kind of moment, such as a second tap on a haunted app, and the time of day"). If no, those phones show silence for A2 to A8.
3. Lock screen and notifications (A14): fixed class B text with numbers only, because no model runs in the background (recommended), or no notification text with numbers at all.
4. Class B5 live remarks: not in v1.5 (recommended).

### 2.6 Caching, rate caps, battery, timeouts

- Generate only when home (or the page, or the panel) is shown. No model call in any worker. `AgentWorker` and `CheckInWorker` keep running but only compute facts; they never hold a sentence.
- Queue stores facts, not text. `domain/CheckIn.kt` `QueuedLine(at, rule, text)` becomes `QueuedLine(at, rule, facts)`. `CheckIns.take` returns the facts and the line is made at say time, so numbers are fresh. Decode must still read old rows (three fields); an old row is rendered as a fact line (F) from its stored text once, then gone.
- One in flight. A single `Mutex` in `LiveAi`. A newer request of the same kind cancels the older one. Different kinds queue behind it, and an expired one is dropped (the `Say` ttl).
- Cache key: kind plus a hash of the digest rounded (minutes to 5, percent to 10) plus the target app. If the key is unchanged inside 20 minutes, reuse the last line. This is what lets a person open and close home ten times without ten calls.
- Per-kind cooldown: GREETING 30 min (already there), CHECKIN and INSIGHT once per rule per 6 hours (reuse `CheckIn.cooledDown`), LAYOUT once a day (reuse `LayoutSuggest.dueToday`), PAGE_READING once per page open and at most once per 5 minutes per page.
- Daily caps in Remote Config with in-code defaults: `live_device_daily_cap` 60, `live_cloud_daily_cap` 20. Counter in `meta` as `live.n.<yyyymmdd>.d` and `.c`. At the cap the lane returns silence or F, never an error line.
- Battery: skip lane D when `PowerManager.isPowerSaveMode` is on, except for something the person asked for (page reading they opened, a typed ask). Skip all live lines when animations are off? No, they are separate settings; do not couple them.
- Timeouts: lane D 8 s (first call loads the model), lane C 8 s, page reading 10 s, using `withTimeout` like `HybridAi.WIDGET_CALL_MS`. A timeout is silence, plus F where the table says F.
- Never blocks the UI: every call is `viewModelScope.launch`, result goes through the existing `say()`. A result is dropped if home was left, the `Say` kind was dismissed, or the person already tapped a button on that prompt. The class B prompt text and buttons are shown before the call starts.
- Staleness: the line keeps the digest hash it was written for. If the digest changed by more than the rounding when the result arrives (for example a new app is in front), drop it.
- Output checks, run on every reply before it is shown:
  1. Length 8 to 160 characters, at most 2 sentences, no line breaks.
  2. Every number in the reply must appear in the facts sent (or be a clock word like "tonight"). This is a rule of the check, not trust in the model. If it fails, lane D falls to F.
  3. Every app label in the reply must be in the digest or the event. Else drop.
  4. Placeholders only from the allowed list, and all filled.
  5. No emoji, no em dash, no arrow, no brand or product names (the copy rules). Replace nothing, drop the line.
  6. No claim to be human or a doctor (persona rule). A small blocklist.
- Last lines memory: the last 10 Pomo A lines (text, kind, time) in `meta` as `live.recent`. Used for "do not repeat", and for `sinceLast`. Added to "Delete everything" (`clearMeta("live.")`) and to the Deck "What is stored now" list. This is usage-derived text, so it must be deletable. It is never sent to the cloud lane.
- Remote Config keys added: `live_on` (kill switch, default true), the two caps above, `live_device_timeout_ms`, `live_cloud_timeout_ms`. All sanitised in `Routing.of`-style parsing, defaults in code, as `AiConfig` does today.
- The chip always shows the real `inferenceSource` for D and C, taken from `sourceOf(...)`. F shows `facts`. Never faked.

### 2.7 Files that change, and who owns them

| Slice | Files | Owner |
|---|---|---|
| S1 digest and facts (pure) | new `domain/UsageDigest.kt`, new `domain/LiveLines.kt` (kinds, lane rules, `CloudPromptBuilder`, `DevicePromptBuilder`, fact lines, checks, placeholder fill), `domain/CheckIn.kt` (queue stores facts) | Worker A |
| S2 wiring | new `ai/LiveAi.kt` (mutex, cache, caps, timeouts, `meta` keys), `ai/HybridAi.kt` (`lineDevice`, `lineCloud`), `ai/AiConfig.kt` (new keys), `data/CheckIns.kt` (no text, facts only), `agents/AgentRunner.kt` (stop storing text), `agents/LayoutPomo.kt` (return facts) | Worker B |
| S3 call sites | `HomeViewModel.kt` (home greeting, haunt events, ghost, offer, layout, check-in take, insight, helper), `domain/Speech.kt` (remove `HauntLines` text, keep `Say`, `Kind`), `ai/Pomo.kt` (remove `localLine`), `ui/Haunted.kt` (`HauntCopy`), `data/Ghosts.kt` (`line`), `domain/Agents.kt` (insights carry facts and a fact line, no hand text beyond F), `domain/TimeWaste.kt` (hits carry facts), `home/LayoutSuggest.kt`, `ui/Pause.kt`, `domain/LimitGate.kt`, `chat/PeekCards.kt`, `overlay/PeekActivity.kt`, `chat/Cards.kt` (usage reply) | Worker C |
| S4 pages | Part 3 files | Worker D |
| S5 privacy copy | `domain/Deck.kt` (cloud and stored lists), `domain/Voice.kt` (CHECKINS_LINE says "Rules only: no cloud, no AI model", must change to say lines are written on the phone when it can), steering product.md only if the owner picks option (c) | Worker C, after owner decisions |

S1 must land first. S2 and S4 can then run in parallel. S3 needs S1 and S2. `HomeViewModel.kt` (73 KB) is a hot file: only Worker C edits it in this item, to avoid merge conflicts.

Facts for the F lane live in `domain/LiveLines.kt` as small functions per kind that take the facts map. They are the only sentence frames left in the Pomo voice area, they are tested to carry no personality, and the doc says so to the owner (option a).

---

## 3. Usage analysis pages

### 3.1 Current state (read from the code)

`ui/Insight.kt` `InsightScreen(vm: LimitsViewModel, onClose)`: header "USAGE INSIGHT", title "Your screen time", a "Worth a look" panel of `TimeWaste` lines (Insight.kt:151 to 154), then one panel per app (up to 20) with "N min today", "N min in 7 days", seven small bars (`Bars`, Insight.kt:196) and Set a limit. Data is `LimitsUi.use: List<UseRow>` built by `UsageInsight.build` (domain/LimitGate.kt, `AppUse(pkg, todayMs, weekMs, dayMs)`). It is reached from the chat usage card "More detail" (chat/Cards.kt:174) and the limits section. It has no hourly view, no patterns, no app detail, no charts beyond the seven bars, and the "Worth a look" text is stored-style TimeWaste text.

### 3.2 Structure

One screen, `UsageScreen`, replacing `InsightScreen` (same entry points, same `onClose`). A top row has three pills: Today, 7 days, Patterns. Tapping an app row opens App detail (a sub-page with Back). Every page starts with a Pomo reading card, then the charts.

Palette (PomoDeck dark, from `ui/Theme.kt`): background `Bg` #040507, cards `Surface1` #0C1017, tiles `Surface2` #141922, text `TextMain` #E8EAED, muted `TextMuted` #8B95A5, actions and the current bar `Green` #05EC8C. `PomoRed` (#D03535) is used only on the small "POMO" tag of the reading card, as on the Pause screen. The blue is used only for a `cloud` chip. No new colours. Text sizes at least 12 sp (Tokens.Type). Touch targets at least 48 dp (`Tokens.MinTouch`).

Pomo reading card: Surface1, 20 dp radius, a small "POMO" tag in `PomoRed`, the live line in Serif 17 sp, the chip bottom right (`on phone`, `facts`, never `cloud` here). While the line is loading the card shows the page numbers' own headline (class B, for example "2 h 12 min today") and the Pomo sentence fades in when ready. If lane D has no model, the card shows an F line (one plain sentence with the numbers) and the chip says `facts`.

### 3.3 Pages

**Today**

- Headline number: total today as "2 h 12 min" in Serif 44 sp, with "Usual by now: 1 h 40" in muted text (same clock time, last 7 days average). If under 2 hours of data today, omit the comparison.
- Hour strip chart: 24 vertical bars, one per hour (data `Analytics.hourly`). Current hour bar in Green. Past hours in `TextMuted` at 60 percent. Future hours are empty `Surface2` stubs. Hours 23 to 5 sit on a slightly lighter `Surface2` band labelled "late night" in 12 sp. Tap and hold a bar shows "9 pm: 42 min" above it (tooltip is a text row, not a popup). Accessibility: one `contentDescription` summarising "Today by hour. Busiest at 9 pm, 42 minutes."
- Top apps today: up to 8 rows. Each row: app glyph (one-colour, as on home), name, minutes (Mono), a horizontal share bar (Green on Surface2), opens count in muted text. Tap opens App detail.
- Small facts row: opens today, quick checks (opens under 60 s), longest session, pickups about N. All from the digest.
- Pomo reading, scoped to the Today digest.

**7 days**

- Seven vertical bars, day letters under them (M T W T F S S), today in Green, others in `TextMuted`. A dashed horizontal line marks the 7 day average (drawn with `Canvas` and a dashed `PathEffect`). Tap a bar selects it and the card under it shows that day's total and top 3 apps.
- Summary row: week total, daily average, and the change against the 7 days before ("12 percent less than the week before"), shown only when 14 days of data exist (retention is 30 days, `agents/Agents.kt:165`, and ingestion starts 7 days back on a fresh install, so on a new install this row is hidden for the first week, with the plain note "Fills in after a week.").
- Top apps this week: rows like Today but with a 7 dot sparkline per app (reuse the existing `Bars` composable, made 7 dp wide).
- Pomo reading scoped to the week digest.

**App detail** (opened from any app row)

- Header: glyph, label, "Today 48 min, this week 5 h 10 min".
- 24 bar hour strip for this app (`Analytics.hourly` with a filter on the package).
- 7 bars for this app (existing data).
- Stats: opens today, quick checks, longest session, average session this week.
- The existing limit row (Set a limit, Change limit, -5 and +5), unchanged logic (`LimitsViewModel.confirmLimit`).
- Button "Haunt it" or "Stop haunting" (existing `SayAction.Haunt` path in the view model; opt-in, same as long-press). No other action.
- Pomo reading scoped to this app: a live line, D or F.

**Patterns**

Four cards in a column, each with one chart and one fact line, each built from the 7 day sessions:

1. Late night: bars for the last 7 nights (minutes between 23:00 and 05:00, `Analytics.lateNightMs` per night), and the app with the most late time in plain text.
2. Repeat opens: the biggest bursts this week (`Analytics.bursts`, 4 or more opens within 10 minutes of one app), as a list "Maps, 6 opens in 20 min, Tue 22:40". Also a total of opens and quick checks per day as a 7 bar chart.
3. Long sessions: the 5 longest sessions this week, with app, minutes and start time, as horizontal bars.
4. Pickups: bars for the last 7 days of estimated pickups and a dashed average line. Marked "about". An exact count needs the screen-interactive event, which Android only reports from version 9 (the app supports version 8 and up). Decision: ship the estimate now (no schema change), add `SCREEN_INTERACTIVE` ingestion later if the owner wants an exact count. A card says "Not enough yet" when there are fewer than 3 days of data.

Pomo reading on this page is one line about the most notable pattern, written from the patterns digest (D or F).

States: no Usage access shows the existing `AccessNote` (class B); loading shows nothing but the page chrome (no spinner text); no data shows the existing "Nothing to show yet. It fills in as you use your phone."

### 3.4 Drawing, no chart library

Three small composables in a new `ui/UsageCharts.kt`, drawn with `Canvas`:

```kotlin
@Composable fun HourStrip(values: LongArray, nowHour: Int?, lateShade: Boolean, modifier: Modifier, describe: String)
@Composable fun DayBars(values: List<Long>, labels: List<String>, selected: Int, averageMs: Long?, onSelect: (Int) -> Unit, modifier: Modifier, describe: String)
@Composable fun ShareBar(fraction: Float, modifier: Modifier)   // Green on Surface2, 8 dp tall, 4 dp radius
```

Rules: bar width from `size.width / count` with a 4 dp gap, minimum bar height 3 dp for non-zero values so small values stay visible, scale to the maximum value shown (so a quiet day does not look empty), values 0 draw a 2 dp base tick. Animations: bars draw in over 250 ms (`Tokens.Motion.CARD_IN`) and are skipped when animations are off (`Motion` values are 0 then, see `ui/Tokens.kt`). Each chart sets `semantics { contentDescription = describe }`.

### 3.5 Data layer

New pure `domain/UsagePages.kt`: `UsagePages.build(sessions, now, zone, labels, roles): PagesData` holding today's hours, per-app hours, 7 day totals, previous 7 days total, bursts, late-night per night, long sessions, pickups per day. It is the same source as `UsageDigest` (the digest is a slim view of `PagesData`), so the reading and the chart can never disagree. New `ui/UsageViewModel.kt` loads sessions once on IO, exposes `StateFlow<UsageUi>`, and requests page readings through `LiveAi` with the page's digest. `LimitsViewModel` keeps the limits and set-limit functions; the `use` and `notes` fields it builds for the old screen can be removed after the new screen is in.

Page reading prompt: Persona plus the digest scoped to the page, "Write ONE or TWO short sentences about this page, 40 words at most, keep numbers exact, ask at most one gentle question". Lane D or F only. Cached per page and digest hash (2.6).

### 3.6 Pomo reading examples (for the tests of tone, not stored text)

- Today: "A busy morning. Video is most of it, about 80 minutes. Want a short walk before lunch?"
- Week: "This week is 12 percent lighter than last. Tuesday stands out. Anything different that day?"
- App: "Maps got opened 6 times in 20 minutes tonight. Looking for something in particular?"
- Patterns: "Three late nights this week, mostly chat. Want to set a wind-down time?"

These are examples of the intended voice. They are not shipped as strings.

---

## 4. File owners, slices, tests

### 4.1 Slices and order

1. S1 (pure): `domain/UsageDigest.kt`, `domain/LiveLines.kt`, `domain/UsagePages.kt`, `domain/CheckIn.kt` change. No Android types. Lands first.
2. S2 (wiring): `ai/LiveAi.kt`, `ai/HybridAi.kt`, `ai/AiConfig.kt`, workers and stores (`data/CheckIns.kt`, `agents/AgentRunner.kt`, `agents/LayoutPomo.kt`).
3. S3 (call sites and copy removal): the list in 2.7. Single owner for `HomeViewModel.kt`.
4. S4 (pages): `ui/UsageScreen.kt`, `ui/UsageCharts.kt`, `ui/UsageViewModel.kt`, entry points in `ui/HomeScreen.kt` and `chat/Cards.kt` ("More detail" stays), removal of `ui/Insight.kt` after the new screen covers the limits UI.
5. S5 (privacy copy): after the owner answers 2.5.

S2 and S4 run in parallel after S1. S3 starts after S2's interface is merged (the interface is two functions and `LiveAi.request(kind, facts)`).

### 4.2 Unit tests (JVM, no device)

1. `UsageDigestTest`: fixed events produce exact today, usual, late night, repeat, longest, top 3, pickups; empty store gives an empty digest; a day with a midnight crossing splits correctly; labels that look like package names become "an app".
2. `DigestTextTest`: the text form never exceeds 700 characters even with 50 apps and long labels; stable order.
3. `DigestCostTest`: 10,000 events build in under 100 ms on the JVM (a guard, not a benchmark).
4. `LiveLinesChecksTest`: output checks 1 to 6 in 2.6, each with a passing and a failing reply (extra number, unknown app, unfilled placeholder, emoji, em dash, arrow, brand word, "I am a doctor").
5. `PlaceholderTest`: cloud reply with `{app}` and `{min}` fills from phone values; unknown placeholder rejects.
6. `CloudPromptPrivacyTest` (the important one): build every `CloudPrompt` kind with a context object next to a canary digest (app labels "CanaryApp", minutes 4242, a note "canary note", a past Pomo line "canary line"). The prompt text must contain none of those strings and no digit run other than the part of day. Also assert `CloudPromptBuilder` has no parameter of type `UsageDigest` (reflection on the constructor and function signatures).
7. `LanePolicyTest`: a table test over every `LineKind`: usage kinds resolve to lane D or F only and never C; the haunt kinds resolve to C only when the cloud flag is set; with `live_on` false every kind resolves to silence or F.
8. `PromptBudgetTest`: for each kind, the built device prompt with the largest digest and the largest `Recall` is under 2,500 tokens by `Persona.tokens`, and `maxOutputTokens` is at most 256.
9. `LiveAiGateTest` (with a fake model): one in flight, newer of the same kind cancels the older, daily cap returns silence, cache hit inside 20 minutes does not call the model, timeout returns silence plus F where listed, a reply after the Say was dismissed is dropped.
10. `CheckInFactsTest`: queue encode and decode with facts, old three-field rows still decode, a stored row older than 24 hours is dropped, no sentence text in the queue.
11. `WorkerNoModelTest`: the check-in and agent workers never reference `HybridAi` (source scan like the existing copy scans in `WidgetBuildTest`).
12. `FactLineTest`: every F line contains the exact numbers, no first person, no question, no exclamation.
13. `UsagePagesTest`: hour strip sums equal the day total, week bars sum equals week total, previous-week change, bursts, pickups, a day with no data.
14. `CopyAuditTest`: scan `src` for string literals in the Pomo voice folders listed in 1.1 (the file and line set above); fail if a new sentence-like literal appears in a class A location without an allowlist entry for class B. This keeps the audit true after the change. Also scan the new code for em dashes and arrows.
15. `ChartMathTest`: bar heights scale to the max, minimum height for non-zero, zero draws a tick, average line position.
16. Update `PomoPromptTest`, `AgentsTest`, `SpeechQueueTest`, `CheckInTest`, `LayoutSuggestTest` for the removed templates.

### 4.3 Emulator and phone checks

Emulator `qa_pomo` (no on-device model): bounded waits, one capture each, as the project lessons say (single wait, then one screenshot; if still loading, stop and report).

1. Phone without the model, cloud paused (Remote Config `cloud_jobs=none`): home shows the greeting as silence, not a canned line. Check-in shows an F line with the right numbers and chip `facts`.
2. Cloud on, no model: greeting appears from the cloud with chip `cloud`; take the request log and check the prompt text has only part of day, day type and goal (debug log of the prompt, release logs only codes).
3. Haunt: tap a haunted app twice and three times. The motion runs at once; the Pomo line arrives within 3 s or not at all; the Open anyway button is there at once on the resting prompt. With cloud off and no model, no line, no crash.
4. Pause screen: the headline area shows the fixed minutes line at once; the Pomo sentence fades in or does not appear; Open anyway works in every case.
5. Airplane mode: no line, no error toast, buttons work.
6. Seed usage: install a debug build with a seeded `usage.db` (the existing seed used for QA), open each page. Check that the Today headline equals the sum of the hour strip, the 7 day total equals the sum of the bars, tapping a bar changes the day card, tapping an app opens App detail, the limit row still sets a limit, Patterns shows 4 cards.
7. Empty state with Usage access off: the access note, no chart.
8. Text size at 200 percent and the smallest and largest display sizes: no clipped text, bar labels readable.
9. Animations off in system settings: charts appear without drawing animation.
10. Delete everything: `live.recent` and `live.snap` are gone, the cache is empty, Deck "What is stored now" shows no live lines.
11. Rate cap: set `live_device_daily_cap` to 1 (debug override), the second line is silence, no error.
12. Real phone with no model: repeat 1, 2 and 6 once. Taps from adb are blocked on the real test phone by the system for scripted input (see done notes), so those checks are run by the owner or with the person tapping.

Real device with the on-device model: not available on either test phone. Lane D, the real `inferenceSource` chip `on phone`, the 8 s first-call load and the output checks on real model text are unverified until a phone with the model is found. The spec says so; the done note for the build must too.

### 4.4 Risks and limits

- Lane D has never run on a real model in this project (T1 note: "Downloading and Busy lines were never seen on a device"). Everything about quality of the live voice is untested. Expect the numeric check (2.6 item 2) to reject some replies, which is the intended safe fallback.
- Option (a) fact lines are still sentence frames, so strictly the owner's wording "never prewritten" cannot be met on a phone with no model unless the owner accepts silence or option (c). This is stated to the owner here, not hidden.
- Silence where there was always a line may feel like a quiet Pomo on the two test phones. The haunt visuals and buttons carry the moment. If it feels empty, the first thing to relax is decision 2 (cloud for haunt event lines).
- The pickup number is an estimate from foreground events, not Android's own count. It is labelled "about".
- App labels go into prompts only on the phone. If the owner ever enables lane C for more than event kinds, the placeholder rule must be kept.
- Remote Config values apply from the next model build (`AiConfig` note), so a cap change can take until the next app start.
- Not checked: the exact on-device token count (the 4 characters per token estimate is the project's own), the real latency of the first on-device call, battery cost of lane D, and the Compose chart cost on a low-end phone with 24 bars plus 8 sparklines.

Skipped and unchecked in this spec: no code or build was run, the line counts for class B screens are approximate, and no device was touched.
