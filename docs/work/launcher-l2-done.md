# Launcher L2 done: remaining launcher basics

Commit: 5746b50 on local main (one commit for all six items, they share files). Not pushed.

## Built
1. Default-home prompt. Pure `HomePrompt.shouldAsk` (not home, never asked, second visit or later). One line with "Make it home" and "Not now", asked once (flag `home.asked`, set when shown, and skipped while the "All apps are one swipe down" line is up so it is never hidden by it). `RoleManager` ROLE_HOME on API 29+, home settings page below that or if the request fails. Deck, Look tab: a quiet "Home app" row until PomoDeck is home.
2. Hide. Long-press, More, Hide. Hidden set lives in `LayoutStore` (key `hidden`), outside Undo. Hidden apps leave home and search, and are always listed in Deck, Look, "Hidden apps" with Unhide. The line after hiding has Undo.
3. Work profile apps. `Apps.load` reads `LauncherApps.profiles`; work apps carry `AppEntry.work` (profile serial) and a saved name `component@serial`. Own-profile apps keep the old plain name, so old layouts resolve. Launch and icons use the right profile. Label uses the system badged label.
4. Faster start. Saved label and name list (`apps.cache`) draws the grid from the saved layout before `getActivityList` returns (only when a saved dock exists). Icons warm in order dock, page one, rest. A tile is already a plain plate until its icon is ready. Launching an app that was just removed no longer throws.
5. Launch counts and swipe up. Local counts (`launch.counts`, max 300 apps, no Usage Access) rank search inside each match level. Swipe up or down opens the same search and all apps sheet.
6. Layout backup. Deck, Look, "Save to a file" and "Restore from a file" (system file picker, no permission). JSON holds favourites, order, dock, buttons, hidden set, look, and placed widgets that use no connection or call. No usage, chat, memory, connection or key fields exist in the format. Restore reads and checks the whole file first (strict types, size caps, ids checked, widget specs validated); any failure changes nothing. A good restore goes through the same commit as edit home, so Undo takes the arrangement back (hidden set and look are not part of Undo; Unhide and the look chips cover them).

"Delete everything" now also clears launch counts and the hidden set (test) and the warning copy names them.

## Tests
537 unit tests pass, 0 fail (517 before, 20 new in `LauncherL2Test`: home prompt, hidden set, delete everything, app key round trip and old layout, start order and saved list, launch counts and ranking, backup round trip, bad files, widget safety).

## Checked where
Emulator qa_pomo (own instance port 5604, -gpu host), on screen: swipe up opens search and all apps; long-press, More, Hide removes the app from home, Deck Look lists it with Unhide, Save to a file wrote the JSON (read back, only layout fields), Restore from a file brought back the hidden set and dock; "Make it home" opened Android's own role dialog; the Deck "Home app" row shows when not home; Deck Look at font scale 1.3 reads fine (reset to 1.0).
Cold start, emulator, 16 apps, ms after process start (noisy, 3 runs before, 4 after): grid shown before 1861, 2782, 2324; after 1674, 3157, 1746, 1450. Fourth icon ready before 2422, 3294, 2941; after 1886, 3373, 2015, 1725. Gap between grid and fourth icon: about 0.55 s before, about 0.1 to 0.3 s after. One slow run each side, so treat it as small.
Redmi 79orjjxczl79lj75: `adb install -r` only. usage.db user_version 8, 11,945 events before and after, crash buffer empty, no FATAL. No screenshots, no taps. Did not confirm the launcher was the resumed activity.

## Found and fixed on the way
Android's `org.json` turns a number into text, so a file with `"grid":[1]` passed the first check on the phone though the desktop test said no. Types are now checked strictly, and `grid` and `dock` must be present. Re-test of that exact file on the phone was not read on screen (the confirm line had gone); covered by the unit tests only.

## Not checked
- Work profile on a device (no work profile on either phone; only the key logic is tested).
- TalkBack (no TalkBack on the emulator image). Buttons are plain text buttons with labels.
- Backup restore of widgets, and import of a file made on another phone.
- Hidden app still opens through Pomo's open-app tool and commands (search and home only are hidden).
- Cold start with a very large app list; MIUI behaviour of the role dialog.

## Left out
AppWidgetHost, notification dots, icon packs, double-tap lock, contacts search. Haunt, ghosts and limits still go by package, so a work copy of an app shares them with the main copy (comment `shortcut:` in `Apps.load`). Hiding then editing home drops that app's old place in the saved order.
