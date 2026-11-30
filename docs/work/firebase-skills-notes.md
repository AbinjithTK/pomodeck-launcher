# Firebase agent-skills: notes for PomoDeck v1.5 Widget Studio

Written 2026-11-30 for work item it_be4ffe5e. Notes only. No android/ code changed, nothing committed.
Inputs: `docs/design/v15-widget-studio.md`, `docs/work/plan-review-6.md`, current `ai/HybridAi.kt` and `ai/AiConfig.kt`.

## 1. Install

Command (from `F:\Abin\Buildhybridai`, `npm_config_cache=F:\DevCache\npm`, 5 minute guard):

```
npx -y skills add firebase/agent-skills -a kiro-cli --copy -y -s <7 skill names>
```

The repo has 17 skills (listed with `--list`). I installed the 7 that touch this project, project-level, as real copies (no symlinks). Exit 0, the scanner showed all as Safe (firebase-basics has 1 low-risk alert).

Location: `F:\Abin\Buildhybridai\.kiro\skills\<name>\` plus `F:\Abin\Buildhybridai\skills-lock.json`. Both are untracked in git. They are NOT in `C:\Users\user\.kiro\crew\skills\` and I did not copy them there. To make Kiro Crew read them, copy the folders to that path yourself, or read them in place.

| Skill | SKILL.md | Readable UTF-8 |
|---|---|---|
| firebase-ai-logic-basics | `.kiro\skills\firebase-ai-logic-basics\SKILL.md` (12,870 B) + references | yes |
| firebase-remote-config-basics | `.kiro\skills\firebase-remote-config-basics\SKILL.md` (5,013 B) + references | yes |
| firebase-basics | `.kiro\skills\firebase-basics\SKILL.md` (7,569 B) + references | yes |
| firebase-auth-basics | `.kiro\skills\firebase-auth-basics\SKILL.md` | yes |
| firebase-firestore | `.kiro\skills\firebase-firestore\SKILL.md` | yes |
| firebase-security-rules-auditor | `.kiro\skills\firebase-security-rules-auditor\SKILL.md` | yes |
| firestore-rules-creation | `.kiro\skills\firestore-rules-creation\SKILL.md` | yes |

All 51 files were checked with a strict UTF-8 decoder. Not installed: functions (extension-to-functions-codebase), analytics, crashlytics, hosting, app-hosting, data-connect, xcode-project-setup.

Paths below are relative to `F:\Abin\Buildhybridai\.kiro\skills\`. "Line" is the line in that file.

## 2. firebase-ai-logic-basics

1. **Structured output is a one-liner in the skill, with no depth guidance.** `firebase-ai-logic-basics\SKILL.md` line 184 to 186: "Enforce a specific JSON schema for the response." For the widget builder use cloud `responseMimeType` plus `responseSchema`, and keep the schema flat and shallow (spec section 0 row 1, plan-review-6 point 5). The skill does not document schema limits, so test the real schema against the live model before W2b merges.
2. **Turn on limited-use App Check tokens for the builder.** `firebase-ai-logic-basics\references\usage_patterns_android.md` lines 51 to 55 and 73 to 95: `Firebase.ai(backend = GenerativeBackend.googleAI(), useLimitedUseAppCheckTokens = true)`. Preview and generative models can answer HTTP 403 "To access this model, you must enforce Firebase App Check" without it. `ai/HybridAi.kt` lines 40, 49, 58 and 80 all call `Firebase.ai(backend = GenerativeBackend.googleAI())` with no flag. Change this in one shared helper when W2b edits the file. Verify on the Redmi that a normal chat call still works (the flag costs one token fetch per request).
3. **Enforce App Check in the console, not only in the client.** `SKILL.md` lines 202 to 209: App Check "MUST" be set up so other clients cannot use the quota. The widget build is the largest cloud request (a 12 KB spec, up to 3 repair calls), so it is the most worth stealing. Checklist: switch AI Logic to Enforced in Firebase console, use Play Integrity for release, keep the debug provider for debug builds only.
4. **Debug tokens stay out of git.** `SKILL.md` lines 217 to 223 and `usage_patterns_android.md` lines 209 to 242 (read `APP_CHECK_DEBUG_TOKEN` from git-ignored `local.properties`, inject through a manifest placeholder). This matches the existing rule that Firebase config lives only in `android/local.properties`. Check that `app/build.gradle.kts` does not already hardcode a token.
5. **Use a current model and keep it out of code.** `SKILL.md` lines 110 to 117: use Gemini 3+ only. The app already uses `gemini-3.5-flash-lite`, which fits. `SKILL.md` lines 250 to 255: put the model name in Remote Config (already done as `cloud_model`).
6. **Image generation needs Blaze.** `SKILL.md` line 171. Not relevant to Widget Studio, so do not add it. Billing for the text builder is covered by the existing quota project (see the expiry note in section 6).

## 3. firebase-remote-config-basics

1. **Activate on start, fetch for next time.** `firebase-remote-config-basics\SKILL.md` lines 64 to 66. Matches how `AiConfig` works (60 s fetch interval in debug, 12 h in release at `ai/AiConfig.kt` line 57). A builder cap changed in the console will take up to 12 h to reach a release build. State that in the notes for the owner.
2. **Keep in-app defaults as the source of truth.** `references\android_setup.md` lines 64 to 90 (`setDefaultsAsync`). Every new key must have a code default so a blank or failed fetch never turns the builder off. Plan-review-6 point 7 found `cloud_jobs` can silently keep the widget job off if a published value lacks the new job name. Read the published template (`remoteconfig:get`) before adding `widget` to the jobs list, or default-merge unknown jobs in `parseJobs`.
3. **Suggested keys for W2b**: `widget_model` (fallback to `cloud_model`), `widget_max_output_tokens` (plan-review-6 point 6 says 4096 can cut a 12 KB spec, thinking tokens share the budget), `widget_repair_max` (default 2), `widget_daily_cap`, `widget_spec_max_bytes`. All are numbers or strings, no secrets. Remote Config values are public to the app, so never put a key or user data in them.
4. **Review before deploy.** `SKILL.md` lines 82 to 91: the skill says to stop and let the user review `remote_config.json` before `deploy --only remoteconfig` (lines 93 to 107). Follow it: the template is live for every install. Check the result with `remoteconfig:versions:list` (line 109 to 114).
5. **Template is version 1 today** (task fact from 2026-11-29 20:56). The next publish should use the skill's `remoteconfig:get -o` then edit then deploy flow (lines 75 to 80) so the existing values are kept.

## 4. firebase-basics (Android setup)

1. **Provision AI Logic with the CLI, not the console file.** `firebase-ai-logic-basics\SKILL.md` lines 79 to 85: `google-services.json` does not enable the service, `PERMISSION_DENIED` follows. The earlier "genai config not found" failure (fixed by a PATCH on 2026-11-29) was this class of problem. Record `npx -y firebase-tools@latest init ailogic` as the way to rebuild the quota project.
2. **Resolve versions from Maven, never guess.** `firebase-remote-config-basics\references\android_setup.md` lines 19 to 37. Our pinned set (firebase-ai 18.2.0, ondevice 16.0.0-beta08) is a project rule, so do not follow the skill's "latest BoM" instruction. Only the check command is useful.
3. **Use `--project <id>` on every CLI call.** `firebase-remote-config-basics\SKILL.md` lines 36 to 43. The machine has two Google accounts (quota account and personal). Mixing them gave a 403 earlier.
4. `firebase-basics\SKILL.md` and `firebase-basics\references\android_setup.md` are about CLI login and `google-services.json`. Nothing new for v1.5.

## 5. Security rules, Firestore, Auth, Functions

1. **No server piece is needed for Widget Studio.** The Firebase AI Logic skill says the app calls Gemini directly "without the developer needing to manage a dedicated backend" (`firebase-ai-logic-basics\SKILL.md` lines 15 to 19). The builder, the repair loop, the validator and the widget store all run on the phone. App Check plus Remote Config is the whole backend.
2. **Firestore: CONFLICTS with the product rule.** `firebase-firestore\SKILL.md` lines 13 to 26 describe setting up databases and rules. Storing widget specs, widget rows, connectors or usage in Firestore would move widget data off the phone. The rule says widget data, keys and usage stay on the phone. Do not add it. Same for Cloud Storage and Data Connect.
3. **Auth: CONFLICTS in effect.** `firebase-auth-basics` is for user sign-in. Adding accounts would tie usage to an identity and make a server user record. App Check already limits who can call the model. Do not add Auth. The one caveat: per-user quotas on the server need an identity, so the daily cap stays client-side (a soft limit, see below).
4. **Functions proxy: CONFLICTS and is not needed.** A Cloud Function proxy would see the typed request and the API description (and the spec) in transit. Those do go to Gemini today, but a proxy adds a second party that could log them, and needs Blaze and a server key. Only reconsider if the owner needs a hard per-user cap or a kill switch the client cannot bypass. The skills pack has no Functions build skill (only `extension-to-functions-codebase`, not installed).
5. **Rules skills are not applicable** (`firestore-rules-creation`, `firebase-security-rules-auditor`) because there is no Firestore. They are installed only because the owner asked to use them. If Firestore is ever added for an opt-in feature, run the auditor checklist first (`firebase-security-rules-auditor\SKILL.md` lines 25 to 30: create vs update bypass, authority source).

## 6. Quotas, cost, repair loop (what the skills do not say)

The skills give no numbers for quotas, retries or cost. These come from the project docs, not from the skills:

- Repair loop cost: spec section "builder" and plan-review-6 points 6 and 36 (3 calls of up to 45 s). Cap total calls per build with a Remote Config key (`widget_repair_max`) so one build is bounded at about 3 requests.
- Daily cap: stored on the phone in `layout`, which Delete everything does not clear (plan-review-6 point 15, `SqliteUsageStore.wipe()` line 318). Fix that first, otherwise a user can reset or never clear the cap by accident.
- A client side cap is soft. App Check enforcement plus the Gemini Developer API free tier limit and the Google Cloud budget alert (set one on the quota project) are the real cost guards. Add a budget alert in the console, no code needed.
- The quota project expires around Nov 30 (memory task fact). The builder is the first feature that burns real quota, so move to the fallback project before judging, and re-register the debug token on the new project.

## 7. Summary of changes the skills support for W2b (all small)

| Change | Where | Skill source |
|---|---|---|
| `useLimitedUseAppCheckTokens = true` in one `Firebase.ai` helper | `ai/HybridAi.kt` | `usage_patterns_android.md` 51 to 55 |
| Console: enforce App Check for AI Logic | Firebase console | `SKILL.md` 202 to 209 |
| New Remote Config keys with code defaults, reviewed before deploy | `ai/AiConfig.kt`, `remote_config.json` | `firebase-remote-config-basics\SKILL.md` 64 to 66, 82 to 91 |
| Cloud `responseSchema`, flat and shallow | `ai/HybridAi.kt` | `SKILL.md` 184 to 186 (no limits given) |
| No Functions, Firestore, Auth, Storage | n/a | conflicts with product rule |

Not verified: that `useLimitedUseAppCheckTokens` exists in firebase-ai 18.2.0 (the skill reference is for the current SDK; check with `javap` before use). I read the skills and the project docs only. I did not run any Firebase CLI command, change the console, or test on a device.
