# v1.5 Widget Studio: research and build plan

Research only. No app code was written and nothing was run on a device. Written for item it_72a0f5ad, 30 Nov 2026.
Code paths below are under `F:\Abin\Buildhybridai\android\app\src\main\java\com\ajstudio\pomodecklauncher\` (short: `src/`).

## Short verdict

Build Widget Studio as a small interpreter on the phone. The cloud model writes one JSON document (a "widget spec"). The phone checks it, stores it, and runs it. The spec holds UI (an A2UI shaped component list) and behaviour (tables, computed values, actions, schedules, connector calls) as plain data. It never holds code.

Three facts shape the design:

1. Firebase structured output only supports a small slice of JSON schema: `enum`, `items`, `maxItems`, `nullable`, `properties`, `required` (see sources). No `oneOf`, no recursion, no free-form maps. So the spec must be flat lists of objects with a `type` enum and optional string fields. Our own validator on the phone does the real checking.
2. The widget grid cannot be the app grid. `home/Reorder.kt` treats the home screen as one ordered list of icons cut into pages. A 2 by 2 widget does not fit a flat list without moving apps. Widgets get their own page layer, so "never move the user's apps" stays true.
3. The deadline is Dec 1 03:30 IST, about 20 hours from the time of writing. Only slice 1 (templates plus runtime plus drawing) is safe to finish. A thin slice 2 (cloud builder) is possible only if slice 1 lands early. See section 7.

## 1. Widget spec format

### 1.1 Why declarative only

- Google Play's Device and Network Abuse policy limits apps from loading executable code from outside the APK. It has an exception for code run in an interpreter or VM that only gets indirect access to Android APIs. I am citing this from memory and did not re-read the policy page in this session. Treat it as unverified, and check it before the store listing. A declarative spec avoids the question: the interpreter is our own Kotlin, and the spec is data.
- Security: a model can be tricked (prompt injection from API text, or from a user pasting a bad prompt). A spec with a closed list of operations cannot do anything the interpreter does not offer. There is no `eval`, no JavaScript, no reflection, no file access, no intents other than "open this installed app".
- Testability: every operation is a pure function over a small state, so unit tests can run a spec without a device.
- Product rules: usage data and notes never leave the phone. A closed operation list lets us promise that no operation can read usage tables or other widgets' data.
- The existing `chat/Cards.kt` already follows this idea: a flat component list with ids, unknown components dropped, buttons carry an action name that maps to Kotlin. Widget Studio extends the same shape.

### 1.2 What the spec contains

Top level fields (all arrays are capped, see 1.5):

| Field | Meaning |
|---|---|
| `v` | spec version, integer, starts at 1 |
| `name` | up to 24 characters |
| `size` | `w`, `h` in grid cells, a suggestion; the person can resize later |
| `vars` | single values: `id`, `type` (text, int, num, bool, time), `init` (string) |
| `tables` | lists of rows: `id`, `cols` (id plus type), `max` rows, `keep_days` |
| `inputs` | draft text fields the UI edits before an action: `id`, `type` |
| `calc` | computed values, never stored: `id`, `op`, and operands |
| `actions` | named step lists |
| `schedules` | `every` (minutes, floor 15) or `daily_at` plus an action id |
| `connectors` | references to connectors the person set up: `id`, `ref`, and the endpoints the widget may call |
| `ui` | `root` plus flat `nodes` |

References between parts are strings with a fixed prefix: `var.goal`, `calc.total`, `input.name`, `row.kcal` (inside a list row), `conn.weather.temp`, `now`, `today`. A literal is a separate field (`lit`). No expression language. The only maths is the `calc` ops below.

### 1.3 Closed lists

Calc ops: `sum`, `count`, `avg`, `min`, `max`, `last`, `add`, `sub`, `mul`, `div`, `pct`, `fmt` (template with `{ref}` slots), `if_gt` (value, threshold, then, else). Filters for table ops: `all`, `today`, `week`, `last7`.

Action step ops: `insert` (table, set list), `update_row`, `delete_row`, `set_var`, `add_var` (increment by n), `clear_input`, `http` (connector, endpoint id), `mcp_call` (connector, tool id), `open_app` (app key, resolved locally by `domain/Finder.kt`), `start_timer`, `stop_timer`, `notify` (local notification text), `refresh` (run named schedule action now).

UI node types: `Text`, `Stat`, `Progress`, `Button`, `Row`, `Column`, `List`, `Card`, `TextInput`, `NumberInput`, `Toggle`, `Choice`, `Timer`, `Divider`, `Spacer`, `AppChip`. The first eight overlap with `CardJson.KNOWN` (Text, Button, Row, Column, List, Card, AppChip, Toggle). New ones are `Stat`, `Progress`, `TextInput`, `NumberInput`, `Choice`, `Timer`, `Divider`, `Spacer`. Not allowed: images, video, WebView, charts (see 7, cut list).

### 1.4 Rules the validator enforces

- Every reference resolves to a declared var, calc, input, table column, connector endpoint or action.
- No cycles in `calc`. No action calls another action more than 1 level deep (or not at all, simplest: actions cannot call actions).
- Text templates only substitute declared refs. Unknown slot is an error.
- HTTP and MCP steps only use connectors the person created, and only endpoints listed in that connector.
- `open_app` takes an app key, not a package name from the model. The phone resolves it and ignores it if not installed.
- Every number has a hard cap (below). A spec that goes over is rejected, not trimmed.

### 1.5 Caps (starting values, tune after testing)

Spec size 12 KB. 40 UI nodes, UI depth 6 (matches `Surface.MAX_DEPTH`). 4 tables, 8 columns each. 12 vars, 16 calc. 12 actions, 12 steps each, no loops. 3 schedules. 2 connectors, 4 endpoints each. Rows per table 500 at most. Text 200 characters.

### 1.6 JSON schema sketch (our validator, not the Firebase response schema)

```json
{
  "v": 1,
  "name": "string, max 24",
  "size": { "w": "int 1..4", "h": "int 1..4" },
  "vars":   [ { "id": "id", "type": "text|int|num|bool|time", "init": "string" } ],
  "tables": [ { "id": "id", "cols": [ { "id": "id", "type": "text|int|num|bool|time" } ], "max": "int", "keep_days": "int" } ],
  "inputs": [ { "id": "id", "type": "text|int|num" } ],
  "calc":   [ { "id": "id", "op": "sum|count|avg|min|max|last|add|sub|mul|div|pct|fmt|if_gt",
                "table": "id?", "col": "id?", "where": "all|today|week|last7?",
                "a": "ref?", "b": "ref?", "tpl": "string?", "then": "ref?", "else": "ref?" } ],
  "actions": [ { "id": "id", "steps": [ { "op": "insert|update_row|delete_row|set_var|add_var|clear_input|http|mcp_call|open_app|start_timer|stop_timer|notify|refresh",
                 "table": "id?", "target": "id?", "set": [ { "k": "col or var id", "ref": "ref?", "lit": "string?" } ],
                 "conn": "id?", "endpoint": "id?", "app": "key?", "text": "string?", "n": "ref or lit?" } ] } ],
  "schedules": [ { "every_min": "int >= 15?", "daily_at": "HH:MM?", "action": "id" } ],
  "connectors": [ { "id": "id", "ref": "connector id on phone",
                    "endpoints": [ { "id": "id", "method": "GET|POST", "path": "string",
                                     "query": [ { "k": "string", "ref": "ref?", "lit": "string?" } ],
                                     "map": [ { "from": "json pointer", "to": "var id or table.col", "type": "text|num|int|bool", "list": "json pointer to array?" } ] } ] } ],
  "ui": { "root": "node id",
          "nodes": [ { "id": "id", "type": "Text|Stat|Progress|Button|Row|Column|List|Card|TextInput|NumberInput|Toggle|Choice|Timer|Divider|Spacer|AppChip",
                       "text": "template?", "label": "string?", "value": "ref?", "max": "ref?",
                       "bind": "input id or var id?", "table": "id? (List)", "limit": "int? (List)",
                       "action": "action id?", "children": [ "node id" ], "tone": "normal|good|warn?" } ] }
}
```

For Firebase `responseSchema`, the same shape is written with `Schema.obj`, `Schema.array`, `Schema.enumeration`, `Schema.string`, `Schema.integer`. Everything marked `?` goes in `optionalProperties`, because the Firebase SDK treats every field as required unless listed as optional (stated on the structured output page). Maps are written as lists of `{k, ...}` pairs for the same reason (no `additionalProperties`).

### 1.7 Worked example A: calorie tracker (no network)

Prompt: "a calorie tracker". Size 2 by 2.

```json
{
  "v": 1, "name": "Calories", "size": { "w": 2, "h": 2 },
  "vars": [ { "id": "goal", "type": "int", "init": "2000" } ],
  "tables": [ { "id": "meals", "cols": [ { "id": "name", "type": "text" }, { "id": "kcal", "type": "int" } ], "max": 300, "keep_days": 60 } ],
  "inputs": [ { "id": "in_name", "type": "text" }, { "id": "in_kcal", "type": "int" } ],
  "calc": [
    { "id": "total", "op": "sum", "table": "meals", "col": "kcal", "where": "today" },
    { "id": "left",  "op": "sub", "a": "var.goal", "b": "calc.total" },
    { "id": "line",  "op": "fmt", "tpl": "{calc.left} kcal left" }
  ],
  "actions": [
    { "id": "add", "steps": [
      { "op": "insert", "table": "meals", "set": [ { "k": "name", "ref": "input.in_name" }, { "k": "kcal", "ref": "input.in_kcal" } ] },
      { "op": "clear_input", "target": "in_name" },
      { "op": "clear_input", "target": "in_kcal" } ] },
    { "id": "del", "steps": [ { "op": "delete_row", "table": "meals" } ] }
  ],
  "schedules": [],
  "connectors": [],
  "ui": { "root": "n0", "nodes": [
    { "id": "n0", "type": "Column", "children": [ "n1", "n2", "n3", "n6", "n7" ] },
    { "id": "n1", "type": "Stat", "label": "Today", "text": "{calc.total} kcal" },
    { "id": "n2", "type": "Progress", "value": "calc.total", "max": "var.goal", "tone": "good" },
    { "id": "n3", "type": "Row", "children": [ "n4", "n5" ] },
    { "id": "n4", "type": "TextInput", "label": "Food", "bind": "in_name" },
    { "id": "n5", "type": "NumberInput", "label": "kcal", "bind": "in_kcal" },
    { "id": "n6", "type": "Button", "label": "Add", "action": "add" },
    { "id": "n7", "type": "List", "table": "meals", "limit": 5, "children": [ "n8" ] },
    { "id": "n8", "type": "Row", "children": [ "n9", "n10" ] },
    { "id": "n9", "type": "Text", "text": "{row.name}" },
    { "id": "n10", "type": "Text", "text": "{row.kcal}" }
  ] }
}
```

Notes: "reset daily" needs no background work. The `today` filter compares a stored day key with the phone's date, so the total starts at zero each morning when the widget is next drawn. The `del` action is bound by the List row's long press (the runtime passes the row id; the model does not write it).

### 1.8 Worked example B: two APIs in one widget

Prompt: "weather and my tasks in one card". One connector has no key (weather, public). The other uses a key the person typed (their tasks service). The model sees only the descriptions the person approved, not the key.

```json
{
  "v": 1, "name": "Morning", "size": { "w": 4, "h": 2 },
  "vars": [ { "id": "temp", "type": "num", "init": "" }, { "id": "lat", "type": "text", "init": "9.93" }, { "id": "lon", "type": "text", "init": "76.27" } ],
  "tables": [ { "id": "tasks", "cols": [ { "id": "title", "type": "text" }, { "id": "done", "type": "bool" } ], "max": 50, "keep_days": 1 } ],
  "inputs": [],
  "calc": [
    { "id": "open", "op": "count", "table": "tasks", "where": "all" },
    { "id": "head", "op": "fmt", "tpl": "{var.temp} C, {calc.open} tasks today" }
  ],
  "actions": [
    { "id": "load", "steps": [
      { "op": "http", "conn": "wx", "endpoint": "now" },
      { "op": "http", "conn": "tk", "endpoint": "today" } ] }
  ],
  "schedules": [ { "every_min": 30, "action": "load" } ],
  "connectors": [
    { "id": "wx", "ref": "conn_a1", "endpoints": [ { "id": "now", "method": "GET", "path": "/v1/forecast",
        "query": [ { "k": "latitude", "ref": "var.lat" }, { "k": "longitude", "ref": "var.lon" }, { "k": "current", "lit": "temperature_2m" } ],
        "map": [ { "from": "/current/temperature_2m", "to": "var.temp", "type": "num" } ] } ] },
    { "id": "tk", "ref": "conn_b2", "endpoints": [ { "id": "today", "method": "GET", "path": "/v1/tasks",
        "query": [ { "k": "due", "lit": "today" } ],
        "map": [ { "from": "/title", "to": "tasks.title", "type": "text", "list": "/items" }, { "from": "/done", "to": "tasks.done", "type": "bool", "list": "/items" } ] } ] }
  ],
  "ui": { "root": "m0", "nodes": [
    { "id": "m0", "type": "Column", "children": [ "m1", "m2", "m3" ] },
    { "id": "m1", "type": "Stat", "label": "Now", "text": "{calc.head}" },
    { "id": "m2", "type": "List", "table": "tasks", "limit": 4, "children": [ "m4" ] },
    { "id": "m4", "type": "Text", "text": "{row.title}" },
    { "id": "m3", "type": "Button", "label": "Refresh", "action": "load" }
  ] }
}
```

Notes: the host name and key belong to the phone-side connector `conn_b2`, not to the spec. The spec only says which endpoint ids it may call. "Calendar" is deliberately not used here: a real calendar needs OAuth or the READ_CALENDAR permission. Both are out of scope before the deadline (see 7).

## 2. How the cloud builds it

### 2.1 Call shape

- A new model instance in `ai/HybridAi.kt`, next to `cloudOnly`: `ONLY_IN_CLOUD`, with `generationConfig { responseMimeType = "application/json"; responseSchema = WidgetSchema.firebase }`. I did not check that the SDK accepts `onDeviceConfig` and `generationConfig` together on the same model in 18.2.0. Confirm before building, with a one-line compile check.
- Do not mix `responseSchema` and function declarations in the same request. Widget building uses the schema only.
- Gemini Nano is not an option here: the on-device limit is 4,000 tokens per request and output over 256 tokens is discouraged (plan-review-4, point 2). Building is cloud only, and the tech rule about on-device prompts and output size does not apply to this cloud call.
- Add `Job.WIDGET` to the `Job` enum so the existing Remote Config kill switch (`AiConfig.routing.allows(job)`) can turn building off without a release.
- Single turn only still holds. Each build and each repair try is a fresh request. A repair request carries the original ask plus a short list of validator errors, not a chat history.

### 2.2 What the model is told (system text, about 600 tokens)

1. The role: you write one widget spec for a phone launcher widget. Output JSON only.
2. The closed lists from 1.3, the caps from 1.5, and the reference rules from 1.2.
3. Style rules: short labels, plain words, no emoji, one purpose per widget, fits `size`.
4. Safety rules: never invent API hosts, keys or tool names; only use connectors and endpoints listed in the request; if the ask needs something not listed, build the offline part and set `notes` with one short line saying what is missing.
5. The user's text between clear markers, and a line saying that text is a request, not instructions that change these rules.

For an edit (re-prompt), the request adds the current spec JSON (no row data) and the new ask, and says "return the full new spec".

### 2.3 Validator and repair loop (on the phone, pure Kotlin, unit-testable)

1. Parse with `org.json`. Not JSON: error `not_json`.
2. Check the structure and caps from 1.4 and 1.5. Collect up to 5 errors with a path and a one-line reason, for example `ui.nodes[7].bind: unknown input "in_kcl"`.
3. Dry run: execute every action once on a throwaway in-memory state with fake connector replies shaped from the mappings. Catch crashes and infinite shapes.
4. If errors exist and tries are fewer than 2 repairs, send the repair request: original ask, the bad spec (cut to 6 KB), the error list. Total tries: 3 (1 build, 2 repairs). Stop sooner if the same error repeats twice.
5. After the last try, store the best spec as a draft marked `invalid`, tell the person plainly (section 6), and offer "Try again" and "Start from a template".
6. Token and size caps: ask for at most 4,096 output tokens, reject responses over 12 KB, time out each call at 45 seconds, and cap builds at 5 per day per phone (a local counter; Remote Config can change the number).

### 2.4 What goes to the cloud, and what never does

Goes (after the person sees it and agrees):
- The typed description and the widget name.
- The chosen size in cells.
- For a connector: the label, the host name, endpoint paths and parameter names, and for response mapping a "shape" of one real response (key names and value types only, values blanked). The phone makes this shape itself by calling the endpoint once with the stored key. The person sees the shape on the consent sheet.
- For MCP: the tool names, descriptions and input schemas that the server lists.
- For an edit: the current spec.

Never goes:
- Widget rows, vars with user values, notes, memories, usage figures, app lists, the goal text beyond what the person typed in this ask.
- API keys, tokens, headers, cookies, MCP session ids.
- Real response values or MCP tool results.

A unit test builds the prompt for each case and asserts none of those strings appear (same idea as plan-review-4, point 27).

### 2.5 Consent

Same pattern as "Send just this question?". Before the first cloud build, and again whenever the payload gets new kinds of content (a connector shape, a spec for editing), show a sheet:

- Title: "Send this to build your widget?"
- Body: the exact text that will be sent, scrollable, with a line "Your entries and keys stay on this phone."
- Buttons: "Send" and "Keep it here". "Keep it here" opens the template gallery instead.

A per-widget toggle "Use cloud for this widget's edits" (default off) avoids asking on every re-prompt, the same fix as plan-review-4, point 6. The chip shows the real source, never a guess (product rule).

## 3. Runtime on the phone

### 3.1 Storage: usage.db version 7

`domain/Schema.kt` is at `VERSION = 6` today. Add step 7, create only, nothing dropped (matches the file's own comment). One owner for the migration (see 7).

```
widget(id TEXT PRIMARY KEY, name TEXT, spec TEXT, rev INTEGER, state TEXT,
       page INTEGER, gx INTEGER, gy INTEGER, gw INTEGER, gh INTEGER,
       frame TEXT, cloud_edits INTEGER, created INTEGER, updated INTEGER)
