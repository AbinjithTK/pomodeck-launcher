# Haunted apps: requirements

## Story
As someone who opens some apps without thinking, I want to pick an app and have its icon slip away from my finger a couple of times, so I get a moment to change my mind. I can always open it.

## Acceptance criteria (EARS)
1. WHEN the user long-presses an app tile THE launcher SHALL offer "Haunt it" for that app, and the user SHALL confirm with a tap.
2. WHEN a haunted app is tapped THE first two taps within 8 seconds SHALL make the real icon run past 2 to 3 neighbours, turn into a ghost and settle in a neighbour cell, and SHALL NOT open the app. (v1.3: the ghost stays; the old run back is gone.)
3. WHEN a haunted app is tapped a third time within 8 seconds THE launcher SHALL open it.
4. IF the user stops tapping for 8 seconds THEN THE launcher SHALL count that as the user changing their mind.
5. WHEN a haunted app has just been opened THE launcher SHALL let it rest for 20 minutes, and taps in that time SHALL show a short line from Pomo with "Open anyway" instead of a dodge.
6. A long-press or "Open anyway" SHALL always open the app.
7. THE launcher SHALL NOT block an app, hide it, or move it. A haunted app stays in its place with a shimmer so it reads as different at a glance.
8. WHEN the user un-haunts an app THE rest period SHALL end at once, and ONLY that app's haunt and ghost spot SHALL be cleared. (v1.3, tested in `ReleaseV13FixesTest`.)
9. Haunted lines from Pomo SHALL be short and plain, and SHALL ask, not order.
10. THE Deck Look page SHALL have "Turn off all haunting", which stops dodges for every app and keeps icons, columns and side as they are.
11. Dodges and haunted apps SHALL stay on the phone.
