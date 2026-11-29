# Judge round 1: PomoDeck Launcher vs #BuildHybridAI 2026

Judge: independent worker session, 2026-11-30. Read-only. No code changed, nothing committed, no emulator or phone used (I judged from the repo, the release page, the QA screenshots in F:\DevCache\shots, and the code).

## 0. The rules (and a limit on how I got them)

Link: https://firebasehybridaihackathon.devpost.com/ (rules: /rules).

I could not load either page. web_fetch returned HTTP 403 for both, and the dashboard browser is not installed. So the text below is NOT copied from the live page. It is from F:\Abin\Buildhybridai\HACKATHON_BRIEF.md, which records what the Devpost MCP returned (overview, rules, judging, requirements) on 2026-11-25. Wording is the brief's, not verified word for word against the page today. Someone should re-read the live rules once before submitting.

Stage 1 (pass/fail): all requirements present, addresses the challenge.
Stage 2: four criteria, equal weight, 1 to 5 each, averaged.
Tie-break order:
1. Technological Implementation: how well built, how effectively hybrid inference is used.
2. Design: a complete, coherent product, not a technical proof of concept.
3. Potential Impact: credible, specific real problem and real audience, judged on what is demonstrated.
4. Quality of the Idea: creative, non-obvious use of AI Logic; real understanding of the problem space.
Judges may use expert panels, peer review and automated AI-driven analysis. Judges are not required to run the app.

Submission requirements (from the brief):
- Public GitHub or GitLab repo, open-source license detected in the About sidebar.
- Firebase AI Logic imported and actually called at runtime.
- README with setup and value proposition. No production keys, live secrets or personal data.
- Public YouTube video, 3 minutes or less (only the first 3 minutes are judged), English or subtitles, showing the app running on the target platform.
- Text: how AI Logic is used, features, value proposition.
- Existing app allowed if significantly updated: summarise what was built since Nov 11 and disclose pre-existing code.
- Strongly encouraged: hosted URL or test build, testing instructions.
- No third-party logos, trademarks or ads in the submission.
- Android needs Firebase AI SDK 17.10.0 or newer. App Check required (debug tokens fine).
- Form: organization name (N/A), start date, new or existing, platforms, how it meets the main technology requirement, demo URL, testing instructions, license URL, three eligibility checkboxes.
- Deadline: Tue Dec 1 2026 3:30 AM IST. Commits after it are not evaluated.

## 1. Stage 1 gate

| Item | Status | Evidence |
|---|---|---|
| Public repo | Pass | https://github.com/AbinjithTK/pomodeck-launcher, isPrivate false (gh repo view). |
| License detected | Pass | gh reports licenseInfo apache-2.0. LICENSE and NOTICE at repo root. |
| AI Logic called at runtime | Pass | android/app/src/main/java/com/ajstudio/pomodecklauncher/ai/HybridAi.kt:36-40 (`Firebase.ai(...).generativeModel(onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE))`), calls at HomeViewModel.kt:361, 395, 416, ChatViewModel.kt:192, 210, TaskRunner.kt:72, 77. |
| SDK version | Pass | android/app/build.gradle.kts:88-89, firebase-ai 18.2.0 and firebase-ai-ondevice 16.0.0-beta08. |
| App Check | Pass | PomoApp.kt:25 installs DebugAppCheckProviderFactory; build.gradle.kts:90. |
| Public YouTube video, 3 min or less | FAIL (not made) | docs/submission/buildhybridai.md line 4 still reads `Demo video: [VIDEO LINK HERE]`. No video link anywhere in README or the submission. This alone can fail Stage 1. |
| Test build | Pass | Release v1.3 APK, 35.6 MB, https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.3. Downloaded once. |
| Testing instructions | Partial | README "Build" asks the judge to create their own Firebase project and keys. No "just install the APK" steps, no note that the APK talks to the author's Firebase project, no list of what to tap. |
| Hosted URL | Missing | web/nano needs the author's config.js (git-ignored) and Chrome flags and about 22 GB free. A judge cannot open it. Optional, but it is the only place on-device was actually seen. |
| "New since Nov 11" and pre-existing code disclosure | Missing | The submission text has no such section. The repo's first commit date and the pre-existing launcher code are not disclosed in the text. Verify the form field "new/existing" and fill it. |
| No third-party brands in submission | Mostly pass | Copy scan in QA r9 found none after fixes. The submission cites research sources by URL, which is fine. The repo also holds HACKATHON_BRIEF.md and RESEARCH_AND_KIROWEEN.md at root (outside the submission text, but visible to judges and an AI scan; see change 7). |
| No keys or personal data in repo | Not verified by me | A `secrets/` folder exists at the repo root locally. I did not confirm it is git-ignored or absent from the public tree (gh contents listing at root does not show it, which is a good sign). The release APK carries the Firebase API key in BuildConfig; fine only if the key is restricted to this app and App Check. Check both. |
| Pushed state | Not verified | `git fetch` printed nothing and no `origin/main` ref exists locally. Local HEAD is b297a7f; the working tree has uncommitted edits in HomeViewModel.kt, SqliteUsageStore.kt, Deck.kt, Store.kt, Haunted.kt and a stray HomeViewModel.kt, android/a7.err at root level. Confirm the public default branch contains b297a7f and that nothing half-done is pushed. |

