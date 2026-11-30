# v1.6 X0 done: shared prep

## Changed
- `domain/Deck.kt`: `DeleteAll.META_PREFIXES` = launch. peek. live. ob. w. chat. tidy. haunt.; `run` calls `clearMeta` on each. Later slices add a prefix to that one list.
- `HomeViewModel.deleteAll`: no longer calls `clearMeta("w.")` itself (one call site change). `WidgetBuilds.cancelAll` still runs, now after the prefix wipe instead of before it. Not run on a device.
- `DELETE_WARNING` now also names widgets, connections and keys, and tidy history.
- New `DeleteAllTest` (2 tests): plants a key under each prefix, checks all are gone, `checkin.enabled` stays, hidden apps are cleared, and the layout order survives. Second test checks the warning words.
- New `docs/design/v16-glossary.md`: six section names, use/avoid words, "haunt" kept for the long-press action and run-away apps, "cloud" only on the source chip, avoid list for `CopyLintTest`.

## On purpose
The app order in the layout table survives Delete everything (only the hidden-apps key is removed), as before.

## Tests
`testDebugUnitTest`: 640 run, 0 failed, 0 skipped (638 before plus 2 new).

## Uncommitted files found at start (not touched, not staged)
- `android/.../ui/HomeScreen.kt`: one line in `Dock`. `tint = Green` removed from the dock `AppTile` call. This is the stray edit noted in an earlier worker report (it also compiled into the Redmi build). It changes dock icon colour from green to the default tint. The conductor decides to commit or revert it.
- `docs/design/home-v13-brief.md`: about 141 lines added, 42 removed (a rewrite of the brief). Not read in detail.
- Many untracked docs and `.kiro/skills`; also `LiveLines.kt` at the repo root, which looks misplaced.
