# v1.5 research: launcher basics, the second icon, and open-source launchers

Date: 2026-11-30. Read-only research. No app code was changed, built or run. Another worker is editing `android/`; every file below was only read.

Owner question: "why is there an app of pomodeck as control panel and customisations? find the best open source to get the basic needs that also align and enhance the user experience of our launcher concept; research and implement in a robust way."

## 1. Why a "PomoDeck" icon shows up

Short answer: there is no second app and no separate Deck activity. The icon is the launcher's own `MainActivity` being listed as a normal app.

Evidence, all in `F:\Abin\Buildhybridai\android\app\src\main\AndroidManifest.xml`:

- Line 53 to 70: `MainActivity` is the only activity with MAIN. It carries two intent filters.
  - Lines 60 to 64: `MAIN` + `LAUNCHER`. This makes Android list "PomoDeck Launcher" (label at line 47, icon `@mipmap/ic_launcher` at line 48) in every app drawer and in system search.
  - Lines 66 to 70: `MAIN` + `HOME` + `DEFAULT`. This makes it selectable as the home app.
- `PeekActivity` (line 75 onward) and `PomoOverlayService` are `exported="false"` and have no LAUNCHER filter. They never show as icons.
- The Deck is not an activity. It is a Compose overlay inside `MainActivity`: `MainActivity.kt:53` (`deckOpen`), `MainActivity.kt:88` (`onOpenDeck`) and `MainActivity.kt:102` (`DeckScreen`). It opens from the Deck button in the essentials bar (`HomeScreen.kt:285`), from long-pressing Pomo's face (`HomeScreen.kt:307`) and from a "Deck" row at the top of our own search (`AllApps.kt:146` to `147`).

So what the owner sees depends on where they look:

- Inside our launcher: no PomoDeck app tile. `Apps.load` removes our own package (`data/Apps.kt:27`).
- Inside any other launcher, or the stock one while ours is not the home app: a "PomoDeck Launcher" icon. Tapping it starts `MainActivity`, which draws the home screen with the Deck button. That reads as "an app of PomoDeck as control panel".
- While ours is the home app, Android Settings, Recents, and the system app list still show it as an app (normal for every launcher).

### Recommendation

Match common launchers (Lawnchair, Olauncher, KISS, Fossify all do this): keep one entry point, drop the drawer icon from other launchers' drawers, and reach settings from inside.

1. Remove the `LAUNCHER` category from the `MainActivity` filter (manifest lines 60 to 64). Keep `HOME` + `DEFAULT`.
2. Add a small `SettingsActivity` or route inside `MainActivity` that is exported only for `android.intent.action.APPLICATION_PREFERENCES`. Android then shows a gear next to the app in Settings > Apps, and some launchers use it for the app's long-press "Settings". This is the supported way to say "this is the settings screen for this app" without a drawer icon. The activity can simply start `MainActivity` with an extra that opens the Deck. Keep it `exported="true"` (needed for the system to call it) and guard against missing extras.
3. Keep in-launcher entry points as they are: Deck button, Pomo face long-press, search row "Deck". Add a long-press on empty home space menu with "Deck", "Edit home", "Widgets" (today a long-press on empty space goes straight to edit mode, `HomeScreen.kt:206`).
4. Keep a way back in for people who switch home app. After removing the LAUNCHER category the app has no drawer icon, so:
   - Settings > Apps > PomoDeck Launcher > the `APPLICATION_PREFERENCES` gear opens the Deck (step 2).
   - Settings > Apps > Default apps > Home app lets the user pick PomoDeck again.
   - The floating Pomo (opt-in, `overlay/PomoOverlayService.kt`) opens `PeekActivity` and the chat from any app, already working without the icon.
   - Pomo can post one quiet notification on first run: "Find PomoDeck settings in Settings, Apps". Optional.
5. Alternative that is safer for first release: keep the `LAUNCHER` filter but add `android:enabled="false"` activity-alias `LauncherEntry`, and let the user toggle it from the Deck ("Show PomoDeck in the app list"). Default off once the user has set PomoDeck as home. This gives common-launcher behaviour with a visible way back. `PackageManager.setComponentEnabledSetting` with `DONT_KILL_APP` toggles it. Cost: one alias, one switch, one test.

