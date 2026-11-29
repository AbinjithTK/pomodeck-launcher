# Chat agent: design

- `chat/Tools.kt`: 13 tools, a JSON parser and validator, `ChatCore`.
- `chat/Cards.kt`: flat card JSON, parser, builders. Stored with each message so history shows the card.
- `chat/ChatPrompts.kt`: the on-device prompt (under 2,500 tokens) and the cloud function declarations.
- `chat/ChatViewModel.kt`, `chat/ChatScreen.kt`: threads, lanes, cards.
- `chat/ChatStore.kt`: thread and message storage in usage.db version 6. `dropEmptyThreads` removes empty "New chat" threads.
- Floating Pomo: a tap opens the chat, a hold gives a one-line quick ask whose answer can open its thread.

Status of the lanes: offline and cloud were run on an emulator. The on-device lane is unit-tested only because no phone I have has Gemini Nano.