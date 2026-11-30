# Widget Studio W1c: widgets on the home screen, done note

Local main, not pushed. One commit (see `git log -1`) on top of `60004a9`.

## Decision to know about
Widgets sit on their own pages after the last app page of the real home pager (spec 8.1, review A9). They are not mixed into the app grid, because `Reorder.kt` is one ordered list and putting a widget in it would move apps, which the product rules forbid. So "cells taken by apps" cannot happen: an app is never on a widget page, and a haunted app only swaps cells inside the app list (`HauntMove` knows nothing about widget pages), so it cannot land on a widget cell. Widget pages show once there is a widget; in edit mode there is always one to draw on.

## What was built
- `widget/WidgetLayout.kt` (pure): moved, sized, nearestFit, fitDown, hasRoom, undo label and stack.
- Debug-only `WidgetsActivity` and the debug manifest removed. `WidgetsPage.kt` now holds `WidgetPage` (one pager page, normal and edit), `WidgetDrawBar`, `WidgetSheets`, `WidgetNotice`.
- `HomeScreen.kt`: pager is app pages plus widget pages, dots count both, widgets are usable in normal mode, `widgets` parameter, rows set from the real page height.
- `EditMode.kt`: new optional parameters only: extra widget pages, locked pager while drawing, scroll-to, draw bar, "Add a widget" pill, widget Undo label, one-time line, start page. Icons never go to widget pages (edge hold and slot lookup stop at the last app page). Edit mode now opens on the page you were on.
- `WidgetsViewModel`: startAdd, move, resize, rename, remove with Undo stack (memory; the removed widget also stays in the database 24 hours), settle animation id, coach flag (SharedPreferences `widget_hints`, once), dataCleared.
- `HomeViewModel.deleteAll` calls `onDataCleared`; `wipe()` already cleared widget tables. `MainActivity`: widgets view model, Back closes a widget sheet or half drawn box first.
- Add a widget: edit mode, "Add a widget", draw a box (snaps to cells, shows "w x h", a taken spot shows a dashed outline, "That spot is taken. It fits at the green outline" and the nearest fitting spot), or pick a preset chip. Then a template (or frame) and "Place it", with a short spring settle (off with animations off).
- Per widget in edit mode: hold and drag to move (snapped ghost), corner handle to resize (snapped, 1 to 4), tap for name, frame and Remove, trash button removes at once. Undo is in the edit bar: "Undo move/resize/remove Name", then the older layout Undo.
- No room: "There is no room for another widget." with a "Show" button to the widget page. Apps are never moved.
- Slot for the builder: the sheet's "Describe it" field and "Use my words" button. It works when the words match a template; otherwise the button is disabled with "Building from your own words is coming soon."

## Tests
`gradlew --offline testDebugUnitTest assembleDebug`: 332 tests, 0 failed (10 new in `WidgetLayoutTest`: cell snap, drawn box limits, overlap, refused move, page clamp, resize limits, fit down, nearest fit, room, undo stack and label).

## Emulator (own copy qa_pomo, port 5598, -gpu host; screenshots in `docs/work/w1c/`)
Checked on screen: edit mode with the one-time line and "Add a widget"; draw mode with guides, preset chips and Cancel; drawn 3 x 3 box, template sheet; preview with frames; Place (green edge); move by hold and drag ("Undo move Calories"); resize by the corner handle (3 x 3 to 2 x 2, "Undo resize Calories"); frame change to Outline; rename (name shown "Calories_day" in Undo); trash removes, Undo in the bar brings it back; Done; force-stop and relaunch: widget page still there with the widget in its cell (`c7-after-restart-widgetpage.png`).
Note: `-read-only` drops all data when the emulator itself is restarted (it was, once, to free memory for the build), so the restart check was repeated on a fresh widget with a force-stop only.

## Not checked
- Redmi: not connected, not touched (no event count check).
- Refusal on overlap while drawing, moving and resizing was not driven on screen (only the pure tests); two widgets at once, a second widget page, 12 widgets full.
- Using the tracker (Add entry) inside the home page, swipe down to search over a widget, animations off, Delete everything on device (code path only: `wipe()` clears widget tables, view model reloads).
- Edit mode scroll with widgets that scroll inside their box.
- The one-time line covers the clock a little and is only dismissed by a tap or Add a widget.

## Shortcuts and risks
- Widgets do not wiggle in edit mode (outline instead). Move across pages is not done (spec 8.4 edge hold).
- On a 1 row widget the trash and resize buttons are 36dp, not 48dp.
- Undo stack order mixes widget and layout Undo (widget first); stack is memory only, so after a restart a removed widget is only recoverable by the 24 hour database copy, which has no button yet.
- Phone with a different height: widget rows come from `widgetRows` (page height minus 72dp); a widget saved on a tall page could fall below the last row on a shorter one. Not handled.