Risks:

- A fresh install with no LAUNCHER icon cannot be opened from the drawer. The Play Store / installer "Open" button also relies on the LAUNCHER filter. On first install nothing visible happens until the user picks a home app. Mitigation: keep the alias enabled until PomoDeck has been the home app once (`RoleManager.isRoleHeld(ROLE_HOME)` on API 29+, or a resumed `MainActivity` launched by a HOME intent), then disable it. Fossify and Lawnchair keep the icon for this reason, so the alias approach (step 5) is the lower-risk path. Recommended: step 5, with step 2 added.
- A user who sets another home app can no longer reopen PomoDeck from a drawer. Covered by the APPLICATION_PREFERENCES gear, the Settings home-app list, the floating Pomo and the toggle in the Deck, which is why the toggle must default to showing the icon until PomoDeck is home.
- `stateNotNeeded`, `clearTaskOnLaunch`, `excludeFromRecents` on `MainActivity` (manifest lines 55 to 58) behave the same when started by the alias. Check `takeChatRoute` still receives extras through `onNewIntent` (`MainActivity.kt:124`).
- Product rule "never hide without a visible way back" applies: the toggle must say plainly how to get back in.

## 2. Open-source launcher survey

Licence column was read from the GitHub API (SPDX) on 2026-11-30; Lawnchair reports NOASSERTION because it mixes licences. Activity is the last push date.

| Launcher | Repo | Licence | Activity | Basics it does well |
|---|---|---|---|---|
| Lawnchair | https://github.com/LawnchairLauncher/lawnchair | GPL-3.0 for its own code on top of AOSP Launcher3 (Apache-2.0). GitHub shows NOASSERTION. Treat as GPL. | pushed 2026-11-29, 14k stars | Pixel-like home, icon packs and adaptive icons, app long-press shortcuts, notification dots, work profile, folders, widgets, backup and restore, gestures, themed icons |
| Kvaesitso | https://github.com/MM2-0/Kvaesitso | GPL-3.0 | pushed 2026-11-28, 5.4k stars, Kotlin and Compose | Search-first design: fuzzy search across apps, contacts, files, calendar, unit conversion; widgets; icon packs; work profile; backup |
| Neo Launcher | https://github.com/NeoApplications/Neo-Launcher | GPL-3.0 | pushed 2026-11-09, 2.2k stars | Lawnchair fork: icon packs, gestures, backup, Google Feed alternative |
| Olauncher | https://github.com/tanujnotes/Olauncher | GPL-3.0 | pushed 2026-11-26, 4k stars | Minimal text home with a few apps, swipe gestures, hide apps, daily wallpaper, double-tap to lock, quick set-as-default prompt |
| KISS | https://github.com/Neamar/KISS | GPL-3.0 | pushed 2026-11-29, 3.5k stars | Fast search with history and favourites, tags, shortcuts, small and quick cold start |
| Fossify Launcher (successor to Simple Launcher) | https://github.com/FossifyOrg/Launcher | GPL-3.0 | pushed 2026-11-24, 741 stars | Simple grid, hide apps, widgets, app shortcuts, clean settings, standard gestures |
| Simple Launcher (old) | https://github.com/SimpleMobileTools/Simple-Launcher | GPL-3.0 | last push 2024-06 | Same as Fossify, older |
| Minute Launcher | https://github.com/simonalveteg/Minute-Launcher | MIT | pushed 2026-11-16, 22 stars, Compose | Digital wellbeing: app open timers, friction before open, small codebase. Closest in spirit to our concept |
| ARK Launcher | https://github.com/jrs8205/ARK-launcher | Apache-2.0 | pushed 2026-11-28, 59 stars, Compose | Compose home, ten languages, F-Droid. Young, daily-driven by one author |
| CCLauncher | https://github.com/mlm-games/CCLauncher | GPL-3.0 | pushed 2026-11-23, 101 stars, Compose | Hides apps by default to cut screen time, privacy focus |
| Minimal_os | https://github.com/zaryif/Minimal_os | MIT | pushed 2026-11-10, 1 star, Compose | Command-style launcher, notification hub. Tiny and unproven |

