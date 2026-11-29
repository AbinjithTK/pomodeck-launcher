# Judge round 2: PomoDeck Launcher vs #BuildHybridAI 2026

Judge: independent worker session, 2026-11-30 about 02:30 IST. Read only. No code changed, nothing committed, no emulator or phone used. I judged from git, the docs, and the code. Deadline: Tue Dec 1 2026 03:30 IST, about 25 hours from now.

## 0. The rules, and a limit on how I got them

I did not retry the live Devpost pages (round 1 got HTTP 403 on both). The rules below are from `docs/HACKATHON_BRIEF.md` (moved from the repo root in deefa18), which records what the Devpost MCP returned on 2026-11-25. Wording is the brief's, not checked against the live page today. Someone should re-read the live rules and the submission form once before submitting.

## 1. What a judge can actually see (read this first)

I ran `git fetch origin`, `git ls-remote origin` and `git log origin/submission..main`.

- Public branch `origin/submission` is at `b297a7f` (v1.3 release note). Tags v1.0 to v1.3, release v1.3 ("Latest", 2026-11-29 19:39 UTC).
- Local `main` is 6 commits ahead and none of them is pushed:
  - `deefa18` submission text, README AI Logic table, testing steps, docs move
  - `8be1fa8` submission round 1 done note
  - `25cf042` v1.4 S1a
  - `956197f` v1.4 T1 (on-device states, enum compare, Remote Config)
  - `23c5e14` v1.4 S1b (peek panel)
- Proof the public README is the old one: `git show origin/submission:README.md` has no "VIDEO" line and no "Where Firebase AI Logic is used" table, and the public tree still has `HACKATHON_BRIEF.md`, `RESEARCH_AND_KIROWEEN.md` and `AGENT_DESIGN.md` at the root.
- The public release APK is v1.3. It has none of T1 or S1b.
- Uncommitted: `docs/work/release-v13-done.md` modified, plus untracked `docs/judge/`, `docs/research/`, `docs/review/`, `docs/design/v14-spec.md`, `.kiro/specs/peek-panel/`, many docs/work notes.

So everything round 1 asked for in the submission text, and everything new in v1.4, is invisible to a judge today. I give two scores below: "as pushed" (what a judge sees now) and "if pushed" (local `main` pushed and released). The gap between them is the single biggest fix.

## 2. Stage 1 checklist

| Item | Status | Evidence |
|---|---|---|
| Public repo | Pass | https://github.com/AbinjithTK/pomodeck-launcher (round 1 `gh repo view`: public). |
| Open-source license detected | Pass | Apache-2.0 per round 1 `gh`; `LICENSE` present in `origin/submission` tree. |
| Firebase AI Logic imported and called at runtime | Pass | `android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt:39-45` builds `Firebase.ai(...).generativeModel(... PREFER_ON_DEVICE)`, calls at `HybridAi.kt:68, 96, 107, 121, 144`. Present on the public branch since v1.3. |
| SDK 17.10.0 or newer | Pass | `android/app/build.gradle.kts:88-89` firebase-ai 18.2.0, firebase-ai-ondevice 16.0.0-beta08. |
| App Check | Pass | `build.gradle.kts:90` appcheck-debug; `PomoApp.kt:25` installs the debug provider (round 1). |
| Public YouTube video, 3 minutes or less | FAIL | `docs/submission/buildhybridai.md:3` reads `Demo video: [VIDEO LINK HERE]`; `README.md:8` the same. No video exists. This is the only hard Stage 1 failure. |
| Test build | Pass, but stale | Release v1.3 APK. It lacks v1.4. If v1.4 is the submission, a new release is needed. |
| Testing instructions | Pass locally, absent publicly | `docs/submission/buildhybridai.md:207-211` has numbered steps. Not on `origin/submission`. |
| README with setup and value proposition | Pass locally, weaker publicly | Local README has the AI Logic table (`README.md:20-30`). Public README does not. |
| "Built since Nov 11 / pre-existing code" disclosure | Pass locally, absent publicly | `buildhybridai.md:142`. Not pushed. |
| No third-party brands in submission text | Mostly pass | QA r9 m2 (brand in the chat hint, `ChatViewModel.kt:347`) was reported fixed in 913c324; I did not re-read it. The pushed root still holds `RESEARCH_AND_KIROWEEN.md`, which cites sources by name. |
| No keys or personal data in repo | Pass by check | `git ls-files` shows no `secrets`, `.err` or `google-services` files. `local.properties` and `web/nano/config.js` are ignored (round 1 done note). The API key sits in the release APK's BuildConfig; restriction to the app plus App Check is still unverified by anyone. |
| Hosted URL | Missing | `web/nano` needs the author's `config.js`. Optional. |
| Form fields (org N/A, dates, platforms, demo URL, license URL) | Not filled, owner task | Text drafted at `buildhybridai.md` "Form answers". |

