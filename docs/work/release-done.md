# Signed release APK: done

## The APK
- Path: `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.0.apk` (the `release/` folder is git-ignored)
- Size: 35,530,689 bytes
- SHA-256: `A587D36A6E91B980FB18677DFCCEB83687072E9F46F748C9409BBE748152CE43`
- Version 1.0 (code 10). Signed with APK Signature Scheme v2, `apksigner verify` says Verifies. Signer certificate SHA-256: `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476`.
- Built with R8 and resource shrinking on (`assembleRelease`).

## Signing
- Keystore: `F:\Abin\Buildhybridai\secrets\pomodeck-release.jks` (PKCS12, RSA 2048, valid about 27 years). `secrets/` was already git-ignored (checked with `git check-ignore`).
- Passwords and alias are in `android/local.properties` (git-ignored) under `release.*`. Without them the release build is simply unsigned. Nothing was printed or committed.
- Back up the keystore and its passwords yourself. If it is lost, future updates cannot be signed with the same key.

## Build config (commit by explicit paths)
`android/app/build.gradle.kts`, `android/app/proguard-rules.pro`, `.gitignore` (added `release/`).
- Keep rules: Rive (native callbacks), the two Workers. Firebase, AndroidX and WorkManager use their own consumer rules. No Room is used.
- `Log.v/d/i` are stripped in release. The code has no `Log` calls at all, so usage data, notes and asks are not written to logcat. The App Check debug provider still prints its own debug secret to logcat, which is a library behaviour.
- `-PsignWithDebug=true` signs the same minified build with the debug key. It exists only so the R8 output can be tested on the Redmi, which has the debug build installed.
- R8 prints Kotlin metadata warnings (Kotlin 2.4 is newer than this R8). The build succeeds and the app runs.

## App Check finding (read only, nothing changed)
- Project `fb-ailogic26vrt-3305`, app `1:613126209527:android:312442d6fcb3462777f8f2` (com.ajstudio.pomodecklauncher).
- App Check API, services list: empty. `firebaseml.googleapis.com` (the service behind Firebase AI Logic) has no enforcement mode set, which means not enforced. The other two AI service names returned 400 because App Check does not manage them.
- So today a judge's phone using the debug provider is not blocked: its unregistered debug token is only recorded, and cloud calls should work. I could not prove this on a second phone (the only emulator image is arm and does not start).
- Risk: if the owner turns enforcement on later, every phone except the Redmi would get 403 until its debug token is registered. The proper fix is the Play Integrity provider, but it only works for apps installed from Google Play, not a sideloaded APK. Recommendation: leave enforcement off for the judging window, and do not switch providers. Both are changes only the owner should make.

## Verified on the Redmi (Note 8 Pro)
- Installing the release-key APK over the current app failed with INSTALL_FAILED_UPDATE_INCOMPATIBLE (different signature from the debug build). Nothing was uninstalled, so usage.db is intact.
- Instead, the same minified R8 build signed with the debug key installed over the app (Success), launched, MainActivity resumed, and no FATAL, AndroidRuntime or class-not-found lines in logcat. Home screen rendered correctly.
- Pomo's home line arrived with the chip "cloud": the Firebase AI cloud path answers from the R8 build ("Afternoon! Want to pick one tiny thing to tackle today, or just coast?").
- The phone now has that debug-signed minified build installed, not the release-key APK.

## Not verified
- The release-key APK itself was never run. Same code and R8 config as the tested build; only the signature differs.
- A fresh install on a phone with no registered App Check token.
- Taps, Deck, tasks and notifications under R8 (MIUI blocks adb input). Rive face showed on home; WorkManager workers and Firebase were not exercised beyond launch and one cloud answer.
- To test the real APK on the Redmi, the debug build must be uninstalled first, which deletes usage.db (it holds about 9,800 events that Android partly re-supplies; memories, helpers and tasks were empty). Owner decision.

## NOTICE
No change needed for this item.
