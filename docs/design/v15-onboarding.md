# v1.5 first-run onboarding: design spec

Spec only. No app code, build or commit came with this file. Paths below are under `F:\Abin\Buildhybridai\android\app\src\main\java\com\ajstudio\pomodecklauncher\` and written as `pkg/...`. Line numbers were read on 2026-11-30 and will drift; search the symbol.

Sources read: onboarding-architect SKILL.md (section 4 workflow), steering product.md and tech.md, `ui/Tokens.kt`, the first-run and permission code listed in section 2. `docs/design/v14-spec.md`, `docs/research/v14-design-refs.md` and `v14-product-research.md` were only skimmed (headings), not read in full. Their anti-slop list is not re-checked here beyond the owner's rules.

## 1. Triage (skill section 4, step 1)

**Archetype.** Habit and consumer, with a Productivity "setup-to-sandbox" tail. The skill's "Get out of the way" archetype was rejected: a launcher has no blank canvas to drop into, and the person must choose which apps live on home. The "30 to 60 screens" band was rejected too: this owner wants it short and calm. No sign-up exists (no account), so the deferred-auth and paywall parts of the skill do not apply.

**Aha moment.** The person sees their own home, with the apps they picked and Pomo using the name they gave, and Pomo answers one real line about something they said they want help with. Secondary aha: a haunted app runs away from their finger and comes back (the product's signature).

**Core loop mapping.**

| Stage | Screens |
|---|---|
| Hook | 1 |
| Setup and personalisation | 2, 3, 4, 5 |
| Aha | 6, 7 |
| Habit and commitment | 8 (primers), 9 (their home and checklist) |

**Target length.** 9 screens, under about 2 minutes with every playful moment tried, about 90 seconds if the person only presses Continue. Screen 8 is a list of up to four optional primers that each can be skipped in one tap, so the minimum path is 7 taps of Continue plus 1 Not now. Perceived effort is kept low by one idea per screen and an endowed start on the dots (first dot already filled).

**Cut list (each step must personalise, build trust, or lead to the aha).** No feature carousel. No sign-in. No paywall, trial, streak, XP, testimonial or rating prompt. No tour tooltips on home afterwards. No "welcome back" splash on later launches.

## 1b. Fun layer (owner update 2026-11-30)

The owner asked for a playful first run. Every item below is real app behaviour (it uses the same code the home uses), not decoration. Calm still wins: no confetti storms, no looping idle motion, nothing moves on a timer, and the target length is **under about 2 minutes** (down from "about 90 seconds" only by adding the moments below, which are all taps the person chooses to make; none is required).

| Moment | Screen | What happens | Real behaviour behind it |
|---|---|---|---|
| Pomo reacts to the name | 2 | After the person stops typing and taps Done or Continue, Pomo says one short line using the name, with a mood change | Live model line (see "Live lines"). Mood `HAPPY` (`pkg/domain/Speech.kt:7`) |
| Pomo's face follows the goals | 3 | Each tile tapped changes Pomo's expression for as long as it is selected; the last tile tapped wins | `Mood` values already exist: `CALM, TALK, HAPPY, SLEEPY, SPOOKY, CONCERNED` |
| Pomo answers live | 6 | The reply is written by the model from the person's answers | Same ask path as the home ask box |
| Chase a haunted app | 7 | The ringed app runs from the finger, bumps into neighbouring icons, which shove aside and settle, then it flies off the edge and returns | Same haunt visual layer as home, visual offsets only; the grid order is never changed |
| A small celebration | 9 | When the real work on screen 9 is finished, Pomo hops once and the icons of the chosen apps rise into place with a soft glow | Same Pomo hop used for haunted apps (`HomeViewModel.kt:868` area); no new particle system |

### Live lines (Pomo's words written by the model)

Applies to every Pomo line in onboarding that depends on an answer: the name reaction (2), the goal line (3, one line when Continue is tapped), the answer (6), the haunt line after the first catch (7), and the first home line (9).

- **Where it runs:** the on-device model first (`HybridAi.askOnDevice`, `pkg/ai/HybridAi.kt:123`, with the `Job.LINE` config, `pkg/ai/AiConfig.kt:12`). The reply chip shows the real inference source, never faked. Single turn only.
- **Prompt:** built by a new pure function `OnboardingPrompt.build(kind, name, goals)` in `pkg/domain`. It holds the Pomo voice rules (warm, brief, asks never orders, one or two sentences, never claims to be human or a doctor, plain words, no em dashes, no arrows), the name, the goal ids translated to plain phrases, and one instruction for that moment. Target well under 2,500 tokens (it will be about 200) and asks for at most 256 output tokens, in practice one or two sentences.
- **What goes in a prompt:** only the Pomo name and the goal ids the person picked on screen 3. No app names, no usage, no notes. The app list from screen 5 is never put in a prompt.
- **The cloud is never used for onboarding lines.** There is no "Send just this question?" card on screens 2, 3, 7 or 9, because none of these are questions the person typed. If no on-device model can run, the line is the plain fallback. Only screen 6's chip prompts can reach the consent card, exactly as in 5.6, and they carry no personal data.
- **Output check:** the reply is cleaned by the same clamp used for home lines (two sentences, then trim), rejected if empty, longer than 160 characters, or containing an em dash, an arrow, a brand name, or a second-person medical claim. A rejected reply counts as a model failure.
- **When the fallback is used:** (a) the model reports it cannot run (`Unsupported` or `Error` from `pkg/ai/OnDevice.kt:16-19`), checked before the screen is shown; (b) the call errors; (c) the call is slower than the existing line timeout. In case (a) the fallback is the first and only text. In (b) and (c) the bubble shows `...` while waiting and then the fallback. The person is never left waiting on a model to press Continue: the button is enabled the whole time.
- **No text swapping.** Once a line is on screen it is never replaced by a later arrival. A late model reply that comes after the fallback appeared is dropped.
- **Plain fallbacks** (pre-written, no name needed, from `OnboardingCopy`):
  - name: `Nice to meet you.`
  - goals: `Got it. I will keep that in mind.`
  - haunt: `Told you.`
  - home: `This is your home. Ask me anything, or just use it.`
  Name is inserted only when it is not the default `Pomo`: `Nice to meet you, Moss.` is built by the app, not by the model.
- **Where the line is stored:** only the home line (9) is kept, as the day's first bubble line, so it is shown once and then follows the normal home line rules. Name, goal and haunt lines are not stored.
- **Cost and battery:** at most 5 short on-device calls in the whole flow, each started by a person's tap, never in the background and never queued ahead.
- **Testability:** the decision "model line or fallback" is a pure function `OnboardingLine.pick(modelAvailable, reply, error, timedOut)` (section 8). The reply cleaner is also pure.

## 2. What first run does today (reuse or replace)

| Piece | Where now | What the build worker does |
|---|---|---|
| Favourites seed from page 1 and dock, once, with Undo | `pkg/HomeViewModel.kt:161` (`FAV_SEEDED_KEY = "layout.fav_seeded"`), seed block `:307-315`, readiness debounce `:795-801`, bubble line "All apps are one swipe down." `:348-349` | Reuse the seed code path. Onboarding writes the chosen favourites through the same function and sets `layout.fav_seeded = 1` so the auto seed never runs after onboarding. Keep Undo label key `UNDO_LABEL_KEY`. |
| Default-home prompt (L2) | `pkg/domain/LauncherBasics.kt:16` (`HomePrompt.ASKED_KEY = "home.asked"`), decision `HomeViewModel.kt:330` (`HomePrompt.shouldAsk`), request `HomeViewModel.kt:622-623` `requestHome()`, launcher `MainActivity.kt:47-49`, intent `pkg/data/HomeRole.kt:12-23` | Onboarding primer calls `requestHome()`. Set `home.asked = 1` when the primer is answered either way, so the old prompt does not repeat the same day. |
| Usage access | Intent `pkg/data/Ghosts.kt:26` (`accessIntent`), `Ghosts.hasAccess`, VM `HomeViewModel.kt:1087` `openUsageAccess()`, also `ui/LimitsViewModel.kt:78`, `overlay/PeekActivity.kt:139` | Reuse `openUsageAccess()`. No new permission code. |
| Floating Pomo overlay opt-in | `pkg/overlay/OverlayControl.kt:23-44` (`turnOn`, overlay permission intent, `OverlayState.KEY_ON`), VM `HomeViewModel.kt:1147` `setOverlay(on)`, rule `overlay/OverlayMath.kt:72-78` | Reuse `setOverlay(true)`. Returning from the system screen is already handled by `onHomeShown` (`HomeViewModel.kt:1151`). |
| Notifications ask | `MainActivity.kt:33-35, 56` (`notifPermission`), VM `HomeViewModel.kt:1218-1223` (`notificationsAnswered`), keys `pkg/data/TaskRunner.kt:140-141` (`notif.optin`, `notif.declined`), rule `pkg/domain/Tasks.kt:202` | Reuse. Setting `notif.declined = 1` on Not now already stops the old ask. |
| Mic | `MainActivity.kt:37-39, 54-55` (`micPermission`, `hasMic`), VM `HomeViewModel.kt:1094-1111` | Reuse. Primer is shown only if the person picks a voice-friendly goal (see 5.8). |
| Cloud consent | Per question: `pkg/chat/Cards.kt:135` and `ChatViewModel.kt:206-208`, `HomeViewModel.kt:511-517`; plain-words text `pkg/domain/Deck.kt:67-72`; chat switch is per chat and starts off | Onboarding does **not** turn cloud on. Screen 7 explains it in one line and the answer stays on device or asks "Send just this question?". |
| Look options | `ui/Deck.kt:331-372` (`LookPage`: icons One colour or Original, columns 4 or 5, side Left or Right, ghosts Fade or Leave, Halloween ghost style), set through `vm.setLook(...)` and `LookPrefs` (`pkg/domain`) | Reuse `setLook` and the same enums. |
| Haunt a pair | `HomeViewModel.kt:905` `setHaunted(app, on)`, tap handling `:868` | Reuse for the demo screen. |
| Delete everything | UI `ui/Deck.kt:530-536`, VM `HomeViewModel.kt:1156-1167`, logic `pkg/domain/Deck.kt:87-97` (`DeleteAll.run`) | Add `ob.` to the cleared prefixes (section 6). |
| Motion | `ui/Tokens.kt:44-48` (`Motion`: PANEL_IN 300, PANEL_OUT 200, SCRIM 200, CARD_IN 250, CARD_STAGGER 50, CARD_OUT 150, PRESS 100, BUBBLE_IN 250, PAUSE_IN 150), `Ease` `:34-41`, `Space` `:8-11`, `Radius` `:13-17`, `MinTouch = 48.dp` `:27`; animations-off gate `ui/PeekPanel.kt:80` | Use only these. No new numbers. |
| Existing-user guard | none | New (section 4). |

There is no stored Pomo name today. A new meta key adds it (section 6) and `Pomo` line builders (`pkg/ai/Pomo.kt`) take it as an optional argument.

## 3. Flow map

```
1 Hello  -> 2 Name -> 3 Help with -> 4 Look -> 5 Home apps -> 6 Pomo answers -> 7 Haunt demo -> 8 Ask first -> 9 Your home
```

| # | Screen | Why it exists | Stage |
|---|---|---|---|
| 1 | Hello | States what the app is in one picture: Pomo on a real-looking home. Sets the expectation of a short setup. | Hook |
| 2 | Name | Ownership. One text field. The name appears on screens 6 and 9 and in Pomo's home line. | Setup |
| 3 | Help with | Multi-select intent. Drives which line Pomo says on 6, which checklist items are shown on 9, and which primers show on 8. | Setup |
| 4 | Look | Ownership. Two or three of the existing Deck options, applied live in a preview. | Setup |
| 5 | Home apps | The one choice that changes the real home: which apps are favourites. Never moves apps without the person choosing. | Setup |
| 6 | Pomo answers | Aha 1. A real reply to a line chosen from screen 3. | Aha |
| 7 | Haunt demo | Aha 2. Tap a real icon, it runs away and returns. Shows what "haunted" means without words. | Aha |
| 8 | Ask first | Primers for home role, Usage access, floating Pomo, notifications, in order, each skippable. | Habit |
| 9 | Your home | Labor illusion that really does the seeding, then the real home with a 4 to 6 item checklist. | Habit |

Rejected: a "meet the launcher" slide set, a screen-time graph screen (needs Usage access we have not asked for yet), a cloud-AI explainer screen (one line on screen 6 instead), a rating or review screen.

## 4. Rules that apply to every screen

- **No timers move a screen.** There is no auto-advance, no auto-skip, no idle timeout. The only automatic thing is the seeding progress on screen 9, which ends on its own work finishing and still waits for a tap on "Open my home".
- **Navigation is the dots.** A row of 9 dots sits at the top (`Space.S4` from the status bar). Each dot is 48dp touch (`Tokens.MinTouch`) around a small visual dot. Tap a dot to jump to any screen already reached; dots ahead of the furthest reached screen are not tappable (state only, no "disabled" flash). The current dot is a filled pill, reached dots are filled, others are outlined. No separate Skip or Back text links. System back goes to the previous screen; on screen 1 it leaves the app to the system home (never traps).
- **Endowed progress.** Dot 1 is filled on arrival.
- **One primary button per screen**, bottom, 16dp side padding, `Space.S5` bottom above the nav bar inset, green `#05EC8C` on dark text. The text label is "Continue" except where given. Ghost actions are plain text in muted `#8B95A5`, and only where this spec lists one. Never two filled buttons.
- **Palette:** bg `#040507`, cards `#0C1017`, tiles `#141922`, text `#E8EAED`, muted `#8B95A5`, green `#05EC8C` (actions), red `#D03535` only on Pomo, blue `#3C82E6` only for the cloud chip. Selected state is a 2dp green border plus a check mark plus a 10% green fill, never colour alone.
- **Type:** title `Type.TITLE` (22sp), body `Type.BODY` (14sp), button label `Type.LABEL`, small notes `Type.CAPTION` (12sp). Nothing under 12sp for text a person must read. Text input at least 16sp equivalent (use `Type.BODY` scaled to 16sp for the field only).
- **Copy:** plain words, no em dashes, no arrows, no brand names, no "not an example" style defence, nothing about the makers. Left aligned except screen 1 and 9 titles.
- **Motion** (all from `Tokens.Motion` and `Tokens.Ease`; 0 ms when animations are off or the OS "remove animations" is set, using the same check as `ui/PeekPanel.kt:80`):
  - Screen change: the new screen slides 24dp and fades in over `CARD_IN` (250) with `Ease.STANDARD_DECELERATE`; the old fades out over `CARD_OUT` (150). Reduced: cross-fade only, 150, no slide.
  - Option cards: stagger `CARD_STAGGER` (50) each, capped so the total stays under 200 ms (first four cards stagger, the rest appear together).
  - Press: scale 0.98 over `PRESS` (100).
  - Pomo bubble in: `BUBBLE_IN` (250).
  - No bouncing, no confetti, no looping idle motion on the onboarding screens other than Pomo's existing idle (which stops when animations are off). The playful moments in section 1b are the only extra motion, each started by a touch or by real work finishing.
