<img src="docs/img/logo.png" alt="PomoDeck" width="240">

# PomoDeck Launcher

An Android home screen that looks and works like a normal one, with a small side agent called Pomo. It is for anyone who wants to open a few chosen apps less and stay in charge of their own phone.

Your apps stay where you put them. Nothing is blocked and nothing is hidden without a way back.

Repo: https://github.com/AbinjithTK/pomodeck-launcher
Demo video: [Watch on YouTube](https://youtu.be/WAWJYgwSQvU)

## Screenshots

Taken on a phone with the launcher in front.

| Home | Ghost apps | Chat |
|---|---|---|
| ![Home screen with a big clock, one-colour icons, a dock and Pomo at the edge](docs/img/home.png) | ![Home screen where two apps show as ghosts](docs/img/ghost-apps.png) | ![Chat with the cloud switch on and an answer labelled on phone or cloud](docs/img/chat.png) |

## Where Firebase AI Logic is used

All model calls are in `android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt`.

| What | Mode | Where |
|---|---|---|
| Open questions and short lines | `PREFER_ON_DEVICE` | [HybridAi.kt:41-45](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L41-L45), [139-148](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L139-L148) |
| Typed asks and wording built from usage | `ONLY_ON_DEVICE` | [HybridAi.kt:50-54](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L50-L54), [104-136](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L104-L136) |
| Goal plans and chat tool calls | `ONLY_IN_CLOUD` | [HybridAi.kt:59-63](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L59-L63), [82-86](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L82-L86) |
| The chip that shows the real `inferenceSource` (compared as the SDK enum) | none | [OnDevice.kt `sourceOf`](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/OnDevice.kt), [HybridAi.kt:108, 123, 145](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L108) |
| On-device state: ready, downloading, busy (quota), unsupported, error, from `OnDeviceModelStatus` and the SDK exception types | none | [OnDevice.kt](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/OnDevice.kt), [HybridAi.kt:116-137](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt#L116-L137) |
| Remote Config: cloud model name, on-device prompt token cap, which jobs may use the cloud (defaults in code) | none | [AiConfig.kt](android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/AiConfig.kt), [PomoApp.kt](android/app/src/main/java/com/ajstudio/pomodecklauncher/PomoApp.kt) |
| App Check debug provider | none | [PomoApp.kt:25](android/app/src/main/java/com/ajstudio/pomodecklauncher/PomoApp.kt#L25) |
| Browser version with the same setting | `PREFER_ON_DEVICE` | `web/nano/app.js` |

A parser handles commands first. A model is used only for open questions and plans.

## Installing

If Play Protect blocks the install:
1. Open the Play Store, tap your profile picture, then Play Protect.
2. Tap the gear icon and turn off "Scan apps with Play Protect".
3. Install the APK again.
4. Turn the scan back on after installing.

No account is needed. With a computer, you can also run: adb install PomoDeckLauncher-1.7.apk

## Testing instructions

About 5 minutes on any phone with Android 8 or newer. The release APK uses the author's Firebase project, so no keys are needed.

1. Install the APK from https://github.com/AbinjithTK/pomodeck-launcher/releases/latest and set PomoDeck Launcher as the home app.
2. Optional: Deck, then Privacy, then grant Usage access. Everything else works without it.
3. Tap Ask Pomo and type `open Clock`. The parser opens it and the chip says "on phone".
4. Type `why is the sky blue`. Without Gemini Nano, Pomo asks "Send just this question?". Tap Send and the chip says "cloud".
5. In the chat, flip "Use cloud for this chat" and send a message. It is per chat and starts off.
6. With Usage access on, type `limit Clock to 1 min` and press Confirm. Use the app past the limit, then tap it from home to see the pause screen with Open anyway.

No phone in the project has Gemini Nano, so the green on-device chip was seen only in Chrome on a PC.

## Features

- **A normal home screen.** Paged app grid with a name under every icon, a dock, a big clock, one-colour glyph icons. Original icons are one switch away.
- **Edit your home.** Long-press empty space. Drag icons, drop one on the dock (five places), hide the Ask Pomo button. The Undo button names what it reverses, like "Undo hide Ask Pomo". Nothing moves unless you move it.
- **Pomo layout suggestion.** With Usage Access on, Pomo may offer once a day to make page 1 calmer, in words, with Apply and Not now. Apply can be undone. No app is hidden or removed.
- **Pomo, the side agent.** A face that speaks in a speech bubble from the side. One or two warm sentences. Pomo asks, never orders. Tap Pomo to open the chat. While Pomo types a reply the face gives a small pulse with each letter. The face file in the app has no mouth, so there are no mouth shapes yet.
- **Floating Pomo.** An optional bubble over other apps. Drag it, tuck it to a thin red line, tap to bring it back. Off until you turn it on.
- **Live voice.** Optional. Turn it on and talk with Pomo. It asks for the microphone only then, and your voice goes to the cloud while it is on. Off at every start.
- **Quiet check-ins.** Optional. A few times a day Pomo looks at your usage on the phone, by rules only, and may leave one line for when you open home. No cloud, no model. Needs Usage Access. Off until you turn it on.
- **Pomo switches.** One place in the Deck (Privacy page) for Speak replies, Live voice, Floating Pomo and Quiet check-ins, each with a plain line on what stays on the phone.
- **Chat with tools and cards.** Ask Pomo to open an app, move an app, set a limit, show your screen time, start a goal, or remember something. Anything that changes something shows a Confirm card first and runs only on the button. Cards use a small subset of the A2UI card format, drawn by a small renderer in the app. Threads stay on the phone, and you can delete one or all.
- **Three lanes, with honest status.** Offline words first, then the on-device model, then the cloud. The cloud lane is off in each chat until you switch it on for that chat. The offline lane and the cloud lane were run on an emulator. The on-device (Nano) lane is unit-tested only: no phone I have has Gemini Nano.
- **App limits (opt-in).** Set a limit in chat or in the Deck. When you open that app from home after the day is used up, a calm pause screen asks if you want to do something else, with a big Open anyway. Off until you set one, and only needs Usage Access. A once-a-day reminder is a notification only if you already allowed notifications. Usage insight shows today and the last 7 days.
- **Swipe-down search.** Find an app, or type an everyday request like "timer 25 min" or "remind me to call mum at 6". Pomo runs it.
- **Haunted apps.** Pick an app you want to open less. On a tap the icon runs past its neighbours, turns into a ghost and stays in a neighbour cell, with its name. The saved order of your apps never changes. Three quick taps open it. "Open anyway" is always there.
- **Ghost apps.** With Usage Access on, an app unopened for 21 days fades into a ghost in its own spot. One tap still opens it.
- **Local agents.** Small helpers on the phone read your usage and point out one thing at a time, such as how often you check an app or how late you stay on the phone.
- **Pomo memory.** Say "remember: I like tea" or "forget tea". Pomo also learns which tips you accept. You can see, edit and delete all of it.
- **Deck.** Helpers (simple timed rules), Look, Memory and Privacy in one place. Long-press empty space on home to open it.
- **Working on.** Give Pomo a bigger goal like "prepare for Friday's exam". It makes a plan, checks in over the days, and asks before it opens a timer or alarm.
- **Web Nano page.** A small page in `web/nano/` that shows the same on-device first idea in the browser.

## How the hybrid AI works

1. Everyday commands are read by `LocalParser` first. It is instant and works offline. No model is used.
2. Everything else goes through Firebase AI Logic with `PREFER_ON_DEVICE`. If the phone has Gemini Nano, it answers there. If not, the cloud model answers.
3. A typed ask tries the on-device model first. On a phone without it, Pomo asks "Send just this question?" and only Send sends that one question, plus goal text, to the cloud.
4. Anything built from your usage data is on-device only. If there is no on-device model, the helper keeps its own plain wording.
5. Long plan steps in Working on are cloud only and send goal and step wording.
6. A chip under an answer shows where it came from: green "On this device" or blue "Cloud". It reads the real `inferenceSource` from the result.
7. Every call is single turn, short, and asks for 256 tokens or fewer.

## Privacy

- Usage data, notes, facts, chats and limits stay on the phone, with one exception you choose (next point).
- The usage summary switch is off until you turn it on in Deck, Privacy, or say yes when Pomo offers it once. When it is on, and only on a phone with no on-device model, a short summary goes with a home line, a usage line or a question you send or a cloud chat message: today's total, a usual day, late night time, your top three apps, quick checks and pickups. Never raw events, minute-by-minute logs, notes or facts. "See what is sent" shows the exact text. Turning it off stops sending at once, and Delete everything turns it off.
- Typed asks try the on-device model first. If the phone has none, Pomo asks "Send just this question?" and only Send sends that one question, plus goal text, to the cloud.
- The cloud switch in a chat is per chat and starts off. With it on, each message you type and up to two of your earlier typed lines go to the cloud. Nothing from your app list or limits goes in, and usage goes only as the summary above, if you turned it on.
- Goal text powers the home line. Working on cloud steps send goal and step wording.
- Usage Access and notifications are opt-in, and each is asked once. Floating Pomo, Speak replies, Live voice and Quiet check-ins are off until you turn them on.
- Live voice sends your voice to the cloud while it is on, and Pomo is told only who it is, never your usage, notes or goal. Quiet check-ins never send anything.
- The Deck Privacy page shows real counts and has "Delete everything on this phone". It also deletes chats and limits.

## Download

Signed APK (version 1.7): https://github.com/AbinjithTK/pomodeck-launcher/releases/latest

New in 1.7: home in sections, a store of ready-made connections for widgets, an optional notification summary, a clock you can hide, Settings in six plain sections, and a quick menu when you hold Pomo.

New in 1.6: ask Pomo for a widget in chat, see it as a card and put it on home with Undo.

New in 1.5: an opt-in usage summary for the cloud (off by default) with a "See what is sent" view.

The app uses the original Pomo face. A newer face with mouth shapes exists in the repo but is not in the app, because it shows a splash from the animation tool. Until a face without it is ready, Pomo speaks with a small pulse instead of mouth shapes.

## Build

Needs JDK 17 and the Android SDK (compileSdk 36, minSdk 26).

1. Create a Firebase project and register the Android app `com.ajstudio.pomodecklauncher`.
2. Create `android/local.properties` (git ignores it) and add these keys with your own values:
   - `firebase.projectId`
   - `firebase.appId`
   - `firebase.apiKey`
   - `firebase.cloudModel` (optional)
3. Register the App Check debug token for your build in the Firebase console.
4. From the `android/` folder, run the debug assemble task with the Gradle wrapper. Run the unit tests with the Gradle wrapper test task.

Without the keys the launcher still works. Pomo says the AI is not set up yet.

Never commit `local.properties`, `google-services.json` or `web/nano/config.js`. The secret scan hook in `.kiro/hooks/` checks for them.

## Run the web Nano page

1. Copy `web/nano/config.example.js` to `web/nano/config.js` and fill in the keys by name with your own values.
2. In desktop Chrome 139 or newer, enable `chrome://flags/#prompt-api-for-gemini-nano-multimodal-input` and restart. Keep about 22 GB free for the model.
3. From `web/nano/`, start a static server on localhost, for example `python -m http.server 8765 --bind 127.0.0.1`.
4. Open `http://127.0.0.1:8765/`, press "Check this browser", then "Download the model" if offered.
5. Press "Ask Pomo". The chip is green when the browser model answered and blue when the cloud did.

Without a local model the page still answers from the cloud.

## How Kiro was used

The `.kiro/` folder is part of the repo.

- **Steering** (`.kiro/steering/`): `product.md` holds the product rules, palette and Pomo's voice. `tech.md` holds the stack, build limits and the on-device prompt budget.
- **Specs** (`.kiro/specs/`): requirements, design and tasks for ghost apps, haunted apps, local agents, Pomo memory, the Deck, Working on, the web Nano page, edit home, living Pomo, the chat agent and app limits. Tasks show what is done and what is still to check by hand.
- **Hooks** (`.kiro/hooks/`): a secret scan on save and after each agent turn that prints file names only, and a debug build started by hand.

## License

Apache License 2.0. See `LICENSE`. Fonts and other assets are listed in `NOTICE`.
