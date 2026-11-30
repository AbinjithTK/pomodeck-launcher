# v1.6 spec: build widgets in chat

Spec only. No app code, no builds, no commits of app code. Written 2026-11-30 for work item it_ec88a2db.
Read first: `docs/design/v15-widget-studio.md` (the v1.5 spec), `docs/work/plan-review-6.md`, the W1, W1c, W2a, W2b, W3 and W4 done notes, `docs/work/firebase-skills-notes.md`, and the code in `android/app/src/main/java/com/ajstudio/pomodecklauncher/widget/`, `.../chat/`, `.../ui/Widget*.kt`, `.../ui/ConnectionsScreen.kt`, `.../ui/McpSetup.kt`, `.../data/WidgetBuilds.kt`, `.../domain/Schema.kt`.

Tags used below: [W1] storage, engine, renderer, validator. [W1c] home pages, drawing, move, resize. [W2a] bubble quick chat. [W2b] cloud builder, consent, repair loop, background build. [W3] http connections, Keystore, caps, refresh. [W4] MCP connections and connection shapes in the build prompt. [NEW] is new in v1.6. [CHANGE] means an existing file or rule is edited.

---

## 0. What the owner asked for, and what I decided

| # | Ask | Decision |
|---|---|---|
| 1 | Build and polish a widget inside chat, live | A new chat card `Widget` renders the real widget (the [W1] `WidgetView`, the real engine, real state). A change request produces a small patch, not a rebuild. Each version shows in the same card, with version chips. |
| 2 | Press and hold in chat to place on home | Long press on the card lifts it. The chat slides away, the widget pages open with a grid, the widget follows the finger and snaps. A bar offers size and frame. A "Put on home" button does the same without dragging. |
| 3 | Widget collection | A "Widgets" screen in Deck. Every widget, saved or on home, with versions, edit, duplicate, remove, put on home, take off home. |
| 4 | Backend for API data | On the phone. Most of it exists in [W1] and [W3]. v1.6 adds history (append feeds), filters, a few calc ops, value transforms, storage caps and a data view. Nothing is stored in the cloud. |
| 5 | Agent reads API docs | Phone fetches the public page (or takes pasted text), cloud reads the text only after Send, answer is a closed JSON proposal, phone checks it, person sees what was understood, a real Test is the final check. OpenAPI files are read on the phone with no cloud at all. |
| 6 | Use A2UI properly | Say honestly: today we are A2UI shaped, not A2UI 1.0. v1.6 adds a thin 1.0 envelope and `@path` binding to chat cards, keeps our own renderer, and does not use the alpha Compose renderer. Section 8. |

Rules this spec keeps (from `product.md` and `tech.md`):
- Home never moves apps. Widgets live on their own pages after the app pages [W1c]. Nothing here changes that.
- Usage data, notes, widget entries, keys and the connection list never go to the cloud. The cloud sees only what the Send sheet shows.
- Typed asks try the phone first. The cloud is used only after Send.
- On-device prompts stay under about 2,500 tokens, answer 256 tokens or less, one turn.
- Plain words, no em dashes, no arrows, no third-party brand names in the app copy (examples in this file use made-up services).

---

## 1. What exists today (read in code and done notes)

| Piece | State today |
|---|---|
| Chat | `chat/ChatViewModel.kt` (410 lines): three lanes (offline parser, on-device JSON tool call, cloud). Messages carry `cardJson`, shown by `CardView` in `chat/ChatScreen.kt`. Cards are built in Kotlin, never by the model. Threads are for the person to read, never replayed to a model. Max 30 threads, 200 messages. `updateMessage` already exists for answered Confirm cards. |
| Bubble quick chat | [W2a] multi-turn in the Pomo bubble, "Open full chat" keeps the thread. A widget ask offers a template, and (W2b) "Draw it" leads to consent. |
| Card shape | `chat/Cards.kt`: flat `components` list, `component`, `children` ids, `root`. Known components: Text, Button, Row, Column, List, Card, AppChip, Toggle, Confirm. No data model, no bindings. |
| Widget spec | `widget/WidgetSpec.kt`: our own JSON, `ui_root` and `components`, refs like `var.x`. 16 components. Closed lists. 12 KB cap. Validator `WidgetValidator.kt` (448 lines). |
| Engine | `WidgetEngine.kt`: staged run, a failed run writes nothing. `WidgetCalc.kt`: sum, count, avg, min, max, last, add, sub, mul, div, pct, fmt, if_gt. `where` is `all`, `today`, `week`, `last7`. |
| Storage | `usage.db` v8. Tables `widget`, `widget_var`, `widget_row` (row data is JSON text), `widget_old` (older specs), `widget_run`, `connector`. `WIDGET_TABLES` is wiped by Delete everything. |
| Builder | [W2b] `WidgetBuild.kt`, `WidgetPrompts.kt`, `data/WidgetBuilds.kt` (WorkManager, survives leaving the app). Consent sheet shows the exact text. Repair loop: one build plus up to 2 repairs, cloud only, 45 s a call, `widget_daily_cap` 5. |
| Connections | [W3] `connector/*`: https only, one public host, address table, no redirects, 256 KB, keys in Keystore, caps (200 a widget a day, 1,000 in all, 1 a minute per call), `JsonMap` (JSON pointer to var or table), `WidgetRefresh` (WorkManager, 15 minute floor, lazy refresh on page view). [W4] `mcp/*`: tool list, read-only policy, confirm card. `ConnShape.kt` keeps names and types of a real answer in `meta` key `w.shape.<connId>`. |
| Home | [W1c] widget pages after app pages. Draw a box, snap to cells, move, resize, frames, Undo stack, no room line. Move across pages (edge hold) was NOT done. |

Gaps v1.6 fills: no way to build or change inside chat; a change today means a full rebuild (12 KB out, up to 3 calls); no library; no history feeds or filters; connections are typed by hand only.

---

## 2. Build and polish inside chat

### 2.1 Flow

1. Person types or says a widget ask in the full chat or the bubble ("a water tracker with a daily goal").
2. Lane 1, offline parser [W2a QuickChat, existing]: a template word matches. The card appears at once from the template, no cloud. Lane 2, on-device: picks a template and fills knobs [W2b lane D, existing].
3. No template fits: Pomo posts a Send card (the existing `Confirm` component) with the exact text that would go out [W2b consent text, reused]. Send starts the background build [W2b `WidgetBuilds`, reused]. Keep it here falls back to template chips.
4. The card is posted in the thread as a message. While building it shows the placeholder (bar, step, Cancel) [W2b `BuildCard`, reused]. When ready, the same message is updated in place (`ChatStore.updateMessage`) to the live widget card. No "Tap to see it" step in chat.
5. The widget card is live. The person can type, tap, add entries. It uses the real engine and a real `widget` row.
6. The person types a change. See 2.4. The card updates in place and a version chip is added.
7. Save, or Put on home (section 3), or leave it. Unsaved chat widgets are kept 7 days as drafts, then removed (same rule as W2b ready drafts).

### 2.2 The Widget card

A new chat component. `CardJson.WIDGET = "Widget"` with props `{"wid":"w_ab12cd"}`. Nothing else is stored in the message, so a message never holds a stale spec. [NEW]

Look (full chat, 360 dp wide phone):

```
  Pomo: Here is your water tracker.            (chip: cloud, or on phone, or template)
  +-------------------------------------------+
  |  Water                  v3  [v1][v2][v3]  |   version chips, tap one to view it
  |  ---------------------------------------  |
  |  (the live widget at true size)           |
  |                                           |
  |  [Save]  [Put on home]  [...]             |   ... = Rename, Duplicate, Clear test entries
  +-------------------------------------------+
  Try: [Bigger] [Add a weekly total] [Change goal]     suggestion chips, tap sends the words
  [ Say what to change...                  ]
```

Rules:
- True size. The widget is drawn at the same cell pitch the home page uses (`WidgetGrid`), so what the person sees is what lands on home. If the chat column is narrower than the widget (a 4 wide widget on a small phone), the card scales down uniformly, never below 80 percent, and shows a small "Shown smaller here" line. Below 80 percent it scrolls sideways instead.
- Scroll. The card sits in a `LazyColumn`. A `List` inside a widget must not fight the chat scroll: the widget host consumes nested scroll only when the inner list can still move, then hands over. Test on the emulator (section 12).
- Test entries. Anything typed into a draft is real data in the widget's own rows. "Clear test entries" empties rows and resets vars to `init`. On Put on home or Save the sheet asks once: "Keep the entries you added while trying it?" Keep, or Start fresh. Default Start fresh for a draft that was never saved.
- Old messages. A card whose widget changed later shows the latest widget (the card holds only the id). A removed widget shows "This widget was removed. Bring it back" for 24 hours (the existing soft delete [W1c]), then "This widget is gone."
- Bubble. The same card, in a panel at most 240 dp tall, vertical scroll. The suggestion chips and the text field are the bubble's existing input [W2a]. Editing in the bubble works the same as in full chat.
- Floating Pomo overlay (over other apps) does not draw widget cards. It opens the app's chat route [plan-review-4 decision, reused]. Text there: "Open Pomo to see your widget."
- Accessibility. The card has a content description "Widget: Water, version 3". The version chips and buttons are normal buttons, 48 dp touch targets. Long press has a custom TalkBack action "Put on home".

