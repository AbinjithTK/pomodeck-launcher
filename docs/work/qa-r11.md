# QA r11: PomoDeck v1.5 (independent test)

Tester: worker for item it_1b839f1e. Code under test: local main `b47c8d5` (debug build, versionName 1.5, versionCode 16). No app code changed. Screenshots (540 px wide) are in `docs/work/qa-r11/`.

Setup: emulator `qa_pomo` (own instance, port 5606, `-gpu host`, 1080x2400), every adb call run as a child process with a hard timeout, one wait and one capture per screenshot. The emulator image has no on-device Gemini model, so the on-device lanes fall to cloud or to the "no model" paths. Cloud works from the emulator (Firebase config present).

## Result in one line

No blocker. 2 major, 6 minor bugs. Upgrade from v1.4 to v1.5 kept data and reached schema v8. 537 unit tests pass, 0 fail.

## Checks

| # | Check | Result | Notes |
|---|---|---|---|
| U1 | Upgrade v1.4 -> v1.5 keeps data, schema v8 | PASS | v1.4 debug build from `c2e7406` (versionCode 15, built in a separate worktree, same debug key) installed on a clean AVD, then seeded (haunted app, YouTube limit 30 min, a memory), then `adb install -r` of v1.5. `usage.db` user_version 6 -> 8; haunted, limits, memories rows kept; new tables `connector`, `widget`, `widget_row`, `widget_var`, `widget_run`, `widget_old` present. No FATAL in the crash buffer. A v1.4 release APK could not be used: release and debug are signed with different keys, so `-r` over it is refused. |
| U2 | Unit tests | PASS | `testDebugUnitTest`: 537 tests, 0 failures, 0 errors, 0 skipped (summed from the result XMLs). |
| H1 | Haunt: insert between apps, others shift | PASS | Ludeck (haunted) tapped once: it left cell 14 and was inserted at cell 2; Calendar..Google each moved one cell and wrapped. Same on later taps. See `haunt1.png`. |
| H2 | Ghost travel | NOT TESTED by eye | Only start and end states were captured. The motion itself, the peek pauses and smoothness are not judged. |
| H3 | Three quick taps open the app, animations on | PASS | Three taps 0.3 s apart on the ghost opened the app. |
| H3b | Three quick taps, animations off | FAIL | Bug M-1 below. |
| H4 | Stop haunting restores exact order | PASS | Haunt it on Ludeck (cell 8), one flee, Stop haunting: grid identical to before (`h7.png`). One earlier Stop haunting after I had also hidden another app put Ludeck where my edit had left it, as the design says (user edit wins). |
| H5 | Undo after haunt | NOT TESTED | Not reached. |
| H6 | Roam on home show | PASS (indirect) | After the upgrade and first launch the haunted app was already in a different cell than the saved order (roam fired on show, `haunt.roams` set). |
| H7 | Reduced motion fade for haunt | NOT TESTED | Only the instant-reflow path was seen (see M-1). |
| W1 | Draw a frame, size chips | PASS | Draw mode, 4x1 and 2x3 boxes drawn. |
| W2 | Template place (Counter) | PASS | Preview sheet, frame picker, Place it. Counter works (+ twice shows 2). `w_preview.png`. |
| W3 | Template too big for box | PASS with minor | Notice "Counter needs at least 2 x 2. Draw a bigger box." shows, but at the top of the screen, far above the sheet and keyboard, and for a few seconds only. My first three taps on Counter / Use it looked dead because I missed it. Bug m-1. |
| W4 | Move | PASS | Long-press and drag moved the widget (`draganddrop` with hold). A plain `swipe` does not move it, as expected. |
| W5 | Resize | PASS | Corner drag changed 2x3 to 2x4. |
| W6 | Frame change and rename | PASS | Renamed to "Water", frame Green edge, both kept on reopen. |
| W7 | Delete with Undo | PASS | Remove, then "Undo remove Water" brought it back at the same place. (This was a "not checked" item of W1.) |
| W8 | Overlap refusal while drawing | NOT TESTED clearly | A draw over an existing widget stayed in draw mode with no message I could see. Not confirmed as refusal or as a bug. |
| W9 | Bubble quick chat: ask, Draw it | PASS | "make a book reading widget" in the bubble gave the no-template line plus Draw it / Not now. Draw it opened the draw mode on the widget page. |
| W10 | Bubble swipe close | PASS | Swipe right on the bubble closed it. |
| W11 | Bubble real confirm card | PASS with minor | "limit YouTube to 20 minutes" showed a Set limit / Cancel card in the bubble. Set limit worked ("Limit on" in the thread). With the keyboard up the card title is clipped at the bubble top ("Limit YouTube to 20 min a day" cut, `confirm.png`). Bug m-2. |
| W12 | Cloud build with consent | PASS | The consent sheet shows the exact text that is sent and says entries and keys stay on the phone. Send built "Read Today" in about 20 s, preview marked "cloud", Place it, entries work (20 pages). |
| W13 | Keep it here | NOT TESTED | Not tapped. |
| W14 | Cancel a running build | NOT TESTED | The cloud answered within seconds, so the Cancel button was never reachable. |
| W15 | Retry after failure | PASS (partial) | One ask (MCP question widget) failed after 3 tries with "I could not finish that one" and Edit the idea / Templates / Remove it. There is no Try again on this failure. Logcat shows the model wrote call args in the wrong form (`E_CONN calls[0].args`). See limits section. |
| W16 | Offline | PASS | Wifi and data off, build sent: "Waiting for a connection" with Cancel. After wifi on it finished by itself ("Ready. Tap to see it"). |
| W17 | Not now keeps the ready frame | PASS | The ready draft stays in its frame. |
| C1 | HTTP connection, keyless public API | PASS with minor | `https://api.github.com`, path `/repos/...`, Test said "Worked", Save listed it with "no key". The key placement chips default to "As a header" and "No key" is the fourth chip, off screen to the right, so a keyless connection first shows "Use a plain name for the header..." on Save. Bug m-3. |
| C2 | HTTP connection with a fake key | PASS | Header + key `fakekey123`, Test: "That service did not accept your key. It may have changed." Save kept it ("key saved"). |
| C3 | API card (connection picker) | PASS (partial) | Opened, connections listed. Not run to a number on a widget. |
| C4 | MCP connection to a public server | PASS | `https://mcp.deepwiki.com/mcp`: Test "Worked. The server shows 3 tools." Save opens the tool picker with "Asks first" per tool and a line "A tool that might change things always asks you first". Turned one tool on. |
| C5 | MCP confirm card for a write tool, on a widget | NOT TESTED | The cloud build for a widget that calls the tool failed (W15), so no widget could run the call. The confirm text itself was not seen. |
| D1 | Delete everything clears widgets, connections, launch counts | PASS | Before: widget 5, widget_row 1, widget_var 2, widget_run 3, connector 3, limits 1, memories 3, meta keys `launch.counts`, `w.mcp.*`, `w.shape.*`, `w.builds.*`. After: all tables 0 and those meta keys gone. user_version still 8. |
| D2 | Delete everything clears keys | NOT TESTED | The connector rows (with the encrypted key) are gone; the Android Keystore entries were not inspected. |
| D3 | Delete everything clears hidden set | PASS (with note) | Deck, Look says "Nothing is hidden" after. The previously hidden app returned to home after a refresh; another hidden app (TMoble) stayed off home but is found in search with "Add TMoble to home", which fits the favourites-only home. |
| D4 | Delete everything leaves layout arrangement | Info | `layout` rows kept (3). Not a data-leak, noted. |
| P1 | Pomo idle stillness | FAIL | Bug M-2. |
| P2 | Animations off | FAIL | Bug M-2. |
| P3 | Press, drag lean, typing look, speaking sway | NOT TESTED | Visual only; stills cannot judge them and no model reply is available on the emulator. |
| L1 | No PomoDeck tile | PASS | Not in home, All apps (search sheet) or search. |
| L2 | Settings gear opens Deck | PASS | `APPLICATION_PREFERENCES` opens the Deck. |
| L3 | Long-press menu: Haunt, Remove from home, Edit home, More | PASS | `more.png`. |
| L4 | More: App info, Uninstall, Hide | PASS | On pluuto (an app already on the AVD, not one I installed). Uninstall opened the system dialog "Do you want to uninstall this app?", cancelled with Back (app kept). Hide: "X is off home. It is still in search." with Undo; Deck, Look lists hidden apps with Unhide. |
| L5 | More: Shortcuts, "Unhide from Deck" | PARTIAL | pluuto has no shortcuts so none were listed. Unhide button seen in Deck, not pressed. A user app's shortcuts were not tested (my installed test app does not exist; I used apps already on the AVD). |
| L6 | Default-home prompt, Not now | PASS | With Nexus as home, launching PomoDeck twice showed the prompt with Make it home / Not now. Not now dismissed it and it did not come back. |
| L7 | Swipe up opens search and all apps | PASS | A fast 1200 px swipe from the lower part of home opened it; a slow or short swipe (about 1000 px, 250 ms) did not (minor feel, bug m-4). Swipe down not separately checked. |
| L8 | Search ranking by launch counts | PASS | After Delete everything counts were empty; opened Clock from search; "c" then listed Clock first, then Calendar, Camera, Chrome, then non-prefix matches (`rank2.png`). Accent matching not tested. |
| L9 | Backup save | PASS | "Save to a file" wrote `pomodeck-layout (1).json` (1964 bytes) through the system picker. No on-screen confirmation seen. |
| L10 | Backup restore | PARTIAL | Restoring a good file and a deliberately bad file (`bad.json`, 45 bytes) produced no visible message either way, so I could not tell success from refusal. The app did not crash. Bug m-5. Restore of widgets and of a file from another phone not tested. |
| X1 | Copy scan, source | PASS with note | No em dash, en dash or arrow character in any `main` `.kt` or `.xml` file, and no `->` or `--` inside a UI string literal. Brand names in UI strings: "Android needs you to allow this once..." (`OverlayMath.kt:96`) and the Deck line "...change it back in its settings" are plain; the only platform name in visible copy is "Android". Placeholders use no brand (Temperature, Weather). Runtime text from the cloud, connections and tool servers is not scanned. |
| X2 | Copy scan, screens seen | PASS (partial) | Every screen I dumped (Deck all four tabs partly, widget sheets, connection sheets, bubble) had no em dash or arrow. Privacy tab text is covered by bug m-6. |
| A1 | TalkBack on one screen | PARTIAL | TalkBack is installed on the image. I enabled it, which opened its own permission screen, so spoken output and swipe focus order were not checked. The accessibility tree on home shows readable names for every tile, "Ludeck, haunted. Long-press for Stop haunting or Open now.", and widget controls "Remove Water", "Resize Water, drag" and "Water, tap to rename or change its frame, hold and drag to move". Clickable wrapper nodes carry no own label (their children do). Turned TalkBack off afterwards. |

