# Plan review 3: favourites-only home, bubble-only chat, hide-seeking haunt, text lip-sync

Reviewer: worker, 2026-11-29, review only. Nothing in `android/` was changed or committed. Read: `.kiro/steering/product.md` and `tech.md`, `docs/work/edit-home-done.md`, `layout-pomo-done.md`, `voice-done.md`, `qa-r7.md`, and in `android/app/src/main/java/com/ajstudio/pomodecklauncher/`: `ui/HomeScreen.kt`, `ui/Haunted.kt`, `ui/AllApps.kt`, `ui/PomoBubble.kt`, `ui/PomoFace.kt`, `domain/Haunt.kt`, `domain/Face.kt`, `voice/PomoVoice.kt`, `data/LayoutStore.kt`, and the relevant parts of `HomeViewModel.kt`. Nothing was run or tested; every point is from reading code.

Verdict: the plan is sound in direction, but it has three problems that would cause a regression if built as written (points 1, 2 and 5), and two premises that are wrong (points 8 and 9). Fix those before the Android item starts.

## A. Favourites-only home

1. **`state.apps` is used as "every app" in many places. Narrowing it to favourites breaks them.**
   `HomeState.apps` is the grid and is also read as the full list by `LocalParser.parse(q, apps + dock)` (HomeViewModel lines 279 and 318: "open Maps" would stop working for any non-favourite), the app lookup at line 198, the usage `shown` set (line 511), the search sheet (`AllApps.kt` line 94), the Deck app pickers (`HelpersPage(deck, state.apps + state.dock, vm)`, so the haunt picker would only list favourites), `Ghosts.find(ctx, res.grid)` (ghost marks would vanish for non-favourites in search), and `LayoutPomo`.
   Fix: add `HomeState.all` (every installed app, sorted) and `HomeState.favourites`. Leave the meaning of `apps` alone or rename it, then change each reader above on purpose. Add a test that `LocalParser` still finds a non-favourite app. Compute ghosts over `all`.

2. **Seeding from "page 1 and dock" depends on screen size, and the screen size is not known when apps resolve.**
   Page 1 is `homeCaps(maxHeight, cols)`, a Compose layout result. The ViewModel gets it later through `setCaps`, and `refreshApps` runs earlier. Seeding at first resolve would pick the wrong count, or default to `cols * 3`.
   Fix: seed once, after `setCaps` arrives, from the saved `grid` order (`Reorder.pages(...)[0]`) plus the dock, and write it to the `layout` table under a new line `f` in the existing encoding. Until the seed is written, show the old pages. Never recompute it from caps afterwards (rotation or font scale would change the favourites).

3. **The upgrade moves existing users' apps off the home screen. That is hiding, and the product rule says never hide without a visible way back.**
   People with 2 or more pages lose pages 2+ from home on update. Apps arranged on page 2 do not move, but they disappear from the home view.
   Fix: seed on the first launch after update, through `LayoutStore.commit(previous, next)` so the 24 hour Undo restores the old arrangement. Say it once in Pomo's bubble: "Your home now shows favourites. All apps are one swipe down." with buttons "Show all apps again" (sets the old mode) and "OK". Also keep `Search` locked on in the quick row (it already is, `Essential.normalize`), so the way back is always visible. A new app that is installed after the update must not silently vanish either: say "Added X to search" the first time, or offer "Add to home".

4. **The Undo model does not fit the new data without a deliberate change.**
   `Resolved(grid, dock, essentials)` and `Layout.encode` know three lines. Favourites must be a fourth field in both, in `commit`, in the Undo snapshot, in `UndoLabel`, in `Reorder.Arrangement`, and in `EditMode` (which edits `grid` and `dock`). `Layout.decode` ignores unknown lines, so a downgrade is safe, which is good. A missing `f` line must mean "legacy: show pages", not "no favourites".
   Fix: keep favourites inside the same `layout` k/v rows. No schema change, so usage.db stays version 5 and there is no migration risk for the Redmi (10343 events). Add tests: round trip with `f`, a layout without `f` (legacy), Undo restoring a layout without `f`, and an app that is uninstalled and comes back keeping its favourite place (resolve never writes, as today).

