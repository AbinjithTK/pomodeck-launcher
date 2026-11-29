# Plan review r1: PomoDeck launcher build plan

Reviewer read: steering rules, AGENT_DESIGN.md, RESEARCH_AND_KIROWEEN.md, store/DB/AI/memory sources. No code changed.

## Wrong premises

1. **Memory already exists in a different place.** `data/Memory.kt` stores goal and notes in SharedPreferences ("pomo_memory"). Item 1 says "stored in usage.db". Two memory stores will drift. Fix: item 1 migrates goal and notes into a new `memories` table (one-time import, then delete the prefs), and replaces `Memory.kt` rather than adding beside it.
2. **Schema change is not free.** `SqliteUsageStore` is `SQLiteOpenHelper(..., version 1)` and `onUpgrade` is `Unit`. Adding a table without bumping to version 2 and writing a real `onUpgrade` (CREATE TABLE IF NOT EXISTS) crashes or silently skips on the Redmi that already has a v1 file. Fix: make "DB v2 + upgrade test" the first task of item 1. Items 2 and 3 add more tables (rules, tasks), so version 3/4 must also be explicit.
3. **The `UsageStore` interface is the test seam.** New memory/rules/tasks methods go on it (or on a sibling interface) and `InMemoryStore` must be updated, or the 43 tests stop compiling. Fix: define `MemoryStore` as a separate interface now, owned by item 1, so items 2 and 3 only consume it.
4. **"Learned from accepted/dismissed suggestions" has no signal today.** Check that cards/bubbles actually record accept/dismiss. If not, item 1 must add that event in `SpeechQueue`/`HomeViewModel`, which touches the files item 2 also edits. Fix: list the exact call sites in the item brief.
5. **"Top 6-8 memories into prompts" vs the 2,500-token rule.** Recall must be capped by characters (about 600) and apply to the on-device path only after trimming, since the cloud fallback is the real path on this phone. Fix: add a unit test that the final prompt stays under budget with 8 long memories.

## Product-rule risks

6. **Privacy line.** Rule: usage data, notes and typed asks stay on phone; only goal text goes to cloud. A memory recalled into a cloud prompt can contain notes or app names. Fix: memories carry a `sensitivity` flag; only `goal` kind may enter a cloud-routed prompt. On the cloud fallback, send goal text only. Test this. The Privacy screen (item 2) must state exactly this, and "delete all" must wipe the memories table, prefs and insights.
7. **Helpers rule builder ("At 22:00 on weekdays Pomo will...").** Must offer only ask/suggest actions, never hide, lock or rest apps automatically. Slow-open and resting are opt-in per app. Fix: the action list is closed (say a line, show a card, ask to rest); no "hide app" action.
8. **Long tasks "ask before acting".** Notifications from WorkManager need POST_NOTIFICATIONS (API 33+), currently absent from the manifest. Fix: add permission with an opt-in prompt, and degrade to a card on next home visit.
9. **Copy rules.** Spec text in the plan itself uses quotes fine, but the new Deck app is a large surface for em dashes, arrows and brand names. Fix: add a unit test or a grep step in QA that scans `res/` and string literals for em dash, arrows and `-->`.
10. **Haunted-app dodging.** Check it stays reachable ("Open anyway" always visible) inside the new Look/Helpers settings; the Deck must offer a one-tap "turn haunting off".

## Collisions and hand-offs

11. **Shared files.** Items 1 to 3 all edit `HomeViewModel.kt`, `HomeScreen.kt`, `Theme.kt`, `PomoApp.kt`, `AndroidManifest.xml`, `Pomo.kt` and `SqliteUsageStore.kt`. Sequential is right, but each item must start from the previous commit on one branch, and each brief must list files it may touch. Fix: one `android` branch, commit per item, QA starts from a clean `git status`.
12. **Fonts and grain background in item 3 hit `Theme.kt` and every screen**, so they invalidate screenshots taken in items 1 and 2. Fix: move fonts and grain to the start of item 2 (the Deck is the screen that benefits), or to a separate small item before QA. Font files add APK size; use OFL fonts and record licences in the README.
13. **Item 3 is two projects.** Multi-step tasks plus visual polish. Split: 3a "Working on" tasks, 3b polish. If time runs out, 3a is the one to drop; drop it first (see 17).
14. **Web item 4 uses the same Firebase project and keys.** `google-services.json` is git-ignored and the web config must not be committed. Fix: web item reads config from a git-ignored `config.js`; add App Check debug token handling; never print keys. Do not run it in parallel with an Android Gradle build if it needs npm/Node on the same low-memory PC. The Chrome Gemini Nano web hybrid is itself an origin-trial/flag feature, so verify it works on this machine before promising it in the video.
15. **Kiro repo item 5 edits `DESIGN.md`, `.gitignore` and the README while items 1 to 3 change behaviour.** Specs for haunt/agents/search must describe what is built; write them after item 3, or mark them as design-first specs. Hooks that run a build must not trigger while another Gradle run is going (one-build rule). Make the build hook manual (`userTriggered`), the secret scan automatic.

## Missing for the hackathons

16. **Firebase AI Logic judging.** Missing: a visible, honest on-device vs cloud story. The chip must show the real `inferenceSource` (rule). The phone has no Nano, so every demo shows "cloud". Fix: record the on-device segment from the Chrome page (item 4) or a Nano-capable device, label it truthfully, and show App Check and PREFER_ON_DEVICE in the write-up. Also add a visible "what stayed on phone" counter in Privacy.
17. **Kiroween Costume Contest.** Items do not cover the checklist in `RESEARCH_AND_KIROWEEN.md`: `/.kiro` must hold real steering, specs and hooks and must not be git-ignored (currently only `ghost-apps` spec exists, no hooks, no README, no LICENSE); an installable APK on a GitHub Release; a demo video under 3 minutes with no third-party marks or music; a "how Kiro was used" write-up (20%). Fix: add a release item (signed or debug APK, README with screenshots, LICENSE Apache 2.0 with NOTICE for fonts, Rive file and Polyfork/other assets) and a submission-text item written to the short, plain-copy rule.
18. **Costume angle.** The "costume with a job" (ghost apps, haunted apps) is the hook. Ensure it is first on screen in the demo and in item 2's Look page (a Halloween/ghost style toggle), not buried.
19. **GitHub push is parked.** Judges need a public repo, so the push must be scheduled as a dated gate (suggest deadline minus 12 hours) and the secret scan hook must pass before it. Fix: add "owner picks GitHub account" as an explicit blocking question now, not at the end.
20. **Rive licence and asset provenance.** `pomo.riv` is the owner's; confirm. Fonts need licences in the repo.

## QA item

21. **QA must be independent and real.** Require: `gradlew testDebugUnitTest` count (expect 43 plus new), install on the Redmi, `uiautomator dump` plus screenshots (only while the launcher is the resumed activity, per privacy rule). MIUI blocks `adb input`, so taps are unverified; plan a manual owner checklist for tap flows (haunted dodge, Open anyway, rule builder save, memory forget, delete all). QA also verifies wiring: grep that every new memory/rule/task method has a production caller, since a green suite does not prove the app uses it.
22. **Upgrade test.** Install the v1-DB build, then the new build over it, and confirm no data loss.

## Suggested order

DB v2 + memory (1) -> fonts/grain + Deck screens (2) -> tasks (3a) -> Kiro repo/specs/README/LICENSE (5, after 3a) -> release + submission text -> QA. Web item (4) can run alongside only if it needs no Gradle.
