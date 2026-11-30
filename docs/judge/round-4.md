# Judge round 4 (2026-11-30, about 16:30 IST)

Read live: `gh repo view` (public, Apache-2.0, default branch `submission`), `git ls-remote` (submission at c2e7406, v1.4), `gh release list` (v1.4 latest), local `main` (7b4f385), README.md and docs/submission/buildhybridai.md. Nothing was run on a device for this round.

Deadline: Mon Nov 30 2:00 PM PT = Tue Dec 1 3:30 AM IST, about 11 hours from this note. Commits after it are not judged.

## Stage 1: FAIL today
- Video: `[VIDEO LINK HERE]` in README.md:8, buildhybridai.md:4 and :197. No video, no eligibility.
- Everything else passes: public repo, Apache-2.0 detected, AI Logic called at runtime, App Check, README with setup.

## What a judge sees vs what exists
- GitHub `submission` = v1.4. Local `main` is 23 commits ahead (about 9,900 added lines under android/): v1.5 widgets with the cloud widget builder, HTTP and MCP connections, haunt H3 and H4, motion M1, launcher L1 and L2, QA r11 fixes. None of it is visible to judges yet.
- The working tree holds another chat's uncommitted live-line work (AiConfig, HybridAi, Pomo, CheckIn, TimeWaste, Speech, LayoutSuggest). It is mid-change: prewritten lines removed, `DevicePrompt` and `CloudPrompt` types added. It must be finished and tested, or left out, before any push.
- README does not mention widgets or the widget builder at all.

## Scores (1 to 5, merit if the video existed)
| Criterion | Pushed v1.4 | Local v1.5 if pushed and shown |
|---|---|---|
| Technological Implementation | 4.0 | 4.0, 4.5 with a real on-device answer on screen |
| Design | 4.0 | 3.75 to 4.0 (see scope risk) |
| Potential Impact | 3.0 | 3.0, 3.5 with one real number in the video |
| Quality of the Idea | 3.5 | 3.75 to 4.0 if the widget builder is shown |
| Average | 3.6 | 3.6 to 4.1 |

### Technology
Strong: deliberate per-task routing (offline parser, on-device, cloud only after consent), real `inferenceSource` chip, Remote Config for routing and caps, App Check, usage-only prompts kept on device. The new `DevicePrompt` / `CloudPrompt` split makes the privacy rule a type, which is a good story for an AI code review.
Cap: the Android on-device lane is unit-tested only. The only green chip ever seen is Chrome on a PC.

### Design
Complete product: onboarding, empty states, errors, honest model status, Undo everywhere.
Risk: HTTP and MCP connections, a widget builder, chat threads, side panel, limits and haunts in one launcher. A judge may read v1.5 as feature sprawl rather than "a calm home screen". The video has to pick a story and leave most of this out.

### Impact
Audience is still broad. No real before/after number from the phone's own usage data is shown anywhere.

### Idea
Haunted apps are distinctive. The cloud widget builder (cloud writes a small widget spec once, the phone runs it with no model) is the clearest "the split is why it works" example in the project, and it is currently invisible in README and the submission text.

## Do now, in order
1. OWNER: record and upload the video (3 min max, public, English). This is the only Stage 1 fail.
2. Freeze features. Let the live-line chat finish, run the unit tests, commit by explicit path.
3. Fast-forward push: `git push origin main:submission` (main contains c2e7406, so no force is needed). Build and attach a v1.5 release APK.
4. README and buildhybridai.md: add the widget builder row to "Where Firebase AI Logic is used" and one paragraph on why it is cloud once, phone after. Update "New in" from 1.4 to 1.5.
5. Video beats: home on the phone, typed ask with Send consent and the cloud chip, airplane mode still answering offline words, Chrome page with the green on-device chip labelled as Chrome on PC, one widget built by the cloud then running offline, one real usage number.
6. Paste the video link in the three places above and in the Devpost form, then submit before 3:30 AM IST.
