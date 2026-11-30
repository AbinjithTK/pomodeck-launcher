# v1.6 C2a: Put on home from a chat widget card

Local main, not pushed. No drag in this slice.

## Built
- `widget/WidgetPlace.kt` (pure): first free spot of the widget's size on the widget pages that exist (page 0 when there is none). With no free spot it offers, never places on its own: a new widget page at full size (if under 3 pages) and the biggest smaller size that fits an existing page ("May cut off" line shown). Nothing fits anywhere: "There is no room for another widget on home. Take one off home first." Over 12 widgets: "That is the most for now. Remove one to make room."
- `ui/WidgetsViewModel.kt`: `putOnHome`, `putChoose` (spot checked again before placing), `putCancel`, `offer`, `putNote`, `current` (so the chat card reaches the home model). Place sets state placed, page and cells; the put goes on the existing Undo stack (memory only, like W1c). `undoLast` for a put sends the widget back to saved or draft with page -1; data and versions stay. Apps are never touched, so none move and a haunted app cannot land on a widget.
- `ui/WidgetCard.kt`: "Put on home" button; after placing it reads "On home, widget page N" with an Undo button; offer choices and the no-room line appear on the card.
- `widget/WidgetLayout.kt`: `WidgetMove.prev` and the label "Undo put on home".

## Tests
`WidgetPlaceTest` (8): fit, next page, offers (new page, smaller), biggest smaller wins, no room, Undo state and label, haunt flee leaves the app list a permutation and widget cells apart. Full `:app:testDebugUnitTest`: 755 tests, 0 failed. `assembleDebug` built.

## Emulator (Medium_Phone, port 5640, install -r)
- "make me a water tracker widget" in a new chat, Put on home: card shows "On home, widget page 1" with Undo (`placed.png`).
- Undo: card back to Save, Put on home (`undone.png`). Put on home again: placed.
- Force-stop and relaunch: the widget is on home on its widget page (`home-after-restart.png`, second dot).

## Not seen / limits
- The offer and no-room cards on a device (only unit tests).
- Chat edits (Bigger, Smaller) on a widget already on home are not wired: the chat only edits draft and saved widgets. Spec 3.4 (live edit, resize check) is for a later slice.
- No "Keep the entries you added?" sheet; entries are kept.
- Undo is memory only: after a restart the widget stays on home until taken off in edit mode.
- The 2x2 counter template clips its Reset button (template, seen in C1a).
- Pomo bubble "hello" and other asks opened Settings screens on this emulator (other chats' Settings work in the tree); not touched here.
- Redmi not used.

Skipped: press-and-hold drag, library, a card hook for "Show on home".
