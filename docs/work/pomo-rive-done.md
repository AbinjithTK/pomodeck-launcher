# Pomo launcher Rive: done

Result: `design/rive/pomo-launcher/build/pomo_launcher.riv` exists (19856 bytes), built 2026-11-29 20:12 with `rive . --publish` (local only) after the owner signed in (`rive whoami`: abinjitht). No push, pull or web publish.

Publish output: `no scripts to sign, writing unsigned riv` (correct, the file has no scripts), `published build/pomo_launcher.riv (19856 bytes, 0 errors, 0 warnings)`.

Warning from the CLI: the workspace is on a plan with the Rive splash screen, so the file is watermarked. Not checked how the watermark shows on Android at 56dp. If it shows, the fix is a paid plan or a workspace without the splash, then publish again.
## What was built
- `design/rive/pomo-launcher/scene.rml` and `rive.yaml`. Artboard `PomoLauncher` 400x400, no background fill, state machine `State Machine 1`, `ViewModel1` (mood 0, mouth 4, talking false) bound to the artboard.
- Layers: idle (bounce, leaf sway, blink, face lag on `face idle`), mood (7 timelines, Any State on mood == i, 300 ms elastic, early exit allowed), mouth (8 visemes, Any State on mouth == i, 100 ms cubic 0.04/0/0.08/1, early exit allowed, one path keyed only by vertices and thickness), talking (keys only the wrapper `mouth talk` scale, so it cannot fight the mouth layer).
- All 7 moods are distinct (thinking and listening are not shared). Every mood keys the same 11 objects.
- Pomo look kept: red tomato, green calyx. Eyes changed to white with dark pupils so they read at 56dp.
- Contract: `docs/work/rive-contract.md` (written first, updated at the end for the final key list).

## Gate output
- `rive . --verify`: 0 errors, 0 warnings (exit 1 only because of the not-signed-in notice, no .riv saved).
- `rive inspect . --json`: problems = 0.
- `--data-dump`: mood 0, mouth 4, talking false at start.
- `--commands` run: set mood 1 to 6, mouth 0 to 7 and talking true, each followed by a screenshot. No errors.
- No `--test` run (no scripts, no tests in the project).

## Screenshots (400x400 each; sheets are 800x400)
- `design/rive/pomo-launcher/build/sheet_moods.png`: neutral, happy, thinking, listening, sleepy, concerned, spooky, talking.
- `design/rive/pomo-launcher/build/sheet_mouths.png`: AAH, EEE, FFF, LLL, MMM, OOO, SSS, THH.
- Single frames: `build/s_*.png`. I looked at both sheets. All 7 moods and 8 mouths read as different.

## Not checked
- The .riv itself (needs login), and anything on a device or in the Android runtime: setting ViewModel values from Kotlin, first-frame timing, 56dp legibility on the phone (judged only from 200px thumbnails).
- Transition feel (elastic mood blend, 100 ms mouth) was not watched live, only still frames after 40 frames.
- The feathered inner shading on the body is barely visible, the tomato looks flat red. Not tuned.
- Talking loop in motion, and changing mood while talking.
- In the talk screenshot a blink was caught mid-frame, so the eyes look squashed there.
- Brief pointed at `pomotroid\design\rive\pomo` under Buildhybridai, which does not exist. I used the real source at `F:\Abin\Logitech\Actions Plugin\pomotroid\design\rive\pomo` only as a look reference (calyx shape and colours); nothing was copied or changed there.
