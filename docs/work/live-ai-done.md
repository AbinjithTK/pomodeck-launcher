# Live AI lines and usage pages: done note

Item it_11b13036. Spec: docs/design/v15-live-ai.md. Built on local main. Nothing pushed; the submission branch and releases were not touched.

Commits on local main:

- 0261257 Live AI Pomo lines from real usage, usage pages (Today, 7 days, App, Patterns)
- 14a562d Live AI: escape brace for Android regex, never crash on a line, count only launchable apps, check-ins copy

Owner decisions applied: options (a) and (b) only. Usage lines are written by the on-phone model from the digest, or shown as a plain fact line from the real numbers (chip `facts`). The cloud writes only lines that carry no usage data. Option (c) was not built. The haunt cloud lane sits behind the Remote Config flag `live_haunt_cloud`, which defaults to false (spec decision 2 is still open), so on phones with no model the haunt lines are silent.

## What changed (file:line, paths under android/app/src/main/java/com/ajstudio/pomodecklauncher)

Pure parts (no Android types):

- domain/UsagePages.kt: `UsagePages.build` builds one `PagesData` from sessions: hours today, 7 days, the week before, top apps, nights 23:00 to 05:00, bursts (4 opens in 10 min), long sessions, pickups (estimated from 2 minute gaps, shown as "about"), and `app(pkg)` for the app page. `AppName.clean` turns package-like labels into "an app".
- domain/UsageDigest.kt: the digest built from `PagesData` (so a reading and a chart cannot disagree), with key=value text capped at 700 characters, `since_last` from the `live.snap` meta key, and `labels()` for the made-up-app check.
- domain/LiveLines.kt:10 `LineKind` (every class A moment, its lane rule and output size). :40 `DevicePromptBuilder`. :68 `CloudPromptBuilder`, which takes only `CloudContext` (part of day, day type, goal, kind, tap word) and has no field for a number, an app or a note. :86 `LineChecks` (length, sentence count, numbers must be in the facts, app names must be in the facts, placeholders only `{app}` and `{min}`, no emoji, dashes, arrows, brand names or human or doctor claims). :141 `FactLines` (option a).
- domain/LiveEngine.kt:84 `LiveEngine`: the lane order (device, then facts for usage kinds or the cloud for greeting and haunt kinds, else silence), one call at a time, a newer request of the same kind cancels the older one, a dismissed line is dropped, daily caps, the 20 minute cache, power-save skip, 8 s timeouts, and the last 10 lines in `live.recent` (sent only to the on-phone prompt). :41 `LiveCfg.of` reads Remote Config values safely.
- domain/PageFacts.kt: the facts and fact line for each page reading.
- domain/ChartMath.kt: bar heights, the average line, clock and duration words.
- domain/CheckIn.kt:6 `QueuedLine` now stores facts, not a sentence; :57 `decode` still reads old three-field rows and shows them once as a fact line.
- domain/TimeWaste.kt:9 `WasteHit` carries facts; `line` is the fact line.

Wiring:

- ai/HybridAi.kt:117 `lineDevice(DevicePrompt)` is ONLY_ON_DEVICE and returns null unless `inferenceSource` is on-device. :129 `lineCloud(CloudPrompt)` is ONLY_IN_CLOUD with `maxOutputTokens`, gated by the `line` job. The old `phraseOnDevice` was removed.
- ai/LiveAi.kt:61 `pages()` (ingest, sessionize 15 days, launchable apps only, kept for 60 s). :90 `line()` adds the digest and app facts and calls the engine. :119 any error means no line, never a crash. :80 `forget()` is called by Delete everything.
- ai/AiConfig.kt:68 `live` config, Remote Config keys `live_on`, `live_device_daily_cap` (60), `live_cloud_daily_cap` (20), `live_device_timeout_ms`, `live_cloud_timeout_ms` (8000), `live_haunt_cloud` (false).
- agents/AgentRunner.kt:52 no model call in the agents (foreground or worker). data/CheckIns.kt queues facts only and never calls a model.
- domain/Deck.kt:102 Delete everything also clears `live.` keys.

Call sites:

