# Plan review 4: v1.3 agentic Pomo, A2UI chat, home redesign, ghost haunt, app limits

Reviewer: worker session for item it_20eaf843. Read-only review. No code, commit or push.
Repo head at review: fb77534 (v1.2). Code paths are under `F:\Abin\Buildhybridai\android\app\src\main\java\com\ajstudio\pomodecklauncher\` (short: `src/`).
Nothing here was run on a device. SDK facts come from the jar in the Gradle cache and from official pages, listed at the end.

## Short verdict

Build the agent on the Action / Plan / LocalParser code that already exists, not on SDK function calling. Write our own small A2UI-shaped card renderer instead of the androidx one. Do limits with the launcher gate plus the existing Usage Access ingest, with no AccessibilityService. Put chat in its own ViewModel before anything else touches HomeViewModel. Cut the "model writes UI" idea.

## A. SDK facts (function calling, on-device)

1. **Cloud function calling exists in firebase-ai 18.2.0.** The API jar `F:\DevCache\gradle\caches\8.14\transforms\1b86d3d564c8faf1e4957d3b342d7915\transformed\firebase-ai-18.2.0-api.jar` contains `type/FunctionDeclaration`, `type/Tool`, `type/ToolConfig`, `type/FunctionCallingConfig`, `type/FunctionCallPart`, `type/FunctionResponsePart`, and also `AutoFunctionDeclaration` and `annotations/Tool`. So tools work in cloud mode.
2. **On-device does not do tools.** The hybrid guide ("Features not yet supported") says tools (function calling, code execution, URL context, grounding) do not fall back to the cloud. It recommends `ONLY_IN_CLOUD` for tools. Multi-turn chat is also unsupported on-device: history is flattened into one text prompt. On-device limits: 4000 tokens per request, avoid output over 256 tokens, foreground only, English and Korean validated, per-app quota (`BUSY`, `PER_APP_BATTERY_USE_QUOTA_EXCEEDED`). Structured output (JSON) is listed as supported for hybrid.
   - Fix: the plan must not say "ToolRegistry using Firebase AI Logic function calling" for the hybrid path. Design two lanes:
     - Lane 1 (default, offline): `LocalParser` (`src/actions/Actions.kt:37`) turns everyday commands into a typed `Action` (`Actions.kt:15-28`: OpenApp, MoveApp, StartTask, SetGoal, Remember, ...).
     - Lane 2 (on-device): ask Nano for one JSON object `{"tool": "...", "args": {...}}` using `ONLY_ON_DEVICE` (existing `deviceOnly` model, `src/ai/HybridAi.kt:43`), then validate it in Kotlin against the registry. Pick the tool from a short list in the prompt (about 10 names plus one-line args). Reject unknown tools. Keep the prompt under the 2,500-token tech rule.
     - Lane 3 (cloud, only when the phone has no Nano or the user allowed it): `FunctionDeclaration` with `ONLY_IN_CLOUD` (`HybridAi.kt:52`).
3. **The cloud function-call loop leaks usage if done the textbook way.** The documented loop sends the function result back to the model (`FunctionResponsePart`). The plan says "tool results that contain usage stay local", which is incompatible with that loop.
   - Fix: never send a `FunctionResponsePart` for usage tools. Make one cloud call, read the `FunctionCallPart` (name + args), run the tool locally, render the result locally, and phrase it with rules or `phraseOnDevice` (`HybridAi.kt:63`). Do not use `startChat` and do not use `AutoFunctionDeclaration` (it runs the loop for you).
4. **Do not send the installed-app list in tool schemas.** An `enum` of package names or labels in a `FunctionDeclaration` uploads what the user has installed. Fix: declare `app` as a free string, and resolve it locally with `domain/Finder.kt`.
5. **Chat history conflicts with the tech rule "Single turn only".** Fix: store threads for the user to read (UI only), and build each model call from the new message plus at most 2 short lines of context and the goal text. No `startChat`, no replay of the thread. Say this in the plan so nobody "improves" it later.
6. **Every typed message in chat must keep the consent rule.** Product rule: on-device first; without Nano, ask "Send just this question?". A thread with 20 messages would ask 20 times. Fix: a per-thread header toggle "Use cloud for this chat" (default off, wording says exactly what is sent: your message and your goal text). Offline lane 1 and 2 still work with it off. The `unavailable` flag in `AiReply` (`HybridAi.kt:75-83`) already drives this.
7. **`PREFER_ON_DEVICE` can silently go cloud for the generic `ask`** (`HybridAi.kt:85`, `src/HomeViewModel.kt:344, 396`). Chat must call only `askOnDevice` or an explicit cloud path after consent, never `ask`, for anything that includes usage-derived text.

## B. A2UI

8. **What it is today.** A2UI is Google's open protocol for agent-generated UI: JSONL messages, a fixed catalog of components the app owns, no code from the agent. A2UI 1.0 (first stable) was announced 11 Nov 2026 (Google developers blog). The spec is at a2ui.org (v1.0). Android has an official Compose renderer: `androidx.a2ui.compose:compose-runtime` and `compose-ui`, version **1.0.0-alpha02** (21 Oct 2026); Material 3 catalog artifact `androidx.compose.material3:material3-a2ui`. The release notes show the basic catalog id still at `v0_9`. Licence: I did not read a licence file. AndroidX is normally Apache 2.0, but treat it as unverified until checked in the POM.
9. **Do not adopt the androidx renderer for v1.3.** Reasons:
   - It is alpha, and its API changed between alpha01 and alpha02 (`A2uiBasicCatalogV1.Functions` replaced the function list).
   - The release notes say Compose libraries moved to compileSdk 37.1 and require "transitively updating compileSdk" for apps. We are on compileSdk 36 with Compose BOM 2025.06.00 (`android/app/build.gradle.kts:19, 78`) and the tech rules pin compileSdk 36, AGP 8.10. Pulling it in means a toolchain upgrade two items before a release. Not simple.
   - Our catalog is 6 widgets in the dark PomoDeck palette. The M3 catalog buys nothing.
   - Fix: implement a minimal subset of the A2UI JSON shape ourselves: a surface = flat list of components `{id, component, ...props, children:[ids]}` plus a root id, parsed with `org.json` (already on Android). Components: Text, Button, Row, Column, List, Card, plus our custom AppChip and Toggle, and a Confirm card (Card + 2 Buttons). Unknown component type or bad props renders nothing and logs. Buttons carry an `action.name` string that maps to a registered Kotlin handler, never code. Keep naming close to the spec so a later swap to the androidx renderer is a catalog change.
10. **The model should not author the UI.** Nano cannot reliably emit valid component JSON, and a cloud model that sees usage data to lay out a card breaks the privacy rule. Fix: tool results produce cards in Kotlin (a `Card` builder per tool). The model supplies only the tool choice, args and one or two sentences of text. Call it "A2UI-format cards" in the plan, not "agent-generated UI". The owner still gets the chat experience he asked for.
11. **Cut from the first card set:** the plan's "toggle" can stay (limit on/off), but add no form inputs, charts, images or video. Add a chart (usage bars) only if it is a single custom component fed by local numbers.

## C. App limits without a hard block

12. **Recommended approach (simplest): the launcher is the gate, Usage Access is the meter, no AccessibilityService.**
    - When the user opens a limited app from our home (the `onLaunch` path), if today's time for it is over the limit, show the gentle pause screen with **Open anyway** as the biggest button. This costs no battery and no new permission.
    - For apps opened from notifications, other launchers or shortcuts: reuse `UsageIngestor.ingest` (`src/data/UsageIngestor.kt:16`, already `queryEvents` based, no-op without access, `Ghosts.hasAccess` at `src/data/Ghosts.kt:20`). Run it on return to home and from the existing overlay/foreground service on screen-on only. If a limit is crossed, show a low-priority notification "You have used 45 min of X today". It cannot interrupt the app, and that is the point.
    - Optional, opt-in second step: a small overlay nudge while the app is in front, reusing the existing SYSTEM_ALERT_WINDOW grant (`AndroidManifest.xml` has it). Poll `queryEvents` every 15 to 30 s only while the screen is on and the overlay service is running. Show a dismissible chip, not a full-screen cover.
13. **Why not AccessibilityService.** Google Play's policy restricts Accessibility API use to apps whose core purpose needs it, requires a prominent disclosure, and reviewers reject uses that read other apps' screens or window titles for convenience features. A launcher gate/limit helper is a likely reject. It also contradicts the product rule "usage data never leaves the phone / never hide": the user would reasonably fear it. Skip it.
14. **Why not a polling foreground service for everything.** Polling `UsageStatsManager` every 1 to 2 s to detect the foreground app costs real battery and CPU. The service already exists (`foregroundServiceType="specialUse"`, subtype text "floating assistant bubble the user turned on"). Adding "app limit enforcement" to it changes its declared purpose; update the subtype text and the Play Console FGS declaration if you add it. Prefer the event-cursor approach in point 12.
15. **MIUI behaviour (Redmi test phone).** MIUI kills background services unless Autostart and "No restrictions" battery are set, and blocks starting an activity from the background and showing pop-ups over other apps unless "Display pop-up windows while running in the background" and "Show on lock screen" are allowed. So: do not depend on a background process for the limit. The launcher gate works with no extra permission. The overlay nudge needs those MIUI toggles, so show a one-line "this needs 2 settings on Xiaomi phones" help only when the user turns the nudge on. Not verified on a device in this review.
16. **Product rules the screen must obey.** Usage Access is opt-in (product rules). The pause screen must always have a visible Open anyway (rule: never block without a way back). Pause only delays: no counter lock, no "can't open today". Limits are per app, minutes per day, default off. A limit never moves or hides an icon.
17. **Time-waste in chat.** `domain/TimeWaste.kt` already produces hits (`evaluate`, line 72). Surface them as chat cards through a read-only tool `usage_summary`. Do not write a second detector.

## D. Haunted apps: ghost avatar that stays

18. **The owner wants no return; the product rules want a way back.** Current motion is out, hide, back (`src/home/RunAway.kt:16-17, 58`; `src/ui/Haunted.kt:49, 77-91`). New behaviour: run, then morph into a ghost avatar at a hiding spot and stay there while haunted.
    - Risk: if the ghost sits on another app's cell, that app is hidden. Fix: the hiding spot is a **visual swap** with one neighbour cell. The neighbour's icon is drawn in the ghost's real cell, both remain visible with labels. A swap table (`haunt_spot(pkg, slot)`) is display-only; the real order, the Undo stack and All apps do not read it.
    - Cap it: at most 3 haunted apps with spots per page, and when the grid size changes (page, edit mode, rotation) fall back to the real cell. In edit mode and in the All apps list, draw real positions with a small ghost badge, so reordering never fights the swap.
    - The ghost must keep a text label, three quick taps open (existing `HauntTracker`, `src/domain/Haunt.kt:11, 28`), and long-press offers "Stop haunting" (existing, `HomeViewModel.kt:450-453`).
    - Animations off (`RunAway.enabled(animatorScale)`, `RunAway.kt:66`): no run, the app just becomes the ghost at the spot.
19. **Persist the spot or drop it.** Without storing it the ghost "returns" on every restart, which is the behaviour the owner dislikes. Store slot per pkg. Simple rule: choose the spot once, when haunting starts, as the free-most neighbour; keep it until un-haunted.

## E. Home redesign

20. **Scope.** "Bigger, fun, stylized" plus proper labels is a visual pass over `src/ui/HomeScreen.kt` (`AppTile` at line 333, dock at 311), `src/ui/Theme.kt`, `src/ui/Type.kt`, and icon styling in `src/data/IconStyler.kt`. Keep the product rules: familiar layout, no auto-moving apps, one-colour glyph option (grayscale research) stays selectable.
21. **"The one-colour green icons get proper labels" is ambiguous.** It may mean (a) text labels under the dock (the dock draws `showLabel = false`, `HomeScreen.kt:325`), or (b) replacing the green glyph icons with proper icons plus a label. Recommend (a) plus larger type, and keep the grayscale/one-colour mode as the default of the Look setting. Confirm with the owner before the design brief.
22. **Contrast and size.** Muted text `#8B95A5` on `#0C1017` is fine for 14sp and above; do not shrink labels below 12sp when making tiles bigger. Bigger tiles mean fewer per page: check the 4x5 grid, `Reorder` spots and page dots still work (`src/home/Reorder.kt`).
23. **Do the home pass after the chat core, and make it token-only.** Change tokens and tile composables, not the haunt or chat logic, so item B does not wait on A.

