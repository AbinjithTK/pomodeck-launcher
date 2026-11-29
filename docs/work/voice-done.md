# Pomo moods, lip-sync, voice and switches (item D)

Commit: see the sha recorded in the work report (the file cannot hold its own sha). Not pushed.

## What was built

- PomoFace has two backends behind one call. The new face (ViewModel1: mood, mouth, talking, artboard PomoLauncher, State Machine 1) is used automatically when `res/raw/pomo_launcher.riv` exists in the build, found with getIdentifier so the code compiles without it. Otherwise the old `pomo.riv` clips run, with the seven looks mapped onto sleep, wake, done and work.
- Moods: `FaceMoods.pick(mood, asking, listening)` is a pure function. Listening beats thinking (waiting for the model), thinking beats the line's own mood. A new Mood.CONCERNED is used for the warm "can't reach" replies.
- Lip-sync: `PomoSpeaker` (phone TextToSpeech) feeds word ranges from `onRangeStart` to `MouthDriver`, which splits each word into visemes with a letter map and writes the shared `FaceSignal.mouth`. Mouth goes back to 4 on done, error and stop. If a voice reports no ranges, the file's own `talking` loop is used instead. Speak replies is a switch, default off, saved in the meta table.
- Live voice: `VoiceSession` wraps the firebase-ai 18.2.0 Live API. Model id default `gemini-2.5-flash-native-audio-preview-12-2025` (from the Firebase docs), override with `firebase.liveModel` in local.properties. RECORD_AUDIO is asked only when the switch is turned on. The system instruction is `LivePrompt.TEXT`, the persona plus one line about speaking aloud, never usage, notes or goal (unit test checks it). Live voice is not saved, so it is off at every start, and it stops when the launcher leaves the screen.
- Deck, Privacy page, "Pomo switches": Speak replies, Live voice, floating Pomo, Quiet check-ins, each with one plain line on phone versus cloud, plus a line that the answer chip shows the real source.

## Checks

- Unit tests: 181 pass, 0 fail (was 169 before this item; 12 new in FaceTest).
- usage.db: no schema change. Redmi before: user_version 5, 10343 events. After install and launch: user_version 5, 10343 events. No FATAL or AndroidRuntime lines in `logcat -d *:E` after launch; the app process was running and MainActivity was the resumed activity.
- Face backend that ran: none was seen running. The debug APK has only the old pomo.riv, so the old backend is what the phone uses; the new backend code compiled but has never run against a real file.

## NOT verified

- The new face backend (ViewModel binding, first-frame timing, mood and mouth values reaching the file). pomo_launcher.riv does not exist yet.
- Speak replies and the lip-sync on a phone. MIUI blocks adb taps, so no switch was turned on. Whether the phone's voice reports word ranges is unknown.
- Live voice: no real reply was received. The microphone prompt, the connection, the model id and the App Check path on this project were not tried. The mouth follows the output transcript pieces, not the audio level, because the SDK plays the audio itself and exposes no level (noted as a shortcut in VoiceSession.kt). If Live fails, the switch shows a warm line and stays off.
- No emulator check and no screenshot review of the Deck page.
- Mood changes were not seen on screen.
