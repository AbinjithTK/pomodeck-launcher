# Opt-in cloud usage summary: done note

Item it_06c32b5d. Built on local main fd6a50f. Nothing pushed; the submission branch and releases were not touched.

Commits on local main:

- 71acca5 Opt-in usage summary for the cloud (off by default), See what is sent, Pomo offer, Delete resets it; fade tile names while displaced (m9)
- 9d3a779 Usage screen subtitle no longer says nothing leaves the phone

## What changed (paths under android/app/src/main/java/com/ajstudio/pomodecklauncher)

The switch, "Let Pomo use the cloud with a short summary of my usage", is off by default (meta key `live.cloud`, value "1" means on).

- domain/CloudSummary.kt:11 `CloudUsage` can only be made by `CloudSummary.share` (:36), which returns null while the switch is off or the digest is empty. :40 `preview` is the "See what is sent" text, built the same way as the real one. :48 `shouldOffer` (once, at most twice, only with Usage access, never when on or answered). All switch copy lives here.
- domain/LiveLines.kt:35 `takesUsage` (usage kinds and the greeting only; haunt lines never). :78 `CloudPromptBuilder.withUsage` adds only `CloudUsage.text` (header plus the digest) to the cloud prompt. The old `build` and `CloudContext` are unchanged, so they still cannot carry usage.
- domain/LiveEngine.kt:79 `LiveRequest.shareUsage`. :149 `cloudLane` uses the summary only when given; usage kinds try the cloud with it after the on-phone model fails, before the plain fact line. A cloud reply may only use numbers and app names that were sent (digest plus goal text).
- ai/LiveAi.kt:82 `cloudUsage` (for chat and typed asks), :89 `cloudPreview`, :133 the switch is read on every request, so turning it off stops sending with the next call. `switchChanged` clears the line cache.
- chat/ChatPrompts.kt `cloud` and `cloudText` and ai/Pomo.kt:9 `askPrompt` take an optional `CloudUsage` (null by default). chat/ChatViewModel.kt:209 passes it; the chat consent card says "Your usage summary goes too, because that switch is on." only while on (off text is unchanged).
- HomeViewModel.kt:274 Pomo's one-time offer actions, :619 typed Send passes the summary, :1246 `setCloudSummary`, :1256 `offerCloudSummary` (primer with Turn on and Not now; after the second home visit; nothing else on screen; at most twice). domain/Speech.kt has the two new `SayAction`s.
- ui/Deck.kt:550 Usage summary card in Privacy with the toggle, the on/off sentence and "See what is sent" (dialog with the exact text). domain/Deck.kt:75 Privacy "May use the cloud" text now says what goes and when. Delete everything already clears `live.` keys (domain/Deck.kt:106), which covers `live.cloud`, `live.cloud.offered` and `live.cloud.shown`, so the switch is off afterwards.
- ui/UsageScreen.kt subtitle: "Worked out on this phone. Sent only if you turn on the usage summary."
- README.md Privacy section updated.

What goes when on: the digest text only (today total, usual day and percent, late night, repeat opens, quick checks, longest session, top three apps, pickups, change since last line), only on a phone with no on-device model, with a home greeting, a usage line, a usage page reading, a chat message with the cloud switch on, or a typed question the person taps Send on. The chip still shows the real source. Never raw events, app-by-minute logs, notes, facts, or earlier Pomo lines.

QA r12 m9 (two names printed over each other): ui/Haunted.kt:161 `labelAlpha`, `Nudge` and `rememberNudge`; ui/HomeScreen.kt:263 and :397 pass `nameAlpha` so a tile's name fades while it is more than a few dp from rest (a glide to a new slot or a step aside) and returns when it settles. m8 is intended, no change.

## Tests

`gradlew :app:testDebugUnitTest`: 638 tests, 0 failed (JDK 17 on F:, GRADLE_USER_HOME on F:). New: domain/CloudSummaryTest.kt, 13 tests.

- Off by default; `share` is null when off.
- Off: for every `LineKind`, no cloud prompt holds any digest canary, and usage kinds make no cloud call. Chat `cloud` and `cloudText` and `Pomo.askPrompt` hold no usage with null, and are identical to the old output.
- On: for every kind that takes usage, the cloud prompt holds exactly the header plus digest, and no note, no event fact, no earlier line. Haunt kinds never get it (and `withUsage` refuses them). Chat and typed prompts differ from the off prompt only by the digest block.
- A cloud reply with an unsent number falls back to facts; one using sent numbers and names is accepted with chip `cloud`.
- "See what is sent" equals what is sent.
- Delete everything resets the switch and its keys. Offer rules (twice at most, never when on, never without access, never after an answer).
- Copy audit: no em dash, arrow or brand name.

## Emulator (qa_pomo, emulator-5612, no on-device model, debug APK of 71acca5)

Checked with screenshots:

- Switch off by default (Deck, Privacy, Usage summary card).
- See what is sent shows: "Facts the person chose to share about today's phone use:" then today=4m, quick_checks=9 of 10 opens, longest=Safety 1m, top=Safety 2m, Settings 1m, Files 0m, pickups=about 4.
- Pomo's primer on home (after the second visit) with Turn on and Not now. Not now left the switch off.
- Switch turned on in Deck: card text changed to the On sentence. With it on, the typed-question consent card read "Sends your message and your goal text to the cloud. Your usage summary goes too, because that switch is on." Switched off again: the card went back to "Nothing else."
- Switch on, Delete everything, Delete: counts went to 0 and the switch showed Off.

Not seen working: a cloud line or answer with the `cloud` chip. In this session every cloud call on the emulator hung: the typed question stayed on "Sending just that question." for over 30 s, with the switch on and also with it off, and the usage page reading stayed `facts`. So the cloud service was not answering on this emulator in this session (cause not found; no log lines). The summary reaching a real cloud request is covered by the unit tests on prompt content only.

m9 was not seen on screen (no haunt run was triggered on the emulator).

## Redmi (79orjjxczl79lj75)

Debug APK of 9d3a779 (built with the unrelated uncommitted HomeScreen edit left out) installed with `adb install -r` over the existing app, no uninstall. lastUpdateTime 2026-11-30 19:10:08 to 19:46:11. usage.db read with run-as: schema 8, events 12,286 before and 12,405 after (kept, new events recorded). Home launched as the resumed activity. 0 "FATAL EXCEPTION" in a 5,000 line logcat and an empty crash buffer. No screenshots, no taps. The switch is off: no `live.cloud` row. Pomo's primer was shown once (`live.cloud.shown` = 1), so it can appear once more if left unanswered.

## Not checked, and risks

- A real cloud answer with the digest and the `cloud` chip (see above).
- m9 on screen, and the name fade at real frame rates.
- The primer's full wording at the end of typing was not captured (it was cut off mid-type in the capture; the text is in CloudSummary.PRIMER).
- `.kiro/steering/product.md` still says "Usage data, notes and facts never leave the phone". It was not edited (steering is the owner's); it now needs an exception sentence for this opt-in.
- Working on steps and widget builds were not changed: they never carry the summary.
- The working tree still has someone else's uncommitted edits (ui/HomeScreen.kt dock tint, docs/design/home-v13-brief.md); they were left out of both commits and out of both APKs.
