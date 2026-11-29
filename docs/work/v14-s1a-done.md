# v1.4 S1a done

## QA r9 leftovers (checked against current code, not rewritten)
- m1 raw package name in usage nudge: already fixed. `android/app/src/main/java/com/ajstudio/pomodecklauncher/domain/TimeWaste.kt:25-27` (name() falls back to "an app"). Commit 913c324.
- m2 brand in hint: already fixed. `chat/ChatViewModel.kt:347` now says "open Clock, limit an app to 30 min". Commit 913c324.
- m4 empty New chat: already fixed. `chat/ChatViewModel.kt:81,109,114,117` call dropEmptyThreads; test in `ReleaseV13FixesTest.kt:68,78`.
- m5 privacy copy: already in code. `domain/Deck.kt` PrivacyCopy.CLOUD names the per-chat cloud switch, DELETE_WARNING lists chats and app limits. Seen on the emulator Privacy page. Test added.

## Changed
- m3 Stop haunting: new `HauntStop.one(pkg, usage, spots)` in `domain/Deck.kt`; `HomeViewModel.setHaunted(off)` uses it (only that package's haunt row and spot go). Test `stopping one haunt keeps the other`.
- m3 finding: on the emulator Stop haunting on Google also turned Voice Search normal. Cause: both launcher entries belong to one package (com.google.android.googlequicksearchbox, entries SearchActivity and VoiceSearchActivity), and haunt is keyed by package. This is not a bug in the clearing code. Fixing it needs haunt keyed by component (schema and Haunted.kt change). Not done, needs a decision.
- m6: haunt line now says the ghost moves after the first tap, so aim again. `ui/Haunted.kt` HauntCopy.on, used in `HomeViewModel.kt`.
- `UsageStore.clearMeta(prefix)` in `domain/Store.kt`, `data/SqliteUsageStore.kt` (LIKE with escaped wildcards), InMemoryStore. `DeleteAll.run` calls `clearMeta("peek.")`. Test: peek.* gone, checkin.enabled kept.
- Tokens: NEW file `ui/Tokens.kt` (Theme.kt only holds colours and a few sizes, so a new file). Spacing, radii, type sizes, touch, panel width, easings, durations from docs/research/v14-design-refs.md. No screen uses them. Test checks the values.
- Tests: `android/app/src/test/java/com/ajstudio/pomodecklauncher/domain/V14S1aTest.kt`.

## Tests
251 unit tests, 0 failures (was 245 before, 6 new). Test-first: the new tests did not compile before the code; one test of mine had a wrong spot cell and failed once, then was corrected.

## Checked on screen (emulator qa_pomo, port 5582, animations off)
- Haunted Google and Voice Search, long press, Stop haunting: "Google is back to normal." Both became normal (same package, see m3 finding).
- Deck, Privacy page copy shown.
- Not checked: the new m6 line on screen, Delete everything on screen, Redmi (not connected; adb saw no device), usage.db count.

## Not done
- Haunt keyed by component. Pre-existing untracked files (a stray HomeViewModel.kt at repo root, docs) left alone.