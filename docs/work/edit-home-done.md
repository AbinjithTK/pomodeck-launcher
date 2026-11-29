# Android C1: edit home, saved layout, editable dock and buttons, undo

## Built

New files:
- `android/app/src/main/java/com/ajstudio/pomodecklauncher/data/LayoutStore.kt`: the saved arrangement (grid order, dock, quick buttons), how it meets the apps installed now, and one level of Undo kept 24 hours.
- `android/app/src/main/java/com/ajstudio/pomodecklauncher/home/Reorder.kt`: pure maths for moves, pages, drop slots, side edges, grid to dock and dock to grid.
- `android/app/src/main/java/com/ajstudio/pomodecklauncher/home/EditMode.kt`: the edit mode screen, its own press, hold and drag handler (not the overlay helper, not Pomo's bubble drag), the quick button row and the five-place dock.

Small named hooks in shared files:
- `domain/Schema.kt`: `VERSION = 5`, step `old < 5` adds `CREATE TABLE IF NOT EXISTS layout(k, v)`. Create only.
- `data/SqliteUsageStore.kt`: implements `LayoutStorage` (`layoutGet`, `layoutPut`, `layoutRemove`).
- `HomeViewModel.kt`: `HomeState.editing`, `essentials`, `undoAvailable`; `refreshApps` resolves through `LayoutStore`; `setEditing`, `commitLayout`, `undoLayout`; an "Edit home" button in the app long-press bubble.
- `ui/HomeScreen.kt`: long-press on empty space now enters edit mode (Deck stays reachable from the Deck button, Pomo's face long-press and Search); quick button row above the dock; pages cut by `homeCaps`, shared with edit mode so entering it moves nothing.
- `MainActivity.kt`: passes `EditActions`; Back leaves edit mode.
- `domain/Speech.kt`: `SayAction.EditHome`.
- `ui/Deck.kt` was not touched.

Behaviour:
- Enter: long-press empty space, or long-press an app and press "Edit home".
- Icons wiggle (about 1.5 degrees). Hold an icon, drag: others ease aside on a spring. Hold at a side edge for about half a second to turn the page. Drop on a dock place: a full place swaps, an empty place takes the app (up to 5). Drag a dock app onto the grid to take it out of the dock.
- Quick buttons: Search, Ask Pomo, Deck. In edit mode a tap shows or hides one; hold and drag to reorder. Search and Deck are locked on (enforced in `Essential.normalize`, so even a bad saved row cannot hide them).
- "Undo last change" and a green "Done" pill sit at the bottom in edit mode.
- Only a drop or a button tap writes. Loading never writes: an app missing for a while keeps its place, new apps go to the end in name order, uninstalled apps drop out. Haunt and ghost behaviour unchanged.
- Reduce motion (`ANIMATOR_DURATION_SCALE` 0): no wiggle, moves snap, page turns jump.

## Tests

`gradlew --no-daemon --max-workers=1 testDebugUnitTest`: BUILD SUCCESSFUL, 145 tests, 0 failures. New: 9 ReorderTest, 12 LayoutStoreTest, 1 SchemaTest case; the existing schema cases now check version 5.
- Reorder: move and ease aside, pages with a shorter first page, moving to the next page, no gap past the last icon, slot lookup, side edges, dock swap and add, dock cap of 5, dock to grid.
- Persistence: survives a restart, new apps at the end, removed apps drop out with no write, removed dock app, never reorders on its own, bad saved text ignored.
- Undo: once only, kept for 24 hours and gone after, survives a restart, clock set back counts as expired.
- Migration: 4 to 5 only creates `layout`, no step from 1..4 drops, deletes, alters, updates or inserts.
- Copy: no em dashes or arrows in strings in the new files (the `->` hits are Kotlin syntax).

## Install evidence (Redmi 79orjjxczl79lj75)

- Before (first install of this item over v4): `user_version 4`, events 10184.
- After: `user_version 5`, events 10184, new table `layout`, all old tables present. 0 FATAL or AndroidRuntime lines.
- Final APK (with the hold fix below) installed again: events 10230 before and 10230 after, 0 FATAL.
- No Redmi screenshots: the launcher was not confirmed as the resumed activity there, so none were taken.

## Tapped on the emulator qa_pomo (1080x2400), screenshots in `docs/work/edit-home/`

1. Long-press empty space at (540,1700): edit mode, Undo greyed, Done, quick buttons outlined, five dock places (`edit1.png`).
2. First drag try did nothing. Cause: the tiles' own click handler cancelled the stock long-press helper. Fixed with an own hold check in `EditMode.kt`, rebuilt, reinstalled.
3. Long-press Calendar in normal mode: bubble shows "Haunt it", "Edit home", "Cancel"; "Edit home" opened edit mode.
4. Drag Calendar from slot 1 to slot 8: lifted icon follows the finger while the row eases left (`drag_mid.png`), drop lands it in place, Undo turns on (`edit3.png`).
5. Drag YouTube onto the empty fifth dock place: it joins the dock and leaves the grid. Tap Ask Pomo: "Ask Pomo, hidden" (`edit4.png`).
6. Done, `am force-stop`, Home: order, five-app dock and hidden Ask Pomo all kept (`after_restart.png`).
7. Edit mode again, Undo: Ask Pomo is back, Undo greys out (`after_undo.png`).

## Not checked

- Moving an icon to another page by the side edge: the emulator has only one page of apps, so the page turn was not seen. The maths is unit tested.
- No "add a page" button: a new page appears when icons overflow the last page, and an empty page disappears. Dragging past the last icon of a full last page does not make a new page.
- Reduce motion on a device (code path only).
- Dock to grid drag, dock reorder and quick button drag reorder were not tapped.
- Any tap on the Redmi (MIUI blocks adb input).
- With a Pomo bubble showing, the first long-press on empty space only closes the bubble; a second one enters edit mode.


## Folded in from the overlay test (`docs/work/qa-overlay.md`)

1. **Two Pomos on our own home screen.** `MainActivity.onResume` and `onPause` now call `OverlayControl.setLauncherInFront(true/false)`. `PomoOverlayService.applyFront()` sets the face and red line windows to GONE and not touchable while the launcher is resumed, closes the ask window, and pauses Rive. It shows them again on pause, and it also runs right after a window is added, so a bubble created while home is in front starts hidden. Checked on the emulator with `dumpsys window windows`: the overlay window had `mViewVisibility=0x8` (gone) with the launcher resumed, `0x0` with Settings in front, and `0x8` again after Home. The home screenshot showed only the home Pomo. Not checked: the tucked red line, and the Redmi.
2. **Brand name in copy.** `OverlayCopy.PHONE_STEPS` in `overlay/OverlayMath.kt` now reads "On some phones, also allow pop-up windows in the background and Autostart in the app's settings. Without them the phone may hide Pomo after a while." `OverlayTest.copyHasNoDashesArrowsOrAppNames` now also fails on phone brand names. The Deck still checks the phone's maker in code to decide whether to show this line; that is code, not copy.

After these: 145 tests, 0 failures. Redmi reinstall: events 10230 before, 10264 after (new events ingested on launch, none lost), 0 FATAL.
