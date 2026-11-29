# Floating Pomo opens the chat (item D)

## Built
- Tap on floating Pomo (not tucked) starts MainActivity with extra `pomo_open_chat=true` (`overlay/ChatRoute.kt`). MainActivity (`takeChatRoute`, onNewIntent and onResume) opens the chat; unknown or missing extras are ignored. The chat opens as before (thread list, or a new chat when empty). The old `pomo_ask_text` extra and its home-ask handoff are removed.
- Hold on floating Pomo (about 0.5 s) opens the one-line ask. Send runs `ChatViewModel.quickAsk` (new, public): a new thread, the same lanes as the chat (offline, on-device, cloud only with the thread toggle or Send just this question), question and answer saved in usage.db. The overlay shows Pomo's reply line with Close and Open chat. Open chat sends `pomo_open_thread=<id>`; `ChatViewModel.startThread` makes the chat show that thread.
- Changes still wait behind their Confirm card in the thread; the overlay never runs a change. A "Send just this question?" answer is shown as that line, and Open chat lets the person decide.
- `DragTouch` got an optional long press. Floating Pomo still hides while our launcher is in front. Overlay code reads no app names (chat core does the work).
- `ChatViewModel`: `sendIn` extracted from `send`, `startThread`, `quickAsk`. No other chat internals changed. No Manifest edit.
- MIUI: tapping our own overlay is user-initiated, but MIUI can still block the activity start. Needed: Settings > Apps > Manage apps > PomoDeck > Other permissions > "Display pop-up windows while running in the background". The Deck's existing steps already mention it.

## Tests
239 unit tests, 0 failures (235 before plus 4 new in `overlay/ChatRouteTest.kt`: chat extra opens chat, thread kept, bad thread ignored, missing/false extra ignored). `assembleDebug` passes.

## Verified (emulator qa_pomo on port 5580, debug build)
- Deck > Privacy > Show Pomo over other apps turned on. Over the dialer: tap on Pomo opened MainActivity (topResumedActivity) on "Chats with Pomo".
- Hold on Pomo, typed "limit Maps to 20 min", Send: the answer card read "Limit Maps to 20 min a day" with Close and Open chat. Tapping Open chat opened that thread with the question, the Confirm card (Set limit / Cancel) and the "on phone" chip.

## Not verified
- Redmi: not connected, so no install, no event-count comparison, no MIUI pop-up check.
- Settings app hides all non-system overlays (Android rule), so Pomo is not visible there; tested over the dialer instead.
- Open chat while the chat is already open (code path calls `open()` again), unit-tested only for the route parse.
- The on-device and cloud lanes from the overlay (only the offline lane was run). Did not tap Set limit.
- `quickAsk` saving to a thread is seen on the emulator, with no JVM unit test (needs Android context).
- Tucked-line pull out then tap, and quick ask while the answer is open.
