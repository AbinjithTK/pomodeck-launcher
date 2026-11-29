# Peek panel: design

Full detail: `docs/design/v14-spec.md`.

- Host: `overlay/PeekActivity.kt`, translucent, `singleInstance`, no recents entry, started by `PomoOverlayService` on tap. On home the same `ui/PeekPanel.kt` composable is a layer in `MainActivity`.
- Cards are Kotlin builders in `chat/PeekCards.kt` using `CardBuilder`, drawn by the existing card renderer. A model may only reword one line, and `domain/PeekCopy.kt` checks it, else the rules text shows.
- `domain/PeekRank.kt`: `rank` and `mayPush`, pure, no Android types.
- Layout: panel 88% of width, max 360dp, max 70% of height, `Surface1`, cards and ask field `Surface2`, radius 16dp, 52% black scrim.
- Motion in `PeekMotion`: in 300ms emphasized-decelerate, out 200ms emphasized-accelerate, scrim 200ms linear, cards 250ms with 50ms stagger. All zero when animations are off.
- Ask line: `ChatViewModel.quickAsk`, then `Catch.split` for messy lines (S2).
- App underneath: `data/ForegroundApp.kt` reads the last resumed package once on open. Meta `peek.fg.on`, default off.
- Cards: focus, calm, catch, app, pause alternatives, pick one, recap, wind-down.
- Slices: S1 shell and first cards, S2 catch and app card, S3 pause and pick, S4 recap, wind-down, polish.
- Shortcut: a timer or reminder is a clock app alarm or timer with a Confirm card. Upgrade only if in-app timers are wanted.