## F. The agent itself

24. **Reuse, do not rebuild.** `Actions.kt` already has the typed actions, a `Plan(title, detail, action, button)` confirm shape (`Actions.kt:31`) and `ActionRunner`. The registry is that, plus:
    - `open_app`, `move_app` (existing Reorder), `set_limit`, `usage_summary`, `start_task` (TaskRunner), `search` (WebSearch), `remember`/`forget` (existing).
    - Each tool: `name`, short description, arg validator, `needsConfirm`, `run()`, and a card builder. Read-only tools (usage_summary, search, open_app) skip the confirm; anything that changes layout, limits, memory or tasks shows the confirm card first (matches the plan).
25. **"Edit the layout" must stay opt-in per action.** The product rule says apps never move on their own. A confirm card showing the exact move ("Move X to page 1, spot 3") and an Undo (existing Undo, `home/UndoLabel.kt`) satisfies it. Do not allow batch rearrangements from one message without listing each move.
26. **Threads and messages storage.** `usage.db` is at version 5 (`src/domain/Schema.kt:8`, `upgrade` at line 27, steps only create). Add v6 with two tables: `threads(id, title, updated_at)` and `messages(id, thread_id, role, text, card_json, at)`. Add a retention cap (for example last 200 messages per thread, 30 threads) and "Delete all" must also clear them (the Deck delete-all path). Cards stored as JSON in the message row, so history renders without re-running a tool.
    - Privacy: message text can contain usage figures. It is in usage.db, which is `allowBackup="false"` (manifest), good. Never log message text.
