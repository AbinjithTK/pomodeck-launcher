# PomoDeck Launcher: design

A normal Android home screen with a small side agent called Pomo. Familiar first. Nothing is blocked, nothing is hidden without a visible way back, and the user's apps never move on their own.

## Home screen

- Clock and date at the top, then the app grid in pages. Swipe sideways to change page. Dots show the page.
- A dock at the bottom with the phone's own Phone, Messages, Camera and Browser apps.
- App icons are one-colour glyphs by default. The user can switch to the original icons in the Deck.
- Swipe down anywhere to search. Long-press empty space to open the Deck.
- Background: near black with a faint light and a static grain tile drawn once.

## Pomo

- Pomo is a floating bubble with a Rive face (sleep, wake, work, done). If the animation cannot load, a plain red circle stands in.
- Pomo speaks in a speech bubble that peeks in from the side. One or two warm sentences. Pomo asks, never orders. There is no chat box and no message history.
- One line shows at a time. Lines have a priority and a time to live, so a newer or more important line takes the bubble.
- Long-press Pomo's face to open the Deck. Tap it to type a short ask.
- Pomo never claims to be human or a doctor.

## Search run by Pomo

- Swipe down opens search. Typing finds apps first (start of name, start of a word, letters in order).
- Everyday commands are read by `LocalParser` first, instantly and offline: timers, alarms, notes, goal, "remember", "forget", and "prepare for ..." plans.
- Only what the parser cannot read goes to the model.
- A "Deck" row opens the Deck.

## Deck

A full-screen page with four pages and a floating pill nav.

- Helpers: simple rules read as one sentence, and the "Working on" card for long tasks.
- Look: icon style, columns, Pomo side, ghost apps (fade or leave), Halloween style, "Turn off all haunting".
- Memory: what Pomo knows, each row marked "you told me" or "learned from your week". Edit or forget any row. A switch stops learning.
- Privacy: what stays on the phone, real counts, Usage access, and "Delete everything on this phone" behind a confirm.

## Ghosts and haunted apps

Both are opt-in and neither blocks anything.

- Ghost apps: with Usage Access on, an app not opened for 21 days fades to a ghost in its own spot. Tap opens it at once. Long-press offers Bring back, Lay to rest (Android's own uninstall screen) or Leave it.
- Haunted apps: the user picks an app to open less. The first two taps within 8 seconds make the icon slip away. The third opens it. After opening, the app rests for 20 minutes and Pomo offers "Open anyway". Long-press always opens.
- "Turn off all haunting" in the Deck stops every dodge.

## Hybrid routing

- Everyday commands: `LocalParser`, no model.
- Short asks and Pomo lines: Firebase AI Logic with `PREFER_ON_DEVICE`. Gemini Nano answers when the phone has it. Otherwise the cloud model answers.
- Anything built from usage data: on-device only. If the phone has no on-device model, the agent keeps its own plain text.
- Typed asks: the on-device model first. Without one, Pomo asks "Send just this question?" and only Send sends that one question, plus goal text.
- Big plan steps in Working on: cloud only, built from goal and step wording.
- The chip under an answer shows the real `inferenceSource` from the result: green "On this device" or blue "Cloud". It is never faked.
- Every call is single turn, under about 2,500 tokens in, and asks for 256 tokens or fewer.

## Privacy split

- Stay on the phone: usage events, sessions, insights, notes, facts, learned weights, helpers and tasks.
- Go to the cloud: goal text for the home line, one typed question only when the user taps Send on it, and goal and step wording for cloud steps in Working on.
- Usage Access is opt-in and asked once with a "Not now".
- Notifications are opt-in and asked once, only for a task with a wait.
- Firebase keys live in `android/local.properties`, which git ignores.

## Palette

| Use | Colour |
|---|---|
| Background | #040507 |
| Cards | #0C1017 |
| Tiles | #141922 |
| Text | #E8EAED |
| Muted text | #8B95A5 |
| Green: actions, on-phone chip, dock | #05EC8C |
| Red: Pomo only | #D03535 |
| Blue: cloud chip | #3C82E6 |

## Type

- Instrument Serif for the clock and Deck headings.
- Mona Sans for body text.
- JetBrains Mono for chips and small labels.
- All three are open fonts. See `NOTICE`.

## Motion

- Small and calm. Ghosts drift 2 dp over 2.6 seconds. Haunted icons shimmer slowly.
- Pomo's bubble peeks in with a soft spring and hops a little for each new line.
- With animations turned off in Android, ghosts and haunted icons stay still.

## Copy

Plain words. No em dashes, no arrows. A unit test scans the Kotlin source for them.
