# Haunt H4 done (natural flight, icons step aside)

Item it_4c74d2a8. Built on local main 68b1b86, not pushed. Tests: 543 unit tests, 0 failures (`:app:testDebugUnitTest`). Code commit 7bce87e.

## What changed (paths under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`)
- `home/GhostTravel.kt:26-60` flight shape. Each leg is now an arc: a sideways bulge of 28% of the leg length, zero at both ends, alternating side per leg, with the same smoothstep ease in and out. `at(path, t, cols)` (line 53) clamps the arc to the page columns. `pose(...)` (line 35) returns bank (leans into travel, max 12 degrees), a soft bob (only while moving, 4.5% of a cell), and a landing squash (up to 10% over 200 ms, no overshoot). Flight is still 1.7 s (`MS`); the landing adds 200 ms (`TOTAL_MS`).
- `home/GhostNudge.kt:13` pure `vector(dx, dy)`: an icon closer than 50 dp to the ghost is pushed straight away until it is 50 dp away, so the ghost never overlaps the glyph. Zero beyond 50 dp.
- `ui/Haunted.kt:165` `GhostField` (where the flying ghost is, page and cell position) and `:175` `Modifier.ghostNudge`, which springs each icon (damping 0.8, medium stiffness) to its nudge vector and back to zero when the ghost leaves. Visual graphicsLayer only.
- `ui/Haunted.kt:88-96` the animation clock is now a frame loop that runs only during a flight (replaces the 1.7 s linear tween), publishes the ghost position, and clears it in `finally`. `:143` draws the pose (bank, bob, squash).
- `ui/HomeScreen.kt:224,264,272` one `GhostField` per grid, nudge on every icon that is not the flying one, page and columns passed to the trip.
- Reduced motion or animations off: the flight branch is not entered, so no field, no nudges, the old instant path with the 1.5 s hold and 200 ms fade is unchanged (three quick taps fix from fix-r11 untouched).
- Idle: no loop and no running animation outside a flight; nudge effects only wait on a state that does not change.
- Stored order, haunt.base, Undo: untouched.

## Tests
`GhostFlightTest` (new, 4 tests): path is curved, ends exactly in the gap and stays on the page for three paths; bank sign and limit, bob zero at rest, squash only after landing and no overshoot; for a 4x4 grid at every 10 ms frame of three paths no icon is closer than the reach after its nudge (no overlap); nudge is zero far away and points away. Existing GhostTravel and HomeFav tests pass unchanged.

## Emulator (qa_pomo, port 5610, debug build of this change, adb install -r, every adb call as a child process with a timeout)
- Haunt it on Gmail, then one tap on the ghost, `screenrecord` 6 s, 5 fps frames 1.6 to 4.0 s, cropped to the grid and scaled to 400 px wide, tiled to 1200 px.
- Frames show the ghost rising in an arc from the bottom row (Gmail) up past Google and Maps to the top row, passing between Contacts and Drive, then down to Ludeck and across to the gap. As it passes, Contacts moved right with its label and returned afterwards; Maps and Photos sat still when the ghost was far. The ghost body never covered an icon glyph in any frame.
- Seen: Contacts nudged right so that its glyph sat close to Drive (about 40 px at frame scale, no overlap with the ghost; neighbours can crowd each other for a moment).
- Pomo's bubble covers the bottom row during the run, so the landing squash and the final slip into the gap were hidden behind it in this recording.

## Redmi (79orjjxczl79lj75)


## Not checked
- Landing squash and bank by eye (hidden by the bubble on the emulator, no tilt visible at 5 fps).
- Icon-to-icon crowding while a nudge is at its largest, 360 dp width, two pages, haunted app in the dock or All apps.
- Animations off on a device (code path unchanged, covered by the fix-r11 test).
- Nudges use the icons' resting slots, so during the final reflow they follow slots and not the moving icons.
- Phone feel (MIUI blocks adb input, no taps or screenshots on the Redmi).

## Redmi result
- Code commit 7bce87e. Debug APK, db install -r only (no uninstall), lastUpdateTime 2026-11-30 16:22:38. usage.db before: schema 8, 12098 events, 5 haunted. After one force-stop and launch: schema 8, 12098 events (nothing lost, none added yet), 5 haunted. Launcher is the resumed activity, no FATAL in the last 5000 AndroidRuntime lines, crash buffer empty. No taps, no screenshots.
- The installed APK was built with another session's uncommitted Dock tint edit in HomeScreen.kt (not part of commit 7bce87e).
