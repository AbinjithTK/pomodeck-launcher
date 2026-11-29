# Polish round (QA recheck findings)

## Changes
1. Finding 1 (Working on sends goal text to the cloud, decided as intended). The search row that starts a task now reads "Pomo plans this with its cloud helper. Only the goal is sent." (Actions.kt). Starting is still an explicit tap on Start.
2. Finding 2 (greeting in the plan bubble). Task prompts now say "No greeting". Replies are stripped of opening greetings ("Hi! I'm Pomo.", "Ready to ...?") before they are stored and shown (TaskPrompts.stripGreeting, used by clean). The plan bubble is now "Your 5-day plan is ready. It's on your Deck." Check-in bubbles are cut to at most two short sentences (TaskPrompts.bubble). The full plan stays on the Deck card.
3. Finding 3 (Step 2 of 21). The Deck line is now "Day 1 of 5, next at 09:00", "Making the plan, cloud plan, goal text only.", "Day 2 of 5, waiting for you: start a 25 minute study timer." A day is one check-in in the task. Waits show the real end time. Tasks with no check-ins keep "Step N of M".
4. Finding 5 (usage offer over the grid on first launch). The offer now waits for the second time home is shown in a session (homeVisits >= 2 in HomeViewModel). Still opt-in, and "Not now" still means never asked again. Shortcut: the visit count is in memory, so a fresh process counts from one again.
5. Tests: new tests for greeting strip, bubble length, planReady, and progress label (TasksTest.kt), plus updated expectations in FixRoundTest.kt and TasksTest.kt.

## Build and tests
- Unit tests: 112 run, 0 failures (testDebugUnitTest).
- Commit a8437be on branch submission. Remote read back with git ls-remote: a8437be792d2fd0d99008ac26506cb8e68ca888f refs/heads/submission. Author ABINJITH TK. Only android/ paths staged. (The push command hit the tool's 120 s limit but the remote has the commit.)
- Release APK: `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.0.apk`, 35,530,689 bytes, SHA-256 `B6FFD3807942B7FEF48749B993056B043A5DCA1FC56D7AF7C471499CD202C500`. apksigner verifies, signer SHA-256 18f427ee...5476, same key as before. The earlier hash 32E831BB... is superseded.

## GitHub release v1.0 (AbinjithTK/pomodeck-launcher)
- gh release upload v1.0 --clobber done. gh release view reads back asset PomoDeckLauncher-1.0.apk, size 35530689, digest sha256:b6ffd380...c500, updated 2026-11-29T10:48:40Z.
- Release notes edited: the SHA-256 line is B6FFD380...C500. Read back with gh release view.

## Verified on the Redmi
- Debug build installed with adb install -r (Success). usage.db is still in the app's databases folder, so data was kept.

## Not verified
- No screenshots and no taps. I could not confirm the launcher was the resumed activity, so I took none (privacy rule). The new bubble text, the Deck progress line, the search subtitle and the delayed usage offer are checked by unit tests and compile only, not on screen.
- The release-key APK was not installed on the phone.
- The cloud plan and its real reply text were not run, so the greeting strip is tested on sample strings only.
