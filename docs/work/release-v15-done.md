# Release v1.5 (pre-release): done

Item it_ebfaf80d. Fixes for the QA r12 minors, branch v1.5 pushed, pre-release created. The submission branch and v1.0 to v1.4 releases were not touched.

## Fixes (paths under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`)
- m1 haunt demo icon stuck: `ui/OnboardingScreens.kt` (ChaseStage, the return after `waitForUpOrCancellation`). The return only ran when `run.value > 0f`, and a quick tap lifts before the run has moved, so the icon never came back. It now returns whenever a chase started.
- m2 empty Usage page after a failed load: `ui/UsageViewModel.kt:34` retries once after 500 ms before showing the empty text.
- m3 swipe to search: `ui/HomeScreen.kt:213` threshold 56 dp to 36 dp, since touch slop (about 8 dp) is not counted in `pull`. Flicks of about 44 dp and more open search.
- m4 landscape step 1: `ui/OnboardingScreens.kt` (HelloScreen) leaves the mini home picture out in landscape so the headline shows.
- m5 Back on replay step 1: `ui/OnboardingScreen.kt:85` Back now leaves the intro on the first screen of a replay (same as "Use it as it is"). A first-run setup still ignores Back on step 1.
- m6 platform name in copy: `domain/OnboardingCopy.kt` (65, 76, 77, 80), `ui/Deck.kt:355`, `domain/LauncherBasics.kt:17` now say "settings" or "your phone".
- m7 "1 times": `domain/PageFacts.kt` new `times(n)` used by the app and patterns lines; `ui/UsageScreen.kt` (91, 228) say "1 open".
- m8 haunted app changes slot: not changed. It matches the haunt spec but conflicts with "never move the user's apps on its own". Owner call.
- m9 label collision for one frame during a nudge: not changed (cosmetic).

Test added: `LiveAiTest.kt` `PageFactsTest` "counts say 1 time and not 1 times".

## Tests
`:app:testDebugUnitTest`: 625 tests, 0 failures, 0 errors, 0 skipped (624 before, 1 new). Counted from the result XML.

## Commit and push
- Commit `fd6a50f24475c1fa897bc00e409779191af65843` on local main, staged by explicit paths (10 files). The uncommitted `tint = Green` removal in `ui/HomeScreen.kt` Dock (another session's) was kept out of the commit and of both APKs, and put back in the working tree afterwards.
- Secret scan (`.kiro/hooks/secret-scan.ps1`): passed, 902 files. History scan of `origin/submission..main` for key patterns: 0 hits. No tracked key, db, backup or local.properties files. `local.properties` and `release/` are git-ignored.
- Pushed on its own line: `git -c credential.helper= -c "credential.helper=!gh auth git-credential" push origin HEAD:v1.5` (account AbinjithTK was already active).
- `git ls-remote origin refs/heads/v1.5`: `fd6a50f24475c1fa897bc00e409779191af65843` (same as local HEAD). `refs/heads/submission` still `c2e7406c7a6c3d346c6a03e72c4eb1d06bb3b961`.

## Release APK
- `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.5.apk` (git-ignored), 36,013,187 bytes, versionName 1.5, versionCode 16.
- SHA-256: `6CE7D73022ADAE033FE94398D02A3262B85CA6136AB745711C58C741D9959B5C`
- Signer check (apksigner verify --print-certs): certificate SHA-256 `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476`, same as v1.0 to v1.4. Subject CN=PomoDeck Launcher, O=ABINJITH TK, C=IN.
- The first release build ran out of heap in R8 with the 896 MB project setting; it was rebuilt with `-Dorg.gradle.jvmargs=-Xmx2g` on the command line only. gradle.properties unchanged.

## GitHub release
- https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.5 (pre-release, not draft, target v1.5, `--latest=false`).
- Read back with gh: asset PomoDeckLauncher-1.5.apk, size 36013187, digest sha256:6ce7d730...959b5c, same as the local file.
- `gh release list`: v1.5 Pre-release; v1.4 **Latest**; v1.3, v1.2, v1.1, v1.0 listed.

## Redmi (serial 79orjjxczl79lj75, connected)
- Debug APK (same code as fd6a50f, no dock edit) installed with `adb install -r`, no uninstall. lastUpdateTime 17:44:56 to 19:10:08.
- usage.db (read with run-as, copied out): schema 8, events 12,220 before, 12,286 after. Kept, and new events recorded.
- One force-stop and launch: no FATAL EXCEPTION in 5,000 lines of crash and main logcat. No screenshots.
- A few seconds after launch the resumed activity was a payment app the owner opened, so the launcher was not the resumed activity when I checked. Nothing was tapped.

## Not checked
- The release (R8) APK was not installed or run on any device. The fixes were not seen on screen (emulator or phone); m1, m4 and m5 are logic reads plus the unit suite only, and m1 has no unit test (it is touch and animation code).
- m2 could not be reproduced, so the retry is a guess at the cause (a failed first read).
- The `Android` word remains in `Onboarding.kt` as a brand filter list, which is intended. Other "Android" strings in code comments were left.
- Notes file `release/notes-1.5.md` is local only. This note is not in the pushed commit.
