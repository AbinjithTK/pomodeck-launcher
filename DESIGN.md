# PomoDeck Launcher: design

A normal Android home screen with a small side agent called Pomo. Familiar first. Nothing is blocked, nothing is hidden without a visible way back, and the user's apps never move on their own.

## Home screen

- A big clock and date at the top, then the app grid in pages with a name under every icon. Swipe sideways to change page. Dots show the page.
- A dock at the bottom with the phone's own Phone, Messages, Camera and Browser apps, each with a name. Quick buttons Search, Ask Pomo and Deck use one drawn glyph style.
- App icons are one-colour glyphs by default. The user can switch to the original icons in the Deck.
- Swipe down anywhere to search. Long-press empty space to edit home. The Deck opens from its own button, from Search, and from Pomo.
- Background: near black with a faint light and a static grain tile drawn once.

## Edit home

- Long-press empty space. Icons wiggle. Hold an icon and drag: others ease aside, the page turns when held at a side edge, and a drop on a dock place puts it in the dock (five places).
- Quick buttons Search, Ask Pomo and Deck sit above the dock. Ask Pomo can be hidden. Search and Deck stay on.
- Undo and Done sit at the bottom. Undo names what it reverses, for example "Undo hide Ask Pomo", and keeps one change for 24 hours.
- Only a drop or a button tap saves. Loading never moves anything. With animations off, icons do not wiggle and moves snap.
- Pomo may offer a calmer page 1 once a day, only with Usage Access, in words, with Apply and Not now. Apply uses the same Undo.

## Pomo

- Pomo is a face on the home screen. It has moods (calm, happy, concerned, thinking while it waits for a model, listening during Live voice). If the animation cannot load, a plain red circle stands in.
- The app uses the original face file (res/raw/pomo.riv). It has no mouth, so while Pomo speaks the face gives a small pulse with each letter, and it stays still when animations are off. If a file named pomo_launcher.riv is ever added, the app uses it and sets its mood and mouth values.
- Speak replies (off by default) reads a reply with the phone's own voice, and the face pulses with the words.
- Live voice (off by default, off at every start) asks for the microphone only when turned on. Your voice goes to the cloud while it is on. Pomo is told only who it is.
- Floating Pomo (off by default) is a small bubble over other apps. It hides on the launcher's own home. Drag it to an edge to tuck it to a thin red line. Its notification has Hide Pomo and Hide for today.
- Quiet check-ins (off by default, needs Usage Access) run rules on the phone a few times a day and leave at most one line for the next time home is shown. No model and no cloud.
- Pomo speaks in a speech bubble that peeks in from the side. One or two warm sentences. Pomo asks, never orders. Tapping Pomo opens a chat. Chats stay on the phone.
- One line shows at a time. Lines have a priority and a time to live, so a newer or more important line takes the bubble.
- Long-press Pomo's face to open the Deck. Tap it to open the chat. The floating Pomo opens the chat on a tap, and a hold gives a one-line ask whose answer can open its thread.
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
- Privacy: what stays on the phone, real counts, Usage access, and "Delete everything on this phone" behind a confirm. The Pomo switches section here holds Speak replies, Live voice, Floating Pomo and Quiet check-ins, each with one plain line about what stays on the phone. When Usage Access is missing, the check-ins line says "Needs Usage Access".

## Chat agent

- The chat has a thread list and threads, stored in usage.db (version 6). A new chat left empty is removed when you leave it. Delete one thread or all of them. "Delete everything" in the Deck clears chats and limits too.
- Pomo can use tools: open an app, move an app, set a limit, show usage, start a goal, search, remember, forget, note, goal, alarm, timer, call. A tool that changes something shows a Confirm card and runs only on its button, which checks the call again. Moves keep the usual Undo.
- Answers can carry cards: text, button, row, column, list, card, app chip, toggle and confirm. This is a small subset of the A2UI card format, drawn by the app's own renderer. An unknown part draws nothing.
- Three lanes: (1) offline phrases and `LocalParser`, (2) the on-device model with one JSON tool call, (3) the cloud with function declarations, one request, where only the returned call is read and run on the phone. Tool results are never sent back to the cloud.
- Status of the lanes: offline and cloud were run on an emulator. The on-device lane is unit-tested only (prompt size and parsing). No phone I have has Gemini Nano.
- A cloud switch in each chat is off by default. Typed text goes to the cloud only with that switch on or after Send on a single question. Usage, the app list, limits and Pomo's earlier replies never go in.

## App limits

- Off until you set one, in chat or in the Deck. Needs Usage Access.
- Opening a limited app from home after the day's time is used shows a calm pause screen: one line that asks, the minutes today, a large Open anyway and a smaller Not now. Nothing locks and nothing counts down.
- A once-a-day reminder is a notification only if notifications were already allowed. It reads "Pomo check-in" on the lock screen.
- Usage insight shows today and the last 7 days per app, and offers to set a limit with a confirm.
- Deck limits list: on/off switch, minus and plus (48dp targets), and Remove, which asks once.

## Ghosts and haunted apps

Both are opt-in and neither blocks anything.

- Ghost apps: with Usage Access on, an app not opened for 21 days fades to a ghost in its own spot. Tap opens it at once. Long-press offers Bring back, Lay to rest (Android's own uninstall screen) or Leave it.
- Haunted apps: the user picks an app to open less. On a tap the real icon runs past its neighbours, turns into a ghost and stays in a neighbour cell with its name. The neighbour is drawn in the ghost's real cell. This is a drawing only, so the saved order and Undo never change. The spot is kept in `haunt_spot` and is chosen once, at most three a page. Three quick taps open it. Stop haunting clears only that app. After opening, the app rests for 20 minutes and Pomo offers "Open anyway". Long-press always opens.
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

- Stay on the phone: usage events, sessions, insights, notes, facts, learned weights, helpers, tasks, chats and limits.
- Go to the cloud: goal text for the home line, your typed messages in a chat that has the cloud switch on (plus up to two earlier typed lines), one typed question only when the user taps Send on it, and goal and step wording for cloud steps in Working on.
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

- Small and calm. Icons wiggle only in edit mode. Ghosts drift 2 dp over 2.6 seconds. Haunted icons shimmer slowly.
- Pomo's bubble peeks in with a soft spring and hops a little for each new line.
- With animations turned off in Android, ghosts and haunted icons stay still.

## Copy

Plain words. No em dashes, no arrows. A unit test scans the Kotlin source for them.
