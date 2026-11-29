# Memory and learning loop: done

Item: Android DB v2 and Pomo memory with learning loop. Spec: seed plus docs/review/plan-review-r1.md points 1-6, 21-22.

## Built
- `SqliteUsageStore` is now database version 2. `onUpgrade` runs `CREATE TABLE IF NOT EXISTS memories` for old < 2 and touches nothing else. Later versions add their own step.
- `memories` table: id, kind (fact|goal|note|works), text, source (told|learned), sensitivity (CLOUD_OK|DEVICE_ONLY), weight, created, updated.
- `domain/MemoryStore.kt`: separate `MemoryStore` interface, `InMemoryMemoryStore` test double, `MemoryMigration`. `UsageStore` and `InMemoryStore` are unchanged.
- `data/Memory.kt` no longer uses SharedPreferences for storage. The `Memory` facade (goal, setGoal, addNote, noteCount) keeps every caller working on the store. `LegacyMemory.importOnce` copies the old goal and notes once (guarded by meta `memories_imported`), then clears the prefs.
- Learning loop (`domain/Recall.kt`, `Learning`): accept and dismiss become "works" memories (weight +1 or -1, clamped to +-5). Call sites in `HomeViewModel`: insight bubble (Haunt it / Got it = accept, Not now / dismiss = dismiss) and the long-press "Haunt it?" offer. `Orchestrator` ranks by `score + 0.1 * weight` using `AgentContext.memory`, which `AgentRunner` passes.
- Recall (`Recall.pick`): top relevant memories, header plus up to 8 lines, hard cap 600 characters. `CLOUD_POSSIBLE` returns goal text only. `ON_DEVICE_ONLY` also returns facts and notes. Works memories are never put in prompts.
- Wired: `Pomo.lineFor` and `Pomo.askPrompt` (cloud-capable, goal only, called from `HomeViewModel`), `Pomo.rephrasePrompt` via `HybridAi.phraseOnDevice` (on-device only, called from `AgentRunner`).
- `LocalParser`: `remember: ...` (also `remember that ...`) saves a fact, `forget ...` removes matching told memories ("forget goal" removes the goal), `goal:` and `note:` now write to the store. Forget never removes learned items.

## Tests
55 unit tests pass (43 before, 12 new): memory store, forget, import, weights, ranking, cloud privacy filter (also through the built prompts), on-device recall, 600-character cap with 8 long memories, parser commands.

## Phone (Redmi Note 8 Pro)
- Before: v1 database, 9768 events, `user_version` 1 (pulled with run-as).
- `adb install -r` over the existing install: Success. Launch: Status ok, cold start 3.0 s, MainActivity resumed.
- After: `user_version` 2, `memories` table exists, 9768 events kept, meta `memories_imported` = 1. No FATAL or AndroidRuntime lines in logcat after launch.
- The old install had no goal or notes, so the prefs import copied nothing on this phone. The haunted table was empty before and after, so haunted-app preservation is shown only by the other tables surviving untouched.

## Not verified
- Taps (MIUI blocks adb input): typing `remember:`/`forget`, the accept and dismiss buttons, and the memory rows they write. Owner checklist: send "remember: I like tea", then "forget tea"; long-press an app, tap Haunt it, and check a works row appears.
- Prefs import with real old data (only unit-tested).
- No screenshot taken.
- Memory rows are not shown in any screen yet (Privacy screen and "delete all" belong to item 2; `MemoryStore.clearAll` exists but has no UI caller yet).
- Cloud answers were not checked to confirm they omit notes on the wire; only the prompt text is tested.

## Commit
7367b5b on the current branch (doc added in the same commit).