5. **`slipAway` really moves apps today. The plan says "replace dodge" but does not say what happens to this.**
   `HomeViewModel.tapHaunted` calls `slipAway`, which calls `commitLayout(Reorder.move(...))` after 200 ms. Each dodge writes a layout row and overwrites the single-level Undo slot, so two taps on a haunted app throw away the user's last drag Undo. `layout-pomo-done.md` says "real grid order unchanged" for the ghost hop, but `slipAway` still runs beside it. That is also the thing the owner asked to remove ("dodge away from the finger").
   Fix: delete `slipAway` and its `commitLayout` call. The hide-seeking animation is visual only (point 10). Name this in the plan so nobody keeps both. If the owner wants a real relocation, that needs its own item with a visible way back and no Undo overwrite. I recommend visual only.

6. **The layout suggestion (`LayoutSuggest`, `LayoutPomo`) is about page 1 versus page 2, which no longer exists.**
   "Want a calmer page 1? Move X from page 2 to page 1" is meaningless with a favourites home. Left as is, it would suggest moves between hidden lists.
   Fix: cut it from this item, or rewrite it as "Take X off your home screen? It stays in search" (remove only, with Apply, Not now and Undo). Cutting is cheaper. Either way, update `LayoutSuggestTest` and `AgentRunner`/`CheckIns` role code that passes `dock` as essentials.

7. **Long-press in search to add or remove a favourite: the bubble already carries 3 buttons and the search sheet shows the keyboard.**
   `onLongPress` shows "Haunt it / Edit home / Cancel" (or "Stop haunting / Lay to rest / ..."). Adding "Add to home" or "Remove from home" makes 4 buttons in a 290 dp bubble over a keyboard. "Taking apps from the full list" onto home by drag is a bigger build (a drag across the sheet into the home pager).
   Fix: use buttons only, no drag from search. Show exactly one of "Add to home" or "Remove from home" depending on state, drop "Edit home" in the search context, and hide the keyboard when the bubble shows. On home, long-press on a favourite keeps Edit home, which already has drag. Cut "drag from search to home" from the plan.

8. **Wrong premise: the grid in edit mode is the whole page-based grid.**
   `EditHome` edits `state.apps` in pages with edge-hold page turns. With a favourites list, edit mode needs the same pager over favourites only, plus a way to add from all apps (point 7). Reusing `EditHome` unchanged would let people reorder all apps, which is hidden, off-home state.
   Fix: edit mode works on favourites + dock only; "all apps" order stays alphabetical in search (already `sortedBy label`). Page count: keep the pager, since favourites can exceed one page, and keep `PageDots`.

9. **Familiar first versus swipe down only.**
   Most launchers open the app drawer with a swipe up, and the owner chose swipe down. That is the owner's call, but two things must hold: the Search quick button must stay locked on (it is), and the swipe must not fire from the status bar area. Right now `detectVerticalDragGestures` sits on the whole Column with a 140 px pull, so a slow downward drag started anywhere on the home screen counts, and it also competes with an app lifted by hold-and-drag (the hold handler consumes, so that case is fine).
   Fix: keep as is, add a cheap swipe-up alias only if the owner asks. Note in the plan that the first-run line (point 3) teaches the gesture.

## B. Bubble-only chat

10. **Wrong premise: the bubble ask field is not wired. `AskInside` in `PomoBubble.kt` has no caller.**
    The code comment says "Tap the face with nothing showing and the bubble asks What do you need?", but `onFaceTap` is `{ searching = true }` in `HomeScreen`, so today a face tap opens the search sheet, and the sheet's field is the only text box for asks. `Essential.ASK` ("Ask Pomo") also just sets `searching = true`. So "remove chat surfaces outside the bubble" is really: (a) wire `AskInside` in as the face-tap state, (b) point the Ask Pomo quick button at it, (c) stop the search field from being an ask box.
    Fix: add a `Kind.ASK` say (or an `asking input` flag in `HomeState`) that makes `SayInside` render `AskInside`, set no `ttlMs` on it, and keep the face-long-press to the Deck. Then decide whether the search field keeps "Ask Pomo" as a fallback row. It already forwards to `submit()` (the bubble) and closes the sheet, so it is a router, not a chat surface. I recommend keeping it, because typing a question into search is natural and nothing is shown in the sheet. Cut the header `PomoFace` in the search sheet only if it plays a mouth; it is just decoration.

