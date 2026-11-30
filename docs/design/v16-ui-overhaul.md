# v1.6 UI overhaul spec: easy at a glance

Spec only. No app code, no build, no commit of app code. Written 2026-11-30 for work item it_fb965353.

Owner ask (short): Settings is hard to understand at a glance for a new person, things are not organised, there is too much to take in. Make it clear, less cluttered, more space, modern UI and UX. Take live voice out of Settings and build it into the full chat. A long press on Pomo should show a small menu to turn common things on or off.

## 0. How this was made

- Read: `docs/design/v16-simple-ui.md`, `docs/design/v16-glossary.md`, `docs/work/plan-review-7.md`, `docs/design/v15-pomo-motion.md`, `docs/work/v16-s0-done.md`, `docs/work/v16-s3-done.md`, `.kiro/steering` product and tech rules, and the design skill text in `.kiro/skills` (impeccable, design-everyday-things) as text only. No launcher or script was run.
- Code read on the working tree after commit 6d9bb5c (HEAD). Files read in full: `ui/Tokens.kt`, `ui/settings/SettingsScreen.kt`, `domain/SettingsMap.kt`, `domain/Voice.kt`, `chat/ChatScreen.kt` lines 60-150. Read by grep and by range: `ui/HomeScreen.kt`, `ui/PomoBubble.kt`, `ui/PeekPanel.kt`, `ui/AllApps.kt`, `ui/UsageScreen.kt`, `ui/Pause.kt`, `ui/Insight.kt`, `home/EditMode.kt`, `overlay/PomoOverlayService.kt`, `voice/VoiceSession.kt`, `HomeViewModel.kt` (voice and overlay functions), `MainActivity.kt` lines 95-200.
- Not done: no screen was rendered, nothing ran on a device or emulator. Counts below are code counts (Text calls, click handlers, switches) plus what the default state shows. `ui/settings/SettingsPages.kt` was read only around `PomoPage`. `ui/WidgetSheets.kt`, `ui/ConnectionsScreen.kt` and `ui/OnboardingScreens.kt` were counted (17, 20 and 30 Text calls) but not re-read: their rows in section 1 rest on `v16-simple-ui.md` and are marked.
- Settings (S1) and chat (C1a) are being built by other chats while this is written. `ui/settings/*` already exists in the working tree and `ui/Deck.kt` is staged for deletion, so section 4 compares against that live work, not against the older Deck.
- Not legal advice. Privacy lines here are copy to confirm, not a legal opinion.

## 1. Glance audit of every main screen

A "glance" is the first two seconds. Test used: what does a new person see first, how many things ask for a decision, what could go.