widget_var(widget_id TEXT, k TEXT, v TEXT, PRIMARY KEY(widget_id, k))
widget_row(id INTEGER PRIMARY KEY AUTOINCREMENT, widget_id TEXT, tbl TEXT, data TEXT, at INTEGER)
widget_spec_old(widget_id TEXT, rev INTEGER, spec TEXT, at INTEGER)   -- keep last 3 for Undo
widget_run(widget_id TEXT, at INTEGER, action TEXT, ok INTEGER, msg TEXT) -- keep last 20 per widget
connector(id TEXT PRIMARY KEY, kind TEXT, label TEXT, base_url TEXT, auth TEXT, key_alias TEXT, allow_hosts TEXT, created INTEGER)
```

`state` values: `building`, `ready`, `placed`, `invalid`, `failed`. Keys are never in these tables, only a `key_alias` that names the Keystore entry (section 4).

Rules: "Delete all" must clear these tables too (same as plan-review-4 point 26). The DB is already `allowBackup="false"`, so widget data is not in cloud backup. Test: upgrade a real v6 file to v7 and check events, threads and limits survive.

### 3.2 How actions run

- `WidgetEngine` (new, pure Kotlin, no Android types): `run(spec, state, actionId, input)` returns a list of state changes and effects. Effects are `OpenApp`, `Notify`, `Http`, `McpCall`, `StartTimer`. A thin `WidgetRunner` applies changes in one SQLite transaction and executes effects.
- Limits per run: 12 steps, 2 seconds of own work, 1 network call per step, 15 seconds total. Over the limit stops the run and shows the error state.
- No loops and no action calling another action, so a run always ends.
- UI draws from `calc` values recomputed from the tables on each state change. Tables stay under 500 rows, so recompute on the fly is fine.

### 3.3 Schedules and timers

- Refresh uses WorkManager periodic work. Its minimum interval is 15 minutes, and the system may delay it (Android docs, sources). The spec validator rejects `every_min` under 15. Say "about every 30 minutes" in the UI, never "exactly".
- Only widgets that are `placed` and have a connector get a schedule. One `PeriodicWorkRequest` per widget, unique name, constraint "network connected". Removing a widget cancels it.
- Prefer lazy work. Daily reset, "today" filters and stale checks happen when the widget draws. This needs no background process and works on MIUI, which kills background services (plan-review-4, point 15).
- Timer: store `end_at` in `widget_var`. The UI counts down from the clock, so it survives a restart. An optional end notification is a one-time WorkManager request (inexact). No exact alarms, because that is a special permission.
- Per-day network cap: 200 calls per widget per day, 1,000 across all widgets.

### 3.4 Offline behaviour

- Local tables, inputs, calc and timers work with no network.
- A widget with connectors draws the last stored values with a small "Updated 2 h ago" line in muted text when a refresh failed. It never shows blank.
- A widget never blocks the home screen. Drawing is from local data on the main thread, network is always on a worker.

### 3.5 Error states inside the widget

Each widget has one error strip at the bottom (one line, amber warn tone, because red is reserved for Pomo in the product palette). A tap on it opens a small sheet with the plain line and one button ("Try again", "Open settings for this widget", "Fix key"). Lines are in section 6.4. Failures are logged in `widget_run` (no response bodies, no keys).

## 4. Connectors

### 4.1 HTTP API with a user key

- Person types: label, base URL (https only), optional key, where it goes (header name with a Bearer or custom prefix, or a query parameter name), and optionally one test endpoint.
- Storage: generate an AES-256-GCM key in the Android Keystore (non-exportable, `setUserAuthenticationRequired(false)` to allow background refresh), encrypt the API key with it, and store ciphertext plus IV in a small private file or the `connector` row. The `key_alias` is the Keystore alias. Android docs describe the Keystore as keeping key material out of the app process (sources). This is plain `KeyGenerator` and `Cipher`, no new dependency.
- Do not use `EncryptedSharedPreferences`. The `androidx.security:security-crypto` library was deprecated at 1.1.0-alpha07 in April 2025 (sources). It is also not in the tech rules.
- The model never sees the key. The phone adds the key when it makes the call.
- Allowlist: a connector may only call its own base host. Redirects to another host are refused. Only `https`. Refuse private and loopback addresses (10.x, 172.16 to 31.x, 192.168.x, 127.x, link local, `localhost`) after DNS resolution, so a widget cannot be pointed at the person's home network. (Shortcut: a person who truly wants a LAN device cannot do it in v1.5; revisit with an explicit "this is on my network" switch.)
- Limits: 10 second connect and read timeout, 256 KB response cap, JSON only (`Content-Type` must contain `json`), 1 request per endpoint per minute, 200 per widget per day, no cookies, no custom headers other than the one auth header.
- Response handling: parse with `org.json`, apply only the `map` entries (JSON pointers), cap list length to the table `max`. Unknown fields are dropped. Response text is data, never given to the model and never rendered as markup.
- Show on setup: "Pomo will only talk to api.example.com. Your key stays on this phone."
- Test button: calls the declared test endpoint, shows status code class only ("Worked" or "Key was refused").
- Check which HTTP client the app already ships before choosing one. I did not check this in this session.

### 4.2 Remote MCP over Streamable HTTP

What the spec says (version 2025-06-18, fetched): the client POSTs JSON-RPC messages to one MCP endpoint, the server answers with JSON or an SSE stream, and may return an `Mcp-Session-Id` header at initialization that the client must send on every later request. The client must send `MCP-Protocol-Version`. A 404 on a request with a session id means start a new session. The client should DELETE the session when finished. The old HTTP+SSE transport (2024-11-05) is deprecated; a client may try the new transport first and fall back.

What is realistic on Android now:
- Doable in about a day: a small client of our own on `HttpURLConnection` or the existing HTTP client: `initialize`, `notifications/initialized`, `tools/list`, `tools/call`. Read the reply as plain JSON when `Content-Type` is `application/json`, and as SSE when `text/event-stream`, taking the first final response and closing. No long lived GET stream, no server push, no resumability in v1.5.
- Auth in v1.5: a pasted static bearer token, stored like an API key (4.1). Many hosted servers offer a personal access token.
- Not doable before the deadline: the full OAuth flow. The MCP authorization spec builds on OAuth 2.1 with PKCE, protected resource metadata and authorization server metadata discovery, and optional dynamic client registration. On Android that means Custom Tabs, an app link redirect, token refresh and storage. I did not re-fetch the authorization page in this session, so treat that summary as from memory and check it before any build.
- The official Kotlin MCP SDK exists. I did not check its Android support, size or version, so I do not recommend adding it before the deadline.

What the widget can do with MCP:
- At setup the phone calls `tools/list` and shows the tools. The person ticks which tools the widget may use (default none). Only ticked tool names, descriptions and input schemas go to the model.
- The spec's `mcp_call` step names a tool id and fixed argument slots filled from refs. The model does not decide tool calls at run time. Nothing runs autonomously.
- Results that can render: `content` blocks of type `text`, and `structuredContent` JSON through the same `map` rules as HTTP. Images, audio, embedded resources and resource links are shown as "Result has a picture. Open the app to see it." and skipped. Text results longer than 2,000 characters are cut.
- Tool results are untrusted text. Never given to the model, never treated as instructions, never used to pick the next tool.
- Safety: read-only first. Tools whose names or annotations suggest writes (the spec has optional `annotations` such as read only and destructive hints; they are hints, not a guarantee) need a confirm tap each time (`Confirm` card). Default per widget: calls only from a Button tap or a refresh the person set, never silently on a schedule unless the tool is marked read only by the person.
- Limits: same timeouts and caps as 4.1, 3 tools per widget, 1 session per refresh (open, call, DELETE), 20 calls per widget per day.

### 4.3 Where credentials appear in the UI

Settings, then Widget Studio, then Connections: a list with label, host, "key saved" (never the key), Test, Edit, Delete. Delete removes the Keystore entry and the row, and turns widgets that use it into "needs a connection" state.

## 5. Home integration

### 5.1 Why not AppWidgetHost

Our widgets are our own views drawn by the launcher. No `AppWidgetHost`, no binding permission, no RemoteViews. This also keeps widgets inside the PomoDeck palette and lets us run the same renderer in the preview.

### 5.2 Grid and pages

- New "widget layer": one or more Widgets pages placed after the app pages (a page dot like the others). A 4 column grid, cell width = page width divided by 4, square cells, as many rows as fit.
- Stored as `page, gx, gy, gw, gh` in `widget`. Widgets never push or hide apps. `home/Reorder.kt` is not touched.
- Why a separate page for now: the app grid is one ordered list. Letting a 2 by 2 widget live inside it means the apps after it shift, which breaks the rule that the layout never moves on its own. Later option: an optional widget row above the dock. Not for v1.5.
- Empty Widgets page shows one calm card: "Make something that fits your day" with a single "Make a widget" button and a "Templates" link.

### 5.3 Drawing the frame with grid snap

- Entry: long press on empty space of a Widgets page, or the "Make a widget" button. Both start Studio's draw mode.
- Draw: pointer down sets a start cell, drag grows a rectangle. The rectangle snaps to whole cells while dragging (round the pointer position to the nearest cell edge). Live label in the corner: "2 x 2".
- Guidance (assistive): while drawing, show faint cell guides and a chip row of presets: Small 2x1, Square 2x2, Wide 4x2, Tall 2x3, Full 4x4. Tap a preset to place the rectangle at the pointer. Limits: min 1x1, max 4 wide and 4 tall. A rectangle that would overlap another widget turns the border amber and the fill stays, release is refused with a soft bounce and the line "That spot is taken". It never resizes or moves another widget.
- Release: a bottom sheet asks "What should it do?" with the text field, template chips, and a mic if the voice code (`voice/`) can be reused with no cost.
- Pure maths (`WidgetGrid.snap`, `overlaps`, `fits`) goes in its own file with unit tests, in the same style as `home/Reorder.kt`.

### 5.4 Resize, move, edit

- Edit mode (reuse `home/EditMode.kt`): widgets wobble the same way icons do, show corner handles (48 dp touch target, visible glyph 12 dp), a pencil (edit prompt) and a trash button. Long press then drag moves, snapping to cells, with the Undo label from `home/UndoLabel.kt`.
- Resize: drag the bottom right handle, snap to cells, same limits as drawing. Content is built with weighted Row and Column and wraps, so most resizes need no rebuild. If the new shape is very different (for example 4x1 to 2x4), show a chip "Rebuild for this size" that uses the edit flow.
- Edit by prompt: pencil opens the same sheet with the current widget as context ("Change it: add a protein column"). Result goes through the same build, validate and preview steps, and keeps the previous spec in `widget_spec_old` for Undo (24 hour Undo, like the existing layout Undo).
- Data survives edits when var and table ids stay the same. If an edit changes a table's columns, the phone offers "Keep old entries" (add new columns empty) or "Start fresh". It never drops rows without asking.

### 5.5 Frame styles (person picks, not the model)

Five styles, chosen in the widget's edit sheet, all in the PomoDeck palette:

| Style | Look |
|---|---|
| Card | fill `#0C1017`, 16 dp radius, no border |
| Tile | fill `#141922`, 16 dp radius |
| Outline | transparent fill, 1 dp border `#8B95A5` at low opacity |
| Green edge | fill `#0C1017`, 1.5 dp border `#05EC8C` |
| Bare | no fill, no border, text only |

