# App limits: requirements

## Story
As someone who wants to use an app less, I want a limit I set myself that gives me a calm pause, and I want to be able to open the app anyway.

## Acceptance criteria (EARS)
1. THE launcher SHALL have no limits until the user sets one, in chat or in the Deck.
2. WHEN a limited app is opened from home and today's time is over the limit THE launcher SHALL show a pause screen with one line that asks, the minutes today, a large Open anyway and a smaller Not now.
3. Open anyway SHALL always open the app. THE pause SHALL NOT lock, count down or block.
4. IF Usage Access is off or anything fails THEN THE launcher SHALL open the app.
5. A reminder SHALL be at most one notification per app per day, only if notifications were already allowed, with the public text "Pomo check-in".
6. THE Deck limits list SHALL have on/off, minus, plus and Remove with touch targets of at least 48dp, a clear gap between plus and Remove, and Remove SHALL ask "Remove this limit?" once with Cancel.
7. THE usage text SHALL never print a raw package name or name a home launcher. With no label it SHALL say "an app".
8. Limits SHALL stay on the phone and SHALL be deleted by Delete everything.