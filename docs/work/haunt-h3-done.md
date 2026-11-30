# Haunt H3 done (insert-move ghost haunt)

Item it_c6dfe8fb. Built on main ba9feeb, not pushed. Tests: 375 unit tests, 0 failures (`:app:testDebugUnitTest`).

## What changed
- No swap. A haunted app that flees (tap, first Haunt it, scheduled roam) is taken out of its index and inserted at a new index on the same page. The apps between shift one place along (the grid wraps them to the next row). `domain/HauntMove.kt`: `plan` (seeded pick of the gap and 1 or 2 peek spots, same page only, at least 2 places away so it never looks like a swap), `insertMove`, `flee`, `restoreAll`, `restoreOne`.
- Animation (`home/GhostTravel.kt`, `ui/Haunted.kt`, `ui/HomeScreen.kt`): the icon turns into the ghost, drifts over the peek spots, pauses 250 ms on each, then slips into the gap. About 1.7 s total. The others stay put until the last leg starts, then reflow with a 450 ms ease (no bounce) so the gap is open when it arrives. The saved order changes at that moment (`HomeViewModel.hopFlip`), with a fallback timer if the tile is not on screen. Never lands on a widget page or the dock (plan is limited to the app's own page).
- Animations off or reduced motion: no drift. The order changes at once and the tile fades in at the new spot (200 ms).
- Original order: stored once as meta `haunt.base` when the first haunt move starts. Stop haunting restores it. With one haunted app the restore is exact (tested after 12 moves). With two haunted apps, stopping one puts it right after its old neighbour and leaves the other where it hid; stopping the last restores the exact base. New or uninstalled apps are handled (new ones go last).
- The user's edit wins: any manual layout change (drag, buttons, typed move, Undo) while apps are haunted replaces the stored base with the arrangement they just made. Stop haunting then restores to that arrangement, and the haunted app stays where the user left it. Haunt moves still use `LayoutStore.replace`, so the user's own Undo and its 24 h clock are untouched. Entering edit mode cancels a trip in progress.
- Three quick taps still open the app, long-press "Open now / Stop haunting" is unchanged.
- Roam: `data/HauntRoam.kt` (worker) now inserts too and stores the base before its first move. New: the home screen roams once when shown if a roam is due (same counter: max 3 a day, at least 2 h apart), see below.

## Redmi: why haunted apps were not moving
The Redmi database had `home.caps` but no `haunt.roams` entry at all: the scheduled roam in the background worker had never run since v1.5 was installed (MIUI holds back WorkManager jobs; the emulator showed the same banner "Your phone may have stopped Pomo in the background"). Taps worked in code, so only the scheduled move was missing. Fix: the home screen also roams when it is shown and a roam is due. After installing this build on the Redmi and opening it, `haunt.roams` and `haunt.base` appeared, so a roam ran.

## Tests
`HauntMoveTest` rewritten (insert not swap, others keep order and shift by one, same page, 1 or 2 peeks, seeded plan, clamps, exact restore after many moves, two haunted apps, new and removed apps, base encode and roam cap). `HomeFavTest` trip test now covers the multi-stop path (no jumps, pauses on each stop, ends in the gap, flip time).

## Checked on emulator (qa_pomo, port 5596, -gpu host, -read-only, debug build, adb install -r), by uiautomator bounds, no screenshots kept
- Haunt it on Gmail (cell 5): it ended at cell 7 between Google and Ludeck, Play Store and Google each moved one cell left, nothing else changed.
- Tap on the ghost: it moves again, mid-trip dumps show the grid unchanged until the last leg, then the order changes.
- Force-stop and relaunch (second time, when no roam was due): same order.
- Taps 1 and 2 on Gmail moved it; the third left the foreground-check blank (activity transition), so "third tap opens" is inferred, not seen as a package name.
- Stop haunting after several moves: grid identical to the order before haunting (Calendar, Contacts, Drive, Files, Gmail, Play Store, Google, Ludeck, Maps, Photos, pluuto, Safety, Settings, TMoble, Voice Search, YouTube).
- A roam fired about 1 s after a relaunch (due, none earlier today). That is the new home roam working.

## Checked on the Redmi (79orjjxczl79lj75)
- `adb install -r` only. usage.db before: schema 7, 11751 events, 5 haunted apps. After the first launch: schema 7, 11771 events (grows with use, nothing lost). Launch once after force-stop: no FATAL EXCEPTION in the last 5000 log lines.
- Roam ran (`haunt.roams` set, `haunt.base` stored). No screenshots, no taps (MIUI blocks adb input, and the privacy rule).
- Note: on the Redmi the stored base is the order at the time of this update, which already holds the earlier swap moves. Stop haunting there restores to that order, not to the order before v1.5.

## Not checked
- Animation smoothness and the peek pauses by eye (checked by grid state only, no recording).
- Two haunted apps on a real screen, page 2, 360 dp width, haunted app in All apps or the dock.
- Reduced motion fade on a device (animator scale 0 path is code only).
- Undo after a user edit while haunted, on a device (logic only).
- The Redmi roam result (which app moved where) was not read.
