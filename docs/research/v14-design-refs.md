# v1.4 design references

Research only. No app code changed. Written 2026-11-30 for work item it_0f9aab4a.

## How to read this

- "Read" means I opened the page this session. Numbers in the token sheet marked (src) come from those pages. Numbers marked (mine) are my design judgement, not from a source.
- Pages I could not read: the Material 3 site pages for side sheets, motion tokens and corner scale (they returned no text), the Apple Human Interface Guidelines pages on sheets, materials and motion (no text), and any Material 3 Expressive page. I used the public Material component docs on GitHub instead, which carry the same default values for Android. So there is no Apple second opinion in this file. I do not cite anything I did not read.
- Recommendation lines name no brands. Source names appear only in the source lists.
- Project facts: product rules in `.kiro/steering/product.md`, the peek panel idea in `docs/research/v14-product-research.md` (idea 1: a side panel with at most 3 cards, a one-line ask and "Open full chat"). I did not re-read `DESIGN.md` in full for this file.
- Nothing here was tested on a device.

## Sources read

- [Side sheets, component docs](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/components/SideSheet.md): standard and modal variants, sheet edge, default shape Large, elevation 0dp, modal surface tone, example width 256dp.
- [Bottom sheets, component docs](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/components/BottomSheet.md): shape Extra Large, elevation 1dp, max width 640dp, drag handle with a 48dp minimum, modal sheets block the screen behind and dismiss on outside tap.
- [Motion theming docs](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Motion.md): easing curves, 16 duration steps, fade and fade through defaults.
- [Shape theming docs](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Shape.md): corner scale from 0 to 48dp.
- [Typography theming docs](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Typography.md): type scale and the emphasized scale.
- [Color theming docs](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Color.md): dark baseline background and surface use neutral tone 6, separate outline and outline variant roles.
- [Touch target guidance](https://support.google.com/accessibility/android/answer/7101858): 48dp minimum, 8dp apart.
- [Edge-to-edge in views](https://developer.android.com/develop/ui/views/layout/edge-to-edge): content draws behind system bars, handle overlaps with insets, tappable views must not sit under system bars.
- [Bubbles](https://developer.android.com/develop/ui/views/notifications/bubbles): floating icon expands to content, the user opts in and can block, expanded height is set by the app (the sample uses 600).
- [Calm technology principles](https://calmtech.com/): smallest possible amount of attention, inform without overburdening, use the periphery, work when it fails, the minimum technology to solve the problem, popups only for important or opted-in things.

---

## 1. Patterns and what PomoDeck should do, by area

Palette used below: bg #040507, cards #0C1017, tiles #141922, text #E8EAED, muted #8B95A5, green #05EC8C (actions), red #D03535 (Pomo only), blue #3C82E6 (cloud chip).

### 1.1 Peek panel over other apps

What the sources say
- A side sheet is supplementary content anchored to a screen edge. A standard one lives beside the main content. A modal one sits over a scrim and blocks the rest. The edge is chosen by gravity (start or end).
- Bottom sheets say the same thing for the bottom edge, and add a drag handle that needs a 48dp touch area for accessibility.
- Bubbles are the system's own pattern for "small thing floating over other apps": collapsed icon, expanded content, the user opts in, and the app must not overuse it because it covers content.
- Calm technology: give people what they need to solve the problem and nothing more, and move from the periphery to the center and back.

What PomoDeck should do
- Open from the floating Pomo as a side panel on the edge where Pomo sits. It is over other apps, so treat it as modal: dim the screen behind with a scrim of black at 52% alpha (src: the default container transform scrim is 32% black, so this is a bit darker for a dark app, mine), and close on outside tap, back, or a swipe toward the edge.
- Width: 88% of the screen, capped at 360dp (mine). Height: wraps content, capped at 70% of the screen height (mine). A side sheet default shape is Large, so use a 16dp radius on the inner edge and 0 on the screen edge.
- Surface: cards color #0C1017 on a scrim, no shadow. The panel is flat. Separation comes from the scrim and a 1dp line in #141922 (see tonal layers).
- Respect insets: pad the top and bottom by the system bar insets so nothing sits under the status or navigation bar.
- Keep it opt-in. The floating Pomo is already opt-in. The panel adds no new permission by itself.
- A small drag handle is not needed for a side panel. Give the close control a full 48dp target.

### 1.2 Cards inside the panel

What the sources say
- Cards and sheets in the docs use a single container color, one corner family, and minimal elevation. Fewer layers read as calmer.
- Calm technology says communicate without taking the person out of what they were doing.

What PomoDeck should do
- At most 3 cards. One headline line from Pomo above them, then the cards.
- Card color #0C1017, radius 16dp, padding 16dp, 8dp between cards. No border and no shadow. A selected or primary card gets a 1dp inner line in green at 40% alpha, not a glow.
- Each card has: one title line (14sp medium), one body line at most (14sp regular, muted #8B95A5 for secondary lines), and one action row. Actions are text-style or tonal pill buttons with the main action in green #05EC8C with dark text #040507.
- Every card with a change has a plain "Not now" next to the action. The same card does not return the same day.
- No icons in cards unless they carry meaning. When used, they are one-color glyphs in #8B95A5, 20dp.

### 1.3 The one-line ask

What the sources say
- A bottom sheet keeps its content within a max width of 640dp, which is a hint for line length on large screens. On a phone the panel is narrower anyway.
- Touch targets are at least 48dp.

What PomoDeck should do
- A single field at the bottom of the panel, 48dp high, tile color #141922, pill radius (full), hint text "Ask Pomo" in muted #8B95A5, send button 48dp target.
- One line only. No multi-line growth in the panel. If the answer needs more room, show "Open full chat" as a text link under the field.
- Show the real source chip (on phone or cloud) after the answer, in green or blue. Never show a chip before an answer exists.
- When a cloud send needs consent, keep the existing "Send just this question?" step inline, as a card, not a dialog.

### 1.4 Pause screen with alternatives

What the sources say
- Calm technology: a popup is for important things or things the person opted into, and technology should work even when it fails.
- The wellbeing evidence in `v14-product-research.md` (section 1) says self-monitoring helps, and people want less, not none.

What PomoDeck should do
- The pause is a short moment before a limited app opens, only for apps the user chose. It is never a block: the app opens with one tap on "Open anyway", always visible, same size as the other actions.
- Layout, top to bottom: one line from Pomo (at most 12 words), one number in plain words (for example the minutes so far today), up to 3 alternatives as tiles (#141922, 56dp high, label only), then "Open anyway" as a text button.
- Alternatives are the user's own: a note, a timer, the goal they set. No generic suggestions.
- Left aligned text, not centered. No countdown ring. A short fixed wait is allowed only if the user turned it on, and it can be skipped.
- Motion: fade in 150ms, nothing bouncy.

### 1.5 Home polish

What the sources say
- Edge-to-edge: content draws behind system bars. Handle insets so tappable things are clear of them.
- Color docs: the dark baseline uses a very dark neutral for background and surface with separate outline roles, so hierarchy comes from tone and thin lines.
- Touch: 48dp targets, 8dp apart.

What PomoDeck should do
- Draw the wallpaper area edge-to-edge behind both system bars. Pad the dock and the first row of apps by the inset values.
- Keep one-color glyphs. Grid icons off-white #E8EAED on #141922 tiles, dock glyphs green #05EC8C. Labels 12sp in #8B95A5. A tile has a 48dp minimum target even if the glyph is 24dp.
- Pomo's bubble is the only chat surface on home. It speaks from the side, one or two sentences, with a visible dismiss.
- Nothing moves by itself except the opt-in run-away motion and the bubble entrance.
- Do not add widgets or panels to home that the user did not ask for.

### 1.6 Weekly recap card

What the sources say
- Calm technology calls a good trend graph "making the invisible visible", compressed so it is quick to read, and says elegance is about comprehension, not decoration.

What PomoDeck should do
- One card, shown at most once a week, only inside the peek panel or on a pull-down, never as a notification by default.
- Content: a title ("Your week"), one sentence from Pomo, one small bar chart of 7 days (bars in #141922, today in green #05EC8C, no axis lines, day letters 11sp muted), and two numbers in plain words. No scores, no streaks, no ranking, no red.
- Actions: "Got it" and "See more". Both 48dp targets.
- The numbers come from local usage data and never leave the phone. The wording is a model job only when a model is on the phone, otherwise fixed lines.

### 1.7 Permission ask

What the sources say
- Bubbles and notification channels both keep the user in control and let them block later. Calm technology says introduce features slowly so people can get used to them.
- Edge-to-edge and touch pages say nothing on permissions. The product rules say usage reading is opt-in.

What PomoDeck should do
- Ask only at the moment the feature is needed, with one card: what it does in one sentence, what stays on the phone in one sentence, then "Turn on" (green) and "Not now". Never ask on first launch.
- After "Not now" do not ask again for that feature for 7 days (mine) unless the user taps the feature.
- Show a "Turned on" line in Settings with a one-tap off. Say plainly that the permission is changed in system settings and open that page on tap.
- No fake urgency, no dark patterns, no countdown.

---

## 2. Token sheet for v1.4

### Spacing (dp)

| Token | dp | Use |
|---|---|---|
| space-1 | 4 | icon to label |
| space-2 | 8 | gap between cards, minimum gap between touch targets (src: 8dp or more) |
| space-3 | 12 | inside chips and tiles |
| space-4 | 16 | card padding, panel side padding |
| space-5 | 24 | between groups |
| space-6 | 32 | top of a screen under the inset |

The 8dp grid is my choice. The 8dp gap between targets is from the touch target page.

### Corner radii (dp)

The source scale (src, Shape docs): 0, 4, 8, 12, 16, 20, 28, 32, 48, and full (50%). Use only these for v1.4:

| Token | dp | Use |
|---|---|---|
| radius-s | 8 | small chips, bar tops |
| radius-m | 12 | tiles, app grid tiles |
| radius-l | 16 | cards, panel inner edge (the side sheet default is Large, src) |
| radius-xl | 28 | bottom-anchored sheets (the bottom sheet default is Extra Large, src) |
| radius-full | 50% | pill buttons, the ask field, chips |

### Type (sp)

Source scale (src, Typography docs): body large 16 regular, body medium 14 regular, body small 12 regular, title medium 16 medium, title small 14 medium, label large 14 medium, label medium 12 medium, label small 11 medium, title large 22 regular, headline small 24 regular.

Use these only:

| Token | Size and weight | Use |
|---|---|---|
| title | 22 regular | screen title, weekly recap title |
| card-title | 16 medium | card title, Pomo headline |
| body | 14 regular | card body, Pomo lines, answers |
| label | 14 medium | buttons |
| caption | 12 regular | app labels, chip text, helper lines |
| micro | 11 medium | day letters in the recap chart |

Rules (mine): minimum 12sp for anything a person must read. Line height about 1.4 times the size. Never below 4.5 to 1 contrast for text: #E8EAED on #0C1017 and #8B95A5 on #0C1017 both pass by a wide margin, but check #8B95A5 on #141922 before using it for small text.

### Color layers for the dark theme (mine, using the palette)

The color docs (src) put dark background and surface at the same very dark tone and use outline roles for separation. Apply that:

| Layer | Hex | Use |
|---|---|---|
| layer-0 | #040507 | background, scrim base |
| layer-1 | #0C1017 | cards, panel surface |
| layer-2 | #141922 | tiles, the ask field, chips |
| line | #141922 at 1dp on layer-1 | card edge when needed |
| text | #E8EAED | main text |
| muted | #8B95A5 | secondary text, inactive glyphs |
| action | #05EC8C | main action, dock glyphs, on-phone chip |
| cloud | #3C82E6 | cloud chip only |
| pomo | #D03535 | Pomo only |

Elevation: use 0dp shadows everywhere. The sources set side sheets at 0dp and bottom sheets at 1dp (src). Depth comes from layers, not shadows.

### Motion

Easing curves (src, Motion docs, cubic-bezier values as listed there):

| Name | Value | Use |
|---|---|---|
| standard | 0.2, 0, 0, 1 | things that start and end on screen, such as a card re-ordering |
| standard-decelerate | 0, 0, 0, 1 | things entering |
| standard-accelerate | 0.3, 0, 1, 1 | things leaving |
| emphasized-decelerate | 0.05, 0.7, 0.1, 1 | the panel sliding in |
| emphasized-accelerate | 0.3, 0, 0.8, 0.15 | the panel leaving |
| linear | 0, 0, 1, 1 | fades only |

Durations (src): short1 50, short2 100, short3 150, short4 200, medium1 250, medium2 300, medium3 350, medium4 400, long1 450, long2 500.

Assign (mine, built from those steps):

| Moment | Duration | Easing |
|---|---|---|
| Panel in | 300ms | emphasized-decelerate |
| Panel out | 200ms | emphasized-accelerate |
| Scrim fade | 200ms | linear |
| Card appear (stagger 50ms apart, max 3) | 250ms | standard-decelerate |
| Card dismiss | 150ms | standard-accelerate |
| Button press feedback | 100ms | standard |
| Pomo bubble in | 250ms | standard-decelerate |
| Pause screen fade in | 150ms | linear |

The fade pattern in the docs uses 150ms in and 75ms out with linear easing (src). Anything frequent (taps, toggles) gets no animation beyond press feedback. When the user turns animations off, every duration above is 0 and nothing moves.

### Touch and size limits

- Touch target minimum: 48dp by 48dp, at least 8dp between targets (src).
- Panel width: 88% of screen, max 360dp (mine). The bottom sheet default max is 640dp (src), which does not apply on a phone.
- Max cards in the panel: 3 (from the product research). Max alternatives on the pause screen: 3.
- Max line length: about 40 characters on the phone for body text, and Pomo lines at most 2 short sentences (mine, from the product rule). Cards: title one line, body one line, truncate with ellipsis, full text one tap away.
- Max one new card per hour and one nudge per feature per day (mine, calm technology reading).

---

## 3. "AI slop" traits to avoid, and the better choice

| Trait | Better choice |
|---|---|
| Purple or blue-to-pink gradients, mesh blobs | Flat layers: #040507, #0C1017, #141922. One accent, green, used for actions only. |
| Glow and blur on everything | No glow. A 1dp line or a tone step for separation. A scrim only behind the panel. |
| Emoji as icons or as card decoration | One-color glyphs, 20 to 24dp, or no icon. |
| Sparkle icons to mean "AI" | Say what it did in words. Use the real source chip (on phone or cloud) after an answer. |
| A big chat box as the home screen | A normal home screen. Pomo speaks through a small bubble from the side. |
| Centered walls of text | Left aligned, one or two short sentences, 14sp body. |
| Long paragraphs in cards | One title line and one body line. Details one tap away. |
| Five or six cards at once | At most 3 cards, strongest first. |
| Cards inside cards, borders on borders | One level of card. No nested containers. |
| Everything rounded the same giant radius | The radius scale above: 12 for tiles, 16 for cards, full only for pills. |
| Big drop shadows | 0dp shadows. Tone and lines for depth. |
| Bouncy springs and wobble on every tap | The easing table above. Frequent actions get no animation. |
| Gamified scores, streaks, confetti, red alarms | Plain numbers in plain words. Red only for Pomo. |
| Shouting headlines and filler openers ("Great job!", "Let's dive in") | A calm line with a fact in it, and an easy way to say no. |
| Dark patterns in asks (countdowns, guilt text, a hidden No) | "Turn on" and "Not now" at equal size. Ask once, then wait 7 days. |
| Fake loading shimmer and fake typing | Show the answer when it is ready. Show the real status only. |
| Same layout for every screen so nothing has a place | A fixed place for each thing: Pomo bubble at the side, actions at the bottom of a card, close at the top. |
| Tiny gray text under 12sp | 12sp minimum, #8B95A5 only for secondary lines. |
| Features that nag | Each nudge once a day at most, each with "Not now". Turn off with one tap. |

---

## Not covered

- No Apple guidance, no Material 3 Expressive page, and no widget documentation were read, because the pages returned no usable text or I did not open them.
- No wellbeing app design write-ups were opened. The only wellbeing design source cited is the calm technology page.
- Numbers marked (mine) are untested defaults. The panel width, scrim strength and 7 day wait should be checked on the Redmi and the emulator.
- This is design guidance, not legal or medical advice.
