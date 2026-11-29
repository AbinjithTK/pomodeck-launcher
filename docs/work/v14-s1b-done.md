# v1.4 S1b done: peek side panel over other apps

## Built
- Tap on floating Pomo opens `PeekActivity` (translucent, own task, `singleInstance`, not in Recents) with a Compose side panel docked to Pomo's edge: Pomo line, up to three cards, one-line ask box, "Open full chat". Hold on Pomo opens the same panel with the ask box focused.
- Cards (rules only, no model needed): Today's focus with "Start 25 min" and "Not now"; calm card ("Nothing needs you" with today's minutes when Usage access is on, "All quiet" with Turn on and Not now when off). Not now is kept for the day under `peek.dismissed.<kind>`.
- Card buttons use the panel's own path: `ChatViewModel.panelStep` and `panelConfirm` run the same `ChatCore` with no open thread. Start 25 min shows the timer Confirm card (Start / Cancel) first; nothing opens until Start.
- Ask box: `ChatViewModel.panelAsk`, same lanes as before (offline parser, on-device, then "Send just this question?" inline). All panel asks share ONE thread per day titled "Quick asks" (`peek.thread` = `day:id`).
- Panel closes on leave: `onStop` finishes the task, state is dropped (`PeekUi.leave()`), a second tap while open rebuilds from fresh data. The floating face hides while the panel is open (`OverlayControl.setPanelOpen`).
- Fallback: if the panel start throws, or no panel mark within 700 ms of the tap (MIUI or Android 15 silent block), the old quick-ask box shows. It is kept in the service.
- New keys live in `PeekSettings` (all `peek.`), cleared by Delete everything (S1a `clearMeta("peek.")`).
- Motion from `Tokens` through `PeekMotion.durations(animationsOn)`; all 0 when the system animation scale is 0 (`reducedMotion()`). Static red dot face, no Rive. No mic.
- Files: `chat/PeekCards.kt`, `ui/PeekPanel.kt`, `overlay/PeekActivity.kt`, edits to `ChatViewModel.kt`, `PomoOverlayService.kt`, `OverlayControl.kt`, manifest, themes.

## Tests
270 unit tests, 0 failures (12 new in `chat/V14S1bTest.kt`: card pick, dismissed kinds, copy has no em dash or arrow, timer call, thread per day, state on leave, dismiss keys, motion). Written before the code; the first run failed to compile, one later test run caught a typo of mine in the line function.

## Checked on screen (emulator qa_pomo copy on port 5584, debug APK)
- Panel opens over Contacts: both cards show, 52% scrim, slide in.
- Start 25 min shows the Confirm card, Cancel returns to the cards.
- Ask box: with the keyboard up the panel lifts above it; "goal finish the report" gave a Set goal Confirm card inline with the "on phone" chip; Set worked and the focus card then showed that goal. A question with no on-device model showed "Send just this question?" inline (not sent).
- Open full chat opened the chat list with one "Quick asks" thread; panel gone.
- Home key: PeekActivity no longer in the activity list; reopening gave a fresh panel.
- "Ask Pomo" chip on home still opens the chat.
- Fixed after the first look: the line repeated the calm card text, now "I'm here if you need me."

## Not checked
- Redmi (79orjjxczl79lj75) was not connected: no install, no usage.db count, no MIUI pop-up check. The 700 ms fallback was not triggered on screen.
- Tapping the floating face on our own home (the home Pomo tap code was not touched; only the Ask Pomo chip was tapped).
- Confirming Start (clock app opening), Send to cloud, swipe to close, Android 14 and 15 emulators, tap-to-first-frame time, reduced motion on screen.
- Android hides overlays over Settings, so the floating Pomo cannot be tapped there (system behaviour).
- Calm card has no "needs a look" state (near-limit, check-in line, late use); only all clear and no access. Ranking and cap are S1c.
- Usage access Not now hides the calm card for the day, not 7 days.