27. **Tool results with usage never go into a cloud prompt.** Add a unit test: build the cloud prompt for each tool path and assert it contains no package name, minute count or label from the usage tables. The memory file for QA r7 says tests were green while behaviour differed, so also check the real outgoing request on a device with the no-Nano emulator.
28. **Error and offline behaviour.** Every tool must work with no network and no Nano via lane 1. If the model returns an invalid tool JSON, fall back to a plain text reply plus the "Try: open X, set limit Y" hint, never an exception bubble. Reuse `Warm.*` lines (`src/domain/Warm.kt`).
29. **Nano availability on test hardware.** Redmi and the `qa_pomo` emulator have no Nano (per project memory), so lane 2 (on-device JSON) cannot be verified by QA there. Plan says so: mark lane 2 as "implemented, unit-tested on prompt/parse, not verified on a Nano device" in the release notes. Do not claim it works.

## G. Floating Pomo and shared files

30. **The floating overlay is plain Android views, not Compose.** `src/overlay/PomoOverlayService.kt` builds a bubble `FrameLayout` (line 59), a thin line and a small ask window (line 64) with `WindowManager` `TYPE_APPLICATION_OVERLAY` (line 134). The header comment says "No app names are read here" (line 48). Opening the same chat panel inside an overlay means hosting a `ComposeView` in a service (needs a `SavedStateRegistryOwner` and lifecycle owner) and a focusable window for typing, with keyboard problems on MIUI. Fix: **floating Pomo opens `MainActivity` on the chat route** (a deep-link extra) instead of hosting chat in the overlay. The ask window stays as the quick one-line ask (existing), and its result opens the thread. Much simpler, and the chat code lives in one place.
31. **HomeViewModel is 966 lines** (`src/HomeViewModel.kt`) and owns haunting (lines 150-160, 218-223, 450-457), ask routing (344, 375, 396) and state. Four items editing it in parallel will conflict. Fix: first create `ChatViewModel` + `chat/` package (ToolRegistry, cards, thread store) and have HomeViewModel hand off only the "open chat" event. Limits go into a new `LimitsStore`/`LimitsViewModel`. HomeViewModel gets only one-line wiring from each item.
32. **Order and owners (one owner per shared file).**

