# Limits done (opt-in app limits, pause screen, insight)

Item it_f7346fa9. Code commits: a7decb6 (main work) and the follow-up named below, both on main, not pushed.

## Built
- `domain/LimitGate.kt`: pure `LimitGate.decide/check` (Allow or Pause). Under, disabled, no limit, no Usage Access: Allow. Any exception: Allow. Also `LimitCopy` (pause line, notification text, "Pomo check-in" public text), `LimitNotice` (one check-in per app per day, remembered in usage.db meta) and `UsageInsight` (today + 7 days per app from sessions).
- `data/LimitCheck.kt`: Android side. Today's minutes from `queryAndAggregateUsageStats` (only read when a limit is enabled and access is on). `LimitNotifier` runs the existing `UsageIngestor.ingest`, then posts at most one low-priority notification per app per day, VISIBILITY_PRIVATE with public version "Pomo check-in". Only when notifications were already opted in (`TaskNotifier.canNotify`). Triggered from `MainActivity.onResume` and from the overlay service on screen-on, throttled to once a minute. No polling, no AccessibilityService, no manifest change.
- `ui/Pause.kt`: calm pause screen. One Pomo line that asks, minutes today, big "Open anyway" (always opens the app), smaller "Not now" (back to home). No counter, no lock, no animation so reduced motion needs no case.
- `HomeViewModel.launch()` only: stub replaced by `LimitCheck.check`; on Pause it calls `onPause` (set by MainActivity), and with no handler it opens the app.
- `ui/Insight.kt` + `ui/LimitsViewModel.kt`: Usage insight screen (time-waste hits in plain words, per app today / 7 days with bars, "Set a limit" with an inline confirm showing the same title and detail text as the chat Confirm card). Deck Helpers page gets an "App limits" list (on/off switch, minutes - and +, Remove) and a "Usage insight" button. Reachable from the usage_summary chat card ("More detail").
- Chat: `set_limit` card now shows "Turn on Usage access" only when access is off (first limit). Usage Access is not asked anywhere else.

## Tests
235 unit tests pass, 0 failures (212 before, 15 new in `domain/LimitsTest.kt`: gate under / at / over / disabled / no limit / no access, usage not read when it cannot matter, never throws, one notice per app per day, insight math from fixture events, cards). The 8 extra beyond 227 come from other uncommitted work in the tree.

## Verified
- Redmi (debug, install -r): usage.db user_version 6 before and after, events 10953 to 10976, no FATAL in crash buffer. Not tapped (MIUI blocks adb taps, privacy rule: no screenshots off the launcher).
- Emulator qa_pomo (-gpu host, usage access granted with appops): chat "limit YouTube to 1 min" gave the Confirm card, Set limit gave the limit card with toggle. YouTube was used about 80 s, then tapped on home: pause screen appeared ("2 minutes of YouTube today"). Open anyway opened YouTube (topResumedActivity = YouTube). Second time Not now returned to home (topResumedActivity = launcher). Deck shows the limits list; Usage insight opened with time-waste lines, per-app rows and bars. Screenshots in `docs/work/limits/` (s6, s7, s10, d2, i2).

## Not verified
- The notification path (not posted on a device; needs opt-in notifications and a real limit crossing). Unit-tested for the once-per-day rule only.
- Screen-on trigger from the overlay service, the "Turn on Usage access" button, tapping Set a limit in the insight screen, the + / - / Remove buttons, "More detail" in the chat card.
- Pause screen on the Redmi, MIUI behaviour.
- Insight shows "0 min today" right after midnight (day rolls over); one time-waste line names a launcher package id because it is not in the launchable label list (existing TimeWaste label fallback).
- The inline confirm in Insight is a separate small UI with the same wording, not the chat ChatCore path.