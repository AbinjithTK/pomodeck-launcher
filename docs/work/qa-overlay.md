# QA: floating Pomo overlay (emulator qa_pomo)

Tester: independent worker, 2026-11-29. Build under test: copy of the debug APK at `release\qa-overlay\app-debug.apk` (51,346,041 bytes, built 16:35). Installed with `adb install -r` on emulator-5554 (same debug signature, usage.db kept). The Redmi was never touched (every adb call used `-s emulator-5554`). No code edited, no Gradle, no commits. Screenshots are 432x960 in `release\qa-overlay\`.

## Results

| # | Check | Result | Evidence |
|---|-------|--------|----------|
| 1a | Deck switch off by default | NOT CHECKED (see below) | The emulator kept the earlier test state (overlay_on = 1 in usage.db), so the switch was already On after install. Default-off is covered only by the unit test in overlay-done.md. After "Hide Pomo" the switch read Off (`hide3.png`). |
| 1b | Switch On leads to overlay permission page | PASS | I set the app op to deny, then tapped the switch (`deck4.png`, `on1.png`): Android "Display over other apps" list opened, launcher entry showed "Not allowed". Opening it showed the allow toggle (`perm2.png`). |
| 1c | After granting, Pomo floats over another app | PASS | After granting and Back twice, service ran and the bubble showed over Chrome (`chrome1.png`, `chrome2.png`, `type1.png`). It does not show over Android Settings; see finding 3. |
| 2a | Drag and snap | PASS (left and right) | Dropped mid-screen, it snapped to the right edge (window x 933 + 147 = 1080, `drag1.png`), then to the left edge (`left1.png`). Top and bottom: the bubble keeps the vertical position you drop it at and only snaps left or right (`drag3.png`). That matches `EdgeSide { LEFT, RIGHT }` in OverlayMath.kt:9, so I treat "each edge" as left and right. |
| 2b | Fling into edge tucks to thin red line | PASS | A 25 ms swipe toward the left edge gave a red line at the left edge (`tuck3.png`). A slow 60 ms swipe did not tuck (`tuck2.png`), which is the expected threshold behaviour. Drag-past-edge tuck cannot be driven by adb (no negative coordinates), so not tested by touch. |
| 2c | Tap the line brings Pomo back | PASS | `back1.png` |
| 3a | Notification exists while shown, names no apps | PASS | `notif1.png`: title "Pomo is on top", text "Pomo floats over your screen because you turned it on." Actions: Hide Pomo, Hide for today. Android also posts its own "PomoDeck Launcher is displaying over other apps" notice (system, not ours). |
| 3b | Hide for today works | PASS | Service stopped and notification gone (dumpsys). |
| 3c | Hide Pomo works | PASS | Service stopped, notification gone, Deck switch read Off (`hide3.png`). |
| 3d | A way back after hiding | PASS | After Hide for today the switch still read On; turning it Off then On started the service again. After Hide Pomo the switch was Off and turning it On (permission already allowed) started the service. The tucked red line also has the "Show Pomo" notification action per overlay-done.md (that action was not tapped by me). |
| 4a | Tap Pomo opens ask bubble | PASS | `ask1.png`: card "What do you need?" with field and Send. |
| 4b | Typed text reaches the launcher ask | PASS | Typed "why is the sky blue", Send. The launcher came forward with its ask flow. |
| 4c | Cloud consent before anything is sent | PASS | `ask4.png`: "I'd need my cloud helper for this. Send just this question?" with Send and Keep it here. I tapped Keep it here, so nothing was sent. |
| 5 | Keyboard and taps in the app underneath keep working | PASS | With Pomo floating over Chrome, tapped the page search box and typed "hello under pomo": text and suggestions appeared, bubble still on screen (`type1.png`). |
| 6 | Switch off stops service and removes notification | PASS | Switch tapped Off: dumpsys showed no service, 0 "Pomo is on top" notifications, 0 Pomo overlay windows (`off1.png` taken at that moment). |
| 7 | Copy scan | PARTIAL FAIL | No em dashes, en dashes, arrows or `-->` in overlay\*.kt, res\values*\*.xml, AndroidManifest.xml (non-comment lines). One brand name: finding 2. |
| 8 | Logcat has no FATAL | PASS | `logcat -d` after the whole run: no FATAL or AndroidRuntime lines (logcat cleared after install). |

## Findings, most serious first

1. **Medium: Pomo shows over the launcher's own home screen as well as the in-app Pomo.** In `ask4.png` a translucent disc sits at the left edge while the home Pomo and its bubble are on screen, so two Pomos are visible. The "Pomo only shows on the home screen" copy under the switch is also not true once the switch is on. Fix idea: hide the bubble while the launcher is resumed. Not traced to a line (service has no foreground check that I found).
2. **Low: third-party brand name in user copy.** `android\app\src\main\java\com\ajstudio\pomodecklauncher\overlay\OverlayMath.kt:98` (`PHONE_STEPS`) says "On Xiaomi phones". Product rules say no brand names in UI copy. Suggest "On some phones" or "On this phone's maker settings". Deck.kt:429 and :440 only use the name in code to decide whether to show the steps, which is fine.
3. **Info: Pomo is hidden over Android Settings and some system screens.** Window dump showed `mForceHideNonSystemOverlayWindow=true` and `mPolicyVisibility=false` while Settings was in front. This is Android tapjacking protection, not an app bug, but a tester or user who opens Settings sees no Pomo and the service looks broken. Worth one line in the Deck help.
4. **Low: after "Hide for today" the Deck switch still says On and its caption says "A small Pomo floats on top."** The bubble is hidden until midnight, so the screen disagrees with what the phone shows. The way back works (switch off then on).
5. **Low: Rive face does not draw in the overlay.** The bubble is a plain dark disc (`chrome1.png`), same as overlay-done.md noted for the emulator. Not confirmed on a phone.
6. **Low: ask card is light grey.** `ask1.png` uses a light card, while the product palette is dark (cards #0C1017). Looks out of place over a dark app. The home bubbles use the same light grey, so this may be intended.
7. **Info: with the app op forced to deny, the service still started and created its window** (Android hid it). With a real revoke the home-shown check should stop it; I did not test a revoke while it was running.

## Not checked

- Redmi and MIUI pages (pop-up windows while running in the background, Autostart, battery saver). MIUI blocks injected taps and I was told not to touch the phone.
- Default-off on a fresh install (state was carried over; see 1a). Fresh data would need `pm clear` on the emulator, which I did not do.
- Drag past the edge to tuck (adb cannot send negative coordinates). Only the fling path was tested.
- Tapping Show Pomo in the notification while tucked.
- Real permission revoke while running, rotation, lock screen, battery use.
- Whether a real cloud send works after tapping Send on the consent card (I chose Keep it here on purpose). After Keep it here the home showed "Let me think..." later (`hide2.png`); I did not look into whether that is the on-device attempt or a stale bubble.
- No `ask`-card keyboard check on a phone, only the emulator keyboard.

Untested items here are checked by screenshot or dumpsys on the emulator only.