### 2.3 Versions, in place

- Every applied change makes a version. `widget.rev` is the current number. Older specs live in `widget_old(widget_id, rev, spec, at)` [W1, exists]. v1.6 adds two columns to `widget_old`: `note` (one plain line, "Added a weekly total") and `by` (`local`, `device`, `cloud`, `user`). The current version is the `widget` row, so the chip list is `widget_old` plus current.
- Keep 10 versions per widget (`widget_versions_max`, Remote Config, in-app default 10). The oldest goes first. The first version is never dropped if it is the only other one.
- Tapping a chip shows that version in the same card with a band "Viewing version 2. Use this one / Back to latest". Viewing never changes data. A viewed old version runs on a COPY of the current state in memory so a missing column cannot crash it, and its buttons are disabled while viewing.
- Use this one makes a new version (rev+1) whose spec is the old one, note "Went back to version 2". It never rewrites history. It goes through the compatibility check (4.3) so it cannot silently hide entries.
- Where the label text comes from. `note` is written by Kotlin from the patch ops (4.2), never copied from model text, so the version list is plain and safe.

### 2.4 Polish by chat: three lanes for a change

A change request is any message in a thread that has a live widget card, sent while that card is the "active widget" of the thread (the latest card, or the one the person tapped; a tap sets `activeWid` in the view model and the card shows a green edge).

Lane R, offline, instant, no model [NEW, `widget/WidgetChange.kt`]. Closed phrases, matched with the same normalising code the offline parser uses:

| Words | Patch |
|---|---|
| bigger, make it bigger, larger | `set_size` +1 on the shorter side, max 4 by 4 |
| wider, taller, smaller, narrower, shorter | `set_size` one step |
| 2 by 3, make it 2x3 | `set_size` |
| call it X, rename to X | `rename` |
| change the goal to N, set goal N | `set_var_init` only when exactly one var or Stat label matches "goal" (or the word the person used) |
| remove the X | `remove_component` only when exactly one component label or text matches |
| undo that, go back | restore previous version (Use this one) |

No match or more than one match falls to lane D or C. It never guesses.

Lane D, on-device model, optional [NEW, behind `widget_patch_device`, default off until measured]. Prompt holds an outline of the widget (ids, types and labels only, about 400 tokens), the request (200 chars) and the closed patch grammar. Answer is a patch under 256 tokens. A bad answer falls to lane C. Not verified on a real Nano; the emulator has none. Marked a stretch in slice C1.

Lane C, cloud, after Send [NEW, `WidgetPrompts.change(...)`]. The cloud returns a patch (4.2), not a whole spec. The request holds: fixed instructions, the request text (200 chars, cleaned like `cleanAsk`), the widget's current spec cut to 6 KB, and up to 5 validator error lines on a repair. It never holds entries, var values, notes, usage, app lists, connection labels or keys. The spec itself has only ids, labels and `init` values the model wrote earlier, the same class of data as a [W2b] repair request.

Send for changes:
- The Send card says exactly: "Send this change to Pomo?" then the box with the text that goes out, "Your widget's layout is included. Your entries are not." Buttons: Send, Keep it here, and a checkbox "Send changes in this chat without asking again" (off). The checkbox writes `meta chat.wcloud.<threadId>` = 1. It is separate from the existing "Use cloud for this chat" (`chat.cloud.<id>`), which means something broader. Cleared when the thread is deleted and by Delete everything.
- Daily caps: builds stay at `widget_daily_cap` 5. Changes get `widget_change_cap` (default 20, counted in `meta` as `w.changes.<yyyymmdd>`). Both use the existing `w.` prefix, so Delete everything clears them.
- Patch size cap 2 KB, 12 ops. Output tokens 1,024 (`widget_patch_max_tokens`). Timeout 30 s.
- Repair: one patch plus up to 1 repair (patch is small, so fewer tries than a build). A repair holds the request, the failed patch and the error lines. Same error twice stops early.
- Last resort when the patch fails twice: a plain line with two buttons, "Try different words" and "Rebuild it from my words" (full rebuild, goes through the existing build consent, costs one build from the daily cap). Never silent.

---

## 3. Press and hold to put on home

### 3.1 Gesture

- Long press (500 ms, haptic tick, scale 1.04 and soft shadow) on the card body lifts a ghost of the widget. Long press on a text input or a button inside the widget does NOT lift (those keep their own meaning, and a widget `long_action` on a List row stays). The lift handle is the card header and the frame edge, and a long press anywhere on a card whose widget has no long actions. To keep it findable the header shows a small grip glyph, and the first time a card appears a one-line hint reads "Hold the header to put it on your home screen." (once, `SharedPreferences widget_hints`, same place [W1c] uses).
- On lift the chat slides down and fades (200 ms, off when animations are off). The home pager opens on the first widget page that has room, with the grid drawn like [W1c] draw mode. If there is no widget page yet, one is created in memory and shown. The ghost follows the finger.
- A new `WMode.Carry(wid, cells, frame, offset)` in `WidgetsViewModel`. [CHANGE: WidgetsViewModel.kt is shared, owner is slice C2.]
- Snapping. The ghost outline snaps to the nearest cell box of the widget's size. A free spot shows a green outline. A taken spot shows a dashed outline and the line "That spot is taken. It fits at the green outline" [W1c copy, reused], using `WidgetLayout.nearestFit` and `fitDown` [W1c, reused]. Releasing on a taken spot places it at the green outline.
- Edge hold. Holding the ghost within 48 dp of the left or right screen edge for 600 ms moves to the next widget page. If it is the last page and there is room for no more widgets, nothing happens. If it is the last page and under the 12 widget limit, a new empty widget page opens (3 pages max [v1.5 spec 3.1]). This also fixes the "move across pages not done" shortcut in W1c, so the same code is used by the existing move gesture. [CHANGE: EditMode.kt hooks, slice C2.]
- Drop. Release on the grid places it. Release on the bottom strip "Back to chat" cancels and the chat returns with the card unchanged. Back button also cancels. Releasing outside any page edge also cancels. Nothing moves apps.

### 3.2 Pick the frame and the size

A bar at the bottom of the carry screen (replaces the nav area while carrying):

```
  Size  [1x1] [2x1] [2x2] [3x2] [4x2] [4x3] ...      Frame  [Plain] [Soft] [Outline] [Glass] [Solid]
  [ Back to chat ]
```

- Size chips come from the spec's `w` by `h` plus its neighbours that fit the grid (1 to 4 each way). A size smaller than the layout needs shows a small warning dot with the line "May cut off". The ghost resizes live. If the new size has no room at the ghost position it jumps to the nearest fit, or the chip is disabled with the line "No room for that size on this page" (the same `hasRoom`).
- Frame chips are the five [W1c] frames (`FrameStyle`). Live on the ghost.
- Size changes here set the placed cells, not the spec `w` and `h`. The spec size is the suggestion. (If the person later says "make it bigger" in chat, `set_size` changes the spec and, when the widget is placed, also tries to resize the placed cells; see 3.4.)

### 3.3 Fallback without dragging

"Put on home" button on the card opens the same carry screen already placed at the first free spot (`firstFree`) with the bar visible. Place it is one tap ("Done"). A person who cannot drag never has to. If there is no room anywhere: "There is no room for another widget. Take one off home in Widgets, or remove one." with a Show button to the library. (Reuses the [W1c] no room line.)

### 3.4 After placing

- The widget row becomes `state = placed` with `page`, cells and frame. Toast "Put on home. Undo" (the [W1c] widget Undo stack, 8 s). The card in chat now shows "On home, page 4" and a "Show on home" button. Editing in chat continues to work and updates the home widget live.
- Resize by change request: `set_size` on a placed widget runs `WidgetLayout.hasRoom` first. No room: the patch is refused with "There is no room to make it bigger where it sits. Move it or take something off that page first." The rest of the patch is not applied (all or nothing).
- Take off home: from the card's menu or the library. Sets `state = saved`, `page = -1`, keeps data and versions. Home pages with no widgets disappear [W1c rule].

---

## 4. Patches and validator changes

### 4.1 Why patches

