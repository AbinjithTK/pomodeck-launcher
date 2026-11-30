# Submission audit: done

Item it_6e1a87cb. Commit ed47cdb on local main (not pushed): `docs/submission/buildhybridai.md` and `docs/submission/devpost-form.md`, by explicit path. No android/ code touched. `submit_project` was not called.

Live rules, criteria and required questions were read with the Devpost MCP (slug `firebasehybridaihackathon`; the slug `buildhybridai` gives "Hackathon not found"). The four criteria are Technological Implementation, Design, Potential Impact, Quality of the Idea (scale 5). `docs/work/release-v16-done.md` does not exist yet, so only v1.5 features are claimed, plus the opt-in usage summary (see "Confirm" below).

## Issues found and fixed

1. Live Devpost description claimed "Notification summary". No such feature exists in code. Removed.
2. It claimed "A store of ready connections: weather, exchange rates, public holidays". No such catalog exists. Removed. Connections are described as "a web service you connect".
3. It said a haunted app opens on "Tap again". The real behaviour is three quick taps. Fixed.
4. "Over 650 unit tests" was not true of v1.5 (625). Now "Over 600" (true for v1.5 and later).
5. Unverified claims removed: hide the clock, time sinks never suggested, long-press shows why an app is in the row, "Airplane mode does not break anything".
6. "Widgets you make by talking... put it on your home screen" described the v1.6 chat card. Rewritten as Widget Studio (draw a box, describe, exact words and Send, runs with no model), which is in v1.5.
7. Privacy wording. `buildhybridai.md` said "nothing leaves the phone" and "never leave the phone". Now: usage stays on the phone, with one exception, the usage summary switch (off by default, "See what is sent" shows the text). Widget request text added to the "goes to the cloud" list.
8. Jargon and brands: "A2UI" removed; "Built with Kiro" sentence removed from prose. Firebase, Gemini and Chrome stay (required by the rules).
9. Stale numbers: "245 unit tests" and "APK (version 1.4)" fixed. Line numbers in the main-requirement answer removed (they were wrong after later commits).
10. v1.5 features missing from the writeup (first-run setup, usage pages, Widget Studio) added to `buildhybridai.md`.
11. Tagline "knows your habits" replaced with the plainer story tagline.
12. No em dashes or arrows in either file (counted). No bugs or abandoned work mentioned.

## Live Devpost project: UPDATED

`update_project` on pomodeck-launcher, now version 4. Fields saved: tagline, description, built_with, links (repo, releases/latest). Video URL is still empty. The final description text is in `docs/submission/devpost-form.md`, section "Project fields".

Tagline: A calm home screen that helps you open the apps you choose less, without locking you out

Built with: kotlin, jetpack-compose, firebase-ai-logic, gemini, gemini-nano, firebase-app-check, firebase-remote-config, android, workmanager, sqlite, javascript, chrome

## Required custom question ids, answers ready

Full text for each is in `docs/submission/devpost-form.md`.

| id | question | answer |
|---|---|---|
| 29971 | Submitter type | Individual |
| 29972 | Country | India |
| 29973 | Organization name (required) | N/A |
| 29974 | Start date | 11-29-26 |
| 29975 | New or existing | "New.  This project did not existing before Nov 11, 2026" (two spaces, typo is the option text) |
| 29976 | If existed before | leave empty |
| 29977 | Platforms | Android, Web (Chrome) |
| 29981 | Main technology requirement (required) | text in devpost-form.md |
| 29978 | Demo URL (optional) | https://github.com/AbinjithTK/pomodeck-launcher/releases/latest |
| 29980 | Testing instructions | text in devpost-form.md |
| 29979 | License URL (required) | https://github.com/AbinjithTK/pomodeck-launcher/blob/submission/LICENSE |
| 29982, 29983, 29984 | Eligibility checkboxes | owner ticks |

## Needs the video link

- Devpost video field (empty). Public YouTube, 3 minutes or less, English.
- `[VIDEO LINK HERE]` in `README.md` (line 10) and `docs/submission/buildhybridai.md` (line 4). README was not in my scope, not edited.

## Confirm before submitting

- Push first. The public `submission` branch is v1.4 (c2e7406); the 29981 answer and the description name widget specs, usage-only prompt types, Widget Studio and first-run setup, which are not there. The links in 29981 point at that branch.
- Latest release is v1.4 today (v1.5 is a pre-release). The text says "latest release", so the v1.6 release must be marked Latest and the APK must be the build described.
- Opt-in usage summary (commit 71acca5) is on main after v1.5, so it is in a v1.6 build but not the v1.5 pre-release. The privacy wording mentions it. If the v1.6 release note does not include it, delete the exception sentence in the description, the 'What stays on your phone' paragraph, and the summary bullet in `buildhybridai.md`.
- If v1.6 renames Deck to Settings (S2 did for the quick button), change "Deck, then Privacy" in the testing steps in README, `buildhybridai.md` and 29980.
- Test count: say "over 600"; v1.6 work reached 755 on main, v1.5 had 625.
- Nothing was run on a device. Claims were checked against code at v1.5 (fd6a50f) and the done notes only.
