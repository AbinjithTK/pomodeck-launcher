# Launcher L1 done: launcher basics

Commit: see `git log -1` on main (message "launcher L1: ..."). Not pushed.

## Built
1. Own icon. `MainActivity` keeps MAIN+LAUNCHER, so another home app can still reopen PomoDeck. Our own package is filtered out of our app list, search and Pomo's open-app tool through `AppMenu.withoutOwn` (used by `Apps.load`, which feeds all three). New `APPLICATION_PREFERENCES` filter on `MainActivity`: Android Settings gear opens the Deck. No activity-alias toggle.
2. Long-press "More" (basics item 3). The long-press bubble has a new More button. It shows the app's own shortcuts (up to 3, via `LauncherApps.getShortcuts`), App info (system details page) and Uninstall (only for apps the person installed, Android's own confirm screen). Plain buttons, nothing happens on its own. Shortcuts need PomoDeck to be the home app; otherwise Android refuses, we catch it and show App info and Uninstall only.
3. Search ignores accents both ways ("cafe" finds "Cafe with accent"), ranked basics item 6, first part.

## Left out, with reasons
- Default-home prompt, work profile, faster icons, launch counts for search, swipe up, layout backup, widgets from other apps: not reached in this round, kept for a next item. Notification dots, icon packs, double-tap lock, contacts search: deferred as the research doc says.
- No GPL code used. No new dependency, no NOTICE change needed.

## Tests
- 388 unit tests pass, 0 fail (new: `AppMenuTest` x4, accent test in `FinderTest`).

## Checked where
- Emulator Medium_Phone (own instance, port 5570, -gpu host), PomoDeck set as home: no PomoDeck tile in the app grid; `am start -a APPLICATION_PREFERENCES` opened the Deck (first build, app already running); long-press Maps, More showed Work, Home, App info, Back (no Uninstall, system app); App info opened Android Settings (topResumedActivity com.android.settings). Screenshots from the emulator only, deleted afterwards except `docs/work/l1-*.png`.
- After the first emulator test I added the same Deck route in `onNewIntent`; that final build was installed on the emulator but I did not confirm the Deck on screen again.
- Redmi 79orjjxczl79lj75: `adb install -r` only, no uninstall or clear. versionName 1.5. usage.db after launch: user_version 7, 11,822 events (last earlier note: 11,749, v7, so nothing lost). My own "before" read failed (wrong copy method) so there is no same-session before count. Launcher was the resumed activity, crash buffer empty. No Redmi screenshots, no taps.
- Not checked: Uninstall on a user app, a user app's shortcuts (only Maps tried), TalkBack, MIUI behaviour of shortcuts.