- **Haptics:** light tick on option select only. None on Continue.
- **Back and rotate:** state lives in the ViewModel (and is saved with `SavedStateHandle` or the meta key `ob.step`), so rotation and process death keep the step and the answers.
- **Not shown to existing users.** See `shouldShow` in section 8. A person who upgrades from v1.4 sees nothing new on launch.

## 5. Screens

Common layout for screens 2 to 8: dots row, then a stage area (top 40 to 50%), then title (Type.TITLE, max 2 lines), then one line of body (max 2 lines, at most about 40 characters per line), then the controls, then the sticky bottom button. "Stores" lists meta keys written; all keys are defined in section 6 and are written when the person presses Continue on that screen (not on every tap), except where noted.

### 5.1 Hello

- **Layout:** the stage fills the upper 55%: a dark real-looking home grid (use the actual home composable in a read-only preview, 2 rows of icons in the one-colour style, a dock) with Pomo's bubble above it saying the line below. Title and body under it, centred.
- **Copy:**
  - Title: `A home screen that helps you get things done`
  - Body: `Your apps stay where you put them. Pomo is here if you want a hand.`
  - Button: `Set it up (about 2 minutes)`
  - Ghost text under the button: `Use it as it is` (muted). Jumps to screen 9 with defaults (no seeding changes, no primers), marks onboarding done. This is the single "skip all" and it is on this screen only.
