# v1.7 APK for the video

UPDATE 00:57: PomoDeckLauncher-1.7.apk at the same path is now the FINAL release build. It includes Settings and the quick menu, is 36,224,277 bytes, has SHA-256 542F9980026E450140CDACD4FD74E3F16295D8964B1D26C2DF18163E99327D61, and is the same file as the v1.7 GitHub release asset. See release-v17-done.md. The step A details below are history.

## Step A build (history)

APK: F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.7.apk

- Built from origin/submission 6513eff plus b3ad1cb (version bump only: versionName 1.7, versionCode 18), worktree F:\Abin\bh-wt-v17
- Size: 36,207,893 bytes
- SHA-256: 921ECF87FBD2090A80A42E9889CDB8429341C7EE7EB4D57454E99F296E055AE2
- Signer certificate SHA-256: 18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476 (same as v1.0 to v1.5)
- Built 2026-11-30 before tests and smoke. This file is replaced by the step B build if Settings and the quick menu land; check release-v17-done.md.

Install keeping data: adb install -r F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.7.apk


## Step A results (00:20 IST)

- Unit tests: 776 pass, 0 fail.
- emulator-5670, release APK:
  - Upgrade over v1.5: data kept, no onboarding again.
  - Fresh install walk: all 9 steps, cloud answer with the cloud chip, haunt demo.
  - Home: sections DAILY, WORK, All apps.
  - Deck: notification digest switch, Look, Privacy.
  - A drawn Counter widget placed on the widget page, and its + works.
  - Delete everything: no FATAL in the crash buffer, process alive.
- Not checked on screen: the API store, the For now and Your patterns sections (they need usage data), hiding the clock, the chat card Put on home (I used the Draw it path).
- Minors: the bubble line "Want apps you stopped using to fade into ghosts? I'd need Usage access. It" is cut mid-sentence. The Counter widget's Reset button is clipped at the widget's bottom edge. Onboarding "6 on home" while 9 apps are ticked.
