# v16 concepts: a home screen that works on intention

Research and design only. No app code, build, commit or device was touched. Written 2026-11-30 for work item it_eda781e6.

Owner's ask: "what can we implement to make a real use case and possibly score full; we want a fundamental UX and UI that is innovative and intentional and reinvents phone usage."

## How to read this

- Project facts come from `.kiro/steering/product.md` and `tech.md`, `docs/judge/round-3.md`, `docs/research/v14-product-research.md`, `docs/research/v15-launcher-basics.md`, `docs/design/v15-live-ai.md`, and the done notes `docs/work/live-ai-done.md`, `limits-done.md` and `release-v15-done.md`. File names below are under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`, shortened to `src/`.
- Outside sources: I opened the pages I link. Where I only read a search abstract or a summary page, I say so. I could not open the CHI 2024 paper (PDF type refused) or the Hunt 2018 full text, so I quote only abstract-level facts.
- Scores are my own judgement against the four criteria, using round 3's reasons for why each is not a 5. They are not predictions of the real judges.
- Deadline: round 3 says the submission closes Tue Dec 1 2026 03:30 IST. It is 19:19 IST on Nov 30 as I write, so about 8 hours remain. I could not read the live rules (round 3 got HTTP 403). If that deadline is right, only the first one or two slices of any concept can ship before it, and a multi-day measured result cannot exist before it. Every hour estimate below is for a full build, not for tonight.
- Product rules that bind every concept: familiar home first, never block, never hide without a way back, never move apps on its own, opt-in for Usage Access and for anything that slows an app, usage data stays on the phone, no third-party brands in UI copy, plain words, no em dashes, no arrows.

---

## 1. The core problem, in one person's words

The person is the owner: someone with a phone they use for work and goals, who wants it to help them get things done and not to pull them away. The brief itself says what they want: "intentional" and "reinvents phone usage". Today the launcher is familiar and kind, but it still lets every tap open an app without any thought, and its help (limits, haunting, check-ins) arrives after the habit has already started.

What the evidence says about that moment, the instant before an app opens:

1. **Most opens are not decisions.** In a study of the self-nudging app one sec, a short pause before opening led users to dismiss the attempt in 36% of cases, and users tried to open their chosen apps 37% less often overall. After six weeks, actual opens of the target apps fell 57% and people reported more satisfaction with their use ([PNAS 2023 abstract](https://www.pnas.org/doi/10.1073/pnas.2213114120), [PubMed abstract](https://pubmed.ncbi.nlm.nih.gov/36795756/)). A longitudinal study of the same kind of friction found it cut how often people tried to open target apps and led to more intentional openings over time ([Haliburton et al., CHI 2024](https://www-alt.medien.ifi.lmu.de/pubdb/publications/pub/haliburton2024chi/haliburton2024chi.pdf), search abstract only).
2. **Friction works faster than goals.** A pre-registered field experiment (N = 112) found design friction gave an immediate, significant drop in measured screen time, while a goal-setting intervention gave a smaller and more gradual one ([Zimmermann and Sobolev 2023](https://pubmed.ncbi.nlm.nih.gov/36577008/), [abstract](https://www.liebertpub.com/doi/abs/10.1089/cyber.2022.0027)). The same group found no immediate effect of less screen time on wellbeing or grades in the earlier student study ([EMAC proceedings version](https://proceedings.emac-online.org/pdfs/A2021-94058.pdf), snippet only). So the claim to make is "fewer unplanned opens", not "happier".
3. **A plan written as if-then beats a bare goal.** The Gollwitzer and Sheeran meta-analysis of implementation intentions found a medium-to-large effect on goal attainment (d = .65), stronger when the plan was in if-then form and the person was motivated ([paper PDF](https://socmot.uni-konstanz.de/sites/default/files/06_Gollwitzer_Sheeran_Implementation_Intentions_And_Goal.pdf)). The count of 94 studies and 8,000 people comes from a secondary summary ([summary](https://yukaichou.com/gamification-analysis/implementation-intentions-if-then-planning-gollwitzer/)), which I did not check against the paper. This evidence is general goal pursuit, not phone use. Nobody has shown it for a launcher, which is also what makes it a fresh idea.
4. **Blocking everything backfires, batching helps.** Silencing notifications for 24 hours made people less distracted but more anxious and less connected ([Pielot and Rello 2017](https://arxiv.org/html/1612.02314)). Delivering notifications in three predictable batches a day improved attention, mood and sense of control in a randomised trial (n = 237) ([Fitz et al. 2019](https://www.researchgate.net/publication/334490090_Batching_smartphone_notifications_can_improve_well-being), abstract). Predictability beat both silence and constant alerts.
5. **Colour and small cues move time a little.** Grayscale cut screen time by about 38 minutes a day in one student sample ([Holte and Ferraro 2020](https://www.researchgate.net/publication/340421051_True_colors_Grayscale_setting_reduces_screen_time_in_college_students), abstract) and about 28 minutes in a small cross-over trial of medical students ([PubMed](https://pubmed.ncbi.nlm.nih.gov/42518736/)). One summary notes one study found no change in unlocks and that people found it annoying ([summary, secondary](https://www.itechguides.com/grayscale-is-a-modest-nudge-for-cutting-phone-time/)). The launcher already uses one-colour glyphs, so this is covered and is not a new concept.

The problem in one sentence: the useful moment is the second before an app opens, and today no phone surface asks the person what they came for, in their own words, and then keeps their answer.

What is missing is evidence for this person. The Redmi holds 12,286 usage events (`docs/work/release-v15-done.md`), but no number from it has been turned into a before and after. That is the single most valuable thing the next build can produce (section 2, each concept).

### What intention-first tools do, and where they fail

- **Friction apps (one sec and similar):** a breathing pause or a question before a chosen app opens. Strong measured effect on opens (point 1). On iOS they use automations; on Android the mechanism differs and I did not verify it for any named product, so I do not describe it. What I can say from the studies: the effect is measured on average, and a Stanford project on adolescents notes most studies report only average effects, so it is unclear how the response builds or fades over time and who benefits ([project page](https://ed.stanford.edu/eds/project/who-responds-friction-individual-differences-and-temporal-dynamics-digital-wellbeing)). Habituation to a fixed pause is the known open risk. A pause that says something new each time and that the person wrote themselves is the design answer, but it is my judgement, not a finding.
- **Minimal launchers (Olauncher, Minute Launcher and others in `docs/research/v15-launcher-basics.md`):** a plain text home and hiding apps. They remove temptation but make the person do the planning, and hiding conflicts with our rule. Minute Launcher adds timers and friction before open (v15 doc, read from its listing, not its source).
- **Assistants that run the phone for you:** they need broad access (reading the screen) and the person loses sight of what happened. On Android that access is an AccessibilityService, which can read the content of every screen, and Google's stated position is that where a narrower API does the job, use that ([developer article](https://dev.to/rexa/how-to-block-apps-on-android-without-an-accessibilityservice-5gog), summary, not Google's own text).

### What a launcher can and cannot do on Android

From the Android docs and the developer articles linked here, plus our own v15 research:

- **A launcher sees its own launches.** When the person taps an icon on our home screen, we run the code that starts the app, so we can insert a screen first. We already do this for limits (`domain/LimitGate.kt`, `ui/Pause.kt`, `docs/work/limits-done.md`). No special permission is needed for this part.
- **A launcher does not see launches that start elsewhere:** from a notification, from Recents, from another app, or from a widget. Our gate cannot stop those. We must say so plainly in the settings text and in the demo notes. This is the main limit on every concept below.
- **Foreground app detection needs Usage Access and polling.** UsageStatsManager gives an event log, so you query a recent window and take the last resume event. There is no callback, so you poll, and you see the app but not the screen inside it ([developer article](https://dev.to/focsy/detecting-the-foreground-app-on-android-usagestatsmanager-vs-accessibilityservice-1i4p)). It is good for totals and bad for catching a moment. Our product rule keeps this opt-in.
- **AccessibilityService is instant and can see inside apps, but it reads screen content, needs a Play declaration, and some phone makers kill it** (same article). It is against our rules and not needed. We do not use it.
- **App shortcuts are readable by the default home app.** `LauncherApps.getShortcuts` with a `ShortcutQuery` is the supported route, and our v15 research notes it throws unless we are the home app ([ShortcutQuery reference](https://developer.android.com/reference/android/content/pm/LauncherApps.ShortcutQuery), [LauncherApps](https://developer.android.com/reference/android/content/pm/LauncherApps)). I did not test it on the Redmi.
- **Notification content needs a notification listener**, a heavy opt-in permission. We do not read other apps' notifications.
- **On-device Nano:** neither test phone has a model (`docs/design/v15-live-ai.md`, `docs/judge/round-3.md`). Every on-device claim below must also work with the lane-D-else-facts rule that is already built.

---

## 2. Three concepts for a new core interaction model

All three keep the familiar grid exactly as it is. What changes is what happens at the moment of a tap, or what the home offers beside the grid. None moves or hides an app. All three are opt-in for the apps they touch.

Shared cost already paid in v1.5: the pause screen with Open anyway always visible, the app limits store, the Usage pages and digest, live lines with the facts fallback, the chat tool lanes with Confirm cards and Undo, Widget Studio with A2UI, the haunt tap handling, hybrid routing with the real chip. The v15 done notes list 625 passing unit tests.

---

### Concept A: The Door ("What for?")

**One line:** for apps the person picks, a tap on the icon opens a small door that asks "What for?" in one line, sets a short visit, and gives a receipt afterward.

**The user's moment.** Their thumb is already moving to an app they have opened ten times today without meaning to.

**What they see and do (screen by screen).**
1. Setup, once: in the Deck, "Doors" lists apps. They switch on two apps. Text: "Pomo will ask what for before these open. Open anyway is always there."
2. They tap the app on home. A half-height sheet over the home, not a new screen: Pomo's live line (for example "Back so soon?") and one text field "What for?". Under it, three one-tap chips made from their own notes and past answers ("Check messages", "Look something up", "Just bored"). Open anyway is the big button. Not now returns home.
3. They tap a chip or type "reply to Riya about Saturday", then "Open for 5 min". The app opens.
4. After the visit window ends and they return to home (we see the return because home resumes), a one-line receipt: "Five minutes. Did you get it?" with Yes, Not really, and Not now. "Not really" offers to set a limit with the existing Confirm card.
5. The Deck page "Doors" shows the week: opens asked, opens that ended with Yes, opens answered "Just bored", and the app's opens per day against the baseline.

**What the model does that plain code cannot.**
- Reads the typed reason and sorts it into one of a few kinds (a task, a look, a habit) so the receipt and the chips adapt. Plain code can match a chip, not free text like "see if Riya replied about Saturday".
- Writes the sheet line and the receipt line live from the digest (opens today, last answer), on the phone when a model exists, else a plain facts line. This is the existing lane D then facts rule in `docs/design/v15-live-ai.md`.
- Honest limit: the classification is a small job. Without a model the typed text is stored and the chips still work, so the AI is an enhancement here, not the spine. This is the weakest AI story of the three.

**What reuses v1.5 code.** `domain/LimitGate.kt` (the gate decision, generalised from "over a limit" to "door on"), `ui/Pause.kt` (the layout and Open anyway), `data/LimitCheck.kt`, `HomeViewModel.launch()` (the single seam where a tap becomes a launch), `domain/LiveLines.kt` and `ai/LiveAi.kt` (new line kinds DOOR and RECEIPT), `chat/Cards.kt` (the set-limit Confirm card), `ui/UsagePages` and `domain/UsageDigest.kt` for the weekly view, `domain/Recall.kt` for the chips.

**Measurable result for a 3 minute video.** "Opens of one app per day": the 7 day baseline from the phone's own events against days with the door on, plus the share of opens that ended with Yes. The one-sec result (57% fewer opens after six weeks) is the benchmark, not the claim.
How to get a real number from the owner's phone: before enabling, compute the app's opens per day for the last 14 days from `usage.db` with the existing `UsagePages.build` (no new data). Turn the door on for 3 to 7 days and show a card with the two rates side by side. State the days and that it is one person.

**Risks against the rules.**
- Slows an app down, so it must be opt-in per app (it is) and Open anyway must never need a second tap or a wait. Do not add a countdown before the button works. Zimmermann and Sobolev found friction effective, but our rule forbids forcing the delay.
- Bypasses (notification, Recents) are invisible to it. Say so on the setup screen.
- Habituation to a fixed question. Mitigation: the line is live and the chips change.
- Typed reasons are personal text. They stay on the phone (stored like notes), never in a cloud prompt. The cloud lane would carry only part of day, as today.
- Close to existing friction apps, so novelty is low.

**Build estimate: about 11 hours, 4 slices.**
1. Door gate and sheet on `launch()` for chosen apps, with the store and Deck switches (4 h).
2. Reason capture, chips, receipt on return (3 h).
3. Live lines DOOR and RECEIPT with facts fallback and checks (2 h).
4. Weekly "Doors" page and baseline compare (2 h).
Tests: gate decision as a pure function, receipt timing, reasons never reach a cloud prompt.

**Scores.**

| Criterion | Score | Reason |
|---|---|---|
| Technological Implementation | 3.5 | Reuses real code and tests, but the model is optional decoration. A judge can conclude code alone does it. |
| Design | 4 | A half sheet over home, one question, Open anyway always. Familiar. Fewer new screens than the others. |
| Potential Impact | 4 | Best-evidenced mechanism of the three (57% fewer opens in a published trial). One real before and after is possible. |
| Quality of the Idea | 3 | The pattern exists in other tools. Doing it inside the launcher with plain words is a better home for it, not a new idea. |

---

### Concept B: The Now page ("Say it, get a page")

**One line:** the person types or says what they want to do now, and one extra page next to the home grid becomes a small surface built for it: the two or three apps, a timer, the next step, and nothing else.

**The user's moment.** They sit down to do something specific ("revise chapter 3 for an hour, then call mum") and the grid is full of everything else.

**What they see and do.**
1. On home, the ask line that already exists (swipe down) gets one more answer type. They type "revise chapter 3 for an hour, then call mum at 6".
2. Pomo replies with a Confirm card (existing style): "Make a Now page for this?" listing what it will put there. Make it, or Not now.
3. A page appears one swipe to the right of home. It shows a title line (their words), a 60 minute timer with Start, the notes app and the phone app as large tiles, the next step ("Call mum at 6"), and a quiet "Back to normal" button. The normal home is one swipe away and unchanged. Nothing was moved or hidden.
4. When the timer ends or they tap Done, Pomo says what got done in one line and the page closes into a small "Earlier" entry they can reopen or delete.
5. The Deck page "Now pages" lists the last ones and how long each ran.

**What the model does that plain code cannot.** It turns a free sentence into a structured surface. It picks which of the person's installed apps fit the task, splits the sentence into steps and times, and returns a small A2UI surface that Kotlin validates and draws. Plain code can parse "timer 25 min", but "revise chapter 3 for an hour then call mum at 6" needs language understanding and a choice of apps from a list. This is the strongest "AI does what code cannot" demo of the three, and it matches what Widget Studio already proves works (`docs/work/widgets-w2b-done.md`).

**What reuses v1.5 code.** Widget Studio generation and A2UI renderer (`widget/*`, `ui/Widgets*.kt`), `domain/Tasks.kt` and `data/TaskRunner.kt` (timer, reminders), `chat/Tools.kt` (a new tool `make_now_page`, with the validate-then-Confirm pattern), `HybridAi` cloud function lane for the plan (goal text only, with the existing consent), on-device JSON lane when a model exists, `HomeScreen` pager for the extra page, `data/LayoutStore` for storing it, haunted apps and limits untouched.

**Measurable result for a 3 minute video.** "Taps and seconds to start the task": from a typed sentence to the first useful tap, against the usual route (find the app, open it, set a timer). Also "minutes in the chosen apps versus other apps during the page".
How to get a real number from the owner's phone: time three real starts with and without the page (screen recording timestamps, n is small), and from `usage.db` compute the share of foreground time in the page's apps during its timer window. The second number is real data. The first is a stopwatch and must be labelled so.

**Risks against the rules.**
- Closest to the "Actions, not apps" home the owner rejected on 2026-11-25 as too complicated. This version keeps the grid and adds one optional page, but a judge or the owner may read it as the same thing. It needs the owner's explicit yes.
- Sending the sentence to the cloud: it is goal text the person typed, which the product rules allow only after the on-device try and a "Send just this question?" consent. On phones without a model that means a prompt every time. That friction hurts the demo.
- A generated surface can look generic ("AI slop"). Cards must come from Kotlin builders with the model only choosing and filling, per `docs/work/plan-review-4.md` item 10.
- Never move apps: satisfied, the page holds shortcuts to apps, not the apps themselves.

**Build estimate: about 24 hours, 6 slices.**
1. Pager with an optional Now page and empty state (3 h).
2. `make_now_page` tool and validator (4 h).
3. Cloud and on-device plan lanes with consent, fallbacks (5 h).
4. The page UI from builders: timer, tiles, next step (5 h).
5. Earlier list, Done line, Deck page (3 h).
6. Tests, emulator pass, MIUI pass (4 h).

**Scores.**

| Criterion | Score | Reason |
|---|---|---|
| Technological Implementation | 4.5 | Model output is validated structured UI using both hybrid lanes. The strongest use of AI Logic. The on-device lane is still unproven on a phone, which caps it. |
| Design | 3.5 | Visually the most interesting, but the most new surface, the most generic-looking risk, and the owner's earlier rejection. |
| Potential Impact | 3 | Time to start a task is a weak, self-timed number. The evidence base for "plan surface lowers screen time" is thin, and I found none. |
| Quality of the Idea | 4 | Sentence to surface is a genuinely new home interaction. Widget Studio already makes it believable. |

---

### Concept C: Promises ("If I... then...")

**One line:** the person tells Pomo about a trouble spot in their own words, Pomo turns it into a short if-then promise ("If I open video after 10 pm, then I read two pages first"), and the home screen keeps the promise at the moment of the tap, using the person's own sentence.

**The user's moment.** Late evening. They open a video app by reflex, for the fourth time today.

**What they see and do.**
1. Making a promise: they tell the ask line "I lose my evenings to video". Pomo asks one question ("Which app, and what would you rather do instead?"). They answer "Video, and read".
2. One Confirm card shows the promise in their words: "If I open Video after 10 pm, then ask me to read two pages first." with the plain rule under it ("Applies after 22:00. Opens that day: 3 or more.") and Set it, Edit, Not now. Undo stays for 24 hours as today.
3. On home, the app tile gets a small mark, and a quiet line under the dock shows tonight's promise: "Tonight: Video waits for two pages." It is a line, not a block.
4. The moment: they tap the app after 10 pm. The pause screen shows their own sentence as the headline ("Two pages first?"), the number of opens today, and two buttons: "Done, open it" and the always-present "Open anyway". Either opens the app. Nothing waits.
5. Next morning, Pomo's line says how it went in one fact ("Last night: 2 opens after 10 pm, down from 7 usually") and offers to keep, loosen or retire the promise. The Deck page "Promises" shows each promise with its kept rate.

**What the model does that plain code cannot.**
- Compiles a story into a validated rule. "I lose my evenings to video" becomes `{app, window 22:00 to 05:00, trigger: any open, then: "read two pages"}`. This needs language understanding, and the output is checked by Kotlin against a small schema before any Confirm card is shown. This is the same cloud function call and on-device JSON pattern as `set_limit` in `chat/Tools.kt`.
- Writes the pause headline from the person's own words and the day's facts. The person authored the content, the model only fits it to the moment. Without a model the stored sentence is shown as written (their words, not a canned line).
- Chooses a good "then" from the person's goal and notes (`domain/Recall.kt`, on-device only), so the instead action is theirs.
- Honest limit: once compiled, enforcement is plain code. The AI wins at authoring and at the pause wording.

**What reuses v1.5 code.** `domain/LimitGate.kt` and `data/LimitCheck.kt` (the gate, extended from a daily minutes cap to a small set of conditions: time window, opens so far today, session length), `ui/Pause.kt` (the pause screen, with the promise text), `chat/Tools.kt` (the tool pattern with validate and Confirm and Undo), `chat/Cards.kt`, `domain/LiveLines.kt` and `ai/LiveAi.kt` (kind PROMISE), `domain/UsageDigest.kt` and `UsagePages` (opens in a window), `ui/UsageScreen.kt` app page (a Promises section), `data/CheckIns.kt` (the morning line), `domain/Recall.kt`, and the haunt flow for people who want a stronger version later.

**Measurable result for a 3 minute video.** "Opens after 10 pm" for one app: the 14 day baseline against the nights with the promise on, plus the share of pause screens that ended in "Done, open it" versus walking away.
How to get a real number from the owner's phone: from the existing events, compute opens of the chosen app between 22:00 and 05:00 per night for the last 14 nights (the digest already counts late-night minutes and bursts). Turn the promise on and show the same count for the next nights in a small card. Label it one person and a few nights. It is a measured before and after, not a trial.

**Risks against the rules.**
- It slows an app, so it is per-app and opt-in, created only by the person's own Confirm. Open anyway is always the same size or larger and needs no wait.
- Gate bypass through notifications and Recents is invisible (section 1). The settings text must say it.
- Usage Access is needed for "opens so far today" (opt-in already). Time window alone works without it.
- The promise text is personal. It stays on the phone. Only the goal text of a typed ask can go to the cloud, after the on-device try and the consent, exactly as today. The usage digest never goes to the cloud lane.
- Zimmermann and Sobolev found goal setting weaker than friction. The design keeps both: the promise is the goal, the pause at the tap is the friction. If the result shows it, the demo should say the pause did the work.
- If-then evidence is general goal pursuit, not phones. Do not claim more than that.
- A wrong compile (wrong app or hours) is caught by the Confirm card showing the plain rule, and by Undo.

**Build estimate: about 15 hours, 5 slices.**
1. Rule schema and the gate with window and opens conditions, generalising the limit gate (4 h).
2. `make_promise` tool with the compile lanes, validator and Confirm card (4 h).
3. Pause screen with the promise text and the two buttons, live line kind PROMISE (2 h).
4. Home line, tile mark, morning line, Promises section on the app page (3 h).
5. Tests and emulator pass (2 h).
Tests: schema validation rejects unknown apps and odd windows, gate decision for window and count, the fallback shows the stored sentence, promise text never reaches a cloud prompt.

**Scores.**

| Criterion | Score | Reason |
|---|---|---|
| Technological Implementation | 4 | The model does a real compile step with validated tool calls in both lanes and a real fallback. Capped at 4 because no phone with a Nano model has answered yet. |
| Design | 4 | One conversation, one card, one changed screen the person already knows (the pause). Quiet. Needs a device pass to stay at 4. |
| Potential Impact | 4 | Evidence for both parts (plan and friction), and a real nightly count from the owner's own data. Capped at 4 because it is one person for a few nights. |
| Quality of the Idea | 4 | A launcher that keeps the person's own promises, written by them, is a clear idea with evidence behind its form. It shares the pause mechanism with existing tools, so not a 5. |

---

## 3. Recommendation

**Build Concept C, Promises, and fold Concept A's receipt into it as a later slice if time allows.**

Why C:
1. It is the only concept where the model does a job code cannot and the job is visible: the person speaks in their own words, and a checked rule appears. That answers round 3's central gap ("no moment where the model does something code could not").
2. It builds almost entirely on shipped, tested parts: the limit gate, the pause screen, the tool pattern, live lines and the digest. About 15 hours, and the first slice (gate with a time window) already gives a working promise with no model at all.
3. It uses the strongest evidence of both kinds: a plan format with a d = .65 meta-analytic effect and a friction moment with a 57% drop in a published trial. It also respects the finding that friction beats goals alone.
4. It fits every product rule. The grid is untouched, nothing is hidden, the person writes and confirms the rule, Open anyway is always there, and the cloud sees only what it sees now.
5. It gives Impact something real to show: a before and after from the owner's 12,000-event history.

Why not A: best evidence, but the AI is optional and the pattern exists elsewhere (Idea 3). C contains A's friction anyway.
Why not B: best AI story, but it is the closest to the home the owner already rejected, costs about 24 hours, and its impact number is a stopwatch. B is the right idea for a later version if the owner wants a bolder home.

### What must be true for each criterion to reach 5

| Criterion | What a 5 needs | Reachable? |
|---|---|---|
| Technological Implementation | A real on-device model answer on an Android phone, with the real green chip, for the promise compile or the pause line. The compile step shown working in both lanes. A Remote Config flip shown changing routing on camera. A release build installed and run. | Only if the owner has a phone with Nano, or the demo is honest about the Chrome-only on-device answer. Round 3 names this the largest single gap. Without a Nano phone I put the ceiling at 4 to 4.5. |
| Design | A device pass on the Redmi and an independent QA round on the final build (round 3 notes there was none after the last fixes). Reduced motion and font scale checked. A 3 minute video that shows the pause screen with the person's own sentence, not a feature tour. | Reachable with 3 to 4 hours of QA, if the build lands early enough. |
| Potential Impact | One named person, one measured result, shown on screen: nights with the promise against the 14 night baseline, from their own data, with the model's part visible (the compile and the line). A larger or controlled result would be needed for a 5. | A 5 is not reachable by the deadline. One person and a few nights cannot show impact for others. Honest ceiling: 4. |
| Quality of the Idea | The compile step and the person's own sentence carry the story, and the video shows something code alone could not do. | A 5 is a judgement call and the pause-before-open mechanism already exists in other tools, so I would not promise it. Honest ceiling: 4, maybe 4.5 if the video lands the "in their own words" moment. |

Honest overall: the realistic target is about 4 on each criterion, with Technology at 4.5 only if a Nano phone can be shown. Round 3 puts today's average at 3.75 with a video. Concept C moves Impact from 3.5 to 4 and Idea from 3.5 to 4 if it works and is shown.

### Order of work if the owner says go

1. Slice 1 only, tonight: the rule schema and the gate with a time window on one app, no model, using `LimitGate`. It is useful alone and testable.
2. Take the baseline number from the phone before turning it on (read-only, from existing events).
3. Slice 2: the compile tool and the Confirm card.
4. Slice 3: the pause screen with the person's sentence, then the video.
5. The rest only after the video is uploaded. Round 3 ranks the missing video as the only hard Stage 1 fail.

### Open decisions for the owner

1. Which of the three to build. I recommend C.
2. Whether a pause with a person's own sentence counts as "slowing an app down" under the opt-in rule. I read yes, which is why it is per app and Confirm-gated.
3. Whether the deadline in `docs/judge/round-3.md` is still Dec 1 03:30 IST. If so, only slice 1 and part of slice 2 fit.

---

## 4. Ideas considered and dropped

| Idea | Why dropped |
|---|---|
| Notification digest in batches of three a day | The evidence is good (Fitz et al.), but it needs a notification listener, a heavy permission and a trust cost, and message content must never go to a cloud model. Counts-only would not show a result. Revisit in a later version. |
| Block or time-limit apps with an AccessibilityService | Can see inside apps and catch launches from anywhere, but reads every screen, needs a Play declaration and is against the product rules. The narrower API does enough. |
| Auto grayscale on schedule | Evidence is modest and mixed (28 to 38 minutes a day, annoying to some). Changing the system colour setting needs a permission that normally only comes over a debug tool, so it cannot be a normal user flow. The one-colour glyphs already take most of the benefit. |
| Home that reorders or hides apps by the hour | Breaks "never move apps on its own" and "never hide without a way back". The owner has rejected this shape before. |
| A full "Actions, not apps" home | Rejected by the owner on 2026-11-25 as too complicated. Concept B is its mildest form, and I still rated its design risk highest. |
| Usage summary sent to a cloud model for smarter lines | Breaks "usage data never leaves the phone". Option (c) in `docs/design/v15-live-ai.md` is still the owner's call, and none of these concepts need it. |
| Streaks, scores, levels, badges for kept promises | Owner has rejected retention mechanics. A kept rate shown as a plain fact is enough. |
| Friends or shared accountability | Needs accounts and sends behaviour to a server. Not in scope and against the privacy rule. |
| Mood check and sleep scores | Pomo is not a doctor, and the evidence ties sleep to young people in observational studies only. Wellbeing claims are not supported by the friction trials (Zimmermann and Sobolev found no immediate wellbeing effect). |
| Voice-first home | Would show the live voice work, but typing over another app and phone-in-public use make it a weak daily path, and voice goes to the cloud while on. |
| Meaning search across notes | Needs on-device embeddings that neither test phone can run. Keyword search first, already listed in v14 research. |

---

## What I did not check

- No app code was read line by line. File names come from earlier done notes and from grep hits for `LimitGate`, `PauseScreen` and `Tools`. The grep for a "Next up" or "For right now" row found nothing in the current tree, so I did not rely on those from older notes.
- I did not run or build anything, and I did not read `usage.db`, so no baseline number exists yet.
- I could not open the CHI 2024 PDF, the Hunt 2018 paper, or the live Devpost rules. Statistics marked "abstract" or "summary" are not from full papers.
- I did not verify how any named third-party product enforces its pause on Android.
- The 94 studies and 8,000 people figure for if-then plans is from a secondary page.
- All hour estimates and scores are my judgement. Effort was estimated from file names, not from reading each file.
- This is product research, not legal or medical advice. Pomo stays "not a doctor".
