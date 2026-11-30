# Judge round 3: PomoDeck Launcher vs #BuildHybridAI 2026

Judge: independent worker session, 2026-11-30 about 03:30 IST. Read only. No code changed, nothing committed, no emulator or phone used. I wrote none of this code. Deadline: Tue Dec 1 2026 03:30 IST, about 24 hours away.

## 0. Rules and what I could check live

- Live Devpost rules: I fetched https://firebasehybridaihackathon.devpost.com/rules and got HTTP 403. So the rules below are from `docs/HACKATHON_BRIEF.md` (Devpost MCP read of 2026-11-25), not checked against the live page today. Someone should read the live rules and form once before submitting.
- `git ls-remote https://github.com/AbinjithTK/pomodeck-launcher.git refs/heads/submission` returned `c2e7406c7a6c3d346c6a03e72c4eb1d06bb3b961`. This matches the expected commit.
- `gh release list` shows "PomoDeck Launcher 1.4, Latest, v1.4, 2026-11-29T21:56:05Z", with v1.0 to v1.3 still listed.
- `gh release view v1.4`: not draft, target `submission`, one asset `PomoDeckLauncher-1.4.apk`, 35,730,523 bytes, state uploaded, digest `sha256:c342b309...12a7e6`. This matches the digest in `docs/work/release-v14-done.md`.
- Local working tree has 27 untracked or changed paths, all docs and screenshots, none of them public. They do not affect the judged code.

## 1. Stage 1 checklist

| Item | Status | Evidence |
|---|---|---|
| Public repo | Pass | https://github.com/AbinjithTK/pomodeck-launcher, branch `submission` at c2e7406 (ls-remote above). |
| Open-source license | Pass (not re-read in the About box today) | Apache-2.0 per rounds 1 and 2, `LICENSE` in tree. |
| Firebase AI Logic imported and called at runtime | Pass | `android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt:39-45, 48-54, 57-63, 76-86` build four `generativeModel`s with `InferenceMode.PREFER_ON_DEVICE`, `ONLY_ON_DEVICE`, `ONLY_IN_CLOUD`; real calls at `:108, 123, 145`. |
| SDK floor (Android 17.10.0 or newer) | Pass | firebase-ai 18.2.0 and firebase-ai-ondevice 16.0.0-beta08 (`android/app/build.gradle.kts`, per round 2). |
| App Check | Pass | `PomoApp.kt:25` `installAppCheckProviderFactory(DebugAppCheckProviderFactory...)`. |
| Remote Config (encouraged) | Pass | `ai/AiConfig.kt:55-71` `fetchAndActivate`; template v1 published (`docs/work/remote-config-done.md`); the emulator's cache held version 1 with all three keys (`release-v14-done.md`, "Checked on screen"). |
| Public YouTube video, 3 min or less | FAIL | `README.md:8` and `docs/submission/buildhybridai.md:4` both read `Demo video: [VIDEO LINK HERE]`. The demo `promo\PomoDeck_demo_v14.mp4` is not uploaded. This is the only hard fail. |
| Test build | Pass | Release v1.4 APK above, signed with the same key as v1.0 to v1.3, built from c2e7406. Built and signer-checked but never installed or run (`release-v14-done.md`, "Not checked"). |
| Testing instructions | Pass | `README.md` "Testing instructions" and `buildhybridai.md`, 6 numbered steps, no keys needed. |
| README with setup and value | Pass | Public README has the AI Logic table (`README.md:20-30` range, per the file read). |
| Existing-app disclosure | Pass | `buildhybridai.md:142`: first commit 2026-11-29, nothing forked, v1.4 work listed. |
| No third-party logos or brands in submission text | Pass on my read | Only the platform and SDK names the brief requires (Firebase, Gemini, Chrome). QA r10 copy scan: no brand, em dash or arrow in new strings. |
| No keys or PII | Pass by round 1 and 2 checks, plus the secret scan in `release-v14-done.md` (445 files). The API key is inside the APK; restriction to the app plus App Check is still unverified. |
| Hosted URL | Absent | Optional. |
| Form fields | Owner task | Drafted in `buildhybridai.md` "Form answers". |

