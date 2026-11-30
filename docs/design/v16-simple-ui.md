# v1.6 simple UI spec

Spec only. No app code, no build, no commit of app code. Written 2026-11-30 for work item it_b51b0cda.

## 0. How this was made, and what it is not

- Read: `ui/Tokens.kt`, `ui/Type.kt`, `ui/Theme.kt`, `ui/Deck.kt` (all of it), and the Text, size, weight and click lines of every screen file named below. File:line numbers are from the tree at commit f799cc0.
- Counts in section 1 are code counts (Text calls, click handlers, switches) plus what a person sees on the default state. They are not rendered captures. Nothing was run on a device or emulator. Before screenshots are slice S0 below.
- Design reference: the local copies of `impeccable` and `design-everyday-things` in `.kiro/skills/`, and the 12 rules in `docs/work/design-skill-done.md` (section 7 maps them). Read as text only. The impeccable launcher was never run (it downloads a binary). Read in full: `SKILL.md`, `reference/android.md` (type roles, 48dp, Back, font scale), start of `reference/distill.md`. Not read: `typeset`, `clarify`, `layout`, `audit.native`. Also used: `.kiro/skills/onboarding-architect` (one concept per screen, teach in context, a primer before an OS dialog) and `docs/research/v14-design-refs.md` (48dp touch, 8dp gaps, calm technology).
- No brand names in copy. No em dashes or arrows in this file or in the proposed copy.
- Not a legal or accessibility certification. Contrast of Muted on Surface1 was not measured. Slice S7 must measure it.

## 1. Audit

### 1.1 What is wrong in one list

1. About 20 different text sizes are in use (10.5, 11, 11.5, 12, 13, 13.5, 14, 15, 16, 17, 18, 19, 20, 21, 22, 24, 26, 28, 30, 36, 40, 44, 48, 82). Counted from every `.sp` in the tree.
2. Three font families (Instrument Serif x21 uses, JetBrains Mono x35, Mona Sans x14 explicit) and five weights (Light 1, Normal 5, Medium 31, SemiBold 17, Bold 10).
3. `ui/Theme.kt:1-21` sets only colours and plate size. No default font is set, so every `Text` without `fontFamily` (most of Deck, Pause, Usage) is the system font while others are Mona Sans. The app mixes up to four faces.
4. Text below 12sp, against the product rule that nothing a person must read goes under 12: `PomoBubble.kt:401` and `:519` (10.5 bold mono chip), `AllApps.kt:192` (11.5), `Deck.kt:132` and `Insight.kt:63` (11 uppercase, letter spaced 1.5), `Deck.kt:212`, `:420` (11).
5. Small letter-spaced uppercase mono labels as section headings (`Deck.kt:131`, `UsageScreen.kt:63`, `Insight.kt:63`, `Pause.kt:52`). They read as noise, not as headings.
6. `ui/Tokens.kt` defines six sizes (`Tokens.kt:21-24`) and its header says no screen reads it. That is stale: widgets, connections, McpSetup and onboarding use it. Home, Deck, Usage, Pause, bubble and chat do not.
7. Settings are split by who built them, not by what a person wants. Examples: app limits sit at the bottom of the Helpers tab (`Deck.kt:219`); four real switches (speak, live voice, check-ins, floating Pomo) sit inside the Privacy tab (`Deck.kt:572` calls `PomoSwitchesSection`, defined `:474`); the Pomo name and Replay intro sit in Look (`Deck.kt:360-362`).
8. Jargon in labels: Deck, Helpers, Haunting, Dodges, Insights, Usage events, Usage access, Working on, Live voice, Quiet check-ins, inference chip, "cloud summary".
9. Four rounded-corner sizes in Deck alone (12, 14, 20, 24 dp: `Deck.kt:141`, `:169`, `:585`, `:580`) plus pill 99. Tokens define 8, 12, 16, 28.

### 1.2 Screen by screen

Count column: A = things to tap or switch (visible, default state), T = text blocks (headings, lines, help), S = distinct text sizes in the file, W = weights.

