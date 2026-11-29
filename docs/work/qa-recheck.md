# QA recheck (emulator qa_pomo, release APK 1.0, commit a7feb29)

Setup: AVD qa_pomo (no Gemini Nano), release APK installed. The old app on the emulator had a different signing key, so it was uninstalled first (emulator only, the Redmi was not touched). Launcher was the resumed activity for every check. Screen read mostly through uiautomator dumps, one screenshot.

| # | Check | Result | What I saw |
|---|-------|--------|------------|
| 1 | Ask `why is the sky blue` | PASS | Bubble: "I'd need my cloud helper for this. Send just this question?" with buttons Send and Keep it here. |
| 2 | Keep it here | PASS | Bubble closed, home came back, nothing else appeared. No network or Firebase lines in logcat after the tap. |
| 3 | Ask again, Send | PASS | Chip label "cloud". Answer started: "Sunlight scatters through the air, and blue light bounces around way more than the rest! Pretty neat trick, right?" Button: Thanks. |
| 4 | Home line after `goal: Exam on Tuesday` | PASS | After a cold start, 3 s: "Afternoon check-in. How is Exam on Tuesday going?" Then at 6 s a cloud line with the "cloud" chip: "Afternoon! How's that Tuesday exam prep coming along?" |
| 5 | Working on `prepare for Friday's exam` | PASS with notes | Notification ask appeared; Not now. A cloud bubble (chip "cloud") then gave a 5-day plan: Monday Core concepts, Tuesday Practice problems, Wednesday Hardest chapter, Thursday Review notes, Friday Quick refresh and rest. Deck card "Friday's exam" showed "Step 2 of 21. Wait until 09:00." with the same plan text, plus Pause and Stop. I did not see a separate Start button; the task started straight after the notification answer. |
| 6 | Warm error with airplane mode | PASS | Ping said "Network is unreachable". Ask then Send gave "I can't reach my helper right now. Try again in a bit." No URL, no product name. Network restored afterwards (ping answered). |
| 7 | Haunt, three quick taps | PASS | Haunted Maps by long press. Taps about 1 s apart each registered: tap 1 "Hmm, again?", tap 2 "Last try. Still want it?", tap 3 opened Maps. Icon returned in time for each tap. |
| 8 | Privacy copy | PASS with a note | Stays on this phone: usage, notes, "What you type into the ask box, unless you tap Send on a question", helpers and haunted apps. Cloud: goal text for the home line, a typed question only when you tap Send, Working on steps send goal and step wording and may add the plan Pomo wrote. Matches 1 to 6. |

## New findings
1. Working on sends the typed goal to the cloud with no Send question. The only prompt is the notification ask. The Privacy text does cover it ("Working on steps send your goal"), so it is honest, but it differs from the Send rule for typed asks. Decide if that is intended.
2. The plan bubble starts with "Hi! I'm Pomo." and "Ready to prep for Friday?". Pomo already introduced itself; the greeting reads odd for a step message. Also the plan is long for a bubble.
3. Deck card says "Step 2 of 21" for a 5-day plan, which is unclear.
4. First haunt test: I opened Calendar through three taps, which opened a Google sign-in screen from the emulator's Google services. That is the emulator image, not the app. After an opened haunted app the rest state works: "Calendar is resting for 18 more min. Open it anyway?" with Open anyway and Leave it.
5. On first launch a usage access offer bubble ("Want apps you stopped using to fade into ghosts? I'd need Usage access.") shows immediately over the grid. It has Turn on and Not now, so it is opt in, but it covers app icons until answered.

## Not checked
- Real Nano path (the emulator has none).
- Release APK on the Redmi.
- The failed Working on retry text ("Waiting to retry") with the network off; I only tested the typed ask error.
- Exact timing of the haunt return animation (checked by behaviour only).
