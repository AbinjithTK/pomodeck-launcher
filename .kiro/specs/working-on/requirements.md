# Working on: requirements

## Story
As a user with a bigger goal like "prepare for Friday's exam", I want Pomo to plan it and check in over the days, asking before it does anything in another app.

## Acceptance criteria (EARS)
1. A task SHALL be a goal plus ordered steps. Step kinds: app action, small think (on the phone), big think (cloud only), wait.
2. THE engine SHALL look at the first pending step only. A big think MAY run any time. A small think SHALL run only while home is shown. An app step SHALL always ask the user. A wait SHALL start, wait and then complete.
3. Paused, stopped and done tasks SHALL do nothing.
4. Waits SHALL be "in N minutes" or "at HH:MM" and SHALL be safe across daylight saving.
5. Prompts SHALL be built from the goal text and the step wording only, capped at 6,000 characters, and results SHALL be cut to 700 characters.
6. Starting a task, results, and each ask SHALL appear as a Pomo bubble with Do it, Skip and Later. Nothing SHALL be saved or sent without a tap.
7. The only app steps SHALL be clock timers and alarms, opened after the user agrees.
8. Notifications SHALL be opt-in. THE launcher SHALL ask once, from a bubble, only for a task with a wait, and never again after "Not now". On Android 13 and later the system permission SHALL also be needed.
9. THE Deck Helpers page SHALL show a "Working on" card with the goal, a plain status line, the plan, and Do it, Skip, Pause, Resume and Stop.
10. WHEN the user types "prepare for Friday's exam" THE local parser SHALL offer the plan without sending the text to a model.
11. Database upgrades SHALL only create tables.