## Bugs

### Major

**M-1. With animations off, the second and third tap on a haunted app open a different app.**
Steps: set `animator_duration_scale` to 0 (or Remove animations), restart the launcher, haunt an app, tap it three times quickly at its cell.
Seen: the first tap moves the app to a new cell at once (no travel, so no 1.7 s delay), so the 2nd and 3rd taps land on whatever app now sits in the old cell. In my run they opened Clock and the Safety hub, not the haunted app. With animations on the same three taps opened the haunted app.
Cause: the "three quick taps" rule relies on the reflow waiting for the last leg of the animation (`ui/Haunted.kt:54` comment, `HomeViewModel.tapHaunted` at `HomeViewModel.kt:869`). The reduced-motion path changes the order immediately.
Suggested fix: keep the old order for about 1.5 s after a flee (or count taps against the app, not the cell) when animations are off.

**M-2. Pomo keeps animating when idle and when animations are off.**
Steps: stay on home for over a minute (more than the 30 s after which the frame clock should stop), then `dumpsys gfxinfo` reset and read 8 s later; also diff two screenshots 1 s apart.
Seen: 444 frames in the first 8 s, 343 in 8 s after more than a minute (about 43 fps), janky 12 to 41 percent. With `animator_duration_scale` 0 and a restart: 335 frames in 8 s. The only pixels that change between two screenshots are inside Pomo's bubble box (about x 910 to 1080, y 1080 to 1310). So the face keeps playing (the original Rive clip still loops, which `motion-m1-done.md` lists as an open risk), and it ignores the animations-off setting.
Impact: battery and the "idle stillness" goal of M1. Not measured on a phone (battery check not done).
Where: Pomo face and bubble, `ui/PomoBubble.kt` (the 30 s rule is described at line 157) and the Rive clip.

