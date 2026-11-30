# Widget Studio W4: server (MCP) connections, and connections in the cloud build

Commit: see the last line (local main, not pushed).

## Built
- `widget/mcp/McpWire.kt`: JSON-RPC framing, protocol 2025-06-18. A reply is a JSON body or an event stream, read only until the message with our own id. Errors keep the code, never the server text.
- `widget/mcp/McpClient.kt`: initialize, initialized, one request, DELETE. Keeps `Mcp-Session-Id`, restarts once on a 404 with a session. Bearer token only (or none). Same host and address checks as http calls (name resolved to public addresses on every request) plus the same socket check (`PublicOnlyFactory`, made `internal`). No redirects, 10 s timeouts, 256 KB cap, no long stream.
- `widget/mcp/McpTools.kt`: `tools/list` parsing (50 tools, cleaned text, schema cut), saved tool list in `meta` (`w.mcp.<id>`, so Delete everything clears it), and `McpPolicy`: read only means `readOnlyHint` is a real true AND the name starts with get, list, read, search, find or fetch and holds no writing word. Anything else, and any unknown tool, asks each time.
- `widget/mcp/McpArgs.kt`: args are only vars, literals, now, today; typed from the tool's schema; names must be in the schema when it lists fields.
- `widget/mcp/McpRunner.kt`: runs `kind: mcp` calls. A tool that asks first runs only after the person pressed Run it for that run; scheduled and lazy refreshes never confirm. 20 calls a widget a day, shared day total and one a minute per call. Result mapped with JsonMap from `structuredContent` or a text block that is itself JSON. Tool error gives a plain line. `CallRouter` sends mcp calls here, the rest to the http runner.
- `widget/mcp/McpConfirm.kt` and `ui/McpSetup.kt`: S14 (name, server address, access token, Test lists tools), tool picker (up to 3 on, "Asks first" chip), and the confirm card ("Ask {host} to run "{tool}"?" with every argument).
- Validator: `kind: mcp` (plain tool name, args rule, no path or query), and a tool whose name does not read cannot be on a schedule. New failure lines: NEEDS_OK, TOOL_ERR, SIGN_IN.
- Part B: `connector/ConnShape.kt` and `WidgetPrompts`. The build and repair prompt may carry, after Send only, each saved connection's ref, host, tested paths and field names and types (http, kept by Test as names and types only), or ticked tool name, description, input and output schema (mcp). `WidgetSchema` now allows connectors, calls and the call step. The consent sheet shows the exact text. With no connections the prompt is unchanged.
- No schema change (connector table already had `kind`). No new permission or library.

## Tests
517 unit tests pass (448 before, 69 new): `McpWireTest`, `McpToolsTest`, `McpArgsTest`, `McpClientTest`, `McpRunnerTest` (with confirm and router), `McpSpecTest` (validator, schedule, confirm card, prompt redaction). Redaction test: a build and repair prompt holds no key, no sealed text, no connection label and no fetched value, only field names and types.

## Checked on a device
- Emulator `qa_pomo`, port 5602, real public keyless server (a documentation server, streamable HTTP, event-stream replies, no session id): Test showed "Worked. The server shows 3 tools." Save, tool picker, tick one tool, Done.
- One real cloud build with that saved connection: the consent sheet showed the connection block with the one ticked tool; Send gave a widget; placed it. Tapping Refresh showed the confirm card with the tool and `repoName: facebook/react`; Not now sent nothing; Run it showed the server's answer in the widget. A second tap within a minute gave the "too soon" strip; with wifi off it gave "No connection right now. Showing what I had, updated 2 min ago." No crash log.
- Redmi: `adb install -r` only. `usage.db` schema 8, events 11,895 before and 11,943 after, no FATAL. No screenshots from it.

## Not checked or not done
- A server that sends a session id, a 404 restart, and a write tool with a real server: covered by fake transport tests only. The public server has no read-only hints, so all its tools ask first (that is how the card was seen).
- Tool prose results: only `structuredContent` or JSON text maps. Plain prose cannot feed a widget (shortcut noted in code). No "From {host}" prefix (plan-review-6 point 22); the text is cleaned of control and direction marks and cut to 200.
- No local test server on the PC (the guard needs public https); no test-only path was added. Guard is unchanged.
- The cloud result was not validated against the offered refs (a made-up ref fails at run time with "needs a connection").
- Privacy page text and `product.md` were not changed; the consent sheet shows what is sent. Conductor may want a Privacy line.
- Field names from an answer are sent as names; an API that uses data as keys could expose them (plain-word keys only, 30 max).
- Release (R8) build not run. No OAuth, as cut.

Commit sha: 525a442