| Screen | File:line | A | T | S | W | Cut, merge or move |
|---|---|---|---|---|---|---|
| Home | `ui/HomeScreen.kt:352` clock 82 serif, `:357` date 12 mono uppercase, `:460` app name 12 medium at 82% opacity, `:294` quick buttons (Search, Ask, Deck), `:295` dock | 3 quick buttons + dock + tiles | 2 + names | 3 | 2 | Keep. Clock to the new Display size. Date to Small, sentence case, not uppercase mono. App names to Small (13) at full colour. Rename the Deck button to Settings (`LayoutStore.kt:12-17` ids stay). |
| Edit mode | `home/EditMode.kt:120-137` quick buttons at 13 medium; `:427-444` bottom bar: Undo text, Add a widget, Done; `:459-461` coach card 14 | 3 in bar + 3 toggles | 2 | 3 (13, 14, 14 semibold) | 3 | One primary: Done (green pill, already `:443`). Undo and Add a widget become quiet text at Body 15. Coach card shows once, then never (`HomeScreen.kt:201` already clears on done). |
| Search and All apps | `ui/AllApps.kt:122` hint 15, `:137` Close 14 semibold, `:181-184` plus button 17 bold, `:191-192` section title 13 bold and sub 11.5, `:199-207` result card (title 15 bold, detail 13, button 13.5 bold) | field, Close, plus per row, result button | 4 to 6 | 6 (11.5, 13, 13.5, 14, 15, 17) | 3 | Six sizes to two (15, 13). Drop the section sub line (`:192`). Result card: title, one detail line, one button. Bold weights to SemiBold. |
| Pomo bubble (home) | `ui/PomoBubble.kt:401` chip 10.5 mono bold, `:406-407` line 15 semibold, `:410-411` buttons, `:421` "What do you need?", `:426` hint 14, `:429` input 14 medium, `:436` chip row (up to 6 chips) | input, up to 6 chips, 1 to 3 buttons | 4 | 6 (10.5, 13, 13.5, 14, 15, 20) | 3 | Chips: show at most 3, the rest one tap away under "More". Source chip to Small 13 regular (it must stay: product rule says the chip shows the real source). The line is Body 15 semibold only when it asks something, else regular. One primary button per line. |
| Pomo bubble chat state | `PomoBubble.kt:468-537`: question 13 medium, answer 15 semibold, hint `:487`, chips `:497`, source chip `:519`, buttons 13.5 bold | input + chips + buttons | 4 + turns | same as above | | Same as above. Answers regular weight, so only questions and buttons are heavy. |
| Chat | `chat/ChatScreen.kt:56-57` two styles (Body 15, Small 13). `:83` title 20 semibold, `:84` Close, `:87` New chat, `:96` Delete per row, `:117` back, `:125-126` cloud switch with two lines, `:140` input, `:149` Send, `:167` chip 11, `:199` card text 14 | 4 in list view, 3 in thread + switch | 3 to 5 | 6 (11, 13, 14, 15, 18, 20, 21) | 2 | Closest to the target already. Change: Delete leaves each row and moves behind a long press or the thread menu. Cloud switch: one line "Use the internet for this chat", help on tap of an info row, not always shown. Chip 11 to 13. Close and New chat: New chat is primary, Close is the system back. |
| Side panel (peek) | `ui/PeekPanel.kt:87-90` styles 16 medium, 14, 14 medium, 12; `:157-159` Open full chat row; `:173` line; `:175` close; `:191-197` answer; `:223-235` card title, body, primary and secondary button; `:248-261` ask field and Send | field, Send, Open full chat, close, up to 3 cards x 2 buttons (`Tokens.kt:MaxCards = 3`) | up to 9 | 3 (16, 14, 12) | 2 | Already close. Cap at 1 card plus the ask field (3 cards of 2 buttons is 6 more things to decide). Chip 12 to 13. "Open full chat" becomes the quiet text under the field. |
| Widgets page and sheets | `ui/WidgetsPage.kt:113`, `:226` hints; `:241-242` notice with button; `ui/WidgetSheets.kt:77-80` title and body, `:88` primary, `:125-136` template list with three caption lines, `:178` frame chips | 1 to 3 per sheet | up to 6 per sheet | 4 (12, 14, 16, 22 via Tokens) | 2 | Already uses Tokens. Fold the three captions on the template sheet (`:129`, `:133`, `:136`) into one. Keep one primary per sheet (PrimaryButton). Title 22 to Title 24 via new scale. |
| Connections | `ui/ConnectionsScreen.kt:138-143` each row shows label, host, "key saved" or "no key", and "Server" or "API"; `:175` Add connection; `:231-233` key place chips; `:247` What is this? | rows x (1 + delete), Add, chips | 4 per row | 4 | 2 | Row: name plus one muted line (host, with "needs a key" only when it does). Drop the Server or API tag from the row (shown in the editor). Key place chips become a single choice list under "Where the key goes". |
| Tool servers | `ui/McpSetup.kt:125-130` per tool: name, description, "Asks first", On or Off | 1 per tool | 3 per tool | 3 | 2 | Description to one line. "Asks first" becomes a small lock mark with the same words in TalkBack. |
| Usage (Your screen time) | `ui/UsageScreen.kt:63` labels 12 mono uppercase, `:74-78` Pomo card (red POMO label, line serif 17, chip), `:111-117` header and subtitle, `:158` and `:186` big numbers 44 serif, `:167-174` bars and three lines, `:196-254` week, night, bursts, long sessions, pickups sections, `:267-294` per app detail | Close, day bars, per app rows, limit controls | about 46 Text calls | 11 (12, 13, 14, 15, 16, 17, 24, 36, 40, 44, 48) | 4 | Largest cut. Default view: Pomo line, today's total, 3 top apps. Everything from `:196` down (week bars, nights, bursts, long sessions, pickups) goes behind one "More about this week" row. The red POMO label (`:74`) goes: red is Pomo's face, the face is shown in the line. Sizes 11 to 2. |
| Limits pause screen | `ui/Pause.kt:52` POMO label 12 mono red, `:54` headline 30 serif, `:58` line 20 serif, `:59` chip 12 mono, `:62` usage line 13 mono, `:64-66` Open anyway 18 semibold, `:68` Not now 15 | 2 | 5 | 8 (12, 13, 15, 18, 20, 26, 30, 36) | 3 | Keep Open anyway as the always visible 56dp green pill. Cut the POMO label (`:52`) and the usage line (`:62`, already in the headline). Headline Title, Pomo's line Body, source chip Small. Not now stays a quiet text button. |
| Limits list | `ui/Insight.kt:46` button 13 semibold, `:54` step glyph 22, `:63` label 11 uppercase, `:92` "App limits", `:95-96` empty text, `:102-113` per row: name, minutes, minus, plus, Remove, switch | 5 per row | 3 per row | 8 (11, 12, 13, 14, 15, 18, 22) | 3 | Row: name, "30 min a day", one switch. Minus and plus open on tap of the row, Remove inside the same row editor. Row actions 5 to 1. |
| Deck: Helpers | `ui/Deck.kt:194-221`; builder `:249-322`; tasks `:226-246` | tasks x 4 chips, helpers x (switch + Remove), New helper, limits | many | | | Becomes Settings, section Pomo (Helpers) and Focus and limits (limits, goals). See section 3. |
| Deck: Look | `Deck.kt:351-423` | 20 controls, 6 text blocks | | | | Split into Home, Focus and limits, Pomo, About. See section 3. |
| Deck: Memory | `Deck.kt:426-470` | 1 switch + a row per memory | per memory 2 lines | | | Under Pomo, one tap deeper. |
| Deck: Privacy | `Deck.kt:516-607` | 4 switches, 3 links, Delete | about 40 text blocks on one scroll (8 uppercase labels, 6 on-phone lines `domain/Deck.kt:65-70`, one 110 word cloud paragraph `domain/Deck.kt:72-77`, 4 widget lines `:80-83`, 6 count rows, 4 switch helps) | 6 | 3 | Three jobs in one page. Real switches move out to Pomo. The long paragraph becomes three short lines. Rest stays as read-only "Where your data lives". |
| Onboarding | `ui/OnboardingScreen.kt:80-226`, `ui/OnboardingScreens.kt` 9 steps (`ObStep`: HELLO, NAME, HELP, LOOK, APPS, ANSWER, HAUNT, ASK, HOME); title `OnboardingScreen.kt:151` serif Title; body `:154`; ObButton `:171-180`; ObChip `:220-226` | 1 primary + chips per step | 2 to 4 | 8 (Tokens plus 16, 20, 28, 30) | 3 | Already one primary per step and dot navigation. Keep the flow. Swap serif title for Title in Mona Sans, make hard-coded 16, 20, 28, 30 (`OnboardingScreens.kt:112`, `:136`, `:143`, `:403`) use the scale. Setup checklist `:484-503` stays. |