11. **Keyboard handling for a bubble ask.**
    `PomoLayer` has `imePadding`, so `maxHeight` shrinks when the keyboard opens, but the face `y` is only clamped while dragging. The face (and so the bubble anchor, `faceCy`) can end up behind the keyboard, and the bubble is clamped but its tail then points at nothing.
    Fix: clamp `y` to `maxY` whenever `maxY` changes (`LaunchedEffect(maxY) { y = y.coerceAtMost(maxY) }`), or move the face to the top third while asking. Test with the keyboard open on a 1080x2400 emulator and on the Redmi (MIUI keyboards are tall).

12. **The overlay Pomo has its own ask window.**
    `PomoOverlayService` creates "a small ask window while typing" with an `EditText`. That is a second chat surface (outside our own app), and it is not in the plan. It is not on the launcher's home, so "all chatting in Pomo's bubble" can reasonably include it as is, since it is Pomo's own window.
    Fix: say so in the plan so a tester does not treat it as a miss. The overlay is hidden while the launcher is resumed, so the two never show together.

13. **A bubble with an input must not auto-hide, and answers need time to read.**
    `ttlMs` of 3.5 to 12 s is used on reactions. An ask line must have `ttlMs = null`, and the bubble must dismiss on outside tap only after the field is empty (today `needsAnswer` closes it on any outside tap, which would throw away a half-typed question).
    Fix: when text is non-empty, outside tap does nothing; show "Close" in the bubble.

## C. Lip-sync from typed text

14. **The typing speed is far too fast for visible lip-sync.**
    `SayInside` reveals 2 characters every 16 ms (about 125 characters per second, so a 100 character line finishes in about 0.8 s). `MouthDriver` plays one viseme per 75 ms plus a 40 ms gap per word, so a 100 character line (about 20 words, about 60 visemes) needs roughly 5 s. Started when the bubble appears, the mouth would run 4 s after the text has finished.
    Fix: drive the mouth from the reveal index, not from a separate timer. In `SayInside`, when `shown` advances, send the newly revealed substring (whole words) to the face. And slow the typing to about 35 to 45 characters per second (for example 1 character per 25 ms), which reads like speech and gives a mouth shape every 75 ms. A 100 character line then takes about 2.5 s. Add a pure function `visemesFor(text, from, to)` and a unit test (the existing `Visemes.forWord` is pure and tested).

15. **Two drivers write the same global `FaceSignal.mouth`.**
    `PomoSpeaker` (Speak replies) and `VoiceSession` already drive it. Typed lip-sync as a third writer would fight with TTS when Speak replies is on, since `say()` both starts speech and types the same text.
    Fix: one owner. When `speakOn` and the voice reports ranges, the voice drives and typing does not. Otherwise typing drives. Put a `FaceSignal.owner` or a simple "voice is active" flag in the signal.

16. **Stop the mouth when the bubble goes away or the text is a placeholder.**
    The bubble can be dismissed by tap, by `ttlMs`, or replaced (`THINKING` then the answer). If the mouth driver is only cancelled by a newer line, a dismissed bubble leaves the mouth open.
    Fix: `DisposableEffect(say.at) { onDispose { FaceSignal.reset() } }` in `SayInside`. Skip the mouth for the `THINKING` placeholder text (the face already has a thinking mood), and for lines that are only buttons. Honour reduced motion by leaving the mouth at rest and showing the text at once (`reducedMotion()` is available, but it is read once per composition via `remember`, so it will not update if the user changes the setting while the app runs; acceptable, note it).

