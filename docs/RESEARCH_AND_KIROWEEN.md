# Research-backed launcher design, and the Kiroween plan

Read 2026-11-29. Sources are linked; findings are paraphrased.

## 1. What the research says
| Finding | Source | What we do with it |
|---|---|---|
| Grayscale phones: about 38 min/day less screen time, mostly less social media and browsing | Holte & Ferraro 2020, [ResearchGate](https://www.researchgate.net/publication/340421051_True_colors_Grayscale_setting_reduces_screen_time_in_college_students) | One-colour glyph icons (already built). This is the evidence for the look, not just taste. |
| Grayscale also raised perceived control and lowered stress; no effect on sleep or productivity | Dekker & Baumgartner 2023, [Mobile Media & Communication](https://journals.sagepub.com/doi/10.1177/20501579231212062) | Claim control and calm, not "better sleep". |
| A 2026 cross-over trial: 28 min/day less with grayscale | [PubMed 42518736](https://pubmed.ncbi.nlm.nih.gov/42518736/) | Same. Effects are modest; say "modest" in the pitch. |
| A short pause before opening a chosen app: users gave up 36% of the time, opened those apps 37% less, 57% less after 6 weeks | Grüning et al., [PNAS 2023](https://www.pnas.org/doi/10.1073/pnas.2213114120) | The ghost "materialise" pause, opt-in, only for apps the user picks. |
| Mild friction worked about 16% better than locking people out | [U. Michigan 2024](https://news.engin.umich.edu/2024/05/managing-screen-time-by-making-phones-slightly-more-annoying-to-use/) | Never block. Slow down, never lock. Fits our "don't make people hate it" rule. |
| Passive nudges cut screen time immediately; active ones worked slower | Zimmermann & Sobolev 2020 | The look does most of the work; Pomo speaks rarely. |

## 2. Design that follows
1. **Monochrome by default** (done): PomoDeck near-black, off-white glyphs, green dock, red Pomo.
2. **Ghost apps** (Kiroween costume with a job):
   - An app unused for 21+ days fades to a ghost in its own spot: outline, 40% opacity, slight drift. Still one tap.
   - Long-press a ghost: Bring back / Lay to rest (opens Android uninstall, user confirms) / Leave it.
   - Pomo, on the phone, writes one line: "Shopping hasn't been opened since October."
   - Data: `UsageStatsManager` (opt-in Usage Access). Without it, ghosts are off and nothing breaks.
3. **Slow-open ("materialise")**, opt-in per app:
   - The user marks apps to slow down (for example the feed). Tapping one makes it materialise from a ghost over about 3 seconds, with Pomo's line and a "Not now" button.
   - Matches the one sec mechanism without locking anything.
4. **Pomo stays quiet**: one line on the home screen, the floating button, the ask box. No nagging.
5. **Hybrid AI (for #BuildHybridAI)**: ghost lines, slow-open lines and ask-box parsing on the phone; plans and weekly review in the cloud. Usage data never leaves the phone.

## 3. Kiroween 2026 eligibility checklist
- [x] New project: started 2026-11-25, after the 30 Oct start.
- [x] Built with Kiro: Kiro Crew (allowed by the rules: "IDE, CLI, Web, and/or Kiro Crew").
- [ ] `/.kiro` at the repo root with real steering, specs and hooks, not in `.gitignore`.
- [ ] Public GitHub repo with an open-source license shown in About.
- [ ] Working app URL or test build (APK in GitHub Releases).
- [ ] Demo video under 3 min on YouTube, no third-party trademarks or copyrighted music.
- [ ] Write-up of how Kiro was used (counts for 20%).
- [ ] Category: **Costume Contest**.
- [ ] Bonus: **Best Ghost of Kiroween Past** (Abin registered and submitted for Kiroween 2025, per Devpost).
- Deadline: Fri 4 Dec 2:00 PM PT = **Sat 5 Dec 3:30 AM IST**.

### Two hackathons, one codebase
- Firebase judges commits up to 1 Dec 3:30 AM IST. Tag `buildhybridai-submission` then.
- Kiroween forbids repo changes after 5 Dec until winners. Ghost work after 1 Dec goes in a separate repo (fork), submitted to Kiroween.
- Both rules allow the same project in more than one hackathon.

## 4. What judges will score, per Kiroween criterion
| Criterion | Our evidence |
|---|---|
| Potential Impact | grayscale and pause studies above; a launcher anyone can install |
| Technological Implementation (Kiro) | steering, specs per feature, hooks (secret scan, build-on-save), MCP (Devpost, Mobbin, Polyfork), Kiro Crew agents |
| Design | dark PomoDeck palette, ghosts that mean something, mockup-to-device evidence |
| Innovation | ghosts as a usage signal; on-device AI that keeps usage private |
| Presentation | 3-min video: before (colour chaos) → after (calm), a ghost appears, materialise pause |
