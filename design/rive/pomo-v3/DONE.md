# Pomo v3 DONE

Built: `build/pomo_launcher.riv`, 24,674 bytes, `rive . --publish` (local). Contract: `CONTRACT.md` (mood, mouth, talking unchanged; added gazeX, gazeY, spooky, blink trigger; auto blink in the file).

## Checks (run in this folder)
- `rive . --verify`: 0 errors, 0 warnings.
- `rive inspect . --json`: problems = 0.
- `rive . --publish`: 0 errors, 0 warnings. Watermark: YES. The CLI printed "watermarked: ABINJITH TK's Space is on a plan with the Rive splash screen" (free plan). No scripts, so the riv is unsigned and not needed to be.
- `rive . --test`: no tests exist (no scripts).
- Headless capture with `--commands` (build/cmds.txt) driving the ViewModel through data: every mood, every viseme, talking, spooky flicker (two frames), gaze up-right and down-left, blink trigger. All answered ok.

## Screenshots (build/, 400x400 each; contact sheets 1200x600)
- `sheet_moods.png`: mood_0_neutral to mood_6_spooky
- `sheet_visemes.png`: vis_0_AAH to vis_7_THH
- `sheet_misc.png`: talking, spooky_a, spooky_b, gaze_ur, gaze_dl, blink_trigger
- Individual PNGs are local only (build/ is git-ignored); only sheets are force-added.

## What I looked at and fixed
- First render was flat: later paints draw on top in a Shape, so the stack was reversed. Now base first, then core shadow, bounce, key, rim. Feathered fills use fillRule clockwise.
- Leaf tip was clipped at the top: leaf scaled 0.85 to 0.72 and lowered. Headroom at the top is about 11 px at full stretch, tight but not clipped in the captures.
- Spooky tint was muddy: reduced (mood pallor 0.2, bound tint max 0.22).

## Not verified
- Not run in Android or the Rive Kotlin runtime: ViewModel trigger `blink`, converter-eased gaze, and the late-set values after the first frame.
- Mood 6 capture in `sheet_moods.png` landed during an automatic blink, so its eyes look shut there. `spooky_a/b` in `sheet_misc.png` show them open and wide. Not re-captured.
- Motion feel (squash, lag, flicker, 300 ms elastic) checked only as still frames, not as video.
- Legibility at 56 dp not checked on a phone. Nested lid and sclera clipping behaves in the native preview; web runtime not tested.
- Gaze eased by `DataConverterInterpolator` was seen only at its end positions.