17. **`applyNew` logs on every call and aborts on the first missing property.**
    `PomoFace.applyNew` calls `Log.d("PomoFaceDbg", ...)` that builds the artboard names, bounds and state machine names each time. Today it runs on mood changes. With lip-sync it runs about 13 times a second and allocates strings, which costs battery. The whole block is in one `runCatching`, so if the new file lacks one property (the redesign adds `blink`, `gazeX`, `gazeY`, `spooky`), the first throw skips all later writes silently and the face looks frozen with no error.
    Fix: remove the debug log. Set each property in its own `runCatching` so a missing one does not block the others. Check the property names against the actual `.riv` (the file is still being drawn in another chat). Add one start-up check that logs once if a property is missing.

## D. Hide-seeking haunt

18. **Keep the real tile still. Animate a copy, as the ghost hop already does.**
    `HauntedTile`'s real icon moves with `graphicsLayer` (`offset`, `tilt`). In Compose, hit testing follows `graphicsLayer` translation, so a tap at the icon's resting spot while it is displaced can miss it, and a tap on the displaced icon hits an empty cell. That is exactly the "tap during the animation" case.
    Fix: build the hide-seeking on the copy layer (like `GhostHop`): the copy leaves, hovers near a neighbour edge, peeks, and returns. The real tile stays in its slot with `tilt` of at most a few degrees. A tap at the slot always reaches the real tile and goes through `HauntTracker`. Keep the rule from `HauntTracker`: a tap during the animation counts as a normal tap (tap 2 still dodges, tap 3 opens). Do not swallow taps while animating, since that would be a block.

19. **The animation must not cover or cancel other apps' taps, and must stay within the screen.**
    The copy is `zIndex(1)` and has no pointer handling, good. With a "find a place to hide" path it may travel toward the clock, the dock or the page edge. Keep it inside the grid bounds and inside the current pager page (it cannot cross to the next page, the clipping already hides it there). With only a few favourites there may be no neighbours at all; `GhostHop` returns no hop in that case.
    Fix: when there is no room, do a small in-place shrink and fade ("slips behind itself") instead of nothing, so every tap still shows an answer.

20. **Duration, power and reduced motion.**
    The current hop is at most 1.06 s and runs on tap and again each time home is shown (`hopTick`, 400 ms after `onHomeShown`). With one haunted app that is fine; with several each one runs its own infinite `rememberInfiniteTransition` for the idle shimmer plus a random-twitch coroutine (6 to 14 s). Idle shimmer at 60 fps for every haunted tile is the main battery cost on the home screen, and it never pauses.
    Fix: (a) keep the on-show animation to once every 30 minutes or the first show after unlock, not every `onHomeShown`; (b) make the idle shimmer a very slow, low-alpha change or drop it, and cap haunted tiles that animate at 3; (c) off at `ANIMATOR_DURATION_SCALE` 0 as today, plus a Deck-level "reduce motion" use if one exists; (d) pause infinite transitions when the launcher is not resumed (Compose stops drawing when the activity is stopped, but the twitch coroutine keeps timing, so key it on lifecycle `STARTED`).

21. **The search sheet's haunted tile has no hop and still "slips" visually.**
    `AllApps.kt` `Tile` passes no `col`, so it keeps the old slip-away (`ghostT`, tilt) with no real move (`slipAway` only runs when `app in state.apps`). With favourites-only home, a non-favourite haunted app is a haunted app that is found only in search, so the animation must work there.
    Fix: give the search tile a small in-cell version (shrink, fade, return) with the same state machine. It must be tested separately, because the grid is a lazy grid with a different cell width.

## E. Pomo's own movement and the new face

22. **"Spooky float" must be cheap and in one place.**
    Pomo is drawn in three places: `PomoLayer` (home), the search sheet header (`PomoFace` 44 dp), and the overlay service (an Android View). A float added only to `PomoLayer` makes the overlay Pomo and the home Pomo behave differently.
    Fix: put the idle motion in one function (a pure `FloatMotion(t)` that returns offset, tilt and scale) and use it from `PomoLayer` and the overlay. Apply it in the draw phase only (`graphicsLayer { translationY = ... }` reading an `Animatable` or `withFrameNanos` inside the layer lambda) so the home screen does not recompose every frame. Stop it while the bubble is dragged or while the keyboard is up, and pause it when not resumed. Float amplitude small (a few dp) with a slow period (3 to 5 s). Respect `still`.