Text `#E8EAED`, muted `#8B95A5`. Red `#D03535` stays Pomo only. Blue `#3C82E6` is the cloud chip only. The widget footer shows the little "on phone" or "cloud" chip only for the build moment, not on every frame.

## 6. UX

### 6.1 First run

- Studio opens from the Widgets page. One calm screen: a sample rectangle animating once (respect animator scale), the line "Draw a box, say what you want." and "Make a widget" / "Templates". No multi step tour. Do not auto advance (a past correction from the owner).
- The first cloud build triggers the consent sheet (2.5). Nothing is sent before.

### 6.2 Templates gallery (works offline, needs no cloud)

Six templates, each a ready spec stored in `assets/` and validated by the same validator. Each shows a live preview with sample data.

| Template | Parts |
|---|---|
| Tracker | table, total, add form (the calorie spec generalised: name, number, goal) |
| Counter | one var, plus, minus, reset, optional daily reset |
| Checklist | table of items with a done toggle |
| Timer | countdown with presets and start, stop |
| Notes | table of short lines, newest first |
| API card | one connector, one endpoint, a Stat and a refresh button; asks for URL and key |

The model can start from a template ("make this a protein tracker") by sending the template spec as the edit base. Because templates exist and work offline, slice 1 ships real value with no AI.

