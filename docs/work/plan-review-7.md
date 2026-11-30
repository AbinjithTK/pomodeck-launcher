# Plan review 7: v1.6 auto-tidy, widget chat and simple UI

Reviewer: worker for item it_bd0e0fe7. Review only. No app code changed, no commits, no push, nothing run on a device or emulator.

Read in full: `docs/design/v16-auto-tidy.md` (428 lines), `docs/design/v16-widget-chat.md` (670), `docs/design/v16-simple-ui.md` (313), `.kiro/steering/product.md` and `tech.md`, `docs/work/design-skill-done.md`.
Code checked (HEAD 40b69c9, android/app/src/main/java/com/ajstudio/pomodecklauncher/): `domain/Schema.kt`, `domain/Deck.kt` (PrivacyCopy, DeleteAll), `domain/AppMenu.kt`, `domain/LiveLines.kt`, `domain/CloudSummary.kt`, `ai/LiveAi.kt`, `data/SqliteUsageStore.kt` (onUpgrade, wipe), `HomeViewModel.kt` (setHaunted, restoreHome, saveHaunted, deleteAll, removeFromHome), `MainActivity.kt`, `ui/Theme.kt`, `ui/Tokens.kt`, `ui/Type.kt`, `ui/Deck.kt` (tabs), `ui/PomoBubble.kt`, `ui/AllApps.kt`, `ui/WidgetsViewModel.kt`, `agents/AgentRunner.kt`, `chat/*` file names, widget and connector file names.
Not checked: Firebase server limits, A2UI 1.0 schemas, Play policy, MIUI behaviour, any rendered screen, whether the app builds. No legal advice: privacy points below are fixes to confirm, not a legal opinion. The three specs contain no em dashes, en dashes or arrows (counted by code point).

Numbers: P = wrong premise, C = collision, R = rule break, S = safety or privacy, L = load (clutter), K = cut.

---

## 1. Wrong premises (checked against code)

P1. Widget chat 9 and tidy 5.3 both say Delete everything already clears what they add. It does not clear much.
- `SqliteUsageStore.wipe()` (`data/SqliteUsageStore.kt:431-437`) only deletes tables. It never touches `meta`. Widget chat says "it clears `w.` today": false. `w.` is cleared by `HomeViewModel.deleteAll` (`HomeViewModel.kt:1296`), not by `wipe` and not by `DeleteAll.run`.
- `DeleteAll.run` (`domain/Deck.kt:98-109`) clears only `launch.`, `peek.`, `live.`, `ob.` and the layout key `hidden`. Tidy says "the layout table is already handled": only the hidden list is removed. `haunt.base` (`HomeViewModel.kt:167`) and the 24 hour Undo keys stay.
- `chat.cloud.<threadId>` (`chat/ChatViewModel.kt:73`) is not cleared by anything today. Widget chat adds `chat.wcloud.` next to it with the same gap.
- There is no `DeleteAll` test file in `android/app/src/test`. Tidy's "test confirms" has nothing to extend.
Fix: one change, owner X0 (section 3): `DeleteAll.run` takes one list of meta prefixes (`launch. peek. live. ob. w. chat. tidy. haunt.`) and calls `clearMeta` for each, and `HomeViewModel.deleteAll` stops clearing `w.` by itself. Add a `DeleteAllTest` with an `InMemoryStore` that plants a key under each prefix. Decide on purpose whether `layout` (app order) survives; today it does, keep that and say so in the privacy copy.

P2. Simple UI says Theme.kt sets no default font and a fix goes in `Theme.kt`. `ui/Theme.kt` is 21 lines of colour and size constants, with no composable. The default font is set at `MainActivity.kt:97` (`ProvideTextStyle(TextStyle(fontFamily = Sans))`), and that block wraps only `HomeScreen`. `DeckScreen` (`MainActivity.kt:150`), chat (`:151`), onboarding and checklist sit outside it, which is the real reason Deck text is the system font. Fix: S0 widens the `ProvideTextStyle` block in `MainActivity.kt` to cover all of `setContent` (one line moved), not a change to `Theme.kt`. `MainActivity.kt` then has a named owner (section 3).