Not usable as sources: abhishek-krishna-a-m/minimal-launcher, Aryasah/minimalist-launcher and muthopay/yasan-launcher show no licence in the GitHub API. Without a licence the default is all rights reserved, so do not copy from them. Niagara Launcher is closed source, so only the idea (alphabet strip, notification-first) is available and nothing can be read.

### Licence rule for this repo

PomoDeck Launcher is Apache-2.0 (`F:\Abin\Buildhybridai\LICENSE`, `NOTICE`).

- GPL-3.0 code (Lawnchair, Kvaesitso, Neo Launcher, Olauncher, KISS, Fossify, CCLauncher) cannot be copied or adapted into this repo. Doing so would force the combined work under GPL-3.0 and conflict with Apache-2.0 for the release. Ideas, behaviour and UX patterns are not copyrightable and can be reimplemented from our own understanding and the Android docs. Do not paste, translate line by line or "port" their code.
- MIT and Apache-2.0 code (Minute Launcher, ARK Launcher, AOSP Launcher3 parts) may be reused with the copyright notice kept. Add each reused file's origin, licence and copyright to `NOTICE` and keep headers. Both are small projects with few stars, so read before trusting: treat as examples, write our own tests.
- Prefer platform APIs and AndroidX over copying any launcher. Everything in section 4 is built on `LauncherApps`, `ShortcutManager`, `AppWidgetHost`, `RoleManager` and `DevicePolicyManager`, all Android platform APIs that need no licence handling.
- This is a licensing summary for engineering, not legal advice.

## 3. Basics gap list

Status: Have, Partial, Missing. "Fit" is against the product rules: familiar first, never block, never move apps on its own, opt-in for Usage Access or slowing apps.

| Basic | Status | Evidence in our code | User value | Effort | Fit |
|---|---|---|---|---|---|
| Second drawer icon behaviour | Partial | Section 1. LAUNCHER filter on `MainActivity` | High (owner asked) | S | Yes, with way back |
| Search: fuzzy ranking | Have | `domain/Finder.kt:15` to `Finder.kt:31` ranks prefix, word prefix, contains, in-order letters | Good already | none | Yes |
| Search: accents, recents, frequent | Partial | No `Normalizer`. "Pomo picks for now" exists only with Usage Access (`AllApps.kt:101`, `Finder.kt:39`). No on-launcher launch counts | Medium | S | Yes. Count launches inside the launcher so it works without Usage Access |
| Search: contacts, web, calc | Missing | Search is apps and Pomo actions only (`AllApps.kt:93`) | Low to medium | M | Contacts needs a permission. Skip in v1.5 |
| App long-press shortcuts | Missing | `HomeViewModel.kt:517` long press opens Pomo's bubble, no `LauncherApps.getShortcuts` or `ShortcutQuery` anywhere | High (WhatsApp chats, Camera modes) | M | Yes. Only works when we are the default home app, say so |
| App info, hide, uninstall | Partial | Uninstall exists only as "Lay to rest" for ghosts (`data/Ghosts.kt:60`, `HomeViewModel.kt:239`). No App info intent. "Hide" does not exist; favourites mode moves apps off home but not out of the list (`AllApps.kt:98`) | High | S | Yes. Hide must show a way back (Hidden apps row in Deck), never silent |
| Notification dots | Missing | No `NotificationListenerService`, no dot UI | Medium to high | L | Opt-in only. Needs notification access, a heavy permission. Do last, behind a switch |
| Work profile | Missing | `Apps.load` only reads `Process.myUserHandle()` (`data/Apps.kt:26`). `Apps.launch` uses `startActivity` with a component (`Apps.kt:79` to `84`) which fails for the work profile | Medium (managed phones) | M | Yes. Use `LauncherApps.getProfiles()` and `startMainActivity(component, user, ...)` |
| Icon packs | Missing, partial by design | One-colour glyphs by default, original icons optional (`Apps.kt:34`, `look.icons`, `IconStyler.kt`) | Low. Our grayscale glyph is a product choice | L | Skip. Do not add third-party icon packs, it breaks the one-colour concept |
| Themed or adaptive icons | Partial | `info.getIcon(0)` drawn into a bitmap (`Apps.kt:40` to `45`) | Low | S | Fine as is |
| Gestures: swipe down for search | Have | `HomeScreen.kt:210` to `212` | Good | none | Yes |
| Gestures: swipe up for all apps, double tap lock | Missing | Only swipe down and long-press exist | Medium | S for swipe up. Lock is M | Swipe up: yes. Double-tap lock: device admin `lockNow` only, never AccessibilityService, opt-in, and the admin prompt is scary, so ship late or skip |
| Widgets from other apps | Missing | `widget/*` and `ui/Widgets*.kt` are our own Widget Studio. No `AppWidgetHost`, `AppWidgetManager` in the tree | High (clock, weather, calendar are the most asked for basics) | L | Yes. Fits next to Widget Studio, user adds on purpose, never auto |
| Wallpaper | Missing | Background is the app's dark grain (`HomeScreen.kt:148`, `grainBackground`) | Medium | S to M | Optional switch "Show my wallpaper" with a dark scrim. Default stays true dark per palette |
| Backup and restore of layout | Missing | `android:allowBackup="false"` (manifest line 46 area). Layout kept in `LayoutStore` (`data/LayoutStore.kt`) and SQLite. No export | High for phone changes | M | Yes. Export to a file the user picks (system file picker, no storage permission). Never include usage data or chat text unless the user ticks it |
| Default-launcher prompt | Missing | No `RoleManager` or `ACTION_HOME_SETTINGS` anywhere | High for first run | S | Yes, once, asked never forced, with "Not now" |
| Rotation and tablet | Unknown | No `screenOrientation` in manifest, grid uses `look.columns` | Low to medium | S to check | Check only |
| Accessibility: TalkBack labels | Partial | Tiles and bubble have `contentDescription` (`HomeScreen.kt:426`, `PomoBubble.kt:260`), icon images use `null` (fine, label on parent) | Required | S | Yes, audit long-press (no custom action, TalkBack users cannot reach the bubble) |
| Accessibility: font scale | Unknown | `sp` in AllApps, some fixed `dp` heights | Medium | S to check | Check at 1.3 and 2.0 |
| Performance: icon loading | Partial | Icons load per tile (`Apps.kt:14` comment, `Apps.icon`), LruCache 200. QA saw icons arrive after Pomo's greeting | High (first impression) | S to M | Yes, see item 5 below |