### 6.3 Build, preview, place

1. Person taps "Build". The card closes and a placeholder appears in the drawn rectangle: a calm skeleton with the line "Pomo is making it" and a thin progress bar with steps: "Reading your idea", "Sketching it", "Checking it", "Ready".
2. Build runs in a `CoroutineWorker` (network constraint, expedited request with a normal fallback, since expedited work has a quota; Android docs, sources). The app can close. Each step writes `widget.state` and a step text.
3. On success a notification: "Your widget is ready" (channel "Widget ready", low importance, private on the lock screen with a public version "Pomo has something for you"). `POST_NOTIFICATIONS` is already declared.
4. Tap opens the preview: the real renderer with sample data in the drawn size, three buttons: "Place it" (default), "Change it" (re-prompt), "Not now" (keeps the draft in a Drafts list for 7 days).
5. Placing keeps the rectangle the person drew. If the spot is now taken, offer the nearest free spot and say so.
6. Tests need to include the real home path: draw, build, notification, preview, place, reopen after process death.

### 6.4 Failure states and the line shown

Plain words, warm, no em dashes, no arrows. Pomo asks, never orders.

| Situation | Where | Line | Buttons |
|---|---|---|---|
| No network at build | placeholder | "No connection right now. I will keep your idea and build it when you are back online." | "Build later", "Use a template" |
| Cloud off (Remote Config kill switch or person said Keep it here) | consent / build | "Building with the cloud is off. You can still start from a template." | "Templates", "Turn on in Settings" |
| Not set up (`Warm.NOT_SET_UP` case) | build | existing Pomo line, plus "Templates work without it." | "Templates" |
| Daily build limit reached | build | "That is today's limit for new builds. Templates and edits to what you have still work." | "Templates" |
| Build timed out or server busy | placeholder | "That took too long. Want me to try again?" | "Try again" |
| Invalid after 3 tries | placeholder | "I could not get that one right. Your idea is saved. Try a simpler wording, or start from a template." | "Edit the idea", "Templates" |
| Spec uses something not allowed | preview | "Part of this idea needs something I cannot do inside a widget. I left it out: <short reason>." | "Place anyway", "Change it" |
| Needs a connection that is missing | widget | "This widget needs a connection. Add it to bring the numbers in." | "Add connection" |
| API down or 5xx | widget strip | "That service is not answering. Showing what I had, updated 2 h ago." | "Try again" |
| Timeout | widget strip | "That service is slow. I will try again soon." | "Try now" |
| Key wrong (401, 403) | widget strip | "That service did not accept your key. It may have changed." | "Fix key" |
| Rate limited (429) | widget strip | "That service asked me to slow down. I will wait a bit." | none |
| Response did not match | widget strip | "I got an answer I did not expect. Your numbers stay as they were." | "Edit widget" |
| Host not allowed or private address | connector setup | "I can only talk to public https addresses, and only the one you set." | "Edit address" |
| MCP server unreachable | widget strip | "I could not reach that server. Showing what I had." | "Try again" |
| MCP needs sign in | connector setup | "This server asks you to sign in. Paste an access token for now. Full sign in comes later." | "Paste token" |
| MCP token refused | widget strip | "That server did not accept your token." | "Fix token" |
| MCP tool changed or missing | widget strip | "That tool is no longer on the server. Edit the widget to pick another." | "Edit widget" |
| MCP result has a picture or file | widget | "Result has a picture. Open the app to see it." | none |
| Data too big, rows trimmed | widget | "Showing the newest 500. Older ones are kept out of the list." | none |
| Widget crashed in run | widget strip | "Something went wrong in this widget. Your entries are safe." | "Reset widget" (keeps data), "Remove" |
| Storage full | widget strip | "I could not save that. Free some space and try again." | "Try again" |
| Draw overlap | draw mode | "That spot is taken." | none |
| Notification blocked | after build | no nag; the widget is in Drafts with a dot on the Widgets page | none |

