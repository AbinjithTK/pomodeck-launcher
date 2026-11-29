# Local agents: design

- `domain/Store.kt`: `UsageStore` interface (events, dodges, haunted, insights, meta, prune, wipe) and `InMemoryStore` for tests. `data/SqliteUsageStore.kt` is the phone version. `data/UsageIngestor.kt` copies usage events in when Usage Access is on.
- `domain/Sessionizer.kt`: `Sessionizer.build(events, now)` with `MERGE_GAP_MS` 5 s and `MAX_SESSION_MS` 4 h.
- `domain/Analytics.kt`: `daily`, `hourly`, `bursts`, `lateNightMs`, `longestFocusMs`, and `RoleModel` (an app's role; the user's choice wins over Android's category).
- `domain/Agents.kt`: `Agent` interface, `AgentContext` (store, clock, zone, roles, labels, ghost count, wind-down hour, memory). Agents: `CheckingHabitAgent`, `LateNightAgent`, `PeakDistractionAgent`, `FocusProgressAgent`, `HauntEffectAgent`, `GhostsAgent`.
- `Orchestrator.run`: runs every agent in a try block, applies the 3 day cooldown, keeps the best per key, ranks by score plus 0.1 times the learned weight, optionally rephrases, saves, prunes events older than 30 days.
- `agents/AgentRunner.kt`: runs the orchestrator when home is shown. Rewording goes through `HybridAi.phraseOnDevice`, which uses `ONLY_ON_DEVICE` and returns nothing if the answer did not come from the phone.
- Insights reach the user through Pomo's bubble. Accept and dismiss feed the memory loop (see pomo-memory).