Stage 1 verdict: FAIL today (no video, and the text is not pushed). It becomes PASS with a video link and a push.

## 3. Scores (half points)

| Criterion | Round 1 | Round 2 as pushed | Round 2 if pushed | Change if pushed |
|---|---|---|---|---|
| Technological Implementation | 3.5 | 3.5 | 4.0 | +0.5 |
| Design | 4.0 | 4.0 | 4.0 | 0 |
| Potential Impact | 3.0 | 3.0 | 3.5 | +0.5 |
| Quality of the Idea | 3.5 | 3.5 | 3.5 | 0 |
| Average | 3.5 | 3.5 | 3.75 | +0.25 |

All of this assumes the video exists. Without it Stage 1 fails and the scores do not count.

### 3.1 Technological Implementation: 4.0 if pushed (3.5 as pushed)

Evidence for the +0.5:
- Round 1 complaint "string compare of inferenceSource" is fixed. `HybridAi.kt:108, 123, 145` call `sourceOf(InferenceSource)` from `ai/OnDevice.kt`, which compares the SDK class constants. T1 note says it read the jars with javap, which is how an SDK expert would do it.
- Round 1 complaint "every exception looks like no model" is fixed. `HybridAi.kt:125-133` maps the failure with `OnDevice.fromError` (QuotaExceeded, RequestTimeout, OnDeviceNotAvailable, InvalidRequest, Unknown), then asks `onDeviceExtension.checkStatus()` and upgrades to Downloading. Downloading and Busy get their own warm lines and no cloud offer (`HybridAi.kt:136-137`), so a model that is still downloading does not push the user to the cloud. This is the behaviour the brief names (quota, download).
- Remote Config for routing exists in code: `ai/AiConfig.kt:32-80` with `cloud_model`, `ondevice_prompt_token_cap`, `cloud_jobs`, sanitised in `Routing.of`, defaults in code, fetch never blocks. `build.gradle.kts:92` adds firebase-config 24.0.1. A prompt over the cap is treated as "no model" (`HybridAi.kt:119`), so the cap is a real routing rule. Cloud can be turned off per job (`HybridAi.kt:67, 94, 142`).
- 258 tests at T1, 270 at S1b, 0 failures, with 7 tests on the on-device state mapping.
- Per-job routing by data sensitivity (PREFER, ONLY_ON_DEVICE, ONLY_IN_CLOUD) and the real `inferenceSource` chip are unchanged and still the strongest part.

Why not a 5:
1. The on-device lane has still never answered on Android. `v14-t1-done.md` "Not done": Downloading and Busy lines never seen on a device; no phone or emulator has Nano. The submission itself says so (`buildhybridai.md:166, 211`). The tie-break criterion is "how effectively hybrid inference is used", and the only green chip anywhere was in Chrome on a PC.
2. Remote Config is code with no published template. `v14-t1-done.md`: "template not published", fetch "not confirmed to succeed". A judge reading the console or running the app sees defaults only. A routing flag that was never flipped once proves little.
3. The model values only apply on the next app start (`AiConfig.kt` shortcut comment), and `ONLY_ON_DEVICE` / `ONLY_IN_CLOUD` models are fixed per job in code, so Remote Config can switch jobs off but cannot re-route a job.
4. The cloud tool path reads only the first function call and sends no result back (`HybridAi.kt:97-99`). Good for privacy, but a mutating cloud tool (set_limit) was never run through the live cloud (QA r9 3j).
5. Token budget is a length / 4 guess (`AiConfig.kt` shortcut). Fine, but not the SDK's countTokens.
6. None of the T1 or S1b work is on the public branch.
7. Peek panel cards are "rules only, no model" (`v14-s1b-done.md`), so the new headline feature adds nothing to hybrid inference. Its ask box reuses the same lanes.