## 2. Scores (half points allowed)

| Criterion | Score |
|---|---|
| Technological Implementation | 3.5 |
| Design | 4 |
| Potential Impact | 3 |
| Quality of the Idea | 3.5 |
| Average | 3.5 |

Scores are for what exists now (v1.3), judged as if the video and form are filled in. Without the video, the Stage 1 gate fails and none of this counts.

### 2.1 Technological Implementation: 3.5

Evidence for:
- Real per-job routing, not one toggle. HybridAi.kt has three models: PREFER_ON_DEVICE (line 36), ONLY_ON_DEVICE for usage-derived and typed asks (line 45, used by askOnDevice at 118 and phraseOnDevice at 100), ONLY_IN_CLOUD for goal planning and tool calls (lines 54, 76). The routing follows a privacy reason, which is the strongest hybrid story in the brief.
- The chip reads the real `inferenceSource` (HybridAi.kt:103, 116, 125), and the web page does the same (web/nano/app.js:86-91).
- Offline parser first (LocalParser), on-device JSON tool call second, cloud function declarations third, with consent gates ("Send just this question?"). Prompts kept small, single turn, 256 tokens or fewer, with a unit test on prompt size (ChatTest.kt:193-196).
- App Check debug provider wired. 245 unit tests claimed; QA r9 counted 239 results on the same sources (docs/work/qa-r9.md "Build and tests").
- Honest status text: the README and submission say the Nano lane is unit-tested only.

Why not a 5:
- The headline feature has never run on Android. No phone or emulator in the project has Gemini Nano (README "Three lanes"; submission "Honest status of on-device"). The on-device lane, which is the whole point of the contest, is shown only in Chrome on a PC. A strict judge scores "how effectively hybrid inference is used" on what ran. On Android, every answer in the demo is the blue Cloud chip or the offline parser.
- In day-to-day use most "AI" output is not hybrid at all: LocalParser handles commands and the cloud lane needs a per-chat switch, so the typical judge session shows "on phone" from the parser and "cloud". The on-device model is reached only on supported devices.
- Fallback handling treats any exception as "no on-device model" (HybridAi.kt:116-118, `catch (e: Exception) ... unavailable = true`), so a model that is downloading, a quota hit and a real absence look the same, and the app never reports download state or quota. The brief names the quota and download behaviour as the things to handle.
- `inferenceSource.toString() != "ON_DEVICE"` compares strings (lines 103, 116, 125) instead of the enum. Works, but it reads as fragile to a code reviewer.
- No Remote Config, no Firestore, no Auth. The brief calls Remote Config for routing thresholds a cheap win that "reads as uses the Firebase platform properly". Not required.
- Cloud tool calls drop the function result and read only the first call (HybridAi.kt:79-87). Fine by design, but there is no failure test against the live cloud model for mutating tools (QA r9 3j: set_limit via cloud not tried).
- Quality gaps seen in QA r9: raw package name in a usage line (m1), brand name in chat hint (m2), Stop haunting clears two apps (m3), small tap targets. The spec says m1, m2 and the limits row look fixed, but that is not verified on a running build.
- Release APK upgrade path from a real v5 database was only partly tested (QA r9 "Upgrade path").

### 2.2 Design: 4

Evidence for:
- Looks like a finished product. Screenshots F:\DevCache\shots\home1.png (clock hero in a serif face, mono date, one-colour glyph tiles with labels, dock, a floating Pomo on the right edge, haunted apps drawn as ghosts) and d4.png (chat with a cloud toggle, "on phone" and "cloud" source labels under each answer, clear Send button). Consistent dark palette and one accent colour.
- Opt-in everywhere, clear undo, an "Open anyway" button on the pause screen, edit-home mode with named Undo. Product rules are visible in the UI.
- Empty states, error lines in Pomo's voice, delete-everything, a privacy page with real counts.
- Both d4.png and home1.png fit the stated palette; QA r9 found no blocker or major bug.

