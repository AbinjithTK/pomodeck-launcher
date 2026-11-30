W2a done: quick chat inside Pomo's bubble

What it does
- Tap Ask Pomo or the face: the bubble opens with an ask field. Ask, see the reply, ask a follow up (last 3 turns shown). Replies use the existing chat lanes: local parser, then on-device model, then the "Send just this question?" card. Cloud only after Send or the per-chat switch. The chip shows the real source.
- A2UI cards and the consent/confirm card render inside the bubble (existing CardView). Quick chats go to the day's quick thread.
- "Open full chat" opens that thread. Only that button opens the full chat; the bubble never does it by itself.
- Widget asks ("make me a calorie tracker") are read by rules. A matching template gives "I can start that as a Tracker" with Draw it (starts the W1c draw flow) and Not now. No match: plain line that building from words comes later (W2b), with Pick a template. No fake builds.
- Failures: a send that gets no answer in 60 s, or a failed lane, gives the friendly line and frees the bubble. Back, tap outside and swipe close it (state is dropped, thread is kept).

Files
- domain/QuickChat.kt (pure state), domain/QuickChatTest.kt (tests)
- HomeViewModel.kt, ui/HomeScreen.kt, ui/PomoBubble.kt, MainActivity.kt (wiring), ui/WidgetsViewModel.kt (startAddWith).
- HybridAi.kt and Schema.kt not touched.

Tests: full unit suite 347 tests, 0 failures (run before the last one-line UI fix; build after it passed).

Emulator (qa_pomo, debug APK, no crash seen on screen):
- Bubble opens from Ask Pomo with the ask field: ok.
- Widget ask: template line with Draw it / Not now: ok.
- Follow up: ok. Emulator has no on-device model, so the Send/Keep it here card appeared inside the bubble; Keep it here gave "That question stayed on your phone": ok.
- Found and fixed: old turn's Draw it buttons stayed visible after a newer turn. Now only the newest answer has buttons. Rechecked: ok.
- Open full chat opened the chat with the thread: ok.
- Back closed the bubble, and a tap outside closed it: ok (end state checked by screenshot).

Not checked
- Draw it button into the draw flow (not tapped), swipe close, a real Confirm card (limit/timer) in the bubble, a real cloud answer after Send, a real model reply, offline line on a failed lane (only the keep-local line), the 60 s give-up timer, typing pulse. Redmi not connected.