- **Controls:** the two above. Dots are visible here too.
- **Motion:** Pomo bubble in (`BUBBLE_IN`); icons fade in with `CARD_STAGGER`, once.
- **Stores:** `ob.started = <epoch ms>` on first display.

### 5.2 Name

- **Layout:** stage shows Pomo (existing mascot, original face) with an empty bubble that fills as they type: `Hi, I'm <name>.` Text field below, auto focus, `KeyboardType.Text`, `ImeAction.Done`, max 16 characters, letters, spaces, hyphen and apostrophe only. Button stays above the keyboard.
- **Copy:**
  - Title: `What should I be called?`
  - Body: `Pick any name. You can change it later in the Deck.`
  - Field hint: `Pomo`
  - Under the field (caption): `Stays on this phone.`
  - Button: `Continue`
- **Behaviour:** empty field and Continue means the default `Pomo` (the button is always enabled; typing is optional). Trim, collapse inner spaces. A name made only of rejected characters falls back to `Pomo`. Suggestion chips under the field: `Pomo`, `Moss`, `Kit` (tap fills the field).
- **Stores:** `ob.pomo_name`.
- **Fun (name reaction):** when the person taps `Continue` (or `Done` on the keyboard) with a name, Pomo reacts before the screen changes: mood `HAPPY`, one live line from the model built from the name (for example it may play with how the name sounds), shown in the bubble. The screen does not advance by itself; the person taps `Continue` again (the first tap shows the reaction and the button label becomes `Next`). Tapping `Next` goes on. With the default name or an empty field, no reaction line is requested and `Continue` goes on at once. Fallback `Nice to meet you, <name>.` as in section 1b. Name is only the app's own text; if the name is odd or empty after cleaning it is `Pomo` with no reaction.
- **Failure:** none possible beyond empty; no error state.

### 5.3 Help with

- **Layout:** title, body, then a 2 column grid of tiles (`#141922`, `Radius.L`, 16dp padding), each a one-colour glyph, a label, an optional one-line sub-label. Multi-select. The button reads `Continue` and is enabled with zero selected (zero means "just a normal home").
- **Copy:**
  - Title: `What would you like a hand with?`
  - Body: `Pick any. I will use this to set up your home.`
  - Tiles (id, label, sub-label):
    - `scroll` Less scrolling, `Fewer reasons to open apps by habit`
    - `focus` Focus, `Quiet when you need to work`
    - `sleep` Sleeping better, `Calmer evenings`
    - `tasks` Getting tasks done, `Break a goal into small steps`
    - `find` Finding things fast, `Search apps in one swipe`
    - `time` Seeing my screen time, `Needs Usage access, your call`
  - Button: `Continue`