### 1.3 Biggest wins by effect on a normal person

1. Settings regrouped (section 3). Today a person must know which of four tabs holds a thing.
2. Usage screen reduced to one screen of three things (largest text load in the app).
3. Four sizes and two weights everywhere, one family.
4. Pomo bubble and side panel capped at one decision at a time.
5. Plain labels (section 4).

## 2. New type, spacing, corners and calmer parts

Palette unchanged: bg #040507, cards #0C1017, tiles #141922, text #E8EAED, muted #8B95A5, green #05EC8C, red #D03535 (Pomo only), blue #3C82E6 (cloud chip). One colour glyph icons unchanged.

### 2.1 Font

Keep Mona Sans (already shipped, `res/font/mona_sans.ttf`, SIL Open Font License, listed in NOTICE) for all text. Retire Instrument Serif and JetBrains Mono from screens.

Why: one open-licence variable family already in the APK gives the two weights we need and reads cleanly at 13sp. A serif display face and a letter-spaced monospace make small text harder to read, and the app currently mixes them with the system font. The alternative, the plain system font, would drop 3 font files, but it changes per phone brand and the product feel with it. Keep Mona Sans, and set it as the one default in `Theme.kt` so no `Text` falls back to the system font.

Shortcut: the two removed font files can stay in `res/font` for one release in case a screen is missed, then be deleted. Not verified: APK size saving, and whether Mona Sans variable weights render correctly on API 26 (it already does in Sans today on the Redmi, per earlier work, but I did not recheck).

