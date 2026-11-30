# v1.6 S0 done: type scale, one font, grep guard

Item it_405369e3. Local main, not pushed.

## What changed
- `ui/Tokens.kt`: `Tokens.Type` is now four sizes, DISPLAY 48, TITLE_SIZE 24 (semibold), BODY_SIZE 15, SMALL 13. The old names (TITLE, CARD_TITLE, BODY, LABEL, CAPTION, MICRO) stay as aliases on the new sizes so S5 and S6 can move screens one slice at a time. They go when the last screen moves.
- `ui/Type.kt`: `PomoText` (Display, Title, Body, BodyStrong, Small, all Mona Sans, two weights) and `PomoTypography`, a Material typography that maps every role to one of the four.
- `ui/Theme.kt`: `PomoTheme` = MaterialTheme(typography) + default text style in Mona Sans.
- `MainActivity.kt`: only the setContent block. `PomoTheme {` now opens at the top of setContent instead of at HomeScreen, so it covers Deck, chat, usage, pause, onboarding and checklist. In this tree the old block already closed after the pause screen, so those screens were inside it; the widening mostly makes the scale and the typography reach them too.
- Font: Mona Sans was already in `res/font/mona_sans.ttf` and in NOTICE. Added its OFL text at `android/app/licenses/OFL-MonaSans.txt` (not under res, because res/font only takes font and xml files).
- Test `TypeScaleTest` (3 tests): the scale is 48/24/15/13 with nothing under 13; no `.sp` number literal outside Tokens.kt, Type.kt, Theme.kt except a 13 file allow-list; the allow-list has no stale entries. `V14S1aTest` line 49 updated to the new sizes.

## Tests and build
648 unit tests, 0 failed, 0 skipped. `assembleDebug` passes.

## Screenshots (emulator qa_pomo, 1080x2400, scaled to 675x1500)
- before: `docs/work/v16-s0/before/` home.png, deck.png, bubble.png, chat.png
- after: `docs/work/v16-s0/after/` home.png, deck.png, bubble.png, chat.png
Before shots are from the build of the tree before this change.

## What looked worse or different
- Screens that use the old Tokens names grew a little: body 14 to 15, captions 12 to 13, titles 22 to 24 (widget sheets, connections, tool servers, onboarding). Deck body text also reads slightly larger. No screen was restyled otherwise.
- Deck, home date and bubble chips still use Instrument Serif and JetBrains Mono, and small sizes below 13 remain in the allow-listed files. Those are for S1 to S6.
- The after bubble shot has a stray "k" in the ask field from a keyboard tap during capture, not an app bug.
- `ui/HomeScreen.kt` carries another session's uncommitted change; it was not touched or staged. The APKs include it.
- Not run on the Redmi. Mona Sans variable weights on API 26 not rechecked.