Stage 1 verdict: FAIL as it stands (no video link). PASS once a public video of 3 minutes or less is linked in the form and the two docs.

## 2. Scores (half points)

Scoring "now" assumes the judge cannot pass Stage 1, so scores are shown as raw merit with a note. Scoring "with video" assumes the demo is uploaded, linked, and shows the app running, with the on-device answer still a placeholder.

| Criterion | Round 2 (if pushed) | Round 3 now | Round 3 with video | Change from round 2 |
|---|---|---|---|---|
| Technological Implementation | 4.0 | 4.0 | 4.0 | 0 |
| Design | 4.0 | 4.0 | 4.0 | 0 |
| Potential Impact | 3.5 | 3.0 | 3.5 | 0 with video, -0.5 now |
| Quality of the Idea | 3.5 | 3.5 | 3.5 | 0 |
| Average | 3.75 | 3.625 (ineligible) | 3.75 | 0 |

The round 2 gap (nothing pushed, no release) is closed. The score did not move because the things that cap each criterion (no real on-device answer on Android, no video) are unchanged. I credit the new work, but it fixes defects and polish, not the ceilings.

### 2.1 Technological Implementation: 4.0 (unchanged)

Evidence:
- Per-job routing by data sensitivity is real and easy to find: `HybridAi.kt:39-45` PREFER_ON_DEVICE for short lines, `:48-54` ONLY_ON_DEVICE for anything built from usage, `:57-63` and `:76-86` ONLY_IN_CLOUD for plans and tool calls.
- The chip reads the SDK enum: `sourceOf(r.inferenceSource)` at `HybridAi.kt:108, 123, 145`. Nothing is set by hand.
- Failure states map the SDK's own signals: `OnDevice.fromError(e)` then `deviceOnly.onDeviceExtension?.checkStatus()` (`HybridAi.kt:126-129`), so Downloading and Busy get their own lines and no cloud offer.
- Remote Config now works end to end: code (`AiConfig.kt:55-71`), published template v1 with `cloud_model`, `ondevice_prompt_token_cap`, `cloud_jobs`, REST fetch returned state UPDATE (`remote-config-done.md`), and the app's own cache held version 1 on the emulator (`release-v14-done.md`). This is a change from round 2, where the template was unpublished. It is worth a small step but not half a point, because the published values equal the code defaults, so nothing visibly changes when it works.
- 277 unit tests, 0 failures, counted from result XML (`release-v14-done.md`).
- Two QA r10 bugs were fixed and shown on the emulator: swipe to close (M1) and the panel showing the final line, including the offline line and the cloud answer with the cloud chip (M2).

Missing for a 5 (and for 4.5):
1. The on-device lane has never answered on Android. `buildhybridai.md:166` says so plainly. The brief's tie-break is "how effectively hybrid inference is used", and the only green chip is from Chrome on a PC. A real green chip on a phone is the largest single gap. This alone separates 4.0 from 4.5.
2. Remote Config can switch cloud jobs off and change the cloud model and token cap, but cannot re-route a job between modes, and values apply only from the next start (`AiConfig.kt` shortcut comment). The published values equal the defaults, so a judge sees no demonstrated effect.
3. The Remote Config fetch success is not logged by the app; it is proven only by the cache on one emulator and a REST fetch with a made-up instance id.
4. The cloud function-call path reads only the first call and sends no result back (by design for privacy). That is defensible but means the cloud lane is a classifier, not a loop. A mutating cloud tool through the live cloud was not run on the Redmi.
5. Token budget is length divided by 4, not the SDK's count (and count tokens is not available in hybrid anyway).
6. The peek panel's cards are rules only; the new headline feature adds no hybrid inference.
7. The release APK was never installed or run (`release-v14-done.md`). The 277 tests and emulator checks used a debug build of the same code.

### 2.2 Design: 4.0 (unchanged)

