# PomoDeck Launcher v1.5 demo: voice-over script

Target: one video of at most 2:55 (limit is 3:00, so 5 s of margin). English, portrait capture, one voice.
Sources read: `.kiro/steering/product.md`, `docs/judge/round-3.md`, `docs/submission/buildhybridai.md`, `docs/work/video-done.md`, the v1.5 done notes, `docs/design/v15-live-ai.md`. Docs only. No app code, build, commit or device was touched.

## 0. Read this first

**Story thread.** One real person with one app they open more than they mean to. They set it up, set a small limit on that app, meet the pause screen, and the usage page shows one real number. The person and the number must come from a real phone (the owner's, or a volunteer who agrees). No invented user, no quote. Slot `[REAL NUMBER]` in scene 11 is filled from the Usage page of that phone. If no real before and after exists, use the fallback line, which makes no number claim.

**Truth rules for every line.**
- The video must show the on-device answer only if a real clip exists. The only on-device slot is scene 6 (marked `OWNER SLOT`). Until the owner records it on a phone with the local model, the slot line says so plainly (same approach as the v1.4 video). No other scene claims an on-device answer.
- On the two test phones there is no local model. So live Pomo lines on screen show the chip `facts` or `cloud` (greeting only). The script never says a model on the phone wrote a line unless a clip shows the `on phone` chip.
- Option (c) (the opt-in usage summary switch and "See what is sent") was still being built when this was written. Scenes 7 and 12 have an `[IF SHIPPED]` line and an `[IF NOT SHIPPED]` line. Pick one before recording. Do not film scene 7 until it exists on screen.
- Product rules: no brand names or logos in voice or captions (the stock app names on an emulator home, such as the OS apps, stay out of close-ups; use Files, Contacts, Clock and Notes style apps in shots). No em dashes, no arrows. Plain words.
- The v1.5 release is a pre-release on branch `v1.5`. `submission` is still v1.4. Check what is public before the video says "get it on GitHub".
- Unverified on a real screen, so shoot it fresh and look before you trust it: Pomo speaking sway and typing look (M1), landing squash and bank of the ghost (H4), the release (R8) build, the real OS permission dialogs.

## 1. The script, scene by scene

Timestamps are the planned start of each scene. Read time is words divided by 2.5 words a second (150 a minute). The voice ends before each scene's slot does, so the picture can hold for a beat.

| # | Time | On screen (shot list to capture) | Voice line | Caption | Criterion |
|---|---|---|---|---|---|
| 1 | 0:00 to 0:09 | Hand holding a phone, thumb opens the same app twice in a row (use the Contacts or Notes app, no logos). Cut to the PomoDeck home, calm, one colour icons. | Some of us open the same app again and again, more than we mean to. We want to open it less, not be locked out. | Open it less. Not locked out. | Impact, Idea |
| 2 | 0:09 to 0:30 | Onboarding on a fresh install. Screen 2: type a name into the field, Pomo reacts. Screen 3: tap goal tiles, Pomo's face follows the last tile. Screen 4: the Look chips change the live mini home. Screen 7: touch the ringed icon, it runs to the corner and a neighbour moves, "Told you." Screen 9: rows tick, Pomo hops, icons rise with a glow, "Open my home". Show the progress dots being tapped, no timer. | This is PomoDeck Launcher, a normal home screen. Name your helper. Pick what you want help with. Choose a look, and the home changes as you go. A short chase shows what a haunted app does. Every permission has a Not now. | Name it. Choose. Tap through. | Design, Idea |
| 3 | 0:30 to 0:40 | The finished home: tiles with names, big clock, Pomo breathing at the edge. Swipe up: search opens. Long press an app, tap More, show Hide and App info. | Your apps stay where you put them, drawn in one colour so nothing shouts. Long press for shortcuts, or to hide an app. A hidden app always has a way back. | One colour. Swipe up. Always a way back. | Design |
| 4 | 0:40 to 0:54 | Open Usage: Today (hour strip, top apps), then 7 days (bars with the dashed average), tap a day. Cut to Pomo's bubble with a line carrying a real number and the chip `facts` (or `on phone` only if a real clip exists). | Usage pages read your real numbers on the phone: today, the week, late nights, repeat opens. The chip says where each of Pomo's lines came from. | Real numbers. Read on the phone. | Tech, Impact |
| 5 | 0:54 to 1:12 | Ask box: type a plain question. Show "Send just this question?", tap Send. The answer arrives with the blue `cloud` chip. Then switch on airplane mode and type a timer command: the offline parser sets it, chip `on phone`, instant. | Ask anything. Pomo tries the phone first. With no local model, it asks: send just this question? Nothing leaves until you tap Send. The chip shows the real source. A timer works offline. | Phone first. You choose Send. | Tech, Idea |
| 6 | 1:12 to 1:22 | OWNER SLOT. Screen recording on a phone that has the local model: an ask answered with the green `on phone` chip. If this clip does not exist, hold a still card instead. | Here is the same ask on a phone with the local model. It is answered on the phone, no cloud. `[REPLACE: if no clip exists, say: The on-device clip is recorded on a phone that has the model. This phone has none.]` | Same ask. Answered on the phone. | Tech |
| 7 | 1:22 to 1:34 | `[IF SHIPPED]` Deck, Privacy: the switch for usage summary is off. Turn it on, tap See what is sent: the exact short text shows. Turn it off again. `[IF NOT SHIPPED]` Deck, Privacy page with the plain list of what stays on the phone. | `[IF SHIPPED]` One switch, off by default, lets Pomo send a short usage summary to the cloud. See what is sent shows the exact text. Turn it off any time. `[IF NOT SHIPPED]` Your usage, notes and chats stay on the phone. Only a question you choose to send, or a goal, ever goes to the cloud. | You see the text first. Off by default. | Tech, Impact |
| 8 | 1:34 to 1:44 | Tap Pomo over another app: the bubble quick chat opens with a card. Show the side panel with the focus card and Start 25 minutes, then swipe it closed. | Tap Pomo over any app for a quick chat, or a side panel with one card, like a 25 minute round. Swipe it away and you are back. | Quick chat. Side panel. | Design |
| 9 | 1:44 to 2:16 | Widget Studio. Edit home, tap Add a widget, draw a box on the grid (shows "3 x 3"). Pick a frame. Type an idea, show the consent sheet with the exact text, tap Send, show "Pomo is making it", then "Ready. Tap to see it", the `cloud` chip, Place it. Then a widget from an API connection: Connections, Test shows "Worked", the widget shows a real number. Then a server connection: tap Refresh, the confirm card shows the tool and its arguments, tap Run it. | Widget Studio lets you build your own. Draw a box. Describe what you want. The cloud builds it, but first you see the exact words it will get. Keys stay sealed on the phone. Connect a tool server, and every action asks you first. | Draw. Describe. You approve every send. | Tech, Idea, Design |
| 10 | 2:16 to 2:28 | Long press an app, Haunt it. Tap it once: the real icon runs in an arc past neighbours, they step aside, it pauses, slips into a gap as a ghost. Three quick taps open it. Animations-off setting shown for one second if captured. | An app you want to open less can be haunted. Tap it and the icon runs off, neighbours step aside, and it hides as a ghost. Three quick taps open it. | Haunted. Three taps opens it. | Idea, Design |
| 11 | 2:28 to 2:42 | Set a limit by chat ("limit Notes to 20 min", Confirm card). Later: tap the app, the pause screen shows "Notes, 31 min today" and a large Open anyway. Tap Open anyway, it opens. Then Usage, App page, 7 bars with the real before and after. | Set a limit in chat and confirm it. When the time is used, a calm pause appears, with a big Open anyway. This week, this person opened it `[REAL NUMBER]` fewer times a day. `[FALLBACK if no real number: The week view shows how it is going.]` | Pause. Open anyway. One real number. | Impact |
| 12 | 2:42 to 2:53 | Pomo breathing, leaning toward the finger as it is dragged, settling with no bounce. Deck, Privacy: stored counts, Delete everything dialog, confirm. Close card: repo URL. | Pomo breathes, follows your finger and settles. Everything lives on the phone, and one button deletes it all. PomoDeck Launcher, open source on GitHub. | Calm. Yours. Delete everything. | Design, Impact |

## 2. Word count and read time

Counted by script from the voice column above (365 words; scene 6 counts the clip version, scenes 7 and 11 count the first variant listed, the bracketed switch text is excluded, `[REAL NUMBER]` counts as one word). Read time uses 150 words a minute (2.5 words a second).

| Scene | Words | Seconds |
|---|---|---|
| 1 | 25 | 10 |
| 2 | 42 | 16.8 |
| 3 | 31 | 12.4 |
| 4 | 26 | 10.4 |
| 5 | 33 | 13.2 |
| 6 | 20 | 8 |
| 7 | 28 | 11.2 |
| 8 | 28 | 11.2 |
| 9 | 44 | 17.6 |
| 10 | 31 | 12.4 |
| 11 | 33 | 13.2 |
| 12 | 24 | 9.6 |
| Total | 365 | 146 |

- Speech: about 146 s (2:26). With 11 gaps of about 0.5 s between scenes, about 152 s (2:32).
- Limit: 2:55 is 175 s. Margin is about 23 s. The scene start times in section 1 end at 2:53, so each scene has a little air where the picture holds after the voice line. Keep the final export under 175 s.
- If scene 6 uses the no clip line (adds about 17 words) and scene 11 uses the fallback line (swaps 10 words for 11), the total is about 383 words, 153 s, still under the limit.
- If the voice runs slower than 150 words a minute, 365 words still fits down to about 125 words a minute (175 s).
- Measure the real audio and the final export with ffprobe. These figures are an estimate from the text, not from a recording.
## 3. Criteria

Scores are for this video plus the current app (v1.5 pre-release), half points, from `docs/judge/round-3.md` and the v1.5 done notes. The last round gave 4.0, 4.0, 3.5, 3.5 with a video.

### 3.1 Technological Implementation: 4.0 (4.5 with the real on-device clip)

How the script earns it: scenes 4, 5, 6, 7, 9. It shows the lane order (plain code, then the phone model, then the cloud) and a chip read from the SDK's real inference source. It shows per-ask consent, a cloud call that fails soft offline, a widget built through a consent sheet, a key sealed in the phone's secure store, and a tool server confirm card. Live lines cite real numbers from the phone and carry a made-up-number check (documented in `live-ai-done.md`).

What would still raise it:
1. The `on phone` chip answering on Android. This is the largest gap and the only item that moves 4.0 to 4.5. It needs a phone with the local model (scene 6 slot).
2. Flip a Remote Config value on camera (for example turn cloud jobs off) and show the "Send just this question?" path disappear. The template currently equals the code defaults, so a judge sees no effect.
3. Run the R8 release APK once on a real phone. v1.5 release was built and signature checked but never run (`release-v15-done.md`).
4. A mutating tool through the live cloud on the Redmi, and a server that sends a session id, were covered by fake transport tests only.

### 3.2 Design: 4.0

How the script earns it: scenes 2, 3, 8, 10, 12. Onboarding with progress dots as navigation, a Not now before every permission, and no timer. Calm one colour home. Quick chat and side panel that close with a swipe. A haunt flight that steps neighbours aside. A pause screen with Open anyway. Reduced motion respected (flight branch not entered when animations are off).

What would still raise it:
1. Film on the real phone. Most v1.5 work was seen on the emulator only, and MIUI blocks scripted taps on the Redmi. A hand-filmed pass proves it works with real touch.
2. Verify on screen what the done notes list as "not checked": Pomo's speaking sway, press and long press reactions, landing squash of the ghost (hidden behind the bubble in the emulator recording), animations off at runtime, font scale and 200 percent text.
3. An independent QA round on the installed release build of v1.5. Round 12 minors m8 (haunted app changes slot) is an owner call that conflicts with "never move apps on its own" and should be decided and wired into the shot.
4. A mouth on Pomo. The original face has none, so read-aloud has no lip movement. The script avoids claiming one.

### 3.3 Potential Impact: 3.5 (4.0 with one real number)

How the script earns it: scenes 1, 4, 7, 11, 12. One person, one app, a real limit, a pause that still lets them in, and a number from their own usage page. Privacy is shown as a feature: stored counts, a deletable store, and a switch the person controls.

What would still raise it:
1. The real number. The Redmi holds more than 12,000 usage events and the story still uses none of it. A before and after from one chosen app, from the phone's own pages, is the single best lift (0.5). If it is not honest or does not exist, use the fallback line and keep 3.5.
2. Name the person's problem more narrowly than "some of us". One concrete app and one concrete habit, said once, in their own words if they agree to be filmed. No actor.
3. Say the cost of trying it (set as home, Usage access is optional) in one clause. Scene 2 already shows Not now on every permission.
4. Do not claim the benefit comes from the model. It comes from the pause and the one colour icons, with research behind them. The AI helps with wording and plans.

### 3.4 Quality of the Idea: 3.5 (4.0 with scenes 5, 6 and 9 landing)

How the script earns it: scenes 5, 6, 7, 9, 10. The idea is sorting every job by how private its data is: usage-derived wording only on the phone, long plans in the cloud, the person's say before anything is sent. Widget Studio adds a second idea: a home screen you describe into existence, with the person approving every outbound word.

What would still raise it:
1. One moment where the model does something code could not, on screen, with the chip visible. The best candidate is a cloud-built widget that the person then uses. Scene 9 covers this; make sure the finished widget is used, not just placed.
2. Say less about ghosts and grayscale, which are not AI, and more about the routing. The haunt scene is short on purpose.
3. If option (c) ships, scene 7 becomes the clearest picture of the idea: a switch, the exact text, and the person decides. If it does not ship, scene 7 reverts to the plain privacy list and the idea score stays at 3.5.

## 4. Capture checklist (in shoot order)

1. Fresh install of the v1.5 APK on a phone, or on the emulator with a read-only copy, for scene 2. Use the real onboarding, tap the dots.
2. Home and launcher basics: scene 3 (verified on emulator).
3. Usage pages: scene 4. Use a phone with a few days of real usage, so the 7 day bars have shape.
4. Ask, Send, cloud chip, then airplane mode and a timer: scene 5. Use a plain question. Do not use a question that runs a search (a search clip in v1.4 opened a web page and was dropped).
5. OWNER SLOT: scene 6, on a phone with the local model.
6. Scene 7 only if option (c) is on screen.
7. Quick chat and side panel: scene 8.
8. Widget Studio: scene 9. Use a public keyless service for the API connection. Use a public keyless tool server for the confirm card. Do not show any key on screen.
9. Haunt: scene 10. Record at 60 fps if possible so the arc is visible.
10. Limit and pause: scene 11. Use a one minute limit only to trigger it, and say "a small limit" in the voice. Do not claim it is a real daily habit.
11. Pomo drag, Privacy, Delete everything: scene 12.

Length guard: export, then run `ffprobe` on the file. It must read under 175 s. Upload as public, not unlisted, and paste the link into `README.md`, `docs/submission/buildhybridai.md` and the Devpost form.

## 5. Not checked

- The script was not recorded or timed with a real voice. Word counts are from the text above, at 150 words a minute.
- Option (c) was not read as built. The two variants for scenes 7 and 12 are written without seeing the final copy of "See what is sent". Adjust the wording to the real screen.
- No screenshots, clips or devices were used. Shot descriptions come from the done notes, not from watching the app.
- The word counts in section 2 were counted by hand from the voice lines, not by a tool. Recount the final cut with a tool.
