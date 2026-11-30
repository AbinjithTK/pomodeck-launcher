# Widget Studio W3: real numbers from web services

Commit: see the last line of this note (local main, not pushed).

## What was built
- `data/KeyVault.kt`: `KeyVault` over a `KeyBackend`. The real backend is an AES-256-GCM key per connection in the Android Keystore (alias `pd_conn_<id>`, IV made by the store, no unlock needed). Errors carry a fixed code only, never a message or cause. No plain text fallback. `forgetAll()` removes every `pd_conn_` alias.
- `widget/connector/ConnectorGuard.kt`: https only, one public host, no userinfo, port 443 only, no query or fragment in the base, no IP literal, no one-word or `.local/.internal/.lan` names, path rules (no `..`, `//`, `@`, `%`, query), header and parameter name rules, and the full private address table (0/8, 10/8, 100.64/10, 127/8, 169.254/16, 172.16/12, 192.0.0/24, 192.0.2/24, 192.168/16, 198.18/15, test nets, multicast, reserved, IPv6 loopback, fc00::/7, fe80::/10, mapped IPv4, 64:ff9b::/96, 6to4, documentation).
- `widget/connector/ConnectorHttp.kt`: request builder (`CallRequest`) and `ConnectorHttp.fetch`. Host is always the connection's. Query may only hold vars, literals, `now`, `today`; entries, rows and calc totals are refused. The key is added by the phone as a bearer header, a named header, or a query parameter. The name is resolved on every call and refused if any address is private. Redirects are never followed, content type must be JSON, 256 KB cap enforced while reading, 10 s connect and read. The real transport is `HttpURLConnection` (no new library) with a socket factory that checks the address the phone really connected to, so DNS rebinding between check and connect is covered.
- `widget/connector/JsonMap.kt`: JSON pointer reading (RFC 6901), `map` entries for vars and for list feeds, typed, text cleaned and cut.
- `widget/connector/CallRunner.kt`, `CallCaps.kt`: finds the connection by the spec's ref, opens the key only to build one request, caps (200 a widget a day, 1,000 in all, one a minute per call, counted in `meta` under `w.`), maps the answer. Also `ConnectionTester` and `DryFetcher` (validator dry run).
- `widget/connector/WidgetRefresh.kt`: network first with no lock, then re-read state and save in one short step (a refresh never overwrites an entry added meanwhile). WorkManager periodic job per widget (network required, never under 15 minutes, UPDATE policy), lazy refresh when a widget page is shown, `purge()` for Delete everything.
- `widget/WidgetSchedule.kt`: schedule math (`every_min`, `daily_at`, 15 minute floor, early tolerance).
- Engine: `call` step is a segment break; a failed call returns `Failed` and nothing is written. Validator: http calls checked (declared connector, `conn_xxxxxx` ref, path, vars and literals only, map target kinds and types, feed tables, no text from a service in notify). MCP stays refused (W4).
- Schema v8: `connector` table (W1 left it out). `secret_enc` holds sealed text only. In `WIDGET_TABLES`, so Delete everything clears it.
- UI: `ui/ConnectionsScreen.kt` (S12 list, S13 form with Test, key field masked and "key saved", "Save without key" when the secure store is missing), API card sheet (template chip "API card": pick connection, path, settings, where the number sits, Test shows the found value, Preview). Error strip on the widget with the plain line and one button (Fix key, Try again, Add connection). Connections entry in Deck, Privacy. Delete everything also forgets keys and stops the refresh jobs.

## Tests
- 448 unit tests pass, 0 failed (388 before; 60 new or changed). New: `KeyVaultTest`, `ConnectorGuardTest`, `JsonMapTest`, `ConnectorHttpTest`, `CallRunnerTest`, `WidgetScheduleTest`, `WidgetCallTest`, plus `SchemaV7Test` and `TasksTest` moved to v8. Fakes only; the real Keystore is not in a JVM test.
- Covered: host and address table, redirect and 3xx, content type, size cap on an endless stream, timeouts, wrong host in the url, key placement in exactly one place, key with a line break refused, keys never in failure codes, widget data never in the request, caps, day rollover, schedule math, a failed second call leaves state unchanged, Delete everything forgets only `pd_conn_` aliases, copy has no dashes, arrows or codes.

## Checked on a device
Emulator `qa_pomo` on port 5600, `-gpu host`, real network, debug build:
- Added a connection with no key to a public JSON service, Test showed "Worked".
- Added a second one with a fake key as a bearer token: Test showed "That service did not accept your key. It may have changed." The key saved through the real Keystore ("key saved").
- API card on the keyless connection: Test found "60", placed the widget, Refresh and lazy refresh showed 60.
- API card on the fake-key connection: the widget showed the key strip with "Fix key"; tapping it opens Connections.
- Wifi and data off, Refresh: "No connection right now. Showing what I had, updated 3 min ago." and the old number stayed.
- The fake key was not found in the app's files, databases or preferences, or in logcat. No FATAL.
- Delete everything: Connections list empty afterwards.
- Redmi (real phone): `adb install -r` only. `usage.db` went version 7 to 8, events 11,822 before and 11,895 after (kept, new ones added), `connector` table created, no FATAL in logcat. No Redmi screenshots, no taps.

## Not checked or not done
- Cloud builds with connectors: the build prompt and schema still offer no connectors or calls. plan-review-6 point 12 needs a written owner decision on sending host, paths and a response shape; nothing was added to `WidgetPrompts.kt`.
- Per-widget "This widget sends: ..." preview line (review point 13) is not needed because calls may only send vars and literals; no `sends` list exists.
- Real Keystore failure paths (key lost after a system update, no secure store) are only covered by fakes.
- Background job timing on the Redmi (MIUI) and the periodic worker were not observed; only lazy refresh and the button were seen.
- Release (R8) build was not run. No screenshots were saved to the repo (the screenshot folder did not exist).
- `shortcut:` a call's query reads state as it was when the run started, so a step before a call cannot feed it. Lazy refresh loops each minute while a page is shown.
- Concurrency: a local action reads the cached state, so a refresh that lands between two taps can show old feed values until the next refresh. Entries are never lost.

Commit sha: 544bb7d
