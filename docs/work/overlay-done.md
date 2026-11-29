# Floating Pomo overlay: done

## What was built (android/app/src/main/java/com/ajstudio/pomodecklauncher/overlay/)
- `OverlayMath.kt`: pure snap, tuck, spring and opt-in state (`OverlayState`, `OverlayCopy`). Stored in usage.db meta (`overlay_on`, `overlay_hide_until`, `overlay_alive`, `overlay_side`, `overlay_y`). Off by default.
- `DragSnap.kt`: one shared drag helper (`DragTouch`) and an ease animator. Icon reorder code untouched.
- `PomoOverlayService.kt`: foreground service, type specialUse, property "floating assistant bubble the user turned on". Notification actions: Hide Pomo, Hide for today, and Show Pomo while tucked. Text names no apps. Service stops on hide.
  - Bubble: TYPE_APPLICATION_OVERLAY, NOT_FOCUSABLE, NOT_TOUCH_MODAL, 56 dp window. Plain views (no Compose owners needed). Rive view (res/raw/pomo.riv, dark disc kept) under a transparent touch view.
  - Drag, snap to nearest edge with ease. Drag past the edge, or fling toward it, tucks to a 3 dp red line (#D03535), touch zone 36 dp, description "Bring Pomo back". Tap pulls Pomo out with a spring. Rive is stopped and the bubble window removed while tucked; Rive also stops when the screen is off.
  - Tap Pomo opens a small ask window (field + Send). Send starts MainActivity with the text; `MainActivity` hands it to `vm.submit`, so consent rules and AI code stay in the launcher.
- `OverlayControl.kt`: Deck switch logic. Checks `Settings.canDrawOverlays`, otherwise opens ACTION_MANAGE_OVERLAY_PERMISSION. On home shown: completes a pending opt-in, restarts the service if it should run, and returns an honest line if the phone killed it.
- Small hooks: `HomeViewModel.kt` (DeckState.overlay, setOverlay, overlayCheck), `ui/Deck.kt` (Pomo switches section on the Privacy page, Xiaomi steps shown on Xiaomi, Redmi and Poco), `MainActivity.kt` (ask handoff), `AndroidManifest.xml` (permissions, service).

## Tests
123 unit tests pass (112 before, 11 new in `overlay/OverlayTest.kt`: snap, clamp, tuck by drag and fling, spring, line zone size, opt-in off by default, permission step, run rules, midnight, killed line, copy has no dashes or arrows).
Debug build: green.

## Install evidence
- Redmi Note 8 Pro: `adb install -r` Success. usage.db events 10067 before, 10067 after (memories 1). Logcat after install: no FATAL. Overlay left OFF there (default). Launcher was not the resumed activity, so no screenshots and no taps on the Redmi.
- Emulator qa_pomo: old release-signed build was uninstalled (different key), debug installed fresh.

## What was tapped, where (emulator qa_pomo)
1. Long press on empty home: Deck. Privacy tab. Switch "Show Pomo over other apps": Android opened Display over other apps list, tapped the launcher, turned the switch on, Back twice. Service started, overlay window present, switch showed On.
2. Tapped the floating Pomo: ask window opened and the keyboard started with a Send action. Typed "set a break for 5 min", Enter: launcher showed "Break for 5 min. Starts in your clock app" with Start and Cancel (same path as the home bubble).
3. Dragged the bubble from the right edge to the left: it snapped to the left edge.
4. Fast swipe past the left edge: bubble tucked, red line on the left edge (screenshot checked).
5. Tapped the line: Pomo came back. No FATAL in logcat on the emulator.

## Not checked
- Anything on the Redmi UI (MIUI blocks injected taps; no pop-up window, Autostart or battery behaviour tested).
- Notification buttons (Hide Pomo, Hide for today, Show Pomo) were not tapped; notification permission was granted on the emulator only.
- The killed-by-phone line (logic is unit tested, the real kill is not).
- Rive face: on the emulator the face shows as a dark disc, same as the home Pomo; not confirmed to animate in the service.
- Red line touch near the system back gesture zone, the overlay on a lock screen, rotation, battery use (plan point 29 says test batterystats for 10 minutes before claiming "not heavy").
- Pointing the ask handoff at a cold-started launcher: apps list may not be loaded yet.
- After Hide Pomo, the Deck switch shows off only after the Deck refreshes.
