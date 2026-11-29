# v1.4 product research: a side Pomo with real features

Research only. No app code was changed. Written 2026-11-30 for work item it_32561357.

## How to read this

- Sources marked "read" are pages I opened or search results whose abstract I read this session. I cite only what those said. Where a claim is my own design judgement, I say so.
- Project facts come from `README.md`, `DESIGN.md`, `docs/work/qa-r9.md`, `docs/work/plan-review-4.md` and the two steering files in `.kiro/steering`. File names are under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`, shortened to `src/`.
- I did not test anything on a device. Effort guesses are mine.
- No legal or medical advice is given. Pomo stays "not a doctor".

## Short answer

Today a tap on floating Pomo jumps to the full chat (`overlay/ChatRoute.kt`, `overlay/PomoOverlayService.kt`). The chat is good for asking. It is a poor first stop for a person who is in the middle of something. The research below points to one change: make the tap open a small side panel that answers "what do I need right now?" with two or three cards and one line to type, and keep the full chat one tap away. Everything else in v1.4 is a card that panel can show.

The strongest evidence is about interruptions and about how little attention people give any one screen. So the panel must be quick to read, quiet, and never add to the noise. A premium feel here comes from restraint: few cards, the right ones, and a clear way to dismiss them.

---

## 1. Real user problems, with evidence

### 1.1 Doom scrolling and habit use

- Doomscrolling is defined in the literature as persistent or repeated engagement with mostly negative or distressing online information, often with trouble stopping. A 2022 scale-development study (N = 401 in the first sample, N = 502 in the second) linked it to online vigilance, problematic social media use, fear of missing out, passive and habitual use, anxiety and poor self-control. It was less common than expected but varied a lot between people. Read: [Doomscrolling scale paper summary](https://scispace.com/papers/the-dark-at-the-end-of-the-tunnel-doomscrolling-on-social-3a1wvhu3) and [systematic review and meta-analysis listing](https://pmc.ncbi.nlm.nih.gov/articles/PMC13630949/) (I read the definition only, not the full review).
- An experiment at the University of Pennsylvania limited social media to about 30 minutes a day. After three weeks the limited group showed significant drops in loneliness and depression compared with the control group, and both groups showed drops in anxiety and fear of missing out, which the authors link to self-monitoring. Read: [Hunt et al. 2018](https://guilfordjournals.com/doi/pdf/10.1521/jscp.2018.37.10.751), [Penn Today summary](https://penntoday.upenn.edu/news/social-media-use-increases-depression-and-loneliness). It was a student sample, so it does not prove the same for everyone.
- A randomised study of 2,844 Facebook users (four weeks off for a verified subset) found people who deactivated spent more time with friends and family, were less informed about the news, less polarised, and a little happier. Read: [Allcott et al., Welfare Effects of Social Media](https://siepr.stanford.edu/publications/working-paper/welfare-effects-social-media), [LSE Business Review summary](https://www.povertyactionlab.org/sites/default/files/2020.01.14_Allcott_LSE%20Business%20Review.pdf). The same paper says deactivation lowered how much people valued the service afterwards, but it still produced real value for them. So people want less of it, not none of it. That fits our rule: never block.

What it means for us: noticing time and a gentle count helps, and the 2018 result says self-monitoring alone moved anxiety and fear of missing out. A Pomo card that shows "today so far" without judging is on solid ground. A hard lock is not needed and is against our rules.

### 1.2 Notification overload and constant interruption

- Receiving a notification alone, with no interaction, significantly worsened performance on an attention-demanding task. The effect was comparable to actively using the phone, per a Florida State study. Read: [Stothart, Mitchum and Yehnert 2015](https://pubmed.ncbi.nlm.nih.gov/26121498/), [FSU summary](https://artsandsciences.fsu.edu/article/study-cell-phone-alerts-may-be-driving-you-distraction).
- When 30 volunteers turned off notification alerts for 24 hours, they felt less distracted and more productive. They also felt less able to be as responsive as people expect, which made some anxious, and less connected to their social group. Read: [Pielot and Rello 2017](https://arxiv.org/html/1612.02314). This is the key tension: silence helps focus and hurts reassurance. A good design lets people choose what may reach them, not turn everything off.
- On Android, every notification belongs to a channel, and the user has final control over each channel from system settings. After a channel is created the app cannot change its importance. Read: [Android notification channels](https://developer.android.com/develop/ui/views/notifications/channels). Implication: Pomo must own one small, quiet channel for itself, and must not try to manage other apps' channels. Reading other apps' notifications would need a notification listener, which is a heavy permission (see idea 11).

### 1.3 Attention and the phone being near

- Gloria Mark reports average attention on one screen fell from about two and a half minutes in 2004 to about 47 seconds in recent years, and that it can take a long time to return to a task after an interruption. Read: [UC Irvine summary](https://ics.uci.edu/?p=15960), [UC news](https://www.universityofcalifornia.edu/news/how-sharpen-your-attention-and-meet-your-goals-2024). One commentary notes the 47 second figure came from a study of 90 office workers on computers and that many switches were self-started (read: [Tools for Humans](https://www.toolsforhumans.ai/blog/the-47-second-attention-crisis-what-the-research-actually-says-and-doesnt)). I will not quote the number as a fact about phones. I use it only to say panels must be readable in seconds.
- Ward et al. 2017 found that the mere presence of one's own smartphone reduced available cognitive capacity, most for people most dependent on their phone. Read: [Ward et al., Journal of the Association for Consumer Research](https://www.journals.uchicago.edu/doi/10.1086/691462) (abstract). A later meta-analysis exists that questions whether the effect holds ([MDPI meta-analysis](https://www.mdpi.com/2076-328x/13/9/751), I read only the intro line). Treat this as suggestive, not settled. I would not build a feature on it.

### 1.4 Late-night use and sleep

- A systematic review and meta-analysis of portable screen devices in the sleep environment (children and teens, 6 to 19) found that having or using a device at bedtime was associated with inadequate sleep quantity, poorer sleep quality and more daytime sleepiness. The accompanying commentary reports about double the risk of not enough sleep for young people who used media before bed. Read: [Carter et al. 2016](https://pubmed.ncbi.nlm.nih.gov/27802500/), [JAMA Pediatrics editorial](https://jamanetwork.com/journals/jamapediatrics/article-abstract/2571463). It is an association in young people, so wording to adults must stay modest ("many people sleep better...").
- Our own rules already look for late use (`domain/TimeWaste.kt` builds a "it's late" line). QA r9 found a bug where that line printed a raw package name (finding m1). Fix that before extending late-night features.

### 1.5 Decision fatigue and too many options

- The choice overload idea says more options can reduce motivation to choose or satisfaction with the choice. A meta-analytic review exists, and a later paper argues earlier tests were underpowered so overload may occur more often than the literature suggests. Read: [Meta-analytic review of choice overload](https://verstaresearch.com/wp-content/uploads/2018/05/A-MetaAnalytic-Review-of-Choice-Overload.pdf) (abstract only), [A Better Test of Choice Overload](https://arxiv.org/html/2212.03931v2). The evidence is mixed. Practical reading: a home screen with many apps and a panel with many cards both risk this. Cap cards at three.

### 1.6 Finding things and getting real tasks done

- I did not find a strong academic source for "people lose time finding things on a phone", so I do not claim one. The product evidence is our own: swipe-down search and `LocalParser` already turn "timer 25 min" or "remind me to call mum at 6" into actions, offline (`README.md`, `src/actions/Actions.kt`). QA r9 passed open app, move app, set limit and usage summary through chat. The gap is that none of this is visible without opening the full chat. That is the case for the side panel.

---

## 2. What premium assistants and launchers do well (patterns)

Honest note: I did not read product pages for these. The patterns are my synthesis from general knowledge of mainstream assistant and launcher design plus the Android docs below. Treat them as design principles to test, not facts about any product.

1. **Small first, deep on demand.** A short surface answers the likely need, with a visible path to the full experience. Android bubbles work this way: a collapsed icon floats, and an expanded view shows content. The Android codelab warns that bubbles take screen space and cover content, so use them only when important enough, and users can opt out. Read: [Use bubbles](https://developer.android.com/develop/ui/views/notifications/bubbles?ref=akexorcist.dev), [Conversations and Bubbles codelab](https://developer.android.com/codelabs/android-people). Lesson: floating Pomo must stay opt-in (it is) and the panel must be small.
2. **Cards that are about this moment.** The best proactive surfaces show one to three items tied to time, place or the task in hand, not a feed.
3. **One-tap actions with the result already filled in.** "Set 20 min" beats "Open timers". The user confirms, they do not build.
4. **Gentle nudges with an easy no.** Each nudge has a clear Not now, and the same nudge does not repeat the same day.
5. **Memory that is visible and editable.** People trust a helper more when they can see and delete what it knows. We already have this (Deck Memory).
6. **Consistency of voice.** One warm voice, short lines. Already in the product rules.
7. **Confirmation before anything that changes things, and Undo after.** Already built (Confirm cards, 24 hour Undo).

Luxury service translated to a phone: it remembers, it anticipates, it never lectures, it never makes you repeat yourself, and it fixes things quietly. In practice that means: show the answer, not the menu; carry context from one tap to the next; and spend the user's attention like it costs money.

---

## 3. Where on-device and hybrid AI fits best for us

Facts I read:

- Gemini Nano runs through Android's AICore. It keeps prompts on the device, works offline, and suits privacy-sensitive, low-cost uses. It has token limits, hardware limits and capability limits. For wider coverage, the Firebase AI Logic hybrid API can fall back to a cloud model when Nano is not available. Read: [Gemini Nano on Android](https://developer.android.com/ai/gemini-nano).
- Our own review (`docs/work/plan-review-4.md`, section A) records the hybrid guide's limits: tools do not fall back to the cloud, multi-turn chat is flattened, on-device input is capped at 4,000 tokens, outputs over 256 tokens should be avoided, and it works in the foreground only. Our tech rule is tighter: prompts under about 2,500 tokens, short output, single turn.
- ML Kit GenAI lists summarization, rewriting, proofreading and embedding-based semantic search as on-device tasks (same Gemini Nano page). I did not verify that the Redmi or the emulator support any of these. Per memory, the test phones have no Nano, so every on-device idea below must also work with rules only.

Where AI earns its place, ranked by how well it fits our limits:

| Use | Lane | Why it fits |
|---|---|---|
| Phrasing one calm line from numbers we already computed | On-device, rules fallback | Tiny prompt, short output, no usage text leaves the phone |
| Choosing which of 3 cards to show first | Rules | No AI needed. Do not spend a model call on ordering |
| Turning a messy sentence into one action ("remind me about the thing with Sam on Friday morning") | `LocalParser` first, then on-device JSON | Matches the existing lanes in `plan-review-4.md` |
| Breaking a goal into three small first steps | Cloud only, goal text only, with consent | Already exists as Working on; keep it consent-gated |
| Finding a saved memory or note by meaning | On-device embeddings if available, else keyword | Needs a check that the API exists on target phones |
| Reading any usage data to a cloud model | Never | Rule |

Hard rules that stay: usage data, notes and facts never leave the phone; usage reading and slowing apps are opt-in; never block, never hide without a way back, never move apps on its own; the chip shows the real `inferenceSource`.

A useful discipline: **the panel itself should work with the model switched off.** Cards come from rules. The model only improves wording and handles free text. That also keeps the panel instant.

---

## 4. Ranked ideas for v1.4

Order is strongest first, with the side panel ideas at the top. "Builds on" lists real files in `src/`. Effort: S under a day, M one to three days, L more.

### The side panel (ideas 1 to 5)

**1. Pomo peek panel (replaces tap-to-chat)**
- Problem: tapping Pomo jumps to a full screen when the person only wanted a quick thing. Interruptions already cost attention (section 1.2).
- What the user sees: a tap on floating Pomo opens a small card panel from the side, over the current app, not a new screen. At the top, one warm line. Under it, at most three cards. At the bottom, a one-line ask field and a plain "Open full chat" link. Tap outside or the back gesture closes it.
- Why premium: it answers before you ask, it is small, and it never takes over the screen. The chat is still one tap away.
- AI or rules: rules choose the cards (ideas 2 to 5). The ask line uses `LocalParser`, then the on-device model, then the existing "Send just this question?" consent.
- Privacy: the panel reads nothing new. App-aware cards need idea 2's opt-in.
- Effort: M.
- Builds on: `overlay/PomoOverlayService.kt` (plain views, because a service has no Compose lifecycle), `overlay/ChatRoute.kt`, `overlay/OverlayControl.kt`, `chat/Cards.kt` (reuse the small card renderer for the card list), `ui/PomoBubble.kt`.
- Risk: the service uses plain Android views, while cards are Compose. Either build the panel in a small transparent activity that hosts Compose (simplest, reuses `Cards.kt`), or add a Compose host. Pick the activity route.

**2. "Right now" card for the app underneath (opt-in)**
- Problem: you open a feed, lose twenty minutes, and the limit tools live far away.
- What the user sees: if the person turned on a new switch, "Pomo knows which app is open", the panel shows one card for that app: "You have used 18 min of it today. Set a 25 min limit? Remind me in 10?" with one-tap Confirm. Without the switch, this card does not exist.
- Why premium: the help appears where the problem is, already filled in.
- AI or rules: rules. `LimitCheck`, `UsageMeter` and `LimitGate` already hold the numbers.
- Privacy: needs Usage Access, off by default, asked once. The foreground app name stays on the phone. `PomoOverlayService` says it reads no app names today, so this is a deliberate change that needs its own switch on the Privacy page and a plain line.
- Effort: M.
- Builds on: `data/UsageIngestor.kt`, `data/Ghosts.kt` (`hasAccess`), `data/LimitCheck.kt`, `domain/LimitGate.kt`, `home/UsageMeter.kt`, `chat/Tools.kt` (set limit already exists with a Confirm card).

**3. Today's focus card**
- Problem: getting a real task done needs one visible next step.
- What the user sees: the current goal from Working on, its next step, and a single "Start 25 min" button that runs the existing timer. After the timer, the card changes to "Done? Next step" with two buttons.
- Why premium: it holds the thread of your day so you do not have to.
- AI or rules: rules. Step wording can come from the cloud plan that already exists.
- Privacy: goal text only, as today.
- Effort: S to M.
- Builds on: `data/TaskRunner.kt`, `domain/Tasks.kt`, `data/Memory.kt`, `domain/Helpers.kt`.

**4. One-line catch (say it, it is handled)**
- Problem: worries and to-dos pile up in the head. "Catching" them is the core of your owner's request.
- What the user sees: the ask line accepts a messy line ("call the bank, and I need to renew the pass before Friday"). Pomo splits it into up to three items, shows them as one Confirm card ("Remind me about the bank at 5? Add pass to Friday list?"), and files them. One line back: "Caught. Two reminders set."
- Why premium: you say it once and it is handled; no forms.
- AI or rules: `LocalParser` handles the clean cases. For messy lines, the on-device model returns a small JSON list that Kotlin validates against the tool registry (the lane design in `plan-review-4.md`). Without Nano, only the clean cases work, and Pomo says so plainly.
- Privacy: text stays on the phone unless the person taps Send for the cloud.
- Effort: M.
- Builds on: `actions/Actions.kt` (`LocalParser`, `Action`), `chat/Tools.kt`, `data/Memory.kt`, `data/TaskRunner.kt` (reminders).

**5. Calm card of the day (what is fine, what needs a look)**
- Problem: people feel their phone is a pile of alerts; they want to know quickly "is anything wrong?"
- What the user sees: when nothing needs attention, the panel says so ("Nothing needs you. 1h 40m on the phone so far."). When something does, it shows the one thing: a limit about to be reached, a task step due, a late-night note.
- Why premium: reassurance is the luxury. Most assistants fill the space; this one is allowed to say "all clear".
- AI or rules: rules choose; the on-device model may reword the line, with rules wording as fallback.
- Privacy: numbers only, local.
- Effort: S.
- Builds on: `domain/CheckIn.kt`, `data/CheckIns.kt`, `domain/Agents.kt`, `agents/AgentRunner.kt`, `domain/Warm.kt`, `domain/Speech.kt` (the bubble line queue already has priority and time to live).

### Beyond the panel (ideas 6 to 13)

**6. Instead cards on the pause screen**
- Problem: a pause screen that only asks "do something else?" leaves the question open (1.1, 1.5).
- What the user sees: under the existing pause text, up to three one-tap alternatives from the person's own life: "Start your 25 min focus", "Message mum" (opens the Phone or Messages app), "Take a 2 min break". Open anyway stays the biggest button.
- Why premium: it gives a way out without scolding.
- AI or rules: rules, using goal and memory text.
- Privacy: local.
- Effort: S.
- Builds on: `ui/Pause.kt`, `domain/LimitGate.kt`, `data/Memory.kt`, `data/TaskRunner.kt`.

**7. Wind-down note at the user's chosen time**
- Problem: late-night use and sleep (1.4).
- What the user sees: if the person sets a bedtime, one quiet line a bit before it, offering to set tomorrow's alarm and open the system Do Not Disturb or grayscale settings page. No blocking. Never repeats the same night after Not now.
- Why premium: it does the small chore (alarm) for them.
- AI or rules: rules.
- Privacy: bedtime stays local. Uses the existing check-in worker, no new permission beyond notifications they already allowed.
- Effort: S to M.
- Builds on: `data/CheckIns.kt`, `domain/TimeWaste.kt` (fix m1 first), `data/TaskRunner.kt` (alarm), `home/UsageMeter.kt`.

**8. Just one thing (decision fatigue)**
- Problem: a long list makes it hard to start (1.5).
- What the user sees: a button "Pick one for me" on the focus card. Pomo shows one task and a 10 minute start. "Not this one" shows the next. Never more than one at a time.
- Why premium: someone else made the small choice.
- AI or rules: rules (oldest, or due soonest). Optional on-device wording.
- Privacy: local.
- Effort: S.
- Builds on: `domain/Tasks.kt`, `data/TaskRunner.kt`.

**9. Find it by meaning (notes, memories, goals)**
- Problem: finding things you told Pomo earlier.
- What the user sees: swipe-down search also returns your own notes and memories ("tea", "mum's number note") under the app results, with a plain source label.
- Why premium: your phone remembers what you said.
- AI or rules: keyword search first. Meaning search only if on-device embeddings are confirmed on target phones; otherwise skip it. I could not confirm device support.
- Privacy: local only.
- Effort: M (keyword), L (embeddings).
- Builds on: `domain/Finder.kt`, `domain/Recall.kt`, `domain/MemoryStore.kt`, `domain/Store.kt`.

**10. Weekly recap, one number and one win**
- Problem: people cannot see progress, and the 2018 study suggests self-monitoring itself helped (1.1).
- What the user sees: once a week, one card: "Screen time down 12 minutes a day. You finished 4 focus rounds." Plain, no streaks. A small "Why this?" shows the numbers.
- Why premium: it notices good news.
- AI or rules: rules compute; on-device model may reword; fallback is plain text.
- Privacy: local only.
- Effort: M.
- Builds on: `domain/Analytics.kt`, `ui/Insight.kt`, `domain/Sessionizer.kt`, `data/CheckIns.kt`.
- Note: do not add streaks or XP. The owner has rejected retention mechanics before.

**11. Notification digest (later, high care)**
- Problem: notification overload (1.2).
- What the user sees: an opt-in summary card "3 chats, 2 deliveries, 5 low priority" in the panel.
- Why premium: it turns noise into one glance.
- AI or rules: counting by category is rules. Reading message text for summaries should be on-device only.
- Privacy: needs a notification listener, which is a heavy permission and a trust cost. Strong opt-in, counts only at first, never message text, never in cloud prompts.
- Effort: L.
- Builds on: new listener; `data/SqliteUsageStore.kt` for counts.
- Recommendation: do not ship in v1.4. Prototype counts only if there is time.

**12. Mood tap in three words**
- Problem: wellbeing is hard to see in usage numbers.
- What the user sees: once a day, optional, Pomo asks "How is today?" with three plain words. The weekly recap may say "On days you picked Rough, you used the phone later at night."
- Why premium: it connects your feelings and habits without diagnosing.
- AI or rules: rules.
- Privacy: local only. Pomo is not a doctor, so no health claims, no scores.
- Effort: S to M.
- Builds on: `data/CheckIns.kt`, `domain/Persona.kt`, `domain/Voice.kt`.

**13. Hold to talk from the panel**
- Problem: typing over another app is slow.
- What the user sees: a mic button on the panel starts the existing Live voice session for that one ask.
- AI or rules: existing voice session.
- Privacy: voice goes to the cloud while on; the switch stays off at every start, and the panel shows the same plain line.
- Effort: S.
- Builds on: `voice/VoiceSession.kt`, `voice/PomoVoice.kt`, `domain/Voice.kt`.

### Small fixes to ship alongside (from QA r9)

- m1: raw package name in the usage nudge (`domain/TimeWaste.kt:32`).
- m2: brand name in the hint (`chat/ChatViewModel.kt:347`), against the product rule.
- M1-minor: small and close `+` and Remove controls on the limits list in the Deck. Bigger targets, or a confirm on Remove.
- m4: empty "New chat" threads linger.
- m5: Privacy copy should name the per-thread cloud toggle and say that Delete everything also clears chats and limits.

---

## 5. What not to build

- A feed of cards or a dashboard in the panel. More than three cards turns calm into noise.
- A second chat inside the panel. One ask line, then "Open full chat".
- Streaks, XP, levels, badges or daily challenges. They push the thing we are trying to reduce.
- Hard blocks, locked apps, or apps that vanish. Against our rules and unneeded, since the evidence supports gentle self-monitoring and limits.
- Pomo reading other apps' content, screen text or an AccessibilityService. Heavy trust cost, not needed for the ideas above.
- Proactive lines more than about three a day, or the same line twice. Add a daily cap in the line queue.
- Mood scores, sleep scores or any health claim. Pomo is not a doctor.
- Sending usage to the cloud to make cards smarter, even summarised.
- Letting the model design cards. Cards come from Kotlin builders (`plan-review-4.md`, item 10).
- A full on-device multi-turn agent. On-device is single turn and has no tools.
- Brand names or look-alike mascots in copy, and em dashes or arrows in text.

---

## Suggested order for v1.4

1. Fix m1, m2, m5 and the limits-row touch targets (small).
2. Idea 1 (panel shell in a Compose host activity) with ideas 3 and 5 as its first cards and the ask line.
3. Idea 4 (catch), then idea 2 behind its new opt-in switch.
4. Ideas 6 and 8, then 10 and 7.
5. Leave 9 (embeddings), 11 and 12 for v1.5 unless time is spare.

## Not verified

- Nothing was run on a device or emulator.
- Whether embeddings or the other ML Kit GenAI tasks work on the Redmi or the emulator (no Nano on either).
- Effort numbers are estimates from reading file names, not from reading each file.
- Claims in section 2 are design judgement, not from named sources. Section 1 quotes are from abstracts and summaries I read, not full papers.