### 2.2 Type scale (4 sizes, 2 weights)

| Name | Size | Weight | Line height | Used for |
|---|---|---|---|---|
| Display | 48 | Regular | 52 | The clock, the big screen-time number. Nothing else. |
| Title | 24 | SemiBold | 30 | Screen titles, sheet titles, the Pause headline, Pomo's line on Pause. |
| Body | 15 | Regular, SemiBold for buttons and the one thing to notice | 22 | All readable text, buttons, rows, input. |
| Small | 13 | Regular | 18 | Help lines, source chip, app names, captions, chips. Never below 13. |

Rules: no uppercase, no letter spacing, no mono. Muted colour for Small only. Buttons are Body SemiBold. Chips are Small SemiBold. Home app name goes from 12 to 13 at full text colour.

Token change: replace `Tokens.Type` (`Tokens.kt:21-25`, six sizes) with these four, keep the `TextSize` class. Old names map: TITLE 22 to Title, CARD_TITLE 16 to Body SemiBold, BODY 14 to Body, LABEL 14 medium to Body SemiBold, CAPTION 12 to Small, MICRO 11 to Small.

### 2.3 Spacing and corners

- Space: 4, 8, 16, 24 (drop 12 and 32 as general steps; 12 stays only inside chips). `Tokens.Space` S1, S2, S4, S5 become the set; S3 and S6 removed after migration.
- Corners: 12 for fields and rows, 20 for cards and sheets, full pill for buttons and chips. `Radius.S 8`, `L 16`, `XL 28` removed. Replaces the 12, 14, 20, 24 mix in Deck.
- Touch: 48dp minimum, 8dp apart (already `Tokens.MinTouch`, `TouchGap`).
- Page side padding 24dp on Settings, Usage and Chat. Card inner padding 16dp.

### 2.4 One primary action per screen

| Screen | The one primary |
|---|---|
| Home | Tap an app (no button) |
| Edit mode | Done |
| Search | The search field |
| Pomo bubble | The ask field, or the one green button on a line |
| Chat | Send |
| Side panel | The ask field |
| Widget sheets | Place it, Done, Send (one per sheet) |
| Connections | Add connection |
| Usage | None (read only). Back is the only control. |
| Pause | Open anyway |
| Settings home | None. A list. |
| Settings page | None, except Delete everything is the only red-free, quiet-but-last button |
| Onboarding | Continue (ObButton) |

### 2.5 Calmer chips and cards

- Chip: Small SemiBold, 36dp tall inside a 48dp touch area, selected is green fill with Bg text, unselected is Surface2 fill with no border (drop the 1dp Separator border, `Deck.kt:151-153`).
- Card: Surface1, corner 20, no border, 16 padding. Dividers (`Rule`, `Deck.kt:189`) only inside a card between rows.
- Switch rows: label at Body, help at Small under it, switch right. Help shows one line, longer text behind the row's tap.
- Max visible per card: 1 title, 1 line of help, 1 control.
- Source chip (on phone, cloud) stays on every answer, green and blue as today, Small.

## 3. Settings: from four tabs to six sections

Name change: the button and page called Deck become Settings in all visible text. Code names (`Essential.DECK`, `DeckState`, `Privacy`) stay.

Shape: Settings home is a plain list of six rows. Each row has a name and a one-line status. Tapping opens one page. A page has at most 7 rows. A row that needs more (memory list, helpers list, hidden apps) opens one deeper page. Back always goes up one.

| # | Section | One-line status on the list |
|---|---|---|
| 1 | Home | "4 apps per row, plain icons" |
| 2 | Pomo | "Called Pomo, on the right" |
| 3 | Focus and limits | "2 limits, 1 app running away" |
| 4 | Widgets and connections | "1 connection" |
| 5 | Privacy and data | "Stays on this phone" or "Short summary shared" |
| 6 | About and help | "Version 1.6" |

### 3.1 Every existing setting, mapped (nothing dropped)

Old location is `ui/Deck.kt` line unless stated. "Tab" is the old Deck tab.