P3. Widget chat 9 says `ALTER TABLE ADD COLUMN` is not repeatable and each ALTER must be guarded with `PRAGMA table_info` inside the upgrade code. `Schema.upgrade` returns a plain list that `onUpgrade` runs (`SqliteUsageStore.kt:77-79`); `SQLiteOpenHelper` runs `onUpgrade` in one transaction and sets the version after, so a half upgrade rolls back. A PRAGMA guard cannot be written into a pure `List<String>`, and the spec's own test (`fresh` equals upgraded) is the real check. Fix: drop the guard. Rename the column `by` to `src` (it is an SQL keyword; it works only through SQLite's keyword fallback). Keep the `table_info` equality test.

P4. Tidy 1.3 step 3: "`ApplicationInfo.category` when it is not undefined". `AgentRunner.categories` (`agents/AgentRunner.kt:55-72`) already maps every category it does not list, including undefined, to `"other"`, so a caller cannot tell undefined from other. Fix: tidy reads the raw int through its own small function, or the kind list is cut (K3).

P5. Tidy 4.4 and 2.4 treat Undo of HAUNT as the existing Stop haunting path. That path is `private fun restoreHome` / `setHaunted` (`HomeViewModel.kt:1012`, `:1117`) and it restores from a single shared `haunt.base` kept "only the first time" (`:1015-1016`). A person who also haunts apps by hand, or a second tidy action, shares that base. Tidy 10 already lists the risk; the fix is not stated: tidy must call the existing `setHaunted(app, false)` through one new public function in `HomeViewModel`, never copy it, and the tidy Undo test must include "one app haunted by hand, one by tidy, Undo the tidy one". Also note the current haunt at HEAD rewrites the grid (`saveHaunted`, `HomeViewModel.kt:1056-1061`, via `hauntFlee`), so tidy HAUNT does move the order of the grid. That is allowed only because of the opt-in switch (R1).

P6. Tidy 2.6: new `LineKind.TIDY` "may be reworded in the cloud". `LiveLines.kt:5-8,35-38` says usage kinds (`fact = true`) are `CloudMode.NEVER`: "Usage lines never do" use the cloud lane, and `takesUsage` is how the opt-in summary rides along. A tidy line is a usage line. Fix: `TIDY(fact = true, CloudMode.NEVER, ...)`, rule path only (see R2).

P7. Tidy 3.1 adds a second WorkManager job `pomo-tidy`. One already exists: `AgentRunner.schedule` (`agents/AgentRunner.kt:74-77`), unique periodic work `pomo-agents` every 6 hours, already the place where check-ins and the layout suggestion run. Fix: tidy decides inside that job (or on the home show path), no new job, no new cancel code.

P8. Tidy 1.1 and 3.2: `Analytics.lateNightMs` is used with "wind-down to 5" in the text. The existing call is `(windDownHour, 6)` (`domain/Agents.kt:83`) and quiet hours are "wind-down to 07:00". Three different end hours. Fix: one constant `QUIET_END = 7` reused for both, and late night to 6 as in Agents.

P9. Widget chat 3.1 and 12 name `ui/EditMode.kt`. The file is `home/EditMode.kt`. Tidy lists `home/LayoutSuggest.kt` correctly. Fix the path in C2.

P10. Widget chat 7.2 sets "30 widgets in all" and 12 on home. The only cap in code is `MAX_WIDGETS = 12` (`ui/WidgetsViewModel.kt:559`), checked as `items.size + builds.size >= MAX_WIDGETS` at `:284` and `:293`. Once `saved` and `draft` rows exist, any `items` list that includes them would stop a person from drawing a 4th widget because of unplaced drafts. Widget chat 7.4 says slice C0 will audit every reader of `state`; make that a named test: "12 placed plus 10 saved still allows Remove, and 12 placed blocks Draw, 11 placed plus 15 saved allows Draw".

P11. Simple UI 5.1 says "existing 332 tests". Widget chat 11 says 517 passed at W4. The test folder has 59 files. Fix: each slice reads the count from the last done note (`docs/work/widgets-w4-done.md` or the newest), not from a spec.

P12. Simple UI line references are off in three places: `Deck.kt:132` is a padding modifier (the label text is `:130-133`), `Deck.kt:212` and `:420` are closing braces. The home app name size is `TileLabelSp = 12.sp` in `ui/Theme.kt:9`, not `HomeScreen.kt:460` only. Not harmful, but S2 and S1 should re-grep before editing. Verified correct: `PomoBubble.kt:401` and `:519` (10.5 sp mono), `AllApps.kt:192` (11.5), `Deck.kt:474` and `:572` (`PomoSwitchesSection`), four Deck tabs (`ui/Deck.kt:68-98`), Tokens six sizes (`ui/Tokens.kt:21-25`), fonts in `res/font`.