- **Behaviour:** `time` marks that screen 8 should show the Usage access primer first; without `time` or `scroll` or `focus` the Usage primer is not shown at all (nothing needs it). `tasks` and `find` do not change primers.
- **Fun (expression follows the goals):** the stage above the grid shows Pomo (mascot at the top of the screen, the grid scrolls under it). Selecting a tile sets Pomo's mood; deselecting returns to the mood of the last tile still selected, or `CALM` with none. Mapping: `scroll` `CONCERNED`, `focus` `TALK`, `sleep` `SLEEPY`, `tasks` `HAPPY`, `find` `TALK`, `time` `CONCERNED`. The change is a 150 ms cross-fade of the existing face (`PAUSE_IN`, 0 with animations off), no bounce. When the person taps `Continue`, one live goal line is requested (section 1b) and shown on the next screen's bubble, not here, so this screen never waits.
- **Stores:** `ob.goals` as a comma list of ids (stored order is the fixed order above, not tap order).
- **Does not** store goal text in memory (`MemoryStore`) here; this is a preference set, not a goal sentence. Goal text is entered only in chat, as today.

### 5.4 Look

- **Layout:** the stage is the live home preview from screen 1 at 55% scale, updated instantly as options change. Under it, three rows of the existing chip components used in `ui/Deck.kt:346-361`: icons, columns, side.
- **Copy:**
  - Title: `How should home look?`
  - Body: `Try them. The picture changes as you tap.`
  - Row labels: `Icons` (chips `One colour`, `Original`), `Columns` (`4`, `5`), `Pomo on the` (`Right`, `Left`)
  - Caption under Icons: `One colour is calmer to look at.`
  - Button: `Continue`
- **Defaults:** whatever `LookPrefs` default is today (do not change defaults). If `scroll` was picked on screen 3, the Icons row starts on `One colour`, because the existing product research (grayscale reduces screen time) supports it; the person still sees and can change it. Nothing is set without the chip showing it.
- **Stores:** through `vm.setLook(...)` into the existing `LookPrefs` store, not a new key. Written on each chip tap (it is preview and real), and undone by the person tapping the other chip.
- **Not offered:** haunted-app style and Halloween ghost style (rarely wanted at first run; they stay in Deck).

### 5.5 Home apps

- **Layout:** title, body, then a scrollable grid of the person's real installed apps (`state.all`), A to Z, 4 columns, with check marks on selected. A counter at the bottom of the stage: `<n> on home`. Preselected: the apps that today's seed would pick (page 1 and dock) up to a limit of 12, shown already checked so the person sees what would happen. Dock apps are marked with a small dock glyph and cannot be unchecked in this screen (they stay in the dock); adding or removing dock apps stays in Home as today.
- **Copy:**
  - Title: `Which apps belong on home?`
  - Body: `Everything else is one swipe down. Nothing is deleted.`
  - Counter: `<n> on home`
  - Small action (muted text, right of counter): `Clear all` (unchecks non-dock apps)
  - Button: `Continue`
- **Behaviour:** limit 24 selectable (checking a 25th shows the caption `That is plenty. Remove one to add another.` and does not check it). Zero selected is allowed and means only the dock. This screen only records the choice; screen 9 applies it. The person's existing layout is untouched until then, and if they quit before screen 9 nothing on the home has moved.
- **Stores:** `ob.fav_pkgs` (comma separated package names, capped at 24). Package names only; never app labels.
- **Failure:** if the installed app list is empty or fails to load, show `I could not read your apps. I will leave your home as it is.` with `Continue` and set `ob.fav_pkgs` empty and `ob.fav_skip = 1`.

### 5.6 Pomo answers (aha 1)

- **Layout:** stage is Pomo with a speech bubble, in the real bubble component (`ui/PomoBubble.kt`). Under it, 2 to 3 tappable prompt chips built from the goals chosen on screen 3, in the table below. Tapping a chip asks that line and the bubble shows a typing state then the reply. The source chip (on-device or cloud, real `inferenceSource`) appears with the reply, never faked.
- **Prompts by goal** (first goal picked in fixed order wins the first chip; at most 3 chips):

| Goal | Chip text | What runs |
|---|---|---|
| `scroll` | `Help me scroll less` | `Pomo` reply from the on-device model |
| `focus` | `Help me focus for 25 minutes` | local parser first (`start a 25 minute focus` style), else model |
| `sleep` | `Wind down tonight` | model |
| `tasks` | `Break down: plan my week` | model |
| `find` | `Open the camera` | LocalParser, instant, offline (shows instant answer) |
| `time` | `How is my screen time?` | Without Usage access, Pomo answers `I can only see screen time with Usage access. You can turn it on later.` (matches `pkg/chat/Tools.kt:160`). No primer yet; primers come on screen 8. |
| none picked | `What can you do?` | A fixed, pre-written line, no model call |

- **Copy:**
  - Title: `Ask me something`
  - Body: `Tap one. I answer on this phone when I can.`
  - Pomo's reply is whatever the model or parser returns, clamped to two sentences (existing Pomo rules). **Owner update:** the prompt for each chip is built by `OnboardingPrompt.build` from the Pomo name and the goals (section 1b), so the words are written live from this person's answers. Instant offline chips (`find`) still go through `LocalParser` first and need no model. The fallback is the plain per-goal line, only when no model can run.
  - Button: `Continue` (enabled before and after asking; asking is not required).
- **Cloud rule:** onboarding never calls the cloud on its own. If the phone has no on-device model and the chip needs the model, show the existing consent card text: `Send just this question?` with `Send` and `Keep it here` (`pkg/chat/Cards.kt:135-137`). `Keep it here` makes Pomo say a pre-written fallback for that goal (table of fallbacks lives in `OnboardingCopy`, see 9). No goal text is sent for chip prompts; the chip text is generic and contains no personal data.
- **Failure:** model error or timeout (use the existing timeout) shows `Warm` error line (`pkg/domain/Warm.kt`) and the pre-written fallback; Continue stays enabled.
- **Stores:** `ob.answered = 1` if any chip produced a reply (for the checklist, 5.9). Nothing from the reply is stored.

### 5.7 Haunt demo (aha 2)

- **Layout:** stage shows 6 real icons from the person's chosen home apps (screen 5; if none, 6 installed apps) on a small grid with one marked with a faint ghost ring. Title and body above. No Continue until after the first tap, then the button appears (it is the normal sticky button, enabled after the first tap; text below is the same either way).
- **Copy:**
  - Title: `Some apps run away from you`
  - Body: `Try to catch the one with the ring.`
  - After the first chase, Pomo bubble: a live line (fallback `Told you.`). Caption changes to `That is what haunted means. You choose which apps do it.`
  - Button: `Continue`