| Old setting (old label) | Old location | New section | New label | One-line help |
|---|---|---|---|---|
| Make PomoDeck the home app ("Home app / Make it home") | `:355` | Home | Use as my home screen | Your phone asks you first. You can switch back in its settings. |
| Icon style: One colour or Original | `:366` | Home | Icons | Plain (one colour) or as each app made them. |
| Columns 4 or 5 | `:373` | Home | Apps per row | 4 or 5. |
| Hidden apps, Unhide | `:402-408` | Home | Hidden apps | Hold an app, tap More, then Hide. They always show here. (opens a list) |
| Backup, Save to a file, Restore from a file | `:410-421` | Home | Save or restore your home | Keeps app order, favourites, look and simple widgets. Never usage, chats or keys. |
| Pomo name field | `:360` | Pomo | Pomo's name | Pomo answers to this. Stays on this phone. |
| Pomo sits on the Right or Left | `:380` | Pomo | Pomo stays on the | Left or right of home. |
| Show Pomo over other apps (overlay) | `:497-509` | Pomo | Pomo on top of other apps | A small Pomo floats over other apps. Hide it from its notification. |
| Speak replies | `:480` | Pomo | Read answers aloud | Uses this phone's voice. Nothing leaves the phone. |
| Live voice | `:485` | Pomo | Talk to Pomo | Your voice goes over the internet while you talk. Asks for the microphone. |
| Quiet check-ins | `:491` | Pomo | Gentle check-ins | Pomo may leave one line when you open home. Needs screen time access. |
| Let Pomo learn from my week (Memory tab) | `:430` | Pomo | Let Pomo learn from my week | Off means Pomo stops learning and ignores what it learned. |
| What I remember (About you, Your goals, What works; edit, forget) | `:434-452`, editor `:458-470` | Pomo | What Pomo remembers | Tap a line to change or forget it. (opens a list) |
| Your helpers (switch, Remove), New helper builder (time, days, action, line or app) | `:204-215`, `:249-322` | Pomo | Daily nudges | A nudge makes Pomo say a line, show a card or ask at a time you pick. It never locks anything. (opens a list) |
| Working on (tasks: Do it, Skip, Pause, Resume, Stop) | `:201-203`, `:226-246` | Focus and limits | Goals Pomo is helping with | Type a goal in search to start one. (opens a list) |
| App limits (list, minus, plus, switch, Remove) via `LimitsSection` | `:219`, `ui/Insight.kt:76-127` | Focus and limits | App time limits | When you open a limited app from home, Pomo asks first. Open anyway is always there. (opens a list) |
| Your screen time page | `ui/UsageScreen.kt` (opened from limits) | Focus and limits | Your screen time | Today, and more about this week. |
| Haunting status and Turn off all haunting | `:398-400`, `:402` area | Focus and limits | Apps that run away | Resting apps run from your finger. Three quick taps open one. |
| Turn off all haunting | `:401` | Focus and limits | Stop all running away | Apps stay put. |
| Apps you stopped using: Fade or Leave | `:387` | Focus and limits | Apps you stopped using | Fade them, or leave them as they are. |
| Halloween ghost style | `:394` | Focus and limits | Spooky look for unused apps | Faded apps drift and show an outline. Off keeps them plain. |
| Usage access (Manage or Turn on) | `:560-565` | Privacy and data | Screen time access | Lets Pomo count app time on this phone. Needed for limits and check-ins. |
| Usage summary switch and See what is sent | `:550-558` | Privacy and data | Share a short summary | Only on a phone with no on-phone model. You can read the exact words first. |
| Widget connections (Manage) | `:566-571` | Widgets and connections | Connections | Services your widgets read from. Keys stay on this phone. (opens `ConnectionsDialog`) |
| Tool servers On or Off per tool | `ui/McpSetup.kt:125-130` | Widgets and connections | Tools a connection can use | Turn each tool on or off. Ones that change things ask first. |
| Widget privacy lines (4) | `:535-541`, `domain/Deck.kt:80-83` | Widgets and connections | What widgets send | Shown as 4 short lines under Connections. |
| Stays on this phone (6 lines) | `:521-527`, `domain/Deck.kt:65-70` | Privacy and data | Stays on this phone | Same 6 lines. |
| May use the cloud paragraph | `:529-534`, `domain/Deck.kt:72-77` | Privacy and data | Can use the internet | Split into 3 short lines (section 4.3). |
| What is stored now (6 counts) | `:543-549`, `domain/Deck.kt:88-90` | Privacy and data | What is saved now | Plain names (section 4.2). |
| Delete everything on this phone, confirm | `:573-574`, `:593-605` | Privacy and data | Delete everything | Removes everything listed below. Cannot be undone. Last row, quiet button. |
| Replay intro | `:362-364` | About and help | Show the intro again | Walks through setup again. Nothing is changed unless you choose. |
| Per chat: Use cloud for this chat | `chat/ChatScreen.kt:125-126` | stays in chat | Use the internet for this chat | Per chat, starts off. Not a settings row. |
| Edit home: quick buttons shown or hidden, Add a widget | `home/EditMode.kt:120-137`, `:437` | stays in edit mode | unchanged | Not settings. |
| New: version and licences | `NOTICE` at repo root exists | About and help | Version and licences | Version number and the open licences of fonts and models. A new row, needs a small page. |

