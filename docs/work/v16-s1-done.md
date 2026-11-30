# v1.6 S1 done: Settings in six plain sections

Branch `feat/v16-settings` (local worktree `F:\Abin\bh-wt-settings`), pushed to origin only on that branch. Item it_f0fb7393.

## Commits
- 45f3246 v1.6 S1: Settings shell, SettingsMap and test, More rows, privacy lines, pomo. and voice. in DeleteAll.
- fae7987 Merge origin/submission (6513eff, v1.7) into feat/v16-settings. Conflicts resolved in MainActivity.kt, domain/Deck.kt, DeleteAllTest.kt, keeping both sides.
- This note commit is on top of fae7987.

## What changed
- New `domain/SettingsMap.kt`: a pure list of every Settings row (id, section, plain name, one line of help, parent, more). New `ui/settings/SettingsScreen.kt`, `SettingsPages.kt`, `SettingsParts.kt`.
- First screen: six large rows only (glyph, title, one short line, chevron). No switches.
- Each section page shows at most 5 rows, rarer ones under one More row. One setting per row, 72dp rows, 24dp side margins, chips sit under the text.
  - Home: Use as my home screen, Home layout (Sections or Grid, with Apps on page one under it), Icons, Apps per row, Hidden apps. More: Show clock, Show date, Save or restore your home.
  - Pomo: Pomo's name, Where Pomo sits (page: side and Pomo on top of other apps), Read answers aloud, Gentle check-ins. More: Daily nudges, What Pomo remembers (Let Pomo learn is its first row).
  - Focus and limits: Goals Pomo is helping with, App time limits, Your screen time, Summarise notifications, Apps that run away (page: Stop all running away, Apps you stopped using, Spooky look).
  - Widgets and connections: Connections, What widgets send. More: Tools a connection can use.
  - Privacy and data: Stays on this phone, Can use the internet, Screen time access, Share a short summary. More: Read what is sent, What is saved now. Delete everything sits below the card with its warning dialog.
  - About and help: Show the intro again (Replay intro), Version and licences.
- `ui/Deck.kt` is gone (C1a had deleted it on main; submission had restored it with v1.7 rows, which now live in Settings). The v1.7 notification settings were moved into `NotifPage` unchanged in behaviour.
- `MainActivity.kt`: route opens `SettingsScreen` (with the digest view model). APPLICATION_PREFERENCES still opens it. Each open starts at the six-section list.
- `domain/Deck.kt` PrivacyCopy: the 110-word cloud paragraph is now 3 short `cloudLines` plus `CLOUD_NEVER`; onPhone gained tidy history and plain names; the v1.7 notification line kept, reworded to "They never leave this phone". Count names: Things Pomo remembers, App opens saved, Notes about your week, Suggestions you skipped, Apps that run away, Daily nudges.
- `domain/Voice.kt`: "Needs Usage Access" became "Needs screen time access".
- `domain/NotifDigest.kt`: two hints said "in Deck"; they now name Settings, Focus and limits. One-line copy change in a file outside S1's list.

## Applied review points (plan-review-8)
- P1: SectionGlyph already existed. Checked: 44dp tile, the title text is always beside it, so the glyph is never the only label.
- P2: lines cited by symbol in this note.
- P3 and section 6 point 1: `live` entry and its OLD_IDS name removed (comment "moved to chat"); the Talk to Pomo row is gone from Settings. Live voice is not reachable from Settings until the chat slice adds the mic.
- Section 6 point 2: `helpers` is `more = true`; Pomo page is four rows plus More (Daily nudges, What Pomo remembers). `SettingsMapTest.pomoPageIsFourRowsPlusMore` checks it.
- Section 6 point 3: finding holds (`voice.speak` and `pomo.quiet_until` were not wiped). `META_PREFIXES` now ends `"haunt.", "notif.", "pomo.", "voice."`. New `DeleteAllTest` case wipes pomo.quiet_until, pomo.voice_seen, pomo.menu_tip and voice.speak.

## The settings map check
`SettingsMapTest` (6 tests): every id in `SettingsMap.OLD_IDS` (35: the 27 rows of the spec table split into their single controls, minus live voice, plus the v1.7 layout, page-one count, clock, date and notification rows) appears exactly once, the only new id is Version; six sections, each with 1 to 5 rows before More; parents exist and share the section; More rows are top-level and Delete everything, Hidden apps and Replay intro are never under More; help lines are 90 characters or fewer with no em dash, en dash, arrow, or the words Deck, haunt, dodge, cloud.

## Tests and build
- Targeted on the branch: SettingsMapTest 6, DeleteAllTest 4, CloudSummaryTest 13, V14S1aTest 6, TypeScaleTest 3, Notif* 25: all pass.
- Full `testDebugUnitTest` and `assembleDebug` on fae7987: 783 tests, 0 failures, 0 errors (98 result files). APK built 23:50.

## Seen
- Before the merge (build of 22:18, Medium_Phone emulator, font scale 1.0): top list, Home, Pomo, Widgets and connections, Privacy and data rendered as above, no clipping (`docs/work/v16-s1/*.png`, 675x1500). These shots predate the merge and the P3 change, so Pomo still shows Daily nudges on the page and Home has no layout row.
- After the merge: the top list only (`top-1x.png`, 23:53), APPLICATION_PREFERENCES opened it.

## Not seen
- No section page was captured after the merge: another chat reinstalled over the emulator mid-walk at 00:02, then the conductor gave the emulators to other chats and told this chat to stop using them. Font scale 1.3 was not checked at all. The release chat checks Settings on screen when it merges this branch.
- Delete everything was not run. The notification page, connections dialog and backup buttons were not tapped.
- Not run on the Redmi.

## Note for the integrator
- `F:\Abin\Buildhybridai` (main) still holds the S1 files as uncommitted changes. Main's HEAD has `ui/Deck.kt` deleted while its committed MainActivity imports DeckScreen, so main only compiles with those changes present. Merging this branch makes them redundant.
- Skipped: no new test for NotifPage UI (it reuses the v1.7 view model). Risk: the Pomo page and post-merge sections were not seen on screen.
