# Home v1.3 design brief

Design only. No app code, commits or pushes were made. Palette, rules and copy limits come from `.kiro/steering/product.md` and `DESIGN.md`. All colours below are the existing tokens in `ui/Theme.kt`: Bg #040507, Surface1 #0C1017, Surface2 #141922, Separator #1C212A, TextMain #E8EAED, TextMuted #8B95A5, Green #05EC8C, PomoRed #D03535, blue #3C82E6 (cloud chip only).

Goal: bigger, more fun, still a normal home screen. Fun comes from shape, spacing and small motion, never from extra colour or a chat box on the page.

## 1. References (Mobbin, iOS previews; borrow ideas, not looks)

1. [Ladder, widget pair](https://mobbin.com/screens/b6125a20-cd3c-4984-87ea-4689f39baaa8) - one wide hero card beside a square card, same corner radius. Borrow: hero card plus small card sharing one radius.
2. [TikTok, widget set](https://mobbin.com/screens/fccdb0fb-526d-476c-ae33-f5626dc08447) - one huge card, then two small cards. Borrow: a 2x2 hero block with a single clear action and a thin ring accent.
3. [Brainly, home](https://mobbin.com/screens/471e47af-c2db-4f01-a0e7-cf3f3155e7b2) - a blob mascot top left saying hello, big rounded cards with a pill button inside. Borrow: mascot on the page with a short line beside it, pill buttons inside cards.
4. [Reddit, widgets](https://mobbin.com/screens/0cf7bb27-dfb8-4723-a3a2-f0c8245e24d6) - rounded squares with the label inside the lower left. Borrow: 28dp style corner and label placement for the hero tile.
5. [Tolan, home with bubble](https://mobbin.com/screens/1300c570-4bab-4c0b-a91f-fe102f3675a5) - a character with a large soft speech bubble and a tail that comes from the side. Borrow: bubble shape, tail, close button on the bubble.
6. [Muse, chat](https://mobbin.com/screens/84f71518-4225-42a7-894d-9415d1c1f779) - small mascot head over the thread, a dashed outline reply chip, pill composer with plus and mic. Borrow: dashed quick reply chip, composer layout.
7. [Klook, chat with result card](https://mobbin.com/screens/ad9c1616-2e4d-4b7e-9d25-c4cd969ea15b) - a rich card inside the reply with a rating chip and quick action pills under the composer. Borrow: card inside a reply, suggestion pills above the composer.
8. [WHOOP, daily strain](https://mobbin.com/screens/72fc9a4d-505f-49be-8686-1d3cf998f105) - dark page, three ring gauges, plain sentence under the chart. Borrow: one ring plus one sentence for screen time.
9. [Insight Timer, My Stats](https://mobbin.com/screens/5ca8ed6f-5837-419f-9f99-c0e047e9e9b6) - quiet rows, label left and value right, no chart. Borrow: the row list for the app chip and usage list card.
10. [stoic., pause prompt](https://mobbin.com/screens/4a3ab431-cdbf-4382-ae76-c0c2113e8e1a) - one calm question, a filled main button and a plain second button, close at top right. Borrow: the whole pause screen structure.
11. [Neo Financial, yes or not now](https://mobbin.com/screens/7de152e9-d3df-44a7-960b-3946e9ca5bfc) - two full-width option rows with "Not right now". Borrow: confirm card wording and row size.

## 2. Home layout

Page order, top to bottom: status bar, clock block, Pomo hero row, app grid, page dots, dock. Nothing moves on its own. Edit mode, search and Deck gestures stay as in `DESIGN.md`.

| Item | 360dp wide | 412dp wide |
|---|---|---|
| Side padding | 16dp | 20dp |
| Columns | 4 | 4 |
| Cell width | 82dp | 93dp |
| Cell height | 96dp | 102dp |
| Icon tile | 60dp, radius 20dp | 64dp, radius 22dp |
| Glyph inside tile | 32dp | 34dp |
| Gap tile to label | 6dp | 6dp |
| Dock height | 84dp | 88dp |
| Dock tile | 56dp | 60dp |

- Icon tile: Surface2 fill, 1dp Separator border. One-colour glyph in TextMain. Haunted and ghost states in section 7.
- Label: Mona Sans Medium 12sp, line height 14sp, TextMain at 88% alpha, centred, max 1 line, ellipsis at the end. Never wraps, so rows stay level. Dock labels use the same style in TextMuted so the dock reads as a second tier.
- Every app tile and every dock tile has a label. Screen reader text equals the label.
- Dock: a floating bar, Surface1 fill, 1dp Separator border, radius 28dp, 12dp from the bottom edge and from each side. Five places. The active press shows a Green 2dp ring around the tile for 120ms. The dock is the only place Green fills anything large, and only as the 2dp ring and the glyph of the Phone tile when a call is in progress.
- Green action icons (Search, Ask Pomo, Deck, Undo, Done, quick buttons): redraw as 24dp one-colour line glyphs on a 48dp round Surface2 tile, 1.75dp stroke, round caps and joins, Green stroke. Each carries a 12sp label under it in TextMuted. Do not draw them filled and do not mix stroke weights.
- Clock block: top, 24dp below the status bar. Time in Instrument Serif 64sp, TextMain. Date in Mona Sans 14sp, TextMuted, 4dp under the time.
- Pomo hero row (page 1 only): height 112dp at 360, 120dp at 412, 12dp under the clock. A Surface1 card, radius 28dp, 1dp Separator border, 16dp padding. Left: the ghost mascot, 72dp. Right of it: one line of Pomo speech in Mona Sans 15sp, TextMain, max 2 lines, and below it one pill button (36dp high, Green fill, #040507 text, 14sp Medium) only when the line has an action. Without an action, no button. Tapping the mascot opens chat (section 5). The card hides when Pomo has nothing to say, and the grid moves up only on the next home open, never while the user looks at it.
- Grid area on page 1 holds 3 rows at 360dp and 4 rows at 412dp under the hero row. Other pages hold as many rows as fit.
- Page dots: 6dp, TextMuted at 40%, current one TextMain, 8dp above the dock.

## 3. Type scale

Mona Sans body, Instrument Serif for the clock and chat title, JetBrains Mono for chips. Existing fonts only.

| Role | Font | Size / line | Weight | Colour |
|---|---|---|---|---|
| Clock | Instrument Serif | 64 / 68 | Regular | TextMain |
| Screen title (Deck, chat, pause) | Instrument Serif | 28 / 32 | Regular | TextMain |
| Pomo line (bubble, hero) | Mona Sans | 15 / 21 | Regular | TextMain |
| Card title | Mona Sans | 16 / 22 | Medium | TextMain |
| Body | Mona Sans | 14 / 20 | Regular | TextMain |
| Button | Mona Sans | 14 / 18 | Medium | per button |
| App label | Mona Sans | 12 / 14 | Medium | TextMain 88% |
| Dock and action label | Mona Sans | 12 / 14 | Medium | TextMuted |
| Chip | JetBrains Mono | 11 / 14 | Medium | TextMuted |

Minimum touch target 48dp everywhere. Text scales with the system font setting; the grid cell height grows by the same factor and the label stays 1 line.

## 4. Motion

| Motion | Duration | Easing |
|---|---|---|
| Press on tile | scale to 0.94, 90ms in, 160ms out | FastOutSlowIn |
| Bubble enter from side | 320ms, slide 24dp plus fade | spring, damping 0.8, stiffness 400 |
| Bubble exit | 180ms fade | Linear |
| Bubble text | 24ms per word | none |
| Mascot hop on a new line | 220ms, 6dp up and back | spring, damping 0.6 |
| Mascot idle drift | 2dp over 2600ms, repeat | FastOutSlowIn, reverse |
| Chat open | 280ms, slides up from the mascot, scale 0.96 to 1 | FastOutSlowIn |
| Card enter in chat | 200ms, 8dp rise plus fade | FastOutSlowIn |
| Haunted run | 1200 to 1800ms, no wiggle, no shake | as in `home/RunAway.kt` |
| Ghost swap | 360ms | spring, damping 0.75, stiffness 300 |
| Pause screen fade in | 240ms | Linear |

Reduced motion (system animations off, `reducedMotion()`): no drift, no hop, no run, no swap travel. Bubble and cards appear with a 100ms fade, taps change opacity only, the swap snaps. Information is never carried by motion alone.

## 5. Chat panel

Opens full screen from the mascot or from the bubble. Not on the page itself, so home stays a normal home screen. Back returns to home.

- Top bar, 56dp: back, thread title (Instrument Serif 28sp, one line), a threads button on the right (list icon, 48dp). Mascot head, 32dp, sits on the left of the title.
- Threads: a bottom sheet, Surface1, radius 28dp at the top, drag handle 4 by 36dp Separator. Each thread is a 64dp row: title (card title style, 1 line), last line (body, TextMuted, 1 line), time (chip style) on the right. Top row is "New chat", with a Green 2dp outline pill. Long-press a row offers Rename and Delete behind a confirm. Threads stay on the phone.
- Messages: Pomo bubbles on the left, Surface1 fill, radius 20dp with a 6dp corner at the lower left, max width 82% of the screen, 12dp padding. User bubbles on the right, Surface2 fill, radius 20dp with a 6dp corner at the lower right. Gap 8dp between bubbles from the same side, 16dp when the side changes. Body style text.
- Source chip under each Pomo answer, chip style: Green dot and "On this device" or blue dot and "Cloud". Real `inferenceSource` only.
- Composer: 56dp pill, Surface1 fill, 1dp Separator border, 12dp from the bottom, hint "Ask Pomo" in TextMuted. Send is a 40dp Green circle with a #040507 glyph, shown only when there is text.
- Suggestion pills above the composer: up to 3, 36dp high, dashed 1dp Separator outline, body text, horizontal scroll.
- Typed asks follow the existing consent rule: without an on-device model, Pomo shows the confirm card "Send just this question?".

### Card types (in a Pomo reply)

Shared: Surface1 fill, radius 20dp, 1dp Separator border, 16dp padding, full bubble width, 12dp gap between rows. Title in card title style. Pills are 40dp high, radius 20dp. Primary pill: Green fill, #040507 text. Secondary pill: Surface2 fill, TextMain text. Cards say what will happen before the user taps, and nothing runs until a tap.

| Card | Contents | Tokens |
|---|---|---|
| Text | Plain message | Bubble tokens above, no card chrome |
| Buttons | One line of body text, then up to 3 pills in a row, wrap to a second row if needed | Primary first, then secondary. Always one "Not now" secondary |
| List | Title, then up to 5 rows, 48dp each, label left in body, value right in chip style TextMuted, Separator line between rows. Used for plans, usage, time-waste hits | Row tap opens detail only if there is a chevron |
| App chip | 48dp tile (Surface2, radius 16dp, glyph 28dp), app name in card title style, one muted line below (for example "52 min today"), a trailing pill "Open" | Name is always shown, never the glyph alone |
| Toggle | Label in card title style, one muted line saying what it does, 52 by 32dp switch on the right. Off: Surface2 track, TextMuted thumb. On: Green track, #040507 thumb. Shows the result line after the change ("Limit on for 30 min a day") and an Undo pill for 8 seconds | Never changes a setting the user did not tap |
| Confirm | Title, one sentence that states the effect, two full-width 48dp rows stacked: primary action, then "Not right now" in secondary. Destructive confirms (delete) use PomoRed text on the secondary row only, never a red fill, because red is Pomo only | Same pattern as the pause screen |

## 6. Ghost avatar (haunted apps)

Pomo's mascot is a small ghost. Haunted apps borrow its shape, so the user sees the link.

- Look: a 56dp ghost silhouette (round head, wavy lower edge with 3 scallops), one-colour TextMain at 85%, 2 round eyes in #040507, 1dp Separator outline. No mouth. Same size as an icon tile so the grid does not change shape. Do not use red on it, because red means Pomo himself.
- Inside the ghost, the app's glyph shows at 20dp, #040507, under the eyes, so the app stays recognisable. Below it the app's own label, same label style, and a 10dp ghost mark at the label's left so it reads as haunted.
- Sequence on tap: icon runs from the finger (existing `RunAway` path, 1200 to 1800ms), pauses 300ms, then the icon turns into the ghost in place over 200ms (cross fade plus a 4dp scale up and back).
- Swap: the ghost then swaps cells with one free-most neighbour, chosen once when haunting starts and stored per package, so a restart does not move it again. Both apps keep their labels; the neighbour slides into the ghost's old cell with the same 360ms spring. A caption appears in the bubble: "Swapped places with <app>. Long-press to put it back." This is the visible way back and also appears in the Deck under Look.
- It stays there while haunted. Undo (edit mode) reverses the swap in one step. Turning haunting off puts the app back and the ghost returns to the normal tile.
- The swap is a real, stored grid change made only because the user opted in to haunting for that app, which matches the product rule that apps never move on their own. Tapping the ghost three times quickly opens the app. Long-press opens it at once and offers Put it back.
- Reduced motion: the tile changes to the ghost with a 100ms fade, the swap snaps.

## 7. Pause screen (opt-in app limits)

Shown only for apps the user chose to limit, after the limit is reached. It is a plain full-screen page, not a lock. Modelled on the calm prompt in reference 10.

- Background Bg #040507. Close (X) top right, 48dp, Surface2 circle, closes and returns to home.
- Centre block, 32dp side padding: app tile 64dp, then a Instrument Serif 28sp title "Taking a moment?", then a body line in TextMuted: "You have spent 45 minutes on <app> today. Your limit was 30." Then one optional usage ring, 96dp, 6dp stroke, Surface2 track, TextMuted arc (never red, never Green; this is information, not alarm).
- Buttons stacked at the bottom, 24dp from the edge, each full width, 56dp high, radius 28dp, 12dp apart:
  1. "Take a break" (Green fill, #040507 text). Goes home.
  2. "Open anyway" (Surface2 fill, TextMain text, 1dp Separator border). Always visible, never disabled, never delayed, never behind a timer or a second screen. One tap opens the app.
- A small muted line under the buttons: "Change limits in the Deck." Tapping it opens the Deck.
- Pomo may add one short line above the buttons in Pomo line style. It asks, never orders: "Want a short walk first?".
- Appears with a 240ms fade; reduced motion shows it at once. The usage numbers stay on the phone.
- Opting in uses Usage Access, asked once with "Not now". Opting out is one switch in the Deck. Nothing is blocked while it is off.

## 8. Not doing

No chat box on home. No new colours. No gradients on tiles. No auto-moving apps. No third-party brand names in UI copy (names above appear only as reference credits in this document). No em dashes or arrows in any UI string.

## 9. Open points for the build

- Ghost swap needs a stored slot per package (see plan-review-4, point 19). The brief assumes it.
- Redrawing the green action glyphs needs 6 new vector drawables; none exist yet.
- Cell heights above are first values. Check them on the Redmi at 360dp and in an emulator at 412dp before locking.