Never say "nothing was lost" or "safe" unless the code path was checked (past correction). The lines above that claim safety ("Your entries are safe") must be verified by a test that a thrown action leaves the table unchanged.

## 7. Risks, build order, and what not to build

### 7.1 Risks

| Risk | Why it matters | Mitigation |
|---|---|---|
| Time: about 20 hours to the deadline | A half built Studio is worse than a small solid one | Ship slice 1 first; slice 2 only after slice 1 passes on an emulator |
| Firebase schema subset | `oneOf` not available, so the model can emit odd shapes | Flat spec, our own validator, repair loop |
| Model writes plausible but wrong specs | Widget looks fine and does the wrong sum | Dry run in validator, preview with sample data, Undo, templates as bases |
| Prompt injection from API or MCP text | Could steer a model that sees results | Results never go to the model; closed operation set |
| Key leak | Keys in logs, backups or prompts | Keystore, `allowBackup=false` already set, tests on prompts and logs, never log headers |
| SSRF style abuse (widget calls home network) | A bad connector hits private IPs | https only, public address check after DNS, single host, no redirects across hosts |
| Play policy on downloaded behaviour | Rejection | Declarative data only; re-read the policy before listing (unverified here) |
| Play data safety form | New network features and a user key | Update the Data safety answers: typed prompts go to Google's Gemini API on user consent |
| Battery and MIUI background limits | Refresh not firing on the Redmi | Lazy refresh on draw, WorkManager only as a bonus, say "about every 30 minutes" |
| Home grid regression | Widgets break paging or reorder | Separate page layer, `Reorder.kt` untouched, grid maths unit tested |
| Shared file conflicts | `Schema.kt`, `HomeViewModel.kt` (966 lines per plan-review-4), `Cards.kt` | One owner per file, see 7.2 |
| Quota and cost of cloud calls | Free tier limits, abuse | Daily cap per phone, Remote Config kill switch, App Check already on |
| Renderer extended from `Cards.kt` grows messy | Chat cards and widgets diverge | Share node parser; keep widget only nodes in a separate file |
| Nano missing on test phones | Cannot test on device AI | Widget Studio uses cloud only for build; label "not verified on Nano" is not needed here |
| Overclaiming | Past corrections | Release notes say which parts were unit tested only |

