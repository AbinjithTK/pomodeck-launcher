# Product design skills for the project agents

Written 2026-11-30 for work item it_70992da2. No android/ code touched, nothing pushed.

## Installed

Command, from `F:\Abin\Buildhybridai`, with `npm_config_cache=F:\DevCache\npm`:

```
npx.cmd -y skills add pbakaus/impeccable -a kiro-cli --copy -y -s impeccable
npx.cmd -y skills add wondelai/skills -a kiro-cli --copy -y -s design-everyday-things
```

| Skill | Path | Files |
|---|---|---|
| impeccable | `F:\Abin\Buildhybridai\.kiro\skills\impeccable\SKILL.md` + `reference\` + `scripts\` | 60 |
| design-everyday-things | `F:\Abin\Buildhybridai\.kiro\skills\design-everyday-things\SKILL.md` + `references\` | 11 |

All 72 text files (md, json, yaml, toml, txt) were checked with a strict UTF-8 decoder: valid, no BOM.

## Why these two

- **impeccable**: the only candidate with a native Android reference (`reference\android.md`) and commands that match the next jobs: `distill` and `clarify` (simplify the UI and copy), `layout`, `typeset`, `critique`, `audit.native`, `onboard`, `harden`. It also has an Operate mode (task apps, scanability over expression), which fits a launcher.
- **design-everyday-things**: short, tech-agnostic, covers cognitive load directly (two gulfs, signifiers, constraints, feedback, error recovery, feature creep) with a 5-row diagnostic. Good for judging chat-built widgets.
- **frontend-design (anthropics)**: read in full. Web and landing-page oriented (hero, CSS, responsive web), nothing mobile-specific. Rejected.
- **ui-ux-pro-max**: could not be read. The first `skill_fetch` timed out and the retry said no content for that id. Not installed, not judged.

## Safety notes

- Both texts were read as untrusted data. Neither asks for secrets.
- **impeccable has a use-time download.** Its launcher `scripts\impeccable` (and `.cmd`) fetches a checksum-pinned engine binary (`engine-checksums.txt`, version 0.1.32) on first run. Agents must NOT run `scripts\impeccable context`, `hooks`, `live`, `pin` or `doctor`. Use the skill as reading material only: open `SKILL.md` and the `reference\*.md` files directly. SKILL.md says to run the launcher; its own "Launcher unavailable" path (read PRODUCT.md and DESIGN.md directly and continue) is the intended route. `live` also drives a browser, which does not apply to Android.
- design-everyday-things has no scripts.
- The skills are project-level only. They are not copied to `C:\Users\user\.kiro\crew\skills\`.

## Rules that apply to PomoDeck

1. **Operate mode wins on the home screen.** Scanability, consistency and native expectations beat expression. Brand shows in small precise details (impeccable, Modes).
2. **System Back always works.** Honor the Back gesture, never trap the user (impeccable android.md). Matches "never block".
3. **48 x 48 dp minimum touch targets, 8 dp apart** (android.md). Check chat cards, widget buttons and the home add/remove buttons.
4. **Map text to a small type scale and use sp.** Pick Display/Headline/Title/Body/Label roles once, never hand-pick sizes per screen, so system font size works. Test with `font_scale 1.3` for clipped labels (android.md).
5. **Name what the picture shows, in the user's words.** Buttons say what happens ("Save changes", not "Submit"); the same action keeps one name through the flow; errors say what went wrong and how to fix it, and do not apologize (frontend-design text, impeccable `clarify`).
6. **Every control needs a signifier and instant feedback.** A tappable thing must look tappable; respond within 0.1 s; show progress after 1 s (design-everyday-things, Signifiers and Feedback).
7. **Prevent errors, then allow undo.** Constraints beat warnings; destructive actions are separated and reversible. Fits the existing 24-hour Undo (design-everyday-things, Human Error).
8. **Feature creep is the enemy.** Cut options, use progressive disclosure, one primary action per screen (impeccable `distill`, android.md "one FAB, one primary action").
9. **Both gulfs, every screen.** Ask "what can I do here?" and "what just happened?" before shipping. A chat-built widget must show its state and its last result (design-everyday-things, Two Gulfs).
10. **Spend boldness in one place.** One memorable element, everything else quiet. Avoid identical rounded cards with the same shadow, and a label above every heading.
11. **Dark theme is a first-class scheme.** Design and test it, never an invert (android.md). Already true for PomoDeck.
12. **Say what was verified.** Check the real build on emulator or phone at the shipped sizes, and say which produced the evidence (android.md, Verifying the build).

## Conflicts: the product rules win

- **Palette.** impeccable android.md says use Material colour roles, Dynamic Color from the wallpaper, and no raw hex. PomoDeck uses its fixed dark palette (bg #040507, cards #0C1017, tiles #141922, text #E8EAED, muted #8B95A5, green #05EC8C, red #D03535 for Pomo only, blue #3C82E6). Keep the palette. Map it into Material roles in the theme if useful, but no Dynamic Color.
- **Icons.** Skill text assumes standard Material icons and components. App icons stay one-colour glyphs (grayscale research).
- **Copy punctuation.** The skills use "→", em dashes and "WORD — fragment" in examples, and impeccable's `clarify` allows a friendly tone. Product copy has no em dashes and no arrows. Pomo copy stays warm, brief, one or two sentences, asks never orders.
- **Brand names.** Skill examples name third-party products. No brand names or logos in UI copy, video or submission text.
- **Typeface.** The skill suggests Roboto as system face. Keep whatever PomoDeck already uses.
- **Hierarchy of motion and personality.** `delight` and `overdrive` style advice does not override "familiar first" or "never move the user's apps on its own".

Not checked: the other impeccable `reference\*.md` files beyond android.md and SKILL.md; ui-ux-pro-max; no emulator or device work.
