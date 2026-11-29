# PomoDeck Launcher — design

Status: draft 1, 2026-11-25. Sources: Android A2UI docs ([overview](https://developer.android.com/develop/ui/compose/agentic), [render surfaces](https://developer.android.com/develop/ui/compose/agentic/render-surfaces), [custom components](https://developer.android.com/develop/ui/compose/agentic/implement-components), [catalogs](https://developer.android.com/develop/ui/compose/agentic/manage-catalogs)), Firebase AI Logic hybrid docs, ML Kit Prompt API limits.

## 1. Product in one line
The home screen shows only what today's goal needs. The assistant talks to you through small cards on the home screen, never a chat window.

Target user for the demo: a student in exam season who loses study blocks to "one quick check".

## 2. Home screen anatomy (top to bottom)

```
┌───────────────────────────────┐
│ NOW STRIP                     │  goal · time left in block · mode name
│ "Finish chapter 4 · 38 min"   │  small model chip: ● on phone / ☁ cloud
├───────────────────────────────┤
│ CARD SLOT (A2UI surface)      │  0–1 card, rarely 2. Empty most of the time.
│                               │
├───────────────────────────────┤
│ UP FRONT                      │  4–6 apps chosen for this goal, large tiles
│  [Notes] [PDF] [Timer] [Dict] │  each with a one-line reason on long-press
├───────────────────────────────┤
│ TUCKED  · 14 apps · until 11:00│ one quiet pill; tap = shelf with reasons
├───────────────────────────────┤
│ CAPTURE BAR  "Add a thought…" │  text in → on-device sorts it into a step/note
└───────────────────────────────┘
```

Rules:
- The card slot is empty by default. A card appears only on a real trigger (block ending, mode change, unlock request, morning plan). Max one new card per unlock.
- Nothing is ever hidden without a visible count and a way back. Tucked apps open behind a short reason prompt, never a hard block.
- The model chip is always visible. It is the hybrid story on screen and in the video.

## 3. Modes (visual states)
Three modes only. Each changes four tokens: background, accent, motion speed, density.

| Mode | When | Background | Accent | Motion | Up front |
|---|---|---|---|---|---|
| Focus | inside a goal block | deep ink, faint grain | one warm accent | slow, 400–600 ms, no bounce | goal tools only |
| Open | between blocks / free time | paper light | neutral | normal, 250–350 ms | usual top apps |
| Wind down | after set evening time | warm low-contrast dark | amber, dimmed | slowest, fades only | messaging, music, alarm |

Mode change animation: background colour cross-fades over 600 ms while app tiles re-sort with a shared-element move (tiles slide to new spots, tucked ones shrink into the pill). This is the "alive" moment; make it the demo's opening shot.

Typography: one display face for the Now strip goal text, one text face for everything else. No emoji, no gradients, no glow. Tiles: rounded squares, labels below, no badges in Focus mode.

## 4. A2UI: yes, fully custom rendering
A2UI never sends UI code. The agent sends JSON that names components from a **catalog you define**. Each catalog entry is a Kotlin `A2uiComponent` whose `Content()` is your own Compose code. So every card is drawn in the launcher's design system, not Material defaults. Anything outside the catalog is rejected by the renderer and reported back to the agent as an error.

Libraries (pre-1.0, AndroidX):
- `androidx.a2ui:a2ui-model`, `androidx.a2ui:a2ui-engine` — parsing, validation
- `androidx.a2ui.compose:compose-runtime`, `androidx.a2ui.compose:compose-ui` — rendering, `A2uiComponent`, `A2uiCatalog`
- optional `androidx.compose.material3:material3-a2ui` — Basic Catalog (use only as a fallback reference)
- Spec version supported: A2UI 0.9.1

### 4.1 The catalog `pomodeck/v1`
Keep it small. Every component costs prompt tokens, and Nano's context is ~4,000 tokens.

| Component | Props | Interaction | Used in |
|---|---|---|---|
| `Card` | `eyebrow`, `title`, `children`, `tone` (calm/alert/warm) | — | every surface root |
| `Line` | `text` (dynamic), `style` (body/quiet/strong) | — | all |
| `Step` | `label`, `done` (two-way bool) | tick writes to data model | plan, check-in |
| `Choice` | `options[]` (2–3), `action` | dispatches chosen option | check-in, decisions |
| `Timer` | `minutes`, `action` | start/extend block | check-in, plan |
| `AppTile` | `app` (app key, not package), `reason` | opens app via local function | plan, wind down |
| `Reason` | `prompt`, `value` (two-way string), `action` | submit reason | unlock gate |
| `Progress` | `value` 0–1, `label` | — | weekly review |
| `Actions` | `primary`, `secondary` (each an action + label) | dispatch | all |

Local client functions in the catalog:
- `openApp(appKey)` — resolves a key from the installed-app list. The model never sees or sends raw package names, so it cannot launch something not installed.
- `formatDuration(minutes)`.

### 4.2 Safety on actions
All `dispatchAction` events go to an `A2uiActionInterceptor` in the app, not back to the model by default. The interceptor:
- maps known action names (`start_block`, `extend_10`, `tick_step`, `allow_15`, `snooze`) to app code;
- drops unknown actions and reports an error to the agent;
- asks for a tap-to-confirm before anything that changes rules (new tuck rule, deleting a step).

## 5. Hybrid: who writes which card
Nano is small and slow-ish (hundreds of ms to seconds) with a 4k context and a per-app quota. It should not write raw A2UI.

**Two paths, one renderer:**

```
On phone (Gemini Nano 4)                     Cloud (Gemini via AI Logic)
structured output, tiny JSON schema           full A2UI 0.9.1 messages
   {"card":"checkin","line":"...",               createSurface / updateComponents /
    "options":["Wrap up","Plan next"]}           updateDataModel, using pomodeck/v1
            │                                              │
   CardCompiler.kt (local, deterministic)                  │
   turns the intent into A2UI messages                     │
            └──────────────► A2uiMessageProcessor ◄────────┘
                                   │
                         A2uiSurface in CARD SLOT
```

Why this is the good part for judges:
- Nano only fills a small schema (structured output is supported on device), so it stays fast and reliable. The app compiles it into A2UI locally.
- Cloud Gemini gets the whole catalog schema and builds richer cards (multi-step plans, weekly review).
- Both render identically, so on a phone without Nano the launcher looks the same, just with the cloud chip.

| Task | Where | Trigger | Data that leaves the phone |
|---|---|---|---|
| Sort installed apps vs goal (cached) | phone | goal set / mode change | none |
| Check-in card at block end | phone | timer | none |
| Unlock gate: judge typed reason | phone | tap tucked app | none |
| Capture bar: sort thought into step/note | phone | submit | none |
| Goal → plan card | cloud | new goal | goal text only |
| Weekly review card | cloud | Sunday evening | aggregated counts only, no app names unless user opts in |
| Anything on a non-Nano phone | cloud | same triggers | same as above, shown with cloud chip |

Routing lives in `HybridRouter.kt`. Thresholds (max words for on-device, which tasks are cloud-only) come from Remote Config so they can be tuned without a release. Firestore stores goals, plans and steps. App Check on every AI Logic call.

Performance rule: the home screen never waits for a model. App order comes from the cached sort; cards animate in when ready, with a skeleton for at most 1.5 s, then give up silently.

## 6. The surfaces (card designs)

**Check-in** (on phone, block ending in 5 min)
- eyebrow "5 min left" · title "Chapter 4, section 3 left"
- Choice: "Wrap up" / "Add 10 min"
- quiet Line: "Next: revise formulas"

**Unlock gate** (on phone, tap Instagram in Focus)
- title "Instagram is tucked until 11:00"
- Reason field: "What do you need it for?"
- model judges the reason → either "Go ahead, 10 min" Timer, or "Sounds like a break. Take 5 after this section?" Choice
- always a plain "Open anyway" secondary action

**Plan** (cloud, new goal)
- title = goal · 3–5 Steps with estimated minutes · AppTiles for the tools · Timer "Start first block"

**Wind down** (phone, evening)
- one Line with tomorrow's first step · AppTile alarm · Actions "Done for today"

**Weekly review** (cloud)
- Progress per goal · two Lines of honest summary · Choice "Keep this rhythm" / "Lighter week"

## 7. Motion
- Card in: fade + 12 px rise, 320 ms, ease-out. Card out on resolve: content collapses into the Now strip (shared element), 280 ms.
- Ticking a Step: check draws, row fades to quiet style, Now strip progress updates.
- Mode change: see section 3.
- Respect reduced motion: cross-fades only.

## 8. Build order (5 days)
1. Launcher core: HOME activity, installed apps, launch, Up front / Tucked / pill, modes with static rules. Must work with no AI.
2. Firebase: AI Logic (`PREFER_ON_DEVICE`), App Check debug provider, Remote Config, Firestore goals.
3. A2UI: catalog `pomodeck/v1` (Card, Line, Choice, Timer first), processor + surface in card slot, interceptor. Feed it hand-written JSON first.
4. On-device intents + CardCompiler, then cloud plan card with full A2UI.
5. Polish motion, model chip, onboarding (set first goal), video.

Cut list if late: Weekly review, Capture bar, Wind down mode.

## 9. Open questions to verify in code
- Exact A2UI 0.9.1 message names and payload shape: read the spec on a2ui.org before writing CardCompiler.
- Library versions on Google Maven for `androidx.a2ui*`.
- Whether AI Logic on Android lets you read which model answered (Web documents this; check Android API) for the chip.
- Whether ML Kit GenAI calls are allowed while the launcher is the foreground HOME activity (should be yes).
