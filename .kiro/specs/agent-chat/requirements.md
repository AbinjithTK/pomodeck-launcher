# Chat agent: requirements

## Story
As someone who wants Pomo to do small things for me, I want to type or say what I want and get an answer or a card, and I want every change to ask me first.

## Acceptance criteria (EARS)
1. WHEN the user taps Pomo or Ask Pomo THE launcher SHALL open a chat with a thread list.
2. WHEN a tool would change something THE chat SHALL show a Confirm card and SHALL run it only on the button, after checking the call again.
3. THE chat SHALL try the offline phrases and `LocalParser` first, then the on-device model, then the cloud.
4. THE cloud lane SHALL be off in each chat until the user switches it on for that chat, or taps Send on one question.
5. A cloud request SHALL carry only the new message, at most two earlier typed lines and goal text. It SHALL NOT carry usage, the app list, limits or Pomo's replies.
6. Only the function call that comes back from the cloud SHALL be read and run on the phone. Tool results SHALL NOT be sent back.
7. Cards SHALL use a small subset of the A2UI card format. An unknown part SHALL draw nothing.
8. A new chat left empty SHALL be removed when the user leaves it.
9. THE Privacy page and the Delete everything dialog SHALL say that chats and limits are on the phone and are deleted too, and SHALL name the per-chat cloud switch.
10. Copy SHALL name no brand and use no em dash or arrow.