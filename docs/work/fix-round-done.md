# Fix round: done

Code commit: a7feb29 on main (android/ paths only, not pushed).

## Per finding
- **F2, typed asks.** `HomeViewModel.submit` now tries `HybridAi.askOnDevice` (ONLY_ON_DEVICE) first, using notes and facts only on the phone. If the phone has no on-device model, Pomo says "I'd need my cloud helper for this. Send just this question?" with Send and Keep it here. Send calls `HybridAi.ask` once with the typed text plus goal text only; the chip shows the real inference source. Keep it here, tapping outside, or any other answer drops the question quietly. The decision is a pure function, `AskConsent.decide`. Everyday commands (`LocalParser`) are unchanged.
- **Privacy copy.** Deck Privacy now says typed asks stay on the phone "unless you tap Send on a question". The cloud line says: goal text for the home line, a typed question only when you tap Send on that one question, Working on steps send goal and step wording and a check-in may add the plan Pomo wrote, never notes, apps or usage.
- **F3, errors.** `AiReply.error` is now always a warm line from `domain/Warm.kt`: "I can't reach my helper right now. Try again in a bit." or, with no keys, "My helper isn't switched on in this copy yet." Raw library text, URLs and product names no longer reach any bubble.
- **F4, Working on retry.** A failed cloud step stores a retry flag. The bubble (shown 12 s) says "I can't reach my helper right now. I'll try <goal> again later." and the Deck card status reads "Step N of M. Waiting to retry." The flag clears on success.
- **F8, ghost line.** "<App> hasn't been opened since <Month>." No days count.
- **F9, haunt return.** The icon slips away in 160 ms, waits 120 ms, springs back (about 600 ms total), so quick taps can land.
- **F7 code.** Removed the dead `onDeviceStatus()` and its strings.

## Tests
109 unit tests pass, 0 failed (100 before, 9 new): consent (on-device available, not available, Send, Keep it here, only Send reaches the cloud), warm lines have no URL, brand name, dash or arrow, retry status line, privacy copy matches the rule.

## Release APK
- Path: `F:\Abin\Buildhybridai\release\PomoDeckLauncher-1.0.apk` (git-ignored)
- Size: 35,530,689 bytes
- SHA-256: `32E831BB74FF573D1AECE3A355E9DEF3CFE13DD095C76214144A463AEF94E8C6`
- Same signing key as before (signer SHA-256 `18f427ee5311b089b456b6cc5dac3aba6d391f47455420b6e746a1d095fd5476`), apksigner verifies. The earlier APK hash `A587D36A...` is superseded.

## Redmi
- Debug build installed with `adb install -r` over the current app: Success. Launch ok, launcher is the resumed activity, no FATAL or AndroidRuntime in logcat.
- usage.db kept: user_version 4, events 10052, memories 1, helpers 1, tasks 0.
- One screenshot of home (launcher resumed): serif clock, grid, dock, Pomo at the right edge, all as before.

## Not verified
- The new typed-ask flow on the phone (taps blocked by MIUI): the Send and Keep it here bubble, the real cloud answer, the warm error lines. Only the pure decision and copy are tested.
- Working on retry bubble and "Waiting to retry" on the card with a real failure.
- Faster haunt return by feel.
- The release-key APK was built and signature-checked but not installed (the Redmi has the debug-signed build).
- Cloud may still fail until the Firebase project is fixed by the other chat; the bubbles now handle that with the warm line.
- ONLY_ON_DEVICE failures that are not "no model" (for example a bad generation) are also treated as unavailable and offer Send, which still needs a tap each time.


## Update: cloud check after the Firebase fix (15:41)
- CLOUD_MODEL stays `gemini-3.5-flash-lite`; no code change.
- On the Redmi, a fresh launch with the launcher resumed showed Pomo's home line "Good afternoon! Want to pick a tiny goal for the rest of the day?" with the blue dot and chip "cloud". So a real cloud answer with the real source chip works on the phone now.
- That line came from the home-line path (goal text only), not from the Send consent path. I could not exercise Send: adb taps are blocked on MIUI (`INJECT_EVENTS` SecurityException), so I cannot type a question or tap Send from the PC.
- Owner check for the Send path (about 30 seconds): tap Pomo, type "why is the sky blue", tap Ask. Pomo should say "I'd need my cloud helper for this. Send just this question?". Tap Send. The answer should arrive with the blue "cloud" chip. Repeat and tap Keep it here: nothing is sent.