P13. Widget chat 5.1 says that on a build the cloud gets "each connection's host, tested paths and field names and types" and decision 13.3 proposes one Privacy line. `product.md` says usage data, notes and facts never leave the phone and lists what the cloud does get (goal text, step wording, a sent question). Connection hosts and paths are not on that list. Plan review 6 already raised this. Fix: the owner edits `product.md` first, or the build prompt drops hosts and paths and sends only field names and types (see S3).

P14. Not a wrong premise but unproven: widget chat 8 depends on A2UI 1.0 shapes the writer did not read. They say so. Keep it out of 1.6 (K).

---

## 2. Collisions between the three

### 2.1 Schema: two specs claim version 9

- Widget chat 9: `VERSION = 9`, six `ALTER` columns on `widget`, `widget_old`, `connector`, plus one index.
- Tidy 5.1: `VERSION = 9`, two new tables `tidy_log` and `tidy_skip`.
- Simple UI: no storage change (3.3 says so). Correct.

One migration plan:
1. The Redmi and any test device are at version 8. `versionCode` is 16 and `versionName` is 1.5 (`app/build.gradle.kts:25-26`); both v1.6 specs bump them (widget chat says 17, tidy none). The version bump belongs to the first slice that merges, owner C0a.
2. Whichever data slice merges first takes 9. The second takes 10 and adds its own `if (old < 10 && new >= 10)` block. Never put both in one number unless both slices land on one branch the same day. Recommended: widget takes 9 (it ships first, section 4), tidy takes 10.
3. Only the version owner edits `Schema.VERSION`, `Schema.upgrade`, `Schema.fresh` and `SchemaV7Test.kt`. Rename that test to `SchemaTest` and have it assert `fresh()` equals `upgrade(1)` equals every step run in order.
4. A shared `meta` prefix list lives in one place (P1), so no slice edits `DeleteAll.run` by hand later.
5. Cut the docs columns (`docs_url`, `docs_at`, `tested`) from 9 if the docs reader is deferred (K1). Fewer columns, nothing to explain.

### 2.2 Shared files and one owner for each

| File | Who wants to edit it | Owner and rule |
|---|---|---|
| `domain/Schema.kt`, `data/SqliteUsageStore.kt`, `domain/Store.kt` | widget C0, tidy S2 | Widget C0a first (v9), tidy second (v10). Never in parallel. |
| `domain/Deck.kt` (PrivacyCopy, DataCounts, DeleteAll, DELETE_WARNING) | simple UI S1 (rewrites lines), tidy 5.3 (new lines, count), widget (new line), Privacy | X0 does the DeleteAll prefix list and `DELETE_WARNING` once. S1 owns the PrivacyCopy rewrite. Tidy and widget add lines after S1, as new constants in new files (`TidyCopy`, `WidgetCopy`), listed by one line in `PrivacyCopy`. |
| `ui/Deck.kt` | simple UI S1 (turns it into six pages, then deletes), tidy S4 (Look tab row, history), widget C3 (Widgets row) | S1 only. Tidy and widget UI wait for the Settings shell and add a row to the `SettingsMap` table, not to `Deck.kt`. Tidy's Look-tab row has no home after S1. |
| `MainActivity.kt` | S0 (ProvideTextStyle, P2), S1 (route name), C3 (library route) | S0, then S1, then C3, in that order. |
| `HomeViewModel.kt` | tidy (apply, journal, Undo, deleteAll lines), widget none | Tidy U. Simple UI must not touch it. |
| `ui/HomeScreen.kt`, `home/EditMode.kt` | simple UI S2 (type, labels, quick button), widget C2 (hooks) | S2 first, C2 after. C2 adds hooks only. |
| `ui/PomoBubble.kt`, `chat/ChatScreen.kt`, `ui/PeekPanel.kt`, `chat/Cards.kt` | simple UI S3 (type, chips cap, cards cap), widget C1 (Widget card host), C6 (parser), tidy (button rows, only if the existing button model is not enough) | S3 first. Then C1. C6 deferred (K). |
| `ui/Tokens.kt`, `ui/Type.kt`, `ui/Theme.kt` | simple UI S0, all later slices read it | S0 only. Other slices may not add a `.sp` literal (the S0 grep guard enforces it). |
| `ui/ConnectionsScreen.kt`, `ui/WidgetsPage.kt`, `ui/WidgetSheets.kt`, `ui/WidgetsViewModel.kt`, `ui/WidgetUi.kt` | simple UI S5 (token swap), widget C2, C3, C5 | Widget slices first, S5 last as a mechanical pass, so S5 never fights a feature merge. |
| `ui/UsageScreen.kt`, `ui/Insight.kt`, `ui/Pause.kt`, `domain/LimitGate.kt` | simple UI S4 only | S4. Tidy reads limits, does not edit. |
| `domain/AppMenu.kt` | tidy (two new items), simple UI none | Tidy. Note `AppMenu.items(isSystem, shortcuts)` has no tidy input today; the signature changes (add a `tidy: TidyMenu` parameter) and its test. |
| `domain/OnboardingCopy.kt`, `domain/Voice.kt`, `domain/CloudSummary.kt` copy | simple UI S1 and S6 | S1 and S6. |
| `HybridAi.kt`, `AiConfig.kt`, `WidgetPrompts.kt` | widget C1, C5 | C1 only in 1.6. |