### 3.2 Design: 4.0 (no change)

Evidence for:
- QA r9 found no blocker or major bug on v1.3; home, chat, limits and pause screen with Open anyway all passed. Stage 1 screenshots are in `docs/img/` (home, chat, ghost apps), each 540x1200.
- S1b adds a peek side panel with a scrim, slide in, up to three cards, one-line ask and "Open full chat", reduced-motion handling (durations 0 when animation scale is 0), a 700 ms fallback to the old quick ask, and Not now kept for the day. Checked on the emulator (`v14-s1b-done.md` "Checked on screen"). The design intent (one tap, calm, always a way back) matches the product rules.

Why not a 5:
1. S1b was checked only on an emulator. Redmi not connected: no MIUI pop-up check, no timing, no tap on the real floating face, no Start confirmation, no swipe close, no Android 14 or 15 (`v14-s1b-done.md` "Not checked").
2. The calm card has only "all clear" and "no access" states; "needs a look" (near limit, late use) is S1c and not built. The panel can read as thin: two cards, both low value on a quiet day.
3. Open round 1 rough spots: Pomo's face is the plain red dot (the Rive face was removed), the QA r9 minors m3 and m4 were fixed in S1a/913c324 per commit titles but I did not see them verified in a v1.4 QA round. There is no QA round on v1.4 at all (qa-r9 is HEAD 6d42608).
4. Still about 20 features in the README; the story is broad, and there is no recorded motion (haunt run, peek slide) for a judge who does not install the app. No video.
5. Nothing of v1.4 is on the public release APK.

### 3.3 Potential Impact: 3.5 if pushed (3.0 as pushed)

Evidence for the +0.5:
- `docs/submission/buildhybridai.md` now leads with one person and one outcome (someone who opens one or two apps too often, the pause screen with Open anyway, the seven-day view), plus "Who it helps" (lines around 25-32). This is the round 1 ask, done well and in plain words.
- Privacy split is concrete (usage, notes, chats, limits stay on the phone) and the research behind grayscale and pauses is cited.

Why not a 5:
1. Impact is "judged on what is demonstrated". Nothing is demonstrated: no video, no real-use numbers, no named user result. The Redmi has about 10,800 usage events (`install-redmi-v1.2.md`), and the text does not use one real number from them.
2. The benefit (less screen time) comes from pauses and one-colour glyphs, not from the AI. The link "hybrid AI changes the user's outcome" is still weak: peek cards and limits are rules.
3. Adoption is heavy (replace the home screen, Usage Access, overlay permission) and the text does not address it.
4. Honest status "no Nano phone" lowers the real-world claim for the on-device half.
5. Text is not pushed.

### 3.4 Quality of the Idea: 3.5 (no change)

Evidence for:
- Routing by data sensitivity, offline parser first, on-device JSON tool call second, cloud function declarations third, with consent gate "Send just this question?". Confirm-card tools and a ghost that never moves the user's layout are consistent and uncommon.
- The new "What needs a model and why" section exists locally (round 1 change 10).

Why not a 5:
1. The visible novelty (ghost icons, grayscale glyphs, pause screen) is not AI. Commands go to LocalParser, nudges and check-ins are rules, and the new peek cards are rules. A judge can conclude the model only rephrases lines.
2. No moment where the model does something code could not and the video can show it. The strongest candidate (a goal plan from the cloud, then phone-only steps) is small.
3. The peek panel is a good surface but not a new use of AI Logic.
4. Not pushed, so a judge cannot read the "why a model" paragraph.

## 4. Ranked fixes (points gained per hour)

Hour estimates are for one worker or the owner, with the deadline Dec 1 03:30 IST. Items marked OWNER need the person.

