# #BuildHybridAI 2026 — brief

Source: Devpost MCP (overview, rules, judging, prizes, requirements, announcements) and Firebase docs, read 2026-11-25 13:10 IST.
Page: https://firebasehybridaihackathon.devpost.com (slug `firebasehybridaihackathon`). Host: Google (Firebase). Administrator: Devpost. Online.

## Dates (IST)
| Event | PT | IST |
|---|---|---|
| Sprint 3 quota request closes (final) | Wed Nov 25, 10:00 AM | Wed Nov 25, 11:30 PM |
| Sprint 3 quota account sent | Fri Nov 27 | Fri Nov 27 (valid 4 days) |
| Submission deadline | Mon Nov 30, 2:00 PM | Tue Dec 1, 3:30 AM |
| Judging | Dec 10 9 AM – Dec 16 2 PM | Dec 10 10:30 PM – Dec 17 3:30 AM |
| Winners | ~Dec 21, 12 PM | ~Dec 22, 1:30 AM |

No public voting (both voting timestamps are identical, Nov 9). Commits after the deadline are not evaluated.

## Prizes ($30,000)
- Grand $10,000 + interview + featured blog post + social mention
- 1st runner-up $7,000 (+ blog post; prize list also says interview, rules table does not)
- 2nd runner-up $4,000
- Best iOS / Best Android / Best Web-Chrome: $3,000 each
- One submission can win one grand-tier prize AND one "Best of" prize ($13,000 max).
- Best-of = highest score among submissions tagged with that platform. Platform field is multi-select; Devpost may reassign.

## The core requirement
Gen AI app using **Firebase AI Logic hybrid inference**: on-device model when available, cloud Gemini fallback (or the reverse).
- Web (Chrome desktop 139+, flag `prompt-api-for-gemini-nano-multimodal-input`): Gemini Nano via Chrome Prompt API. Web app or Chrome extension. SDK v12.5.0+.
- Android: Gemini Nano 4 via ML Kit Prompt API (beta, specific devices only). SDK v17.10.0+ / BoM v34.10.0+.
- iOS: Apple Foundation Models (Apple Intelligence devices). SDK v12.13.0+.
- App Check is required (debug tokens accepted). Remote Config, Firestore, Auth encouraged.
- Multi-platform gets "strong consideration" for Grand Prize; an outstanding single-platform app can still win.

Inference modes: PREFER_ON_DEVICE, ONLY_ON_DEVICE, PREFER_IN_CLOUD, ONLY_IN_CLOUD. SDK can report which model answered.

### On-device limits (these shape every idea)
- Single-turn only, no multi-turn chat on device (chat falls back to cloud).
- Web: text, text+JPEG/PNG, structured JSON/enum output. No tools/function calling, no audio/video/PDF, no image gen.
- Android: text, text + one Bitmap, structured output. No tools.
- iOS: text only, 4096-token cap, structured output; custom function calling IS supported on device.
- Not usable in hybrid at all: Gemini Live API, server prompt templates, count tokens.
- Web: `initializeDeviceModel()` must run on a user gesture; first run downloads the model.
- Firebase AI monitoring shows nothing for on-device calls.

## Judging
Stage 1 pass/fail: all requirements present, addresses the challenge.
Stage 2: four criteria, equal weight, 1–5 each, averaged. Ties broken by criteria in this order:
1. **Technological Implementation** — how well built, how effectively hybrid inference is used.
2. **Design** — a complete, coherent product, not a technical proof of concept.
3. **Potential Impact** — credible, specific real problem + real audience, judged on what is demonstrated.
4. **Quality of the Idea** — creative, non-obvious use of AI Logic; genuine understanding of the problem space.
Judging may use expert panels, peer review and automated AI-driven analysis. Judges are not required to run the app.

## Submission checklist
- Public GitHub/GitLab repo, open-source license detected in the About sidebar (Apache preferred).
- Firebase AI Logic imported and actually called at runtime (not just in README).
- README: setup, value proposition. No production keys, live GCP secrets or PII.
- YouTube video, public, ≤3 min (only first 3 min judged), English or English subtitles, shows the app running on the target platform(s).
- Text: how AI Logic is used, features, value proposition.
- Existing app: allowed if significantly updated; summarise what was built since Nov 11 and disclose pre-existing code.
- Strongly encouraged: hosted URL / test build; testing instructions (include Chrome flag steps).
- No third-party logos, trademarks or ads anywhere in the submission.
- Form fields: submitter type, country, organization name (required: write N/A), start date MM-DD-YY, new/existing, platforms, "how it meets the main technology requirement", demo URL, testing instructions, license URL, three eligibility checkboxes.
- Eligibility: India is eligible.

## What they actually mean
- Google wants showcase apps for the hybrid SDK: material for a blog post and interview. The ideal winner is an app where the on-device/cloud split is the reason the product is good, not a toggle bolted onto a chatbot.
- "Hybrid" scoring = deliberate routing. PREFER_ON_DEVICE everywhere is the minimum. Stronger: route per task by privacy, size, complexity, connectivity or cost, and show the user which one ran.
- Their own examples are the baseline, not the winning bar: notes summariser, offline image captions, short-vs-long translation, voice coach, PDF read-aloud, tabletop game master. Reusing these hurts "non-obvious".
- The free-tier ideas they list (Live API, TTS) are cloud-only features. Hybrid has to come from pairing them with an on-device step.
- "Not just a proof of concept" signals they expect many tech demos. Onboarding, empty states, errors, offline state and visible model status separate a product from a demo.
- Impact is "based on what's demonstrated": claims in text without footage score low. Name a specific user and show them succeeding.
- Judges may never run it. Most judges will not have Nano enabled in Chrome or a supported Android phone, so the video carries the hybrid story: show on-device answer, kill network, still works, long task goes to cloud, with an on-screen indicator.
- Possible AI-assisted screening: keep the repo clean, README maps features to criteria, AI Logic calls easy to find.
- Tie-break starts with Technological Implementation.
- Remote Config to tune routing thresholds and App Check are cheap wins that read as "uses the Firebase platform properly".
