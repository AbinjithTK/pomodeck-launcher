# Android C2: Pomo layout suggestion, ghost hop, overlay fixes

## 1. Overlay fixes

Done in the previous item, commit `66be5fd`, and noted in `docs/work/edit-home-done.md`:
- The floating Pomo hides (GONE, not touchable, Rive paused) while `MainActivity` is resumed and shows again on pause. On the emulator `dumpsys window windows` showed `mViewVisibility=0x8` on home and `0x0` over Settings.
- `OverlayCopy.PHONE_STEPS` no longer names a phone brand. `OverlayTest` fails on brand names in overlay copy.
- Brand grep this round over string literals in `android/app/src/main` (`.kt`, `.xml`) for common phone and app brands: no brand in copy that is shown. The remaining hits are code: a search keyword the parser accepts ("google "), a search URL, a label used to match the default browser, a KDoc example and the maker check in `Deck.kt`.

## 2. Pomo layout suggestion

- `android/app/src/main/java/com/ajstudio/pomodecklauncher/home/LayoutSuggest.kt` (pure): page 1 apps that are time sinks (role DISTRACTION, at least 1 hour in the last 7 days, top 2) go to the end of the grid; work apps (role FOCUS, at least 10 minutes, top 2) from later pages join the end of page 1. The order of the rest stays the same. Every app whose page changes becomes one line: "Move X from page A to page B." The text is "Want a calmer page 1?" followed by the moves. At most 5 moves; a bigger change is shrunk until it fits, else nothing is offered. Nothing is ever hidden or removed: the result has the same apps.
- `android/app/src/main/java/com/ajstudio/pomodecklauncher/agents/LayoutPomo.kt`: reads the last week of `usage.db` events, only when Usage access is on, and only when no suggestion was shown today (`meta` key `layout_suggest_day`). Roles come from the phone's app categories, as the existing agents use them. It only returns a preview.
- `HomeViewModel.kt` hook `offerLayout()`: runs when home is shown and the agents have no insight to show, never in edit mode. The bubble has Apply and Not now. Apply checks the suggestion still has the same apps as the grid, then calls `commitLayout`, which goes through `LayoutStore` with the 24 hour Undo. Pomo then says "Done. To undo it, long-press empty space and press Undo last change." Not now only closes the bubble. Nothing is applied without Apply.
- Page sizes come from the home screen through a new `EditActions.caps` hook, so page numbers in the words match what the person sees.

## 3. Ghost hop

- `android/app/src/main/java/com/ajstudio/pomodecklauncher/home/GhostHop.kt` (pure): a hop plan over at most 2 neighbours in the same row, toward the side with more room. 380 ms per hop plus a 300 ms fade, at most 1.06 s. Off at `ANIMATOR_DURATION_SCALE` 0 and for apps that are not haunted.
- `ui/Haunted.kt`: a see-through outlined copy of the icon is drawn under the real one and moves with `graphicsLayer` only. It has no touch handling, and the real tile and its neighbours never move, so taps land on the real icons. It plays right after a tap that makes the app slip away, and once each time home is shown (`HomeState.hopTick`). With reduced motion on, `still` blocks it.
- `ui/HomeScreen.kt`: the haunted cell gets `zIndex(1)` so the copy shows over its neighbours, and passes column, columns and cell width. Search results (`AllApps.kt`) keep the old haunted tile with no hop.
- The existing slip-away, shiver, rest and Open anyway behaviour is unchanged.

## Tests

`gradlew --no-daemon --max-workers=1 testDebugUnitTest`: BUILD SUCCESSFUL, 155 tests, 0 failures (10 new).
- `LayoutSuggestTest`: sink off page 1 and work app on with every move in words, no app hidden or removed, no suggestion with little use or one page, already calm layouts left alone, preview capped at 5, once a day, Apply goes through `LayoutStore` and Undo brings back the old order.
- `GhostHopTest`: only haunted, off at scale 0, every plan under 1.5 s and inside the row, the stored order and saved rows unchanged after a full hop.

## Install evidence (Redmi 79orjjxczl79lj75)

- Before: `user_version 5`, events 10264. After install and launch: `user_version 5`, events 10323 (new events ingested on launch, none lost). 0 FATAL or AndroidRuntime lines.
- No Redmi taps (MIUI blocks adb input) and no Redmi screenshots.

## Tapped on the emulator qa_pomo (screenshots in `docs/work/layout-pomo/`)

Setup on the emulator only: installed two more of the owner's own test apps so there is a second page, granted Usage access with `appops`, and wrote 4 days of seeded usage (1 hour a day of the video app, 20 minutes a day of two work apps) plus a saved layout with the video app first and the work apps at the end into the emulator's `usage.db`.
1. Home: "Want a calmer page 1? Move Drive from page 2 to page 1. Move YouTube from page 1 to page 2." with Apply and Not now (`sug1.png`). These labels come from the phone, as data.
2. Apply: the video app left page 1, the work app is at the end of page 1, Pomo says how to undo (`sug_applied.png`).
3. Long-press empty space, Undo last change, Done: the old order is back (`sug_undone.png`).
4. Long-press Clock: "Haunt it" (`haunt_offer.png`), then a tap on Clock: the ghost copy is mid-hop over Calendar while Clock and Calendar stay in place (`hop_mid.png`).
5. Tap Clock, then 0.3 s later tap Calendar while the copy is over it: Calendar opened (`topResumedActivity` was Calendar).
6. `animator_duration_scale 0`, restart, tap Clock: no copy (`hop_still.png`). Scale set back to 1 afterwards.

## Not checked

- The suggestion on the Redmi with real usage. Gmail was not suggested on the emulator, probably because its category is not productivity. It was not looked into.
- The hop when home is first shown was not captured. Only the hop after a tap was.
- Not now, and that a second suggestion waits until the next day, were checked only in unit tests (`dueToday`), not tapped.
- When the agents have an insight to show, the layout suggestion waits for a later home visit. Pomo then shows one thing at a time.
- The hop does not cross pages or rows, and a haunted app alone in its row (no neighbours) does not hop.
