# Pomo launcher Rive contract

File: `design/rive/pomo-launcher/build/pomo_launcher.riv` (built with `rive . --publish`, needs `rive login`).

## Names (locked)

| Thing | Name |
|---|---|
| Artboard | `PomoLauncher` (square, 400x400, bounce headroom, no background fill, transparent) |
| State machine | `State Machine 1` |
| ViewModel | `ViewModel1`, bound to the artboard (auto-bound default instance) |

## ViewModel1 properties

| Property | Type | Values | Default |
|---|---|---|---|
| `mood` | Number | 0 neutral, 1 happy, 2 thinking, 3 listening, 4 sleepy, 5 concerned, 6 spooky | 0 |
| `mouth` | Number | 0 AAH, 1 EEE, 2 FFF, 3 LLL, 4 MMM (rest), 5 OOO, 6 SSS, 7 THH | 4 |
| `talking` | Boolean | true while Pomo speaks and nothing is driving `mouth` | false |

## State machine layers

1. `idle`: looping bounce on `Bounce` (squash and stretch). Face motion is on nested wrappers `face idle` (idle layer only) inside which sits `face mood` (mood layer only), so no two layers key the same property.
2. `mood`: Any State to each mood timeline on `mood == i`, 300 ms, allow exit during transition.
3. `mouth`: Any State to each viseme timeline on `mouth == i`, 100 ms, allow exit during transition. One open mouth path, keyed only by its vertices and stroke thickness.
4. `talking`: `talking == true` plays a simple open/closed loop on the mouth path; `talking == false` returns to rest.

Every mood timeline keys the same property list: `face mood` y, scaleY, rotation; `eye L`/`eye R` lid scaleY, pupil x and y; `brow L`/`brow R` y and rotation; `blush`, `sweat`, `zzz` and `pallor` opacity. Pupils also key scale.

## Notes for Android

- Rest is `mouth = 4`. Set `mouth` back to 4 when speech ends.
- Set ViewModel values after the first frame (after the artboard has advanced once), not before binding, or the defaults overwrite them.
- `talking` is the fallback: while it is true and `mouth` is not being changed, the mouth alternates open and closed. When the host drives `mouth`, keep `talking` false.
- All 7 moods have their own timeline (thinking and listening do not share a look).
- Mood 6 (spooky) is a scared-wide-eye look with a pale tint on the face; it does not recolor the tomato body.
- Pomo reads at 56dp: eyes are about 14 percent of the body width, mouth stroke at least 12 units at rest.
- The talking layer keys only the wrapper node mouth talk (scaleX and scaleY), never the mouth path, so it cannot fight the mouth layer. While 	alking is true the mouth opens and closes on top of whatever viseme is set.
- Moods and visemes are all one-frame hold timelines, blended by the transitions.
