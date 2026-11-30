# Release v1.4: done

## Fixes (QA r10)
- M1: swipe toward the panel's edge closes it. `PeekSwipe.closes` (pure): drag over 25 percent of the panel width or a fling over 1200 px/s toward the edge. `PeekPanel` uses a horizontal `draggable`; a short drag snaps back. Motion durations stay 0 when animations are off (unchanged).
- M2: the panel follows the newest Pomo line in the day's thread (`PeekFollow.newest`), so the offline line or the cloud answer replaces "Sending just that question." A cloud "search" call in the panel is not run as a web search. The same message is asked again as plain text (`ChatPrompts.cloudText`, `panelMode` set by `PeekActivity`) and the answer shows in the panel.
- m1: `PeekAnswer.showText` hides the line when the card already draws it (text or title).
- m2: Keep it here says "Okay. That question stayed on your phone." (`Warm.KEPT_LOCAL`, in chat too). Cancel keeps the old line.
- m3: Delete everything text now ends "...chats, app limits and side panel settings from this phone."
- m4: versionName 1.4, versionCode 15.
- m6: header is recomputed after Not now. "Open full chat" sits outside the scroll area. After Start 25 min the focus card says "A 25 minute round is running." with no buttons for 25 minutes (`peek.round` meta, cleared by Delete everything). Header then reads "A round is running. I'm here if you need me."
- Skipped as asked: m5, m7.

## Tests
- `testDebugUnitTest`: 277 tests, 0 failures, 0 errors (270 before, 7 new in `ReleaseV14FixesTest`). Counted from the result XML.
- Secret scan (powershell `.kiro/hooks/secret-scan.ps1`): passed, 445 files.

## Checked on screen (emulator qa_pomo copy, port 5590, -gpu host, debug build of the fixed code)
- M1: swipe 400 px toward the edge closed the panel (Contacts resumed). A slow 80 px drag left it open.
- M2: airplane mode, ask, Send: panel showed "I can't reach my helper right now. Try again in a bit." with chip "on phone". Online, Send: panel showed the cloud answer with the "cloud" chip and stayed over Contacts.
- m1: "Set goal" confirm no longer repeats the line (checked after the final build). m2: Keep it here line seen. m3: dialog text seen on screen.
- m6: Not now changed the header to "I'm here if you need me."; Start 25 min then Start opened the clock, and the reopened panel showed the running card and header; with the keyboard open "Open full chat" stayed visible.
- Remote Config: the app's activated cache on the emulator holds template_version_number_key 1 with cloud_jobs, cloud_model and ondevice_prompt_token_cap. The app logs nothing on success.
- Screenshots (540 px wide) are in `docs/work/release-v14/`, not committed.

## Not checked
- The "search" answer path was not triggered on screen: the cloud answered the time question as plain text, so the new search branch ran only as code. No test covers it.
- Reduced motion on screen, the blocked-start fallback, Android 14 and 15, no Nano lanes.
- The release APK was built and signer checked but not installed or run.
- Redmi 79orjjxczl79lj75 was not connected (`adb devices` showed only the emulator), so no install, no usage.db count, no FATAL check there.

## Docs
README download line and a 1.4 sentence, and `docs/submission/buildhybridai.md` APK line and "Built since Nov 11" paragraph updated to 1.4. No em dashes, en dashes or arrows in either.

## APK
- `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.4.apk` (git-ignored), 35,730,523 bytes, versionName 1.4, versionCode 15, built from c2e7406.
- SHA-256: `C342B30929EAE37029CF893CBD252DA8E0909076831D756B83A5006F4512A7E6`
- Signer (apksigner verify --print-certs): certificate SHA-256 `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476`, same as v1.3 and v1.0 to v1.2.

## Pushed and released
- Commit `c2e7406` (fixes, docs, test, qa-r10 note; staged by explicit paths). Pushed with `git -c credential.helper= -c "credential.helper=!gh auth git-credential" push origin HEAD:submission` (no global config change), 68a3819 to c2e7406. `git ls-remote origin refs/heads/submission` returned c2e7406c7a6c3d346c6a03e72c4eb1d06bb3b961.
- Release: https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.4 (Latest, not draft, not prerelease, target submission). Read back with gh: asset PomoDeckLauncher-1.4.apk, 35,730,523 bytes, uploaded, digest sha256:c342b309...12a7e6, same as the local file.
- v1.0 to v1.3 untouched (listed, v1.3 no longer Latest).
- This note is not in the pushed commit.