## 4. Ranked v1.5 build list

1. **Fix the second icon with a toggleable alias and an APPLICATION_PREFERENCES entry.** Fixes the owner's direct complaint.
   - API: `<activity-alias>` with `enabled`, `PackageManager.setComponentEnabledSetting`, `Intent.ACTION_APPLICATION_PREFERENCES`. Platform, no licence.
   - Owners: `AndroidManifest.xml`, `MainActivity.kt` (route extra), `ui/Deck.kt` (switch and "how to get back" line), a tiny `data/LauncherEntry.kt`.
   - Tests: unit test for the decision function (shows icon until PomoDeck has been home once, honours user choice). Emulator check: alias off, app absent from drawer, still opens from Settings gear.
   - Fallback: if the alias misbehaves on MIUI, keep the icon and rename the label to "PomoDeck Home".

2. **Default-home prompt (first run and Deck).** Ask once with Not now, then show a quiet row in the Deck.
   - API: `RoleManager.createRequestRoleIntent(ROLE_HOME)` on API 29+; `Settings.ACTION_HOME_SETTINGS` below that (minSdk 26). Platform.
   - Owners: `MainActivity.kt` (result launcher), `HomeViewModel.kt`, `ui/Deck.kt`, copy in `domain/Warm.kt`.
   - Tests: pure function for "should ask" (not asked, not home, not dismissed twice). Emulator tap test.
   - Fallback: open the system home settings page.

3. **App long-press menu: shortcuts, App info, Hide, Uninstall.** Keep Pomo's bubble, add a normal menu above it.
   - API: `LauncherApps.getShortcuts(ShortcutQuery)`, `startShortcut`, `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`, existing `Ghosts.uninstallIntent`. Platform. Hidden set stored in `LayoutStore`.
   - Owners: `HomeViewModel.kt:517`, `ui/HomeScreen.kt`, `ui/AllApps.kt`, `data/LayoutStore.kt`, new `data/AppShortcuts.kt`.
   - Tests: hidden-set store with a map-backed `LayoutStorage`; "hidden apps always listed in Deck" test.
   - Fallback: shortcuts need default-home status; when not home, `getShortcuts` throws `SecurityException`, catch and show the menu without the shortcuts section.

