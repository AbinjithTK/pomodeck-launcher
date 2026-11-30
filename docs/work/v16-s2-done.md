# v1.6 S2 done: home, edit mode, search type and labels

Commit: c61c1e7 on local main (not pushed). Item it_ed466bdb.

## Changed
- `ui/HomeScreen.kt`: clock uses PomoText.Display (48, Mona Sans, was 82 serif). Date is Small, sentence case, no mono or letter spacing. App names are PomoText.Small (13) at full colour (was 12 at 82%).
- `ui/Theme.kt`: `TileLabelSp` now reads `Tokens.Type.SMALL` (13).
- `home/EditMode.kt`: quick buttons Small SemiBold. Undo, Add a widget, Done and the coach card are Body (Done is BodyStrong). The bar is 52dp tall with 13dp vertical padding so each pill is a 48dp target. The quick button "Deck" is now "Settings".
- `home/UndoLabel.kt` (one word, outside the listed files): "Deck" is now "Settings" so the undo line matches the button. Ids unchanged.
- `ui/AllApps.kt`: all text on Body, BodyStrong or Small. Bold is now SemiBold. The section sub line is dropped. The Deck row is now "Settings, Look, Pomo, limits and privacy"; typing "settings" or "deck" finds it.
- `TypeScaleTest`: HomeScreen, EditMode and AllApps removed from the allow-list (no `.sp` literals left in them).

## Tests and build
- `testDebugUnitTest` and `assembleDebug`: 673 tests, 0 failures, 0 errors (85 result files). TypeScaleTest passes with the shorter allow-list.

## Seen on the emulator (Medium_Phone, 1080x2400, fresh install, no existing app to install over; Redmi untouched)
Screenshots in `docs/work/v16-s2/`, 675x1500 each: home-1x, search-1x (keyboard up), edit-1x, home-fs13, search-fs13, edit-fs13 (font scale 1.3, reset to 1.0 after).
- Home 1x: clock, sentence-case date, 13sp names, quick buttons all read cleanly.
- Search 1x and 1.3: Settings row, All apps header, grid labels read well, no clipping.
- Edit mode 1x and 1.3: Done is the green primary. At 1.3 the Undo pill cuts to "Undo favo..." (ellipsis, by design).
- At 1.3 the dock labels are cut with an ellipsis (Mess..., Came..., Chro...) and the dock text sits tight to the bottom of the slot. The home grid labels fit at 1.3 ("Settings" touches the right edge of its cell).

## Not checked
- Not run on the Redmi. Pomo bubble, haunt and widgets screens untouched and not looked at.
- Dock label slot height at 1.3 was not enlarged (DockSlotH not changed).
- No update-over-existing-app test (emulator was fresh).
- Mona Sans variable weights on API 26 not rechecked.

## Stray hunk
The uncommitted `tint = Green` removal in the Dock `AppTile` (ui/HomeScreen.kt) was saved to `F:\DevCache\stray-homescreen.patch` before any edit (one hunk). For the commit it was reverse-applied, my paths staged by explicit path, committed, then applied again. `git diff` on HomeScreen.kt now shows only that one hunk, uncommitted. The commit contains the Dock line as in HEAD. The installed debug APK was built with the hunk present. Owner decision on it is still open.