| Screen | File:line | What a new person sees first | Things competing | Remove, merge or tuck away |
|---|---|---|---|---|
| Home | `ui/HomeScreen.kt:352` clock (Display), `:356` date, `:294` three quick buttons, `:458` app names, `MainActivity.kt:132-148` setup checklist | The big clock, then a card. Until setup is finished a 264dp wide checklist card sits over the lower left of home (`MainActivity.kt:147`, 200dp from the bottom). | Clock, date, 3 quick buttons, app grid, dock, Pomo face, checklist card, widgets if any. About 8 groups. | Checklist becomes one small chip "Setup 2 of 6" that opens the list on tap. It never covers apps. The close on it stays, and Settings, About and help gets a "Show setup again" row so hiding has a way back. Quick buttons stay at 3. Date stays Small muted. |
| Edit mode | `home/EditMode.kt:115-138` quick button chips, `:430-461` bottom bar and coach | A jiggling grid and a bar with Undo, Add a widget, Done. | 3 chips as toggles, 3 bar actions, coach card. | Keep Done as the one green action. Undo and Add a widget are quiet text at Body. Coach shows once. Already decided in `v16-simple-ui.md` 1.2, nothing new. |
| Search and all apps | `ui/AllApps.kt:122` hint, `:137` Close, `:184` plus, `:191-192` section title and sub, `:203-207` result card (8 Text calls) | A search field and a list. | Field, Close, a plus on rows, section sub line, result card with a button. | Drop the section sub line (`:192`). Result card is title, one line, one button. Close becomes the system Back plus the swipe that opened it. |
| Pomo bubble | `ui/PomoBubble.kt:399` source chip, `:404-409` line and buttons, `:425-430` ask field, `:440-447` three chips plus Close | A comic bubble with a line, then "What do you need?" with a field and four pills. | Line, up to 3 buttons, field, 3 chips, Close, source chip. | Four pills (3 chips plus Close) become the field plus 2 chips: "What's next?" and "5 min break". "Quick note" moves into a typed prefix hint under the field only after the first use. Close is the system Back and a tap outside. One green button at most per line. |
| Pomo long press | `ui/PomoBubble.kt:345` `onLongPress`, `ui/HomeScreen.kt:316` `onFaceLong = onOpenDeck` | Nothing tells a person Pomo can be held. Holding opens Settings, which is a surprise. | Hidden gesture, wrong target. | Replace with the quick menu (section 2). |
| Pomo bubble, chat state | `ui/PomoBubble.kt:468-537` | Question echo, answer, source chip, follow-up field, buttons. | Question, answer, chip, field, buttons, chips. | Keep. Answer buttons stay on the newest answer only (already `:535`). |
| Full chat list | `chat/ChatScreen.kt:81-85` title, Close, New chat; `:90-94` rows with a Small "Delete" text; `:101` "Delete all chats" button | A title, two buttons, a list, and a destructive button at the bottom. | New chat, Close, a Delete on every row, Delete all. | Delete leaves each row. A long press on a row (and a TalkBack action) offers Delete. "Delete all chats" moves under one overflow row "More" at the end of the list. New chat is the one green action. Close is Back. |
| Full chat thread | `chat/ChatScreen.kt:114-130` back link and cloud switch card, `:134` thinking line, `:136-148` input and Send | A text link "Chats", then a full width card with a switch and two lines, then messages. | Back, cloud card, messages, input, Send. The cloud card costs about 72dp on every thread. | The cloud switch card becomes one line under the title: "On this phone. Use the internet?" with the switch at the end, 48dp tall. Tap on the line, not a card. The mic joins the input row (section 3). One trailing button: mic when the field is empty, Send when it has text. |
| Side panel | `ui/PeekPanel.kt:150-159` header, body, ask line, "Open full chat" row; `:89` `PanelCards = 1` | One line from Pomo, up to one card, an ask field, a row. | Line, 1 card with 2 buttons, field, Send, Open full chat, close. | Already trimmed by S3. Add: "Open full chat" is the only text link, Send is inside the field as a trailing glyph, no separate close (scrim tap and Back). |
| Settings home | `ui/settings/SettingsScreen.kt:137-152`, `domain/SettingsMap.kt` | Six rows, 72dp each, name and one status line. | 6 rows, 1 Close. | Already right. See section 4 for small changes. |
| Settings pages | `ui/settings/SettingsPages.kt` (`PomoPage` around line 130) | Up to 5 rows in a card plus a More row. | 5 rows. | Pomo page changes once voice leaves (section 4). |
| Your screen time | `ui/UsageScreen.kt:63` uppercase mono label, `:74` red POMO label, `:111-117` title 36 serif, `:158` 44 serif number, `:196-254` five more sections, 46 Text calls, about 11 font sizes | A wall of numbers and small mono labels. | Today, bars, 3 lines, top apps, week, nights, bursts, long sessions, pickups. | Default view: Pomo line, today's total, 3 top apps. From `:196` down goes behind one row "More about this week". Red label goes. Not migrated to the four sizes yet. This is S4 in `v16-simple-ui.md`. |
| Pause screen | `ui/Pause.kt:52-69` | POMO label, 30 serif headline, Pomo's line, chip, usage line, Open anyway, Not now. | 7 text blocks, 2 buttons. | Drop the label (`:52`) and the usage line (`:62`). Open anyway stays the 56dp green pill. Not migrated yet (S4). |
| App limits list | `ui/Insight.kt:95-110` | A row per limit with name, minutes, minus, plus, Remove. | 5 controls per row. | One switch per row. Tapping the row opens minutes and Remove. S4. |
| Widgets page and sheets | `ui/WidgetsPage.kt:112,135,219-242`, `ui/WidgetSheets.kt` (17 Text calls) | An empty hint or widgets with a corner trash button; sheets with a title, body and one primary. | 1 to 3 per sheet. | Row rests on `v16-simple-ui.md` 1.2, not re-read. C1a and C2 own these files, so only after them. |
| Connections | `ui/ConnectionsScreen.kt` (20 Text calls) | Rows with host and key state. | 4 text blocks per row. | Row is name plus one muted line. Not re-read. After widget work. |
| Onboarding | `ui/OnboardingScreen.kt:127` dots as navigation, `ui/OnboardingScreens.kt:421` mic primer (30 Text calls) | One primary per step, dots to jump. | Good. | Keep the flow. Remove the microphone primer step (`Primer.MIC`, `OnboardingViewModel.kt:149,345`) because voice now asks at the moment of use, inside chat (section 3). Not re-read beyond those lines. |

### 1.1 What makes the whole app feel heavy (and what the fix is)

1. Hidden gestures with no hint: long press on Pomo, hold on an app, swipe down for search. Fix: the quick menu, plus one Small line in Settings, Pomo ("Hold Pomo for a quick menu"), plus the first long press tip shown once as Pomo's own line.
2. Three places for the same thing. Voice lives in Settings, in the Pomo face state and the chat mic is missing. Floating Pomo has a Settings row, a notification action and an onboarding step. Fix: one home for each thing (section 2.3 table).
3. Always-on cards and chips: checklist card, cloud card in every thread, 4 pills under the bubble field. Fix: one line or one chip each.
4. Uneven spacing and corners. Tokens already define `Space` and `Radius` (`ui/Tokens.kt:8-17`), but the six-step space set (4, 8, 12, 16, 24, 32) and four radii invite mixing. Fix: section 5.

