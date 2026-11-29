# Home favourites, bubble chat, lip-sync, run-away haunt, calmer Pomo: done

Item it_833a9758. Built in the order of plan-review-3 point 29, with its fixes applied where they fit.

## What was built

1. **Favourites-only home.** `Layout` gets an `f` line, so favourites live in the existing `layout` rows (usage.db stays version 5, no migration). `HomeState.all` is every app; commands ("open Maps"), search, the haunt picker, ghosts and the Deck read it. A layout without `f` still shows the old pages. The seed runs once after the page size has been steady for 0.8 s: page 1 and the dock exactly as they were, saved through `LayoutStore.commit`, so Undo restores the old layout. Pomo says once "All apps are one swipe down." with OK and "Show all apps on home" (that is Undo). Apps installed later stay in search only. The old page 1 versus page 2 layout suggestion is switched off in this mode.
2. **Swipe down is search and all apps only.** A green "+" on each app that is not on home puts it on home (end of the favourites, with an Undo button in Pomo's bubble). Long-press (home or search) offers "Remove from home" or "Add to home". No drag from search.
3. **All chat in Pomo's bubble.** Tapping Pomo or "Ask Pomo" opens the ask box inside the bubble (it stays open, a half-typed question is never thrown away by an outside tap, there is a Close button). The search box is search only: no Ask Pomo row, no Pomo face in it.
4. **Text lip-sync.** The bubble types at about 40 characters a second. Each new character sets the mouth (`Visemes.at`: letter shape, "th" as one shape, space or mark is rest). The phone's voice or the live voice own the mouth when they run (`FaceSignal.voiceOn`). The mouth rests when the bubble goes away. Off when animations are off.
5. **Run-away haunt.** The old code that really moved the app (`slipAway`, `Reorder.randomSlot`) is removed, and so is the ghost hop copy (`GhostHop`). On a tap the real icon runs a visible path (`home/RunAway.kt`): it takes off away from the finger, runs 2 to 4 cells to a cell on the same page (never off the grid), drawn above the other icons, hides for 0.38 s, and runs back to its own spot. About 1.6 s in all (0.48 out, 0.38 hide, 0.72 back), eased, with a gentle bow to the path and no wiggle or shake (the twitch and the "no" shiver are gone; a rested app only dims briefly). In search, where the grid size is unknown, it takes a short run sideways. Checked on the emulator mid-run: Clock was drawn over the Files icon, away from its own empty slot. It is only a draw offset on the icon inside a touch area that never moves. The grid order, saved layout and Undo are not touched (a test checks nothing is written). Three quick taps still open the app (checked on the emulator: taps 1 and 2 stayed in the launcher, tap 3 opened the app). Animations off turns the dart off. The endless idle shimmer is gone, and the random twitch only runs while the launcher is on screen. (Owner change during the build: the first version was a moving copy, which was replaced by this.)
6. **Pomo's motion and polish.** `PomoMotion`: slow eased drift, breathing scale, faint tilt (sums of slow sines, a test checks it stays within 4 dp and has no jumps), drawn in the draw phase only, paused while dragged or off screen. Soft shadow under Pomo that narrows as it drifts up. Easing back to the edge after a drag. Bubble opens from Pomo with scale and fade (240 ms, no bounce) and closes the same way. Press feedback on icons and the dock (settles to 93 percent and eases back). Search slides in and out with calm tweens. All of it is off with animations off.
7. **Face loading.** The original face is kept. `pomo_launcher.riv` (added in 4584a49) is removed from `res/raw`; `pomo.riv` is the face, because the newer faces play the Rive free-plan splash. No .riv file was edited. The code still loads `res/raw/pomo_launcher.riv` if a file with that name is ever added, with the default artboard and state machine (no hard-coded names), and each property (`mood`, `mouth`, `talking`) is set on its own so a missing one does not stop the others. `gazeX`, `gazeY`, `spooky` and `blink` are not set: the original face has none of them.

## Tests

190 unit tests pass (188 before, GhostHop and randomSlot tests removed, 7 added in `HomeFavTest` and the layout tests). New tests: seed keeps page 1 and dock and nothing else lands on home, a layout without `f` is legacy and Undo returns to it, an uninstalled favourite keeps its place and nothing is written, lip-sync shapes, a dodge writes nothing, Pomo's motion bounds.

## Redmi (debug install with adb install -r)

Installed, launcher resumed. usage.db stayed at version 5 and the events went from 10,343 to 10,712 (none lost). No FATAL in logcat. One screenshot taken while the launcher was resumed, deleted afterwards. The favourites seed there ran with the first build, before I made it wait for a steady page size, so it kept more than one page of apps (two page dots). Undo restores the old layout. Taps were not tested on the Redmi (MIUI blocks adb taps).

## Emulator qa_pomo (-gpu host), what was tapped

Fresh data: favourites seed line shown, OK dismissed it. Ask Pomo opened the ask box in the bubble with the keyboard up, Close closed it. Swipe down opened search (search only, Deck row, all apps, green "+" on two apps not on home). Long-press in search: "Haunt it / Cancel / Remove from home". Haunt it on Clock, then three taps: two stayed in the launcher, the third opened Clock.

## Not verified

- The look of the dart, the drift, the bubble open and close and the lip-sync in motion (screenshots are still frames). The old face has no mouth property, so the typed lip-sync only drives `FaceSignal`; the mouth shapes show only on a face file that has `mouth`.
- The "+" tap, "Remove from home", Undo of a seed after a restart, and edit mode with favourites, on a device.
- The one-time seed on the Redmi with a steady page size (the Redmi was seeded by the first build).
- "Added X to search" for new apps is not said; they just appear in search.
- Text sent to the cloud path (Send just this question) was not run again.
- Not built: release APK, GitHub release. Not pushed unless the commit line below says so.


## Commits

d7a8f89 (main work) and cfa0159 (run path), branch work tree of `submission`. **Not pushed:** the first push failed on a GitHub server error, the retry returned 403 because the signed-in GitHub account is now thepluuto, not AbinjithTK. The exact step to run once signed in as AbinjithTK: `git push origin HEAD:submission` from `F:\Abin\Buildhybridai`. Redmi check after the run-path build: usage.db version 5, 10,728 events kept, no FATAL in logcat. Final test count: 191 pass.