### 2.3 Copy and type changes that another spec undoes

1. Words. Simple UI renames Deck to Settings, Helpers to Daily nudges, haunt to "run away", usage to "screen time", cloud to "the internet" (in sentences), Look and Memory tabs to sections, and adds `CopyLintTest` that fails on the words Deck, haunt, haunting, dodge, insight, inference, usage events. Tidy copy is full of "haunt", "Haunt them", "Haunt it", "Haunted", "Usage access", "Look tab", "Deck". Widget chat copy uses "cloud", "Deck", "Usage". Written as is, `CopyLintTest` fails on the next slice. Fix: X0 writes one glossary file `docs/design/v16-glossary.md` (names for the six settings sections, "run away" for the verb in settings and "haunt" kept for the long-press action only if the owner says so, "internet" in sentences, "cloud" only on the source chip). Then the lint reads the glossary list. Tidy and widget copy are re-worded before they are built.
2. Type. Simple UI cuts to four sizes (48, 24, 15, 13), no mono, no uppercase, and chips at 13. Widget chat draws chips and "Shown smaller here" lines with no sizes stated; tidy history rows have none. They must use `Tokens.Type` and may not add literals. Widget chat 2.2 says "scale down to 80 percent": a widget drawn at 80 percent shows its 13 sp text at 10 sp. That breaks the 13 sp floor. Fix: scroll sideways below 100 percent in chat, or show the card at true size only and put "Shown smaller" away.
3. Settings homes. Tidy puts a switch in "Deck, Look tab" and a history list under it. After S1 there is no Look tab (Look is split into Home, Focus and limits, Pomo, About). Widget chat puts "Widgets" in "Deck near line 535" (the Privacy tab). S1's table places widgets under section 4. Fix in section 5 below.
4. Limits per page. Simple UI caps the side panel at one card (Tokens `MaxCards = 3` to 1) and the bubble at 3 chips. Widget chat puts a card, a version strip, three suggestion chips and a text field in the bubble panel (max 240 dp). Tidy adds two button rows in the bubble. Fix: the bubble widget card shows the widget, one primary button and one overflow menu. Suggestions are the existing chips, at most 3, and version chips live behind one "v3" button.
5. The Pause screen, the red POMO label and the source chip. Simple UI keeps the chip text "cloud". Tidy and widget chat must not reword it. Already consistent, state it in the glossary.

---

## 3. Rule breaks

R1. Tidy and "never move the user's apps on its own" (product.md line 3). The spec obeys it only by being opt-in with a level chosen at turn on. That is right in intent, but check three edges: (a) HAUNT in grid mode rewrites the grid order (P5) and the person may not be looking; the bubble line plus Undo covers it, but the line lasts `UNDO_LINE_MS` = 10 s (`HomeViewModel.kt:164`), so the history row is the real way back. (b) OFF_HOME in grid mode moves the app to the last page. That is a move, and for a person with one app page, a hide. (c) Apply happens on home resume with no animation guarantee when animations are off. Fix: OFF_HOME is cut for 1.6 (K2). HAUNT and SUGGEST only. Undo must be reachable from the history row with no time limit (the spec has this, keep it).

R2. Tidy 2.6 sends "app label, kind, minutes a day, late minutes" to the cloud when `live.cloud` is on. The preview the person reads under "See what is sent" (`CloudSummary.preview`) shows only the digest text. A per-app change line is not in it, so the person cannot read what is sent. That breaks "the person can see the exact text". Fix: rule path only for tidy (P6). Also drop "no on-device model, cloud on" branch from 2.6.