Count: 27 old settings or controls mapped, 1 new row (version and licences). The two per-context items stay where they are used.

### 3.2 What each section page contains (max 7 rows)

1. Home: Use as my home screen, Icons, Apps per row, Hidden apps, Save or restore your home. (5)
2. Pomo: Pomo's name, Pomo stays on the, Pomo on top of other apps, Read answers aloud, Talk to Pomo, Gentle check-ins, Let Pomo learn from my week; below the 7, two link rows Daily nudges and What Pomo remembers. That is 9. To keep to 7, merge: "Pomo stays on the" and "Pomo on top of other apps" share one row "Where Pomo sits" with a Left or Right chip and a switch "Also on top of other apps" inside the row page. Final: Name, Where Pomo sits, Read answers aloud, Talk to Pomo, Gentle check-ins, Daily nudges, What Pomo remembers (7). "Let Pomo learn" is the first row inside What Pomo remembers.
3. Focus and limits: Goals Pomo is helping with, App time limits, Your screen time, Apps that run away (page holds Stop all running away, Apps you stopped using, Spooky look). (4)
4. Widgets and connections: Connections, Tools a connection can use, What widgets send. (3)
5. Privacy and data: Stays on this phone, Can use the internet, Screen time access, Share a short summary, What is saved now, Delete everything. (6)
6. About and help: Show the intro again, Version and licences. (2)

### 3.3 Where it is built

- New `ui/settings/SettingsScreen.kt` (list), `ui/settings/SettingsPages.kt` (six pages and sub-pages), `domain/SettingsMap.kt` (the table above as data: id, section, label, help). Functions already in `Deck.kt` are moved, not rewritten: `Builder`, `TaskCard`, `MemoryPage` editor, `PomoSwitchesSection`, `PrivacyPage` dialogs. The `ViewModel` calls (`vm.setLook`, `vm.setSpeak`, `vm.setLive`, `vm.setCheckins`, `vm.setOverlay`, `vm.setLearn`, `vm.setCloudSummary`, `vm.deleteAll`, `vm.turnOffHaunting`, `vm.unhide`, `vm.onPickExport`, `vm.onPickImport`, `vm.requestHome`, `vm.setPomoName`, `vm.openUsageAccess`, `vm.cloudSummaryPreview`) stay unchanged. No storage keys change, so no migration.
- `MainActivity.kt` and `HomeScreen.kt:120` (`onOpenDeck`) keep the callback name; the label only changes.

## 4. Copy pass

Rules: plain words, short, no jargon, no em dash, no arrow, no brand names, say what happens.

### 4.1 Names

| Today | New |
|---|---|
| Deck | Settings |
| Helpers, New helper, Add helper | Daily nudges, New nudge, Add nudge |
| Working on | Goals Pomo is helping with |
| Haunting, haunted apps | Apps that run away |
| Turn off all haunting | Stop all running away |
| Halloween ghost style | Spooky look for unused apps |
| Apps you stopped using (Fade, Leave) | Apps you stopped using (Fade, Leave them) |
| Icon style: One colour, Original | Icons: Plain, As the app made them |
| Columns | Apps per row |
| Pomo sits on the | Pomo stays on the |
| Home app, Make it home | Use as my home screen |
| Backup, Save to a file, Restore from a file | Save or restore your home, Save, Restore |
| Usage access | Screen time access |
| Usage insight, Usage page title | Your screen time |
| Quiet check-ins | Gentle check-ins |
| Live voice | Talk to Pomo |
| Speak replies | Read answers aloud |
| Show Pomo over other apps | Pomo on top of other apps |
| Let Pomo use the cloud with a short summary of my usage | Share a short summary |
| See what is sent | Read what is sent |
| Memories, Usage events, Insights, Dodges, Haunted apps, Helpers (counts, `domain/Deck.kt:88-90`) | Things Pomo remembers, App opens saved, Notes about your week, Suggestions you skipped, Apps that run away, Daily nudges |
| Delete everything on this phone | Delete everything |
| Limit Maps to 30 min a day (`LimitGate.kt:34`) | Maps: 30 min a day |
| Use cloud for this chat | Use the internet for this chat |
| Cloud (word in help lines) | the internet |
| Inference chip: on phone, cloud | on phone, internet (the chip colours stay; the product rule says the chip shows the real source, so the word changes only if the owner agrees. Default: leave "cloud" on the chip, use "the internet" in sentences.) |

### 4.2 Help lines (Small, max 90 characters, one line)