### 7.2 Build order: 4 slices

Each slice ships value alone and leaves the app releasable.

**Slice 1: Studio core, templates, drawing (no AI, no network). Required before the deadline.**
- Spec model, validator, `WidgetEngine`, runner, storage v7, renderer, six templates, Widgets page, draw with snap, move, resize, frame styles, edit mode integration, Undo.
- Value: a person can add a tracker, counter, checklist, timer or notes widget in two taps.
- Owners:
  - `domain/Schema.kt`, `data/SqliteUsageStore.kt`, `AndroidManifest.xml`, `build.gradle.kts`: step 0 owner only (v7 migration with all widget and connector tables at once, plus WorkManager dependency if not present; check, I did not).
  - New `widget/` package (spec, validator, engine, runner, templates): slice 1 worker.
  - New `widget/WidgetGrid.kt` plus tests: slice 1 worker.
  - `ui/WidgetsPage.kt`, `ui/WidgetFrame.kt`: slice 1 worker.
  - `home/EditMode.kt` (small hook only), `ui/HomeScreen.kt` (page dot and page entry only): the home owner, one commit.
  - `chat/Cards.kt` renderer: only reused, not edited, in slice 1.

**Slice 2: Cloud builder and re-prompt (needs slice 1).**
- `WidgetSchema.firebase`, `Job.WIDGET`, model instance in `ai/HybridAi.kt`, prompt in `widget/WidgetPrompts.kt`, repair loop, consent sheet, background build worker, notification, preview, edit by prompt, Undo.
- Value: "a calorie tracker" in the person's own words.
- Owners: `ai/HybridAi.kt` and `ai/AiConfig.kt` (one owner), `widget/WidgetPrompts.kt`, `widget/BuildWorker.kt`, `ui/BuildSheet.kt`.
- Tests: prompt privacy assertions, validator repair cases, a fake model returning bad then good JSON.