R3. Widget chat 2.4 "Send changes in this chat without asking again". Typed asks follow "only Send sends that question". A per-chat standing consent for widget layout text is a softer rule than the one in product.md, and the layout can hold words the person typed (rename, labels). The existing `chat.cloud.<id>` switch has the same shape, so there is precedent, but the existing one is off by default per chat and says so on the chat screen. Fix: cut the checkbox in 1.6. Every change shows the exact text on its Send card, as a build does (K).

R4. Docs flow can send a key to a host chosen by a page. See S1 below. That is a "key leaving the phone" case.

R5. Brand names. The specs' app copy has none (examples use made-up services). Simple UI 4.4 uses "Instagram, 42 min today" as an example of Pause copy. At run time that is the person's own app label, which cannot be avoided, but a spec line that a worker copies into a string constant would break the rule. Fix: change the example to "Short videos, 42 min today" or "Name, 42 min today". `res/raw/app_kinds.txt` in tidy lists package names (data, not copy): fine, as the spec says.

R6. Blocking. Pause keeps Open anyway as the always visible green pill (simple UI, keep). Tidy never blocks. Widget chat never blocks. One watch point: simple UI moves Edit mode "Undo" to quiet text at 15 sp. It must stay visible for the full Undo window, and must not become an icon alone.

R7. Em dashes: none in the three specs. The proposed copy lines also have none. Each slice's copy test must scan new strings in the three new copy objects.

R8. Usage Access opt-in. Tidy requires it to turn on. Simple UI renames it "Screen time access" and keeps the primer. Fine. One gap: tidy 4.6 pauses the mode when access is off but the worker keeps planning from old events for up to 8 days of stored data. Fix: the planner checks `Ghosts.hasAccess` at apply time too, not only at turn on.

---

## 4. Privacy and safety of docs to connection, and widget processing steps

S1. The page chooses the host that gets the key. Widget chat 6.3 point 3 requires `base_url`'s host to appear verbatim in the page text or the typed address. A poisoned or user-pasted page can contain any host (a lookalike), so the check passes. On D5 the person types a key and Test sends it there. The words on D4 show the address, but a person tapping Test on a long proposal will not compare hosts. Fixes: (a) the base host must equal or be a subdomain of the host the person typed, or be typed by the person; a different host needs a separate line "This page says to send your key to host. Is that right?" with a Not this one button and no default. (b) The Test button label names the host: "Test with my key at api.example.com". (c) For `auth.type = query` (key in the address), refuse in 1.6. A key in a URL is logged by servers and proxies; header or bearer only.

S2. GET is not always safe. Some services change data or log out on a GET. Widget chat 6.3 point 5 says GET only and Test is the first call. The person sees the path on D4 but not the full address with params the cloud wrote (`example` values). Fix: D5 shows each call as one line (`GET https://host/path?city=Paris`) with a tick per endpoint, nothing pre-ticked except read-looking ones, and the endpoint names that look like actions (`delete`, `logout`, `remove`, `reset`, `revoke`, `cancel`) are left out by a fixed word list, listed under "Left out".

S3. Secret scan and paste. The patterns are fine. A 40-character run of letters and digits also matches ordinary long words, hashes and URLs, so a real docs page will often trigger "removed". That is safe but noisy; the spec already says fetched pages replace silently and show a count. Add: the scan runs on the cleaned text after the final cut, and the "Show the text" view shows the text after the scan, byte for byte what is sent (the spec says this for the consent text; add it as a test: `sentBytes == shownBytes`).

S4. Fetch rules. The spec reuses the connection guard and adds up to 3 redirects to another public host. Cookies are off. Add: read cap applies after decompression (a small gzip body can expand), at most 512 KB decoded; refuse `Content-Encoding` the app cannot decode; the YAML reader gets a node count cap and no anchors or aliases (a hand written reader can be given a bomb); a page that is JSON gets the same caps.

S5. Path slots (widget chat 5.3, `{city}` filled from vars or inputs). Plan review 6 flagged that widget data could leave to a connected server through a call's query. A slot reads a var, and any var can hold what the person typed in any widget field. Fix: a slot may read only an input or a var marked as a setting by the person, never a table column or a calc; the connection detail shows "This widget sends: city" per call; one test plants a canary in a note column and checks it never appears in a request.

S6. Append feeds and filters. `filter` values are refs and `has` is text match: local only, no leak. Feeds are bounded by `max` and `keep_days` plus the 5 MB cap. The 5 MB cap is measured with `SUM(length(data))` (widget chat 5.5). That is a full scan on each insert. Fix: count on the daily check and at app start, and on insert use a cached size.

