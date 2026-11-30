# v17 UI redesign proposal

Research and mockups only. No app code changed, nothing committed. Mockups: `a.html`, `b.html`, `c.html` (PNG renders next to them). Each shows home, digest and API store at 412x915 CSS px and is labelled as a mockup. `gen.mjs` regenerates all three (`node gen.mjs`).

## 1. Inputs and references

Read: `.kiro/steering/product.md`, `docs/design/home-v13-brief.md`, `docs/design/v15-pomo-motion.md`, `docs/research/v14-design-refs.md`, `ui/Theme.kt`, `ui/GhostSprite.kt`.

Mobbin: one search ran fine (notification lists, 3 results, standard mode). I did not run more, so the home and widget ideas come from the earlier Mobbin references already in `home-v13-brief.md` (Ladder, TikTok, Brainly, Reddit, Tolan widget and mascot screens) and `v14-design-refs.md`.

Used from this session's search:
- [Klook, notifications with Chats and Updates tabs](https://mobbin.com/screens/39f288ff-e2ec-44c7-a981-841b2a094e00?utm_source=other&utm_medium=ai-assistant&utm_source_platform=mcp): borrowed the sparse list with a clear bulk action at the bottom.
- [OpenTable, Updates list](https://mobbin.com/screens/7a8c5488-a3aa-4f35-9d7f-1cf98eb91a78?utm_source=other&utm_medium=ai-assistant&utm_source_platform=mcp): borrowed one plain sentence per item with a time and a round glyph on the left.
- [Slack, Activity](https://mobbin.com/screens/728c0f6b-6328-46cc-b0e2-275bd622bfbc?utm_source=other&utm_medium=ai-assistant&utm_source_platform=mcp): borrowed the count badge on the right and the filter row. PomoDeck groups by app instead of by time.

Earlier references reused: [Brainly home](https://mobbin.com/screens/471e47af-c2db-4f01-a0e7-cf3f3155e7b2) (mascot beside a line and a pill), [Tolan bubble](https://mobbin.com/screens/1300c570-4bab-4c0b-a91f-fe102f3675a5) (bubble with a tail), [Ladder widget pair](https://mobbin.com/screens/b6125a20-cd3c-4984-87ea-4689f39baaa8) (hero card beside a square card), [WHOOP ring](https://mobbin.com/screens/72fc9a4d-505f-49be-8686-1d3cf998f105) (one ring and one sentence).

Fixed constraints (all three directions): tokens bg #040507, cards #0C1017, tiles #141922, line #1C212A, text #E8EAED, muted #8B95A5, green #05EC8C for actions and the on-device chip, red #D03535 only for Pomo, blue #3C82E6 only for the cloud chip. One-colour glyphs. No brand names. No em dashes or arrows in copy. Never block, never move apps on its own, usage and notification access stay opt-in. Clock and date are removable (A shows them, B and C have them hidden). Min target 48dp; labels 13 to 28px depending on direction.

Motion rules carried from v15: idle is nearly still, motion has a cause, no overshoot, nothing over 1000 ms except the haunt run, no per-letter scale.

## 2. Pomo and ghost motion (shared base, used by all three mockups)

Pomo is a red squircle with a stem, two eyes with pupils, a small mouth. Easing names: `out` = cubic-bezier(0.23, 1, 0.32, 1), `sine` = cubic-bezier(0.45, 0, 0.55, 1), `fos` = cubic-bezier(0.4, 0, 0.2, 1).

| State | Motion | Timing and easing | Signals | Cap |
|---|---|---|---|---|
| Idle | Breath: scale 1.0 to 1.012 | 5000 ms, sine, loop | Alive and awake. Nothing to do. | 1.2 percent |
| Blink | Eyes scaleY to 0.08 and back | 140 ms every 6.4 s, fos | Attention is on the phone | none |
| Glance | Pupils shift 3px toward a card or a haunted app, hold, return | 11 s loop, 600 ms moves, fos | "Look here" without a sound or a pop | 3px |
| Notice | Head tilt 4 degrees and 2px toward a new card, hold 1.5 s, return | 12 s loop in mockup (real: once per new item), fos | A new suggestion arrived | 4 deg, 2px |
| Speaking | Sway 1.5 degrees and 1px, mouth opens and closes | 1400 ms sway, 1100 ms mouth, sine; ramp in 200 ms, out 300 ms | Pomo is answering. Paced by words, not letters. | 1.5 deg |
| Press | Scale 0.97, 90 ms in, 220 ms out | out | The tap was heard | 3 percent |
| Sleep | Breath slows to 7 s, 1.008 | 800 ms into, 700 ms out | Night or idle; touch wakes it | none |

Ghost (haunted app): white ghost silhouette with the app glyph under the eyes, same tile size as other apps.

| State | Motion | Timing and easing | Signals |
|---|---|---|---|
| Float | Body 3px up and down | 3400 ms, sine, loop | Not a normal app |
| Hem | Hem path ripples between two scallop shapes | 1800 ms, sine, alternate | Ghost is alive |
| Blink | Eyes close | 5.2 s loop, offset 1.1 s | Looks back at you |
| Ring | Faint muted ring expands 1.0 to 1.22 and fades | 4200 ms, out, ring visible only in the last 30 percent | Finds the haunted app without colour |
| Badge | Small "ghost" tag and the caption "Haunted. Tap 3 times to open." | static | Non-motion cue; reduced motion keeps it |
| Haunt run (existing) | Icon runs, 1500 ms smoothstep, bow 0.35 cell | as shipped | Unchanged |

Pomo proactive behaviours (context chips, all ask, never act, each with "Not now", one per hour, shown once): meeting soon offers a focus timer; rain offers a reminder; the usual app at this hour offers a one-tap open (Pomo never rearranges the grid); a quiet notification group offers "Clear all". Needs only the signals the user already allowed. Without notification access, the digest shows the opt-in card instead.

Reduced motion (all three): `prefers-reduced-motion` removes every animation. State is carried by pose and label only: the ghost keeps its badge and caption, Pomo changes mouth shape and gaze by a single jump, bubbles fade in 100 ms. The real app reads `ANIMATOR_DURATION_SCALE` live as v15 specifies.

## 3. Direction A: Stage

Layout model: the familiar 4 column grid, with a Pomo stage card on top of page 1. Page order: pages, then digest as the last pager page, bell dot in the page dots.
- Home: removable clock and date at the top; stage card (Pomo 92px, bubble, one primary pill, "Not now"); two app-like widgets side by side (Tasks, Focus ring); 4x3 grid with 70px tiles and 13px labels; dock with 70px tiles.
- Interaction: swipe left and right between pages; tap Pomo to open chat; long-press clock hides it; haunted app shows the ghost in its tile.
- Digest: Pomo with one sentence, "Summarised on this device" chip, the first group expanded (Open, Clear), others one-line rows with counts, "Clear all".
- API store: 2 column cards (glyph, generic name, one line, Add). Tapping a card opens a Docs panel below with Source host, Try it and Add.
- Motion: baseline table above. Pomo glances at the ghost every 11 s; the stage card is the only place Notice plays.
- Strength: lowest risk, closest to what ships. Weakness: stage card costs one grid row, glyphs are standard size.

## 4. Direction B: Thumb Deck

Layout model: one-handed. The top is a calm headline from Pomo in the serif face; apps live in the lower 60 percent in a 3 column grid; a pull-up tray holds Pomo and notifications.
- Home: clock hidden (shown as removed); big headline with Pomo 140px; one app-like widget (Next up card with Join); 3 columns, 84px tiles, 16px labels; dock 74px tiles; "Pull up for Pomo and notifications" handle.
- Interaction: swipe up anywhere on the tray opens the digest as a bottom sheet over a dimmed home. Swipe down closes. Pages swipe sideways as usual.
- Digest: sheet with a short Pomo summary, grouped cards (first has a thin green outline), "Open Messages" and "Clear all".
- API store: full width cards, one expanded with 96px glyph, Source host, Try it, "Add to Pomo"; others collapsed rows with large glyphs.
- Motion: Pomo rises 8px with the sheet (320 ms, out) and tucks behind the sheet edge. Notice plays on the headline actions.
- Strength: biggest icons and text, best reach on tall phones. Weakness: a second gesture to learn; headline zone is sparse when Pomo has nothing to say (it collapses on the next open, not live).

## 5. Direction C: Index

Layout model: a big-text list home. Apps are rows (56px glyph, 28px name), with an A to Z side rail. The grid stays available as a Deck toggle so the familiar layout is one tap away. This is the unconventional option.
- Home: search pill, Pomo row (proactive suggestion), one widget row, then app rows; favourites in the dock. Ghost rows carry a caption.
- Interaction: scrub the rail to jump; long-press a row to move it (user only); swipe left for the digest.
- Digest: timeline with a big count numeral per app and a one or two sentence summary.
- API store: one card per screen, paged sideways, glyph 132px, Try it and Add, Docs with Source host under it.
- Motion: Pomo speaks in its row with the sway state; ghost ring cue is the main way to spot haunted rows.
- Strength: largest text, easiest to read, clear to scan. Weakness: fewer apps per screen (5 to 6), departs from "familiar home first", rail overlaps the right edge of cards in the mock.

## 6. Recommendation: B, with A's grid as the fallback layout

1. Biggest icons and text and the best one-handed reach, which is the owner's ask, while page 1 still looks like a normal home screen.
2. Notifications and Pomo live in one tray, so the digest needs no extra pager page to discover and home stays quiet.
3. Pomo can be proactive without taking a grid row: the headline zone is empty on the next open when there is nothing to say.

Rollout suggestion: build A's stage and widgets first (small change), then add the B tray. Keep C's list as a Deck layout option only.

## 7. Not verified

- Mono font, Mona Sans and Instrument Serif are not embedded; the renders use system fallbacks, so line breaks will differ on device.
- Animations were checked only as a single screenshot each (virtual time 2.5 s). I did not watch the loops, so the timings are design targets.
- Reduced motion was not rendered; it is a one rule override in each file.
- No device or emulator test, no Compose cost estimate for the hem path animation.
- The stage and widget ideas were not re-searched on Mobbin this session (one Mobbin call only).
- Rendered with headless Edge at 1300x945; each PNG was inspected once or twice. Remaining known flaw: in `c.png` the letter rail sits over the right edge of the Pomo row and the focus widget.