4. **Work profile apps.** Safe, invisible for most people.
   - API: `LauncherApps.getProfiles()`, `getActivityList(null, user)`, `startMainActivity`. Platform.
   - Owners: `data/Apps.kt` (add `user` to `AppEntry`), `HomeViewModel.kt`, `LayoutStore` key (component plus user id).
   - Tests: `AppEntry` key round trip; old saved layouts still resolve (user defaults to current).
   - Fallback: if the user list has one profile, behaviour is unchanged.

5. **Faster icons and cold start.** Load the dock and page 1 icons first on `Dispatchers.IO`, show a plain tile shape until ready, then fill the rest; save a small label and component list so the grid appears before `getActivityList` returns.
   - API: coroutines, existing `LruCache`. Optionally `androidx.compose.ui` `produceState`. No new library.
   - Owners: `data/Apps.kt`, `ui/HomeScreen.kt` tile, `HomeViewModel.kt:refreshApps`.
   - Tests: preload-order function unit test; emulator timing note (time from first frame to dock icons).
   - Fallback: keep the current per-tile load.

6. **Launch counts for search ranking, accent-insensitive search, swipe up for all apps.** Local counts only; no Usage Access needed.
   - API: `java.text.Normalizer`, a small table in the existing store. Platform.
   - Owners: `domain/Finder.kt` (pure, already tested), `data/SqliteUsageStore.kt` or `LayoutStore`, `ui/HomeScreen.kt` gesture.
   - Tests: extend the existing Finder tests for accents and recent boost.
   - Fallback: current ranking.

7. **Layout backup and restore to a file.** Export favourites, order, hidden set, look and widgets as JSON through the system file picker.
   - API: `ActivityResultContracts.CreateDocument` and `OpenDocument`, `kotlinx-serialization-json` (already a dependency, Apache-2.0). No storage permission.
   - Owners: `ui/Deck.kt` (privacy section), new `data/LayoutBackup.kt`, `data/LayoutStore.kt`.
   - Tests: round trip and version tolerance (unknown keys ignored, missing apps skipped, no usage or chat rows exported).
   - Fallback: if import fails, nothing is changed and Undo (existing 24-hour layout undo) remains.

8. **Widgets from other apps beside Widget Studio.** Largest item, so last.
   - API: `AppWidgetHost`, `AppWidgetManager.ACTION_APPWIDGET_BIND`, `AppWidgetHostView`. Platform; no library.
   - Owners: new `widget/HostedWidgets.kt`, `ui/WidgetsPage.kt`, `ui/WidgetsViewModel.kt`, manifest (none needed beyond bind via user consent).
   - Tests: id allocation and cleanup (`deleteAppWidgetId` when removed), pure grid-fit function reuse from `widget/WidgetGrid.kt`.
   - Fallback: if host fails, show an inline "This widget could not load" tile and offer Remove.

Deferred: notification dots (needs notification access, a heavy opt-in; revisit after v1.5), double-tap to lock (device admin prompt is alarming, never AccessibilityService), contacts search (needs a permission), icon packs (conflicts with one-colour glyphs), wallpaper (optional later, default stays true dark).

Accessibility and rotation checks are not features: run TalkBack and font scale 1.3 and 2.0 once on the emulator during items 1 and 3.

## What was not checked

- Nothing was run, built or installed. The "Lawnchair is GPL" reading comes from Lawnchair's mixed licence note and GitHub NOASSERTION; I could not fetch its LICENSE file, so confirm before any reuse.
- Kvaesitso, Neo Launcher, Olauncher, KISS, Fossify licences are from the GitHub API only. Basic-feature columns for them come from general knowledge of the projects and their READMEs, not from reading their source.
- Behaviour on MIUI of an activity-alias toggle and of `getShortcuts` as non-default home is untested.
- Rotation, tablet and font scale behaviour is marked unknown, not tested.
