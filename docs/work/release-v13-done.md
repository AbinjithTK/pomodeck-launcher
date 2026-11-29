# Release v1.3: done

## Fixes (QA r9)
- m1: `TimeWaste` never prints a raw package name. With no label it says "an app" ("An app has been open..." at the start of a line). Home launchers (package contains "launcher" or ".home") are skipped. This is a name check, marked as a shortcut in the code.
- m2: the chat hint now reads "Try: open Clock, limit an app to 30 min, or how much did I use my phone today."
- M1: Deck limits row. Minus and plus are 48dp boxes with descriptions, Remove sits on its own line below (48dp high), and Remove asks "Remove this limit?" with Remove and Cancel.
- m3: read the code. `setHaunted(off)` clears only that app's haunt and spot (`tracker.wake(pkg)`, `clearSpot(pkg)`), so I found no cause in code for Voice Search turning normal. Added a test that clearing one spot leaves the other, and that the other still draws as a ghost. The QA observation may have been a stale haunt on the emulator. Not reproduced.
- m4: `ChatStore.dropEmptyThreads()` removes empty "New chat" threads. It runs when the chat opens, when going back to the list, when starting a new chat and when opening another thread (the opened one is kept). Leaving the app with an empty thread removes it at the next open.
- m5: Privacy copy lists chats and limits as on the phone, and says the per-chat cloud switch sends each typed message plus up to two earlier typed lines. The Delete everything dialog lists chats and app limits.
- m6 (guide line about fast triple taps): not done, QA called it by design.

## Tests
- `testDebugUnitTest`: 245 tests, 0 failures, 0 errors (239 before, 6 new in `ReleaseV13FixesTest`: m1 x3, m3, m4 x2). Counted from the build/test-results XML after the run.
- Secret scan hook: passed, 343 files.

## Commits
- Fixes: `913c324`. Docs and specs: `950014d`. This note is committed on top; the pushed head is below.

## Docs
README, DESIGN.md, both submission texts, and specs: haunted-apps and edit-home requirements updated, new `.kiro/specs/agent-chat` and `.kiro/specs/app-limits`. They say the Nano lane is unit-tested only and no phone I have has Nano. The em dash and arrow scan of the changed docs found none.

## APK
- `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.3.apk` (git-ignored), 35,664,461 bytes, versionName 1.3, versionCode 14, built from `950014d`.
- SHA-256: `E85AD01745B8C48BF18D8F5BED085C006471D18A0F5481B05BFD6F1CF1221AD8`
- Signer check (apksigner verify --print-certs): certificate SHA-256 `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476` for both v1.2 and v1.3, the same key as v1.0 to v1.2.

## Redmi
- Not connected (`adb devices` listed nothing). No install, no usage.db event comparison, no FATAL check. The last Redmi check was by the agent-core worker: v5 to v6 upgrade kept 10,953 events.

## Not verified
- The release APK itself was not installed or run anywhere.
- The Remove confirm and the 48dp targets were not tapped on a device after this build (compile and unit tests only).
- The m3 symptom was not reproduced.
- Everything in qa-r9 "could not test" still stands: Nano lane, haunt run in motion, notification path, pause on the Redmi, a cloud tool call that changes something.

## Pushed and released
- Pushed with the GitHub CLI account AbinjithTK as a one-command credential helper (no global git config change), branch submission, 0ec9cf6 to b297a7f.
- Remote head (git ls-remote origin refs/heads/submission): `b297a7f859f231c47011d96c14aec57bd1ba1ade`. Tag v1.3 points to the same commit (gh api).
- Release: https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.3 (Latest, not draft, not prerelease). Read back with gh: asset PomoDeckLauncher-1.3.apk, 35,664,461 bytes, state uploaded, digest sha256:e85ad017...221ad8, same as the local file.
- v1.0, v1.1 and v1.2 untouched (still listed, v1.2 asset 35,598,301 bytes).
- This section was added after the push and is not in the pushed commit.