### Minor

**m-1. Template-too-big notice is easy to miss.** "Counter needs at least 2 x 2. Draw a bigger box." appears at the top of the screen (about y 354) while the sheet and keyboard are at the bottom, and goes away within seconds. Chips and Use it seem dead. See `WidgetsViewModel.kt:368-369`. Suggest showing it in the sheet, or greying the chips that do not fit.

**m-2. Confirm card title clipped in the bubble with the keyboard open.** `confirm.png`: "Limit YouTube to 20 min a day" is cut at the top. Buttons stay usable.

**m-3. "No key" is hidden in the connection sheet.** `ui/ConnectionsScreen.kt:74` lists four key places, the sheet shows three and scrolls sideways; the default is "As a header", so a keyless service gets the message at line 220 ("Use a plain name for the header...") on Test or Save. Suggest defaulting to No key or showing all four.

**m-4. Swipe up is picky.** A 250 ms swipe of about 1000 px from y 1500 did not open search; a 200 ms swipe of 1150 px from y 1750 did. Not tested by hand on a phone.

**m-5. Backup Save and Restore give no visible result.** After Save, after Restore of a good file and after Restore of a bad file the Deck showed no message that I could catch within 1 to 3 s. A person cannot tell what happened. (If it is a short toast, it is too short.)

