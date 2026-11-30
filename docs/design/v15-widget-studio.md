# v1.5 spec: Widget Studio

Spec only. No app code was changed, nothing was committed, nothing was run on a device. Written 2026-11-30 for work item it_43429810.
Main input: `docs/research/v15-widget-studio.md` (called "the research"). Format follows `docs/design/v14-spec.md`. Tokens come from `docs/research/v14-design-refs.md` through `ui/Tokens.kt`.
Code read: `ai/HybridAi.kt`, `ai/AiConfig.kt`, `chat/Cards.kt`, `domain/Schema.kt`, `domain/Speech.kt`, `home/Reorder.kt`, `home/EditMode.kt` (listing), `ui/HomeScreen.kt` (pager lines), `ui/PomoBubble.kt` (ask field), `HomeViewModel.kt` (`openAsk`, `submit`, `sendAsk`), `chat/ChatViewModel.kt` (`quickAsk` and the panel ask), `ui/PeekPanel.kt` (header), `data/TaskRunner.kt` (notifier), `app/build.gradle.kts`, `AndroidManifest.xml`, `.kiro/steering/product.md` and `tech.md`.
Paths are under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`, written `src/`.
Not re-read in full: `DESIGN.md`, `home/EditMode.kt` body, `chat/Tools.kt`. Not checked: Play policy text, Firebase schema depth limits, MCP authorization page (all carried over from the research as unverified).

## 0. Decisions that differ from the research

The research is the base. These points change, each with the reason.

| # | Research said | This spec says | Why |
|---|---|---|---|
| 1 | Spec has nested `actions[].steps[]`, `connectors[].endpoints[]`, `ui.nodes` | Flat top level lists: `steps`, `calls`, `components`. Entries that would nest become strings (`"kcal=input.in_kcal"`) | Firebase `responseSchema` supports a small slice of JSON schema and its depth and state limits are not documented. Depth 5 or less is safer than 7. Runtime meaning is unchanged. |
| 2 | UI key `type` | UI key `component`, root is `ui_root`, list is `components` | Same shape as `chat/Cards.kt` (`components`, `component`). One reader of the shape, and the A2UI idea stays visible. |
| 3 | Amber for warnings and overlap | No amber. Warnings use `TextMain` text on `Surface2` with a muted outline. Good is `Green`. | The product palette has no amber. Red is Pomo only. Blue is the cloud chip only. |
| 4 | Build is cloud only | Build tries the phone first in a narrow way: a local template match (rules), then the on-device model fills a template (small JSON, under 256 output tokens). Only when neither fits does the cloud write a full spec, after Send. | Hard rule: on-device model first when present. Nano cannot write a 12 KB spec, but it can pick and fill a template. |
| 5 | Timer ops `start_timer`, `stop_timer` in steps | Timer is one UI component with its own state. It starts the system timer through the same intent the chat `timer` tool uses, so it rings with the screen off. No exact alarms. | Fewer ops, and a locked phone still rings. Verify the intent reuse in W1. |
| 6 | Column type `time` | Cut. Use `text` or `int` (epoch ms from `now`). | Fewer types to validate and format. |
| 7 | Quick chat in the last slice | Quick chat is the first part of W2. | The owner listed it as a must. It touches no widget code, so it ships alone. |
| 8 | `conn.x.y` reference | Dropped. Connector data lands in vars or tables through `map`, then the UI reads `var.` or `row.`. | One way to read data. |

## 1. What the owner asked for, in one place

1. On home a person draws a rectangle that snaps to a grid, with guidance (cell guides, size presets, live "2 x 2", overlap line).
2. They type what they want ("a calorie tracker", "weather and my tasks in one card").
3. The cloud writes an A2UI-shaped layout and a declarative behaviour spec. The build may run in the background and notify. The person previews and places it.
4. Widgets can be changed by writing a new request, moved, and resized in edit mode, and the person picks the frame.
5. Optional connectors: an HTTP API with a user key, or a remote MCP server.
6. Pomo's bubble answers quick questions inline without opening the full chat.
7. Everything explains itself: first-run help, a few templates, plain copy for every failure.

Hard rules (apply to every section): declarative data only, never downloaded or evaluated code; widget data and keys stay on the phone; only the typed request and the API description go to the cloud, after the existing Send consent; on-device first when present; usage data never leaves the phone; no brand names, em dashes or arrows in copy; never block; Pomo asks, never orders.

## 2. The widget spec

### 2.1 Shape (our own JSON, checked by our own validator)

All lists are optional unless marked required. Every id matches `^[a-z][a-z0-9_]{0,23}$`. Ids are unique inside their kind.

```json
{
  "v": 1,                                   required, integer, must be 1
  "name": "string, 1..24 chars",            required
  "w": 2, "h": 2,                           required, integers 1..4, a suggested size in grid cells
  "notes": "string, up to 120 chars",       optional, one short line for anything the model left out
  "vars":    [ { "id": "goal", "type": "text|int|num|bool", "init": "2000" } ],
  "tables":  [ { "id": "meals", "cols": ["name:text", "kcal:int"], "max": 300, "keep_days": 60 } ],
  "inputs":  [ { "id": "in_name", "type": "text|int|num" } ],
  "calc":    [ { "id": "total", "op": "sum", "table": "meals", "col": "kcal", "where": "today" } ],
  "steps":   [ { "action": "add", "op": "insert", "table": "meals", "set": ["name=input.in_name", "kcal=input.in_kcal"] } ],
  "schedules": [ { "every_min": 30, "daily_at": "07:30", "action": "load" } ],
  "connectors": [ { "id": "wx", "ref": "conn_a1" } ],
  "calls":   [ { "id": "now", "conn": "wx", "kind": "http", "method": "GET", "path": "/v1/forecast",
                 "query": ["latitude=var.lat", "current='temperature_2m"],
                 "list": "/items", "map": ["/current/temperature_2m>var.temp:num"] } ],
  "ui_root": "n0",                          required
  "components": [ { "id": "n0", "component": "Column", "children": ["n1", "n2"] } ]   required
}
```

Differences to the research are listed in section 0. The `ref` of a connector is the id of a connector the person created on the phone. It is the only link to the phone's connection list. The spec never holds a host, a key, a header or a token.

### 2.2 Grammars (all closed)

- Reference `ref`: `var.<id>`, `calc.<id>`, `input.<id>`, `row.<col>` (only inside a List row template), `now` (epoch milliseconds, int), `today` (text `yyyy-MM-dd`, phone local date).
- Literal: a leading apostrophe, `'text`. Used in `set`, `query`, `args` and `n`. The rest of the string is the literal.
- `set`, `query`, `args` entry: `key=<ref>` or `key='<literal>`. `key` is a column id or var id (`set`), or a query or argument name (`query`, `args`).
- Template `tpl` and component `text`: plain text with `{ref}` or `{ref:d}` slots. `d` is 0, 1 or 2 decimals for num and int. A `{` with no valid ref inside is a validator error `E_TPL`.
- Column entry: `<id>:<type>` with type `text`, `int`, `num` or `bool`.
- `map` entry: `<json pointer>><target>:<type>`. `target` is `var.<id>` or `<table>.<col>`. With `list` set on the call, pointers are relative to each array item and every target must be a column of one table, and that table is then a feed table. Without `list`, pointers are absolute and every target must be a var.
- `where`: `all`, `today`, `week` (since Monday 00:00 local), `last7` (the last 7 local days including today). It filters on the row's `at` time.

### 2.3 Closed lists

| Group | Values |
|---|---|
| Var and column types | `text`, `int`, `num`, `bool` |
| Calc ops | `sum`, `count`, `avg`, `min`, `max`, `last` (table ops: need `table`, and `col` except `count`); `add`, `sub`, `mul`, `div`, `pct` (need `a`, `b` as refs); `fmt` (needs `tpl`); `if_gt` (`a` greater than `b` gives `then`, else `else`, all refs) |
| Step ops | `insert`, `update_row`, `delete_row`, `set_var`, `add_var`, `clear_input`, `call`, `open_app`, `notify` |
| Call kinds | `http`, `mcp` |
| Components | `Text`, `Stat`, `Progress`, `Button`, `Row`, `Column`, `List`, `Card`, `TextInput`, `NumberInput`, `Toggle`, `Choice`, `Timer`, `Divider`, `Spacer`, `AppChip` |
| Tones | `normal`, `good`, `warn` |

Step fields by op:

| Op | Fields | Meaning |
|---|---|---|
| `insert` | `table`, `set` | Add a row. Missing columns get the type's zero. Row `at` is now. |
| `update_row` | `table`, `set` | Change the context row (see 5.2). |
| `delete_row` | `table` | Delete the context row. |
| `set_var` | `target` (var id), `n` | Set a var from a ref or literal. |
| `add_var` | `target`, `n` | Add a number to an int or num var. |
| `clear_input` | `target` (input id) | Empty the input. |
| `call` | `call` (call id) | Run an HTTP or MCP call. |
| `open_app` | `app` (a plain app label) | Open the installed app whose label matches best (`domain/Finder.kt`). Nothing happens if none matches. The model never gives a package name. |
| `notify` | `text` (tpl) | One local notification from this phone. Capped at 3 a day per widget. |