- **Behaviour (owner update: chase it):** the ringed icon is the real haunted icon. When the finger comes near (touch down within one icon width), it runs away from the finger, and the run is a short physics step: it bumps neighbouring icons, which are pushed a little (about a third of an icon) and spring back with `Ease.STANDARD_DECELERATE`, and the haunted icon keeps going to the screen edge of the stage and flies off it. After a pause of `PAUSE_IN` it comes back to its spot on the next touch up, not on a timer: the icon is "hiding" until the finger lifts, then returns over 1.2 to 1.8 s. The person can chase it again as many times as they like; each chase is one touch. All offsets are visual only (grid order and Undo unchanged). It stays inside the stage and never off the screen for real. The pure physics (distance, push vectors, clamp inside the stage) lives in `HauntChase` (new, section 8) so it can be unit tested. The first completed chase shows the bubble line and enables nothing new: the button was enabled from arrival, since nothing here is required. Three quick taps still does the "open" gesture of the real haunt, which here shows `Opening it would leave setup. Not now.` and does nothing.
- **Animations off:** the icon does not move; a tap dims it for `PAUSE_IN` (0 when off) and the bubble line appears. Same story, no motion.
- **Calm limit:** at most 4 icons move at once, no sound, no vibration beyond one light tick when it flies off.
- **Stores:** `ob.haunt_seen = 1` after the first chase. No app is haunted by this screen. If the person wants one, the checklist (5.9) has `Haunt an app`.
- **Failure:** fewer than 6 apps available: show as many as exist (min 3). Fewer than 3: skip this screen automatically on entering (the dots mark it as reached) and keep dots order; the state machine handles it (section 8).

### 5.8 Ask first (primers)

One screen, one primer at a time, in this order: home role, Usage access (only if goals include `time`, `scroll` or `focus`), floating Pomo, notifications (only if goals include `tasks`, `focus` or `sleep`), microphone (only if... see below). The same screen shows each primer card in turn; dots stay on screen 8 for the whole sequence. Each primer has a preview of the exact thing, a benefit line, a green primary button that opens the real OS dialog or settings screen, and a muted `Not now` text button. Each answer, yes or no, moves to the next primer immediately; a "Not now" never repeats in this flow.

Each primer card layout: preview image or live component (top), title, two short lines, primary button, `Not now`.

| # | Primer | Shown when | Title | Body | Primary button | Preview of the artifact |
|---|---|---|---|---|---|---|
| a | Home role | Always, unless `HomeRole.isHome` already true | `Make this your home screen` | `So the home button brings you here.` + `You can switch back in Android settings any time.` | `Choose in Android` | Mini home with the dock |
| b | Usage access | goals include `time`, `scroll` or `focus` | `See your screen time` | `Pomo can show what you used today. It stays on this phone.` | `Open Android settings` | A tiny usage card (same layout as the chat usage card) with dummy bars labelled `Example` in the caption |
| c | Floating Pomo | Always offered; hidden if overlay permission already granted and on | `Keep Pomo within reach` | `A small Pomo floats over other apps. Tap it to ask. Hide it any time.` | `Turn on` | The bubble on a screenshot-free mock (draw with the real component) |
| d | Notifications | goals include `tasks`, `focus` or `sleep`, and SDK >= 33 and not granted | `A nudge when a step is ready` | `Only for tasks you start, and check-ins you turn on.` | `Allow notifications` | A real-looking notification: `Your first step is ready` |
| e | Microphone | only if the person picked `tasks` or `find` and `hasMic` is false | `Talk instead of typing` | `Voice goes to Android only while you hold the button.` | `Allow microphone` | A mic button on the ask field |

Copy check for (b): the preview says `Example` in a caption so nobody reads dummy bars as their data.

- **Actions:** `Choose in Android` calls `requestHome()` (`HomeViewModel.kt:622`), `Open Android settings` calls `openUsageAccess()` (`:1087`), `Turn on` calls `setOverlay(true)` (`:1147`; the permission screen is `overlay/OverlayControl.kt:23`), `Allow notifications` calls the VM function that invokes `onRequestNotifications` (`:1218`), `Allow microphone` invokes `onRequestMic` (`MainActivity.kt:54`). Return from each system screen advances to the next primer automatically (this is a response to the person's own action, not a timer), checking the real state on resume. If the result is no, no message is shown beyond the next primer.
- **Return handling:** the screen re-reads the real state on `ON_RESUME`: granted shows a green check on the card for 0.4 s (0 with animations off), then the next primer. Not granted advances silently; the checklist (5.9) keeps the matching item unticked.
- **Not now:** records `ob.skip.<name> = 1` (names `home`, `usage`, `overlay`, `notif`, `mic`). For notifications also sets `notif.declined = 1` (existing key) so the old ask stays quiet. For home sets `home.asked = 1`.
- **If a dialog is permanently denied or the OS refuses** (for example the system returns without a grant twice): behave as Not now, with Pomo saying on screen 9 `You can turn that on in the Deck whenever you like.`
- **Dots rule:** jumping back to 8 from a later dot shows only the primers whose state is still not granted and not skipped.
- **Nothing breaks if all five are declined.** Home works as it does today for a person who declined each.
- **Stores:** `ob.skip.*` keys above; the real grants live in the OS and in the existing keys (`notif.optin`, `OverlayState.KEY_ON`, home role).

### 5.9 Your home (labor illusion that does real work)

Two phases on one screen.

**Phase A: "Setting up", driven by real work, about 1 to 3 seconds.** A vertical list of 3 to 4 rows, each ticked when the real step finishes (not on a timer; if a step is slow the row waits, with a maximum wait of 4 s after which it shows `Skipped` and the work continues in the background):

1. `Putting <n> apps on your home` (applies `ob.fav_pkgs` through the favourites seed code, sets `layout.fav_seeded = 1`, stores the Undo label `Undo your onboarding home`). Row hidden if `ob.fav_skip = 1`.
2. `Applying your look` (already applied; the row ticks at once so the person sees it was kept).
3. `Writing <name>'s first line` (asks the on-device model for the home line, see Live lines in 1b, and writes it into the same slot the home bubble uses). Real work: one `Pomo` line chosen from `OnboardingCopy.homeLine(goals, name)`.
4. `Getting your checklist ready` (writes `ob.checklist` initial state).

Rows tick one after another with `CARD_STAGGER` between visual ticks only when work is already done; there is no artificial delay. If all work is already finished (usual), the list shows all ticked at once and the screen goes straight to phase B after `CARD_IN`.

**Phase B: the real home, with a checklist.** The screen is the actual home (not a mock), with Pomo's bubble saying the first line, and a collapsible checklist card above the bubble (collapsed by default after the first view, restored from the Pomo bubble's card tray). Title above the card is not used; the home is the title.

