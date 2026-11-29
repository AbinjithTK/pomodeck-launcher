# Home v1.3 design brief

Goal: the same familiar home screen, bigger and a little playful. No chat box on the page, no cards, nothing that
moves the user's apps. Palette only: bg #040507, cards #0C1017, tiles #141922, text #E8EAED, muted #8B95A5,
green #05EC8C (actions, dock), red #D03535 (Pomo only), blue #3C82E6 (cloud chip).

## Grid and tiles
- 4 columns by default (5 stays an option). Row height 108dp (was 102dp).
- Plate 60dp (was 56dp), corner radius 21dp, fill #141922, 1dp hairline #1C212A. One-colour glyph is the default Look,
  34dp (original icons 46dp).
- At 360dp wide a column is 82dp, at 412dp it is 95dp. The plate fits both, and a 5 column grid at 360dp (65dp) still fits.
- Label under every tile and every dock icon: 12sp Medium, #E8EAED at 82%, centred, 1 line, ellipsis. Gap plate to label 6dp.
  Usage line (when Usage Access is on) sits between them as before.
- Press: spring to 92% with a little overshoot on release (damping 0.5). Off with animations off.

## Pomo hero area
- Clock in Instrument Serif 82sp, letter spacing -2, over a small mono date line: green 7dp dot, 12sp uppercase, #8B95A5.
- Area 156dp tall. Pomo stays on the screen edge and talks in the bubble. Tapping Pomo opens the chat. No input on home.

## Quick buttons
- Search, Deck, Ask Pomo. Pill #141922, 1dp hairline, 18dp glyph in green, 13sp label, 6dp between glyph and label.
- One glyph set on a 24 unit grid, 2 unit round stroke, no fills: magnifier, three sliders, speech bubble with three dots.

## Dock
- #0C1017 bar, 32dp radius, 1dp hairline. Green glyphs. Each place is 64 by 88dp: plate then label.
- Edit mode uses the same sizes, so entering edit mode moves nothing.

## Type scale
Clock 82 serif. Date 12 mono. Pill label 13 medium. Tile and dock label 12 medium. Pomo bubble text unchanged.

## Motion
- Haunt run: 1.6s in total. Real icon runs 2 to 3 cells away along a gentle bow (0 to 0.5), pauses 0.2s (0.5 to 0.7) while it
  turns into the ghost, then the ghost drifts into the neighbour cell with an ease-out. The neighbour glides into the old
  cell with the usual slot spring. No shake, no wiggle, no run back.
- Tap on a haunted app: a small hop (88% then spring back), 300ms.
- Slot glide: spring, damping 0.78, low stiffness.
- Reduced motion (animation scale 0): no run, no hop, no glide. The ghost simply appears in its spot.

## Ghost avatar
- White rounded ghost (the existing sprite), 82% of the plate, soft eyes, wavy hem, no plate behind it. Keeps the app name below.
- Everywhere else (edit mode, All apps) the app keeps its icon and wears a 20dp ghost badge at the top right.
- Rules: at most 3 spots per page, a spot is only a drawing swap with the right, left, lower or upper neighbour, saved once in
  haunt_spot, and dropped to the real cell when the grid changes. The real order, Undo, All apps and Reorder never read it.