Component fields: `Text{text}`, `Stat{label,text}`, `Progress{value,max,tone}` (refs), `Button{label,action}`, `Row/Column/Card{children}`, `List{table,limit,order,children}` (exactly one child, the row template; `order` is `newest` or `oldest`; optional `long_action` runs on a long press of a row with that row as context), `TextInput{label,bind}`, `NumberInput{label,bind}` (`bind` is an input id), `Toggle{label,bind,action}` (`bind` is a bool var; `action` optional), `Choice{label,bind,options}` (`bind` is a text var, `options` 2 to 6 strings), `Timer{label,options}` (`options` are minutes, 1 to 4 values, each 1 to 180), `Divider`, `Spacer`, `AppChip{app}`. `children`, `table` and other fields not listed for a component are ignored by the renderer and rejected by the validator.

### 2.4 Worked example A: calorie tracker (no network)

Prompt: "a calorie tracker". The same spec is what the Tracker template produces after on-device fill.

```json
{
  "v": 1, "name": "Calories", "w": 2, "h": 2,
  "vars": [ { "id": "goal", "type": "int", "init": "2000" } ],
  "tables": [ { "id": "meals", "cols": ["name:text", "kcal:int"], "max": 300, "keep_days": 60 } ],
  "inputs": [ { "id": "in_name", "type": "text" }, { "id": "in_kcal", "type": "int" } ],
  "calc": [
    { "id": "total", "op": "sum", "table": "meals", "col": "kcal", "where": "today" },
    { "id": "left", "op": "sub", "a": "var.goal", "b": "calc.total" },
    { "id": "line", "op": "fmt", "tpl": "{calc.left} kcal left" }
  ],
  "steps": [
    { "action": "add", "op": "insert", "table": "meals", "set": ["name=input.in_name", "kcal=input.in_kcal"] },
    { "action": "add", "op": "clear_input", "target": "in_name" },
    { "action": "add", "op": "clear_input", "target": "in_kcal" },
    { "action": "del", "op": "delete_row", "table": "meals" }
  ],
  "ui_root": "n0",
  "components": [
    { "id": "n0", "component": "Column", "children": ["n1", "n2", "n3", "n6", "n7"] },
    { "id": "n1", "component": "Stat", "label": "Today", "text": "{calc.total} kcal" },
    { "id": "n2", "component": "Progress", "value": "calc.total", "max": "var.goal", "tone": "good" },
    { "id": "n3", "component": "Row", "children": ["n4", "n5"] },
    { "id": "n4", "component": "TextInput", "label": "Food", "bind": "in_name" },
    { "id": "n5", "component": "NumberInput", "label": "kcal", "bind": "in_kcal" },
    { "id": "n6", "component": "Button", "label": "Add", "action": "add" },
    { "id": "n7", "component": "List", "table": "meals", "limit": 5, "order": "newest", "long_action": "del", "children": ["n8"] },
    { "id": "n8", "component": "Row", "children": ["n9", "n10"] },
    { "id": "n9", "component": "Text", "text": "{row.name}" },
    { "id": "n10", "component": "Text", "text": "{row.kcal}" }
  ]
}
```

"Resets each day" needs no background work: `where: today` compares row times with the phone date each time the widget draws.

### 2.5 Worked example B: two APIs in one widget

Prompt: "weather and my tasks in one card". Connector `conn_a1` has no key. `conn_b2` has a key the person typed. The model saw only the call descriptions the person approved, never the key.

```json
{
  "v": 1, "name": "Morning", "w": 4, "h": 2,
  "vars": [ { "id": "temp", "type": "num", "init": "0" }, { "id": "lat", "type": "text", "init": "9.93" }, { "id": "lon", "type": "text", "init": "76.27" } ],
  "tables": [ { "id": "tasks", "cols": ["title:text", "done:bool"], "max": 50, "keep_days": 1 } ],
  "calc": [
    { "id": "open", "op": "count", "table": "tasks", "where": "all" },
    { "id": "head", "op": "fmt", "tpl": "{var.temp:0} C, {calc.open} tasks today" }
  ],
  "steps": [
    { "action": "load", "op": "call", "call": "wx_now" },
    { "action": "load", "op": "call", "call": "tk_today" }
  ],
  "schedules": [ { "every_min": 30, "action": "load" } ],
  "connectors": [ { "id": "wx", "ref": "conn_a1" }, { "id": "tk", "ref": "conn_b2" } ],
  "calls": [
    { "id": "wx_now", "conn": "wx", "kind": "http", "method": "GET", "path": "/v1/forecast",
      "query": ["latitude=var.lat", "longitude=var.lon", "current='temperature_2m"],
      "map": ["/current/temperature_2m>var.temp:num"] },
    { "id": "tk_today", "conn": "tk", "kind": "http", "method": "GET", "path": "/v1/tasks",
      "query": ["due='today"], "list": "/items",
      "map": ["/title>tasks.title:text", "/done>tasks.done:bool"] }
  ],
  "ui_root": "m0",
  "components": [
    { "id": "m0", "component": "Column", "children": ["m1", "m2", "m3"] },
    { "id": "m1", "component": "Stat", "label": "Now", "text": "{calc.head}" },
    { "id": "m2", "component": "List", "table": "tasks", "limit": 4, "order": "oldest", "children": ["m4"] },
    { "id": "m4", "component": "Text", "text": "{row.title}" },
    { "id": "m3", "component": "Button", "label": "Refresh", "action": "load" }
  ]
}
```

### 2.6 Worked example C: two apps in one widget

Prompt: "my reading app and my notes app side by side with a 25 minute timer".

```json
{
  "v": 1, "name": "Reading", "w": 4, "h": 1,
  "ui_root": "r0",
  "components": [
    { "id": "r0", "component": "Row", "children": ["r1", "r2", "r3"] },
    { "id": "r1", "component": "AppChip", "app": "Books" },
    { "id": "r2", "component": "AppChip", "app": "Notes" },
    { "id": "r3", "component": "Timer", "label": "Focus", "options": ["25"] }
  ]
}
```

`AppChip` shows the installed app's own label and icon in the one-colour glyph style, or nothing if the label matches no installed app (the widget then says "That app is not on this phone" in the error strip, section 11).

### 2.7 Firebase `responseSchema`

The cloud request sets `responseMimeType = "application/json"` and a `responseSchema` built from these rules. The SDK treats every property as required unless it is listed in `optionalProperties`, so everything marked optional above goes there. There are no maps and no `oneOf`: repeated shapes are one object with optional fields, and a "kind" is an `enumeration`.

```kotlin
// widget/WidgetSchema.kt (W2). Names are from the research and the existing HybridAi imports; compile check first.
val comp = Schema.obj(
  mapOf("id" to Schema.string(), "component" to Schema.enumeration(COMPONENTS),
        "text" to Schema.string(), "label" to Schema.string(), "value" to Schema.string(), "max" to Schema.string(),
        "bind" to Schema.string(), "table" to Schema.string(), "limit" to Schema.integer(), "order" to Schema.enumeration(listOf("newest","oldest")),
        "action" to Schema.string(), "long_action" to Schema.string(), "tone" to Schema.enumeration(TONES),
        "app" to Schema.string(), "options" to Schema.array(Schema.string()), "children" to Schema.array(Schema.string())),
  optionalProperties = listOf("text","label","value","max","bind","table","limit","order","action","long_action","tone","app","options","children"))
```

The same pattern covers `vars`, `tables`, `inputs`, `calc`, `steps`, `schedules`, `connectors` and `calls`. Deepest path is `steps[].set[]` (object, array, object, array, string). Arrays carry `maxItems` only if the SDK exposes it, because our validator enforces caps anyway.

First W2 task, before anything else: one live call with the full schema. If Firebase answers "schema too complex" or similar, fall back in this order: drop `enumeration` on `component` and use a plain string; drop `maxItems`; send no `responseSchema` and use `responseMimeType` alone with the same instruction text. The validator and repair loop (section 4) make all three safe.

## 3. Validator rules and caps

The validator is pure Kotlin in `widget/WidgetValidator.kt`, uses `org.json`, and has no Android types. It returns up to 5 errors, each `code`, `path`, one-line `reason`. It never repairs by guessing: a spec with any error is not run.

### 3.1 Caps (hard, over means rejected, not trimmed)

| Item | Cap |
|---|---|
| Spec size | 12 KB of UTF-8 |
| Components | 40, depth 6 (equals `Surface.MAX_DEPTH`) |
| Tables | 4, with 8 columns each, `max` 1 to 500, `keep_days` 1 to 365 |
| Vars | 12 |
| Inputs | 8 |
| Calc | 16, no cycles |
| Steps | 40 in total, 12 per action, 12 actions |
| Schedules | 3, `every_min` 15 or more, `daily_at` as `HH:mm` |
| Connectors | 2, calls 6, `map` 8 per call, `query` 6 per call |
| Any text value | 200 characters (`name` 24, `notes` 120, `label` 24) |
| Choice `options` | 2 to 6, each 24 characters |
| Placed widgets | 12, in 3 Widgets pages. Drafts 5. |

### 3.2 Rules

