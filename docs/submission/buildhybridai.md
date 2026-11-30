# PomoDeck Launcher: #BuildHybridAI 2026 submission

Repo: https://github.com/AbinjithTK/pomodeck-launcher
Demo video: [Watch on YouTube](https://youtu.be/WAWJYgwSQvU)
Android APK (latest release): https://github.com/AbinjithTK/pomodeck-launcher/releases/latest
Chrome demo page: web/nano in the repo

## Tagline

A calm home screen that helps you open the apps you choose less, without locking you out

## Short description

Take someone who opens the same one or two apps far more than they mean to. They pick those apps in PomoDeck Launcher. From then on, the apps they chose open a little more slowly, with a calm pause screen and a big Open anyway button, and a seven-day usage view shows how it is going. Nothing is blocked, and your usage stays on the phone.

PomoDeck Launcher is a normal Android home screen with a small helper called Pomo. Pomo answers short asks on the phone when it can and in the cloud when it must. A chip shows which one really answered. Your usage, notes, facts, chats and limits stay on the phone. The one exception is a usage summary switch that is off until you turn it on and shows the exact text first. A typed ask tries the phone first, and Pomo asks "Send just this question?" before anything goes to the cloud.

## The story

### What it is

PomoDeck Launcher replaces your home screen. It looks familiar: apps in a grid, a dock, a search box. Your apps never move on their own. Nothing is blocked and nothing is hidden without a way back.

Pomo is a small face on the home screen. It talks in a short speech bubble, one or two sentences. It asks, it never orders. Tap Pomo to open a chat. In the chat Pomo can use tools, and show small cards for the answer.

### Who it helps

People who want to open a few chosen apps less and stay in charge of their own phone. They do not want a blocker that locks them out or a launcher that rearranges their apps.

- The pause screen asks once and always lets them open the app.
- The usage view shows today and the last 7 days, read on the phone.
- Pomo answers short questions and sets timers, and says where each answer came from.

It also suits anyone who wants an assistant on the phone without handing over their usage data.

### How hybrid inference works

Every ask goes through three steps.

**Step 1: LocalParser first.**
Everyday commands like set a timer, call someone, open an app, or "remember: I like tea" are read by plain code on the phone. This is instant and works offline. No model is used.

**Step 2: PREFER_ON_DEVICE.**
Anything the parser cannot read goes to Firebase AI Logic with the PREFER_ON_DEVICE setting. If the phone has Gemini Nano, the answer is made on the phone.

**Step 3: Automatic cloud fallback.**
If the phone has no on-device model, the same call goes to Gemini in the cloud. The screen looks the same either way.

**The chip tells the truth.**
Under each answer a chip reads the inferenceSource that Firebase AI Logic returns. Green means on this device. Blue means cloud. It is never set by hand.

**Per job routing.**
Jobs built from usage data use ONLY_ON_DEVICE, so they cannot leave the phone. Jobs that need a longer plan use ONLY_IN_CLOUD. The chat agent has three lanes: offline words first, then the on-device model with one JSON tool call, then the cloud with function declarations. In the cloud lane only the returned call is read and run on the phone, and tool results are never sent back. Every call is single turn and short, with prompts kept under about 2,500 tokens and answers kept to 256 tokens or less.

### The privacy split

Stays on the phone (the usage summary switch below is the only exception):
- App usage and the ghost app list
- Notes and memories
- Chats and app limits
- Helper rules and task progress

Goes to the cloud:
- Goal text, for example "prepare for Friday's exam"
- One typed question, only when the phone has no on-device model and you tap Send on it
- Your typed messages in a chat where you switched the cloud on. The switch is per chat and starts off. Up to two earlier typed lines go too. Nothing from usage, your app list or limits.
- Goal and step wording for cloud steps in Working on
- The words you type to ask for a widget, only after you tap Send on a sheet that shows the exact text
- Your voice, only while you have turned Live voice on. Pomo is told only who it is.
- A short usage summary (today's total, late nights, repeat opens, top three apps), only if you turn on the usage summary switch. It is off by default. "See what is sent" shows the exact text. Never raw events, notes or earlier lines.

Quiet check-ins never send anything.

The Privacy page in the Deck shows real counts of what is stored and has one button to delete everything on the phone.

### What Pomo can do

**Chat with tools and cards**
Ask Pomo to open an app, move an app, set a limit, show your screen time, start a goal or remember something. A change shows a Confirm card first and runs only on its button. Cards are drawn by the app. Threads stay on the phone and you can delete one or all.

**App limits (opt-in)**
Set a limit in chat or in the Deck. After the day's time is used, opening that app from home shows a calm pause screen with a big Open anyway. Nothing locks. Off until you set one, and it needs Usage Access. A once-a-day reminder is a notification only if you already allowed notifications. Usage insight shows today and the last 7 days.

**New home**
Bigger tiles with a name under every icon and dock icon, a big clock, and quick buttons Search, Ask Pomo and Deck.

**Floating Pomo opens the chat**
A tap on the floating bubble opens the chat. A hold gives a one-line ask whose answer can open its thread.

**Ask box**
Type what you want. Common commands run offline in LocalParser. The rest goes to the model.

**Working on**
Give Pomo a goal like "prepare for Friday's exam". The cloud makes a plan once. Then the phone handles the daily steps: a wait until 09:00, an offer to start a 25 minute timer, a short check-in. Steps that touch an app always ask you first.

**Memory**
Pomo remembers what you tell it and what works for you. You can read, edit or forget any item. A switch turns learning off.

**Helpers**
Simple rules you write, like "At 22:00 on weekdays, say a line". There is no hide, lock or auto-close action.

**Ghost apps**
With Usage Access turned on, apps you have not opened in 21 days fade in place. One tap still opens them. Long press to bring back, lay to rest, or leave it. Usage Access is optional and off until you grant it.

**Haunted apps**
Pick an app you want to open less. Tap it and the real icon runs past its neighbours, turns into a ghost and stays in a neighbour cell with its name. Three quick taps open it. After you open it, it rests for 20 minutes. Stop haunting puts that one app back. "Open anyway" and long press always open it right away.

**One colour icons**
Icons are drawn as one colour glyphs. Studies below link grayscale phones to less screen time.

**First-run setup**
Nine short screens you tap through yourself, with progress dots you can tap. Pomo reacts as you name it, pick goals and choose a look. Every permission has a Not now. Replay it any time from the Deck.

**Usage pages**
Today, the last 7 days, each app and patterns, read on the phone. Pomo's lines quote these real numbers, and the chip shows where each line came from.

**Widget Studio**
Draw a box on your home, describe the widget, and the cloud builds it once as a small checked spec. You see the exact words first and tap Send. The phone then runs it with no model. A widget can read a web service you connect (keys stay sealed on the phone) or a tool server, and every action asks you first.

**Edit your home**
Long-press empty space to drag icons, use five dock places and hide the Ask Pomo button. The Undo button names what it reverses, like "Undo hide Ask Pomo". Nothing moves unless you move it.

**Pomo layout suggestion**
With Usage Access on, Pomo may offer once a day to make page 1 calmer. It says each move in words, and you choose Apply or Not now. Apply can be undone. No app is hidden or removed.

**The ghost stays**
The ghost spot is a drawing only. Your saved order and Undo never change. It stays after a restart.

**Moods and reading aloud**
Pomo's face gives a small pulse with each letter as a reply types. With Speak replies on, the phone's own voice reads it too.

**Live voice**
Optional. Turn it on to talk with Pomo. The microphone is asked for only then. It is off every time the app starts.

**Floating Pomo**
Optional bubble over other apps. Drag it to an edge to tuck it into a thin red line.

**Quiet check-ins**
Optional. A few times a day Pomo reads your usage on the phone by rules and may leave one line for when you open home. Needs Usage Access.

**Pomo switches**
Speak replies, Live voice, Floating Pomo and Quiet check-ins sit together in the Deck on the Privacy page. All are off until you turn them on.

**The Deck**
Helpers, Look, Memory and Privacy in one place, opened by long press on Pomo or on empty home space.

### What needs a model and why

Plain code handles commands: the parser opens apps, sets timers and saves notes, so those never wait on a model. A model is used for open questions and for plans, which code cannot write. Wording built from usage data runs ONLY_ON_DEVICE by design, so private data has a technical reason to stay on the phone, and if the phone has no model the helper keeps its own plain line. The cloud gets only goal text and the one question the person chose to send.

### Built since Nov 11 and what existed before

The repository's first commit is dated 2026-11-29, so all code in it was written during the hackathon window. No earlier version of this launcher or its history is in the repo, and no other app was forked. Third-party fonts and libraries are listed in NOTICE. The Android work is the launcher, chat agent, memory, app limits, ghost and haunted apps and the Deck, plus the Chrome page in web/nano. Later versions added a small side panel that opens when Pomo is tapped over another app, plain on-device status lines (downloading, busy, not available), cloud routing values from Remote Config with safe defaults, a first-run setup, usage pages, live lines from real usage, and Widget Studio.

### Research behind the design

- Holte and Ferraro (2020) found that a grayscale phone setting cut screen time by about 38 minutes a day in college students. Source: https://www.researchgate.net/publication/340421051_True_colors_Grayscale_setting_reduces_screen_time_in_college_students
- A 2026 cross-over trial found about 28 minutes a day less with grayscale. Source: https://pubmed.ncbi.nlm.nih.gov/42518736/
- Dekker and Baumgartner (2023) found grayscale raised perceived control and lowered stress, with no change in sleep or productivity. Source: https://journals.sagepub.com/doi/10.1177/20501579231212062
- Gruning and colleagues (PNAS, 2023) tested a short pause before opening a chosen app. People gave up 36% of the time, opened those apps 37% less, and 57% less after six weeks. Source: https://www.pnas.org/doi/10.1073/pnas.2213114120
- University of Michigan (2024) found mild friction worked about 16% better than locking people out. Source: https://news.engin.umich.edu/2024/05/managing-screen-time-by-making-phones-slightly-more-annoying-to-use/

These effects are modest, so we claim calm and control, not better sleep. They are why PomoDeck uses gentle friction and never blocks an app.

### How it was built

- Kotlin and Jetpack Compose for the launcher.
- Firebase AI Logic (firebase-ai 18.2.0) with firebase-ai-ondevice 16.0.0-beta08, App Check debug provider.
- Plain Kotlin logic for the parser, memory, helpers, tasks and ghost rules, kept pure so it can be unit tested. Over 600 unit tests pass, including the rules that keep usage-based prompts on the phone.
- A local SQLite database with step by step upgrades that never drop data.
- WorkManager wakes long tasks for the cloud and wait steps.
- A Chrome page in web/nano uses the Firebase JS SDK with the same PREFER_ON_DEVICE setting and the same chip.

### Honest status of on-device

On-device was shown in Chrome on a PC through the web page, where the chip reads the SDK's inferenceSource. The Android test phone has no Gemini Nano, so the Nano lane of the chat agent is unit-tested only (prompt size and parsing). The offline and cloud lanes were run on an emulator. On that phone the same code takes the cloud path and the blue chip shows. The Android app is built to use Gemini Nano on phones that have it, with no change in the app.

The app uses the original Pomo face. It has no mouth, so there are no mouth shapes yet.

### Challenges

- Gemini Nano is only on some phones. We built so the app works the same without it, and the chip shows what happened.
- On-device calls are single turn, with a small token limit and a per app quota. We kept every call short and moved loops, memory and scheduling into plain code. The app is the agent. The model is a function.
- Some work runs only while home is on screen, so Pomo does its thinking when you look at the home screen and waits otherwise.
- Keeping usage data off the cloud meant splitting each prompt by source, so cloud prompts hold goal text, step wording or the one question you chose to send, and nothing else.

### What's next

- Test on a phone with Gemini Nano and record the green chip on Android.
- Run the chat agent's Nano lane on a phone that has Gemini Nano.
- A Pomo face with mouth shapes and no splash.
- Ghost lines written by the on-device model.
- An iOS version.

## Form answers

- **Organization name:** N/A
- **Start date:** 2026-11-29 (first commit)
- **New or existing:** New
- **Platforms:** Android, and Web (Chrome)
- **How it meets the main requirement:** Firebase AI Logic hybrid inference is called at runtime in `android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt`. The full answer text is in `docs/submission/devpost-form.md`.
  - `PREFER_ON_DEVICE` for open questions and short lines.
  - `ONLY_ON_DEVICE` for wording built from usage.
  - `ONLY_IN_CLOUD` for goal plans, chat tool calls and widget specs.
  - The chip reads the real `inferenceSource`.
  - App Check debug provider and Remote Config: `PomoApp.kt` and `AiConfig.kt`.
- **Demo video:** [Watch on YouTube](https://youtu.be/WAWJYgwSQvU)
- **License:** Apache 2.0, `LICENSE` in the repo root.

## Testing instructions

Takes about 5 minutes. A phone with Android 8 or newer is enough. The release APK uses the author's Firebase project, so no keys are needed.

1. Download and install the APK from https://github.com/AbinjithTK/pomodeck-launcher/releases/latest and press Home. Choose PomoDeck Launcher as the home app.
2. Optional: open Deck, then Privacy, and grant Usage access to see ghost apps and the usage view. Everything else works without it.
3. Tap Ask Pomo. Type `open Clock` and send. The offline parser opens the app and the chip reads "on phone".
4. Type an open question such as `why is the sky blue`. On a phone without Gemini Nano, Pomo asks "Send just this question?". Tap Send. The answer shows a blue "cloud" chip. On a phone with Gemini Nano the same ask is answered on the phone with a green chip.
5. Open a chat with the Pomo bubble. Flip the "Use cloud for this chat" switch and send a message. The switch is per chat and starts off.
6. Needs Usage access from step 2. In the chat type `limit Clock to 1 min` and press Confirm on the card. Use that app for a couple of minutes, go home and tap it. The pause screen appears with Open anyway. This flow was run on an emulator (see docs/work/limits-done.md).

Honest status: no phone in the project has Gemini Nano, so the green on-device chip was seen only in Chrome on a PC through web/nano.

## Built with

- Kotlin
- Jetpack Compose
- Firebase AI Logic
- Gemini (cloud) and Gemini Nano (on device)
- Firebase App Check
- Android WorkManager
- SQLite
- JavaScript and Chrome built in AI for the web demo
- Kiro
