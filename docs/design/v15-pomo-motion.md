# v15 Pomo motion spec: natural, intentional, interactive

Owner brief: "make the character animations very natural, don't need it to be jumping like animation, always make it very intentional animations and interactive ones."

Scope: app-side (Compose and the floating overlay's View code) on the ORIGINAL `res/raw/pomo.riv`. The v3 face stays parked because of the free-plan splash. Nothing in this spec edits a .riv. Read only audit; no code was changed.

What I could not check: the `rive` CLI is not on PATH in this shell, so I did not run `rive inspect` on pomo.riv. What the code and docs say about the file: artboard `Pomo`, four linear clips `sleep`, `wake`, `done`, `work` (`domain/Face.kt` oldClip, `ui/PomoFace.kt:66`), played with `play(clip, Loop.LOOP)`. No state machine, no mouth, no gaze, no blink input (DESIGN.md line 24, voice-done.md). The implementer should run `rive inspect` once (read only) before relying on any of that. Until then assume: no inputs, four looping clips.

## 1. Audit: where Pomo moves today

Line numbers are from the tree at the time of reading (another worker is editing `android/`, so lines may shift).

| # | Place | File:line | Spec used | Why it can read as jumpy |
|---|---|---|---|---|
| 1 | Home idle drift, breath, tilt | `home/PomoMotion.kt:11-25`, applied `ui/PomoBubble.kt` face `graphicsLayer` (~230) | Sums of sines: dy 3 dp at 4.6 s plus 1 dp at 7.3 s, dx 1.6 dp at 6.1 s, scale 1.4 percent at 3.9 s, tilt 1.2 degrees at 5.3 s. Driven by a `withFrameNanos` loop (~151) every frame. | Values are small and smooth, but it never rests: Pomo is always floating, so the screen has constant motion with no cause. The clock redraws the whole layer 60 times a second even when nothing else changes. Drift of up to 4 dp vertical is visible against a still grid. |
| 2 | Idle clip inside the face | `ui/PomoFace.kt:66` `v.play(oldClip(look), Loop.LOOP)` | The `work`/`wake`/`done`/`sleep` clip loops forever. | A looping clip is a constant second motion on top of row 1. If the clip is lively, the face moves on its own with no cause. This is the largest unknown (see inspect note). |
| 3 | Speaking pulse | `ui/PomoFace.kt:75-78`, `SpeakCue` `PomoFace.kt:~86` | `animateFloatAsState` to 1.07 (AAH, OOO), 1.045 (EEE, SSS, THH), 1.03 (FFF, LLL), else 1.0, `tween(70)`. Mouth value changes once per typed character (`TYPE_MS` 25 ms, `domain/Speech.kt:4`, `PomoBubble.kt` SayInside ~295). | The worst offender. Up to 7 percent scale change in 70 ms, retargeted 40 times a second, so the face flickers in size. It is a pulse per letter, which looks like a heartbeat or a bounce. The scale also moves the face against its circle border. |
| 4 | New line settle | `ui/PomoBubble.kt:160-165` | `swell` Animatable: 1.0 to 1.06 in 180 ms, back in 450 ms, both FastOutSlowIn. | Reasonable in shape, but it fires on every `say.at`, so a reply that streams in several lines makes Pomo swell repeatedly. 6 percent is a visible pop on a 64 dp face (about 4 dp). It stacks on rows 1 and 3. |
| 5 | Peek out to talk and tuck back | `PomoBubble.kt:140` | `tween(420, FastOutSlowIn)` between tucked and out. Tuck is 42 percent of the face width. | Good: eased, no overshoot. Only issue is that it starts at the same instant as the bubble and the swell, so three things move at once. |
| 6 | Release after drag | `PomoBubble.kt:143-145` and drag end (~245) | `release` Animatable, `tween(420, FastOutSlowIn)` from drop x to the edge. | Calm. But the face does not react while held: no lean, no easing toward the finger (it is set to the finger position directly, `dragX = ...` per drag event), so it feels glued, then glides. |
| 7 | Idle amplitude gate | `PomoBubble.kt:149` | `amp` goes to 0 while dragged, `tween(350)`. | Fine. Missing: also drop to 0 when the bubble is open and when typing. |
| 8 | Bubble open and close | `PomoBubble.kt` `open` (~172) | `tween(240, FastOutSlowIn)`, scale 0.86 to 1.0, alpha 0 to 1, origin at the tail. | Calm, no bounce. 0.86 start is a little large a jump for text; 0.92 reads smoother. |
| 9 | Per-letter typing in the bubble | `PomoBubble.kt` SayInside ~295-300 | One character per 25 ms, and each character writes `FaceSignal.mouth`. | Drives row 3. The text reveal itself is fine; wiring the face to every letter is the problem. |
| 10 | Floating overlay Pomo drag and snap | `overlay/DragSnap.kt:72` `animateEase` default 260 ms, `DecelerateInterpolator(1.8)`; `PomoOverlayService.kt:207` snap 280 ms | Ease out, no overshoot. | Calm. |
| 11 | Overlay tuck | `PomoOverlayService.kt:222-232` | 200 ms decelerate to off screen. | A bit quick for something leaving; 260 ms is gentler. |
| 12 | Overlay pull out ("springIn") | `PomoOverlayService.kt:266-273`, `OverlayMath.spring` `OverlayMath.kt:49` | 520 ms damped spring with overshoot. | The only deliberate bounce in the app. Reads as a hop. Replace with a critically damped ease. |
| 13 | Overlay clips | `PomoOverlayService.kt:439-450` | `playRive("sleep")` loops while the screen is on and not tucked; `pauseRive` on screen off. | A looping clip on a service View. Paused on screen off (good) and on tuck (view removed). Not paused when another app is full screen or when the clip is "sleep" and nobody is looking. |
| 14 | Haunt: icon turns ghost and trips | `home/GhostTravel.kt:13-35`, `ui/Haunted.kt:68-80` (`clock` Animatable, 1500 ms linear, smoothstep inside) | 1500 ms smoothstep, bow 0.35 cell sine arc, morph over first 30 percent. | Smooth. It is a draw offset only. Reads fine; the arc is the one intentional flourish. |
| 15 | Haunted ghost badge drift | `ui/HomeScreen.kt:394-398` | Infinite transition, -2 to +2 dp, 2600 ms, FastOutSlowIn, reverse, only in Halloween style. | Infinite and always running even when the launcher is behind another app. Small, but it is a constant bob. |
| 16 | Haunt slot placement | `HomeScreen.kt:260` | `spring(dampingRatio 0.78, StiffnessLow)` on grid slot offset. | Damping 0.78 overshoots slightly. Low stiffness keeps it slow, but it wobbles on landing. |
| 17 | Edit mode wiggle | `home/EditMode.kt:170-175` | Infinite, +-1.5 degrees, 140 to 200 ms linear reverse. | Fast, linear, constant: classic jiggle. Not Pomo, but it is the loudest bounce loop in the app. Out of scope, listed for the owner. |
| 18 | Edit mode hover bob | `EditMode.kt:468-471` | Infinite, +-3 dp, 900 ms linear. | Linear bob on a lifted icon. Out of scope. |
| 19 | Peek panel | `ui/PeekPanel.kt:114-129`, `Tokens.kt:45-47` | Panel in 300 ms emphasized decelerate, out 200 ms, scrim 200 ms. | Calm. Pomo does not appear in the panel; no change needed. The panel is the "cards" surface Pomo should look toward (section 3). |
| 20 | Reduced motion switch | `HomeScreen.kt:455-461` `reducedMotion()` | True only when `ANIMATOR_DURATION_SCALE` is exactly 0. Read once with `remember`. | Not updated if the setting changes while the app is open. The overlay service does not read it at all. |

Summary of what makes it jumpy: row 3 (scale per letter, 70 ms, 40 events a second) is the main cause; row 12 (overshoot spring); row 4 firing repeatedly; row 1 plus row 2 never being still; infinite loops in rows 15, 17, 18.

## 2. Principles

1. Idle is nearly still. Pomo breathes slowly and blinks if a clip has a blink. Everything else is caused.
2. Motion has a cause. Allowed causes only: user touch, Pomo starting to speak, a new event Pomo should notice, a mood change, going to sleep. If no cause, no motion.
3. Anticipation then settle, never bounce. Every move is: a small lead-in (about 60 to 90 ms, 1 to 2 dp or 2 percent in the opposite direction), the move, a settle with no overshoot. Use critically damped springs (damping ratio 1.0) or cubic bezier ease out. No `OvershootInterpolator`, no damping ratio under 0.9.
4. Curves (exact):
   - Enter, arrive: `CubicBezierEasing(0.23, 1.0, 0.32, 1.0)` (ease out quint like). Already in the app as the press curve.
   - Leave: `CubicBezierEasing(0.4, 0.0, 1.0, 1.0)`.
   - Mood and look changes: `FastOutSlowInEasing`.
   - Spring where a spring is natural (follow finger, snap to edge): `spring(dampingRatio = 1.0f, stiffness = 200f)` (about 450 ms, no overshoot). Never above stiffness 400.
5. Durations: micro (blink, glance) 120 to 180 ms; reaction (lean, lift, look) 180 to 260 ms; transition (peek, tuck, bubble) 260 to 420 ms; sleep or wake 700 to 900 ms. Nothing over 1000 ms except the haunt run (1500 ms, already shipped).
6. Max displacement and scale (hard caps, put these in one constants object and test them):
   - Idle breath: scale 1.0 to 1.012 over 5.0 s; no translation. Rest 0 dp.
   - Idle look drift: at most 1.0 dp, at most once every 8 to 14 s, 600 ms ease in and out. Optional; ship breath first.
   - Reaction lean: at most 3 dp and 4 degrees.
   - Speaking sway: at most 1.5 dp and 1.5 degrees, scale at most 1.015. No scale per letter.
   - Noticing a card: at most 2 dp toward it.
   - Never move more than 6 dp of the face in any idle or reaction state. Peek and drag are the only large moves and they follow the finger or an eased trip.
7. Frame budget: all of it in `graphicsLayer` or `Modifier.offset { }` lambdas (draw and layout phase, no recomposition). One animation clock only, shared; no second infinite transition. Target under 1 ms of main thread work per frame for Pomo. Do not use `animateFloatAsState` on values that change every 25 ms.
8. Battery:
   - Idle breath may run only when the lifecycle is RESUMED (not STARTED) and the screen is interactive. Today the loop runs in STARTED, which includes a visible but unfocused activity. Use `repeatOnLifecycle(Lifecycle.State.RESUMED)`.
   - Stop the clock when Pomo is idle for 30 s with nothing to say: hold the last frame (breath at rest) and restart on the next cause. No frame callbacks while holding.
   - Pause the Rive clip (`v.pause()` or `stop()`) on `ON_PAUSE`, on screen off, and while sleeping if the sleep clip is a still pose. Overlay: also pause when the launcher is in front (it already hides) and when `ACTION_SCREEN_OFF` (already).
   - No infinite transition outside the launcher home being resumed. Rows 15, 17, 18 should be gated the same way (owner decision, outside Pomo).
9. Reduced motion and animations off:
   - Read `Settings.Global.ANIMATOR_DURATION_SCALE` and `TRANSITION_ANIMATION_SCALE` live: 0 means off. Use a `ContentObserver` on `Settings.Global.getUriFor(ANIMATOR_DURATION_SCALE)` so changing it takes effect without restart. Put it in one `rememberReducedMotion()` that replaces `reducedMotion()` (same file, `HomeScreen.kt:455`, so it needs the widget builder release).
   - With it off: no idle breath, no lean, no sway, no look drift, no sleep fade. State changes jump (mood changes by clip swap only), the bubble appears at once. Mouth and gaze logic still run but write no motion.
   - Treat scale below 1.0 (for example 0.5) as faster, not off; durations multiply by the scale.
10. Voice and text: the face never moves for each letter. It reacts to words and sentences.

## 3. Interactive reactions

All reactions are small and have a stated cause. One shared `PomoMotionState` decides the target pose; the draw lambda only reads it.

1. Touch down (press and hold): cause is finger down on Pomo. Lead-in: scale to 0.97 over 90 ms (`CubicBezierEasing(0.23,1,0.32,1)`). If held past 350 ms (long press, already `onFaceLong`), add a slow lift: translationY -2 dp over 240 ms and the clip changes to `wake` if the file has it. Release: back to 1.0 over 220 ms, no overshoot.
2. Tap: cause is tap up. A single soft acknowledge: scale 0.97 to 1.0 over 160 ms and a 120 ms look toward the bubble side (gaze, see 6). Then the bubble opens (existing 240 ms). No hop.
3. Drag: cause is finger move. While held, Pomo follows the finger with a soft lag instead of being glued: target x/y comes from the finger, drawn position moves toward the target with `spring(dampingRatio 1.0, stiffness 300)` (roughly 0.3 s to catch up). Lean: rotationZ = clamp(velocityX * 0.0025, -4, 4) degrees, eased with the same spring; translation of the face inside its border up to 3 dp in the drag direction. On release: lean returns to 0 over 260 ms, then the existing edge ease (420 ms). Idle amp stays 0 while dragged (already).
4. Typing in the bubble: cause is the ask field having focus and text changing. Pomo looks at the text: gaze (or a 2 dp translation of the face toward the bubble, 4 degrees max tilt toward it) eased over 180 ms, and a very small downward look (1 dp) while characters are added, returning after 1.2 s of no typing. No scale change per key. Sending: a single 160 ms nod (translationY +1.5 dp, then back).
5. Reply, speaking: cause is a reply starting. Replace the per-letter pulse with word-paced sway. Pace: one sway cycle per 3 words, so about 1.1 to 1.6 s per cycle at 40 characters a second. Shape: rotationZ sine +-1.5 degrees, translationY sine +-1.0 dp, scale 1.0 to 1.015, all smoothstepped in over 200 ms when speech starts and out over 300 ms when it ends. Sentence ends (period, question mark) give one slow settle: rotation to 0 over 350 ms. Placeholder lines ("Let me think...") get no sway, only the thinking clip. When real voice is on (`FaceSignal.voiceOn`), pace the sway from the word ranges the speaker already sends instead of the text timer.
6. Look toward the newest card: cause is a new peek card or a new line landing. Face eases 2 dp and 3 degrees toward the side where the card or bubble appears, 220 ms, holds 1.5 s, returns over 400 ms. Only once per new item; never repeated. If the file has gaze inputs later, map the same numbers to them.
7. Sleep at night: cause is the local time between a quiet-hours window (default 23:00 to 06:30, same source as the existing sleepy mood) and no touch for 60 s. Clip `sleep`; breath slows to 7.0 s and amplitude to 1.008; no look drift. Falls asleep over 800 ms (alpha of the eyes is the clip's job, in the app only the breath slows and a 1 dp settle down). Wake on touch: 700 ms ease back, then the tap reaction. No sound, no zzz, no snore text.
8. Mood change: cause is `FaceMood` change. Clip swap with a 120 ms scale dip to 0.985 and back, no bounce.
9. Attention to a haunted app (existing): keep `GhostTravel`; no Pomo reaction needed beyond the look toward it (rule 6) if the app is on screen.

Out of scope on purpose: touching the icon grid, new sounds, haptics beyond one `CLOCK_TICK` on long press (optional), anything that needs a face file with gaze, blink or mouth inputs.

## 4. Change list for the implementer

Owners: `ui/PomoBubble.kt`, `ui/PomoFace.kt`, `home/PomoMotion.kt`, `domain/Speech.kt`, `overlay/*` belong to this motion item (the implementer who gets this spec). `ui/HomeScreen.kt` and `HomeViewModel.kt` belong to the widget builder item until it lands: do not edit them. Anything below that needs `HomeScreen.kt` (the `reducedMotion()` replacement and the Halloween drift gate) is marked HOLD and can move to a new file `ui/MotionPrefs.kt` now, with `HomeScreen.kt` switched to call it after the widget builder releases.

### 4.1 New: `home/PomoPose.kt` (pure, testable)

```
enum class PomoCause { IDLE, PRESS, LONG_PRESS, DRAG, TYPING, SPEAKING, NOTICE, SLEEP, MOOD }
data class Pose(val dx: Float, val dy: Float, val rot: Float, val scale: Float)   // dp, dp, degrees, scale
object PomoPoseRules {
    const val MAX_IDLE_SCALE = 1.012f
    const val MAX_REACT_DP = 3f
    const val MAX_ROT = 4f
    fun cause(touching: Boolean, dragging: Boolean, typing: Boolean, speaking: Boolean, newItemAgeMs: Long, asleep: Boolean): PomoCause
    fun speakPose(tSec: Float, wordsPerSec: Float, ramp: Float): Pose        // sway, ramp 0..1
    fun leanDeg(velocityXPxPerS: Float, density: Float): Float               // clamp -4..4
    fun breathScale(tSec: Float, asleep: Boolean): Float                      // 5.0 s or 7.0 s period
    fun clockShouldRun(resumed: Boolean, screenOn: Boolean, cause: PomoCause, idleMs: Long): Boolean
}
```
Priority in `cause`: DRAG, then LONG_PRESS or PRESS, then TYPING, then SPEAKING, then NOTICE (age under 1.5 s), then SLEEP, else IDLE.

### 4.2 `ui/PomoFace.kt`

- Remove `SpeakCue` and the `pulse` state (lines ~73-78, object ~86-93). Face is drawn at `size * 1.3f` with no scale layer. Keep `FaceSignal.mouth` writes only for the new-face path (the old face ignores them).
- Keep `v.play(oldClip(look), Loop.LOOP)` but pause the view on `ON_PAUSE` and while `cause == SLEEP` if inspect shows sleep is a still pose; resume on `ON_RESUME`. Use `LifecycleEventEffect` (Compose lifecycle) in this file.
- Add parameter `pose: () -> Pose` read in a `graphicsLayer { }` lambda (no recomposition).

### 4.3 `ui/PomoBubble.kt` (PomoLayer)

- `withFrameNanos` loop (~151): change `repeatOnLifecycle(STARTED)` to `RESUMED`; add `clockShouldRun(...)` so the loop ends after 30 s idle and restarts on a cause (use a `LaunchedEffect(cause)`).
- Replace `PomoMotion.dy/dx/tilt` use in the face `graphicsLayer` (~230) with `Pose` from the new rules. Idle: translation 0, scale `breathScale` only. Keep the soft ground shadow but tie it to the same scale, not to `dy`.
- `swell` (160-165): make it `1.0 to 1.02 in 160 ms`, `1.0 in 320 ms`, and run it only when `say.at` changes AND the cause is not SPEAKING (drops repeated swell on streamed lines).
- Peek (140): keep 420 ms but change curve to `CubicBezierEasing(0.23,1,0.32,1)` on the way out and `(0.4,0,1,1)` on the way in. Start the bubble `open` 80 ms after the peek begins (delay inside `LaunchedEffect(showing)`), so the moves are staggered.
- Bubble `open` (~172): start scale 0.92 (was 0.86), 240 ms, same curve as peek out.
- Drag: replace `dragX = x` assignment with a target and a spring follower: `Animatable<Offset>` and `animateTo(target, spring(1f, 300f))` per move, read in the offset lambda. Add lean from velocity (`leanDeg`), `rot` into the face layer. Drag end: lean back over 260 ms.
- Press: add `detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false })` driving scale 0.97 (90 ms in, 220 ms out).
- Typing: expose `typing` from `AskInside` (text changed in the last 1.2 s) via a callback; map to the TYPING pose.
- Speaking: in `SayInside` (~295) stop writing `FaceSignal.mouth` per character for the OLD face. Instead set `FaceSignal.speaking = true` at start and false at end (a new `StateFlow<Boolean>` in `domain/Face.kt`, next to `mouth`; the new face file path keeps mouth writes). `speakPose` reads it.
- Note: `TYPE_MS` stays 25. It only paces text.

### 4.4 `home/PomoMotion.kt`

Keep the file; reduce to idle only: remove `dy`, `dx`, `tilt` (or set amplitudes to 0) and keep `breath` with 0.012 and a 5.0 s period; `MAX_DY` and `MAX_DX` constants go to 0. Update the existing test (the "stays within 4 dp, no jumps" test) to the new caps.

### 4.5 `overlay/PomoOverlayService.kt` and `overlay/OverlayMath.kt`

- `springIn()` (266): replace `OverlayMath.spring` with `animateEase(from, to, 420, interpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f))`. Delete or rewrite `OverlayMath.spring` (`OverlayMath.kt:49`) and its test to a no-overshoot check (value never above 1.0).
- `tuck()` (222): 200 ms to 260 ms, `PathInterpolator(0.4f, 0f, 1f, 1f)`.
- `DragSnap.animateEase` default stays; snap at line 207 stays 280 ms.
- Rive: keep `pauseRive` on screen off; also stop when `tucked` (already removed) and when the launcher is in front (it hides already).
- Overlay does not need lean or sway (it never speaks). Optional small press scale 0.97 on touch down using `view.animate().scaleX(0.97f).setDuration(90)`.
- Honour animations-off: read `ANIMATOR_DURATION_SCALE`; at 0 use `ms = 0`.

### 4.6 `domain/Face.kt` and `domain/Speech.kt`

- Add `FaceSignal.speaking: MutableStateFlow<Boolean>`.
- No change to `Visemes`, `TYPE_MS`.

### 4.7 New `ui/MotionPrefs.kt` (HOLD for the `HomeScreen.kt` switch)

`rememberReducedMotion()` with a `ContentObserver` on `ANIMATOR_DURATION_SCALE`, returns true at 0. Pure helper `isReduced(scale: Float) = scale == 0f`. After the widget builder lands, delete `reducedMotion()` at `HomeScreen.kt:455` and call the new one; also gate the Halloween ghost drift (`HomeScreen.kt:394`) on RESUMED, and (owner decision) swap the `EditMode.kt:170` wiggle for a 0.6 degree 1200 ms ease reverse, and the `EditMode.kt:468` bob for 2 dp 1800 ms.

### 4.8 Tests (JVM, no device), in `app/src/test/.../PomoPoseTest.kt`

1. `cause` priority table: every combination of the six inputs maps to the expected `PomoCause`.
2. `leanDeg`: zero velocity gives 0; very large velocity clamps to exactly 4 and -4; sign follows direction.
3. `breathScale`: over 0 to 60 s the value stays within 1.0 and 1.012 (1.0 and 1.008 asleep); sleep period is longer.
4. `speakPose`: with `ramp = 0` returns the rest pose; with `ramp = 1` over 20 s every value stays within 1.5 degrees, 1.0 dp, 1.015; consecutive samples at 60 fps differ by under 0.05 degrees (no jumps).
5. `clockShouldRun`: false when not resumed, false when screen off, false after 30 s idle with cause IDLE, true when cause is anything else.
6. `isReduced(0f)` true, `isReduced(0.5f)` false.
7. `OverlayMath` replacement: eased value is monotonic and never exceeds 1.0.
8. Cap test: no pose helper returns an offset above `MAX_REACT_DP` or a rotation above `MAX_ROT`.

### 4.9 Emulator check (`-gpu host`, AVD qa_pomo)

Run every adb call as a child process with a hard timeout; one bounded wait then one capture; if the screen is dark or loading, stop and report.

1. Install the debug build over the existing app (`adb install -r`, no uninstall, keep usage.db).
2. Idle: open home, wait 10 s, `adb shell dumpsys gfxinfo com.ajstudio.pomodecklauncher` before and after; expect janky frames not rising while Pomo idles. Take two screenshots 3 s apart; Pomo position differs by 0 px, size by at most 1 px.
3. Speaking: tap Pomo, ask a question; take screenshots at about 0.5 s and 1.5 s into the reply; face size within 2 percent of the idle size (the old build changes by up to 7 percent).
4. Drag: `adb shell input swipe` slowly (800 ms) across; check the face is behind the finger during the swipe and settles at the edge with no overshoot (screenshot at release plus 100 ms and plus 600 ms).
5. Animations off: `adb shell settings put global animator_duration_scale 0`, repeat steps 2 and 3, expect no motion at all; restore to 1 afterward.
6. Battery: `adb shell dumpsys batterystats --reset`, leave launcher in front 5 minutes with Pomo idle, then check CPU time of the app process (`dumpsys cpuinfo`); expect near zero after the 30 s idle stop.
7. Background: press Home to another app, confirm no frame callbacks from the launcher (`dumpsys gfxinfo` total frames flat).
8. Overlay: pull Pomo out from the line; expect no overshoot.
9. Phone (Redmi) checks are the owner's; MIUI blocks adb taps.

### 4.10 Risks and unknowns

- pomo.riv clip contents were not inspected (CLI missing). If `work` is a lively loop, row 2 stays the main source of constant motion and the fix is to play it once, then hold the last frame, and replay only on a cause. Check by `rive inspect` or by playing the file in a headless browser.
- `RunAway.kt` (the real-icon run-away described in `docs/work/home-fav-done.md`) was not found in the tree I read, so the run-away animation is not audited here. Spec for it if it exists: 480 ms out, 380 ms hide, 720 ms back, all `CubicBezierEasing(0.23,1,0.32,1)`; no change proposed.
- Line numbers drift while another worker edits `android/`.
- Nothing here was built or run; values are design targets to tune on the emulator.