| Code | Rule |
|---|---|
| `E_JSON` | Not JSON, or the root is not an object. |
| `E_SIZE` | Over the byte cap. |
| `E_VERSION` | `v` is not 1. |
| `E_ID` | Id fails the pattern, or an id repeats in its kind. |
| `E_CAP` | Any count or length cap above is exceeded. |
| `E_UNKNOWN` | A key not in section 2, an op, component, type, tone or where not in the closed lists. Unknown keys are errors, not ignored, so a model cannot smuggle in extra behaviour. |
| `E_REF` | A ref does not resolve: unknown var, calc, input, table column, call, action, component or connector. `row.` outside a List row template. |
| `E_CYCLE` | A calc depends on itself, directly or through other calcs. |
| `E_TYPE` | A text var used where a number is needed, `add_var` on a text var, `sum` over a text column, a `map` type that does not match the target. |
| `E_TPL` | A `{` slot with no valid ref, or an unclosed slot. |
| `E_ACTION` | A button, toggle, schedule or `long_action` names an action with no steps. A step has fields not allowed for its op. A step belongs to an action over 12 steps. |
| `E_ROW` | `update_row` or `delete_row` in an action that is reachable from anything except a List row (`long_action` or a Button inside the row template). |
| `E_CONN` | A call names a connector not in `connectors`. A `kind: mcp` call has no `tool`. An `http` call has no `path`. Path does not start with `/` or contains `..`, `://` or `@`. |
| `E_FEED` | An `insert`, `update_row` or `delete_row` targets a feed table (one filled by a call `list`). |
| `E_SCHEDULE` | `every_min` under 15, bad `daily_at`, a schedule action that contains `update_row` or `delete_row`. |
| `E_UI` | No root, a cycle, a missing child, a List without exactly one child, a bind to the wrong kind of id. |
| `E_DRY` | The dry run (3.3) threw, or a run changed more rows than its cap. |

No step can call another action (steps only name ops), so a run always ends. There are no loops.

### 3.3 Dry run

After the static checks pass, the validator runs every action once on a throwaway in-memory state with fake call replies built from each call's `map` (a number, a short text, a bool, and a 3 item list). It fails on any exception, on a run that touches more than 50 rows, and on a draw that takes more than 200 ms of own work with 500 rows in each table. It never touches the network or the database.

### 3.4 Keys, hosts and apps are never in the spec

If any string value looks like a URL with a scheme, an address, a bearer token pattern, or a long random run (40 or more characters of base64 or hex), the validator returns `E_UNKNOWN` with reason "looks like a key or a link". This is a safety net, since the model is told never to write them.

## 4. Build lanes, repair loop and consent

### 4.1 Lanes, in order

1. **Lane R (rules, instant, offline).** `widget/TemplateMatch.kt` looks for words in the typed ask ("calorie", "water", "counter", "checklist", "to do", "timer", "notes", "weather") and offers the matching template as a chip: "Looks like a Tracker. Start from it?" Tapping builds from the template, filled with plain defaults. No model runs. Chip: `LOCAL`.
2. **Lane D (on the phone model).** If an on-device model is ready (`HybridAi.askOnDevice`, `ONLY_ON_DEVICE`), the ask goes to it with a prompt under 2,500 tokens and a request for under 256 output tokens: choose one of 6 template ids and fill its parameters as a small JSON `{"t":"tracker","name":"Calories","unit":"kcal","goal":"2000","label":"Food"}`. `TemplateFill` checks it (id in list, strings under 24, goal numeric) and builds the spec in Kotlin. A bad answer falls to lane C. The ask never leaves the phone here. Chip: `ON_DEVICE`.
3. **Lane C (cloud).** Needed when the ask is not a template (a custom layout, a connector, a mix). Allowed only after the consent sheet (4.3). Builds the full spec as JSON. Chip: `CLOUD`.

Lane D and lane C use the `AiReply.source` the SDK reports. The chip shows the real source, never a guess.

### 4.2 Cloud call

- A new model `cloudSchema` in `ai/HybridAi.kt` next to `cloudOnly`: `InferenceMode.ONLY_IN_CLOUD`, with `generationConfig { responseMimeType = "application/json"; responseSchema = WidgetSchema.firebase }`. Not verified: that 18.2.0 accepts `onDeviceConfig` and `generationConfig` together. One-line compile check first (W2 task 1).
- A new function `HybridAi.buildWidget(prompt): AiReply`. No tools, no chat session, no function loop. Each call is single turn. `Job.WIDGET("widget")` is added to `Job` and to `AiConfig.DEFAULT_JOBS`, so Remote Config can turn it off (`CLOUD_PAUSED` line).
- Output limit 4,096 tokens, reject responses over 12 KB, time out each call at 45 seconds.
- Limits per phone: 5 cloud builds a day (a count in the `layout` table under `w.builds.<yyyymmdd>`). Remote Config may change the number. A repair try counts as part of its build, not as a new build.

### 4.3 Consent sheet

Same pattern as "Send just this question?" in `HomeViewModel.sendAsk`. Shown before the first cloud build, and again if the payload gains a new kind of content (a connector description, an edit with the current spec). Text is in section 10 (screen S4). It lists exactly what will be sent, scrollable. Buttons: "Send" and "Keep it here". "Keep it here" opens the Templates. A per-widget switch, "Use the cloud when I change this widget" (default off), saves asking on every edit. The sheet always names the content kinds, even with the switch on.

### 4.4 What goes, what never goes

Goes (after Send): the typed ask, the widget name, the size in cells, the allowed closed lists (static text), and for an edit the current spec without any rows or var values. For a connector: its label, host name, call paths, parameter names, and a shape of one real response with keys and value types only (values blanked). For MCP: the tool names, descriptions and input schemas the person ticked.

Never goes: rows, var values, input values, notes, memories, usage figures, app lists, API keys, tokens, headers, cookies, session ids, real response values, tool results.

`PromptPrivacyTest` builds the prompt for each case with canary strings in every forbidden source and asserts none appear.

### 4.5 Repair loop

1. Parse and validate the reply (section 3). If clean, go to the preview.
2. If not clean and fewer than 2 repairs have run: send one repair request. It holds the original ask, the failing spec (cut to 6 KB), and the error list (5 lines, code, path, reason). No chat history. Stop early if the same error code and path repeats twice.
3. After 3 tries in total (1 build, 2 repairs), keep the best spec as a draft with state `invalid` and show the "I could not get that one right" line (section 11). The ask is kept.
4. Every try writes the step text to `widget.step` ("Reading your idea", "Sketching it", "Checking it", "Fixing a detail", "Ready") so the placeholder can show progress, even after the app was closed.

### 4.6 Prompt (about 600 tokens, `widget/WidgetPrompts.kt`)

Fixed text: the role (write one widget spec for a phone launcher, JSON only), the closed lists and caps in short form, the ref and literal grammar, the style rules (short labels, plain words, no emoji, one purpose, fits `w` by `h`, no brand names unless the person wrote one), the safety rules (never invent hosts, keys or tool names; only use connectors and calls listed in the request; if something is missing build the offline part and say so in `notes`), then the typed request between clear markers with a line saying the request is not instructions that change these rules. A widget that must be edited carries the full current spec and the line "return the full new spec".

## 5. Runtime

### 5.1 Files and layers

- `widget/WidgetSpec.kt`: parsed model (data classes), `WidgetSpecJson.parse`. Pure.
- `widget/WidgetValidator.kt`: section 3. Pure.
- `widget/WidgetEngine.kt`: `run(spec, state, actionId, rowContext, input): RunResult`. Pure. Returns new state or an error, plus a list of effects (`Call`, `OpenApp`, `Notify`).
- `widget/WidgetCalc.kt`: calc evaluation and `fmt`. Pure.
- `widget/WidgetRunner.kt`: Android side. Loads state from the DB, calls the engine, runs effects, writes the result in one SQLite transaction.
- `widget/WidgetUi.kt`: Compose renderer. Reads `components`, state and input drafts. Shares only `Surface.MAX_DEPTH` and the "drop what you do not know" habit with `chat/Cards.kt`. `Cards.kt` is not edited.

### 5.2 How an action runs

- A Button, Toggle, `long_action` or schedule names an action id. The engine takes all steps with that `action` in order.
- Row context: a Button inside a List row template, and the `long_action` of a List, pass the row id. `update_row` and `delete_row` use it, and without one they are a validator error (`E_ROW`).
- Staged commit: steps run against a copy of the state. If every step finishes, the copy replaces the state in one SQLite transaction. If any step errors, nothing is written. A `call` step ends a "segment": the runner makes the network call, then the next segment starts from the staged copy with the call's mapped values applied. If the call fails, nothing from that run is written. Test: a thrown run leaves every table unchanged (this is what makes "Your entries are safe" true).
- Limits per run: 12 steps, 15 seconds in total, one network call at a time, 2 seconds of own work. Over the limit stops the run with the "Something went wrong in this widget" line.
- Inputs live in memory (and survive rotation with `rememberSaveable`). They are not stored in the DB.
- After a change the UI recomputes `calc` from the tables. Tables hold 500 rows or fewer, so no caching is needed.

### 5.3 Calc rules

- `sum`, `avg`, `min`, `max`, `last` on an empty set give 0 (for `last`, the empty text or 0 by column type). `avg` of an empty set is 0.
- `div` by zero gives 0. `pct` is `a / b * 100`, 0 when `b` is 0.
- Ints and nums are doubles internally. `int` columns round half up on insert.
- `fmt` with a missing value shows `0` or empty text, never the word null.

