# App limits: design

- `domain/LimitGate.kt`: pure decision (Allow or Pause), `LimitCopy`, once-a-day notice rule, `UsageInsight`.
- `data/LimitCheck.kt`: reads today's minutes only when a limit is on and access is granted. `LimitNotifier` posts the reminder.
- `ui/Pause.kt`: the pause screen. `ui/Insight.kt` and `ui/LimitsViewModel.kt`: usage insight and the Deck limits list.
- `domain/TimeWaste.kt`: time-waste lines for the insight. Home launchers are skipped by a package-name check (shortcut: a name check, not a real home-app lookup).