## 2. Pomo long-press quick menu

### 2.1 Items and order

Six items. Fixed order, no customising (a person who can reorder a menu has one more thing to manage).

| # | Label (13sp SemiBold) | State line (13sp muted) | Kind | What it does |
|---|---|---|---|---|
| 1 | Chat | none | Go | Opens the full chat on the last thread. Same route as `quickOpenFull` (`HomeViewModel.kt:572`) and `ChatRoute` from the floating Pomo (`overlay/ChatRoute.kt`). |
| 2 | Talk | none | Go | Opens the full chat and gets the voice ready (section 3). |
| 3 | Focus | "25 min" or "Ends 10:40" | Start, then shows state | Starts a 25 minute round with the existing timer tool (`Tools.kt:237` Timer, `PeekCards.kt:106` `startCall`). It also sets Quiet until the timer ends. While a round runs the state line shows the end time and a tap offers "End round". |
| 4 | Quiet | "Off", or "Until 06:30" | Switch | Quiet Pomo: see 2.2. |
| 5 | On top | "On" or "Off" | Switch | Floating Pomo over other apps. Same switch as Settings, Pomo (`HomeViewModel.setOverlay`, `HomeViewModel.kt:1279`; permission flow in `OverlayControl.turnOn`). |
| 6 | Settings | none | Go | Opens Settings. |

Order logic: the two things people want most while holding Pomo (talk to it, get it to be quiet) sit nearest the thumb at the start of the arc; Settings is last, away from accidental release. The first four read as "ask, focus, quiet", the last two as "where Pomo lives". A new person sees six words and no jargon. Words come from `docs/design/v16-glossary.md`: Settings, Quiet, On top is a short form of "Pomo on top of other apps" (add "On top" to the glossary).

### 2.2 What Quiet means

Quiet Pomo is the one new setting this spec adds. It is small on purpose.

- While quiet, Pomo says nothing unasked: no check-in line, no daily nudge line, no layout suggestion, no tidy suggestion, no ghost hop line, no read aloud of unasked lines. Answers to something the person typed or said still arrive, and read aloud still reads those.
- Apps still never move on their own. Quiet does not change the grid, run-away apps, limits or the Pause screen. Open anyway on the Pause screen is unchanged.
- It ends at the next 06:30 or when the person taps Quiet again, whichever is first. A focus round sets it to the round's end if that is sooner.
- Stored as one meta key `pomo.quiet_until` (epoch milliseconds, 0 or missing means off). `DeleteAll` must list the `pomo.` prefix or this key (X0 owns the prefix list, `docs/work/plan-review-7.md` P1).
- Not hidden: the Pomo status line in Settings reads "Quiet until 06:30" while it is on, and the quick menu button shows it.
- shortcut: one fixed end time (06:30) and no schedule. Upgrade only if people ask for "quiet on weekdays".
- Gate in one place: a pure function `Quiet.active(meta, now)` that the speech queue (`ai` and `domain/Speech.kt` producers) calls before it accepts an unasked line. Typed asks bypass it.

### 2.3 One home for each thing

