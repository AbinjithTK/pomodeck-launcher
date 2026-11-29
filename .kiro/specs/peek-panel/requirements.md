# Peek panel: requirements

## Story
As someone in the middle of another app, I want a tap on Pomo to show a small panel with what matters right now and one line to ask, so I do not have to open the full chat.

## Acceptance criteria (EARS)
1. WHEN the person taps the floating Pomo THE launcher SHALL open a translucent panel over the current app, on the side where Pomo sits, instead of the full chat.
2. WHEN the person taps Pomo on home THE launcher SHALL open the same panel as a layer on home.
3. THE panel SHALL show one warm line from Pomo, at most 3 cards, a one-line ask field and a link "Open full chat".
4. THE panel SHALL close on back, tap outside, Close, or a swipe toward its edge.
5. WHEN the person long-presses the floating Pomo THE launcher SHALL open the panel with the ask field focused.
6. THE ask field SHALL use the existing order: offline parser, on-device model, then "Send just this question?". Anything that changes something SHALL show a Confirm card first.
7. THE mic SHALL show only when Live voice is on in the Deck.
8. THE panel SHALL add no new permission and SHALL read no usage data unless a card needs it and its switch is on.
9. THE card for the app underneath SHALL exist only when the new switch "Pomo knows which app is open" is on and Usage access is granted. The package SHALL stay in memory, on the phone, and out of every prompt.
10. THE ranking SHALL be a pure function: cards sorted by urgency, no kind that got Not now today, at most 3, all-clear only when nothing else shows.
11. THE launcher SHALL push at most 3 proactive lines a day, at most 1 an hour, the same kind at most once a day.
12. WHEN animations are off THE panel SHALL appear and close with no movement.
13. Every target SHALL be at least 48dp, 8dp apart. Text SHALL be at least 12sp.
14. Copy SHALL have no em dashes, arrows or brand names, and SHALL ask, not order.
15. IF the panel cannot start THEN a tap SHALL fall back to the full chat.
16. Delete everything on this phone SHALL clear every `peek.*` setting.