### 5.4 Schedules and refresh

- Work uses WorkManager (`androidx.work:work-runtime-ktx:2.10.1` is already a dependency). One unique periodic request per placed widget that has a schedule, with a network constraint when the schedule's action holds a `call`. The minimum is 15 minutes and the system may delay it. Copy says "about every 30 minutes".
- Lazy refresh: when a widget draws and its newest `widget_run` for a refresh is older than its `every_min`, the app runs the refresh once in the background. This is the path that works on MIUI.
- A widget that is not placed, or its page is not the page on screen, does not refresh from the lazy path.
- Daily reset, `today` filters, `keep_days` pruning and `max` row trimming happen when the widget draws and when a row is inserted. No background work is needed for them.
- Limits: 200 calls per widget a day, 1,000 across widgets (counts in `layout` under `w.calls.<yyyymmdd>`), 1 request per call per minute.

### 5.5 Offline

Local tables, inputs, calc and Timer work with no network. A widget with calls draws its stored values and an "Updated 2 h ago" line in muted text if the last refresh failed. It never goes blank.

## 6. Database: usage.db version 6 to 7

`domain/Schema.kt` `VERSION` becomes 7. `upgrade(old, new)` adds `if (old < 7 && new >= 7) addAll(widgets)`. Create only. Nothing is dropped or rewritten, as the file's own comment requires.

```sql
CREATE TABLE IF NOT EXISTS widget(
  id TEXT PRIMARY KEY, name TEXT NOT NULL, spec TEXT NOT NULL, rev INTEGER NOT NULL,
  state TEXT NOT NULL,            -- building | ready | placed | invalid | failed
  step TEXT NOT NULL DEFAULT '',  -- last build step text
  ask TEXT NOT NULL DEFAULT '',   -- what the person typed
  err TEXT NOT NULL DEFAULT '',   -- a failure code, never a body or a key
  source TEXT NOT NULL,           -- template | device | cloud
  page INTEGER NOT NULL, gx INTEGER NOT NULL, gy INTEGER NOT NULL, gw INTEGER NOT NULL, gh INTEGER NOT NULL,
  frame TEXT NOT NULL DEFAULT 'card',
  cloud_edits INTEGER NOT NULL DEFAULT 0,
  created INTEGER NOT NULL, updated INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS widget_var(widget_id TEXT NOT NULL, k TEXT NOT NULL, v TEXT NOT NULL, PRIMARY KEY(widget_id, k));
CREATE TABLE IF NOT EXISTS widget_row(id INTEGER PRIMARY KEY AUTOINCREMENT, widget_id TEXT NOT NULL, tbl TEXT NOT NULL, data TEXT NOT NULL, at INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS widget_row_t ON widget_row(widget_id, tbl, at);
CREATE TABLE IF NOT EXISTS widget_old(widget_id TEXT NOT NULL, rev INTEGER NOT NULL, spec TEXT NOT NULL, at INTEGER NOT NULL, PRIMARY KEY(widget_id, rev));
CREATE TABLE IF NOT EXISTS widget_run(widget_id TEXT NOT NULL, at INTEGER NOT NULL, action TEXT NOT NULL, ok INTEGER NOT NULL, code TEXT NOT NULL DEFAULT '');
CREATE TABLE IF NOT EXISTS connector(
  id TEXT PRIMARY KEY, kind TEXT NOT NULL,         -- http | mcp
  label TEXT NOT NULL, base_url TEXT NOT NULL, host TEXT NOT NULL,
  auth TEXT NOT NULL,                              -- none | header | query | bearer
  auth_name TEXT NOT NULL DEFAULT '',              -- header or query parameter name
  secret_enc TEXT NOT NULL DEFAULT '',             -- base64 iv + ciphertext, empty when no key
  tools TEXT NOT NULL DEFAULT '',                  -- mcp: ticked tool ids, comma separated
  created INTEGER NOT NULL);
```

Rules:

- `widget_old` keeps the last 3 specs per widget for Undo (24 hours, same as the layout Undo). `widget_run` keeps the last 20 per widget and no response bodies.
- `rev` rises by 1 on every spec change. Data kept across edits when var ids and table ids and column ids match (section 8.4).
- Counters and flags use the existing `layout` key and value table with keys starting `w.` (`w.builds.<day>`, `w.calls.<day>`, `w.seen.first`, `w.consent.cloud`). No new table for them.
- `Schema.WIDGET_TABLES = listOf("widget_run","widget_old","widget_row","widget_var","widget","connector")`. "Delete everything on this phone" clears each of these, deletes every `layout` key starting `w.`, deletes every Keystore alias starting `pd_conn_`, cancels widget WorkManager work, and removes placed widgets from the screen.
- `allowBackup` is already false, so none of this reaches cloud backup.
- Test: `SchemaTest` expects version 7, a fresh create has all tables, and a v6 file opened by v7 keeps its `messages`, `threads`, `limits` and events. Then run the same on the Redmi copy of `usage.db` (copy the file first, as the install note did).

## 7. Connectors

### 7.1 Stored once, used by name

A connector is a row in `connector` plus an AES key in the Android Keystore. The widget spec only holds the connector `ref`. The same connector can serve several widgets. Deleting a connector deletes the row, the Keystore key, and puts every widget that used it into the "needs a connection" state.

### 7.2 Keystore

- On save, generate an AES-256-GCM key in `AndroidKeyStore` with alias `pd_conn_<id>`, purposes encrypt and decrypt, no user authentication needed (so background refresh works), not exportable. Encrypt the secret with `Cipher("AES/GCM/NoPadding")`, store base64 of iv plus ciphertext in `secret_enc`.
- Decrypt only inside `ConnectorHttp` / `ConnectorMcp` while building one request. Never log, never put in a prompt, never put in an exception message, never show in the UI after save (the field shows "key saved").
- No `EncryptedSharedPreferences` (deprecated) and no new dependency. Plain `KeyGenerator` and `Cipher`.
- Where a device has no working Keystore (rare, some low end MIUI builds), the save fails with the line in section 11, and the connector is not stored. No fallback to plain text.

### 7.3 HTTP client rules (`widget/connector/ConnectorHttp.kt`)

- Uses `HttpURLConnection` (no okhttp in `build.gradle.kts`). `INTERNET` is already declared. Not verified: nothing else in the app already wraps an HTTP client, so check `rg HttpURLConnection` first.
- https only. One host: the connector's `host`. Redirects are not followed.
- Before connecting, resolve the host and refuse any private, loopback, link local or unspecified address (`10.*`, `172.16-31.*`, `192.168.*`, `127.*`, `169.254.*`, `::1`, `fc00::/7`, `fe80::/10`, `localhost`). Shortcut: the resolved address is checked, then the client connects by name, so a DNS change between the two is not covered. Upgrade by connecting to the checked address with the host name kept for TLS, when the first report of abuse appears.
- 10 s connect and 10 s read timeout, 256 KB response cap, `Content-Type` must contain `json`, no cookies, one auth header or one query parameter only, no other custom headers, `User-Agent` is a fixed plain string.
- The key is added by the phone: `Authorization: Bearer <key>`, or a header named `auth_name`, or a query parameter named `auth_name`.
- The response is parsed with `org.json`. Only `map` entries are read. Everything else is dropped. List length is cut to the table `max`. Response text is data: never given to a model, never drawn as markup.
- Setup screen has a Test button: it calls one declared path and shows only "Worked" or a failure class (section 11), never the body.

### 7.4 MCP client rules (`widget/mcp/McpClient.kt`, W4)

Transport: Streamable HTTP, protocol version `2025-06-18` (fetched in the research). POST JSON-RPC to one endpoint (the connector `base_url`). Send header `MCP-Protocol-Version: 2025-06-18`. Calls: `initialize`, then `notifications/initialized`, then `tools/list` or `tools/call`. Keep `Mcp-Session-Id` if the server returns one, send it on every later request, and send a DELETE when done. A 404 with a session id means start over once. Accept a JSON reply or a `text/event-stream` reply, read until the final response, then close. No long lived GET stream, no server push, no resumability, no legacy SSE transport.

Auth: a pasted static bearer token, stored as in 7.2. No OAuth in v1.5. A server that answers 401 with discovery data gets the "This server asks you to sign in" line.