| Thing | Where it lives after this spec | Also reachable from |
|---|---|---|
| Floating Pomo on or off | Settings, Pomo, "Where Pomo sits" page (already there) | Quick menu On top. Notification action Hide stays. |
| Quiet | Quick menu | Pomo status line in Settings shows it. Not a row (the Pomo page is at its row cap). |
| Focus round | Quick menu and chat ("start a 25 minute round" already works through the timer tool) | Pomo's side panel card "Start with 25 quiet minutes" (`PeekCards.kt:83`) calls the same function. |
| Voice | Full chat (section 3) | Quick menu Talk. |
| Read answers aloud | Settings, Pomo (unchanged, it is the phone's own voice) | none |
| Settings | Home quick button | Quick menu, Pomo's search row. |

### 2.4 How it opens

On home (the Pomo face in `PomoLayer`, `ui/PomoBubble.kt`):

1. Finger down on Pomo: Pomo presses in to 0.97 over 90 ms (existing reaction 1 in `docs/design/v15-pomo-motion.md` section 3).
2. Held past the system long press time (`longPressTimeoutMillis`, about 400 ms): one `HapticFeedbackType.LongPress`, Pomo lifts 2 dp, the screen behind dims with a 40 percent scrim of `#040507` over 180 ms, and the buttons fan out.
3. Layout: an arc of the six buttons, 56dp circles with a one colour glyph, label and state line under each, centred on Pomo's centre. The arc points to the screen centre from Pomo (Pomo sits on the right or left edge, so the arc fans inward), spans 150 degrees, radius 128dp. Centre-to-centre spacing is about 62dp, which leaves 6dp between circles and about 20dp between labels at 13sp. If the arc would leave the safe area (Pomo near the top or bottom edge) the arc rotates until every button fits inside the insets. Rule in the pure geometry function: all six button rects, including label height, inside the window minus system bars and 8dp.
4. List fallback: if font scale is 1.3 or more, or TalkBack is on, or the rotated arc cannot fit, the same six items show as a vertical list of 56dp pill rows (glyph, label, state on the right) anchored beside Pomo. Six rows are 376dp tall, so it fits on any phone with 480dp or more of height. This is the same component with a different layout function, not a second feature.
5. One gesture works: lift the finger over a button to choose it. Lifting on Pomo itself or outside every button keeps the menu open, so a person who holds slowly can then tap. The menu is never closed by the same gesture that opened it.
6. Drag: moving Pomo (existing drag) still works before the long press fires. After the menu is open, drag does nothing but highlight the button under the finger (scale 1.08, green ring).

Closing: tap outside, tap Pomo, Back, choose an item, or 8 seconds with no touch (not while TalkBack is on; a screen reader user closes it on purpose). Closing: 150 ms fade and scale back to Pomo with the leave curve `CubicBezierEasing(0.4, 0.0, 1.0, 1.0)`. Nothing bounces.

After a choice:

- Go items (Chat, Talk, Settings) close the menu at once and open the screen.
- Switch items (Quiet, On top) flip, the glyph ring turns green or grey over 120 ms, the menu stays 700 ms so the new state is seen, then closes. Pomo speaks one short plain line in the bubble ("Quiet until 06:30.", "I will float over other apps.") unless Quiet is now on, when it is silent.
- Focus starts the round, closes, and Pomo says "25 minutes. I will stay quiet."

### 2.5 Motion

Uses the curves from `v15-pomo-motion.md` section 2.4. Enter: each button moves from Pomo's centre to its spot with scale 0.6 to 1.0 and alpha 0 to 1 over 240 ms, 30 ms apart, `CubicBezierEasing(0.23, 1.0, 0.32, 1.0)`. No overshoot, no spring above damping 1.0. Total under 400 ms. Frame budget: positions are computed once when the menu opens; animation reads one progress value in `graphicsLayer`, so nothing recomposes per frame.

Reduced motion: when animations are off (`reducedMotion()` in `ui/HomeScreen.kt:467` region), buttons appear in place with no movement and no scrim fade, state flips jump. When the animation scale is above 0 and below 1, durations multiply by the scale. The floating version reads `ANIMATOR_DURATION_SCALE` when it opens (the overlay does not read it today, `v15-pomo-motion.md` audit row 20).

### 2.6 TalkBack and switch access

- The Pomo node gets a custom action "Open quick menu" and also one custom action per item, so a screen reader user never has to long press or explore an arc. This is the primary route for them.
- The menu is a container with `contentDescription` "Pomo quick menu, 6 items" and a polite live region that announces it once on open. Focus moves to the first item. Back closes it and returns focus to Pomo.
- Each button has one description, for example "Quiet, off. Until tomorrow morning when on. Double tap to turn on" with `Role.Switch` and `toggleableState` for the two switches, `Role.Button` for the others. State is also shown in words on screen, not by colour alone (the green ring is extra).
- Touch targets 56dp, 8dp or more apart in the list layout, 6dp visual gap but 48dp or more touch area in the arc (the touch rect of each button includes its label, so adjacent targets do not overlap).
- Text is 13sp Small and follows the font scale. At 1.3 the layout is the list fallback, so no label clips.

### 2.7 What happens to the old long-press

- Long press on Pomo no longer opens Settings (`HomeScreen.kt:316`). The wire is replaced by the menu.
- Long press on an app is unchanged (the app menu, "Haunt it" and the rest, `domain/AppMenu.kt`).
- Long press on empty home still starts edit mode (`HomeScreen.kt:207`).
- Floating Pomo: today a long press opens the side panel with the ask field focused (`overlay/PomoOverlayService.kt:191`) and a tap opens the panel without focus (`:190`). Both keep the tap. The long press now opens the quick menu. The panel is still one tap away.

### 2.8 Floating Pomo version

The floating Pomo is a View in a `WindowManager` overlay (`PomoOverlayService.kt:147-199`, `DragTouch`). Compose is not available there, so this is a second small View implementation of the same pure layout (`domain/QuickMenu.kt`) that gives the same item list, order, labels, and positions. Differences:

- Items: Chat, Talk, Focus, Quiet, Hide today, Settings. "On top" is replaced by "Hide today" (the existing `ACTION_HIDE_TODAY`, `PomoOverlayService.kt:98`), because turning the floating Pomo off for good belongs in Settings and the notification, and a Hide that brings it back at midnight has a built-in way back.
- It opens in a second overlay window the size of the screen with the dim scrim, added next to the bubble, and removed on close. It is added with `FLAG_NOT_FOCUSABLE` off only while it shows, so Back closes it (the service already handles Back for the ask box, `:309-314`).
- Go items start `MainActivity` with the same intent extras as the chat route: Chat and Talk use `ChatRoute` (add `EXTRA_START_VOICE`), Settings uses the existing preferences action (`takeDeckRoute`, `MainActivity.kt:180`).
- Focus and Quiet write the same meta keys. The service reads them; no second state.
- A tucked (half hidden) floating Pomo pulls out first (the existing `pullOut`), then opens the menu. The arc rotation rule keeps every button inside the screen, since it can sit at the left or right edge.
- Privacy: the menu shows no usage numbers. State lines are only "Off", "Until 06:30" and the focus end time.

### 2.9 Risks and what is not verified

- Not verified: the arc geometry on a 360dp wide phone with the largest display size. The test in section 7 plants Pomo at 20 positions on 3 screen sizes to catch it before a person does.
- Long press and drag-to-choose on a Redmi with MIUI is not testable by `adb input` (MIUI blocks it, noted in memory); needs a hand test.
- Hold-to-open is a hidden gesture. The list fallback, the custom actions and the one line tip are what keep it from being the only way. A person can still open every item another way: Settings, the home quick buttons, the chat.

## 3. Live voice moves into the full chat

### 3.1 Where the mic lives

Full chat, thread view (`chat/ChatScreen.kt:136-148`). The input row has one trailing button, 48dp:

- Field empty: a mic glyph button (green fill).
- Field has text: Send (green fill), as today.

One primary at any time, never both. In the list view there is no mic. The quick menu Talk opens the last thread (or a new one) and arms the voice.

The side panel and the Pomo bubble get no mic. They stay type and tap. That is the point: voice in one place.

### 3.2 First use and consent

On the first tap of the mic (stored by `voice.live_seen`, wiped by Delete everything):

1. A card in the thread with three short lines and two buttons.
   - "Talk with Pomo"
   - "Your voice goes over the internet while you talk."
   - "Pomo is told only who it is. Never your usage, notes or goals."
   - Buttons: "Start" (green) and "Not now".
2. "Start" asks the microphone permission through `MainActivity.micPermission` (`MainActivity.kt:43`), then starts `VoiceSession`. Denied: Pomo's line `VoiceCopy.LIVE_NEEDS_MIC` (kept) and the mic stays, the text field still works.
3. After the first time, tapping the mic starts at once (the person tapped the mic, the line below is always visible).

The microphone is asked for only here. Remove `Primer.MIC` from onboarding (`OnboardingViewModel.kt:149,345`, `OnboardingScreens.kt:421`) and `onRequestMic` stays for chat. The product rule that a primer comes before every OS dialog is met by the card above, which comes before the dialog.

### 3.3 While voice is on

The input row is replaced by a voice bar (same 56dp height, nothing else moves):

- Left: a slow three dot indicator (not a level meter: the SDK exposes no output level, `voice/VoiceSession.kt:29-30`) that breathes while listening and holds while Pomo speaks. Driven by `FaceSignal.listening` and `FaceSignal.talking`.
- Middle: "Listening" or "Pomo is talking" at Body, and under it the privacy line at Small muted: "Your voice goes over the internet while this is on." The line is always there during a call, so the privacy truth is never behind a tap.
- Right: "Stop" as the one green pill. Tap, Back, closing the chat, a phone call, the screen turning off and `onPause` (`MainActivity.kt:167-168`, `vm.stopLive()`) all stop it. The microphone never stays open in the background.
- A blue "cloud" source chip sits at the end of every spoken Pomo turn in the thread, because live voice is cloud only (product rule: the chip shows the real source).

### 3.4 How voice turns show

- Pomo's spoken turns appear as normal Pomo bubbles in the thread, using the output transcript the session already receives (`voice/VoiceSession.kt:57`, `transcriptHandler`). A small "voice" tag in Small muted sits under each.
- The person's turns: today only the output transcript is configured (`:50`). Turning on the SDK's input transcript is the way to show them as your bubbles. This is not verified in this spec: the implementer checks whether `firebase-ai` 18.2.0 exposes an input transcription config. If it does, show it as a user bubble. If not, show a muted "You spoke" line, no text, and say so in the done note. Do not invent text.
- Voice turns are saved in the thread like typed ones, so a person can read them later. Delete chat and Delete all chats remove them (threads are rows in the chat tables, cleared by the existing wipe). Add one Small line under the mic card on first use: "Words from a voice chat are kept in this chat on this phone." Confirm this against the code before shipping the line (a learned rule: confirm a factual claim in copy against the code path).
- Tech rule check: "single turn only" is about the on-device prompt. A live voice session is multi-turn by design and cloud only. Keep history for the screen only, and keep the session prompt as it is (`LivePrompt`, Pomo's persona and nothing else).
- shortcut: no hard time limit in the SDK path read. Add a 10 minute auto stop with a line "Voice stopped after 10 minutes", and raise it only if people ask.

### 3.5 What is removed from other places

| Place | Change |
|---|---|
| `domain/SettingsMap.kt`, entry `live` ("Talk to Pomo") and `OLD_IDS` | Remove the entry. `SettingsMapTest` expects each old id once, so update the test and keep a comment that the row moved to chat. |
| `ui/settings/SettingsPages.kt:139` `SettingRow("live" ...)` and the More page `PomoMorePage` | Remove the row. |
| `HomeViewModel.kt:1210-1230` `setLive`, `micAnswered`, `liveNote` and `DeckState.live`, `deck.liveNote` | `setLive` stays as the function chat calls (through a small interface on `ChatViewModel`, no new feature). `liveNote` and `DeckState.live` come out of Deck state. |
| `domain/Voice.kt:22-27` `LIVE_TITLE`, `LIVE_ON`, `LIVE_OFF` | Reword for the chat card and bar (section 3.2 and 3.3). `LIVE_NEEDS_MIC`, `LIVE_CANT`, `LIVE_NOT_SET_UP` keep. |
| Onboarding mic primer | Removed (3.2). |
| Pomo face | `FaceSignal.listening` still drives the listening look. No change. |

Privacy summary copy (`domain/Deck.kt` `PrivacyCopy`, S1 owns): the "can use the internet" lines gain one short line "Your voice, while you talk with Pomo in chat." Wording is for the owner to confirm; not legal advice.

## 4. Settings at a glance

### 4.1 The direction given to the Settings chat is right

Confirmed against the tree: `ui/settings/SettingsScreen.kt:137-152` is six spacious rows (72dp minimum, name plus one status line, a chevron) and `SettingsMap.MAX_ROWS = 5` with a More page for rarer rows, one setting per row. This already answers the owner's clutter complaint.

### 4.2 Changes for that chat after it lands

1. Pomo page. With voice gone, `PomoMorePage` would hold only "What Pomo remembers". Do not keep a More page for one row. Rows become: Pomo's name, Where Pomo sits, Read answers aloud, Gentle check-ins, Daily nudges, What Pomo remembers. That is 6, one over the cap. So move Daily nudges and What Pomo remembers into More together (rare, and both open a list page). Top of the page is then four rows and a More row, with More's status line "Daily nudges, what Pomo remembers". Update `SettingsMap` `more = true` for `helpers` and remove it for nothing else.
2. A one line under the Pomo page title: "Hold Pomo on home for a quick menu." Small muted, not a row. Status for the section row reads "Called Pomo, on the right" and adds ", quiet until 06:30" when quiet is on.
3. Section list: add a one colour glyph, 24dp, to each of the six rows (`ui/Glyphs.kt` has the set to extend). A person finds Privacy by its glyph before reading. Keep a 72dp row and 24dp side padding. Keep the status line at Small. Do not add counts or badges.
4. Use 56dp as the minimum row height inside pages and 16dp inner padding, and 24dp page side padding (already). Help lines wrap, never truncate with an ellipsis (they are things a person must read). At font scale 1.3 a row grows; the card does not clip.
5. Back and Close: today the top row is a text "Back" or "Close" at Body muted (`SettingsScreen.kt:75-81`) at a 48dp target. Replace the text with a 48dp back glyph and keep the page title as the Title. Close on the list screen is the system Back.
6. Add to About and help: "Show setup again" (the checklist, section 1) next to "Show the intro again".
7. "Widgets and connections" reads as jargon to a new person. The glossary fixes the name, so leave it unless the owner wants "Widgets". The row status "1 connection" is clear enough.
8. Delete everything stays the last row on Privacy and data, as a quiet button, not red (red is Pomo's colour only).

### 4.3 Counts at the glance

Settings home: 6 rows. Any page: at most 5 rows plus More. Any deeper page: at most 7 rows. One setting per row, one line of help, at most one control per row (the status line is text, not a control).

## 5. Spacing, hierarchy and motion rules

Palette stays: bg #040507, cards #0C1017, tiles #141922, text #E8EAED, muted #8B95A5, green #05EC8C, red #D03535 (Pomo only), blue #3C82E6 (cloud chip).

Existing tokens (`ui/Tokens.kt`): `Space` S1 4, S2 8, S3 12, S4 16, S5 24, S6 32; `Radius` S 8, M 12, L 16, XL 28; `MinTouch` 48dp; `TouchGap` 8dp; `Type` Display 48, Title 24, Body 15, Small 13 (`docs/work/v16-s0-done.md`); `Motion` constants. Rules below use them; they add no new sp literal (the S0 grep guard fails any).

1. One primary action per screen. Table in `v16-simple-ui.md` 2.4 stands. New rows: Chat thread: the trailing mic or Send. Chat voice: Stop. Quick menu: none (all six are equal). Home: tapping an app.
2. Space: use S2 (8) between related things, S4 (16) inside cards and between rows of a list, S5 (24) between groups and as the side padding on Settings, Usage and Chat, S6 only above the first heading. S1 and S3 are for inside chips and glyph gaps. A screen may use at most three of the five steps in one view.
3. Corners: M (12) fields and rows, XL (28) cards and sheets and the quick menu buttons use full circles. L (16) is retired from new work. Do not add a fifth radius.
4. Max items per view without scrolling: 6 rows on Settings home, 5 rows plus More on a page, 3 apps plus 1 line on Usage first view, 2 chips under the bubble field, 1 card in the side panel, 6 buttons in the quick menu. More than that goes behind a labelled row ("More about this week", "More").
5. Hierarchy: one Title per screen. Body for everything a person reads. Small for help, chips and app names. SemiBold only for the button and the one thing to notice. No uppercase, no mono, no letter spacing.
6. Empty states: one Body line that says what will appear and one Small line that says how to fill it. No illustration. Examples: Chats, "No chats yet. Ask Pomo anything to start one." Limits, "No limits. Say 'limit Maps to 30 min' in a chat, or set one here." (Use a label from the person's own app list in the app, never a brand name in copy.) Hidden apps, "Nothing hidden."
7. Whitespace: a screen's content block is at most 520dp wide on large phones and tablets; side padding S5. The first element is at least S5 below the status bar. Do not fill empty space; a focused card in a large field of dead space reads as broken, so centre-align a single card vertically only on first-run screens.
8. Motion: the Pomo motion rules (`v15-pomo-motion.md` section 2) hold for the menu. Everything else uses `Tokens.Motion` (panel in 300, out 200, press 100). Every animation is off when animations are off.
9. Familiar first, never hidden without a way back: apps never move on their own; every item that leaves a screen (checklist, hidden apps, quiet) has a visible return (Settings row or status line); nothing blocks (Pause keeps Open anyway).
10. Copy: plain words, no em dashes, no arrows, no brand names. Glossary words only. New words this spec adds: Quiet, On top, Talk, Focus. Add them to `docs/design/v16-glossary.md` and to the `CopyLintTest` allow set.

## 6. Slices, owners and order

Constraints today: chat C1a owns `chat/*`, `widget/*`, `ui/WidgetCard.kt`. S1 owns `ui/settings/*`, `ui/Deck.kt`, `domain/Deck.kt`, `MainActivity.kt`. Slices touching those wait.

| Slice | What | Files (owner) | Can start | Depends on |
|---|---|---|---|---|
| G0 | Pure quick menu core: item list, order, labels, state lines, arc and list layout function, `Quiet.active`, `Quiet` storage helper, the glossary words. Unit tests. | new `domain/QuickMenu.kt`, `domain/Quiet.kt`, tests; `docs/design/v16-glossary.md` | now | none |
| G1 | Compose quick menu on home: the layout, dim, haptic, a11y actions, reduced motion, list fallback. Wire the long press to open it. | new `ui/QuickMenu.kt`; edit `ui/PomoBubble.kt` (`onLongPress`, `:345`), `ui/HomeScreen.kt` (`:316`, callback list) | now, with the Go callbacks as parameters (Chat and Settings pass existing callbacks) | G0 |
| G2 | Quiet gate in the speech queue and the producers of unasked lines; Settings status line. | `HomeViewModel.kt`, `domain/Speech.kt`, `agents/*`, `data/CheckIns.kt` (one gate each) | now | G0 |
| G3 | Floating Pomo version of the menu, `EXTRA_START_VOICE` on `ChatRoute`, reduced motion read. | `overlay/PomoOverlayService.kt`, new `overlay/QuickMenuView.kt`, `overlay/ChatRoute.kt` | now, but its Talk and Settings intents land only after S1 touches `MainActivity.kt` | G0 |
| G4 | Glance trims on files nobody else owns: bubble chips, checklist chip, side panel text link, search sub line. | `ui/PomoBubble.kt`, `ui/PeekPanel.kt`, `ui/AllApps.kt`, `ui/OnboardingScreens.kt` (ObChecklist) | now | G1 for `PomoBubble.kt` (same file, so after it) |
| G5 | Settings changes in 4.2 and removal of the live row and `liveNote`. | `ui/settings/*`, `domain/SettingsMap.kt`, `domain/Deck.kt`, `domain/Voice.kt` | after S1 lands | S1 |
| G6 | `MainActivity.kt` wiring: Talk route, Settings route from the menu, checklist call sites, drop `onRequestMic` from onboarding. | `MainActivity.kt`, `ui/OnboardingViewModel.kt` | after S1 (and after G5 so they do not fight) | S1 |
| G7 | Voice in chat: mic and Send swap, consent card, voice bar, transcripts, cloud line trim, chat list Delete move. | `chat/ChatScreen.kt`, `chat/ChatViewModel.kt`, `voice/VoiceSession.kt` | after C1a lands | C1a, G6 |
| G8 | Usage first view, Pause, Limits list, on the four sizes. This is S4 of `v16-simple-ui.md`; only the glance cuts in section 1 are added here. | `ui/UsageScreen.kt`, `ui/Pause.kt`, `ui/Insight.kt`, `domain/UsagePages.kt` | now (nobody owns them) | none |
| G9 | Widgets page, sheets, connections on tokens (the S5 pass). | `ui/Widget*.kt`, `ui/ConnectionsScreen.kt` | last | C1a and widget slices |
| G10 | Final QA: the checks in section 7 on emulator and, by hand, on the Redmi. | none | last | all |

Order: G0, then G1 G2 G3 G8 in parallel (disjoint files). Then, once S1 lands: G5, G6. Once C1a lands: G7. Then G4 (touches `PomoBubble.kt` after G1), G9, G10.

File ownership conflicts to watch: `ui/PomoBubble.kt` is touched by G1 then G4, never together. `MainActivity.kt` has one owner at a time (S1, then G6). `domain/Deck.kt` is S1's until it lands; the privacy line for voice (section 3.5) goes in after.

## 7. Tests and emulator checks

### 7.1 Unit tests (JVM, no device)

- `QuickMenuTest`: exactly six items on home and six on floating; order as in 2.1; labels from the glossary and none from the avoid list; state lines for Quiet (off, until 06:30), Focus (idle, ends 10:40), On top (on, off).
- `QuickMenuLayoutTest`: for Pomo at 20 positions (left and right edges, top, middle, bottom) on three window sizes (360x640, 411x891, 800x1280 dp) every button rect including label stays inside insets minus 8dp; the arc never overlaps touch rects; at font scale 1.3 the result is the list layout; the list always fits in 480dp of height.
- `QuietTest`: `Quiet.active` before and after 06:30, with a focus end earlier than 06:30, and with the key missing; an unasked line is dropped while quiet and a typed ask is not.
- `VoiceBarStateTest`: mic when empty, Send when text, voice bar while on, stops on pause; consent card shown once.
- `SettingsMapTest` updated: `live` gone, `helpers` and `memory` are `more`, the Pomo page has at most 5 rows, every page at most 5 plus More, every help line is 90 characters or fewer.
- `CopyLintTest`: new strings in the quick menu and voice copy scanned for the avoid list, em dashes and arrows.
- `TypeScaleTest` still passes with no new `.sp` literal. `DeleteAllTest` plants `pomo.quiet_until` and `voice.live_seen`.
- Tests count: read it from the newest done note (673 at S3), not from this file.

### 7.2 Emulator checks (qa_pomo, then a small and a large profile)

Run each adb call as a child process with a hard timeout; one bounded wait then one capture per screenshot; if a screen is still loading, stop and report. Keep every image read at 1600 px or less on the longest side.

1. Long press Pomo on the right edge and the left edge, near the top, in the middle, near the bottom. All six buttons visible, none clipped. Lift over a button chooses it. Lift on Pomo keeps the menu. Tap outside closes. Back closes.
2. Font scale 1.3: the menu shows as a list; no label clipped or cut. Set the scale back to 1.0 after (the last round left it changed and the activity recreated).
3. Animations off (all three scales at 0): menu appears without movement; state flips jump.
4. TalkBack on: Pomo reads "Open quick menu" in its actions; each of the six custom actions works with no long press; focus order is Chat to Settings; Back returns focus to Pomo.
5. Quiet: turn on from the menu, confirm Settings, Pomo shows "Quiet until 06:30", no unasked line appears, a typed ask still answers, tap Quiet again to end it.
6. Focus: start a round, the clock app has a 25 minute timer, Pomo says its line.
7. On top: turn on, grant overlay permission through the existing flow, floating Pomo shows; turn off from the menu and from Settings; both agree.
8. Floating Pomo over another app (needs a second app in front; S3 could not see this on the emulator): long press, menu opens inside the screen, Chat and Settings open the launcher at the right screen, Hide today hides it until midnight.
9. Chat voice: mic shows when empty and Send when text; first tap shows the consent card; deny the permission, the line shows and typing still works; allow, the bar shows with the privacy line; Stop and Back and leaving the chat all stop the microphone (check with `dumpsys` for the record audio op or `adb shell dumpsys audio`). Needs a configured cloud project; if it is not set up, the check ends at the `LIVE_NOT_SET_UP` line and the done note says voice was not run end to end.
10. Settings: six rows, glyphs, no row clipped at 1.3, Pomo page has four rows and More, no Talk row, the Pomo status line.
11. Usage, Pause, Limits at font scale 1.3 after G8: no text under 13sp, Open anyway always visible and 56dp.
12. First run (clear data on the emulator, not the Redmi): onboarding has no microphone primer, the checklist is a chip, the first long press tip shows once.

### 7.3 Hand checks that cannot be automated

- Redmi: MIUI blocks injected taps, so the long press and drag to choose need a hand test. Install over the existing app with `adb install -r`, never uninstall, and confirm the usage database keeps its events (the earlier rounds recorded this each time).
- Voice quality, latency and the transcript of the person's side.
- Whether the arc feels easy with one thumb on a large phone. If not, the list layout becomes the default for everyone; the code is the same component.

## 8. What I did not verify

- No rendered screen was seen; all glance counts are from code.
- The input transcript for the person's voice turns (3.4).
- That `ui/settings/SettingsPages.kt` matches this spec past line 150.
- That the glyph set in `ui/Glyphs.kt` has the six menu and six section glyphs; some will need drawing as one colour paths.
- That timer start through the clock app works on every phone with no clock app installed (the tool returns a note today; the Focus item shows that line).
