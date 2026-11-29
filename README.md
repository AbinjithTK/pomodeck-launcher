# PomoDeck Launcher

An Android home screen that looks and works like a normal one, with a small side agent called Pomo.

Your apps stay where you put them. Nothing is blocked and nothing is hidden without a way back.

## What it does

- **A normal home screen.** Your apps, a dock, a grid. Familiar first.
- **Pomo, the side agent.** Pomo talks in a small bubble from the side of the screen. One or two warm sentences, never an order. There is no chat box.
- **Haunted apps.** Pick an app you want to open less. It slips away from your finger. "Open anyway" is always there.
- **Ghost apps.** An app you have not opened for weeks fades into a ghost in its own spot. It is still one tap away.
- **Swipe-down search.** Find an app or ask for something in plain words.
- **Local agents.** Small helpers that run on the phone for everyday jobs.
- **Hybrid AI.** Short requests run on the phone when the phone can do it, and in the cloud when it cannot. A chip shows which one answered, read from the real result.
- **Private by default.** Usage data, notes and typed asks stay on the phone. Only goal text goes to the cloud. Usage Access is opt-in.

## Screenshots

TODO: home screen
TODO: Pomo bubble
TODO: haunted app
TODO: ghost apps
TODO: swipe-down search
TODO: on-phone and cloud chip

## Build

Needs JDK 17 and the Android SDK (compileSdk 36, minSdk 26).

1. Create a Firebase project and register the Android app `com.ajstudio.pomodecklauncher`.
2. Create `android/local.properties` (it is git-ignored) and add these keys with your own values:
   - `firebase.projectId`
   - `firebase.appId`
   - `firebase.apiKey`
   - `firebase.cloudModel` (optional)
3. Register the App Check debug token for your build in the Firebase console.
4. From the `android/` folder, run the debug assemble task with the Gradle wrapper.

Without the keys the launcher still works. Pomo says the AI is not set up yet.

Never commit `local.properties`, `google-services.json` or `web/nano/config.js`. The secret scan hook in `.kiro/hooks/` checks for them.

## How Kiro was used

The `.kiro/` folder is part of the repo.

- **Steering** (`.kiro/steering/`): `product.md` holds the product rules, palette and Pomo's voice. `tech.md` holds the stack, build limits and the on-device prompt budget. Every session followed them.
- **Specs** (`.kiro/specs/`): each feature has requirements, a design and tasks, starting with ghost apps. The code was built from the tasks.
- **Hooks** (`.kiro/hooks/`):
  - Secret scan on save and after each agent turn. It looks for Google API keys, Firebase app ids, private keys, `local.properties` and `config.js`, and prints file names only.
  - Debug build, started by hand only, so two builds never run at once on a low-memory PC.

## License

Apache License 2.0. See `LICENSE`. Fonts and other assets are listed in `NOTICE`.