- **First bubble line:** written live by the on-device model from the name and goals (section 1b, kind `home`), one or two sentences. Fallback only when no model can run, plain and short: `This is your home. Ask me anything, or just use it.` (the old per-goal table is dropped; the model does the personalising). Stored as the day's first bubble line.
- **Celebration (small, real):** the moment phase A's real work has finished and the home is shown, Pomo hops once (the existing hop used for haunted apps, mood `HAPPY`) and the icons that were just put on home rise into place together, 8dp up and fade in over `CARD_IN` (250) with `CARD_STAGGER` (50) capped at 200 ms total. A soft green glow (`#05EC8C` at 20%) passes under the new icons once. It happens once, never loops, has no sound, and is skipped (icons simply present, Pomo does not hop) when animations are off. It plays only if the favourites really changed (not in a Replay with nothing changed, and not when `ob.fav_skip = 1`). Triggered by the work finishing, not by a timer, and the person is not made to wait for it.
- **Checklist (5 items, 1 or 2 already ticked on arrival):**

| Item | Label | Ticked when |
|---|---|---|
| 1 | `Choose your home apps` | `layout.fav_seeded = 1` and the person went through 5 (ticked on arrival unless skipped) |
| 2 | `Give me a name` | `ob.pomo_name` set (ticked on arrival) |
| 3 | `Ask me one thing` | `ob.answered = 1` or any quick ask later |
| 4 | `Haunt an app` | any app is haunted (existing `setHaunted` store) |
| 5 | `Set a limit on one app` | any row exists in the limits store (`ui/LimitsViewModel`) |
| 6 | `Choose home in Android` | home role is held (shown only if the person skipped primer a) |

  Show 4 to 6 items: items 1 to 5 always, item 6 only if the home primer was skipped. Tapping an item does the thing (opens Pomo's ask, opens the haunt picker, opens Limits, calls `requestHome()`). Items tick from real state, read on resume; no confetti. The card has a muted `Hide checklist` action; hidden state is `ob.checklist_hidden = 1`; it returns from Deck, section `Replay intro`. The card disappears itself when all items are ticked (no celebration screen, just Pomo's bubble: `All set.`).
- **Button:** none. The home is the destination. A thin text row above the grid in the checklist card says `Open my home` only during phase A to B transition, as the one primary button that closes the stage; tapping it dismisses the onboarding layer.
- **Stores:** `ob.done = <epoch ms>`, `ob.version = 1`, `ob.checklist_hidden`. Done is set only when the person taps `Open my home` or when they press the system home button or back on this screen (then still done).
- **Failure:** if seeding throws, show `I left your home as it was. You can add apps from All apps.` in the bubble, tick the row as `Skipped`, set `ob.fav_skip = 1`, and still finish. Errors are logged as a count in meta (`ob.errors`), never with app names.
- **Undo:** the Undo for the favourites change is the existing 24 hour Undo (bubble `Undo` button), labelled `Undo your onboarding home`. It restores the pre-onboarding layout exactly.

## 6. Stored keys and Delete everything

All keys are `meta` rows in `SqliteUsageStore` (`store.setMeta`/`meta`), prefix `ob.`, so one `clearMeta("ob.")` clears them.

| Key | Value | Written | Meaning |
|---|---|---|---|
| `ob.version` | `1` | on done | Onboarding version completed |
| `ob.done` | epoch ms | on done or on Use it as it is | Never show again |
| `ob.started` | epoch ms | screen 1 | |
| `ob.step` | `1` to `9` | each Continue or dot jump | Resume point after process death |
| `ob.reached` | `1` to `9` | whenever it increases | Furthest screen, for dot rules |
| `ob.pomo_name` | string | screen 2 | Used by `Pomo` lines and the bubble |
| `ob.goals` | `scroll,focus,...` | screen 3 | Fixed order, ids only |
| `ob.fav_pkgs` | package list | screen 5 | Applied on 9 |
| `ob.fav_skip` | `1` | 5 or 9 failure | Do not touch the layout |
| `ob.answered` | `1` | screen 6 | Checklist item 3 |
| `ob.haunt_seen` | `1` | screen 7 | |
| `ob.skip.home`, `ob.skip.usage`, `ob.skip.overlay`, `ob.skip.notif`, `ob.skip.mic` | `1` | screen 8 | Not now |
| `ob.checklist_hidden` | `1` | screen 9 | |
| `ob.errors` | integer | any failure | Count only |

Existing keys onboarding also writes: `layout.fav_seeded`, `home.asked`, `notif.declined`, `notif.optin`, the look prefs, `OverlayState.KEY_ON`. These are not new, and `Delete everything` already handles them as it does today.

**Delete everything.** `DeleteAll.run` (`pkg/domain/Deck.kt:88-97`) gets `usage.clearMeta("ob.")` next to the `peek.` and `launch.` lines. After it runs, the next launch treats the phone as new: `shouldShow` is true (no `ob.done`, no `layout.fav_seeded`, no events) and onboarding runs again. Pomo's name returns to `Pomo`. The OS-level grants are not revocable by the app, so the primers are still shown but each starts from its real state (a granted permission shows as already on and is skipped).

The Deck's privacy text (`pkg/domain/Deck.kt:67-72`) needs one added line, not the full block: `Your Pomo name and your answers in setup stay on this phone.`

## 7. Existing users, Replay intro

- **Never forced.** `shouldShow` (section 8) returns false for anyone who already has `layout.fav_seeded = 1`, `home.asked`, any usage events, any task or any widget. Upgrading from v1.4 shows no onboarding, no bubble about it, and no badge.
- **Replay intro.** A row in Deck, on the same page as `Delete everything` is not used; put it in the page where help and about live (check `ui/Deck.kt` tabs near line 68). Row: title `Replay intro`, subtitle `Go through setup again. Nothing changes until you press Continue on the last step.`. Tapping it clears `ob.done` and `ob.step` only (not answers), then opens the flow with the stored name, goals and favourites pre-filled. Screen 5 shows the person's current home apps checked, not the seed default. Screen 9 applies only if the person changed screen 5 (compare the sets; if equal, row 1 reads `Keeping your home apps` and nothing is written, and no Undo is stored). Replay never sets the Undo label if nothing changed.
- **Dots in replay:** all 9 dots are tappable from the start (every screen counts as reached), because the person has been through it.
- **Replay and primers:** screen 8 shows only primers whose state is not granted. If all are granted, the screen is skipped and the dots mark it reached.

## 8. State machine and tests

Pure Kotlin in `pkg/domain/Onboarding.kt` (new). No Android types.