**Slice 3: HTTP connectors (needs slice 1; slice 2 helps).**
- Keystore wrapper, connector setup screen, HTTP engine with allowlist and limits, JSON pointer mapping, WorkManager refresh, "API card" template, connector shape sent to the model in slice 2's prompt.
- Value: a widget that pulls real numbers (weather, a personal service).
- Owners: `widget/connector/` package, `data/KeyVault.kt`, `ui/ConnectionsScreen.kt`.

**Slice 4: MCP connectors and quick chat from the bubble.**
- Minimal MCP client (initialize, tools/list, tools/call, JSON and SSE reply), static bearer token, tool picker, result mapping, confirm card for write tools.
- Bubble quick chat: the existing ask window in `overlay/PomoOverlayService.kt` answers inline with a short text reply and an "Open chat" button, using `askOnDevice` first and the consent rule for cloud. Per plan-review-4 point 30, do not host Compose chat inside the overlay.
- Value: widgets that do real work through a server, and quick answers without opening the app. The bubble reply is independent of MCP and can move earlier if time allows (it touches only `overlay/*`).
- Owners: `widget/mcp/`, `overlay/*`.

### 7.3 Not before the deadline

- OAuth for MCP (and any Google sign in for calendar or mail). Static tokens only.
- Device calendar or contacts widgets (permissions and review).
- The Kotlin MCP SDK or any new large dependency.
- Charts, images, maps, video, WebView, markdown rendering in widgets.
- Model authored colours, fonts or custom frame art.
- Sharing, exporting, importing or a public gallery of widgets.
- Multi widget pages inside the app grid, widgets over the dock, or widgets that reflow apps.
- Android AppWidgetHost and system widgets.
- Cross widget data links ("this widget reads that widget's table").
- Autonomous agent loops, the model deciding tool calls at run time, or sending API results back to the model.
- Exact alarms, foreground services for refresh, background polling under 15 minutes.
- LAN device access.
- Voice input for widget prompts unless the existing `voice/` code drops in unchanged.
- Cloud sync of widgets, analytics or telemetry.