S7. What goes to the cloud for a change (Lane C). The current spec text up to 6 KB, the request, and error lines. The text can hold labels and notes the person typed. The Send card says "Your widget's layout is included. Your entries are not." It must also show the layout text on tap, same as D2's "Show the text" (the spec says byte-for-byte for the consent text in tests; confirm that includes the spec). Version notes are written in Kotlin from ops, not model text: good, keep.

S8. Tidy privacy. Everything stays on the phone with R2 fixed. Journal rows keep package names and app labels in `tidy_log` and `tidy_skip`: they are wiped by `TIDY_TABLES` and by the new prefix list (P1). The privacy page lines "Tidy history" and "what Pomo tidied and why" are right. `DELETE_WARNING` (`domain/Deck.kt:84`) lists what is removed and mentions neither widgets, connections, keys nor tidy history. Today it already omits widgets and connections. Fix once in X0: add "widgets, connections and keys, tidy history".

S9. Keys. No spec puts a key in a log, a backup, `meta` or a cloud request. `KeyVault` exists (`data/KeyVault.kt`). The docs flow writes the key only on Test or Save. Keep the canary tests (planted key strings) the specs list, and add `tidy_log` and the docs prompt to the grep for canary values.

S10. Prompt injection from a docs page: the reply is checked against a closed schema, host and path rules, and the key never goes into the prompt. Residual risk is S1, S2 and the shown text (title, `auth.where`, `limit_note`) being persuasive; the spec cleans control and direction marks and cuts to 120 characters. Add: no digits-only or key-shaped strings in shown text (run the secret scan on the reply, the spec says it does).

---

## 5. Cognitive load and the six settings sections

L1. What each spec adds, set against the simple UI rules (one primary action, 13 sp floor, fewer chips):
- Tidy adds a switch, a three way level picker, a daily max picker, a history list with three buttons per row, a "Not a video app" correction per row, an "Apps I leave alone" list, a paused row, a "last looked" row, three new bubble line types with two buttons each, two long-press menu items, and a turn-off question. That is a second settings area. Cut list in section 6.
- Widget chat adds seven chat card states, version chips, suggestion chips, a Send card with a checkbox, a carry screen with six size chips and five frame chips and a bar, a library with five sections and a nine item row menu, a per-widget background switch, a data view, a docs wizard with six steps, a Connections entry, a storage warning line. Cut list in section 6.
- Simple UI removes clutter from existing screens (Usage, Pause, limits rows, bubble chips) but its own Settings home is a plain list of six rows, which is right.

L2. Settings the two features add, mapped into the six sections (7 rows per page max):

| Feature setting | Section | Row |
|---|---|---|
| Let Pomo tidy my home (switch, level, how many) | 3 Focus and limits | "Let Pomo tidy my home" opens one sub page: switch, how far (two choices after K2), Never touch list, History |
| Tidy history, Apps I leave alone | 3 (inside the tidy sub page) | links |
| Widgets library | 4 Widgets and connections | "Your widgets" (first row) |
| Connections, Add from documentation | 4 | "Connections" opens the list, "Add from documentation" is a button on that list |
| Tools a connection can use, What widgets send | 4 | as in simple UI 3.1 |
| Widget data size line | 4, inside Your widgets | one line, no own row |
| Refresh in the background (per widget) | inside the widget detail, not a Settings row | stays out of Settings |
| Send changes without asking | cut | none |
| Tidy: Usage access | 5 Privacy and data | "Screen time access" already there |

Section 3 grows from 4 rows to 5 (Goals Pomo is helping with, App time limits, Your screen time, Apps that run away, Let Pomo tidy my home). Section 4 grows from 3 to 4 rows. Both fit seven.

L3. Overlap with what exists. Three things already talk to the person about the same heavy apps: the layout suggestion (`agents/LayoutPomo.kt`, once a day, Apply or Not now, 24 h Undo), check-ins (`CheckIns`, four runs a day), and the haunt offer on long press (`LineKind.HAUNT_OFFER`). Tidy SUGGEST is a fourth voice about the same app. Fix: tidy SUGGEST reuses `LineKind.HAUNT_OFFER` and the existing bubble prompt; tidy adds no new line kind except for the post-change line, and shares the daily cap with `LayoutPomo` and `CheckIn.DAILY_CAP` (4) so Pomo never speaks about the home screen more than once in a few hours.

