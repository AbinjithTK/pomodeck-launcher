# Devpost form answers: #BuildHybridAI 2026

Project: https://devpost.com/software/pomodeck-launcher (project id 1564901, draft)
Form: https://firebasehybridaihackathon.devpost.com
Deadline: Mon Nov 30 2:00 PM PT = Tue Dec 1 3:30 AM IST.
Fields below match get_submission_requirements read live on 2026-11-30. The field id is in brackets.

Already saved on the project: name, tagline, description, built_with, links (repo, latest release).
Not set: demo video URL (no video yet) and the thumbnail and gallery images.

## Custom questions

**[29971] Submitter type (individual, team, organization)**
Individual

**[29972] Submitter country of residence**
India

**[29973] Organization name (if applicable)** (required)
N/A

**[29974] What date did you start this project? (MM-DD-YY)**
11-29-26
(first commit in the repo, 2026-11-29)

**[29975] Is your project new, or did it exist before Nov 11, 2026**
New.  This project did not existing before Nov 11, 2026
(the option text has two spaces after "New." and the typo "existing"; pick it from the dropdown)

**[29976] If it existed before, explain what already existed and what you built or changed during the submission period.**
Leave empty. The project is new.

**[29977] Which Platform(s) did you use to build your project?** (multi-select)
Android
Web (Chrome)

**[29981] Explain how your project meets the main technology requirement.** (required)

```
PomoDeck Launcher calls Firebase AI Logic hybrid inference at runtime, on Android and in a Chrome page.

Android: all model calls are in HybridAi.kt.
- PREFER_ON_DEVICE for open questions (Gemini Nano when the phone has it, cloud Gemini when not). Pomo asks "Send just this question?" before any cloud call.
- ONLY_ON_DEVICE for anything written from usage data, so it cannot leave the phone. Prompt types DevicePrompt and CloudPrompt make this a compile-time rule.
- ONLY_IN_CLOUD for goal plans, chat tool calls and widget specs, only where the user has switched the cloud on.
- The chip under each answer reads the real inferenceSource from the SDK result (OnDevice.kt, sourceOf).
- Remote Config sets the cloud model name, the on-device prompt token cap and which jobs may use the cloud (AiConfig.kt).
- App Check debug provider is installed at start (PomoApp.kt).
- A local parser handles plain commands first, with no model.

Web: web/nano/app.js uses the Firebase JS SDK with the same PREFER_ON_DEVICE setting and the same chip.

Files:
https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt
https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/OnDevice.kt
https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/AiConfig.kt
https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/android/app/src/main/java/com/ajstudio/pomodecklauncher/PomoApp.kt
https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/web/nano/app.js

Honest status: no phone we have runs Gemini Nano. The green on-device chip was seen in Chrome on a PC. On Android the same code takes the cloud path and the chip is blue.
```

NOTE: the widget spec call (buildWidget) and DevicePrompt/CloudPrompt are not on the `submission` branch yet. Push first, or delete those two mentions from this answer and from the project description.

**[29978] Provide a URL to a working demo, hosted application or test build of your project.** (optional)
https://github.com/AbinjithTK/pomodeck-launcher/releases/latest

**[29980] Testing instructions or credentials the judges need to test your project, if any.** (required)

```
About 5 minutes. Any phone with Android 8 or newer. The release APK uses the author's Firebase project, so no keys are needed.

1. Install the APK from https://github.com/AbinjithTK/pomodeck-launcher/releases/latest and set PomoDeck Launcher as the home app.
2. Optional: Deck, then Privacy, then grant Usage access. Everything else works without it.
3. Tap Ask Pomo and type: open Clock. The local parser opens it and the chip says "on phone".
4. Type: why is the sky blue. Without Gemini Nano, Pomo asks "Send just this question?". Tap Send. The chip says "cloud". With Gemini Nano the chip is green.
5. Open a chat with the Pomo bubble. Flip "Use cloud for this chat" and send a message. The switch is per chat and starts off.
6. With Usage access on, type: limit Clock to 1 min, press Confirm. Use the app past the limit, go home and tap it. The pause screen shows with Open anyway.

Chrome page (shows the green on-device chip): see "Run the web Nano page" in the README. Desktop Chrome 139 or newer, enable chrome://flags/#prompt-api-for-gemini-nano-multimodal-input, restart, serve web/nano on localhost, press "Check this browser".

No phone in the project has Gemini Nano. The green on-device chip was seen only in Chrome on a PC.
```

**[29979] Provide a URL to your open-source license within your code repository.** (required)
https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/LICENSE
(Apache-2.0, shown in the repo About box, checked with gh repo view)

## Eligibility checkboxes (owner ticks these)

- [ ] [29982] Age of Majority: I, and, if applicable, all of my teammates, are at least the age of majority where I reside.
- [ ] [29983] An eligible jurisdiction: I, and, if applicable, all of my teammates, are from an eligible jurisdiction to compete.
- [ ] [29984] Not employees: I, and, if applicable, all of my teammates, are not employees, representatives nor agents of the Promotion Entities of this hackathon.

## Still open before submitting

