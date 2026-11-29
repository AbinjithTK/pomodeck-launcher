# Pomo memory: design

- `domain/MemoryStore.kt`: `MemoryStore` interface, `InMemoryMemoryStore` for tests, `MemoryMigration`. Separate from `UsageStore`.
- `data/Memory.kt`: `Memory` facade (goal, setGoal, addNote, noteCount) over the store, and `LegacyMemory.importOnce` (guarded by meta `memories_imported`).
- `data/SqliteUsageStore.kt`: `memories` table (id, kind, text, source, sensitivity, weight, created, updated).
- `domain/Recall.kt`: `Recall.pick(memories, text, route)` with routes `CLOUD_POSSIBLE` and `ON_DEVICE_ONLY`, and `Learning` (accept and dismiss weights).
- `ai/Pomo.kt`: `lineFor`, `askPrompt` (cloud capable, goal text only) and `rephrasePrompt` (on phone only).
- `actions/Actions.kt`: `LocalParser` handles `remember`, `forget`, `goal:` and `note:` offline, before any model.
- `HomeViewModel`: insight bubble buttons and the long-press haunt offer write the "works" memories.
- The Deck Memory page shows the memories (see deck).