Evidence:
- QA r10 (`docs/work/qa-r10.md`): 22 pass, 2 fail, 4 not tested on HEAD 23c5e14. Both fails (M1 swipe, M2 panel stuck on "Sending just that question.") and minors m1 to m4 and m6 were fixed in c2e7406 and rechecked on screen on the emulator (`release-v14-done.md`).
- The panel follows the product rules: scrim, Back, Close, swipe and tap outside all close it; Not now is kept for the day; "A 25 minute round is running." shows after Start; "Open full chat" stays visible with the keyboard open.
- Copy scan clean. Warm error lines exist for offline, downloading, busy.

Missing for a 5:
1. No device pass on the Redmi for v1.4: the phone was not connected, so no MIUI overlay check, no Start confirmation on real hardware, no Android 14 or 15.
2. After the fixes there was no independent QA round on c2e7406. The checks were by the author of the fixes on an emulator.
3. Reduced motion, the 700 ms blocked-start fallback and the new search-in-panel branch were not exercised on screen (`release-v14-done.md`, "Not checked"; the search branch has no test).
4. Pomo's face is a plain dot; the lip-sync and Rive face were dropped. The README says so honestly, but the character is flat.
5. The product is broad (about 20 features in the README). A judge who never installs it sees only what the video shows, and there is no video yet.
6. The "needs a look" card (S1c) is not built, so on a quiet day the panel holds two low-value cards.

### 2.3 Potential Impact: 3.5 with video, 3.0 now

The brief says impact is judged on what is demonstrated. Now, nothing is demonstrated beyond text and three still screenshots, so I hold it at 3.0. With a video that shows a real person, a real limit and the pause screen, 3.5.

Evidence:
- `buildhybridai.md` opens with one person and one outcome (someone who opens one or two apps too often), with a plain "Who it helps" list and a concrete privacy split.
- Seven-day usage view and pause screen with Open anyway are working and were seen on the emulator and Redmi earlier.

Missing for a 5:
1. No real measured result. The Redmi holds over 10,000 usage events and the text uses none of it. No before and after number, no named user.
2. The benefit (fewer opens) comes from pauses and one-colour icons, not from the model. The link between hybrid AI and the user's outcome is thin.
3. Adoption cost is high (replace the home screen, Usage Access, overlay permission) and the text does not address it.
4. Honest status "no Nano phone" limits the claim about on-device value for real users.
5. The audience is broad ("anyone who wants to open apps less"). A narrower person with a specific problem would score higher.

### 2.4 Quality of the Idea: 3.5 (unchanged)

Evidence:
- Routing by data sensitivity is a real design idea: usage-derived text is ONLY_ON_DEVICE, goal plans are ONLY_IN_CLOUD, and a consent gate ("Send just this question?") sits between. The offline parser first, JSON tool call on device second, cloud function declarations third is a coherent three-lane design. The README states the reason for each model call.

Missing for a 5:
1. The visible novelty (ghost icons, grayscale glyphs, pause screen) is not AI. Parser, nudges, check-ins and peek cards are rules. A judge can conclude the model only rewords lines.
2. No moment where the model does something code could not, shown on screen. The best candidate (cloud goal plan, then phone-only next steps, chip visible) is small and not in the product's core loop.
3. The peek panel is a better surface, not a new use of AI Logic.
4. App-limit and focus ideas are common in other launchers. The sensitivity-routing story is the differentiator and it is told in text, not shown.

## 3. Remaining fixes ranked by points per hour

Hours are to completion before Dec 1 03:30 IST. OWNER means only the person can do it.