L4. Widget chat's lift gesture needs a one line hint and a grip glyph, and long press inside a widget keeps its own meaning. The button "Put on home" already does the job. Keep only the button in 1.6 (K).

---

## 6. Cuts and slices

### 6.1 What to drop or defer

Auto-tidy (31 h to about 20 h):
- K2 Cut OFF_HOME and the third level. Two levels: Only suggest, Haunt them. Removes grid mode move, favourites mode move, `prev_neighbour`, `was_page`, `was_fav`, the "7 days still heavy" ladder and its Undo cases.
- K3 Cut `AppKind`, `app_kinds.txt` and the keyword fallback. Use the existing `AppRole` (DISTRACTION only is a candidate) plus category from `AgentRunner.categories` (video, social, game, news). Cut "Not a video app".
- Cut `maxPerDay` of 2 (one a day), the daily max picker, "Last looked" row, "Apps you leave alone" as its own screen (it is a section in History).
- Cut the cloud reword (P6, R2) and `LineKind.TIDY` cloud code; keep the rule sentence.
- Cut the second worker (P7).
- Keep: pure `TidyPlan` with thresholds in one object, never touch list, journal with Undo, quiet hours, opt-in with Usage access, bubble line with Undo and Leave alone, history list, Delete everything coverage, tests. Thresholds are untuned (spec says so): ship them as constants, set `tidy.dry_run` meta in debug so the planner logs what it would do for a week on the owner's phone before any apply.

Widget chat (126 h to about 40 h for the first shippable slice):
- K1 Defer the docs reader (C5, 24 h) except keep "Add by hand" as it is. If the owner wants it in 1.6, ship only the OpenAPI file lane read on the phone (about 8 h) with S1 and S2 fixes, no cloud lane.
- Defer A2UI envelope, `@path`, `A2uiExport` (C6, 10 h) and the alpha renderer talk. Nothing else needs it.
- Defer Lane D (on-device patches). Already a stretch.
- Defer drag lift, ghost, edge hold, size and frame bar (C2 shrinks from 14 h to about 6 h: "Put on home" button uses `firstFree` and the existing placement).
- Defer value modifiers, `first`, `delta`, `avg_day`, row filter, append feeds, path slots, `DataCaps` 5 MB, data view (parts of C0 and C4). They are a second feature on top of chat building.
- Defer the per chat consent checkbox (R3), "Rebuild it from my words" fallback keeps the existing build flow.
- Defer versions sheet; keep version chips collapsed into one control and a note line. Keep 10 versions and the compare-and-swap apply.
- Library: list with sections On home, Saved, Removed. Actions: Open in chat, Put on home, Take off home, Duplicate, Remove. Defer Rename sheet (use chat), Data view, Connections it uses.
- Keep: Widget card in chat, template and cloud build in chat (existing consent), Lane R (offline phrases), Lane C (cloud patch with exact text on the Send card), closed patch grammar with a small op list (set_size, rename, set_var_init, add and remove and set component, add_calc, set_calc), `checkChange` with drop confirm, all or nothing, compare and swap, drafts expire after 7 days.

Simple UI (52 h to about 40 h, in a different order):
- Keep S0, S1, S2, S3, S4. S5 (widget token swap) and S6 (onboarding) are mechanical, keep but last.
- Cut from S4: nothing, but its "More about this week" folds are the largest win; keep.
- Delete the idea of deleting `Deck.kt` in the same slice as moving it; move first, delete after S7 (one release of overlap is not needed because the old file has no callers after the route changes, but the move of 28 `fontFamily` lines in one slice is large; keep the 14 h and split in two reviewable commits).

### 6.2 One build order, with hours

Hours include tests and a done note, one worker each. Total is about 114 h against 209 h as written.

