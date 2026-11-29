# Pomo v3 plan

Goal: Pomo as a fully responsive AI character (tomato ghost). Contract: CONTRACT.md.

Palette: body base D03535, core shadow 7A1030 (rich crimson, never black), key light FF9A86, bounce FF6A55, rim FFE0D8, leaf 05C898 family. No background fill.

Architecture (children listed front to back):
- orb (origin bottom centre, idle squash and stretch, spooky flicker opacity)
  - face idle (idle only: lagging y, x, rotation)
    - head talk (talking only: gentle bob)
      - face mood (mood only): brows, eyes (lid + blink + gaze + pupil), blush, sweat, zzz, mouth mood > mouth talk > mouth path
  - leaf (idle lag), shine, pallor(mood) > spook tint(bound to spooky), body, wisp (idle lag), trail (spooky wobble)
- ground shadow (idle)

Layers: idle, mood (300 ms elastic), mouth (100 ms cubic, early exit), talking, blink (auto loop 9 s with random timing, plus blink trigger), spooky (calm/flicker on spooky > 0.5).

Milestones: M1 body + leaf + shading screenshot; M2 face + eyes; M3 state machine + data binds; M4 all-mood and viseme screenshots; M5 publish + DONE.md.
Risks: clipping nested (matte + sclera), trigger condition keys, feather needs fillRule clockwise.