- HomeViewModel.kt:425 the greeting: no canned line first; it is said only if the model writes one.
- HomeViewModel.kt:434 `livePrompt`: plain function text and buttons show at once, then Pomo's live line replaces the text if one arrives while that prompt is still on screen. Used for ghost (:612), haunted long-press (:618), haunt offer (:626), resting (:924) and helper rest (:1351).
- HomeViewModel.kt:448 `liveReaction`: silent unless a line arrives in time (dodge 3 s :918, opened 1.5 s :930, gave up 3.5 s :1077, haunt on and off 4 s :975, which keep a plain state line such as "Haunting is on for Maps.").
- HomeViewModel.kt:1191 queued check-ins are worded live when shown. :1375 insights: live line, or the insight's own fact text with chip `facts`. :861 layout: the moves show at once, and Pomo's sentence is added in front when the model writes one.
- ui/Pause.kt:42 the pause screen shows "Maps, 31 min today" and the limit line at once; Pomo's live sentence appears under them only when a model wrote it. Open anyway never waits.
- domain/LimitGate.kt:39 the limit notification is the fact line (no model runs in the background).
- HomeViewModel.kt:951 `hauntFromUsage` (the app page's Haunt it button, the same opt-in path as a long-press).

Usage pages:

- ui/UsageScreen.kt: Today (headline, usual by now, live reading card, 24 hour strip with a late night band and press for an hour, opens, quick checks, longest session, pickups, top 8 apps with share bars), 7 days (7 bars with a dashed average, tap a day for its total and top 3, the week before or "Fills in after a week.", top apps), Patterns (late nights, repeat opens with an opens-per-day chart, long sessions, pickups with "Not enough yet."), and App detail (hour strip, 7 bars, numbers, the existing limit flow, Haunt it or Stop haunting). No Usage access shows the access primer with Turn on Usage access and Not now. No data shows "Nothing to show yet...".
- ui/UsageCharts.kt: `HourStrip`, `DayBars`, `ShareBar`, all drawn on Canvas with a content description. No chart library.
- ui/UsageViewModel.kt: loads pages and asks for one reading per page, at most once every 5 minutes per page.
- MainActivity.kt:124 the new screen replaces `InsightScreen` at the same entry points: Deck, Usage insight, and the chat usage card's More detail (`OPEN_INSIGHT`). ui/Insight.kt keeps only the Deck limits list.

## Templates replaced, and strings that stayed

Replaced by live lines (lane D, then F or C, else silence):

- A1 home greeting (`Pomo.localLine`, 5 templates): removed. `Pomo.lineFor` and `rephrasePrompt` removed.
- A2 to A8 haunt lines (`HauntLines`, 12 templates, and `HauntCopy.on`, "back to normal"): removed. The plain `HauntBase` function text (for example "Haunt Maps?", "Maps is resting for 2 more min.", "Haunting is on for Maps.") stays as class B state text, because the buttons need a heading.
- A9 ghost line (`Ghosts.line`): now facts only; the prompt heading is "Bring back Maps?".
- A10 insights: no on-phone rewrite of stored text. Worded live at show time. Without a model the agent's own text is shown as the fact line, chip `facts`. Note: those agent texts are still sentence frames with real numbers (for example "You check Maps about 20 times a day..."). They are option (a) and were not rewritten.
- A11 check-ins (`TimeWaste` 4 templates): facts only, worded live; fact lines such as "Maps: opened 6 times in a short while."
- A12 layout ("Want a calmer page 1?"): removed; the moves list stays as B (it is what Apply does).
- A13 pause headline (`LimitCopy.pauseLine`): removed.
- A14 limit notification: fact line, as spec decision 3 recommends.
- A16 helper rest: the plain "Give Maps a rest?" plus a live line.

Not converted in this item (still the old text), to name honestly:

- A15 floating panel cards and greeting (`chat/PeekCards.kt` `pick` and `line`, `overlay/PeekActivity.kt`): unchanged, 9 templates.
- A17 chat usage reply "Here is today." (`chat/Tools.kt:162`): unchanged.

Stayed fixed on purpose (class B): every button label, permission primers, privacy and consent text (Deck privacy copy was not changed, because the cloud lane carries no new data with the haunt flag off), error lines, action confirmations, screen labels, and the first-run tip. The Quiet check-ins row text (domain/Voice.kt `CHECKINS_LINE`) was updated so it no longer says "Rules only: no AI model".

## Tests

`gradlew :app:testDebugUnitTest`: 592 tests, all pass (JDK 17 on F:, `GRADLE_USER_HOME=F:\DevCache\gradle`).

New tests in app/src/test/.../domain/LiveAiTest.kt: UsageDigestTest (exact numbers, empty, midnight split, package-like labels, 700 character cap, a 10,000 session build guard, since last), UsagePagesTest (hour strip equals day total, week bars equal week total, week-before change, bursts, long sessions, empty day, app page agrees, pickups), LiveLinesTest (every check, placeholders, fact lines have the numbers and no voice), LiveLanesTest (the cloud prompt holds no canary app, number, note or line, and no digits; `CloudPromptBuilder` takes only `CloudContext`; usage kinds never have a cloud lane; every device prompt is under 2,500 tokens with output at most 256), LiveEngineTest (device wins with chip `on phone`, no model gives facts and no cloud call, a made-up number falls back to facts, cloud greeting carries no usage, the line job switch, the haunt flag, unknown placeholder, kill switch, daily cap, power saving, the 20 minute cache, timeout, dismissed line dropped, newer request replaces older, recent lines kept out of the cloud prompt), CheckInFactsTest (facts round trip and old rows), CopyAuditTest (no em dash or arrow in the new files, workers never use a model, old templates gone, regex braces escaped), ChartMathTest, PageFactsTest. Existing tests were updated for the removed templates (PomoPromptTest, MemoryTest, LimitsTest, SpeechQueueTest, V14S1aTest, CheckInTest, ReleaseV13FixesTest, LayoutSuggestTest).

## Emulator evidence (qa_pomo, emulator-5606, no on-device model)

- The first install crashed home on open: Android's regex engine rejected the `}` in `\{[a-z]+}`, which the desktop JVM accepts, so the unit tests had passed. Fixed in 14a562d (escaped, plus a source test, plus `LiveAi.line` now turns any error into "no line").
- After the fix, opening home showed a live greeting written by the model: "Fancy picking one small task for the rest of the day, or keeping it easy?" with chip `cloud` (read from the UI dump; the bubble had expired before the one capture).
- Long-press on Maps showed "Haunt Maps?" with Haunt it and Cancel at once. No live line followed, as expected with no model and `live_haunt_cloud` off.
- Deck, Usage insight opened the new screen. Today: 4 h 30 min headline, reading card "Today 4 h 30 min." with chip `facts`, hour strip, opens and checks, top apps (capture docs at F:\DevCache\la_today_s.png). That run showed an "an app" row with 259 min from a package with no launcher entry; fixed by counting launchable apps only (as the old screen did), then rebuilt and reinstalled.
- 7 days (UI dump): 1 h 31 min, 7 day bars with day letters, Monday 8 min with its top 3, "Fills in after a week.", top apps.
- Patterns (capture F:\DevCache\la_patterns_s.png): reading "Late nights this week: 0 of 7. Ludeck was opened 6 times in 6 min." with chip `facts`, late night bars, repeat opens list and opens-per-day bars.
- Crash buffer empty after the fix.

## Redmi (79orjjxczl79lj75)

Debug APK of 14a562d plus the launchable-apps fix installed with `adb install -r` over the existing app, no uninstall. lastUpdateTime changed from 2026-11-30 16:22:38 to 16:57:46. usage.db read with run-as: schema 8, events 12,136 before and 12,164 after (kept, and new events recorded). Home launched as the resumed activity. Crash buffer empty, 0 "FATAL EXCEPTION" in a 5,000 line logcat. No screenshots on the Redmi. Temp copies on the phone were removed.

The installed APK is exactly 14a562d (the launchable-apps fix is in that commit; no app code was left uncommitted).

## Not checked

- Lane D on a real on-device model: neither phone has one, so the `on phone` chip, output quality and the numeric check on real model text are unverified.
- App detail page, limit set from it, and Haunt it from it were not tapped on the emulator.
- The chat usage card's More detail path into the new screen was not tapped.
- Pause screen, check-in, insight and layout lines were not triggered on a device.
- Cloud prompt text was not logged on the device; the no-usage rule is checked by unit tests only.
- Text at 200 percent, display sizes, and animations off were not checked. Charts do not animate in.
- Late night chart: with only one night having time, its bar fills the chart even when it is a few minutes, while the reading counts nights of 10 minutes or more. Not changed.
- Taps on the Redmi (MIUI blocks scripted input) and Redmi behaviour of the pages.
