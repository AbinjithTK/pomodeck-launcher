# Home v1.3 done (bigger stylized home, labels, glyphs, ghost avatar)

Commit 5e650f4 on main (not pushed). Item it_f112e067. Brief: `docs/design/home-v13-brief.md`.

## Built
- Tiles: plate 60dp, radius 21dp, cell 108dp, spring press. Every app tile and dock icon has a 12sp, one line, ellipsis label (`TileLabel`, `TileText` in Look.kt). Dock places are 64 x 88dp and the same in edit mode, so nothing moves on entering edit mode.
- Hero: 82sp serif clock and a mono date line with a green dot (156dp).
- Quick buttons (Search, Deck, Ask Pomo): new `ui/Glyphs.kt`, one stroke style, glyph plus label in each pill (EssentialsBar in EditMode.kt).
- Haunt: the run-back is gone. `RunAway` now runs the real icon past 2 to 3 cells, turns it into the ghost, and drifts it into a neighbour cell (1.6 s, no shake). The neighbour is drawn in the ghost's real cell. Spot saved once in `haunt_spot` (`data/HauntSpots.kt`, `HauntSpots` in domain/Haunt.kt), read only when drawing. Max 3 per page, a spot that no longer fits (other page, not next to the real cell, grid shorter) falls back to the real cell. Tap on a haunted app with no valid spot picks one and runs. Three taps open (tracker unchanged). Long-press offers Stop haunting (existing Pomo line), which clears the spot. Edit mode and All apps draw real cells with a small ghost badge. Animations off: no run, it just appears as the ghost.
- HomeViewModel: only `spots` in state, `setHauntSpot`, clearing on un-haunt and turn off. MainActivity: one line `onHauntSpot`. Schema.kt, LimitGate, Pause, Insight, manifest untouched.

## Tests
235 unit tests, 0 failures (212 before plus the other worker's limits tests plus 8 new in `HauntSpotTest`: spot chosen once and persisted, drawing swap leaves the list alone, spot never touches stored order or Undo, fallback on grid change, 3 per page with no shared cells, second page indexes, long names). The old run-away test in HomeFavTest was rewritten for the new path (stays on grid, under 2 s, no jumps, ends at zero).

## Verified (emulator qa_pomo, debug build installed with adb install -r)
- New home at default size: `docs/work/home-v13/home-default.png`. Labels on all tiles and dock, glyph pills, a haunted app shown as a ghost with its label in a neighbour cell and the neighbour in its real cell.
- Force-stop and relaunch: ghost still in the same cell (`after-restart.png`).
- Three quick taps on the ghost opened the app (Clock, topResumedActivity DeskClock).
- Long-press on the ghost showed Open now / Stop haunting (`longpress2.png`).

## Not verified
- The run itself (icon travelling, then morphing): my screenshots missed it. The emulator was shared with the limits worker, the bubble timed out and two of my taps landed on other things (YouTube, Deck), so the later frames in `haunt-mid.png`, `run-mid.png` are not useful. The grid on the emulator also changed during my session (Clock disappeared from home); I did not cause that through code, but I could not prove which tap did it.
- Result of tapping Stop haunting (the grid afterwards looked normal, but Clock was already missing, so not clean evidence).
- Redmi: not connected, nothing installed there, no event count check.
- 360dp vs 412dp: layout arithmetic only, not seen. Reduced motion path: code only.
- Not tested: 4th haunted app on a page (no spot, drawn as ghost in its real cell), page 2 spots.