**m-6. Privacy text does not mention widgets and connections.** The Privacy tab lists what stays and what may go to the cloud, but nothing about widget ideas sent for a build, connections, saved keys, or tool servers. `widgets-w4-done.md` already flags this. The consent sheet before a build is accurate, so the in-flow wording is fine.

### Other notes (not bugs)

- Widget page: the draw hint "Drag to draw a box..." overlaps the top widget's heading when a widget sits at the top.
- Cloud build quality: a widget that needs a server tool call failed 3 times with a wrong args shape (logcat tag `WidgetBuild`, `E_CONN calls[0].args`). A build for a simple tracker succeeded first time. The prompt for connections may need examples of the args form.
- The Undo label "Undo move Counter" kept the old name after I renamed the widget; harmless.
- On the AVD the Pomo bubble sits half off the right edge on home when closed.

## Not tested, and why

- Haunt: ghost travel look, peek pauses, Undo after haunt, two haunted apps, page 2, dock, All apps, reduced-motion fade (only the instant path), Redmi.
- Widgets: overlap refusal messages, two widgets at once, a second widget page, 12 widgets, Cancel on a running build (cloud answered too fast), Keep it here, an HTTP connection feeding a number on a widget (API card not run to the end), MCP confirm card on a widget (see W15), notification tap, Doze, real Keystore failure, release (R8) build.
- Pomo motion: press, drag lean, typing look, speaking sway, mood dip, 5 minute battery check, overlay pull-out (no model reply and stills only).
- Launcher: shortcuts of a user app, work profile, MIUI behaviour, backup of widgets or from another phone, accent search, a very large app list.
- Whole round: no physical phone (Redmi not connected), no Android 12 or lower, no 360 dp width, no release APK run.
- TalkBack spoken output and focus order.

Testing note: some of my taps early on landed on the wrong item (a long-press menu moved under my finger and once hid an app by mistake); I undid or noted each. The AVD data is test data only.

Skipped or not checked: everything under "Not tested" above. Main risk: M-1 (wrong app opens) and M-2 (idle animation cost) are only checked on the emulator.