```kotlin
enum class ObStep { HELLO, NAME, HELP, LOOK, APPS, ANSWER, HAUNT, ASK, HOME }

object Onboarding {
    const val VERSION = 1

    /** Show on launch? False for anyone with an existing set-up, unless replay was asked for. */
    fun shouldShow(meta: (String) -> String?, hasEvents: Boolean, hasTasksOrWidgets: Boolean, replay: Boolean): Boolean

    /** Which steps exist for this person. Skips HAUNT when under 3 apps, ASK when no primer applies. */
    fun steps(goals: Set<String>, appCount: Int, primers: List<Primer>): List<ObStep>

    fun next(cur: ObStep, steps: List<ObStep>): ObStep?
    fun prev(cur: ObStep, steps: List<ObStep>): ObStep?   // null on the first step

    /** A dot is tappable only if the step is at or before the furthest reached. */
    fun canJump(to: ObStep, reached: ObStep, steps: List<ObStep>): Boolean

    fun reached(old: ObStep, now: ObStep): ObStep   // max in step order

    /** Primers to show, in order, from real state and goals. */
    fun primers(goals: Set<String>, isHome: Boolean, hasUsage: Boolean, hasOverlay: Boolean,
                hasNotif: Boolean, sdk: Int, hasMic: Boolean, skipped: Set<String>): List<Primer>

    fun cleanName(raw: String): String        // trim, collapse, whitelist, max 16, "Pomo" if empty
    fun pickLimit(selected: List<String>, add: String, limit: Int = 24): List<String>
    fun fallbackLine(kind: LineKind, name: String): String   // plain pre-written lines, section 1b
    fun cleanLine(raw: String): String?                       // null = reject (empty, over 160, dash, arrow, brand)
    fun moodFor(goals: List<String>): Mood                    // last selected tile wins, CALM when none
    fun checklist(state: ChecklistState): List<CheckItem>   // 5 or 6 items, 1 or 2 ticked on arrival
    fun resumeStep(meta: (String) -> String?, steps: List<ObStep>): ObStep
}
```

`shouldShow` rules: true only when `ob.done` is unset **and** `layout.fav_seeded` is not `1` **and** `home.asked` is unset **and** `hasEvents` is false **and** `hasTasksOrWidgets` is false, or when `replay` is true. `replay` is set by the Deck row, never stored.

Unit tests (`app/src/test/.../OnboardingTest.kt`, new). JUnit like the existing tests:

1. `shouldShow` true on a fresh store; false with `ob.done`; false with `layout.fav_seeded = 1` (v1.4 user); false with `home.asked` set; false with events; true when replay is set even if done.
2. `steps` has 9 entries with 6+ apps; HAUNT removed with 2 apps; ASK removed when `primers` is empty; order is stable.
3. `next` and `prev`: first has no prev, last has no next; skipped steps are skipped both ways.
4. `canJump`: later than reached is false, equal and earlier is true; replay (reached = HOME) allows all.
5. `reached` never goes backwards after a dot jump.
6. `primers` table: home primer hidden when `isHome`; usage only with `time`, `scroll` or `focus`; usage hidden when already granted; notifications hidden under SDK 33 and when granted; mic only with `tasks` or `find` and not granted; each hidden when its `skipped` entry is present; order is home, usage, overlay, notif, mic.
7. `cleanName`: empty gives `Pomo`; trims and collapses spaces; strips digits and emoji; caps at 16; keeps `O'Neil` and `Mary-Jane`.
8. `pickLimit`: 25th add is refused; duplicate add is ignored; order preserved.
9. `fallbackLine` per kind: contains the name only when it is not `Pomo`; no em dash and no arrow character in any line (assert on code points). `moodFor`: each tile maps as in 5.3, deselect returns to the previous tile's mood, none gives CALM. `OnboardingLine.pick`: model reply used when clean; fallback when unavailable, error, timeout or rejected; a late reply never replaces a shown line. `HauntChase`: movers never exceed 4, every offset stays inside the stage, a touch far away moves nothing. `OnboardingPrompt.build`: contains only name and goal phrases, never an app name, stays under the length cap.
10. `checklist`: 1 or 2 items ticked on arrival; 5 items normally, 6 when home primer skipped; item 4 ticks from haunted count; item 5 from limits count.
11. `resumeStep`: bad or missing value gives HELLO; a step that no longer exists in `steps` gives the nearest earlier one.
12. Copy lint test: every string in `OnboardingCopy` contains no `—`, no `→`, no `->`, and none of the blocked brand names (read the list from the existing copy lint if one exists, otherwise a short local list).
13. `DeleteAll.run` with a `FakeStore` that holds `ob.*` keys: all are gone afterwards (extends the existing DeleteAll test).

## 9. File owners

**New**

| File | What |
|---|---|
| `pkg/domain/Onboarding.kt` | State machine from section 8 |
| `pkg/domain/OnboardingCopy.kt` | Every string in section 5, the per-goal chip table, the plain fallbacks; one place for the copy lint |
| `pkg/domain/OnboardingPrompt.kt` | `OnboardingPrompt.build(kind, name, goals)` (Pomo voice rules, name and goal ids only, under 2,500 tokens, asks for at most 256) and `OnboardingLine.pick(modelAvailable, reply, error, timedOut)` |
| `pkg/domain/HauntChase.kt` | Pure chase physics for screen 7: run vector away from the touch, neighbour push and settle offsets, clamp inside the stage, at most 4 movers |
| `pkg/ui/OnboardingScreen.kt` | Host composable: dots, screen switch, motion from `Tokens` |
| `pkg/ui/OnboardingScreens.kt` | One composable per screen 1 to 9 (split from the host to keep files small) |
| `pkg/ui/OnboardingViewModel.kt` | Holds step, answers, runs the seeding on screen 9, calls into the existing `HomeViewModel` functions |
| `app/src/test/.../OnboardingTest.kt` | Tests from section 8 |

**Edited**

| File | Change |
|---|---|
| `pkg/MainActivity.kt` | Show `OnboardingScreen` over the home when `Onboarding.shouldShow`; do not touch the launchers at `:33-39, :47-56` |
| `pkg/HomeViewModel.kt` | Expose the seed function so onboarding can call it with a chosen list; make the auto seed (`:307-315`) skip when `ob.done` is set; read `ob.pomo_name` where Pomo lines are built; add `replayIntro()` |
| `pkg/ai/Pomo.kt` | Optional `name` argument on the line builders |
| `pkg/ai/HybridAi.kt:123` | No change expected: onboarding calls `askOnDevice` with a built prompt; confirm there is no cloud fallback on that path |
| `pkg/domain/Deck.kt:88-97` | `usage.clearMeta("ob.")` in `DeleteAll.run`; privacy text addition at `:67-72` |
| `pkg/ui/Deck.kt` | `Replay intro` row, and a `Pomo name` row so the name can change later |
| `pkg/ui/PomoBubble.kt` | Show the checklist card (collapsible) and the `All set.` line |
| `pkg/domain/LauncherBasics.kt:16` | No change to the key; the old home prompt checks `ob.done` so it does not double up |