Why not a 5:
- The face has no mouth shapes and the newer Rive face was removed (README "Download"). Pomo, the one character, is the least polished part. The floating bubble in home1.png is cut off at the screen edge and reads as a red blob next to the otherwise refined tiles.
- Touch targets and a few raw strings were still found in r9 (m1, M1-minor). Chat screen d4.png has a small low-contrast "Chats" back link at top left and a toggle card that overlaps the first message bubble.
- The live capabilities that make it a launcher (haunt motion, the run-away animation, smoothness) were not captured in motion or on a phone (QA r9 "Could not test"). A judge who does not run it sees only the video, and there is no video.
- Too many features for a 3 minute story (about 20 listed in the README). Judges reward a clear path; the list reads as breadth.

### 2.3 Potential Impact: 3

Evidence for:
- Real problem with real research: grayscale and friction reduce screen time (submission "Research behind the design", with sources). The "calm, nothing blocked" angle is credible and the pause screen has a published effect size behind it.
- Privacy split is concrete and useful (usage never leaves the phone).

Why not a 5:
- The brief says impact is "judged on what is demonstrated". Nothing is demonstrated: no video, no named user showing success, no before and after, no numbers from real use. The README says "helps with whatever you want to get done", which is broad, not a specific user with a specific problem.
- The strongest research claim (less screen time) belongs to grayscale and pauses, which are not the AI part. The link from hybrid AI to the benefit is weak: nothing shows that the on-device model changes the outcome for the user.
- Launchers are a hard install for a normal user, and Usage Access plus overlay permission are heavy asks. The submission does not address adoption.
- Honest limits are good for trust, but "on-device never shown on Android" lowers the real-world claim.

### 2.4 Quality of the Idea: 3.5

Evidence for:
- A launcher that is local-first, with Pomo as a small side agent and the model used as a function, is a less obvious use than the chatbot or notes examples the brief lists as the baseline. Per-job routing by data sensitivity is the right idea.
- Confirm-card tools in chat (A2UI-style cards, README "Chat with tools and cards") and ghost apps that never change the user's layout are original and consistent with the product rules.

Why not a 5:
- A home screen assistant with chat, memory, goals and limits is a familiar shape, and much of the visible novelty (haunted ghost icons, grayscale glyphs) is not AI.
- The model does little that needs a model: commands go to LocalParser, nudges are rule-based, check-ins use no model ("by rules only"). A judge may conclude that hybrid inference is bolted on to rephrase lines. The best AI moments (a phrased insight, a plan for a goal) are small.
- The submission does not say what only this app can do because of on-device inference.

## 3. What v1.4 would change (not scored)

From docs/design/v14-spec.md and docs/work/plan-review-5.md:
- A peek panel over other apps (PeekActivity) with ranked cards (foreground-app card, limits, tasks, check-ins) and an ask line. This would raise Design (a clear one-tap story for the video) and a little of Impact (it acts on the app the user is in).
- Plan review 5 found 8 problems that would break the feature as written: card actions need an open thread, the mic does not match VoiceSession, ForegroundApp reads only 10 seconds, PeekActivity can go stale, the fallback hides the only working ask path, a third ask surface on home, slow open, Delete everything does not clear peek keys.
- None of it touches inference. It does not move Technological Implementation, which is the tie-break and the weakest evidence. It also adds risk close to the deadline (review 5 recommends cutting the mic and the home layer).
- Leftovers still open in the spec: m3, m4, m5, m6.

## 4. Changes ranked by score gain per hour

### Stage 1 gate (do first)

1. Record and upload the video (about 1.5 to 2.5 hours, about 3 minutes). Without it the entry can fail Stage 1. Files: none; paste the link into docs/submission/buildhybridai.md line 4, README.md, and the Devpost form. Show: install, home, Pomo chat with a typed ask, the chip (blue "Cloud" on the phone, green "On this device" in Chrome on the PC with Nano), airplane mode (offline parser still works), the "Send just this question?" gate, pause screen with Open anyway. English, public, under 3 minutes, no brand logos. Screenshots must show the launcher in front (privacy rule).
2. Fill the form items that are missing (30 min). Add "What was built since Nov 11 and what existed before" to docs/submission/buildhybridai.md; organization N/A; start date; new or existing; platforms (Android, Web/Chrome); how it meets the main requirement (point to HybridAi.kt:36-58). Add "Testing instructions": install the v1.3 APK, grant Usage Access (optional), open Ask Pomo, type "open Clock", then "why is the sky blue" and tap Send, flip the chat cloud switch.
3. Confirm the repo state (15 min). Run `git status` and `git log origin/<default>`; push only intended commits; make sure `secrets/`, `android/a7.err`, the stray root HomeViewModel.kt, local.properties and config.js are not in the public tree; confirm the Firebase API key is restricted to the app and App Check. Files: .gitignore.

