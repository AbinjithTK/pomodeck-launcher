# Motion M1 done: natural, intentional Pomo motion

Spec: `docs/design/v15-pomo-motion.md`. Local main, not pushed. Original `res/raw/pomo.riv` kept, no v3 face.

## What changed
- New `home/PomoPose.kt`: pure rules (`cause` priority, `breathScale`, `speakPose`, `leanDeg`, `lookPose`, `follow`, `clockShouldRun`, `isReduced`, `withinCaps`).
- `ui/PomoFace.kt`: per-letter scale pulse (`SpeakCue`, up to 7% in 70 ms) removed. The looping clip now pauses on ON_PAUSE and restarts on ON_RESUME (old face only).
- `ui/PomoBubble.kt`: one pose per frame in a `graphicsLayer` lambda (no recomposition). Idle is a breath only. Reactions: press (0.97, 90 ms in, 220 ms out), long press lift (-2 dp), drag follows the finger with a soft lag (tau 55 ms, no overshoot) and leans up to 4 degrees, then settles in 260 ms. A look toward the bubble (2 dp, 3 degrees) on typing and for 1.5 s on a new line. Word-paced sway while speaking (1.5 degrees, 1.0 dp, scale 1.015, one cycle per 3 words at 2.2 words/s, ramp in 200 ms and out 300 ms). Mood change dip 0.985 over 120 ms.
- Frame clock runs only while the activity is RESUMED, and stops after 30 s with no cause. It restarts on the next cause. It does not run at all when animations are off.
- Peek: out curve (0.23,1,0.32,1), in curve (0.4,0,1,1), still 420 ms. Bubble opens 80 ms after the peek starts, from scale 0.92 (was 0.86). New-line swell 1.02 over 160 ms (was 1.06 over 180 ms), and skipped while speaking.
- `home/PomoMotion.kt`: drift and tilt removed (was 3 dp, 1.6 dp, 1.2 degrees); only the breath is left (1.012 over 5 s, 1.008 over 7 s asleep, was 1.4% over 3.9 s).
- `overlay`: pull-out spring with overshoot replaced by `OverlayMath.pullOut` (quartic ease out, 420 ms, was 520 ms); tuck 260 ms with ease in (was 200 ms). ValueAnimator already follows the system animator scale.
- `domain/Face.kt`: `FaceSignal.speaking`. Mouth shapes are written per letter only when a face file with a mouth exists.
- `ui/HomeScreen.kt`: `reducedMotion()` now watches `ANIMATOR_DURATION_SCALE` live with a ContentObserver.

## Tests
383 unit tests, 0 failures (`testDebugUnitTest`). New `PomoPoseTest` (cause table, lean clamp, breath range and sleep slower, sway caps and no jumps, clock stop, animations off, follow without overshoot, pull-out without overshoot, caps). `SpeakCueTest` removed with `SpeakCue`; its other test moved to `SayTypingTest`. The old idle test in `HomeFavTest` now checks the breath. Spec test 4 asked for under 0.05 degrees per frame; a 1.5 degree sway every 1.4 s cannot meet that (about 0.11 per frame), so the limit used is 0.15.

## Checked where
- Redmi Note 8 Pro: `adb install -r` of the debug build. lastUpdateTime 10:26:26 to 10:37:48. usage.db schema 7 before and after, events 11771 before and after. Launched once, launcher resumed, 0 FATAL in the 5000-line logcat. No screenshots, no taps.
- Emulator (AVD Medium_Phone x86_64, port 5570, -gpu host, closed afterwards; `qa_pomo` no longer exists and `Pixel_8` is arm and will not start): home screen drew, the new-line bubble showed, tap on Pomo opened the ask bubble. Screen recording of a drag (`docs/work/motion-m1/drag.mp4`, 15 fps analysis): Pomo followed the swipe with a steady lag, slowed into the left edge and stopped with no overshoot (x 28.8 to 28.5 px in the 270 px frame). Idle, face centroid moved under 1 px, with a small repeating wobble about every 0.73 s that comes from the face file's own clip, not the layer.

## Not checked
- Speaking sway, typing look, press and long-press reactions, mood dip: compiled and unit tested only, not watched on a screen (no model reply in the emulator).
- Animations-off at runtime, 5 minute battery check, background gfxinfo check, overlay pull-out on a device.
- The original clip still loops (spec risk 4.10); `rive inspect` was not run. The wobble above is that clip.
- Edit mode wiggle and bob, and the Halloween ghost drift, are still infinite animations (spec marks them as owner decision). Sleep at night uses the sleepy mood only, not the 23:00 to 06:30 window. Send nod not built.
- Drag lean was not measured; the frame analysis only tracked position.
