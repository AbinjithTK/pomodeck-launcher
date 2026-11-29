# Ghost apps: requirements

## Story
As someone whose phone is full of apps I never open, I want those apps to fade into ghosts in place,
so I notice them without being nagged, and can bring them back or remove them in one step.

## Acceptance criteria (EARS)
1. WHEN Usage access is not granted THE launcher SHALL show no ghosts and SHALL offer once, in Pomo's card, to turn them on, with "Turn on" and "Not now".
2. WHEN the user taps "Not now" THE launcher SHALL never show the offer again.
3. WHEN Usage access is granted THE launcher SHALL mark as a ghost every grid app whose last use is older than 21 days.
4. IF an app was installed fewer than 21 days ago THEN THE launcher SHALL NOT mark it as a ghost.
5. THE launcher SHALL NOT mark dock apps (Phone, Messages, Camera, Browser) as ghosts.
6. A ghost SHALL stay in the same grid position, at 38% opacity, with an outlined tile, drifting 2 dp up and down over 2.6 s; with animations turned off it SHALL stay still.
7. WHEN the user taps a ghost THE launcher SHALL open the app normally, with no delay.
8. WHEN the user long-presses a ghost THE launcher SHALL show one line ("X hasn't been opened since <month>, N days ago.") and three choices: Bring back, Lay to rest, Leave it.
9. WHEN the user picks "Bring back" THE launcher SHALL show the app solid and SHALL never ghost it again.
10. WHEN the user picks "Lay to rest" THE launcher SHALL open Android's own uninstall screen and SHALL NOT remove anything itself.
11. Usage data SHALL stay on the phone and SHALL NOT be sent to any model or server.
