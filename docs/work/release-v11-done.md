# Release v1.1: done

## Commits
- Fix and docs commit: `79c79ef18416a56c329c3f0c77acc1dfdd8aaf4d` (on top of 1e055b8).
- Pushed head, from `git ls-remote origin refs/heads/submission`: `79c79ef18416a56c329c3f0c77acc1dfdd8aaf4d`. Tag v1.1 on the remote points to the same commit.

## Fixes (QA r7)
- #2 Quiet check-ins default Off (`CheckIn.isOn` now needs "1"). The Deck shows "Needs Usage Access. Without it check-ins do nothing." whenever access is missing. Existing installs that never touched the switch are now Off.
- #3 `PrivacyCopy.CLOUD` no longer says a check-in sends anything. It now says check-ins never send anything.
- #4 `VoiceCopy.CHECKINS_LINE` is the one source, used by the Deck. `OVERLAY_LINE` removed (unused).
- #8 Undo names the change: "Undo hide Ask Pomo", "Undo move X", "Undo add X to dock". New `home/UndoLabel.kt`, label saved in meta so it survives a restart. Pomo's "to undo, press Undo" lines no longer quote the old label.
- #5 (cold start shows empty tiles for a few seconds) not done: not cheap.
- Also: `docs/work/release-done.md` had a Firebase app id in it (the secret scan flagged it). I replaced it with a placeholder. The id is still in git history on the remote (it is a public client id that ships inside every APK, not a secret).

## Tests
- `testDebugUnitTest`: 186 tests, 0 failures, 0 errors (181 before, plus UndoLabelTest 3 and the changed CheckInTest case, and others already counted).

## Redmi (79orjjxczl79lj75, debug build, every adb call under a timeout)
- Before: usage.db `user_version` 5, events 10343 (pulled with run-as, binary safe).
- After `adb install -r` of 1.1 debug and launch: `user_version` 5, events 10434 (more events read on launch, none lost). Package shows versionCode 11, versionName 1.1. MainActivity started (cold 3.1 s). No FATAL or AndroidRuntime lines in logcat.

## APK
- Path: `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.1.apk` (git-ignored)
- Bytes: 35,581,917
- SHA-256: `2799023B5BEF7042DE5A2516BD126564CD1FBE530F609CCFB1EEE263C503C88B`
- versionCode 11, versionName 1.1. `apksigner verify` says Verifies (v2). Signer certificate SHA-256 `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476`, the same as v1.0.

## Docs
README.md, DESIGN.md, docs/submission/buildhybridai.md and kiroween.md updated for edit home with undo, Pomo layout suggestion, ghost hop, floating Pomo, moods and read-aloud, opt-in Live voice, quiet check-ins and the switches page. They say plainly that the new Pomo face file is not in 1.1. New specs: `.kiro/specs/edit-home` and `.kiro/specs/pomo-living`. Test count in the submission text is now 186. The em dash, arrow and brand scan of the changed docs found none (Firebase names were already there as the product the app uses).

## Release
- URL: https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.1
- Read back with gh: not draft, target 79c79ef, asset PomoDeckLauncher-1.1.apk 35,581,917 bytes, state uploaded.
- v1.0 still exists with PomoDeckLauncher-1.0.apk (35,530,689 bytes), untouched.

## Not committed on purpose
android/a7.err, android/t7.err, docs/review/, docs/work/qa-r7/ and other untracked work notes, screenshots and mockups. The secret scan hook passed (247 files) before the commit.

## Not verified
- The release APK itself was not installed or run (the Redmi has the debug-signed build; installing the release key needs an uninstall that would delete usage.db). It is the same code as the tested debug build, built with R8.
- The new Undo label and the Needs Usage Access line were not seen on screen (MIUI blocks adb taps). They are covered by unit tests and a compile only.
- Existing Redmi state after the default change: not looked at in the Deck.
- Everything in qa-r7 "could not test" still stands: face moods, lip-sync audio, a real Live voice reply, page turn by drag, layout suggestion on screen.