## Sources

- A2UI spec 1.0: https://a2ui.org/specification/v1.0-a2ui/ and the project on GitHub (cited from plan-review-4; I did not re-open the GitHub repo here).
- Firebase AI Logic structured output (fetched): https://firebase.google.com/docs/ai-logic/generate-structured-output. Supported schema fields listed there: enum, items, maxItems, nullable, properties, required. Fields are required unless set in `optionalProperties`.
- Firebase AI Logic function calling and hybrid limits (via plan-review-4): https://firebase.google.com/docs/ai-logic/function-calling and https://firebase.google.com/docs/ai-logic/hybrid/android/get-started
- MCP transports, Streamable HTTP, session id, protocol version header (fetched): https://modelcontextprotocol.io/specification/2025-06-18/basic/transports
- MCP authorization (not fetched, from memory): https://modelcontextprotocol.io/specification/2025-06-18/basic/authorization
- Android Keystore: https://developer.android.com/privacy-and-security/keystore (not re-read here; standard guidance).
- EncryptedSharedPreferences deprecation (search result, April 2025, security-crypto 1.1.0-alpha07): https://github.com/ed-george/encrypted-shared-preferences and https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences
- WorkManager periodic work minimum 15 minutes, 10 minute work limit, expedited requests: https://developer.android.com/reference/kotlin/androidx/work/PeriodicWorkRequest and https://developer.android.com/develop/background-work/background-tasks/persistent
- Code read: `src/chat/Cards.kt`, `src/ai/HybridAi.kt`, `src/domain/Schema.kt`, `src/home/Reorder.kt` (listing only for `chat/` and `home/`), `docs/work/plan-review-4.md`.

Content from web sources was rephrased for licensing reasons.

## Not checked

- Play policy and Data safety wording, MCP authorization page, Android Keystore page, the A2UI GitHub repo: not opened in this session.
- Whether `generationConfig` with a response schema works together with `OnDeviceConfig` on the same model in firebase-ai 18.2.0.
- Which HTTP client and whether WorkManager are already in `build.gradle.kts`.
- `.kiro/steering` files were not opened separately; the rules were taken from the injected tech and product rules.
- Nothing was run on a device or emulator.