23. **Gaze and blink should live in the Rive file, not be driven per frame from Android.**
    Setting `gazeX`/`gazeY` from Compose each frame costs a Rive property write plus a coroutine each time, and `PomoFace` already launches an effect on every `mouth` change.
    Fix: let the file blink itself (a timeline loop with random timing inside the state machine). Android sets only `gazeX`/`gazeY` on events (bubble appears, finger down on Pomo, drag end, app launched), eased over about 200 ms, at most 15 times a second. Give `spooky` the same path as `mood` (set on mood change). Agree this with the face item so the file exposes these as view model properties, and have that item confirm the names.

24. **The new face file does not exist in the build, so none of the face code has ever run against it.**
    `voice-done.md` and `qa-r7.md` both say the new backend has not run. The Rive worker has since published `pomo_launcher.riv`, per the plan, but the Android item that integrates it is the same item that adds lip-sync, blink and gaze. If the file's property names or artboard differ, three features fail together and are hard to tell apart.
    Fix: split the work in the item: first integrate the face and prove mood and mouth on the emulator (a screenshot with the mouth at each viseme through a debug button, or `adb shell am` extra), then add text lip-sync, then float, gaze and blink. Do not report lip-sync done from a unit test alone (the learned rule: a green suite does not prove the running app).

## F. Missing pieces and what to cut

25. **Tests that must exist before this ships:** favourites seed (page 1 plus dock, runs once, never recomputed); legacy layout without `f` still shows pages; Undo after the seed restores the old view; `LocalParser` opens a non-favourite app; add and remove favourite from search with Undo; `tapHaunted` no longer calls `commitLayout` (no layout row changes, Undo slot untouched after two dodges); `visemesFor` follows the reveal index; the mouth resets on dismiss; `applyNew` with a missing property still sets the others (this needs a thin seam, since Rive is an Android View).

26. **Verification on a device:** MIUI blocks adb taps on the Redmi, so every tap-based claim (swipe down, add to favourites, tap during hide-seeking, bubble ask with keyboard) can only be checked on the emulator `qa_pomo`. The report must say that, as in the earlier items. Take at most one bounded screenshot per state (learned rule about the emulator wait loop), keep images under 1600 px, and run adb under a timeout.

27. **Copy rules:** all new strings need plain words, no em dashes, no arrows, no brand names (`OverlayTest` and the string scans exist; extend the scan to the new strings). The first-run line must not say "AI" or promise things Pomo does not do. Keep Pomo's lines to one or two sentences.

28. **What to cut or defer from this item:**
    - Drag from search onto home (use buttons).
    - The page 1 versus page 2 layout suggestion (cut or rewrite as remove-only).
    - Real relocation for haunted apps (visual only).
    - Per-frame gaze tracking from Android.
    - A swipe-up alias, unless the owner asks.
    - Any change to `usage.db` (not needed; use the `layout` rows).

29. **Suggested order inside the Android item:** (1) `HomeState.all` plus favourites in `LayoutStore`, seed with Undo and the one-time bubble; (2) search add and remove buttons, edit mode over favourites; (3) wire `AskInside` as the bubble ask and route the Ask Pomo button; (4) remove `slipAway`, build the copy-layer hide-seeking, reduce idle shimmer; (5) face integration check on the emulator; (6) text lip-sync, then float, then gaze and blink. Each step committed and tested on its own so a failure points to one change.

## Not checked

Nothing was built or run. I did not open `EditMode.kt`'s drag code in detail, `PomoOverlayService`'s layout beyond the ask window, `Reorder.kt`, or the actual `pomo_launcher.riv` property names. The claim in point 18 about hit testing follows Compose's documented behaviour for `graphicsLayer` and should be confirmed with one emulator tap test. Risk: points 2 and 3 assume the first launch after update is where the seed happens; if the owner prefers an explicit "Switch to favourites" button, the seed moves there and the rest still holds.
