# Onboarding: done note

Item it_60db5e94. Spec: docs/design/v15-onboarding.md. Built on local main. Nothing pushed; submission branch and releases untouched.

Commit: fd44255 (local main, explicit paths). The uncommitted edit in ui/HomeScreen.kt (another worker's, removes `tint = Green` in the Dock) was left out of the commit but is in the debug APK that was tested and installed.

## Screens built (paths under android/app/src/main/java/com/ajstudio/pomodecklauncher)

All nine, drawn over the home by ui/OnboardingScreen.kt (host, dots, ObPage, button) and ui/OnboardingScreens.kt (one composable each):
1 Hello (mini home from the person's own apps, Use it as it is), 2 Name (field, chips, Pomo reacts, button becomes Next), 3 Help with (six tiles, Pomo's face follows the last tile tapped), 4 Look (live mini home, icons, columns, side, applied through setLook), 5 Home apps (real app grid, dock apps locked, 24 limit, Clear all), 6 Pomo answers (chips from the goals), 7 Haunt demo (chase), 8 Ask first (home role, Usage access, floating Pomo, notifications, microphone, each with Not now), 9 Your home (rows tick from real work, Pomo hop, icons rise with a soft glow, Open my home), then the checklist card on the real home.

Rules held: nothing moves on a timer (60 s idle on screen 1 stayed on screen 1); the dots are the only navigation, later dots are not tappable; no Skip or Back text links (the one Use it as it is is on screen 1); no paywall, testimonials, streaks or XP; layer swallows touches so nothing reaches the home below; animations off gives cross-fades, no slide, no chase motion, no celebration.

## Changes (file:line)

- domain/Onboarding.kt: state machine (`ObStep`, `Onboarding.shouldShow/steps/next/prev/canJump/reached/primers/cleanName/pickLimit/cleanLine/moodFor/checklist/resumeStep/fallbackLine`), `OnboardingLine.pick`, `OnboardingPrompt.build` (:152), `HauntChase` physics. Spec had four files; they are one file here.
- domain/OnboardingCopy.kt: every string, goal tiles, chips, plain fallbacks.
- data/ObGate.kt:10 one answer for "setup pending" used by the screen and by the favourites seed.
- ui/OnboardingViewModel.kt: flow, `ob.*` keys, lines (on-phone only), consent card for screen 6, primers, screen 9 work (`finish` :425), checklist.
- HomeViewModel.kt:420 `applyOnboardingHome` (one Undo labelled "Undo your onboarding home"), `onboardingHomeLine`, `pomoName`, `onReplayIntro`, `onboarding` flag; the auto favourites seed now waits while setup is pending; the home offer, ghost offer and greeting stay quiet while setup is on screen.
- MainActivity.kt:133 hosts the screen and the checklist card, wires Replay and `onResume`.
- ui/Deck.kt:164 Pomo's name field and Replay intro row (Look page). domain/Deck.kt: `clearMeta("ob.")` in Delete everything, privacy line "Your Pomo name and your answers in setup".
- The Pomo name goes into the on-phone prompts only (`DevicePromptBuilder`, `Pomo.askPrompt` for the on-device ask). The cloud prompts never get it.

Onboarding lines: on-phone model through `HybridAi.askOnDevice`, 8 s timeout, plain fallback only when no model can run or the reply fails the checks (no dashes, arrows, brands, emoji, medical claims, over 160 characters). No cloud and no usage data. Screen 6 shows "Send just this question?" only when no on-device model exists; Send sends the generic chip text, Keep it here shows a plain line. Chip shows the real source.

## A15 and A17 (live lines)

- A15 peek header: `PeekCards.line` (5 templates) removed. `PeekCards.headerFacts` feeds `LineKind.PEEK` through `LiveAi.line` (overlay/PeekActivity.kt:138). Usage numbers stay on the phone: on-phone model, else plain "Today N min.", else nothing. Cloud never (PEEK is CloudMode.NEVER).
- A17 usage reply "Here is today.": the tool now returns the plain heading `USAGE_HEAD` ("Screen time today", chat/Tools.kt), and `ChatViewModel.liveUsage` (:243) replaces it with a live `USAGE_REPLY` line (on phone or facts). Same rules.

## Tests

`gradlew :app:testDebugUnitTest`: 624 tests, 0 failed (was 592 plus later work; 32 new). New: domain/OnboardingTest.kt (shouldShow for fresh, done, fav_seeded, home.asked, events, replay; steps; next/prev; canJump; reached; primers table; cleanName; pickLimit; fallbacks; moods; cleanLine; line pick; late line never swaps; prompt contents and size; chase inside stage and at most 4 movers; checklist; resume; copy lint; Delete everything clears `ob.`; name only in on-phone prompt; PEEK and USAGE_REPLY lanes). Old PeekCards.line tests replaced.

## Emulator evidence (qa_pomo, API 36, no on-device model)

Fresh install (uninstall, then install): screen 1 stayed put for 60 s; name Moss gave "Nice to meet you, Moss." (fallback) and Next; goals changed the face; Look chips changed the mini home (checked in a capture); apps screen preselected 12, Clear all and a single pick gave "1 on home"; "Open camera" answered instantly with chip on phone; "Wind down tonight" showed the consent card, Keep it here gave the plain line; chase: holding a touch on the ringed icon sent it to the corner and shoved a neighbour (capture), "Told you." appeared; primers Not now x4; screen 9 rows done, "This is your home. Ask me anything, or just use it." with Undo; Open my home showed Calendar plus the dock, checklist "Setup 3 of 6" (six because the home primer was skipped); Undo brought all apps back.
Upgrade: old build (ab5b403) installed, seeded (`layout.fav_seeded=1`), then `install -r` of the new build: home shown directly, no onboarding, no `ob.` keys, no checklist.
Replay: Deck, Look page shows Pomo's name and Replay intro; Replay opens screen 1.
Captures only at 540x1200. Every adb call ran as a child process with a hard timeout. Freed 1.5 GB of old emulator scratch in F:\DevCache\tmp\AndroidEmulator (F: had 2 GB free and the emulator refused to start).

## Redmi (79orjjxczl79lj75)

`adb install -r` over the existing app, no uninstall. usage.db events 12166 before, 12214 after (kept). `layout.fav_seeded=1` and `home.asked=1` kept, no `ob.` keys written, onboarding not shown. Launcher is the resumed activity, 0 "FATAL EXCEPTION" in a 5000 line logcat. lastUpdateTime 2026-11-30 17:44:56. No screenshots. The phone was unplugged for a few minutes mid-run and came back.

## Not checked

- On-device model lines (neither phone has one): quality, the reject rules on real text, name reaction, goal line, haunt line and home line were all seen only as plain fallbacks.
- Real OS dialogs (home role, Usage access, overlay, notifications, microphone) were not granted or denied; only Not now was tapped. Return-from-settings handling is untested.
- Dot taps, system back, rotation, process death resume, font scale 1.3, TalkBack, animations off, Delete everything on a device, Replay finishing with no change.
- Celebration (hop, rise, glow) played but was not captured; the chase return over 1.4 s was not captured.
- Phone behaviour of any of it (MIUI blocks scripted taps).
- Dots are about 42 dp wide by 48 dp high with nine steps (the spec said 48 dp square, which does not fit a 360 dp screen).
- Three quick taps note on the haunt demo is built, not tapped.
- Checklist items "Choose your home apps" tick from `layout.fav_seeded`, so a phone that used Use it as it is ticks it after the usual seed.
