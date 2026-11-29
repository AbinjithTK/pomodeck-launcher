# Agents 2: quiet check-ins, time-waste rules, Pomo persona

Code commit: 8e84c45 (android/ only, not pushed).

## Tests
169 unit tests, 0 failures (`testDebugUnitTest`). 13 new: `CheckInTest` (12) and `PomoPromptTest` (1).

## Redmi (debug build, `adb install -r`, all adb calls under a 60 s timeout)
- Before: usage.db user_version 5, 10323 events.
- After: user_version 5, 10333 events (the 10 extra are new usage read on launch; nothing lost).
- No schema change, so no onUpgrade. Check-in state lives in `meta` keys only.
- No FATAL or AndroidRuntime in logcat after launch. MainActivity resumed.

## What exists
Background check-ins (`data/CheckIns.kt`, WorkManager periodic, every 3 hours):
- Rules only. No AI model runs in the background. Nothing leaves the phone.
- Constraint: battery not low.
- Skips when the Deck switch is off, when Usage Access is not granted, or at the daily cap.
- Daily cap: 4 runs a day (`CheckIn.DAILY_CAP`), stored as `checkin.runs` = "date:count".
- One new line per run at most. Each rule has a 6 hour cooldown (`checkin.last.<rule>`).
- Queue: at most 3 lines, one per rule, dropped after 24 hours (`checkin.queue`).
- Lines are said in the speech bubble the next time home is shown (with a "Got it" button, chip "on phone").
- A notification is posted only when notifications were already opted in (`TaskNotifier.canNotify`).

Time-waste rules (`domain/TimeWaste.kt`, pure functions, tested):
- Late night scroll: 20+ minutes in one app between 23:00 and 05:00 in the last 3 hours.
- Repeated reopening: 4+ opens of one app, each within 10 minutes of the last, in the last hour.
- Long unbroken session: one session of 45+ minutes that started in the last 3 hours.
- Heavy day: today at least 1.5x the average of the earlier 7 days and 45+ minutes more, needs 3+ earlier days.
- Focus and essential apps are never flagged. Every line is one warm sentence that ends in a question.

Pomo persona (`domain/Persona.kt`): one text used by the home line, typed ask, rephrase, and both Working on prompts.
- Estimate: 345 tokens (characters / 4), limit 600. Tested.
- Whole prompts tested under 2,500 tokens at maximum input sizes.
- Cloud prompts still hold persona + question + goal text only. No usage data, no memories other than goal text.

Deck: "Quiet check-ins" switch on the Privacy page under Pomo switches. Default on (rules only, no cloud). Turning it off also empties the queue.

## NOT verified
- Taps: MIUI blocks adb input, so the Deck switch and the bubble line were not tapped or seen.
- A real worker run on the phone. The periodic job is registered with WorkManager (a WorkManager SystemJobService job is listed), but I did not see a run fire, so I did not see a line queued or said. Usage Access state on the Redmi was not checked.
- The notification path.
- Thresholds (20 and 45 minutes, 1.5x, 4 opens) are my defaults, not tuned on real days.
- Token figures are a characters / 4 estimate, not a real tokenizer count.
- Floating Pomo has no speech surface, so queued lines show only when home is shown.
- A line queued at 23:50 may be said the next morning with "tonight" in it (lines live 24 hours).
