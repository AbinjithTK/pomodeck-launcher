# Haunt v1.5 done (real-move ghost haunt)

Code commit `31cce61` on main (not pushed). Item it_c78dfaa0. Tests: 277 unit tests, 0 failures (`:app:testDebugUnitTest`).

## What changed
- A haunted app now really moves. `domain/HauntMove.kt`: the app swaps cells with another app on its own page (prefers a cell 2 or more steps away). The swap is saved as the current layout with `LayoutStore.replace`, which does not touch the user's own Undo or its 24 h clock.
- Haunt it: the first time, the app's cell is stored (`haunt_spot` table, now meaning "original cell") and it flees at once. A tap on a haunted app flees again to a new cell. Three quick taps still open it, long-press still shows "Open now / Stop haunting". Labels unchanged.
- Stop haunting (and "turn off haunting") swaps the app back into its stored original cell.
- Animation: `home/GhostTravel.kt`. The grid is already in its new order; the haunted tile travels in a 1.5 s arc from the old cell over the other apps, and a newly haunted app turns from its icon into the ghost in the first 30 %. The swapped app glides to the old cell with the existing spring. Animations off or reduced motion: the move still happens, no travel.
- Scheduled roam: `data/HauntRoam.kt`, called from the existing `CheckInWorker` (every 3 h, battery not low, rules only, no model). It moves each haunted app on the grid once, at most 3 times a day and at least 2 h apart. It needs the page size the home screen last reported (meta `home.caps`). Not tied to the check-in switch. Non-haunted apps never move.
- Removed: `home/RunAway.kt`, the `HauntSpots` drawing swap, its tests and the drawing state. Old `haunt_spot` rows from v1.3 are cleared once (meta `haunt.v15`) because they meant something else.
- Side panel, chat and limits code untouched.

## Tests (new `HauntMoveTest`, 8 tests)
Only two apps change places on a flee, stays on its page, prefers distance 2 or more, second page, lone app has nowhere to go, different seeds give different cells, Stop restores the original cell (exact after one flee), restore edge cases, roam cap (3 a day, 2 h gap, old entries expire). The old run-away test in `HomeFavTest` became a GhostTravel test.

## Checked on screen (emulator qa_pomo, port 5594, -gpu host, -read-only, debug build, adb install -r)
Screens in `docs/work/haunt-v15/`.
- (a) Haunt it on Calendar: icon fades into the ghost and travels across other apps to a new cell (`morph-and-travel.png`, frames from a screen recording), lands (`landed.png`). A tap on the ghost: it travels again to another cell (`flee-travel.png`).
- (b) Force-stop and relaunch: ghost stayed in its new cell (`after-restart.png`).
- (c) Three taps: the 1st and 2nd tap made it flee, the 3rd tap left the launcher (topResumedActivity changed to a Google Play services activity started by Calendar).
- (d) Stop haunting: Calendar back in the first cell, the order identical to before (`after-stop-haunting.png`).

## Not checked
- Redmi: not connected, nothing installed there, no usage.db event count.
- The scheduled roam on a device (only the pure cap logic is tested). The worker needs the page size meta, which is written when home is shown.
- Free cell: the grid is a plain list with no holes, so there is no empty cell inside a page to land in. A haunted app always swaps with another app (one other app moves). Landing in a true empty cell needs gaps in the layout.
- Haunted app in the dock, or not on home in favourites mode: it does not move (no cell).
- Stop haunting after the user rearranged by hand: the app swaps with whatever now sits in the stored cell.
- Page 2 travel, 360dp width, edit mode (moves are skipped while editing), All apps tap (it flees on home, no animation there).
- Emulator crashed once mid-run (host side) and was restarted; the earlier restart check (b) was done before that.