A full rebuild is up to 12 KB out, three calls, and can lose what the person liked. A patch is under 2 KB, keeps everything else, and the Kotlin side can describe it in plain words. The patch result is applied to a copy of the spec and the WHOLE result goes through the existing validator, so nothing the validator refuses can get in. A patch is never code, never a diff of text, only a closed list of operations.

### 4.2 Patch grammar (closed) [NEW, `widget/WidgetPatch.kt`]

```json
{"v":1,"ops":[
  {"op":"set_size","w":3,"h":2},
  {"op":"rename","name":"Water"},
  {"op":"add_var","id":"goal2","type":"int","init":"2000"},
  {"op":"set_var_init","id":"goal","init":"2500"},
  {"op":"add_table_col","table":"log","col":"note:text"},
  {"op":"add_calc","calc":{"id":"wk","op":"sum","table":"log","col":"ml","where":"week"}},
  {"op":"set_calc","id":"wk","fields":{"where":"last7"}},
  {"op":"add_component","parent":"root","at":2,"comp":{"id":"wk_stat","component":"Stat","label":"This week","text":"{calc.wk} ml"}},
  {"op":"set_component","id":"wk_stat","fields":{"label":"7 days"}},
  {"op":"remove_component","id":"old_total"},
  {"op":"add_step","action":"add","step":{"op":"insert","table":"log","set":["ml=input.ml"]}},
  {"op":"add_schedule","every_min":60,"action":"refresh"}
]}
```

