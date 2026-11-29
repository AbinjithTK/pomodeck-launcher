# Haunted apps: design

- `domain/Haunt.kt`: `HauntTracker`, a pure state machine. `tap(pkg, now)` returns `Dodge(n)`, `Open` or `Resting(msLeft)`. Defaults: 2 dodges, 8 s window, 20 min rest. `opened` starts a rest when the app opens another way. `wake` ends it. `expire` returns runs that timed out, which are logged as "changed their mind".
- `ui/Haunted.kt`: `HauntedTile` draws the shimmer and runs the dodge and shiver animations. It takes the tap result from the tracker and reports long-press.
- `domain/Store.kt`: `UsageStore.haunted()`, `setHaunted`, `addDodge` and `dodges`. Kept in the on-phone SQLite database. No network method exists on the store.
- `domain/Speech.kt`: `HauntLines` has the short dodge and resting lines. `SpeechQueue` shows one line at a time.
- Agents: `HauntEffectAgent` counts how often a dodge changed the user's mind in a week and tells them.
- Deck: Look page "Turn off all haunting" (`LookPrefs.hauntingOff()`). "Delete everything on this phone" clears haunted apps and dodges.
