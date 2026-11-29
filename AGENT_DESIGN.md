# PomoDeck Launcher — assistant, memory and long tasks

Status: draft, 2026-11-27. Same product on every phone; the on-device model is the default worker, the cloud is the fallback and the heavy lifter.

## 1. What the on-device model is good and bad at
Facts from the Firebase AI Logic and ML Kit docs (Android unless noted):
- Single turn only. No multi-turn chat on device.
- Input under ~4,000 tokens. Keep every on-device prompt under ~2,500 to leave room for output.
- Structured output (JSON schema, enums) works on device.
- One image plus text works on device (Android, Web). Text only on iOS.
- No tools or function calling on device (Android, Web). iOS allows custom function calling.
- Per-app quota in AICore. Latency is hundreds of ms to a few seconds.
- To verify: whether AICore inference is allowed while the app is in the background. Assume foreground only.

Design rule that follows: **the app is the agent, the model is a function.** Every on-device call is one small, single-turn, structured job. Loops, memory, scheduling and tool use live in Kotlin code, not in the model.

## 2. Feature split
| Feature | Where | Why |
|---|---|---|
| Ask box: plain words to one action (remind, call, open, timer, note, search) | phone | short, private, must work offline; enum + slots schema |
| Capture: a thought becomes a note, task or dated reminder | phone | private; extract `{type, text, date?}` |
| Ask about a photo (notice, bill, letter) | phone (Android/Web) | private; one image |
| Draft or shorten a short message | phone | short text |
| "For right now" apps and the Next up line | phone, cached | runs on goal or time change, never on every home press |
| Daily digest (3 lines from today's memory) | phone | fits in budget after retrieval |
| Ghost apps line (Kiroween) | phone | usage data never leaves the phone |
| Goal to plan (multi-day, multi-step) | cloud | needs reasoning and longer output |
| Follow-up questions on an answer (chat) | cloud | multi-turn |
| Weekly review | cloud | aggregates only, no app names unless opted in |
| Long documents, web lookup | cloud | over the token limit / needs tools |

Routing (`HybridRouter.kt`):
1. Task type marked cloud-only → cloud.
2. Estimated input > Remote Config `ondevice_max_tokens` (start 2,500) → cloud.
3. Otherwise `PREFER_ON_DEVICE`. On a phone without Nano the SDK sends it to the cloud automatically.
4. Offline and needs cloud → queue the job, show "waiting for internet", run it when back online.
5. On-device answer fails schema validation → retry once → cloud if online.

The UI is identical for both paths. The chip shows which model actually answered.

## 3. Memory (bounded, like Hermes, but on the phone)
Stored in Room on the device. Firestore sync is opt-in and only for goals and plans.

| Layer | Contents | Size cap | Written by |
|---|---|---|---|
| Profile | short facts: "exam Friday", "focus mornings", "mum = contact X" | 50 facts | capture extraction (phone), user edits |
| Journal | one line per event: block done, reminder set, app ghosted | 30 days, then compressed | app code |
| Daily summaries | 3 lines per day | 60 days | phone, nightly |
| Routines ("skills") | repeated patterns the user approved: "Sunday evening: plan the week" | 20 | app code detects, phone names it, user approves |

Retrieval: SQLite full-text search plus recency, top 5 items, about 600 tokens, added to the prompt. No embeddings needed.

The user can see and delete every memory in one screen ("What PomoDeck remembers"). Nothing is remembered silently that the user can't remove.

## 4. Long-running tasks (the agent loop)
A **Task** is a goal with steps, stored in Room:
`Task{id, goal, status, steps[], nextCheckAt}` and `Step{kind, payload, status, result}`.

Step kinds:
- `app_action` — open app, set reminder, start timer, draft message. Done by code through Android intents. Anything that sends or deletes needs a tap to confirm.
- `think_small` — one single-turn on-device call (summarise, classify, draft).
- `think_big` — one cloud call (plan, re-plan, review).
- `wait_until` — time or condition ("after block 2", "tomorrow 9:00").

Runner (`TaskRunner.kt`):
- WorkManager wakes the runner at `nextCheckAt`.
- `think_big` and `app_action` steps can run in the background.
- `think_small` steps run while the launcher is on screen. A launcher is on screen many times a day, so the phone does its thinking while you look at the home screen.
- Progress shows up as the Next up card, never as a chat window.

Example: "Prepare for Friday's exam"
1. `think_big`: make a 3-day plan (cloud).
2. `wait_until` 9:00 each day → Next up card "Start block 1".
3. After each block, `think_small`: one-line check-in (phone).
4. Evening, `think_small`: daily digest into memory (phone).
5. Thursday night, `think_big`: re-plan from what got done (cloud).

## 5. Learning loop (small version)
- Code counts repeats (same ask phrase, same app at the same hour, same capture type).
- After 3 repeats, the phone writes a one-line suggestion: "Every weekday at 9 you open Reader. Put it up front at 9?"
- The user taps Yes or No once. Yes becomes a Routine. No is never asked again.

## 6. Build order (3 days)
1. Launcher shell, app grid, ask box UI, A2UI card slot.
2. AI Logic + App Check + HybridRouter + chip. Ask-box intents on device.
3. Memory (Room, profile + journal), capture extraction, retrieval.
4. Task + TaskRunner with the exam example end to end.
5. Small Chrome page sharing goals via Firestore (shows on-device on the PC).
6. Polish, video.

Cut first if late: learning loop, weekly review, daily summaries.


## 7. Personality: Pomo, a companion with a steady character
The phone gets one consistent character, Pomo (PomoDeck's existing mascot). It has a personality, but it never claims to be a human, a doctor or a therapist.

Character sheet, kept in Remote Config and sent with every prompt (about 120 tokens):
- Warm, brief, a little playful. Talks like a friend who respects your time.
- One or two sentences, never more. No lectures, no guilt, no streak pressure.
- Notices things and asks; doesn't order. "Long morning. Water break?" not "Drink water."
- Remembers what you told it (profile memory) and refers back to it.
- Quiet when you're busy: speaks only on a real trigger, at most a few times a day, and never during Focus unless asked.

### Speed budget on device
| Job | Output | Target | How |
|---|---|---|---|
| Pomo line on the home screen | ≤ 25 words | feels instant | made ahead, cached, shown on unlock |
| Ask box action | small JSON | under ~1.5 s | structured output, streaming the label |
| Capture to memory | small JSON | runs after you close the box | background-on-screen queue |
| Daily digest | 3 lines | not waited on | made while the home screen is idle |
Rule: the user never waits on Pomo. Lines are prepared ahead (on unlock, on charge, on time change) and the newest one is shown.

### Well-being and goals: signals, all on the phone, all opt-in
| Signal | Source | Example line |
|---|---|---|
| Time and calendar | system, Calendar permission | "Exam in 2 days. Chapter 4 tonight?" |
| Screen time, unlock count | Usage access permission | "Third hour of video. Want a 5-minute walk?" |
| Late-night phone use | screen on after your wind-down time | "It's 1 AM. Tomorrow's first block is 9." |
| Steps, sleep (if shared) | Health Connect | "Short night. Go easy this morning." |
| Interests | what you capture and ask about | "You saved two lectures on Bernoulli. Watch one now?" |
| Progress on goals | task runner | "Two blocks done. Good pace." |

Safety: Pomo gives everyday nudges only. Anything about health, mood crises or self-harm gets a short caring reply and points to real help (local helpline), never advice from the model. All signals are processed on the phone and none are sent to the cloud.
