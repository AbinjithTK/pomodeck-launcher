# QA r13: opt-in usage summary, m9, cloud hang (report only)

Tester: independent worker, item it_14771bc5. Build: clean worktree of f799cc0 (debug APK, versionCode as built). Emulator qa_pomo, port 5594, no on-device model. Old build for comparison: fd6a50f (debug). No app code was changed, committed or pushed. The Redmi was not touched.

## Results

| # | Check | Result | Evidence |
| --- | --- | --- | --- |
| 1a | Switch off after upgrade | PASS | Installed fd6a50f, then `adb install -r` of f799cc0. Deck, Privacy, Usage summary shows the switch off, text "Off. Nothing about your usage goes to the cloud." |
| 1b | Switch off on a fresh install | NOT TESTED | No uninstall and reinstall was done (onboarding would have to be walked). Covered by the upgrade case, the state after Delete everything, and unit test CloudSummaryTest (off by default). |
| 1c | Pomo primer with Not now | PASS | Primer bubble appeared on home after a Delete everything reset: "I can sound more like I know your day if I may send a short summary of your screen time to the cloud. Only when this phone has no on-device model. You can see the exact words." Buttons Turn on and Not now. Not now closed it and the switch stayed off. |
| 1d | See what is sent | PASS | Dialog text: "This is the exact text added to a request while the switch is on. It holds no raw events, no app-by-minute logs, no notes and no facts you told Pomo." Body: today=13m, quick_checks=0 of 1 opens, longest=Voice Search 13m, top=Voice Search 13m, pickups=about 1. No events, notes or facts. |
| 1e | Turning it off stops sending at once | PASS for the switch and text, NOT TESTED for a live request | Toggle on then off in the UI, the card text flipped each time. Code reads the switch on every request (LiveAi.kt:133, per the done note) and unit tests cover it. I could not capture a live request with the switch on because of check 3. |
| 1f | Delete everything turns it off | PASS | Switch on, Delete everything, Delete. Stored counts all 0 and the switch showed Off. |
| 2 | m9 labels do not overlap during the ghost flight | PASS | Haunted Settings, tapped it, screen recorded 7 s, 24 frames at 8 fps. The ghost flew from the first slot across Photos, Files, Calendar and Clock. The names of tiles that were displaced were hidden while they moved and came back when settled. No frame shows two names printed over each other. One flight only. |
| 4 | Unit tests | PASS | `:app:testDebugUnitTest`: 638 tests, 0 failed, 0 skipped (matches the done note). |

## 3. Cloud hang: cause

Short answer: two causes, in this order. The opt-in change is not one of them.

1. App Check debug token not registered for this emulator (hard cause of the first hang).
   Evidence, logcat on the old build fd6a50f (before the opt-in change): `FirebaseAppCheck: Debug token was rejected by server` then `Failed to exchange debug token` then `GenerativeModel: Error obtaining AppCheck token ... code: 403 body: App attestation failed.` The token is generated per install (a fresh emulator install gets a new one), so the token registered earlier for another emulator does not cover this one. After that line the typed question stayed on "Sending just that question." for over 2 minutes.
   The App Check service for firebaseml is not enforced (REST read: no enforcement mode), so the server would normally accept the call without a token. The app still waits, so a rejected token plus no timeout looks like a hang.
2. No timeout on the typed ask path (why it never ends). `HybridAi.askCloudTool`, `ask` and `askCloud` call `generateContent` with no `withTimeout` (only the widget builder has one, 45 s). The live line engine has an 8 s cloud timeout, but the chat and bubble Send path does not. A stalled request leaves "Sending just that question." on screen until the SDK gives up.

Checks done, in the order asked:

| Check | Result |
| --- | --- |
| Emulator network | Works. ping of firebasevertexai and firebaseappcheck answers, port 443 open (nc), Chrome loaded a search. Round trip is high (about 20 to 500 ms, average 408 ms). The image has no curl. IPv6 has no global route (only fec0 site address), which can slow or stall some clients; not proven here. |
| App Check debug token | FAIL for this emulator at first (token edb56fe5..., rejected, 403). I registered it for the test via REST (name "qa r13 emulator (temp)"). After that the token loaded and no rejection was logged. I deleted the temporary token afterwards (list is back to "Redmi dev" and "emulator qa_pomo w2b"). |
| Android API key restriction | OK. Debug keystore SHA-1 ends E945, same as the restriction (key-restrict-done.md). A REST call from the host with the key, package and the debug SHA-1 header returned a model answer in 1.9 s. No 403 from the key. |
| Remote Config fetch | No error and no "AiConfig" failure line in logcat. Not proven to have succeeded either (the log lines are not written for success). Defaults would apply anyway. |
| Opt-in change vs fd6a50f | Not the cause. The hang happened on fd6a50f too (switch did not exist). On f799cc0 the typed ask behaved the same with the switch off. |

What happened after the token was registered (f799cc0, switch off, no on-device model):

- "why is the sky blue" and "what are clouds made of": the cloud answered in about 3 s with a search tool call, and the app opened a Google web search (Actions.kt WebSearch). So the cloud path works. No Pomo answer with a cloud chip appeared for these two.
- "tell me a kind thing about my day": stayed on "Sending just that question." for 30 s on the first try. A second earlier prompt ("I feel tired and need a kind word") also stayed for over 3 minutes. Direct REST from the host with the same key and model returned in 1.9 s, so the service is fine. Plain-text answers hung on the emulator while tool-call answers came back. I did not find why.
- A real cloud line with the cloud chip: NOT obtained, with or without the switch.

Suggested fix:

1. Register this emulator's debug token (`firebase appcheck:debugtokens:create <token> --project fb-ailogic26vrt-3305 --app 1:613126209527:android:312442d6fcb3462777f8f2`), or keep one fixed token by setting it on the emulator before first launch. Each reinstall or data clear makes a new token.
2. Add a timeout (for example 20 to 30 s, same as the bubble expects) around `generateContent` in `askCloudTool`, `ask` and `askCloud`, and show the warm "I can't reach my helper right now" line, so a stall never leaves "Sending just that question." forever.
3. Typed questions in the bubble open a Google search when the cloud answers with a search tool call (the code only answers in place in panel mode). Owner may want the bubble to answer in place too. See finding F1.

## Findings

- F1 (minor): In the home bubble, a typed factual question sent to the cloud can end in a Google web search instead of a Pomo answer (ChatViewModel.cloud: only `panelMode` answers in place). Seen twice. It opens another app after the person tapped Send on a question.
- F2 (minor): After Send, the bubble keeps old rows ("gwhat are clouds made of" with "Sending just that question." twice) when the first cloud call never returns. Same cause as the missing timeout.
- F3 (note): "See what is sent" showed top=Voice Search 13m on a quiet emulator; the numbers come from the emulator's own usage, not an app bug.
- F4 (note): `.kiro/steering/product.md` still says usage never leaves the phone (already flagged in optin-done.md).

## Not tested

- A live cloud request carrying the usage summary, with the switch on (cloud text answers hung on the emulator).
- Turning the switch off during a live request (only the UI and unit tests).
- Fresh install with onboarding (upgrade and post-Delete states were checked instead).
- Remote Config fetch success, and the IPv6 theory.
- The Redmi, a phone with a real on-device model, release APK.
- m9 with many tiles displaced at once, and at the phone's real frame rate (the recording was 8 fps).
- The second primer appearance rules (twice at most).

## Housekeeping

Temporary App Check debug token created and deleted. Worktrees F:\DevCache\r13wt and r13old removed. Emulator on port 5594 closed. Local main moved to ce15ca6 during the run (someone else's commit); I tested f799cc0.

Skipped or not checked: fresh install and live sending with the switch on. Risk: the real cause of the plain-text stall on the emulator is still unknown.