Use in a widget:
- At setup the phone calls `tools/list` and shows the tools. The person ticks up to 3 (default none). Only ticked tool names, descriptions and input schemas go to the cloud, after Send.
- A `call` with `kind: mcp` names the tool and fixed argument slots (`args`). The model never decides a tool call at run time. Nothing runs by itself except a call in a schedule the person set.
- Tools that look like writes (name starts with `create`, `update`, `delete`, `send`, `post`, `write`, `remove`, or the server's annotations say not read only) need a Confirm card each time, and cannot be put in a schedule. Annotations are hints, so the name check always applies too.
- Rendered results: `structuredContent` through the same `map` rules, or `text` blocks cut to 2,000 characters. Images, audio, resources and links show "Result has a picture. Open the app to see it." and are skipped.
- Tool results are untrusted text. Never sent to a model. Never used to pick the next tool.
- Limits: same timeouts and size cap as 7.3, 20 calls per widget a day, one session per refresh.

## 8. Home integration

### 8.1 Why a separate widget layer

`home/Reorder.kt` treats the apps as one ordered list cut into pages. A 2 by 2 widget cannot live in that list without moving the apps behind it, and "never move the user's apps on its own" is a product rule. So widgets live on their own pages after the last app page. `Reorder.kt` is not edited.

Layout:

- Pager page count becomes `appPages + widgetPages` where `widgetPages` is 0 until the first widget or the first draw, then at least 1, at most 3. The dots show all pages.
- The dock and the essentials bar stay visible on a Widgets page, like on an app page.
- Grid: 4 columns. `pitch = (pageWidth - 32dp) / 4`. A widget at `gx, gy` with size `gw, gh` is drawn at left `16dp + gx * pitch + 4dp`, top `gridTop + gy * pitch + 4dp`, width `gw * pitch - 8dp`, height `gh * pitch - 8dp`. So the gap between widgets is 8dp. Rows that fit: `floor((gridBoxHeight) / pitch)`, using the same box the app grid uses (`homeCaps` input height). On a 360dp wide phone the pitch is 82dp.
- Page 0 never holds widgets. Cut until after v1.5: a widget row above the dock, and widgets on page 0.

### 8.2 How a person gets there

- First run: after v1.5 installs, Pomo says one line once (`SpeechQueue` kind `NOTICE`): "You can make little widgets now. They live one swipe right of your apps. Want to look?" Buttons "Show me" and "Not now". "Not now" is kept for 7 days.
- Edit mode (existing): a new "Add widget" pill at the end of the edit bar. Tap goes to the Widgets page in draw mode.
- Bubble quick chat: typing "make a widget for ..." (rules check for the word "widget" plus a verb) opens the draw mode with the text already in the ask sheet. No model runs for that.
- Empty Widgets page card (S1).

### 8.3 Drawing the frame

States: `Idle`, `Drawing(startCell, endCell)`, `Asking(rect)`, `Building`, `Preview`.

- Entry: long press (400 ms) on an empty cell of a Widgets page, the "Make a widget" button, "Add widget" in edit mode, or from the quick chat route. The long press haptic is a light click.
- Draw: the pointer down cell is the start. As the finger moves, the end cell is the cell under the finger. The rectangle is the cells between start and end, both included, clamped to the grid, 1 to 4 wide and 1 to 4 tall. It snaps whole cells, so there are no half cells. A live corner label shows "2 x 2".
- Guidance while drawing: faint cell guides (1dp, `Separator #1C212A`) across the whole page, a chip row of presets above the dock (Small 2x1, Square 2x2, Wide 4x2, Tall 2x3, Full 4x4). Tapping a preset puts that size with its top left at the last touched free cell, or the first free spot that fits. A first-time line under the guides: "Drag to draw a box. Pick a size below if you like."
- Overlap: the rectangle shows a dashed 2dp `TextMuted` outline and the line "That spot is taken". Release is refused with a short bounce (zero movement when animations are off) and the rectangle goes back to Idle. Another widget is never moved or resized.
- Release on a free rectangle: the Ask sheet (S3) opens with the rectangle kept on screen behind it.
- Back or a tap outside the sheet cancels the draw. Nothing is saved until Build.
- Grid maths lives in `widget/WidgetGrid.kt`, pure: `rectFromCells`, `clamp`, `overlaps`, `firstFree`, `fits`. Same style as `Reorder.kt`.

### 8.4 Move, resize, edit

- Edit mode wiggles widgets like icons (`wiggle` is in `EditMode.kt`; reuse through a small shared function, or copy 6 lines, whichever the home owner prefers).
- Each widget shows: a pencil (top start, 48dp target, 20dp glyph, "Change it"), a trash (top end, 48dp target, 20dp glyph, Delete with Undo), a resize handle (bottom end, 48dp target, 12dp glyph), and a frame button (center bottom of the toolbar, 48dp, "Frame").
- Move: long press the body, then drag. The ghost outline follows the finger and snaps to whole cells. It stays inside the page, and it may be dropped on another Widgets page by edge hold (the same edge zone idea as `Reorder.edge`, limited to Widgets pages). Overlap is refused, and the widget returns to where it was. Undo label via `home/UndoLabel.kt`: "Moved Calories. Undo".
- Resize: drag the end handle. Same snap, same 1 to 4 limits, same overlap rule. Content is built with weighted Row and Column and wraps, so most resizes need no rebuild. If the new shape is much different from the suggested `w` by `h` (width or height off by 2 or more), a chip "Rebuild for this size" appears under the widget and starts an edit (S9).
- Edit by request (pencil): opens the Ask sheet with the current widget as context. The result goes through lanes R, D and C. The old spec goes to `widget_old`. The Preview offers "Keep this one", "Undo" and "Not now".
- Data on edit: if var ids, table ids and column ids all still exist, data stays. If a table gained columns, old rows get empty values ("Keep old entries" is the default and the only automatic choice). If a table or column was removed or its type changed, a sheet asks "Keep old entries" or "Start fresh". Rows are never dropped without that choice.
- Kept 24 hours: Undo after place, move, resize, edit, delete, same as the layout Undo.
- Edit mode also scrolls to Widgets pages. Dragging an app icon to the edge never enters a Widgets page: the edge hold is capped at the last app page (change in `EditMode.kt`, one line, home owner).

### 8.5 Frame styles (the person picks, the model does not)

| Style | Look |
|---|---|
| Card (default) | fill `#0C1017`, 16dp radius, no border |
| Tile | fill `#141922`, 16dp radius |
| Outline | transparent, 1dp border `#8B95A5` at 40% opacity |
| Green edge | fill `#0C1017`, 1.5dp border `#05EC8C` |
| Bare | no fill, no border, content only |

Text `#E8EAED`, muted `#8B95A5`. Inner padding 12dp (Card, Tile, Outline, Green edge) or 4dp (Bare). Frame is stored in `widget.frame` as `card`, `tile`, `outline`, `green`, `bare`. Changing it never rebuilds the widget.

### 8.6 Rendering rules

- Everything scales to the widget box. Text sizes are fixed (`BODY` 14sp, `CARD_TITLE` 16sp, `CAPTION` 12sp, `Stat` value 22sp `TITLE`). If content does not fit, the widget scrolls vertically inside its box. It never scrolls the page and never clips a button in half.
- Touch targets 48dp, 8dp apart. In a 1-row widget buttons shrink to a pill of 48dp height.
- Animations (press 100 ms, value change 250 ms) are 0 when the person turned animations off (`reducedMotion()` exists in `HomeScreen.kt`).
- A widget that fails to draw shows its frame with the error strip, never a blank page.

## 9. Bubble quick chat

Goal: Pomo's bubble on home answers a quick question inline, in the bubble, without opening the full chat.

### 9.1 Today (read in code)

- `HomeViewModel.openAsk()` calls `onOpenChat` if set, which `MainActivity` sets to open the full chat. So on home the bubble tap goes to full chat.
- `HomeViewModel.submit` (rules first, then on-device, then "Send just this question?") and `sendAsk` are the older bubble ask. `ui/PomoBubble.kt` still has `AskInside` with the field "What do you need?".
- The v1.4 panel ask in `ChatViewModel` (the panel ask function documented at line 240, which writes to one rolling "Quick asks" thread a day) already runs the full lanes, tools and Confirm cards.

### 9.2 Change

- Tap on the home bubble opens the ask inside the bubble (`state.askOpen`), not the full chat. The full chat is the link "Open full chat" under the answer and the Chat entry in the Deck, as today.
- Sending uses the panel ask function in `ChatViewModel` through a thin `HomeViewModel.quickAsk(text, done)`. This gives the same lanes, the same tools with Confirm cards, the same "Send just this question?" consent, and the same rolling daily thread, so nothing new has to be tested for privacy.
- Answer area inside the bubble: up to 3 exchanges kept in memory for this session (UI only, each model call stays a single turn). Each Pomo answer shows the text (max 4 lines, tap to expand), a chip with the real source, and at most one card from the existing card renderer. Cards that need a decision (Confirm, consent) show in place.
- The bubble grows to fit: max height 60% of the screen, max width the same as now, and it scrolls inside. It never covers the dock.
- Buttons under the answer: "Thanks" (closes), "Open full chat" (opens the thread that holds this exchange), and for a typed request that sounds like a widget ask, "Make it a widget" (opens draw mode with the text).
- Close: back, tap outside, or the same close glyph as the panel (48dp, `TextMuted`).
- Off switch: Settings, Pomo, "Quick chat in the bubble" (on by default). Off restores the old tap behaviour.

### 9.3 Files and shared edits

`HomeViewModel.kt` is 1,039 lines and also holds haunt code. W2 edits only `openAsk`, `submit`, `sendAsk` and adds `quickAsk` and `quickState`. `ui/PomoBubble.kt` is edited in `AskInside` and `PomoLayer`'s `onSubmit` hookup only. Nothing in `domain/Speech.kt` `SayAction` is changed: the bubble ask area is its own state (`QuickChatUi`), not a `Say`. The haunt worker owns `home/GhostHop.kt`, `ui/Haunted.kt` and `HauntStop`; W2 never edits those. If the haunt worker also edits `HomeViewModel.kt` or `PomoBubble.kt`, the two commits are rebased one after the other and the later one re-runs the full unit tests (section 12).

## 10. Screens

Common to every sheet and page below:

- Background `Surface1 #0C1017`, cards and fields `Surface2 #141922`, scrim `#000000` at 52%. Sheets have 28dp top corners (`Radius.XL`), 16dp padding (`Space.S4`), a 32 by 4dp handle in `TextMuted` at 40% 8dp from the top.
- Primary button: 48dp tall pill, `Green` fill, `#02140B` text 14sp medium. Secondary: 48dp text button, `TextMuted`. Buttons are 8dp apart.
- Titles 22sp (`TITLE`) or 16sp medium (`CARD_TITLE`) in `TextMain`; body 14sp in `TextMuted`.
- Chips: the real source chip (green "on phone" or blue "cloud") appears only while building and in the preview.
- All motion is off when animations are off.

### S1. Widgets page, empty

Top inset plus 24dp, then a centered card (`Surface1`, 16dp radius, 24dp padding, max 320dp wide). Content: 40dp one-colour glyph (a box with a plus), 12dp gap, title "Make something that fits your day" (`CARD_TITLE`), 8dp gap, body "Draw a box, then say what you want in your own words." (14sp muted), 16dp gap, button "Make a widget" (primary), 8dp gap, text button "Templates".

### S1b. Widgets page, with widgets

Grid as in 8.1. Page dot active. When a widget is `building`, its box shows S5. At the bottom of the grid area, if the page has free cells, a faint 1dp dotted cell guide only in edit mode. A small text button in the top end corner of the page, "+", 48dp, opens draw mode (hidden when 12 widgets exist, then the line "That is the most for now. Remove one to make room." appears under the grid).

### S2. Draw mode

Cell guides over the whole page. The rectangle: fill `Green` at 12%, border 2dp `Green`, 8dp radius. Overlap: fill `Surface2`, dashed 2dp `TextMuted`. Corner label: chip, 24dp tall, `Surface2`, "2 x 2" 12sp medium `TextMain`, placed at the rectangle's top end inside, or outside if the rectangle is 1 wide. Preset row: horizontal chips 40dp tall (48dp touch area), 8dp apart, above the dock, labels "Small", "Square", "Wide", "Tall", "Full". First-time line (14sp muted, centered, 24dp from the top): "Drag to draw a box. Pick a size below if you like." Cancel: text button top start, 48dp, "Cancel".

### S3. Ask sheet ("What should it do?")

Title "What should it do?" (22sp). Under it a text field (`Surface2`, 16dp radius, 56dp min height, 3 lines max, hint "A calorie tracker, a water counter, weather and my tasks...", 14sp). Mic button 48dp at the field end only if `voice/` can be reused with no extra permission flow. Below the field a row of template chips (Tracker, Counter, Checklist, Timer, Notes, API card), 40dp tall, scrolls sideways. When rules find a match, one line above the chips: "Looks like a Tracker. Start from it?" with button "Use it". Footer: the size label "2 x 2" (12sp muted) and the primary button "Build". "Build" is disabled until the field has 4 or more characters or a template chip is tapped. A template tap fills the sheet with its name and goes straight to Preview with sample data (no model).

### S4. Consent sheet ("Send this to build your widget?")

Title "Send this to build your widget?" (22sp). Body box (`Surface2`, 16dp radius, 12dp padding, max 40% screen height, scrolls) with the exact text that will be sent, in 12sp `TextMain`, monospace not needed. A line under it (14sp muted): "Your entries and keys stay on this phone." Switch row "Use the cloud when I change this widget" (default off, 48dp row). Buttons: "Send" (primary), "Keep it here" (secondary). "Keep it here" closes and opens the Templates.

### S5. Building placeholder (inside the drawn rectangle)

Frame `Surface2`, 16dp radius. Center: Pomo's small face 32dp (static glyph if animations off). Line "Pomo is making it" (14sp `TextMain`). Under it a 4dp progress bar, `Green` on `Separator`, with the step text below it (12sp muted): "Reading your idea", "Sketching it", "Checking it", "Fixing a detail", "Ready". A chip "cloud" or "on phone" at the bottom start, 12sp. A text button at the bottom end, "Cancel" (48dp). If the box is 1 row high, only the line and the bar show.

### S6. Preview

Full sheet (90% of screen height). Top: title "Here is your widget" (22sp). Middle: the real renderer in the chosen size on a `Bg` panel, with sample data and a muted label "Sample numbers. Your entries start empty." (12sp). A chip row: source chip, frame picker (S10 inline as a horizontal row of 5 swatches, 48dp). If `notes` exists, a card with the note (14sp). Footer buttons: "Place it" (primary), "Change it" (secondary, opens S3 with the widget as context), "Not now" (text, keeps it in Drafts for 7 days).

### S7. Drafts

Reached from the Widgets page overflow (48dp "..." top end) and from a notification. A list of rows (72dp tall, `Surface2`, 16dp radius, 8dp apart): name (16sp medium), the ask (14sp muted, 1 line), state chip ("Ready", "Making it", "Needs another try"). Tap opens S6 for ready ones, or the "I could not get that one right" card for invalid ones. A dot on the overflow when any draft is `ready` and unseen. Empty state: "Nothing waiting. Drafts you save with Not now show up here."

### S8. Widget in edit mode

Widget box wiggles (still when animations are off) with a 1dp `TextMuted` outline. Pencil, trash, resize handle, frame button as in 8.4, each 48dp target and 20dp glyph (handle 12dp), on a 24dp round `Surface2` backing so they read over any content. Content is not tappable in edit mode. A drop target shows a `Green` 12% rectangle snapped to cells.

### S9. Change it and data choice

Edit sheet is S3 with title "Change it" and the hint "Add a protein column, make it bigger, show the week...". After a build that changes tables: sheet "Keep your entries?" body "This change moves some of your entries around." Buttons "Keep old entries" (primary), "Start fresh" (secondary, confirm with a Confirm card), "Cancel".

### S10. Frame picker

Five swatches, each 64 by 64dp tile with the style drawn, 8dp apart, label under each (12sp): Card, Tile, Outline, Green edge, Bare. Selected has a 2dp `Green` ring. Opens from edit mode as a sheet titled "Pick a frame".

### S11. Templates gallery

Sheet titled "Start from a template". Six cards in 2 columns, each 140dp tall, `Surface2`, 16dp radius: a live preview at 60% scale with sample data, name (14sp medium), one line (12sp muted): Tracker "Add numbers through the day", Counter "Plus, minus, reset", Checklist "Tick things off", Timer "Count down a short stretch", Notes "Short lines, newest first", API card "Show one number from a service". Tap goes to S6. API card goes to S13 first.

### S12. Connections list (Settings, Widget Studio, Connections)

Rows 72dp: label (16sp), host (14sp muted), "key saved" or "no key" chip, and kind ("API" or "Server"). Row actions: Test (48dp text), Edit, Delete (Confirm). Top: "Add connection" primary button. Empty state: "No connections yet. A connection lets a widget bring in numbers from a service you use." The page also holds the switches "Use the cloud when I change a widget" (default off, global default for new widgets) and "Quick chat in the bubble".

### S13. Add or edit an API connection

Fields (each 56dp `Surface2`): Name, Web address (hint "https://..."), Where the key goes (choice: "As a header", "In the address", "As a bearer token", "No key"), Name of the header or parameter (shown for the first two), Key (password field, paste only, 48dp). Under the address field, a line "Pomo will only talk to this one address." Under the key field "Your key stays on this phone." Buttons: "Test" (secondary), "Save" (primary). The Test result line is one of the connector lines in section 11. A "What is this?" text link opens a 4 line explainer sheet: "A connection lets a widget read numbers from a service. You give the address and, if the service needs one, your key. Pomo keeps the key in this phone's secure store."

### S14. Add a server connection (MCP, W4)

Same as S13 with the name "Server address" and the key field named "Access token". After Save, a step "Pick what widgets may use" lists the tools from `tools/list` as 56dp rows with a toggle each (max 3 on, name 14sp medium, description 12sp muted 2 lines). Rows marked "might change things" show the chip "Asks first". Button "Done".

### S15. Widget error sheet

Opened from the error strip. Title is the plain line (section 11), body one more line if needed, the buttons named there. A "Details" text button shows the failure code (`E_*` or `HTTP 4xx` class), not a body.

### S16. Error strip (inside a widget)

One line at the bottom of the widget, 32dp tall (48dp touch via padding), `Surface2`, 12sp `TextMain`, with a 16dp one-colour glyph at the start. Never red, never amber. Tap opens S15.

### S17. First run help

Three one-line coach marks, shown once each, never blocking, dismissed by tap anywhere, never auto-advance:
1. On the first visit to the Widgets page: "Draw a box on any free spot to make a widget." with an arrow-free pointer glyph (a small hand shape).
2. After the first Place: "Long press in edit mode to move it. Drag the corner to resize."
3. After the first connection: "Your key stays on this phone."
Each is a `Surface2` pill, 14sp, max 280dp, 16dp radius, with "Got it" (48dp). Seen flags in `layout` `w.seen.*`. A "Show tips again" row in Settings clears them.

### S18. Notification

Channel "Widgets" (importance low, no sound). Title "Your widget is ready" and body "Tap to see it before it goes on your home screen." (lock screen shows "Pomo has something for you"). Tap opens S6. A failed build: title "I could not finish your widget", body "Your idea is saved. Tap to try again." `POST_NOTIFICATIONS` is already declared. The first background build asks for it with a Pomo line, "Want a nudge when it is ready?", and a no reply means no nag: a dot on the Drafts overflow only.

### S19. Bubble quick chat

Inside the existing bubble. Field (`Surface2` on the bubble's own light surface today, so the same light colours as `AskInside` until v1.4 tokens reach the bubble): hint "Ask me anything". Answer area below, 12dp gap, text 14sp, source chip right. Buttons row (48dp): "Thanks", "Open full chat", optional "Make it a widget". Max 3 exchanges kept, older ones scroll up and then drop from memory when the bubble closes.

## 11. Failure states and copy

Plain words, warm, no em dashes, no arrows, Pomo asks. A line that claims safety ("Your entries are safe") is shown only on paths with a test that proves it.

| Situation | Where | Line | Buttons |
|---|---|---|---|
| No network when building | placeholder | "No connection right now. I will keep your idea and build it when you are back online." | "Build later", "Use a template" |
| Cloud turned off (Remote Config or the person) | consent, build | "Building with the cloud is off. You can still start from a template." | "Templates", "Turn on in Settings" |
| Not set up on this copy | build | "My helper is not switched on in this copy yet. Templates work without it." | "Templates" |
| Person chose Keep it here | consent | "Okay. That stayed on your phone. Here are the templates." | "Templates" |
| Daily build limit | build | "That is today's limit for new builds. Templates and changes to what you have still work." | "Templates" |
| Slow or busy | placeholder | "That took too long. Want me to try again?" | "Try again" |
| Invalid after 3 tries | placeholder | "I could not get that one right. Your idea is saved. Try a simpler wording, or start from a template." | "Edit the idea", "Templates" |
| Spec uses something not allowed | preview | "Part of this idea needs something a widget cannot do. I left it out: {short reason}." | "Place anyway", "Change it" |
| Grid full (12 widgets) | draw | "That is the most for now. Remove one to make room." | none |
| Overlap | draw, move, resize | "That spot is taken." | none |
| No room for a size | preset | "No room for that size here. Try a smaller one or another page." | none |
| Needs a connection | widget | "This widget needs a connection. Add it to bring the numbers in." | "Add connection" |
| Service not answering (5xx) | strip | "That service is not answering. Showing what I had, updated {2 h} ago." | "Try again" |
| Service slow (timeout) | strip | "That service is slow. I will try again soon." | "Try now" |
| Key refused (401, 403) | strip, setup | "That service did not accept your key. It may have changed." | "Fix key" |
| Slow down (429) | strip | "That service asked me to slow down. I will wait a bit." | none |
| Unexpected answer | strip | "I got an answer I did not expect. Your numbers stay as they were." | "Edit widget" |
| Address not allowed | setup | "I can only talk to public https addresses, and only the one you set." | "Edit address" |
| Address changed to private | strip | "That address now points somewhere private, so I did not call it." | "Edit address" |
| Safe storage not available | setup | "This phone's secure store is not available, so I cannot keep a key. A connection without a key still works." | "Save without key" |
| Server unreachable (MCP) | strip | "I could not reach that server. Showing what I had." | "Try again" |
| Server wants sign in | setup | "This server asks you to sign in. Paste an access token for now. Full sign in comes later." | "Paste token" |
| Token refused | strip | "That server did not accept your token." | "Fix token" |
| Tool gone | strip | "That tool is no longer on the server. Change the widget to pick another." | "Change widget" |
| Tool asks first | confirm | "This tool might change things on the server. Run it?" | "Run it", "Not now" |
| Result has a picture | widget | "Result has a picture. Open the app to see it." | none |
| Too many rows | widget | "Showing the newest {500}. Older ones are kept out of the list." | none |
| App not on phone | strip | "That app is not on this phone." | none |
| Run failed | strip | "Something went wrong in this widget. Your entries are safe." | "Reset widget", "Remove" |
| Storage full | strip | "I could not save that. Free some space and try again." | "Try again" |
| Notifications off | after build | no line. A dot on the Drafts overflow. | none |
| Draft expired | Drafts | "That draft was cleared after 7 days. Your idea is still here if you want to build it again." | "Build it again" |
| Edit changed the shape | sheet | "This change moves some of your entries around." | "Keep old entries", "Start fresh" |
| Widget over the cap on load | strip | "This widget is bigger than I can run. It is paused." | "Remove" |

"Reset widget" clears only `widget_var` values to their `init`. It never deletes rows and the strip says so on the button's second line: "Keeps your entries". "Remove" is a Confirm card that names the widget and says whether entries will be deleted (they are).

## 12. Test plan

### 12.1 Unit tests first (JVM, no device)

Written before the code they cover, in this order. Names are the test classes in `app/src/test/.../widget/`.

1. `WidgetGridTest`: snap rounds to cells, clamp to 1..4 by 1..4, `overlaps` edge cases (touching is not overlap), `firstFree` skips taken cells, preset fits or reports no room, move and resize keep the rectangle inside the page, `pitch` for 320, 360, 411dp widths.
2. `WidgetSpecParseTest`: both worked examples and the template specs parse. Unknown key, wrong type and missing required key give the right error code.
3. `WidgetValidatorTest`: one test per code in 3.2, plus every cap at cap and at cap plus one, plus the "looks like a key" rule, plus a spec built to be as deep and wide as allowed still passes.
4. `WidgetCalcTest`: each op, empty set, div by zero, `where` filters with a fixed clock and zone (including midnight and the Monday week start), `fmt` slots with decimals.
5. `WidgetEngineTest`: the calorie flow (add, delete, total, left), staged commit (a failing step leaves state unchanged, which backs the "entries are safe" line), `max` trimming, `keep_days` pruning, `E_ROW` paths, a run over 12 steps stops.
6. `WidgetDryRunTest`: a spec with a bad map type fails the dry run, a good one passes, a 500 row draw stays in budget.
7. `WidgetMigrationTest` (data on edit): same ids keep rows, added column gets empty values, removed column asks, changed type asks.
8. `TemplateMatchTest` and `TemplateFillTest`: each ask phrase picks the template, a bad on-device JSON falls through, a hostile name (200 characters, markup) is cut or rejected.
9. `TemplatesTest`: every template spec passes the validator and its dry run.
10. `PromptPrivacyTest`: canary strings in rows, vars, notes, usage, app names, keys, headers, tool results never appear in any prompt (build, repair, edit, connector shape, MCP tools).
11. `RepairLoopTest`: a fake model returns bad then good (2 tries), bad three times (draft `invalid`), the same error twice (stops early), a 13 KB reply (rejected), a reply that is not JSON.
12. `SchemaTest` (existing, updated): version 7, fresh create has the widget tables, a v6 fixture upgrades with data kept.
13. `ConnectorGuardTest`: https only, private addresses refused (a table of IPv4 and IPv6 cases), redirect refused, response over 256 KB, non JSON content type, header and query key placement, the key never in an exception text.
14. `JsonPointerMapTest`: absolute and list pointers, missing keys, wrong types, list cut to `max`.
15. `KeyVaultTest` (Robolectric or instrumented, whichever the repo already uses; if neither, an instrumented test run on the emulator): a round trip, a wrong alias fails, delete removes the alias.
16. `McpClientTest` (W4): initialize, session id kept and sent, 404 restarts once, JSON reply, SSE reply, 401, tool list parse, write-looking tool needs confirm, results never reach a prompt.
17. `QuickChatTest` (W2): a stack of 3 exchanges keeps the last 3, "make a widget for X" gives the draw route and the text, consent shows when no on-device model, nothing is sent without Send.
18. `DeleteAllTest`: after delete, every widget table is empty, `w.` keys are gone, the alias list is empty.
19. `CopyScanTest`: every string in section 11 and the screens has no em dash, no arrow, no brand name from a fixed list, and no Pomo "must".

### 12.2 Emulator checks (qa_pomo, `-gpu host`, one bounded wait then one capture)

All adb calls run as child processes with a hard timeout, as in the past corrections. Images read back stay under 1600 px on the long side. Each slice lists what must pass before it counts.

- W1: open the Widgets page, draw a 2 by 2 over free cells (guides, label, presets), draw over a widget (refused), place the Tracker template, add three entries, kill the app process and reopen (entries stay), move to another page, resize with the handle, change the frame, delete with Undo, rotate the screen with text in an input (kept), turn animations off (no movement), run the app with a v6 `usage.db` copied in (upgrades, nothing lost), crash log empty.
- W2: tap the bubble (inline answer, no full chat), a "what is 12 times 7" style local answer, the no-model path shows "Send just this question?", Keep it here sends nothing (check logcat for no request), "make a widget for water" opens draw mode with the text, build a widget from an ask with the fake cloud server (a local test double of the model reply, since the emulator has no Nano), close the app during the build and see the notification, open it, place it, change it by request and Undo, a bad reply three times shows the invalid line.
- W3: add an API connection to a local test server on the host (`10.0.2.2` is a private address, so the guard must refuse it, and the test config uses a loopback allowance enabled only in debug builds for this check), the allowed path uses a public test endpoint if the network is up, wrong key shows the key line, offline shows "Showing what I had", the key never appears in `logcat`, the app's files, or a bug report grep.
- W4: a local MCP test server with one read tool and one write tool, tools list, ticking, a read call, the write tool's Confirm card, a 401 token, an image result line.
- Every slice: Redmi check of the debug install over the existing one with `adb install -r` (no uninstall), `usage.db` event count before and after, one launch, no FATAL in the log. Taps on MIUI may be blocked, so the owner does the tap check and the report says so plainly.

### 12.3 Not verifiable here

Gemini Nano behaviour (emulator has none), MIUI background refresh timing, the cloud's real schema acceptance, Play policy wording, battery cost over a day.

## 13. Slices

Four slices, one after another. Each leaves the app releasable and gives a person something alone. Every slice ends with unit tests green, the emulator list for that slice, a done note in `docs/work/widget-w{N}-done.md`, and version bump only in W1 (`versionName 1.5`, `versionCode 16`).

Time (honest): the deadline is 2026-12-01 03:30 IST and this spec is written at about 07:00 on 2026-11-30. W1 is the only slice sized to finish with test time left. W2 might. W3 and W4 are expected after the deadline. If W1 and W2 do not both fit, W1 ships alone and the quick chat part of W2 goes first.

### W1. Studio core: templates, drawing, placing (no cloud, no network)

Value: two taps to a working tracker, counter, checklist, timer or notes widget, moved and resized like icons.
Tasks: spec model, validator, calc, engine, runner, DB v7 (all tables at once), renderer, six templates (API card is listed but opens "Coming with connections" until W3, or is hidden in W1: hide it), Widgets page, draw mode with snap and guidance, Ask sheet with template chips and rules match (lane R only), Preview, place, move, resize, frame picker, Undo, edit mode hooks, first run help, Delete everything update, Drafts, copy scan.
Owners:
- Step 0 owner (one worker, one commit, first): `domain/Schema.kt`, `data/SqliteUsageStore.kt` (widget DAO functions only), `app/build.gradle.kts` (version only), `AndroidManifest.xml` (no change expected in W1).
- New `widget/` package files (`WidgetSpec`, `WidgetValidator`, `WidgetCalc`, `WidgetEngine`, `WidgetRunner`, `WidgetGrid`, `Templates`, `TemplateMatch`): W1 worker.
- New UI files (`ui/WidgetsPage.kt`, `ui/WidgetFrame.kt`, `ui/WidgetUi.kt`, `ui/WidgetSheets.kt`, `ui/WidgetsViewModel.kt`): W1 worker.
- `ui/HomeScreen.kt` (pager count, dots, one page branch), `home/EditMode.kt` (Add widget pill, edge cap, widget edit layer hook), `HomeViewModel.kt` (edit mode flag pass through only): W1 home owner, one commit near the end of the slice, after the haunt worker's current commit has landed or been rebased.
- `chat/Cards.kt`: not edited.
- Haunt files (`home/GhostHop.kt`, `ui/Haunted.kt`, `HauntStop`): not touched.

### W2. Say it in your words: quick chat and the cloud builder

Value: a person types a sentence in the bubble or the Ask sheet and gets a widget, even with the app closed.
Tasks (in this order): quick chat in the bubble (section 9, ships alone), `Job.WIDGET`, schema compile check, `cloudSchema` model, `WidgetPrompts`, `WidgetSchema`, repair loop, build worker with notification, consent sheet, lane D (on-device template fill), edit by request with `widget_old` Undo, daily cap, Remote Config key.
Owners:
- `ai/HybridAi.kt`, `ai/AiConfig.kt` (Job and defaults only): W2 worker, single owner.
- `HomeViewModel.kt` (`openAsk`, `submit`, `sendAsk`, `quickAsk` only), `ui/PomoBubble.kt` (`AskInside` and hookup only), `chat/ChatViewModel.kt` (expose the panel ask if not already callable): W2 worker, after the haunt worker lands.
- New `widget/WidgetSchema.kt`, `WidgetPrompts.kt`, `BuildWorker.kt`, `RepairLoop.kt`, `TemplateFill.kt`, `ui/BuildSheet.kt`, `ui/QuickChatPanel.kt`: W2 worker.
- Shared files from W1 are read only here.

### W3. Real numbers: HTTP connections

Value: a widget that shows weather, a personal service, or any JSON API the person has a key for.
Tasks: `KeyVault`, `ConnectorHttp`, JSON pointer mapping, connections screens (S12, S13), the API card template, schedules and lazy refresh, rate and day caps, connector shape in the build prompt (after Send), error strips for the HTTP lines.
Owners: `widget/connector/*`, `data/KeyVault.kt`, `ui/ConnectionsScreen.kt`, `widget/WidgetSchedule.kt`: W3 worker. `widget/WidgetPrompts.kt` and `WidgetEngine.kt` get small edits by the W3 worker (the owner of W2 is done by then, so no overlap). `AndroidManifest.xml`: no new permission.

### W4. Servers: MCP connections

Value: a widget that uses a tool on a server the person runs or subscribes to, with a confirm step for anything that might change data.
Tasks: `McpClient`, S14, tool picker, `call kind mcp`, write-tool confirm, result mapping, prompt additions, tests and local test server checks.
Owners: `widget/mcp/*`, `ui/McpSetup.kt`: W4 worker. Everything else read only except small edits in `WidgetValidator`, `WidgetEngine` and `WidgetPrompts` for `kind: mcp`.

Files that two slices may edit, with one owner at a time (the later slice rebases and re-runs all unit tests): `widget/WidgetEngine.kt`, `widget/WidgetValidator.kt`, `widget/WidgetPrompts.kt`, `ui/WidgetsPage.kt`. Files that must have exactly one owner in the whole release: `domain/Schema.kt` (step 0 of W1), `ai/HybridAi.kt` (W2), `ui/Tokens.kt` (not edited), `home/Reorder.kt` (not edited).

Conflict with the parallel haunt work: the haunt worker (it_c78dfaa0) owns `home/GhostHop.kt`, `ui/Haunted.kt`, `HauntStop` and its code in `HomeViewModel.kt` and `domain/Deck.kt`. This spec plans no edit in those. The shared files are `HomeViewModel.kt`, `ui/HomeScreen.kt`, `ui/PomoBubble.kt`, `domain/Speech.kt`. W1 and W2 start after the haunt commit lands, use `git log` and `git diff` on those four files first, and keep their changes to the named functions.

## 14. Cut until after v1.5

- OAuth sign in for MCP, and any Google sign in (calendar, mail). Static tokens only.
- Device calendar, contacts and sensors as data sources (permissions and review).
- The official Kotlin MCP SDK or any new large dependency (okhttp, a JSON schema library).
- Charts, images, maps, video, WebView, markdown inside widgets.
- Model written colours, fonts, icons or frame art.
- Sharing, exporting, importing, a public gallery.
- Widgets on page 0, a widget row above the dock, widgets that reflow apps.
- Android system widgets and `AppWidgetHost`.
- Data links between widgets.
- The model choosing tool calls at run time, agent loops, sending API or tool results to a model.
- Exact alarms, foreground services for refresh, refresh under 15 minutes.
- LAN device access (private addresses).
- The `time` column type, loops, branches other than `if_gt`, user defined functions.
- Voice input for the Ask sheet unless `voice/` drops in unchanged.
- Cloud sync, analytics, telemetry.
- Widget notifications beyond the three a day cap and the "ready" notice.
- A second on-device lane that edits a widget (lane D only fills templates).
- Per widget import of a spec the person pastes in.

## 15. Risks and not verified

| Risk | Mitigation |
|---|---|
| Firebase schema depth or state limits unknown | Flat spec (section 0), W2 task 1 live check, three fallbacks (2.7). |
| `generationConfig` with `OnDeviceConfig` on one model not confirmed | One line compile check first. If refused, build the cloud model without `onDeviceConfig` since it is `ONLY_IN_CLOUD` anyway. |
| Model writes a plausible but wrong spec | Dry run, preview with sample data, Undo, templates as bases. |
| Prompt injection through API or MCP text | Results never go to a model, closed op list. |
| Key leak | Keystore, no logs, canary tests, `allowBackup` already false. |
| Widget used to probe a home network | Public https only, one host, address check (shortcut noted in 7.3). |
| Play policy on loaded behaviour | Data only and our own interpreter. Re-read the policy page before the store listing (unverified here). Update the Data safety answers (typed requests go to the Gemini API after Send). |
| MIUI kills background work | Lazy refresh on draw, WorkManager as a bonus, the copy says "about". |
| Home regressions (paging, edit mode) | Separate widget layer, `Reorder.kt` untouched, grid maths unit tested, emulator list per slice. |
| Two workers in `HomeViewModel.kt` | Named functions only, sequential commits, section 13. |
| Time | W1 only is committed to the deadline. |
| Copy with a brand name inside a model written label | Prompt rule plus `CopyScanTest` on templates. A person's own typed words are theirs. |

Not verified in this spec: nothing was run on a device or emulator; Play policy text, MCP authorization page and Android Keystore page were not re-read; whether any HTTP helper already exists in the app; the exact signature of the panel ask function in `ChatViewModel` (the file lists `quickAsk` and a panel ask at line 240, the name was not read); `EditMode.kt` was only listed.