| # | Slice | Owner files | Needs | Hours |
|---|---|---|---|---|
| 0 | X0 Shared prep: glossary, DeleteAll prefix list and test, `DELETE_WARNING`, test count from last done note | `domain/Deck.kt` (DeleteAll only), `docs/design/v16-glossary.md`, `DeleteAllTest` | none | 3 |
| 1 | S0 Type scale, four sizes, one default font (MainActivity wrap), grep guard, before screenshots | `ui/Tokens.kt`, `ui/Type.kt`, `ui/Theme.kt`, `MainActivity.kt` (one line) | 0 | 4 |
| 2 | C0a Schema v9 (thread, note, src), version bump, compare-and-swap apply, version prune, small patch grammar, `checkChange`, state `saved` and `draft` audit with the 12 vs 30 test | `Schema.kt`, `SqliteUsageStore.kt`, `widget/WidgetStore.kt`, `WidgetPatch.kt`, `WidgetValidator.kt`, `build.gradle.kts` | 0 | 10 |
| 3 | S2 Home, edit mode, search type and labels | `ui/HomeScreen.kt`, `home/EditMode.kt`, `ui/AllApps.kt` | 1 | 6 |
| 4 | S3 Bubble, chat, side panel: chip and card caps | `ui/PomoBubble.kt`, `chat/ChatScreen.kt`, `ui/PeekPanel.kt`, `chat/Cards.kt` | 1, 3 | 8 |
| 5 | C1a Chat widget card, build in chat, Lane R, Lane C, Send card, version control, drafts | `chat/ChatViewModel.kt`, `chat/Tools.kt`, `widget/WidgetChange.kt`, `widget/WidgetPrompts.kt`, `ui/WidgetCard.kt`, `chat/Cards.kt` (one component, after S3) | 2, 4 | 14 |
| 6 | T1 Tidy pure plan, copy, tests (suggest and haunt only), dry run log | `domain/TidyPlan.kt`, `TidyCopy.kt`, tests | 0 | 6 |
| 7 | S1 Settings shell with six sections, all 27 settings mapped, copy pass, `SettingsMap` | `ui/settings/*`, `ui/Deck.kt`, `domain/Deck.kt` (PrivacyCopy), `MainActivity.kt` (route) | 1, 3, 4 | 14 |
| 8 | T2 Tidy data and apply: schema v10, journal, apply gate, Undo, delete coverage, settings row, bubble line, history list | `Schema.kt`, store files, `data/AutoTidy.kt`, `HomeViewModel.kt`, `AppMenu.kt`, `ui/TidyHistory.kt`, settings page | 2, 6, 7 | 14 |
| 9 | C2a Put on home by button, fit and undo, no drag | `ui/WidgetsViewModel.kt`, `ui/WidgetsPage.kt`, `home/EditMode.kt` hooks | 3, 5 | 6 |
| 10 | C3a Library list and actions | `ui/WidgetLibrary.kt`, settings row | 7, 9 | 6 |
| 11 | S4 Usage, limits list, Pause | `ui/UsageScreen.kt`, `ui/Insight.kt`, `ui/Pause.kt`, `domain/LimitGate.kt` | 1, 7 | 8 |
| 12 | S5 Widget screens token swap, S6 onboarding type and copy | widget UI files, onboarding files | 10, 7 | 7 |
| 13 | QA: one emulator pass for all three, Redmi install only, contrast and font scale 1.3, done note | tests, `docs/work/v16-qa.md` | all | 8 |

Parallel after step 2: steps 3 and 6 (disjoint files). After step 4: steps 5 and 7 can run in parallel only if C1a does not touch `Deck.kt` and S1 does not touch `chat/*` (true as planned). Steps 8 to 10 are one chain. With three workers the calendar time is roughly 55 to 60 hours.

Deferred to v1.7 and sized: docs reader 24 h (or OpenAPI only 8 h), A2UI envelope 10 h, drag lift and edge hold 8 h, modifiers and feeds and caps and data view 14 h, OFF_HOME 8 h, Rename and versions sheet 4 h.

### 6.3 Gates between slices

- Every slice starts with `git status` and a grep for its own file list, because the orchestrator's "stage complete" is not evidence (known lesson). Two files are modified and uncommitted right now: `ui/HomeScreen.kt` and `docs/design/home-v13-brief.md`; S2 must not start before the owner or an earlier worker settles `HomeScreen.kt`.
- One Gradle build at a time on this PC.
- No slice claims a screen is "simpler" without a before and after shot at the same state. Contrast of muted text on the card colour is unmeasured; S7 must measure it.

### 6.4 Not checked

No screen, emulator or device was used. I did not read `LayoutPomo.kt`, `CheckIns.kt` or `HauntMove.kt` in full, so the L3 overlap point rests on their names, comments and the done notes quoted in the specs. I did not check `Sessionizer` or `TimeWaste.evaluate` signatures against tidy's call shape beyond the lines cited. Widget chat sections 8 and 11 were read but A2UI claims were not verified. The Firebase URL context and the number of remote config keys were not checked. Risk: if the owner insists on keeping all of tidy and the docs reader in 1.6, the 2.2 file owners still hold, but the order grows by about 40 hours and the schema takes versions 9 and 10 in two slices.