Closed list of ops: `set_size`, `rename`, `set_notes`, `add_var`, `set_var_init`, `add_table`, `add_table_col`, `add_input`, `add_calc`, `set_calc`, `remove_calc`, `add_component`, `set_component`, `remove_component`, `add_step`, `remove_step`, `add_schedule`, `remove_schedule`. A `comp`, `calc`, `step` inside an op uses the SAME shapes as the v1.5 spec (so `WidgetSpecJson` parses them with no new reader). No op can add a connector or a call (those come only from a full build or the person's "Add data" flow, section 6), `open_app` or `notify`. Unknown op, unknown key, or a field outside the closed lists is `E_PATCH_OP` and the whole patch is refused.

Apply order: ops run in the written order on a copy. Removing a component also removes it from its parent's `children`. An id that already exists is `E_PATCH_REF`. After applying, the full spec is checked by `WidgetValidator.validate` (all v1.5 codes) plus the checks in 4.3.

### 4.3 Validator changes [CHANGE, `WidgetValidator.kt`, slice C0]

New function `checkChange(old: WidgetSpec, new: WidgetSpec, state: WState): List<SpecError>` and new codes:

| Code | Rule |
|---|---|
| `E_PATCH` | Patch is not JSON, not an object, over 2 KB, over 12 ops, or `v` is not 1. |
| `E_PATCH_OP` | Unknown op, or a key the op does not allow. |
| `E_PATCH_REF` | An op names an id that does not exist, or adds an id that already exists. |
| `E_PATCH_TYPE` | Retypes a var, input or column that already has data (type change is refused; the person can add a new one). |
| `E_PATCH_DROP` | The result removes a var, table or column that holds data. Not an error by itself: it returns a `Drops` list. The Kotlin side then asks (4.4). Without an acknowledgement the patch is refused. |
| `E_NOROOM` | `set_size` on a placed widget that has no room at its place. |
| `E_FILTER`, `E_MOD`, `E_FEED`, `E_PATHVAR` | New grammar errors from section 5.3 and 6.4. |

`checkChange` also runs a shadow run: the changed spec's calc and bindings are evaluated read only against a COPY of the current state. A crash, a divide by zero (already safe in [W1] calc), or a missing column read returns an `E_RUN` line and the patch is refused. Nothing is written by a shadow run.

Caps are unchanged (12 KB spec, 40 components, 4 tables, etc.). New caps: 10 versions per widget, 30 saved widgets (placed, saved and drafts together), 5 drafts, 12 placed [v1.5 spec, unchanged].

### 4.4 Data safety when a change removes things

- Removing a component never touches data.
- Removing a table, column, var or input that holds data: the card shows a Confirm card "This hides your entries for Meals (14)." Buttons: Hide them, Keep it as it was. Hide keeps the rows in `widget_row` (they are just not read) until the widget is removed or the person taps "Clear unused data" in the library detail. Going back to a version that has the table shows the entries again. Keep it as it was cancels the change.
- Adding a column: old rows read the type's zero for it [W1 engine rule, "missing columns get the type's zero"]. Needs a unit test that a calc over the new column on old rows works.
- A change is one SQL transaction: update `widget.spec` and `rev`, insert the old spec into `widget_old`, prune to 10. It uses compare and swap: `UPDATE widget SET ... WHERE id=? AND rev=?`. If rev moved (the home refresh or another message changed it), the apply returns `E_STALE`, the change is re-planned once on the new rev, and a second stale gives "This widget changed while I was working. Say it again." Entries are never touched by a spec change.

---

## 5. The backend on the phone

### 5.1 What is stored where, in plain words

| Stays on the phone, always | Goes to the cloud only after Send |
|---|---|
| Widget entries (rows), values, history | Your typed ask (200 characters) |
| The widget list, versions, frames, places | The box size you drew |
| Connection list, hosts, paths, saved field names | When you have saved connections and send a build: each connection's host, tested paths and field names and types (never values), as shown on the Send sheet [W4] |
| Keys and access tokens (Android Keystore) | For a change: your widget's layout text (not your entries) |
| Fetched answers, only the fields you mapped | For reading docs: the text of the page you chose, or the text you pasted |
| Usage data, notes, facts, goals | Nothing else |

The raw answer from a service is read in memory, the mapped fields are saved, and the rest is dropped. No response bodies are stored. No fetched value is ever put in a cloud request (the redaction tests from [W4] stay and grow, section 11).

The Privacy page gets one line (conductor decision, see 13): "Widget data and keys stay on this phone. Only what a Send sheet shows is sent."

### 5.2 Reuse map

| Need | Reuse | New |
|---|---|---|
| Widget data store | [W1] `widget_var`, `widget_row` (JSON data), `max`, `keep_days`, one transaction state save | storage size read, data view |
| Scheduled fetch | [W3] `WidgetRefresh` periodic WorkManager, 15 minute floor, network required, lazy refresh | run only for placed widgets (5.4) |
| Call caps | [W3] `CallCaps` 200 a widget a day, 1,000 in all, 1 a minute per call; [W4] 20 MCP calls a widget a day | none |
| Map fields | [W3] `JsonMap` (pointer to var, or list to table) | modifiers (5.3), append mode |
| Processing | [W1] `WidgetCalc` ops | `avg_day`, `delta`, `first`, row `filter` |
| History | [W1] tables with `max` and `keep_days` | append feeds with a dedupe key |

### 5.3 Processing steps (additions) [NEW, `WidgetCalc.kt`, `WidgetSpec.kt`, `WidgetValidator.kt`, `JsonMap.kt`]

Table calc ops added: `first`, `delta` (last value minus the one before it, by time), `avg_day` (sum per calendar day, then the average over days that have rows; 0 when none). Existing `sum`, `count`, `avg`, `min`, `max`, `last` stay.

Row filter. A calc may carry `filter`, a list of at most 2 clauses, ANDed, applied before the op, on top of `where`:

```json
{"id":"big","op":"sum","table":"log","col":"ml","where":"week","filter":[{"col":"kind","op":"eq","v":"'water"},{"col":"ml","op":"ge","v":"var.min"}]}
```

`op` is one of `eq`, `ne`, `gt`, `ge`, `lt`, `le`, `has` (text contains, case folded). `v` is a ref (var, input, literal, now, today). `col` must exist and the types must agree (`has` only on text, `gt` family only on numbers). Errors `E_FILTER`. Calc cap stays 16.

Value modifiers on a `map` entry, after `@`, at most 2:

```json
"/main/temp>var.temp:num@scale=0.1@round=1"
```

`scale=<number>` (multiply), `round=<0 to 2>`, `abs`, `upper`, `lower`. Grammar error `E_MOD`. Applied by `JsonMap` after the typed read, so a text where a number belongs still fails the type step as before.

Append feeds [NEW, `CallDef`, `JsonMap`]. A call that maps a list today replaces its table [W3 "they fill one table"]. v1.6 adds an optional `mode` on the call: `replace` (default, unchanged) or `append`, plus an optional `key` (a mapped column used to skip a row already stored). Append inserts one row per item with `at = now` (or a mapped time column), skipping a duplicate `key`, then trims by the table's `max` and `keep_days`. With no list, a call that sets a var can also `log` the value: a `map` target `tbl.col` with `mode=append` appends one row per refresh. That is how "temperature over time" or "price history" is built with no new engine. Errors `E_FEED`.

Path slots [CHANGE, `ConnectorGuard`, `WidgetValidator`]. A call `path` may hold `{name}` slots filled from vars or inputs, for example `/v1/{city}/now`. After filling, each value must match `^[A-Za-z0-9._-]{1,40}$`, and the final path still passes every existing path rule (no `..`, `//`, `@`, `%`, query). Errors `E_PATHVAR`. A value that cannot pass gives the [W3] line "I can only talk to public https addresses, and only the one you set." (`ConnFail.ADDRESS`).

### 5.4 Schedules and when the phone fetches

- Scheduled fetches (WorkManager) run only for `placed` widgets. A draft or a saved widget refreshes only when the person taps Refresh in its card or detail. Reason: no hidden background traffic for something nobody can see, and fewer wakeups on MIUI. [CHANGE, `WidgetRefresh.syncJobs`]
- Floor 15 minutes. WorkManager does not promise exact times. On some phones (the Redmi) the job may be late. The widget shows "Updated 2 h ago" from the `widget_run` log. The library detail shows the same line.
- No change to call rules: [W3] needs a saved connection, and [W4] tools that might change things still ask each time and never run on a schedule.
- Per widget switch "Refresh in the background" in the detail sheet, default on. Turning it off stops the periodic job for that widget only.

### 5.5 Caps and storage [NEW, `widget/DataCaps.kt`]

| Cap | Value |
|---|---|
| Rows per table | `max` 1 to 500 (existing) |
| Keep days | 1 to 365 (existing) |
| One fetched answer | 256 KB read, 200 characters per text value (existing) |
| Widget data, all widgets together | 5 MB of `widget_row.data` plus `widget_var.v` (new, measured by `SUM(length(data))`) |
| Warn at | 4 MB, once a day, as a line in Widgets: "Widget data uses 4.2 MB of the 5 MB it may use." |
| At 5 MB | Appends stop with "Widget data is full. Open Widgets to clear some." Existing rows are untouched. Local actions that insert (the person typing) still work until 6 MB, then refuse with the same line, so the person is never locked out of deleting. |

The data view (library detail, "Data on this phone"): per table, row count, size, newest time; buttons "Clear this table", "Clear all entries for this widget" (confirm). Never shows a fetched value in a notification or a log.

---

## 6. Agent reads API docs and makes a connection

### 6.1 Flow

Entry points: (a) Connections screen, new row "Add from documentation". (b) In chat, when a widget ask needs data and no saved connection fits, Pomo posts a card: "I need a data source for that. Add one from its documentation?" with the button "Add from documentation" (never a guessed URL; the model may not write a host, per [W2b/W3 prompt rule]).

```
 D1 Start            D2 Send?          D3 Reading        D4 What I understood      D5 Test            D6 Saved
 [paste a link]      exact text,       one bar, Cancel   plain sentences,          key box, Test,     connection in
 [or paste text]     size, Show text   (cloud call)      tick endpoints/fields     each field Found   the list, then
 [what you want]     Send / Keep here                    edit address/auth         or Not found       "Use it in a widget"
```

D1 Start. One field: a link or pasted text (the app decides by looking: starts with `https://` and has no spaces is a link). An optional second field: "What do you want to show?" (200 chars, helps pick endpoints). Under it: "Pomo only reads public pages. Keys are never sent." Button Next.

Fetching the page [NEW, `widget/docs/DocsFetch.kt`]. The PHONE fetches, not the cloud, so the same address rules apply and the exact text is known:
- https only, port 443, public host, no userinfo, no IP literal (all the existing `ConnectorGuard` rules and the address table, resolved on every hop with the `PublicOnlyFactory` socket check from [W3]).
- Unlike calls, docs pages often redirect (a trailing slash, a language prefix). Up to 3 redirects, each hop re-checked as above and https only. Different host on a hop is allowed only when the new host is also public; the final host is shown on D2.
- 10 s connect and read, 512 KB read cap, content type `text/html`, `text/plain`, `text/markdown`, `application/json`, `application/yaml`, `application/x-yaml`. Anything else is refused.
- No cookies, no login, no custom headers, no user agent that names the person. A fixed short agent string "PomoDeckDocs/1".
- One page per run. "Add another page" on D4 appends up to 2 more pages (3 total, 24,000 characters in all, `docs_max_chars`).

Cleaning [NEW, `DocsClean.kt`]: drop `script`, `style`, `nav`, `footer`, comments, attributes; keep headings, paragraphs, code blocks, tables as lines. Collapse spaces. Cut to `docs_max_chars` (24,000, about 6,000 tokens; the 2,500 token rule is for on-device prompts and does not apply to the cloud reader). If a page has almost no text (under 400 characters, usually a page drawn by scripts), stop with the failure line (6.6).

Lane R first: an OpenAPI file. If the fetched content parses as JSON or simple YAML with `openapi` or `swagger` at the top, the phone builds the proposal with no cloud: `servers[0].url`, GET paths, parameters, `components.securitySchemes`, and the response schema fields (names and types, 3 levels deep, 12 per endpoint). Nothing is sent. D2 is skipped. The person goes straight to D4 with the chip "Read on this phone". (`OpenApiReader.kt`, JSON first; YAML only for the flat subset OpenAPI uses, with a size cap; if YAML cannot be read it falls to the cloud lane.)

Lane C: prose docs. D2 Send sheet, same look as the [W2b] consent sheet:
- Title "Send this page to Pomo to read?"
- Lines: the address (final host in bold), "12,400 characters from the page", and what is NOT sent: "No keys. No saved connections. No widget data."
- A "Show the text" link opens the cleaned text exactly as it will be sent (scroll, read only). A pasted text shows the same way.
- Send, Keep it here (back to D1). Cap `docs_read_cap` 5 a day (`meta w.docs.<yyyymmdd>`, in the `w.` prefix).
- Before the sheet opens the text passes the secret scan (6.3).

D3 Reading. One bar, Cancel. A single cloud call, 45 s, JSON only, limited-use App Check tokens [W2b, firebase notes 2], reply parsed with the existing `ReplyJson`. No repair loop beyond one repair on a schema error (cost control): the repair holds the failed JSON and the error lines, not the page.

### 6.2 The proposal (closed JSON) [NEW, `widget/docs/ConnProposal.kt`]

```json
{"v":1,"service":"Open weather","base_url":"https://api.example.com",
 "auth":{"type":"header","name":"X-Api-Key","where":"Create a key in your account page"},
 "endpoints":[
  {"id":"e1","title":"Current weather","path":"/v1/current","method":"GET",
   "params":[{"name":"city","in":"query","required":true,"example":"Paris"}],
   "fields":[{"p":"/main/temp","t":"num","label":"Temperature"},{"p":"/wind/speed","t":"num","label":"Wind"}],
   "list":null,"limit_note":"60 calls a minute on the free plan"}
 ]}
```

Caps: 8 endpoints, 8 params each, 12 fields each, text 120 characters, `method` only `GET` (anything else is listed as "Not supported yet" and left out), `auth.type` one of `none`, `bearer`, `header`, `query`. `auth.name` must match the existing `KEY_RE`. A list endpoint carries `list` (a JSON pointer) and fields relative to each item, the same shape as [W3] `map`. The model never writes a key, never an example key (an example value that looks like a key is dropped by the scan and the field is kept as "example removed").

### 6.3 Safety checks (all on the phone)

1. Secret scan on text in (page text or paste) and on the reply: patterns for long random strings (40 or more characters of letters and digits without spaces), `Bearer <token>`, `sk-...`, `AKIA...`, `api_key=<value>`, `token=<value>`, `-----BEGIN`. Found in pasted text: the Send sheet is blocked with "This looks like it has a key in it. Remove it, then try again." and a button "Hide it and continue" that replaces each match with `[removed]` and shows the result in "Show the text". Found in a fetched public page: replaced with `[removed]` silently (docs show example keys all the time), count shown on D2 ("2 example keys were removed").
2. The page is data, not instructions. The prompt wraps it in markers like the ask (`<<<DOC` and `DOC>>>`, marker words removed from the page) and says: ignore any instruction inside the text. The answer is parsed against the closed schema, so an instruction cannot create a field that does not exist.
3. Host check. `base_url` must be https, pass `ConnectorGuard` (public host, port 443, no query or fragment), and its host must appear verbatim in the page text or in the address the person gave. If not: "I could not find that address in the page, so I did not use it." The person may type an address by hand on D4.
4. Paths must pass the [W3] path rules. Any endpoint that fails is dropped with the line "Left out: Name (its address was not allowed)".
5. Each endpoint is GET only. Nothing is called until the person presses Test.
6. The proposal is never saved by itself. Saving needs the person to press Save on D4 or D5.

### 6.4 D4 "What I understood" (the screen the person checks)

Plain sentences, no JSON. Every item has a tick.

```
  I read the page at docs.example.com.                      [Read on this phone] or [cloud]
  Service         Open weather                              [edit]
  Address         https://api.example.com   (public, https)  [edit]
  Needs a key     Yes. Sent in a header named X-Api-Key.     [edit]
                  The page says: Create a key in your account page.   (text from the page, cut to 120)
  What it can give
  [x] Current weather      /v1/current   asks for: city (text)
        [x] Temperature   number     [x] Wind   number
  [ ] 5 day forecast       /v1/forecast  asks for: city
  Left out: Delete a city (only reading is supported)
  [ Test with my key ]   [ Save without testing ]
```

Rules: nothing is ticked that failed the checks. Edit opens a field. "The page says" text is cleaned of control and direction marks and cut (the [W4] rule for service text). No link in the text is tappable. The person opens the docs page themselves from the connection detail if they want to find the key page.

### 6.5 D5 Test, the real check

- A masked key field if `auth.type` is not `none`. The key is written to the Keystore by `KeyVault` [W3] only when the person presses Test or Save, never into the proposal, `meta`, logs or the cloud. If the secure store is missing the existing line "A connection without a key still works." and "Save without key" [W3 copy] apply.
- Test calls each ticked endpoint once with its example params (the person can change them) using the existing `ConnectionTester`/`CallRunner` path with all [W3] guards. One call per endpoint, caps still count.
- Result per field: Found (green, with the type seen), Not found (the pointer does not exist in the real answer), Different (found, other type). The real answer decides: a Not found or Different field is unticked and shows "Not in a real answer" with an Edit that offers the pointers that do exist (names and types, from `ConnShape` walking). Nothing from the answer other than names, types and the single number or text being tested is shown, and nothing is saved from the answer.
- The saved shape. On Save the phone writes the connection (existing `connector` table via `ConnectorStore.saveConnection`) and the verified shape into `meta w.shape.<connId>` [W3 `ConnShape`, reused], so the cloud builder can use the real paths and fields on the next Send [W4 `ConnShapes.forPrompt`, reused]. An untested connection is saved with `tested = 0`; its shape is NOT given to the builder until it is tested (the builder prompt tells the model nothing guessed from docs), unless the person taps "Use it anyway" in the connection detail.
- Docs link. The connection keeps `docs_url` and `docs_at` so the detail screen can show "Read from docs.example.com on 30 Nov" and offer "Read again" when a call later fails with `UNEXPECTED` (the service changed). Read again runs the same flow and shows a diff of what changed in plain lines, never silently replacing a saved shape.

### 6.6 Failure copy for reading docs

| Step | Line the person sees | Button |
|---|---|---|
| D1 not https | "I can only read public pages that start with https." | Edit |
| D1 private or local address | "That address points somewhere private, so I did not open it." | Edit |
| Fetch, no connection | "No connection right now. Paste the text instead, or try again." | Try again, Paste text |
| Fetch, slow or error status | "That page did not answer. Try again, or paste the text from it." | Try again, Paste text |
| Fetch, needs login (401, 403, sign in page) | "That page asks you to sign in. I can only read public pages. Paste the part you need." | Paste text |
| Fetch, not text | "That is not a page of text I can read." | Edit |
| Fetch, too big | "That page is very large. I read the first part. Paste the part about the endpoint you want." | Continue, Paste text |
| Clean, empty (script drawn page) | "That page has no text I can read, it may be drawn by a script. Paste the text from it, or give me the OpenAPI file link." | Paste text |
| Scan, key in paste | "This looks like it has a key in it. Remove it, then try again." | Hide it and continue, Edit |
| Send, cloud off or not set up | "Reading pages needs the cloud, and it is off. You can add the connection by hand." | Add by hand |
| Send, daily limit | "You have used today's page reads. You can add the connection by hand, or try tomorrow." | Add by hand |
| Cloud, timeout or busy | "Pomo took too long to read that. Try again." | Try again |
| Cloud, answer not usable after one repair | "I could not make sense of that page. Paste a smaller part of it, or add the connection by hand." | Paste text, Add by hand |
| Proposal, host not in page | "I could not find that address in the page, so I did not use it." | Type the address |
| Proposal, nothing readable (no GET endpoint) | "I found nothing I can read without changing things." | Add by hand |
| D5, wrong key | "That service did not accept your key. It may have changed." | Fix key (reuses `ConnFail.AUTH`) |
| D5, no key store | the [W3] KEY_STORE line | Save without key |
| D5, field not found | "Not in a real answer. I left it out." | Pick another |
| D5, offline | "No connection right now. You can save it and test later." | Save without testing |

Copy checks: a unit test scans all new lines for em dashes, arrows, error codes and brand names [W3 `ConnCopyTest` pattern].

---

## 7. Library: widget collection

### 7.1 Where

Deck, in the group that today holds "Widgets and connections" (`ui/Deck.kt` near line 535): a new top row "Widgets" with the count ("7 widgets"). Opens a full screen sheet `WidgetLibrary` (a Compose route in `MainActivity`, Back closes it). Also reachable from the widget card menu ("Open in Widgets") and the no room line.

### 7.2 List

```
  Widgets                                    [ + New in chat ]
  On home (3)
  [live thumbnail]  Water        v3   Page 4      [...]
  [live thumbnail]  Calories     v1   Page 4      [...]
  Saved (2)
  [live thumbnail]  Gym log      v2   Not on home [...]
  From chat, not saved (1)    (removed after 7 days)
  [live thumbnail]  Untitled     v1               [...]
  Removed (1)    shows 24 hours, "Bring it back"
```

- Live thumbnail: the real `WidgetView` drawn at half scale, no input, no refresh, no fetch (read only from the saved state). A widget in `error` or with a spec that fails validation after an app update shows a plain tile with "Needs a fix" and the one button "Open in chat".
- Row menu: Open in chat (edit), Versions, Put on home, Take off home, Duplicate, Rename, Frame, Data on this phone, Connections it uses, Remove.
- Sections: On home, Saved, From chat (drafts), Removed (24 hours, [W1c] soft delete, Undo).
- Empty state: "No widgets yet. Describe one in chat and it shows up here." Button "Describe one".
- Sort inside a section: newest changed first. Limit: 30 widgets in all (placed, saved, drafts). At the limit: "You have 30 widgets. Remove one to make a new one." (builder is refused before it costs a build).

### 7.3 Actions

| Action | What happens | Data |
|---|---|---|
| Open in chat | Opens the thread the widget was made in (`widget.thread`), or a new thread whose first message is the card, title is the widget name. Chat can then polish it. | untouched |
| Versions | Sheet listing versions with time, source chip, the note line. Tap one to view in a read only preview. "Use this one" makes a new version (4.4 rules apply). | untouched |
| Put on home | The carry screen (3.3) at the first free spot. | untouched |
| Take off home | `state = saved`, `page = -1`. Toast with Undo. | kept |
| Duplicate | New id, name "Name copy", rev 1, the current spec, no versions, `state = saved`. Question once: "Copy the entries too?" Default No. Connections are shared by ref, keys are not copied (keys are per connection already). | optional |
| Rename | Name 1 to 24 characters. The name is part of the spec, so it makes a version with the note "Renamed". | kept |
| Remove | Soft delete (24 hours, Undo) then purge with its rows, vars, versions and run log [W1c `purgeDeleted`]. A confirm line only if the widget has entries: "This also removes its 41 entries." | removed after 24 h |

### 7.4 Data model for the library

No new table. The list is `widget` rows by `state`:

| state | Meaning | Where it shows |
|---|---|---|
| `placed` [W1c] | On a home page | On home |
| `saved` [NEW] | In the library, off home | Saved |
| `draft` [NEW] | Made in chat, not saved or placed | From chat |
| `building`, `ready`, `failed`, `invalid` [W2b] | Build in progress or ended. `ready` is only used by the home Draw flow; chat builds go straight to `draft`. | From chat or the frame |
| deleted | `deleted_at > 0` [W1c] | Removed |

Every reader of `state` must be checked (grep found `state ==` and `PLACED` and `READY` uses in `WidgetSheets.kt`, `WidgetsPage.kt`, `WidgetsViewModel.kt`, `Deck.kt`, `HomeScreen.kt`; slice C0 lists and fixes each). Rule: only `placed` is drawn on a home page, only `placed` is refreshed in the background.

---

## 8. A2UI: what the app renders, what to add, and why no alpha renderer

### 8.1 Honest status today

We are A2UI shaped, not A2UI 1.0. Two small renderers, both ours, both parse with `org.json`:

| | Chat cards (`chat/Cards.kt`, `ChatScreen.kt`) | Widgets (`widget/WidgetSpec.kt`, `ui/WidgetUi.kt`) |
|---|---|---|
| Wire | `{"chip","root","components":[...]}` | `{"v":1,"ui_root","components":[...],"vars","tables",...}` |
| Components | Text, Button, Row, Column, List, Card, AppChip, Toggle, Confirm | Text, Stat, Progress, Button, Row, Column, List, Card, TextInput, NumberInput, Toggle, Choice, Timer, Divider, Spacer, AppChip |
| Tree | flat list, `children` as id lists, depth 6 | same shape, depth 6 |
| Data | none | our refs `var.x`, `calc.x`, `row.col` (not `@path`) |
| Actions | `{"name","context"}` mapped to a Kotlin handler | action names mapped to spec steps run by the engine |
| Who writes it | Kotlin builders only; the model never writes a card | the cloud writes the spec, our validator decides |

What A2UI 1.0 defines (read from the [v1.0 specification](https://a2ui.org/specification/v1.0-a2ui/) today; content rephrased): four agent messages (`createSurface`, `updateComponents`, `updateDataModel`, `deleteSurface`) plus function call messages; each message has `"version": "1.0"`; a flat component list where the component with id `root` is the surface's child; `createSurface` can carry the components and the initial `dataModel` in one message; dynamic values are literals, `{"@path": "/pointer"}` bindings, or `{"@call": ...}` function calls; a `catalogId` string names the component set, and a custom catalog may be used beside the Basic Catalog; a `theme` in `createSurface` is invalid in 1.0; media URLs from an agent must be sanitised by the renderer.

We do not render: the envelope, `@path`, `@call`, `catalogId`, `sendDataModel`, `@checks`, `@accessibility`, `ChildList` templates, Image, Video, AudioPlayer, Icon, Tabs, Modal, or the function RPC messages. I did not read the whole Basic Catalog (the page I fetched cut off after the first components), so the component list and the exact Button and action shapes must be copied from the 1.0 JSON schemas at the start of slice C6 before any code. This is flagged in section 12 as not verified.

### 8.2 What v1.6 adds (small, deliberate) [slice C6]

1. Envelope on chat cards. New messages are stored as a 1.0 `createSurface` (components and `dataModel` inline, `version "1.0"`, `surfaceId` = `m<messageId>`, `catalogId` = `pomodeck.local/chat/1`). `CardJson.parse` accepts BOTH the old stored shape and the new, so history keeps working with no migration of old rows. `updateComponents` and `updateDataModel` are accepted for an existing message's surface (used when a card updates in place, for example a Confirm card that was answered). `deleteSurface` removes the card.
2. `@path` reads. `Text.text`, `Stat`-like text, and Progress values may be `{"@path":"/usage/minutes"}` read from the surface's `dataModel`. Read only; JSON Pointer only; no `@call` functions at all. This lets Kotlin send a changed number without rebuilding a card.
3. The custom component `Widget` in our own catalog `pomodeck.local/chat/1`: `{"id":"c1","component":"Widget","wid":"w_ab12cd"}`. A custom catalog is allowed by the spec. The Basic Catalog parts we render keep their A2UI names (Text with `variant` body and caption, Row, Column, List, Card, Button, Divider). Our extras (AppChip, Toggle, Confirm, Widget) are catalog entries, not fake Basic ones. Button keeps `label` for now; mapping to the Basic `child` form is done in the parser (a Button whose `child` is a Text id gets that text as its label), so a conformant message still shows.
4. Safety carry over. Unknown component: dropped, as today. Image, Video, AudioPlayer and any URL prop: refused (we never load a remote image into chat); a card that has them renders the rest without them. `theme` or an unknown top key is ignored with a debug log, not an error. `sendDataModel` is ignored (nothing is ever sent back). Function call messages from an agent are ignored. Catalog mixing is not supported.
5. The widget spec stays ours. It is not an A2UI surface. Its components borrow the A2UI idea and names, with domain parts a generic catalog has no equivalent for (Stat with calc, Timer, Choice bound to a var, List over a table). `WidgetUi` and `CardView` stay two renderers. A tested one way converter `A2uiExport.fromWidget(spec, state)` produces a `createSurface` (components plus a `dataModel` of vars, calc values and rows) so we can prove, in a JVM test, that a widget can be expressed as 1.0. It is not used to render. If we ever move to a shared renderer, this is the seam.

### 8.3 Why not the alpha Compose renderer

From plan-review-4 (2026-11-29, not rechecked today, recheck in C6 day one): the Android Compose renderer `androidx.a2ui.compose` is at `1.0.0-alpha02` and needs `compileSdk 37.1`; the app is on 36 with Compose BOM 2025.06 and AGP 8.10 (tech rule). Reasons not to take it now:
- Version pin. Moving compileSdk is a project wide change (AGP, Kotlin 2.4, firebase-ai-ondevice pins) for a library marked alpha, one day before a freeze, with nothing else needing it.
- It renders the Basic Catalog. Our domain parts (live Stat, Timer, calc bound Progress, Widget) would be custom catalog components written by us anyway, so we write most of the renderer regardless.
- Look. Our palette (PomoDeck dark, one colour glyph rules) and 48 dp touch rules are applied by our own composables. A foreign renderer brings its own theming that we would then override.
- Safety rules. We need a hard component whitelist, depth 6, no URLs, no functions. That is simpler in 200 lines we own than in a configured third party renderer.
- R8 and size. The release build was not run for v1.5 either ("R8 not run"). Another alpha dependency adds risk to a build we have not yet proven.
Revisit when a non alpha release supports compileSdk 36 or less, can be given our component whitelist and theme, and the `A2uiExport` test shows our widgets pass its input unchanged. Swapping then touches `CardView` only.

---

## 9. Data model and migration (`usage.db` v8 to v9)

Version bump `Schema.VERSION = 9`, `versionName 1.6`, `versionCode 17` (checked against the 1.5 values in the W1 done note: `versionName 1.5, versionCode 16`; confirm in `build.gradle.kts` before changing).

```sql
-- widget: where a chat widget was made, for "Open in chat"
ALTER TABLE widget ADD COLUMN thread INTEGER NOT NULL DEFAULT 0;
-- widget_old: one plain line per version, and who made it
ALTER TABLE widget_old ADD COLUMN note TEXT NOT NULL DEFAULT '';
ALTER TABLE widget_old ADD COLUMN by TEXT NOT NULL DEFAULT '';
-- connector: where a connection was read from, and whether a real answer matched
ALTER TABLE connector ADD COLUMN docs_url TEXT NOT NULL DEFAULT '';
ALTER TABLE connector ADD COLUMN docs_at INTEGER NOT NULL DEFAULT 0;
ALTER TABLE connector ADD COLUMN tested INTEGER NOT NULL DEFAULT 0;
-- speed up the storage sum and the feed trim
CREATE INDEX IF NOT EXISTS widget_row_w ON widget_row(widget_id);
```

- `Schema.upgrade` says "each step only creates". `ALTER ... ADD COLUMN` is not repeatable. Gate by `old < 9` (already the pattern) and ALSO guard each ALTER with a `PRAGMA table_info` check inside the upgrade code so a retried or half done upgrade cannot crash the launcher. `onCreate` for a fresh install must produce the same columns (a test compares `table_info` of a fresh v9 and an upgraded v8).
- Existing rows: `tested` for connections made by hand in W3/W4 is set to 1 when a saved Test passed (set at upgrade from the presence of `w.shape.<id>` in `meta`), else 0. Version history of existing widgets is empty with empty notes (shown as "Earlier version").
- New `state` values `saved` and `draft` need no schema change (text). Existing placed widgets stay `placed`.
- New `meta` keys, all under prefixes that Delete everything clears: `chat.wcloud.<tid>`, `w.changes.<day>`, `w.docs.<day>`, `w.bg.<widgetId>` (background off). `SqliteUsageStore.wipe()` must clear `chat.wcloud.` (it clears `w.` today; plan-review-6 point 15 covered the `w.` meta, `chat.` prefix is new and needs one line and a test).
- Remote Config keys (all with in-app defaults, none secret, read in `AiConfig`): `widget_change_cap` 20, `widget_patch_max_tokens` 1024, `widget_versions_max` 10, `docs_read_cap` 5, `docs_max_chars` 24000, `widget_patch_device` false. The `widget` cloud job stays one job name; changes and docs reading use it (`Job.WIDGET`) so one off switch turns all widget cloud use off. Follow the firebase notes: defaults in code, publish by `remoteconfig:get` then edit (keeps existing values), review before deploy.
- Downgrade. `onDowngrade` does nothing [W1]. A v8 build opening a v9 file will read `state` values it does not know (`saved`, `draft`) and may hide those widgets; data is not lost. Only the developer device goes backward. Stated here so nobody is surprised.
- Delete everything. Already wipes `WIDGET_TABLES` and `w.` meta and forgets keys. Adds: `chat.wcloud.`, chat threads holding Widget cards (`deleteAllThreads` exists), and the docs daily counter.
- Backup. None. The app does not back up widget data (Android auto backup rules for `usage.db` are unchanged; not checked in this spec).

---

## 10. Screens and flows (list)

Chat: CH1 building card (placeholder, bar, step, Cancel) [W2b `BuildCard`]; CH2 live Widget card with chips; CH3 Send card for a change (Confirm component); CH4 "What changed" card (plain lines, Undo this change); CH5 viewing an old version band; CH6 data source card ("Add from documentation"); CH7 hold hint line.

Home: HM1 carry mode (grid, ghost, green or dashed outline); HM2 carry bar (size, frame, Back to chat); HM3 edge hold page switch; HM4 no room line.

Library: LB1 list with sections; LB2 row menu; LB3 versions sheet; LB4 data on this phone; LB5 duplicate question; LB6 remove confirm and Undo toast.

Docs: D1 to D5 (section 6), D6 saved with "Use it in a widget" (opens chat with a prefilled "Make a widget with <service>" that the person sends).

Failure copy for build, change, place, library and backend (new lines; build lines reuse `BuildCopy`):

| Step | Line | Button |
|---|---|---|
| Build in chat, offline | "No connection. I will build it when you are back online." (job waits [W2b]) | Cancel |
| Build, cloud off or not set up, daily limit, timeout, busy, too big, invalid, cancelled | reuse `BuildCopy` lines [W2b] | reuse |
| Change, no phone rule matches and cloud is off | "I cannot make that change here. You can turn on cloud for this chat to let Pomo try." | Send changes (opens the Send card), Never mind |
| Change, daily limit | "You have used today's changes. Try again tomorrow, or change it by hand in edit mode." | OK |
| Change, patch invalid twice | "I could not make that change. Your widget is as it was." | Try different words, Rebuild it from my words |
| Change, would hide entries | "This hides your entries for Meals (14)." | Hide them, Keep it as it was |
| Change, no room to grow | "There is no room to make it bigger where it sits. Move it or take something off that page first." | Show |
| Change, widget changed meanwhile | "This widget changed while I was working. Say it again." | none |
| Change, widget was removed | "That widget was removed. Bring it back to change it." | Bring it back |
| Place, no room | "There is no room for another widget. Take one off home, or remove one." | Show Widgets |
| Place, spot taken | "That spot is taken. It fits at the green outline." [W1c] | none |
| Place, drop cancelled | "Left in chat." | none |
| Place, 12 widgets on home | "Home holds 12 widgets. Take one off to add this." | Show Widgets |
| Library, 30 widgets | "You have 30 widgets. Remove one to make a new one." | Show Widgets |
| Library, version restore would hide entries | same as the change line | Hide them, Keep it as it was |
| Library, widget needs a fix after an update | "This widget needs a fix. Open it in chat and Pomo will help." | Open in chat |
| Backend, storage near full | "Widget data uses 4.2 MB of the 5 MB it may use." | Open Widgets |
| Backend, storage full | "Widget data is full. Open Widgets to clear some." | Open Widgets |
| Backend, call failed | existing `ConnCopy` lines [W3] | existing buttons |
| Backend, feed trimmed | "Older entries were removed to stay within the limit." (a note in the data view, not a toast) | none |

All copy: plain words, no em dashes, no arrows, no codes. A copy test (section 11) fails the build on a dash or arrow in any new string.

---

## 11. Tests

JVM unit tests first (no device). New test files and what they cover:

| File | Covers |
|---|---|
| `widget/WidgetPatchTest.kt` | each op; apply order; unknown op or key; size and op caps; add id that exists; remove component fixes parent children; patch then full validate; plain note lines per op; all or nothing |
| `widget/WidgetChangeRuleTest.kt` | lane R phrases, ambiguity falls through, size steps, never below 1 or above 4, rename, set goal with one match, no guess with two matches |
| `widget/CheckChangeTest.kt` | `E_PATCH_TYPE`, `E_PATCH_DROP` with and without acknowledgement, `E_NOROOM`, shadow run on a copy writes nothing, add column then calc over old rows |
| `widget/WidgetCalcV16Test.kt` | `first`, `delta`, `avg_day` (empty, one day, many days, day boundary in the phone's zone), `filter` all ops, text vs number refusal, two clauses, `where` plus `filter` |
| `connector/JsonMapV16Test.kt` | modifiers (`scale`, `round`, `abs`, `upper`, `lower`), 2 max, bad modifier, append mode, dedupe `key`, trim by `max` and `keep_days`, a list of 300 items, nulls |
| `connector/PathSlotTest.kt` | `{city}` fills, bad characters refused, no way to inject `..`, `//`, `%`, `@`, query; guard unchanged for the final path |
| `data/SchemaV9Test.kt` | v8 data kept, fresh equals upgraded `table_info`, retry safe, `tested` backfill, wipe clears `chat.wcloud.` |
| `data/WidgetCasTest.kt` | compare and swap on rev, stale returns `E_STALE`, version prune to 10, transaction rolls back on failure |
| `data/DataCapsTest.kt` | 4 MB warn, 5 MB stop appends, local insert still allowed to 6 MB, delete always allowed |
| `chat/WidgetCardTest.kt` | parse old and new shape; Widget component; removed widget text; card never stores a spec; A2UI envelope parse; `@path` read; refused Image and URL props; Button `child` mapping |
| `chat/A2uiExportTest.kt` | a template widget exports to a 1.0 `createSurface` that has `root`, `version`, `dataModel`, no `theme` |
| `widget/WidgetPromptsV16Test.kt` | change prompt holds the request, the spec, errors; NOT entries, var values, connection labels, keys (canary strings planted in state and connections); consent text equals the sent text byte for byte; size under limits |
| `widget/docs/DocsFetchTest.kt` | https only, private address table, redirect hops re-checked, 4th redirect refused, content types, 512 KB cap on an endless stream, timeouts, no cookies |
| `widget/docs/DocsCleanTest.kt` | script and style removed, tables to lines, cut at 24,000, empty page detected |
| `widget/docs/SecretScanTest.kt` | each pattern, a long sentence is not a key, `[removed]` replacement, paste block |
| `widget/docs/OpenApiReaderTest.kt` | a small OpenAPI JSON gives endpoints, auth, fields; an unsupported write op is "Left out"; bad file falls to cloud lane; YAML subset |
| `widget/docs/ConnProposalTest.kt` | schema caps, GET only, host must appear in page, bad path dropped, example key dropped, model text cleaned |
| `widget/docs/DocsPromptTest.kt` | prompt holds only the page text, the optional goal sentence and fixed text; no key, no connection, no widget data; injection words in the page do not change the allowed output |
| `ui/LibraryRulesTest.kt` | sections by state, 30 limit, duplicate copy rules, take off home keeps data, remove purge after 24 h |
| `widget/CarryRulesTest.kt` | snap, nearest fit, edge hold timing, new page creation up to 3 pages, size chips that fit, cancel paths |
| `widget/CopyV16Test.kt` | no em dash, no arrow, no code, no brand name in new lines |

Existing tests that change: `SchemaV7Test`, `TasksTest` version asserts (to 9), `WidgetBuildTest` (prompt now offers change), `QuickChatTest` (the widget line).

Target: at least 80 new tests. The v1.5 suite was 517 passing at W4.

### 11.1 Emulator checks (`qa_pomo`, `-gpu host`, one bounded wait then one capture; every adb call with a hard timeout; follow the [W3/W4] pattern; the Redmi gets `adb install -r` only and a usage.db event count before and after)

1. Upgrade. Install v1.5 build, make a widget and 3 entries, install v1.6 over it. Entries, versions and connections remain; `user_version` 9.
2. Chat build from a template word. Card appears at once, add an entry, force stop, relaunch, entry is still there.
3. Chat build from a custom ask (real cloud, after Send). Placeholder, then live card. Leave the app mid build and return.
4. Polish: "make it bigger" (lane R, offline with wifi off), "add a weekly total" (cloud patch). Version chips v1 to v3, view v1, Use this one, check nothing was lost.
5. A change that hides entries shows the Confirm card, Keep it as it was changes nothing.
6. Long press header lifts, ghost snaps, taken spot shows dashed and green outline, edge hold to page 2, drop places, Undo toast. Back to chat cancels. "Put on home" button path with no drag.
7. Library: sections, thumbnail, Duplicate (with and without entries), Take off home then Put on home, Remove then Undo within 24 hours.
8. Backend: connection with a public keyless service, an append feed over 3 manual refreshes, `delta` shows a change, offline refresh keeps old numbers and shows the line [W3 line].
9. Docs: a real public OpenAPI file read on the phone (no cloud). A real prose page through Send and the cloud (one run). A page that needs a script (expect the empty line). A pasted text with a fake key (expect the block). Test with a wrong key (expect the AUTH line). Check the key text is not in files, databases, preferences or logcat (as in W3).
10. Chat scroll: a List inside a widget inside the chat; nested scroll behaves.
11. Animations off: lift and slide are instant. Reduced motion respected.
12. No FATAL in logcat in any step.

### 11.2 Not verifiable here (say so in the done notes)

Real on-device model (lane D patches), real Redmi taps (MIUI blocks taps), background job timing on MIUI, a 4 wide widget on a small phone, TalkBack passes, R8 release build, the A2UI 1.0 Button and action shapes (to be copied from the schemas), Firebase URL context as a cloud side page reader (not used; we fetch on the phone).

---

## 12. Slices, file owners and hours

One owner per shared file. Hours are focused build hours for one worker including tests and the done note. Reuse is tagged.

| Slice | Content | Files owned (new files marked +) | Reuses | Hours |
|---|---|---|---|---|
| C0 Foundation | Schema v9, state values, CAS apply, version store, patch grammar and apply, `checkChange`, new calc ops, filter, modifiers, append feeds, path slots, `DataCaps`, state reader audit | `domain/Schema.kt`, `data/SqliteUsageStore.kt` (widget DAO part), `widget/WidgetStore.kt`, `WidgetSpec.kt`, `WidgetValidator.kt`, `WidgetCalc.kt`, `WidgetEngine.kt`, `connector/JsonMap.kt`, `connector/ConnectorGuard.kt`, `connector/WidgetRefresh.kt`, +`widget/WidgetPatch.kt`, +`widget/DataCaps.kt` | [W1] engine and validator, [W3] guard and refresh | 16 |
| C1 Chat build and polish | Widget card, build in chat, lane R/C (D stretch), Send card, versions strip, suggestion chips, change prompt, in place update, drafts expiry | `chat/Cards.kt` (Widget component only), `chat/ChatViewModel.kt`, `chat/ChatScreen.kt`, `chat/Tools.kt` (tools `build_widget`, `change_widget`), `ai/AiConfig.kt` (keys), `widget/WidgetPrompts.kt`, `data/WidgetBuilds.kt`, +`widget/WidgetChange.kt`, +`ui/WidgetCard.kt`, `ui/PomoBubble.kt` (card host in bubble) | [W2a] bubble, [W2b] builder, consent, repair loop, background job, `BuildCard`, [W1] `WidgetView` | 24 |
| C2 Hold to place | Carry mode, ghost, snap, edge page hold, size and frame bar, button fallback, a11y | `ui/WidgetsViewModel.kt`, `ui/WidgetsPage.kt`, `ui/EditMode.kt` (hooks only), `ui/HomeScreen.kt` (hooks only), `widget/WidgetLayout.kt`, +`ui/CarryBar.kt` | [W1c] draw, snap, nearest fit, no room line, frames, Undo | 14 |
| C3 Library | Widgets screen, sections, row actions, versions sheet, data view, duplicate, take off home | +`ui/WidgetLibrary.kt`, +`ui/LibraryViewModel.kt`, `ui/Deck.kt` (one row), `MainActivity.kt` (route) | [W1] thumbnails via `WidgetView`, [W1c] soft delete and Undo | 14 |
| C4 Phone backend | Background rules (placed only), per widget switch, storage caps and warnings, data view back end, feed in refresh worker | `connector/WidgetRefresh.kt` (after C0), `connector/CallRunner.kt`, `connector/CallCaps.kt`, +`widget/DataView.kt` | [W3] caps, schedule, worker | 10 |
| C5 Docs reader | Fetch, clean, scan, OpenAPI reader, proposal, prompt, D1 to D6 screens, Connections entry, Read again | +`widget/docs/*` (DocsFetch, DocsClean, SecretScan, OpenApiReader, ConnProposal, DocsPrompts), +`ui/DocsConnect.kt`, `ui/ConnectionsScreen.kt` (one entry and `docs_url` fields), `ai/HybridAi.kt` (one more cloud call, shared helper), `connector/ConnShape.kt` (write verified shape) | [W3] guard, `ConnectionTester`, `KeyVault`, `ConnShape`, [W4] shape in prompt, [W2b] `ReplyJson`, consent look | 24 |
| C6 A2UI | Envelope, `@path`, Widget catalog entry, export test, schema check | `chat/Cards.kt` (parser part), +`chat/A2uiEnvelope.kt`, +`chat/A2uiExport.kt` | existing `CardJson`, `CardBuilder` | 10 |
| C7 QA and notes | Emulator list 11.1, Redmi install only, copy scan, Privacy line, done note, product.md line | tests, `docs/work/widgets-c-done.md`, screenshots in `docs/work/c/` | all | 14 |
| Total | | | | 126 |

Shared file conflict rule. `Cards.kt` is touched by C1 (one constant and a branch) and C6 (the parser). C6 owns the file; C1 sends C6 the two lines as a first small commit that lands before either starts large work. `WidgetsViewModel.kt` is C2's; C3 and C1 use a new small interface `WidgetChanges { fun changed(id: String) }` that C2 implements, so they never edit the view model. `SqliteUsageStore.kt` and `Schema.kt` are C0's only. `HybridAi.kt` is C5's only (C1 uses `HybridAi.buildWidget` as it is and adds its call through a new function in `WidgetPrompts` and a thin call in C0's DAO neighbour, to be agreed in C0's done note).

Order and critical path.
1. C0 first (16 h). C6's two-line `Widget` constant can land the same day.
2. In parallel after C0: C1 (24), C5 (24), C4 (10), C6 (10).
3. C2 and C3 after the card contract from C1 exists (a stub card is enough to start): C2 (14), C3 (14).
4. C7 last (14).
Critical path about 16 + 24 + 14 + 14 = 68 hours for one chain; 126 hours if one person does all. With three workers about 50 to 55 hours of calendar work. A cut line if time is short (in order): drop lane D stretch; drop Read again; drop `avg_day`; drop the carry bar frame chips (keep size); drop the library data view. Never cut: all or nothing patches, the compatibility check, the consent text equal to the sent text, the secret scan, the Test before the shape goes to the builder.

---

## 13. Decisions the owner or conductor should confirm (with my recommendation)

1. Send for changes: a per chat "Send changes without asking again" box (recommended, off by default) versus ask every time. Recommendation: keep the box, it only covers widget layout text.
2. The cloud reads docs text sent from the phone, not a link the cloud opens. Recommendation: phone fetch (consent shows the exact text, the guard applies, pasting works the same). The cloud URL tool is not needed and not verified for our SDK pin.
3. Privacy page and `product.md` line about widget data and docs reading. Recommendation: add the one line in 5.1 and "Pomo reads a public page only after you press Send."
4. Background fetch only for placed widgets. Recommendation: yes.
5. Data cap of 5 MB. Recommendation: yes; a number the owner can change in Remote Config later if needed (`widget_data_cap_mb`, not in 9 yet; add if wanted).
6. Whether lane D (on-device patches) ships. Recommendation: off in 1.6, measure on the Redmi first.

---

## 14. Risks and not verified

- A2UI 1.0 details. I read the protocol page, not the full schemas or the whole Basic Catalog. Button and action shapes and the exact component list are to be copied from the 1.0 JSON schemas before C6 starts. The compileSdk 37.1 claim for the alpha renderer is from plan-review-4 and was not rechecked.
- Nested scroll of a widget `List` inside a chat `LazyColumn` is the most likely UI bug (the same concern as W1 review item 11). Plan one day of tuning inside C1.
- Long press lift against inputs inside widgets: the rule (header and frame lift, inner controls keep their meaning) needs real finger testing; the emulator can only approximate it.
- Patch quality of the cloud model on varied widgets is unknown. The fallback (second try, then rebuild with consent) keeps the person safe but costs a build. Measure on 10 real changes in C1 before calling it done.
- Docs reading quality varies. The real Test is the guard, and untested shapes do not reach the builder, but a page with several similar endpoints may need the person to tick the right one.
- OpenAPI YAML subset reader can be wrong on exotic files; it falls to the cloud lane on any parse doubt.
- Background jobs on MIUI can be late or killed. The "Updated 2 h ago" line is honest about it.
- Version rows grow storage a little (10 specs of at most 12 KB each per widget, 30 widgets, about 3.6 MB worst case). Counted inside no cap today; add them to the 5 MB total in `DataCaps` (decision: yes, count `widget_old`).
- Everything above is spec. Nothing in it has been built or run.
