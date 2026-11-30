# PomoDeck demo v16: done

- Path: F:\Abin\Buildhybridai\promo\PomoDeck_demo_v16.mp4
- Length: 172.52 s (2:52.5, under 2:55). Size: 22871685 bytes (about 22 MB). 1920x1080, 30 fps, H.264 + AAC 192k.
- Loudness: about -14.5 LUFS integrated (ffmpeg ebur128 on the final MP4).
- Voice: the owner's WAV only, unedited. Music: generated locally with ffmpeg (sine pad chords with tremolo and echo, no download, no licence), ducked under the voice with sidechain compression. Whoosh at each scene change: ffmpeg pink noise, filtered. No generated images or video.
- Build captured: v1.7 (release\PomoDeckLauncher-1.7.apk) on emulator-5640 for home, Pomo why card, offline timer, ask card, notification summary consent, widget, limit card, pause screen. The haunt clip (scene 7 below) is from the earlier v1.6 build on another emulator (fallback). Settings (list, Widgets and connections, Privacy and data), the Connections page with the store link, and the Pomo long-press quick menu were recorded at 01:08 to 01:13 from release\PomoDeckLauncher-1.7.apk (versionName 1.7, same hash as 1.7-final.apk) on emulator-5640, restarted on the Medium_Phone AVD read-only. emulator-5640 dropped off adb at about 01:14, so the store list itself was not captured.
- Layout: 16:9 stage (#040507), phone recording in a frame at native aspect (no stretch), kinetic captions and feature titles on the right, zoom close-ups on the confirm card, chip and pause screen. Built in Remotion (frame-driven), project F:\Abin\video-studio, composition PomoDeckV16.

## Scenes (voice time)
1. 0:00 to 0:10.7 the problem, home screen
2. 0:10.7 to 0:20.5 normal home screen, zoom
3. 0:20.5 to 0:28.9 Pomo quick menu (hold Pomo, v1.7)
3b. 0:28.9 to 0:36.6 why card on long press
4. 0:36.6 to 0:45 works offline (timer)
5. 0:45 to 0:50.5 chip (on phone, as captured)
6. 0:50.5 to 0:57.4 read on the phone, asks first
7. 0:57.4 to 1:09.6 haunted app (v1.6 clip)
8. 1:09.6 to 1:13 daily limit confirm card
9. 1:13 to 1:17 pause screen with Open anyway
10. 1:17 to 1:28 notification summary consent sheet (v1.7)
11. 1:28 to 1:45 widget (Glasses counter)
12. 1:49 to 1:54 Connections page with the store link (v1.7), then cards you confirm and airplane mode (stand-in shots)
13. 2:06 to 2:28 under the hood over Settings and Privacy and data (v1.7), then 2:28 to 2:49 stand-in shots
14. 2:49 to 2:52.5 close

## Not checked / gaps (honest)
- I did not listen to the audio. I checked the length and loudness with tools only. Voice and captions sync was checked on stills at about 12 time points, not by playing the video.
- No cloud answer and no blue cloud chip were captured: App Check debug token rejected on the emulator. The video shows only the on-phone chip and the Send-just-this-question card. The caption in scene 5 talks about phone or cloud as the voice says.
- Not recorded: the store list itself, a guide page or Try button, the removable clock. The Connections zoom at 1:51 cuts off the left edge of the link text. Parts of scenes 12 and 13 use stand-in shots of other real recordings, so the picture there does not match the voice line. The voice says store and cards while the phone shows a limit confirm card and the home.
- The notification summary clip ends on the consent sheet. The toggle was not turned on.
- Scene 7 is v1.6, scene boundaries show one blank frame at 1:13.
- Frames inspected from the final MP4: 5, 16, 28, 41, 48, 63, 75, 82, 95, 116, 132, 171 s (first render) and 48, 73, 76, 115, 131 s (final render).
- Final render frames inspected: 22, 25, 110, 111, 113, 130, 142 s. Peak memory: the first concurrency-4 render failed with a memory allocation error, so the final render used concurrency 2.