Written in the table in 3.1. Rules used: start with what it does, not what it is. No "Off." or "On." prefixes (the switch shows that). Keep the exact promise only where the product rule needs it (stays on the phone, asks first, Open anyway always there).

Examples to replace now (`domain/Voice.kt:18-19`, `:22-23`, `:29-30`):
- Speak on: "Uses this phone's voice. Nothing leaves the phone." Off line removed.
- Talk to Pomo: "Your voice goes over the internet while you talk. Pomo never gets your usage, notes or goal."
- Gentle check-ins: "A few times a day Pomo looks at your usage on this phone and may leave one line for when you open home." The rest (`:29` is 62 words) moves to the row's page.

### 4.3 The long cloud paragraph (`domain/Deck.kt:72-77`, about 110 words)

Replace with three lines on the Privacy page, each one switchable detail under a row:
1. "Your goal text, when Pomo writes a line for home. A typed question only when you tap Send."
2. "In a chat with the internet switch on, your message and your last two typed lines."
3. "A short usage summary only if you turned it on, and only on a phone with no on-phone model. You can read it first."

Then "Never your notes or app list" as the closing line. Facts checked against the current text only; the code path that sends them was not re-verified here, so the writer of S1 must check each line against the sender before shipping (per the rule not to claim behaviour from memory).

### 4.4 Other screens

- Pause (`Pause.kt:54`): "Instagram, 42 min today" is fine. Remove "POMO" label. Buttons: Open anyway, Not now (unchanged).
- Usage subtitle (`UsageScreen.kt:117`): "Worked out on this phone. Sent only if you turn on the usage summary." becomes "Counted on this phone."
- Empty states: "Nothing yet today." "Nothing here yet." are fine; remove "Not enough yet." (`:251`) and say "Check back in a few days."
- Connections row: "key saved" becomes the absence of a note; "no key" becomes "Needs a key".
- Edit mode coach (`HomeScreen.kt:201`): "Hold an app to move it. Tap Add a widget to draw one." Keep.
- Onboarding copy (`domain/OnboardingCopy.kt`) is already plain. Change only "Deck" to "Settings" (`NAME_BODY`, `HOME_SKIPPED_NOTE`) and "haunted" lines to "run away" (`HAUNT_TITLE` fine, `HAUNT_AFTER` becomes "That is what running away means. You choose which apps do it.").
- Check `domain/PageFacts.kt`, `LiveLines.kt`, `Speech.kt` fact lines for "haunt", "dodge", "Deck" words in S6 with a grep (list in the test below).

## 5. Slices, owners, order, tests, hours

Shared files: `ui/HomeScreen.kt`, `home/EditMode.kt`, `HomeViewModel.kt`, `MainActivity.kt`. Only one slice may touch each at a time, in this order.

| Slice | What | Owns (files) | Touches shared | Needs first | Hours |
|---|---|---|---|---|---|
| S0 | Before screenshots, new scale in tokens, one default font | `ui/Tokens.kt`, `ui/Type.kt`, `ui/Theme.kt`, tests `TypeScaleTest` | none | none | 4 |
| S1 | Settings shell, six sections, move every row, new copy | new `ui/settings/*`, `domain/SettingsMap.kt`, `ui/Deck.kt` (becomes thin, then deleted), `domain/Deck.kt` copy, `domain/Voice.kt`, `overlay/OverlayMath.kt` copy, `domain/CloudSummary.kt` copy | `MainActivity.kt` (one route name), done after S2 so the button label lands once | S0 | 14 |
| S2 | Home, edit mode, search, tile names, quick button label | `ui/HomeScreen.kt`, `home/EditMode.kt`, `ui/AllApps.kt` | `HomeViewModel.kt` none | S0 | 6 |
| S3 | Pomo bubble, chat, side panel | `ui/PomoBubble.kt`, `chat/ChatScreen.kt`, `chat/Cards.kt`, `ui/PeekPanel.kt`, `chat/PeekCards.kt` | none | S0 | 8 |
| S4 | Usage, limits list, Pause | `ui/UsageScreen.kt`, `ui/UsageCharts.kt`, `ui/Insight.kt`, `ui/Pause.kt`, `domain/LimitGate.kt` copy | none | S0 (S1 for the Settings link) | 8 |
| S5 | Widgets and connections token swap | `ui/WidgetsPage.kt`, `ui/WidgetSheets.kt`, `ui/WidgetUi.kt`, `ui/ConnectionsScreen.kt`, `ui/McpSetup.kt` | none | S0 | 4 |
| S6 | Onboarding type and copy | `ui/OnboardingScreen.kt`, `ui/OnboardingScreens.kt`, `domain/OnboardingCopy.kt` | none | S0, S1 (for the word Settings) | 4 |
| S7 | QA, contrast, before and after sheet, release note | `docs/work/v16-qa.md` | none | all | 4 |