- Video: public YouTube link, 3 minutes or less, English. Add it on the Devpost project page (the video field is empty).
- Replace `[VIDEO LINK HERE]` in README.md and docs/submission/buildhybridai.md.
- Push the code that the text describes (see the branch list in the report). Public `submission` is v1.4; the widget builder is on origin/v1.5 and local main.
- Press Submit on the form. Edits are allowed until the deadline.


## Project fields (audited 2026-11-30, saved live with update_project)

Name: PomoDeck Launcher

Tagline: A calm home screen that helps you open the apps you choose less, without locking you out

Built with: kotlin, jetpack-compose, firebase-ai-logic, gemini, gemini-nano, firebase-app-check, firebase-remote-config, android, workmanager, sqlite, javascript, chrome

Links: https://github.com/AbinjithTK/pomodeck-launcher and https://github.com/AbinjithTK/pomodeck-launcher/releases/latest

Description (markdown):

```
## Inspiration

You unlock your phone to reply to one message. A few minutes later you are somewhere else. Nobody chose that.

Blockers turn this into a fight, so people switch them off. Charts show the damage after it happens. We wanted the place you land on every unlock, the home screen, to help you remember what you came for.

To do that well, a launcher has to know your habits. That is the data nobody should send to a server. Hybrid inference fits: the personal part runs on the phone, the heavy part runs in the cloud, and you can always see which one answered.

## What it does

PomoDeck Launcher is a normal Android home screen. Your apps stay where you put them. Nothing is blocked, and nothing moves unless you say so. Pomo, a small tomato at the edge of the screen, helps.

**Calm limits**
Give an app a daily limit. When time is up, a pause screen asks if you still want it. Open anyway is always there.

**Haunted apps**
Pick an app you open too often. Tap it and the icon runs off and hides as a ghost between your other apps. Three quick taps open it. That pause is often enough.

**Pomo picks for now**
A row of apps you usually need at this hour, worked out on the phone from your own habits.

**Usage pages**
Today, the last 7 days, each app and patterns. Pomo's lines quote these real numbers.

**Ask Pomo**
Type what you want. Everyday commands like timers and open an app run with no model. Other questions try the phone first.

**Chat with cards**
Open an app, set a limit, start a goal. Anything that changes your phone shows a Confirm card first.

**Widget Studio**
Draw a box, describe a widget, and the cloud builds it once. You see the exact words first and tap Send. After that it runs on the phone with no model.

**Quick chat over any app**
Tap Pomo over another app for a short chat and one card. Swipe it away.

**First-run setup**
Nine short screens you tap through yourself. Every permission has a Not now.

**You stay in charge**
Every change has an Undo that names what it reverses. The Privacy page shows what is stored and deletes it all with one button.

## How we use Firebase AI Logic

**Local parser first**
Plain commands never reach a model.

**PREFER_ON_DEVICE**
Open questions go to Gemini Nano when the phone has it. Without it, Pomo asks "Send just this question?" and only then sends that one question to cloud Gemini.

**ONLY_ON_DEVICE**
Anything written from your usage uses this mode. A prompt type that can hold usage is accepted only by this call, so the compiler stops it from reaching the cloud.

**ONLY_IN_CLOUD**
Goal plans, chat tool calls and widget specs, only where you chose to send.

**The chip is never faked**
Under each answer, a chip reads the real inferenceSource from the SDK. Green means on the phone. Blue means cloud.

**Remote Config and App Check**
Remote Config sets the cloud model, the on-device prompt budget and which jobs may use the cloud, with safe defaults in code. App Check protects every request. On-device prompts stay under about 2,500 tokens and ask for short answers.

**Web page**
A page in web/nano uses the same setting in Chrome.

## What stays on your phone

Your usage, notes, memories, chats and limits stay on the phone. The one exception is a usage summary switch. It is off until you turn it on, and "See what is sent" shows the exact text. A question or a widget request goes to the cloud only after you tap Send.

## Challenges

**No Gemini Nano phone.** None of our phones has it, so the green chip was seen in Chrome on a PC. On Android the same code takes the cloud path and the chip shows blue. The on-device lane is covered by unit tests.

**Private by design, not by promise.** We turned the rule into prompt types so a mistake does not compile.

**A calm launcher.** Motion that explains itself, without wiggles or noise, took many passes.

**Never moving your apps.** Haunting, suggestions and widgets all had to work without changing the saved order.

## What we are proud of

A home screen you can use every day, with an honest model status, confirm cards and Undo everywhere. Over 600 unit tests, including the rules that keep personal prompts on the phone.

## What we learned

The most useful thing a model can see on a phone is also the most private. Deciding where each prompt may go, and showing that to the user, matters more than which model is largest.

## What is next

- Test the on-device lane on a phone with Gemini Nano.
- Learn a weekly rhythm for Pomo picks.
- A Pomo face with mouth shapes.

## Try it

Install the APK from the release page and set PomoDeck Launcher as your home app. Testing steps are in the README. The code is Apache-2.0. New project, first commit 2026-11-29.
```

## Audit fixes applied to the answers above

- 29981 and 29980 keep the file links to the `submission` branch. They name buildWidget and DevicePrompt, which are only on the `submission` branch after the push. Push first.
- After the v1.6 release, if the Deck is now called Settings, change "Deck, then Privacy" in the testing steps to "Settings, then Privacy".