| Step | Item | Does | Owns |
|---|---|---|---|
| 0 | base (conductor or A) | version bump 1.3 / code 14, `Schema` v6 migration with both new table sets (threads/messages, `limits`, `haunt_spot`) in one step, Theme tokens, Manifest edits | `Schema.kt`, `SqliteUsageStore.kt`, `Theme.kt`, `Type.kt`, `AndroidManifest.xml`, `build.gradle.kts` |
| 1 | A agent core | `chat/` package, tool registry (reusing Actions), card renderer, ChatViewModel, chat screen | `HomeViewModel.kt` (only the open-chat hook), `ai/HybridAi.kt`, `actions/` |
| 2 | B home | tokens, tiles, labels, ghost avatar and visual swap | `ui/HomeScreen.kt`, `ui/Haunted.kt`, `home/RunAway.kt`, `domain/Haunt.kt`, `Look.kt` |
| 2 | C focus (parallel with B, separate files) | limits store, pause screen, usage insight screen, notification | `domain/` limits files, `ui/Pause.kt`, `ui/Insight.kt`, `TimeWaste.kt` read only |
| 3 | D floating Pomo | deep link to chat, ask window result opens thread | `overlay/*`, manifest intent extra only |
| 4 | QA, fixes, release | | |

   - Rule: only step 0 edits `Schema.kt`, `SqliteUsageStore.kt` and the Manifest. Later steps ask step 0's owner, or append in a later separate commit after earlier steps are merged. This avoids two items both bumping `Schema.VERSION` (a real crash if the old DB meets a skipped version, as the earlier review found).
   - Run B and C in parallel only if they touch different files as listed; both need `ui/HomeScreen.kt` for the launch gate. Give C a single hook (`onLaunch` goes through `LimitGate.check(pkg)` in `HomeViewModel`) that A/B do not touch, and have B own all of `HomeScreen.kt` layout.