**Reused unchanged:** `HomeRole.kt`, `Ghosts.kt`, `OverlayControl.kt`, `TaskNotifier` keys, `LookPrefs`, `Cards.consent`, `Tokens.kt`.

## 10. Emulator check list (qa_pomo, then the Redmi)

Run on a fresh install and on an upgrade over v1.4 with data. Capture with the existing bounded wait then one screenshot, never loop.

Fresh install
1. First launch opens screen 1; dot 1 is filled; no timer moves anything (wait 60 s, still screen 1).
2. `Use it as it is` jumps to home with the defaults and no favourites change; `ob.done` set.
3. Name: empty Continue gives `Pomo`; type `Moss`, bubble shows `Hi, I'm Moss.`; special characters are dropped.
4. Help: select 3 tiles, deselect one; Continue with none works.
5. Look: chips change the preview at once; leaving and returning keeps the choice; the real Deck shows the same values afterwards.
6. Apps: preselected set equals what the old seed would pick; dock apps cannot be unchecked; the 25th add is refused; the home grid is unchanged before screen 9.
7. Answer: a `find` chip answers instantly offline (airplane mode on); with no on-device model, the consent card appears and `Keep it here` gives the fallback; the chip label shows the real source.
8. Haunt: the real icon runs and returns, grid order unchanged; the third tap opens nothing; animations off gives no movement.
9. Primers: each shows its preview, `Not now` moves on and never returns in this flow; grant and deny for each OS dialog; notifications primer not shown on SDK 32; overlay returns correctly from settings.
10. Decline all primers: home works, no crash, checklist shows item 6.
11. Phase A rows tick from real work; the favourites on home equal screen 5; `Undo your onboarding home` restores the old layout exactly.
12. Checklist: 1 or 2 ticked on arrival; items tick on real actions; hide and restore from Deck.
13. Dots: tap back to 3, change goals, forward dots beyond reached do nothing; system back from 2 goes to 1; back on 1 leaves to system home.
14. Rotate on every screen; kill the app on screen 4 and relaunch: resumes on 4 with answers kept.
15. Reduced motion (animations off in Android developer options): no slides, cross-fades only, no haunt run.
16. TalkBack: each dot reads `Step 3 of 9, <title>`; tiles read selected state; buttons reachable in order; touch targets at least 48dp.
17. Font scale 1.3 and the smallest display width: no clipped text, the button stays above the keyboard.
18. Delete everything: all `ob.` rows gone (check with `adb shell run-as` on the debug build, `sqlite3` meta table), next launch starts onboarding again, name back to `Pomo`.

Upgrade over v1.4
19. Launch shows home directly, no onboarding, no bubble about it, no layout change, usage data count unchanged (read before and after, per the Redmi rule: install with `adb install -r`, never uninstall).
21. Live lines: on the Redmi with a Nano, name reaction, goal line, screen 6 answer and the home line are written from the answers (change the name and goals, lines differ); on the emulator with no model the plain fallbacks show and no consent card appears on screens 2, 3, 7, 9.
22. Fun: tiles change Pomo's face and deselect restores it; the chase bumps neighbours, the grid order is unchanged afterwards, the icon never leaves the screen; the celebration plays once, not in Replay with no change, not with animations off; nothing moves after 60 s idle on any screen.
20. Deck has `Replay intro`; tapping it pre-fills name, goals and the current home apps; finishing without changing screen 5 stores no Undo and changes no layout.

Not testable on the emulator, so the Redmi: the real home role dialog, Usage access, overlay permission on MIUI (taps may be blocked there; the owner checks these by hand), and the on-device model line on screen 6.

## 11. Self-audit (skill section 4, step 3)

- [x] **A skippable 3-slide feature tour?** No. Screen 1 is one picture and one line. Screens 6 and 7 show the product working, not slides.
- [x] **Sign-up before value?** There is no sign-up. Nothing is asked before the person sees Pomo.
- [x] **Do the answers visibly change the result?** Yes. The name shows in the bubble on 2 and on home; goals pick the chips on 6, the primers on 8, the first line and the checklist on 9; look chips change the preview and the real home; the app choice changes the real favourites, and phase A lists what was done.
- [x] **Are OS permissions preceded by a benefit primer?** Yes, all five, each with a preview and a `Not now`. No system dialog opens from anything else in the flow.
- [x] **Inputs at least 16sp, correct input type, sticky bottom CTA?** The name field is 16sp, plain text, `Done` ime action, and the button stays above the keyboard. Every screen has the single sticky green button (screens 7 and 9 as written).
- [x] **Pre-populated destination with a 4 to 6 item checklist?** Yes: the real home with their apps, Pomo's line, and a 5 or 6 item checklist with 1 or 2 ticked on arrival.

Owner rules checked: no auto-advance (only the person's taps and the real return from a system screen move steps); dots are navigation, no separate Skip or Back row (the one `Use it as it is` is on screen 1 only, and it is a choice of path, not a Skip link); no testimonials, paywall, streaks, XP; no em dashes or arrows in the copy above (the flow diagrams in sections 3 and 8 are for builders, not shown in the app); no brand names in copy.

## 12. Open points for the owner or the build worker

- **Screen count.** 9 is the plan. If it feels long on the Redmi, the first cut is screen 4 (Look), because those options already exist in Deck.
- **Preselect on screen 5.** The default of "what the old seed picks" is an assumption. It keeps the person's current page 1 and dock, which matches the rule that apps never move by themselves.
- **`scroll` starts Icons on One colour** (screen 4). It is shown and reversible; remove it if the owner thinks it is too forward.
- **The limits store name** was not opened; confirm by search before editing. `Pomo.kt` is at `pkg/ai/Pomo.kt` and `Mood` at `pkg/domain/Speech.kt:7`.
- **Live lines are untested.** Reply quality and the 160 character reject rule need a real Nano on the Redmi; the emulator will mostly hit the fallback path.
- **Chase physics** values (push about a third of an icon, 4 movers) are starting points to tune on a phone.
- **Not verified:** nothing here was run on a device. Copy lengths at font scale 1.3 and the exact checklist height over the home grid need the emulator pass above.
- **Build waits** for the QA r11 fix round (conductor decision).
