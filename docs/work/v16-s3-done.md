# v1.6 S3 done: bubble, chat, side panel on the type scale

Item it_8cdc9282. Commit: see `git log` ("v1.6 S3") on local main, not pushed.

## Changed
- `ui/PomoBubble.kt`: no `.sp` literals left. Source chip is Small regular (was 10.5 mono bold). Pomo's line is Body, SemiBold only when it asks something (prompt or has buttons). Input, hint and follow-up hint are Body. Question echo is Small SemiBold, "Thinking..." is Body. Buttons are Body SemiBold. New `MAX_CHIPS = 3`: the ask view builds its suggestion chips from a list capped at 3 (What's next, 5 min break, Quick note). Close stays as the way out.
- `chat/ChatScreen.kt`: Body and Small come from `PomoText`. Title is `PomoText.Title` (was 20). Chip under an answer is Small (was 11). Card chip label is Body (was 14).
- `ui/PeekPanel.kt`: styles come from `PomoText` (title and labels Body SemiBold, body Body, chip Small). The panel shows at most one card (`PanelCards = 1`, was up to 3), then the ask field and Open full chat.
- `chat/Cards.kt`: no change needed (no size literals; CardView lives in ChatScreen.kt).
- `TypeScaleTest`: ChatScreen, PeekPanel and PomoBubble removed from the allow-list.

Behaviour untouched: Confirm cards, cloud consent card, Open full chat, opt-in switch, 25 s timeout code. `ui/HomeScreen.kt` not touched or staged.

## Tests and build
- `testDebugUnitTest` and `assembleDebug`: 673 tests, 0 failures, 0 errors. Build successful.

## Seen on emulator-5554 (1080x2400, installed with `adb install -r` over the existing app, version 1.6; Redmi not touched)
Screenshots in `docs/work/v16-s3/`, 675x1500: bubble-ask-1x, bubble-answer-1x (answer turn with the "Send just this question?" card and follow-up field), bubble-ask-fs13 (font scale 1.3), chat-thread-1x (thread with the same consent card, cloud switch), chat-list-1x.
- Bubble 1x and 1.3: heading, field, chips and Close read cleanly, chips wrap at 1.3, nothing clipped.
- Chat thread: card text, Send and Keep it here buttons look right.
- Font scale reset to 1.0 afterwards.

## Not checked
- Side panel was not seen. The floating face only shows over the launcher on this emulator (not over another app), and tapping it opened the bubble, not the panel. The panel code change (styles and one card) is compiled and tested only.
- Chat screens at font scale 1.3 (changing scale recreated the activity back to home).
- A real answer with a card other than the consent card; Lane 2 and cloud not exercised.
- Not done from the spec: Delete moved behind a long press, and the cloud switch help line made tap-only. Both change behaviour, so left as they are.
- The bubble's quick-chat view has only two chips already, so the cap does not change it.
- appops SYSTEM_ALERT_WINDOW was set to allow once for the test and reset to default.