33. **Migration test.** Schema v5 to v6 must keep all events on an upgraded phone (the earlier QA did this 1 to 4). Add the same upgrade test for v6 and run it with a real v5 file.

## H. Flaws, wrong premises, scope cuts

34. **Premise: "full agent like a desktop agent app" with Nano.** Nano is a small single-turn model with a 4000-token window. Realistic scope: the offline parser covers the tools reliably; the model makes natural phrasing and Q&A better. Say in the plan that general Q&A quality differs by lane, and that the chip shows the real `inferenceSource` (product rule: never faked).
35. **Scope cuts to stay simple.**
    - No AccessibilityService, no auto-blocking.
    - No model-authored UI; fixed card builders.
    - No second search engine: `search` = existing WebSearch intent (`Actions.kt:20`) or a local app finder.
    - No thread folders, rename, export, or sync. Create, list, open, delete, delete all.
    - No streaming in v1.3 unless it comes free (`generateContentStream` exists, but on-device output is short).
    - Skip per-app schedules and categories for limits; one number per app.
36. **Privacy risks to close.**
    - Cloud lane: only the typed message and goal text. No app names from usage, no minutes, no thread history, no memories text unless the user is told (existing memory sending rule, see `cloudMemory` in `HomeViewModel.kt:344`; check it is not attached to chat calls).
    - Tool args like "limit Instagram to 30 min" are the user's own words; that is allowed, but tool results are not.
    - Chat card JSON stored locally includes usage numbers: covered by Delete all.
    - Do not add analytics/telemetry for chat.
    - Notification text for limits shows an app name on the lock screen. Use `VISIBILITY_PRIVATE` with a public version that says only "Pomo check-in".
37. **Play policy for the manifest.** No new dangerous permission is needed for the recommended design. `PACKAGE_USAGE_STATS` is already declared (special access, in `AndroidManifest.xml`). `QUERY_ALL_PACKAGES` stays absent (uses `<queries>`). If you add the notification for limits, `POST_NOTIFICATIONS` is already declared. If the FGS purpose text changes, update the Play declaration.
38. **Dependency and size.** Recommended design adds no dependency. Jar-based size check not needed. Keep `firebase-ai-ondevice` at the pinned beta08; do not bump to get tools, none of its docs promise them.
39. **Tests that must exist before QA.** Parser/validator for the tool JSON (bad JSON, unknown tool, wrong arg type); card parser (unknown component ignored); confirm-before-change for every mutating tool; cloud prompt privacy assertion; limit gate (under, over, Open anyway always reachable, access off); haunt swap does not alter `Reorder` order or Undo; v5 to v6 migration with data. Also an emulator run of: no-Nano chat message shows the consent prompt, and the pause screen on a limited app.
40. **Honest labelling in QA/release notes.** Say which parts were only compiled or unit-tested (Nano lane 2, MIUI overlay nudge) and which were seen on the Redmi or emulator. A green suite does not prove the chat path calls the new code, so QA must open the chat from the real home and from the floating Pomo.

## Open questions for the owner (only these two)

- Point 21: do "proper labels" mean text labels under the existing icons (recommended) or new non-green icons?
- Point 18: confirm the visual-swap rule (the ghost takes a neighbour's cell, the neighbour appears in the ghost's old cell, both labelled) is acceptable instead of a free-floating ghost.

## Sources checked

- Jar listing: `firebase-ai-18.2.0-api.jar` (FunctionDeclaration, Tool, ToolConfig, FunctionCallingConfig, FunctionCallPart, FunctionResponsePart, AutoFunctionDeclaration, InferenceMode, OnDeviceConfig).
- Firebase AI Logic hybrid get-started, "Features not yet supported": https://firebase.google.com/docs/ai-logic/hybrid/android/get-started
- Firebase function-calling guide: https://firebase.google.com/docs/ai-logic/function-calling
- A2UI 1.0 announcement: https://developers.googleblog.com/a2ui-10-build-delightful-fast-reliable-agentic-experiences/
- A2UI spec: https://a2ui.org/specification/v1.0-a2ui/
- AndroidX A2UI Compose release notes (alpha02, compileSdk 37.1): https://developer.android.com/jetpack/androidx/releases/a2ui-compose
- Render surfaces guide: https://developer.android.com/develop/ui/compose/agentic/render-surfaces
- Not verified here: A2UI licence text, Play Accessibility policy wording at the time of release, MIUI settings on the exact Redmi build. Statements about those are from general knowledge and marked above.

Content was rephrased for compliance with licensing restrictions.

Skipped: reading every file in full, running anything on a device, checking Play policy pages live. Risk: points 13 and 15 are not verified against current policy text or the Redmi.