Total about 52 hours. Order: S0, then S2 (home files), then S1 and S3 and S4 and S5 in parallel (disjoint files), then S6, then S7. S1 and S2 never edit `MainActivity.kt` or `HomeScreen.kt` at the same time.

### 5.1 Tests

Unit (JVM, no device):
- `TypeScaleTest`: `Tokens.Type` has at most 4 sizes and 2 weights, none under 13, Display only used by clock and usage number (grep guard on `.sp` literals outside `Tokens.kt` in `ui/` and `chat/`: zero allowed after S0 to S6 land).
- `SettingsMapTest`: every id in a fixed list of the 27 old settings (section 3.1) maps to exactly one section; at most 7 rows per section page; each help line is 90 characters or fewer.
- `CopyLintTest`: scans copy constants and string literals in `domain/*Copy*.kt`, `LimitGate.kt`, `Voice.kt`, `Deck.kt` for the characters U+2014, U+2013, U+2192 and for the words Deck, haunt, haunting, dodge, insight, inference, usage events (allow-list for internal key names).
- `CloudCopyTest`: the three privacy lines in 4.3 exist and the old paragraph is gone.
- Existing 332 tests (last known count) must still pass; `OnboardingTest` strings referencing "Deck" updated in S6.

Emulator (qa_pomo, `-gpu host`, one bounded wait then one capture, stop and report on a loading screen; every image under 1600 px on its longest side; use `adb exec-out screencap -p` into a file, not `>` in PowerShell 5):
- S0 before set: home, edit mode, search, bubble open, chat list, chat thread, side panel, widget sheet, connections, usage, usage detail, limits list, pause, each Deck tab, onboarding step 1, 4, 8. About 20 shots, name `before-<screen>.png` under `docs/work/v16/`.
- After each slice: the same screens it owns, `after-<screen>.png`.
- Checks: no text under 13sp (uiautomator dump text bounds), every touch target 48dp or more, TalkBack labels present on Settings rows, animations off still shows everything, font scale 1.3 does not clip a Settings row or the Pause screen, Open anyway visible on Pause at font scale 1.3.
- Data safety: do not toggle real switches on the Redmi (it holds real data). Use the emulator for taps. On the Redmi only `adb install -r` of a debug build and a read of `usage.db` row count before and after.
- Delete everything is tested on the emulator only.

## 7. The 12 project rules, and where this spec meets each

| Rule (design-skill-done.md) | Where |
|---|---|
| 1 Operate mode wins | 2.4, 2.5: one primary per screen, no decoration |
| 2 System Back always works | 3 (Back goes up one level); S7 check on every new Settings page |
| 3 48dp targets, 8dp apart | 2.3; limits row 5 actions to 1 (1.2); S7 check |
| 4 Small type scale in sp, test font scale 1.3 | 2.2 (Display, Title, Body, Small, all sp); S7 sets `font_scale 1.3`, reading the old value first with `adb shell settings get system font_scale` and restoring it after |
| 5 Name what the picture shows | 4 |
| 6 Signifier and instant feedback | 2.5: switch rows keep a visible switch, rows that open a page get a chevron glyph (one colour) |
| 7 Prevent errors, allow undo | Delete everything stays last and confirmed (3.1); haunting and layout Undo unchanged |
| 8 Feature creep is the enemy | 1.2 cuts, progressive disclosure on Usage, bubble chips, panel cards |
| 9 Both gulfs | Each Settings row shows its state in the list line (3) so "what just happened" is visible |
| 10 Spend boldness in one place | Display 48 is used only by the clock and the screen-time number |
| 11 Dark theme first class | Palette unchanged; S7 also checks Muted contrast |
| 12 Say what was verified | Section 0 and 6: nothing run yet; S7 records evidence source |

Conflict notes: the skill's Material colour roles and Dynamic Color are not used (fixed PomoDeck palette). The skill says to keep the existing typeface, which matches keeping Mona Sans.

## 6. Risks and open choices

- The owner may want to keep Instrument Serif for the clock. Cost: a fifth look. Default in this spec: no.
- Display 48 is smaller than today's 82 clock. The hero card in `home-v13-brief.md` sets the size; if the owner wants it bigger, raise Display only, not add a size.
- Settings list moves Memory and Helpers one tap deeper. Daily use of Helpers is probably rare; not measured.
- The source chip word "cloud" is a product rule; kept.
- `Essential.DECK` button is "never hidden" (`LayoutStore.kt:12`). Renaming the visible label to Settings keeps that.
- Contrast and font-scale checks are planned, not done.
- Not checked: runtime behaviour of any screen, APK size change, whether Mona Sans weights below 400 are used anywhere other than the one Light use.