### Technological Implementation (3.5 to 4.5)

4. Get one real Nano answer on Android on video or in a screenshot (1 to 3 hours, mostly device access). Even one green "On this device" chip in the Android app is worth more than any code. Try a phone from the supported list, or the web demo on the same PC with a screen recording alongside. If no device is available, show the Chrome page next to the phone and say so in the video. Gain: about +0.5 to +1.0. Files: none, plus a line in README and docs/submission/buildhybridai.md.
5. Make fallback states visible (about 1 hour). In HybridAi.kt separate "model downloading", "quota or busy" and "not supported" in the catch at lines 100-121, and show a short chip or line for each ("Downloading the on-device model"). Compare the enum instead of strings (lines 103, 116, 125). Gain about +0.25. Files: ai/HybridAi.kt, domain/Warm.kt, the chip code in chat/ChatViewModel.kt and HomeViewModel.kt, one unit test.
6. Add Remote Config for routing (1 to 1.5 hours): a flag for cloud model name and a prompt length threshold, with local defaults. Reads as proper Firebase use and is cheap. Gain about +0.25. Files: android/app/build.gradle.kts, ai/HybridAi.kt, PomoApp.kt, README.

### Design (4 to 4.5)

7. Tidy the repo front door (30 to 45 min). Move HACKATHON_BRIEF.md, RESEARCH_AND_KIROWEEN.md and AGENT_DESIGN.md out of the root (or into docs/), add 3 to 4 screenshots (under 1600 px) to the README, add a short "Where AI Logic is used" table pointing to HybridAi.kt. An automated reviewer will find the call sites faster. Gain about +0.25 on Design and clarity on Technology. Files: README.md, repo root.
8. Fix the visible rough spots from QA r9 that are still open (1 to 2 hours): m3 (Stop haunting affects only the named app), m4 (empty New chat threads), m5 (Privacy copy: per-thread cloud switch, Delete lists chats and limits), the cut-off floating bubble and the chat top bar overlap seen in d4.png. Files: ui/Haunted.kt, chat/ChatViewModel.kt, domain/Deck.kt, ui/ChatScreen.kt (check name), overlay/PomoOverlayService.kt. Gain about +0.25.

### Potential Impact (3 to 4)

9. Make the video and text about one person and one outcome (45 min, in the script). Example: a student who opens a social app 40 times a day sees the pause screen, taps Open anyway once, and the Insight screen shows 7 days. Use real numbers from the author's Redmi usage (the Redmi has about 10,800 usage events) and say that data never left the phone. Remove the broad "whatever you want to get done" from the first lines. Files: docs/submission/buildhybridai.md (short description, "Who it helps"). Gain about +0.5.

### Quality of the Idea (3.5 to 4)

10. State plainly what needs a model and why (30 min). One short paragraph: the parser handles commands, the model handles open questions and plans, and usage-derived wording is ONLY_ON_DEVICE by design so private data has a reason to stay local. Show one example where the model changes the result. Files: docs/submission/buildhybridai.md, README. Gain about +0.25.

### Not worth doing before the deadline

- The peek panel and its 8 spec fixes. High risk, no effect on the tie-break criterion. If it is built, keep it to the over-other-apps panel only, no mic, keep the old ask window as fallback (plan review 5, points 2, 5, 6).

## 5. Verdict and the three changes that matter most

Verdict: a polished, honest, privacy-first launcher with real hybrid routing in code, held back by a missing demo video (a Stage 1 gate gap) and by never showing the on-device lane running on Android; about 3.5 out of 5 if the video exists, and a fail if it does not.

Top three:
1. Make and publish the 3 minute YouTube video, and put the link in the repo, README and form (change 1).
2. Show one real on-device answer (green chip) on video, and close the form gaps: testing instructions, "built since Nov 11", repo cleanliness (changes 4, 2, 3).
3. Rewrite the first lines of the submission around one user and one outcome, and say what the model does that code cannot (changes 9, 10).

## 6. What I did not check

I did not run the APK or any emulator, so every design and behaviour statement rests on QA r8/r9 notes and the two screenshots I viewed (home1.png, d4.png). Devpost pages could not be loaded, so the rules are from the saved brief. I did not verify the pushed branch, the API key restrictions, the video requirement on the live form, or whether the Firebase cloud config still works today.
