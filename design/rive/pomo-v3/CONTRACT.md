# Pomo v3 Rive contract

File: `design/rive/pomo-v3/build/pomo_launcher.riv` (local `rive . --publish`).

## Names (locked, same as v2)

| Thing | Name |
|---|---|
| Artboard | `PomoLauncher`, 400x400, transparent (no background fill), bounce headroom |
| State machine | `State Machine 1` |
| ViewModel | `ViewModel1`, auto-bound default instance |

## ViewModel1 properties

| Property | Type | Values | Default | Notes |
|---|---|---|---|---|
| `mood` | Number | 0 neutral, 1 happy, 2 thinking, 3 listening, 4 sleepy, 5 concerned, 6 spooky | 0 | unchanged |
| `mouth` | Number | 0 AAH, 1 EEE, 2 FFF, 3 LLL, 4 MMM (rest), 5 OOO, 6 SSS, 7 THH | 4 | unchanged |
| `talking` | Boolean | true while speaking | false | unchanged. Adds a gentle head bob and a small mouth pulse. Keep false while the host drives `mouth`, or the pulse stacks on the visemes |
| `gazeX` | Number | -1 (left) to 1 (right) | 0 | new. Set on events only. The file eases it over 0.15 s (cubic) and clamps to -1..1 |
| `gazeY` | Number | -1 (up) to 1 (down) | 0 | new. Same easing |
| `spooky` | Number | 0 to 1 | 0 | new. Set on mood change. Above 0.5: body flickers (opacity 0.66 to 0.95) and a violet trail wobbles behind. The pale tint and trail opacity scale with the value (tint up to 0.22, trail up to 0.45) |
| `blink` | Trigger | fire to blink once | n/a | new, optional. The file already blinks by itself, so the host never needs it |

Use `mood = 6` for the scared eyes and `spooky` for the flicker and trail. They are independent: `spooky` can be set with any mood.

## Auto behaviour (no host input)

- Idle: 6 s loop, three bounces of different height with bottom-centre squash and stretch, slow sway, face, leaf and wisp tail lag the body, ground shadow breathes.
- Blink: 9 s loop with singles and one double blink at uneven gaps. A `blink` trigger plays one extra blink then returns to the loop.

## State machine layers

`idle`, `mood` (Any State to 7 hold timelines, 300 ms elastic, early exit on), `mouth` (Any State to 8 hold timelines, 100 ms cubic 0.04,0,0.08,1, early exit on), `talking`, `blink`, `spooky`.

Ownership (no property is keyed by two layers):
- idle: `orb` y, scale, rotation; `face idle` x, y, rotation; `leaf` and `wisp` rotation; ground shadow scaleX.
- mood: `face mood` y, rotation; `mouth mood` y, scaleY, rotation; `matte L/R` y, rotation (invisible eyelid clips); `eye L/R` scale; `pupil L/R` x, y, scale; `brow L/R` y, rotation (origin at the outer tip); blush, sweat, zzz, pallor opacity.
- mouth: the one mouth path vertices and stroke thickness only.
- talking: `head talk` y, rotation; `mouth talk` scale.
- blink: `blink L/R` scaleY.
- spooky: `orb` opacity; `trail` x, y, rotation.
- data binds: `gaze L/R` x, y (gazeX, gazeY); `spook tint` and `trail` opacity (spooky).

## Notes for Android

- Set ViewModel values after the first frame, not before binding.
- Set `mouth` back to 4 when speech ends.
- Keep gaze events sparse; the file eases them.
- The free-plan Rive splash watermark is applied to the published file (see DONE.md).
