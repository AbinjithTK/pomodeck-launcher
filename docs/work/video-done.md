# Demo video v1.4: done

File: `F:\Abin\Buildhybridai\promo\PomoDeck_demo_v14.mp4` (not committed, not pushed).

- Duration 151.6 s (2:31.6). Size 9,697,288 bytes (9.7 MB).
- 1080x2400 portrait, H.264, 30 fps, AAC 48 kHz stereo, integrated loudness -14.5 LUFS, true peak about -1.5 dBFS (measured with ffmpeg ebur128).
- Voice-over: neural voice en-US-JennyNeural via edge-tts, rate -4 percent. No music.
- Captions burned in with the app's own font (Mona Sans), card titles in Instrument Serif and JetBrains Mono, all from `android/app/src/main/res/font`. Short 0.3 s crossfades between scenes only.
- Footage: real adb screenrecord captures on my own emulator (copy of AVD qa_pomo, port 5592, -gpu host, read-only so nothing was saved), debug APK of local HEAD c2e7406 (versionName 1.4) installed with install -r.

## Scenes (start time in the final video)

| Start | Scene | Source |
|---|---|---|
| 0:00 | The one-person problem, one line (title card) | generated card |
| 0:10 | Home, one-colour glyphs, Pomo at the edge | emulator home |
| 0:25 | Typed ask, "Send just this question?", Send, cloud answer with the cloud chip | capture at 03:35 |
| 0:44 | Airplane mode: timer read by the phone parser, harder question, warm offline line "I can't reach my helper right now", chip on phone | capture 03:36 to 03:37 |
| 1:00 | Working on a goal: cloud plan, plan in the Deck, phone-only next step (focus card, chip on phone), one sentence on why a model is needed | captures 03:38 to 03:48 |
| **1:23.8 to 1:35.8** | **ON-DEVICE ANSWER SLOT (12 s placeholder)** | generated card |
| 1:35 | Side panel over another app, focus card, Start 25 min | capture 03:48 |
| 1:47 | App limit and the pause screen with Open anyway | capture 03:42 and 03:46 |
| 1:57 | Ghost haunt | capture 03:50 |
| 2:09 | Privacy page, stored counts, Delete everything dialog | captures 03:52 and 03:53 |
| 2:23 | Close card with github.com/AbinjithTK/pomodeck-launcher | generated card |

## On-device slot (replace this)

Starts at about 83.8 s and runs 12.0 s (to about 95.8 s, minus the 0.3 s crossfades). It is a card titled "On-device answer" saying the clip will be recorded on a device with the local model. Its voice-over line is "Next, an answer from the local model. It will be recorded on a device that has it." (6.4 s, starts at 84.2 s). Nothing in the video claims an on-device answer. To replace it: record the on-device clip (about 12 s, 1080x2400, chip showing on-device) and swap it for scene file `promo/tmp/s5.mp4`, then rerun `promo/tmp/asm.ps1`. Scene order is in that script.

## Cloud check after the key restriction

The conductor's note arrived mid-task, so I do not know the exact time of the restriction. The in-app cloud answers worked on the emulator at: 03:35 (typed ask, answer "Want to set a timer for just five minutes...", chip cloud), 03:39 (Working on goal plan, chip cloud, 3-day plan visible in the Deck at 03:41), and 03:34 (a search answer, chip cloud). I did not re-test after 03:41. If the restriction was applied before 03:35 the cloud still worked; I cannot say that from the app alone.

## Script (voice-over text)

- **s1**: Some people open the same one or two apps far more than they mean to. They want to open them less. They do not want to be locked out.
- **s2**: This is PomoDeck Launcher. A normal Android home screen. Your apps stay where you put them, drawn in one colour so nothing shouts. Pomo, the small tomato at the edge, is the helper.
- **s3**: Type a question, and Pomo tries the phone first. If the phone cannot answer, Pomo asks: send just this question? Nothing goes to the cloud until you tap Send. The answer comes back with a small chip that says where it was made. Here, the cloud.
- **s4**: file 's4a.mp4'
file 's4b.mp4'
file 's4c.mp4'
- **s6**: file 's6a.mp4'
file 's6b.mp4'
file 's6c.mp4'
file 's6e.mp4'
file 's6d.mp4'
- **s5**: Next, an answer from the local model. It will be recorded on a device that has it.
- **s7**: Over any other app, a small side panel shows one card. Here is today's block from the plan, with Start twenty five minutes. It never blocks what you are doing.
- **s8**: file 's8a.mp4'
file 's8b.mp4'
- **s9**: An app you want to open less can be haunted. It slips away from your finger, turns into a ghost, and stays one tap away. Nothing is hidden for good.
- **s10**: file 's10a.mp4'
file 's10b.mp4'
file 's10c.mp4'
- **s11**: PomoDeck Launcher. Open source, on GitHub: AbinjithTK slash pomodeck launcher.

## Not checked

- Audio was not listened to. Only duration, codec and loudness were measured. Voice and captions line up by construction (each line starts 0.4 s into its scene) but I did not hear it.
- Caption timing inside scenes follows my estimate of the capture times; I looked at 8 plus 12 frames, not every second. Caption wording is plain, no em dashes.
- The home screen and some scenes show the OS apps' names (Gmail, Play Store, Google, YouTube, Chrome, Drive, Maps, Photos) and their stock icons on the emulator, plus the Contacts app behind the side panel. They are unavoidable on a home screen. Neutral names were used in the limit and haunt scenes (Files, Contacts). No logos or brand names are in narration or captions.
- The limit scene shows a limit of 1 minute (set to 1 so the pause screen could be triggered on a fresh emulator); the narration says "a small daily limit".
- The "search" cloud path was not used. One ask ("Why is the sky blue?") made the cloud call a search and opened a web page on the emulator; I discarded that clip and used a plain question instead. Worth a look by the conductor (known unverified path from release-v14-done.md).
- The 12 s on-device slot is a placeholder, so the video as it stands shows no on-device answer.
- Emulator was closed at the end (read-only copy, nothing saved). Intermediates are in `promo/tmp/` (git status shows promo untracked; do not add the MP4).
