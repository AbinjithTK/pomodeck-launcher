# PomoDeck Launcher

An Android home screen that looks and works like a normal one, with a small side agent called Pomo. It helps with whatever you want to get done.

Your apps stay where you put them. Nothing is blocked and nothing is hidden without a way back.

Repo: https://github.com/AbinjithTK/pomodeck-launcher

## Features

- **A normal home screen.** Paged app grid, a dock, one-colour glyph icons. Original icons are one switch away.
- **Pomo, the side agent.** A floating Rive face that speaks in a speech bubble from the side. One or two warm sentences. Pomo asks, never orders. There is no chat box.
- **Swipe-down search.** Find an app, or type an everyday request like "timer 25 min" or "remind me to call mum at 6". Pomo runs it.
- **Haunted apps.** Pick an app you want to open less. It slips away from your finger twice, then opens. "Open anyway" is always there.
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

- Usage data, notes and facts never leave the phone.
- Typed asks try the on-device model first. If the phone has none, Pomo asks "Send just this question?" and only Send sends that one question, plus goal text, to the cloud.
- Goal text powers the home line. Working on cloud steps send goal and step wording.
- Usage Access and notifications are opt-in, and each is asked once.
- The Deck Privacy page shows real counts and has "Delete everything on this phone".

## Download

Signed APK: https://github.com/AbinjithTK/pomodeck-launcher/releases/latest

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
- **Specs** (`.kiro/specs/`): requirements, design and tasks for ghost apps, haunted apps, local agents, Pomo memory, the Deck, Working on and the web Nano page. Tasks show what is done and what is still to check by hand.
- **Hooks** (`.kiro/hooks/`): a secret scan on save and after each agent turn that prints file names only, and a debug build started by hand.

## License

Apache License 2.0. See `LICENSE`. Fonts and other assets are listed in `NOTICE`.
