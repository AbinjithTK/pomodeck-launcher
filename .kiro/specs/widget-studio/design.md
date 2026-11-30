# Widget Studio: design

Full detail: `docs/design/v15-widget-studio.md`.

- Spec: flat JSON (`vars`, `tables`, `inputs`, `calc`, `steps`, `schedules`, `connectors`, `calls`, `components`), refs `var.`, `calc.`, `input.`, `row.`, `now`, `today`, literals with a leading apostrophe, no expression language. Component list uses the `Cards.kt` shape (`id`, `component`, `children`).
- Validator: `widget/WidgetValidator.kt`, pure, codes `E_JSON E_SIZE E_VERSION E_ID E_CAP E_UNKNOWN E_REF E_CYCLE E_TYPE E_TPL E_ACTION E_ROW E_CONN E_FEED E_SCHEDULE E_UI E_DRY`. Caps: 12 KB, 40 components, 4 tables, 12 actions, 40 steps, 2 connectors, 6 calls.
- Engine: `widget/WidgetEngine.kt`, pure; `WidgetRunner` applies one SQLite transaction per run (staged commit). No loops, steps never call actions.
- Build lanes: R rules to template, D on-device template fill (`ONLY_ON_DEVICE`, under 256 output tokens), C cloud full spec (`ONLY_IN_CLOUD`, `responseSchema`, `Job.WIDGET`, after Send). Repair loop: 1 build and 2 repairs, errors only, no chat history.
- Storage: usage.db v7 adds `widget`, `widget_var`, `widget_row`, `widget_old`, `widget_run`, `connector`. Counters in `layout` keys `w.*`. Keys: Keystore AES-GCM alias `pd_conn_<id>`, ciphertext in `connector.secret_enc`.
- Home: widget layer after the last app page, 4 column grid, `pitch = (pageWidth - 32dp) / 4`, 8dp gaps, pure maths in `widget/WidgetGrid.kt`. `Reorder.kt` is not edited. Edit mode adds pencil, trash, resize handle and frame button.
- Bubble: tap on home opens the ask in the bubble, calls the panel ask in `ChatViewModel`, shows up to 3 exchanges in memory, link to full chat.
- Connectors: `HttpURLConnection`, https only, one host, no redirects, public address check, 10 s timeouts, 256 KB, JSON only. MCP: Streamable HTTP 2025-06-18, static bearer token, tools ticked by the person, write looking tools always confirm.
- Palette: no amber. Warn is `TextMain` on `Surface2` with a muted outline. Red stays Pomo only, blue stays the cloud chip.
- Slices: W1 core and templates and drawing, W2 quick chat and cloud builder, W3 HTTP connections, W4 MCP. One after another.
