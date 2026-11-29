# Submission round 1: done note

Judge changes 2, 3, 7, 9 and 10 from `docs/judge/round-1.md`. Nothing under `android/` was touched.

## What changed

- `docs/submission/buildhybridai.md`: tagline and short description now lead with one person and one outcome (someone who opens one or two apps too often, the pause screen with Open anyway, the 7-day view). New "Who it helps", "What needs a model and why", "Built since Nov 11 and what existed before" (first commit is 2026-11-29, nothing pre-existed in the repo), "Form answers" (organization N/A, start date, new, Android and Web/Chrome, HybridAi.kt line references) and "Testing instructions" (6 steps). The video line is still `[VIDEO LINK HERE]`.
- `README.md`: new opening line, screenshots table, "Where Firebase AI Logic is used" table with file:line links, testing instructions, video placeholder.
- `docs/img/`: 3 screenshots, each 540x1200: `home.png` (from F:\DevCache\shots\home1.png), `chat.png` (d4.png), `ghost-apps.png` (docs/work/limits/p1.png). All show the launcher in front. I did not use the pause-screen capture because the only ones found show another app in front.
- `git mv` of `HACKATHON_BRIEF.md`, `RESEARCH_AND_KIROWEEN.md`, `AGENT_DESIGN.md` into `docs/`. Fixed the one link in `docs/submission/kiroween.md`. Older notes in docs/work and docs/review still name the old root paths (history, left alone).
- `.gitignore`: added `android/*.err` and `/HomeViewModel.kt`. `secrets/`, `local.properties` and `web/nano/config.js` were already ignored (checked with git check-ignore).

## Strays found, not deleted, not committed

- `HomeViewModel.kt` at the repo root (untracked, now ignored).
- `android/a7.err` and `android/t7.err` (untracked, now ignored).
- `secrets/` (ignored).
- Untracked `mockups/assets/MonaSans.ttf`, `mockups/assets/pomo.riv`, `mockups/v2-r1.png`, `mockups/v2-r2.png`, and many untracked docs under docs/work, docs/judge, docs/research, docs/review. Not mine, not staged.
- The other chat's uncommitted android/ edits were left alone.

## Not verified

- Testing steps 3 to 6 were not run on a device by me. Step 6 follows the emulator run in `docs/work/limits-done.md`.
- The live Devpost rules were not re-read.

## Commit and push

See the section appended below after the commit.


Commit: deefa18 on local `main`, 10 paths staged by explicit name.
Pushed: no. The current branch is `main` and it has no upstream, so it does not track `submission`. Run `git push origin HEAD:submission` as AbinjithTK once the owner agrees main should go there. The working tree also holds the other chat's uncommitted android/ edits, which this commit does not include.
