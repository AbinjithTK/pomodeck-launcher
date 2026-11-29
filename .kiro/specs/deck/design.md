# Deck: design

- `ui/Deck.kt`: full-screen Compose page with a floating pill nav (Helpers, Look, Memory, Privacy).
- `domain/Helpers.kt`: `Helper`, `HelperAction` (SAY, CARD, ASK_REST), `Helpers.nextFire`, `nextWake`, `check`, `sentence`, `Days`. Time maths uses `java.time` with the phone zone, so daylight saving is handled.
- `domain/Look.kt`: `LookPrefs` saved in the meta table, with safe defaults for missing or bad values and `hauntingOff()`.
- `domain/Deck.kt`: `MemoryView` (groups, edit and forget rules), `DataCounts`, `PrivacyCopy`, `DeleteAll`, `LearnSwitch`.
- `domain/Schema.kt`: database v3 adds the `helpers` table. `Schema.upgrade(old, new)` only creates tables.
- Scheduling: the view model sleeps until the next rule time while the app is alive, and every time home is shown it checks rules that passed since they last fired. There is no background job, because a bubble can only show on home.
- Type and texture: Instrument Serif (clock, Deck headings), Mona Sans (body), JetBrains Mono (chips, labels), all open fonts. The background is near black with a faint light and a static noise tile drawn once.
