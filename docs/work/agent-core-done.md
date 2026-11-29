# Agent core done (v1.3 base + chat agent)

Commit: 927edb3 on main (not pushed). Item it_74603c47.

## Built
- Step 0: versionName 1.3, versionCode 14. usage.db v6 in one upgrade step (`Schema.kt`): threads, messages, limits, haunt_spot, create-only, all events kept. "Delete everything" (`wipe()`) also clears the four new tables (`Schema.AGENT_TABLES`).
- `chat/` package: `ChatStore.kt` (thread, message and limit interfaces), `Tools.kt` (registry of 13 tools, `ToolJson` parser, `ChatCore`), `Cards.kt` (A2UI-format flat JSON, org.json parser and Kotlin card builders), `ChatPrompts.kt`, `ChatViewModel.kt`, `ChatScreen.kt` (thread list, thread, card renderer).
- Tools: open_app, move_app, set_limit, usage_summary, start_task, search, remember, forget, plus note, set_goal, alarm, timer, call (so everything the offline parser already understood still works). Every tool that changes something shows a Confirm card first and runs only on the button; the button re-validates. move_app uses the existing LayoutStore and Undo (Undo button on the result card). open_app, usage_summary, search are read-only or just open something.
- Lanes: (1) offline: new phrases (`limit X to N min`, screen time) then LocalParser; (2) on-device ONLY_ON_DEVICE, one JSON {"tool","args"}, validated, unknown rejected, bad JSON gives a hint line, prompt under 2,500 tokens (tested); (3) cloud ONLY_IN_CLOUD with FunctionDeclarations, one request, only the FunctionCallPart is read and run locally, no FunctionResponsePart, no startChat, no AutoFunctionDeclaration, app is a free string. Lane 3 runs only if the thread's "Use cloud for this chat" toggle is on (default off) or after the person taps Send on "Send just this question?". Each model call = new message + at most 2 earlier lines the person typed + goal text. Pomo's own replies are never put in a prompt.
- Cards: Text, Button, Row, Column, List, Card, AppChip, Toggle, Confirm. Unknown component or bad props renders nothing. Stored as card_json (with the chip) so history shows them.
- HomeViewModel: only `onOpenChat` (tapping Pomo or Ask Pomo opens the chat), `reloadGoal()` and `launch()` going through the `LimitGate.check(pkg)` stub (always allows). MainActivity shows the chat and refreshes home on close.
- Dependencies: test-only org.json 20180813 (JVM tests), kotlinx-serialization-json 1.8.1 (needed to compile FunctionCallPart.args), both already in the Gradle cache.

## Tests
212 unit tests, 0 failures (181 before, 31 new in `chat/ChatTest.kt`): tool JSON parser and validator, card parser, confirm-before-change for each of the 10 mutating tools, cloud prompt privacy (no package, label or minute count in the prompt or declarations), on-device prompt budget, v5 to v6 statements. One existing test line changed (SchemaTest now expects version 6).

## Verified
- Redmi (debug build, was v1.2 / usage.db v5): real v5 file pulled before (10,953 events), `adb install -r`, launched, pulled after: user_version 6, 10,953 events, the four new tables present and empty, no FATAL in logcat.
- Emulator qa_pomo (-gpu host, no Nano): tapped Ask Pomo on home, chat opened. "limit Maps to 30 min" showed the Confirm card ("Limit Maps to 30 min a day", Set limit / Cancel); tapping Set limit gave the limit card with the Limit on toggle. "screen time" (Usage access granted with appops) showed a usage card with app chips and minutes; with access off it shows a note card. "why is the sky blue" with cloud off showed "Send just this question?" with Send and Keep it here. "open Contacts" opened Contacts (topResumedActivity), no crash. Chips showed "on phone" and "cloud" from the real source. Screenshots in `docs/work/agent-core/`.

## Not verified
- Lane 2 (on-device JSON) on a real Nano: unit-tested for prompt and parse only. No Nano on the Redmi or emulator.
- Lane 3 tool call on real cloud: a plain cloud text reply was seen on the emulator ("cloud" chip), but I did not see a FunctionCallPart come back. That cloud exchange came from a stray tap that turned the thread's toggle on; I turned it off again.
- Not tapped: Keep it here (tapped by coordinates, result not seen), Send just this question, Undo on a move card, move_app, start_task, remember/forget, the thread list buttons (delete, delete all), the Redmi chat UI.
- "page N" for move_app uses an estimated page size (3 and 5 rows of the column count), the home screen knows the real one.
- The chat Pomo bubble no longer opens the old inline ask field when tapped; the floating Pomo quick ask still uses it.
- Delete all in the Deck clearing the new tables: code-only (`wipe()`), not run.
