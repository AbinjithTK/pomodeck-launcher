# Release v1.7: done (2026-12-01 00:57 IST)

## Shipped
- Pushed sha on origin submission: 30a7307d2480f73b142206c72e8475ce2eeffc00. This was a fast-forward from 6513eff with `git push origin 30a7307:refs/heads/submission`, no force.
- Tag and release: v1.7, marked Latest, https://github.com/AbinjithTK/pomodeck-launcher/releases/tag/v1.7
- v1.0 to v1.4 and the v1.5 pre-release are still listed.
- origin has no main branch, so there was nothing to update there.
- Worktree: F:\Abin\bh-wt-v17. The main tree's uncommitted files were not touched.

## What is in it (on top of origin/submission 6513eff)
- b3ad1cb: versionName 1.7, versionCode 18.
- Merge of origin/feat/v16-settings a8ec405 (Settings in six sections).
- Merge of origin/feat/v16-quickmenu 36597db (hold Pomo for the quick menu, Quiet, Focus round).
  - One conflict, in the DeleteAll meta prefixes (Deck.kt and DeleteAllTest.kt). I kept the superset, which includes "voice.".
- 30a7307: README version 1.7 download line and what is new.
- The ed47cdb submission text audit was already in 6513eff.

## APK
- Path: F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.7.apk (same bytes as PomoDeckLauncher-1.7-final.apk)
- Size: 36,224,277 bytes
- SHA-256: 542F9980026E450140CDACD4FD74E3F16295D8964B1D26C2DF18163E99327D61
- Signer certificate SHA-256: 18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476 (same as v1.0 to v1.5)
- Built from 9fa7b3d. 30a7307 only adds the README change, so the code matches.

## Tests
- Unit tests after both merges: 821 pass, 0 fail.
- Before the merges, the step A build at 6513eff plus the version bump had 776 pass.

## Emulator smoke (emulator-5670, release APK)
- Step A build:
  - Upgrade over v1.5: data kept.
  - Fresh install: all 9 onboarding steps, a cloud answer with the cloud chip, haunt demo tap ("Told you.").
  - Sections home (DAILY, WORK, All apps).
  - Deck notification digest switch.
  - A drawn Counter widget placed on the widget page, and its + works.
  - Delete everything.
- Final build:
  - Upgrade over the step A build and again over v1.5: data kept (firstInstallTime held, no onboarding).
  - Settings top list of six sections. The Home section page, Widgets and connections, and More, at font scale 1.0 and 1.3.
  - Connections, then the Store of ready-made connections (Weather, Air quality, Exchange rates, Public holidays).
  - Quick menu opens on a long press of Pomo with Chat, Talk, Focus 25 min, Quiet, On top and Settings.
  - Delete everything: process alive.
- No FATAL in the crash buffer on any run.
- The Redmi was not connected (adb devices shows only the two emulators), so it was not installed there.

## Not checked, and minors seen
- Not checked:
  - The For now and Your patterns sections (they need Usage access and usage data).
  - Hiding the clock on screen.
  - The chat widget card Put on home (I used the Draw it path).
  - The digest with real notifications.
  - Quick menu item actions.
  - Settings sections other than Home, Widgets and connections, and Privacy and data.
- Minors:
  - Quick menu items show letters (C, T, F, Q, O, S) where icons should be, and the "Chat" label overlaps its circle.
  - A long press on Pomo while it peeks at the screen edge does nothing; it works once Pomo is out.
  - The Counter widget's Reset button is clipped at the widget's bottom edge.
  - At font scale 1.0 the Usage access bubble line is cut after "It".
  - Onboarding says "6 on home" with 9 apps ticked.
- Emulator taps were unreliable before 00:00 because another chat was also driving emulator-5670. Those earlier v1.6 results are not counted here.

## v1.6
- I built v1.6 in F:\Abin\bh-wt-v16 (fc67c9d plus a Deck.kt restore, 714 tests pass, release\PomoDeckLauncher-1.6.apk, SHA-256 9F992389CBCD27FC0DDB9535847183730D7AA6C3EDCB8C223B5A727151465427).
- It was not published, per the change of plan. Its push to branch v1.6 hung and was stopped, and ls-remote shows no v1.6 branch.


## Quick menu checks and Redmi (01:08 IST)
- Merged: origin/feat/v16-quickmenu 36597db, after feat/v16-settings, no force and no rebase. It is in 30a7307 on origin submission and in the v1.7 APK. 821 unit tests pass with it.
- Seen on screen (emulator-5670, final APK, 00:45):
  - Holding Pomo while Pomo is out opens the six buttons: Chat, Talk, Focus 25 min, Quiet, On top, Settings.
- Not verified on screen:
  - Releasing over a button.
  - Tapping a button.
  - Focus starting the 25 min task.
  - The list form at font scale 1.3.
  - Why: at 01:05 to 01:07 Pomo kept sliding back to the edge peek, and a hold while peeked opens home edit mode instead of the menu. I stopped at the 00:30 finish line plus the 15 minute allowance.
  - The peek-hold case is a real minor: holding Pomo at the edge does nothing for the menu.
- At 01:01 emulator-5670 dropped off adb with the emulator still running. I reconnected through 127.0.0.1:5671.
- Redmi: connected at 01:02 with versionName 1.6, a debug-signed build installed 2026-11-30 21:42.
  - `adb install -r` of the release APK failed with INSTALL_FAILED_UPDATE_INCOMPATIBLE (signatures do not match).
  - Putting the release build on needs an uninstall, which deletes the phone's usage data, so I did not do it. The Redmi still has its 1.6 debug build and its data.
- The conductor's earlier v1.6 branch plan was superseded by the later decision. There is no v1.6 branch or release. v1.7 is Latest (gh release list read at 01:08).