| Rank | Fix | Hours | Points | Needs owner |
|---|---|---|---|---|
| 1 | Push local `main` to `origin submission` (`git push origin HEAD:submission`) after a secret scan and a `git status` review; commit the untracked docs that belong (judge, design, research) or leave them out on purpose. This makes README, submission text, testing steps and the docs move visible. | 0.25 | Worth about +0.25 average on its own; also required for any later score | Owner OK to push as AbinjithTK |
| 2 | Record and upload the 3 minute YouTube video, paste the link into `README.md:8`, `buildhybridai.md:3`, and the form. Without it Stage 1 fails. Show: install, home, ask Pomo, chip (blue cloud), airplane mode with offline parser, "Send just this question?", pause screen with Open anyway, peek panel over another app. Launcher in front for screenshots. English, no brand logos. | 2.0 to 3.0 | Gate: from fail to eligible | OWNER (recording, upload) |
| 3 | Cut a v1.4 release: bump `versionName` to 1.4 (`build.gradle.kts:26`), build the release APK, publish it, change the APK line in `buildhybridai.md:4-5` from 1.3 to 1.4, and add a short "Built since Nov 11" line for T1 and S1b. Otherwise the video shows a build a judge cannot install. | 0.75 | Keeps Technology and Design claims true; protects against a mismatch | Owner to approve release |
| 4 | One real green on-device chip on Android, on video or as a screenshot. Needs a Nano phone or the web page recorded beside the phone. Biggest single lever on the tie-break. | 1.0 to 3.0 (device access) | +0.5 Technology (to 4.5) | OWNER (device and recording) |
| 5 | Publish the Remote Config template with the three keys from `v14-t1-done.md`, fetch once on the Redmi, and screenshot or log a fetched value; optionally flip `cloud_jobs` to `none` once on video to show the cloud turning off. | 0.5 | +0.25 Technology | OWNER (console or gcloud sign-in) |
| 6 | Add one real-use number and one scene to the text and the video: for example the Redmi's usage count or time in a chosen app before and after a limit, in the first lines of `buildhybridai.md`. No invented users. | 0.5 | +0.25 Impact | Owner supplies the real number |
| 7 | Make one model moment visible: a short Working on goal plan (cloud) then the phone-only next step, in the video script, with the chip on screen. Add one sentence in the text saying why code could not do it. | 0.5 | +0.25 Idea | Owner records |
| 8 | QA round on v1.4 (S1a, T1, S1b) on emulator and the Redmi: peek over a real app, the 700 ms fallback, MIUI pop-up, Start 25 min confirm, Delete everything clears `peek.*`. Fix what it finds. | 1.5 | +0.25 Design, protects the video | Redmi needs the owner to connect and unlock |
| 9 | Release signing and key check: confirm the Firebase API key is restricted to the app plus App Check, and that the release APK does not carry anything private. | 0.25 | Risk removal | OWNER (console) |
| 10 | Peek calm card "needs a look" state (S1c) and the 7-day Usage Access Not now. | 1.5 | +0.1 Design | No. Skip before the deadline |

Do not start anything in the lower half until ranks 1 to 4 are done. Rank 10 and any new feature add risk and do not move the tie-break criterion.

## 5. Verdict

Round 1 asked for fallback states, an enum compare, Remote Config, a rewritten submission text and a tidy repo. The code and text for all of these now exist and are well tested, and I credit them. But none of it is pushed or released, so a judge sees the round 1 state, and the Stage 1 video is still missing. If the owner pushes, records the video and shows one real on-device answer, I would score about 3.75 now and about 4.25 with the green chip on Android and a published Remote Config template.

Top three:
1. Push `main` to `origin submission` and release v1.4 (ranks 1 and 3, about 1 hour).
2. Record the video (rank 2).
3. One real on-device answer on Android (rank 4).

## 6. What I did not check

- I did not run the app, emulator or phone. Design statements rest on QA r9, `v14-s1b-done.md` and the earlier screenshots; I opened none of the images.
- I did not re-read the live Devpost rules or the live form.
- I did not verify the Firebase key restrictions, the repo's license in the GitHub About box today, or that QA r9 minors m1 to m5 are fixed in the code (S1a and 913c324 titles say so).
- I read `HybridAi.kt`, `AiConfig.kt` and the top of `OnDevice.kt` in full; I did not read `PeekActivity`, `PeekPanel`, `PeekCards`, `ChatViewModel` or the tests, so the S1b claims are from its done note.
