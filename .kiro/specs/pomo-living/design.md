# Living Pomo: design

- `overlay/`: `PomoOverlayService` (foreground service, only while the switch is on), `OverlayMath` (snap, tuck, spring, opt-in state), `OverlayControl` (permission step and restart on home shown).
- `PomoFace` has two backends behind one call. The new face (mood, mouth, talking inputs) is used when `res/raw/pomo_launcher.riv` exists in the build, found by name at run time. Otherwise the existing face clips run and the seven looks map onto them. v1.1 ships without the new file, so it uses the existing face.
- `FaceMoods.pick` is a pure function: listening beats thinking, thinking beats the line's own mood.
- `PomoSpeaker` (phone TextToSpeech) feeds word positions to `MouthDriver`, which turns words into mouth shapes. A voice that reports no word positions falls back to a simple talking loop.
- `VoiceSession` wraps the Firebase AI Logic Live API. The system line carries the persona only (`LivePrompt`, unit tested). Not saved, so off at every start; stops when the launcher leaves the screen.
- `data/CheckIns.kt`: WorkManager periodic job every 3 hours, battery not low. Gate: switch on, Usage Access on, under the daily cap. Time-waste rules in `domain/TimeWaste.kt`. Lines wait in a queue of 3 for 24 hours and are said when home is shown.
- Deck Privacy page: "Pomo switches" holds Speak replies, Live voice, Floating Pomo and Quiet check-ins.