| Rank | Fix | Hours | Points | OWNER |
|---|---|---|---|---|
| 1 | Upload the demo video publicly (3 min or less, English, shows the app running), then paste the link into `README.md:8`, `buildhybridai.md:4` and the Devpost form. Clears the only Stage 1 fail. Without it every score is void. Also confirm the video is public and not private or unlisted-with-restrictions. | 0.5 for upload and links, after the video exists | Gate: ineligible to eligible | OWNER (YouTube upload, form) |
| 2 | Fill the on-device slot with one real green chip on a phone. Needs a Nano device or a recording of the Chrome page beside a phone; either way the chip must read the real `inferenceSource`. Label it truthfully (Chrome on PC if that is what it is). | 1.0 to 3.0 (depends on device access) | +0.5 Technology (4.5), +0.25 Idea if shown beside the routing story | OWNER (device and recording) |
| 3 | One real number and one real scene in the first 30 seconds of the video and the first lines of `buildhybridai.md`: for example Contacts or any chosen app, opens today versus after setting a 1 minute limit, taken from the phone's own usage view. No invented users. | 0.5 | +0.5 Impact (to 4.0) | OWNER supplies the real number or a short screen recording |
| 4 | Show one model moment the code could not do: a short goal plan from the cloud, then the next step run on the phone, chip on screen, with one sentence in the text on why. | 0.5 | +0.25 Idea | OWNER records (or add to the video cut) |
| 5 | Flip a Remote Config value on camera: set `cloud_jobs` to `none`, relaunch the phone or emulator, show the "Send just this question?" path disappear and the offline line appear. This turns a defaults-equal template into a demonstrated routing control. Revert afterwards. | 0.5 | +0.25 Technology | OWNER (console sign-in) |
| 6 | Install the release v1.4 APK on the Redmi, launch once, check no crash and usage.db count unchanged, then run the peek panel over a real app and Start 25 min. Closes "release never run" and the MIUI gap. | 0.5 | +0.25 Design, removes demo risk | OWNER (connect and unlock phone) |
| 7 | Restrict the Firebase API key to the app (package plus signing SHA-1) and confirm App Check on the project. It sits in a public APK. | 0.25 | Risk removal | OWNER (console) |
| 8 | Re-read the live Devpost rules and form once; fix any mismatch (platform field, license URL, dates). | 0.25 | Risk removal | OWNER (403 for me) |
| 9 | Independent QA on the installed release APK of c2e7406 (not a debug build), covering reduced motion and the search-in-panel branch. | 1.0 | +0.1 Design | No |
| 10 | Peek "needs a look" card (S1c) and any new feature. | 1.5 and more | about +0.1 | Skip. It adds risk and does not move the tie-break. |

Order to do before the deadline: 1, 3, 2, 4, 6, 5, 7, 8. Do not start 9 or 10 until the video is up.

## 4. Verdict

The public state is now what the round 2 report asked for: branch `submission` at c2e7406, release v1.4 Latest with a matching APK, a README with the AI Logic table, testing steps, an existing-app disclosure, and a published Remote Config template. The code backs the claims: real per-job modes, the chip reads the SDK enum, SDK-driven on-device states, and tests that count 277 passing.

Nothing in the score moved from round 2 because the caps are the same: no on-device answer on Android, no demonstrated user result, and no video. Stage 1 fails today for the video alone.

- As it stands: ineligible. Raw merit 4.0, 4.0, 3.0, 3.5, average 3.625.
- With the video uploaded and the on-device slot still a placeholder: 4.0, 4.0, 3.5, 3.5, average 3.75.
- With the video, one real green on-device chip on a phone, and a real usage number: about 4.5, 4.0, 4.0, 3.5 to 4.0, average about 4.0 to 4.1.

## 5. What I did not check

- I did not run the app, an emulator or a phone, and did not install the APK. Design and test claims rest on `qa-r10.md`, `release-v14-done.md` and `remote-config-done.md`.
- I did not re-read the Devpost rules or form (HTTP 403), the repo About box license today, or the Firebase key restrictions.
- I read `HybridAi.kt` and `AiConfig.kt` and `PomoApp.kt` by pattern search (mode lines, `sourceOf`, `checkStatus`, `fetchAndActivate`, App Check), not line by line. I confirmed `PeekActivity.kt`, `PeekPanel.kt` and `PeekCards.kt` exist but did not read them; swipe, follow-the-line and Start behavior rest on the done note.
- I did not view the promo video or any screenshot image.
- The Remote Config result is from the done note; I did not call the Firebase API.
