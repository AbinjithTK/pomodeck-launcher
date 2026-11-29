# PomoDeck Launcher: Kiroween 2026 submission

Category: Costume Contest
Repo: https://github.com/AbinjithTK/pomodeck-launcher
Demo video: [VIDEO LINK HERE]
Android APK (version 1.3): https://github.com/AbinjithTK/pomodeck-launcher/releases/latest

## Tagline

A home screen with friendly ghosts that help

## What it is

PomoDeck Launcher is an Android home screen. It looks like a normal one, dressed up for Halloween. The costume is real, but every spooky part does a job.

## The costume: spooky design that helps

**Ghost apps**
An app you have not opened in 21 days fades in place. It turns into an outline at low opacity and drifts a little. You notice the apps you forgot without a nag. One tap still opens it. Long press for three choices: Bring back, Lay to rest, Leave it. Lay to rest opens Android's own uninstall screen, so you confirm. The launcher removes nothing itself.

**Haunted apps**
Pick an app you want to open less. Tap it and the real icon runs past its neighbours, turns into a ghost and stays in a neighbour cell, with its name under it. Three quick taps open it. It is a small pause that makes you ask if you meant it. Open anyway and long press always open it at once. Stop haunting puts that one app back. Nothing is ever locked.

**The ghost stays**
The ghost spot is only a drawing. Your saved order and Undo never change, and at most three ghosts sit on a page. It stays put after a restart. With Android animations off, it simply appears.

**Resting after a visit**
After you open a haunted app it rests for 20 minutes. Pomo offers Open anyway if you tap it again.

**Pomo the helper**
Pomo is a small face that speaks in a short bubble. It says things like "Shopping hasn't been opened since October." It asks and never orders.

**Pomo comes with you**
Tap Pomo, or the floating Pomo, to open the chat. Pomo can float over other apps, and it can talk. Floating Pomo, Speak replies, Live voice and Quiet check-ins are all opt-in and sit together in the Deck. The face pulses a little with each letter while it talks.

**Halloween ghost style**
A switch in the Deck turns the ghost look on or off. Turn off all haunting is one tap.

**You are in control**
- Ghosts need Usage Access, which is off until you grant it.
- Your app grid never moves on its own. You can edit it, and Undo names what it reverses.
- Usage data, notes and facts never leave the phone. A typed ask goes to the cloud only if you tap Send on that one question, or switch the cloud on for that one chat.

## Why the design is built this way

- Grayscale phones cut screen time by about 28 to 38 minutes a day in published studies, so icons are one colour glyphs.
- A short pause before opening a chosen app cut opens by 37%, and by 57% after six weeks (Gruning and colleagues, PNAS 2023, https://www.pnas.org/doi/10.1073/pnas.2213114120).
- Mild friction beat locking people out by about 16% (University of Michigan, 2024, https://news.engin.umich.edu/2024/05/managing-screen-time-by-making-phones-slightly-more-annoying-to-use/).

The ghosts use gentle friction and never block, which is what these studies point to. The effects are modest, so we say calm and control, not a cure.

## How Kiro was used

**Steering**
Two files in .kiro/steering set the rules for every session.
- `.kiro/steering/product.md` holds the product rules: never block, never hide without a way back, opt-in for usage and slowing apps, the colour palette, Pomo's voice, and the privacy split.
- `.kiro/steering/tech.md` holds the stack, the model and token limits, and the build setup.
Both are set to always be included, so the agent follows them without being reminded.

**Spec**
`.kiro/specs/ghost-apps/` has requirements.md, design.md and tasks.md. The requirements are written as 11 EARS criteria, such as "WHEN the user long-presses a ghost THE launcher SHALL show one line and three choices". The design names the files and the Android calls used. Tasks are ticked off as they are built, and the ghost code was written from this spec.

**Hooks**
Three hooks in .kiro/hooks guard the repo.
- `secret-scan-on-save.kiro.hook` runs the scan when a source, config or doc file is saved.
- `secret-scan-on-agent-stop.kiro.hook` runs it after every agent turn, so keys are caught before any commit.
- `build-debug-apk.kiro.hook` builds the debug APK when asked, after checking no other build is running.
The scan itself is `.kiro/hooks/secret-scan.ps1`. It prints file names only, never the secret.

**Agent sessions**
Kiro Crew ran the work as separate agent sessions, each with one job and a short report in docs/work: memory and learning, the Deck app, long tasks, and the Chrome demo page, edit home and the living Pomo. A planning review in docs/review checked the plan before building. The agents read the steering files and wrote tests as they went. 245 unit tests pass.

**Research with Kiro**
`docs/RESEARCH_AND_KIROWEEN.md` records the studies behind the design, with sources.

## Built with

- Kiro
- Kotlin and Jetpack Compose
- Firebase AI Logic and Gemini
- Android WorkManager
- SQLite
