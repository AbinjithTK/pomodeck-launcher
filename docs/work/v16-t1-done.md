# v1.6 T1 done: tidy pure plan, copy, dry run log

New files only. No schema change, no UI, no worker, no edits to HomeScreen.kt, HomeViewModel.kt, Deck.kt or chat files.

## Files
- `android/app/src/main/java/com/ajstudio/pomodecklauncher/domain/TidyPlan.kt`: `TidyPlan.plan/score/skipReason/eligible/nextAction/room`, the `Tidy` constants object (all thresholds), `TidyDryRun`, and the types. `AppKind` lives here for now (TidyKinds is a later slice, move it then).
- `.../domain/TidyCopy.kt`: rule-built lines, `suggest`, `applied`, `forChoice`. No cloud, no model, no LineKind. Uses "run away" in sentences (glossary), no em dashes or arrows.
- `android/app/src/test/java/com/ajstudio/pomodecklauncher/domain/TidyPlanTest.kt`: 21 tests.

## Result
- Commit: see `git log -1 --format=%H -- docs/work/v16-t1-done.md` (the sha is in the commit that adds this note; the report to the conductor quotes it).
- Full unit suite: 673 tests, 0 failures, 0 errors, 0 skipped (21 are new).
- `assembleDebug`: BUILD SUCCESSFUL. Not installed on any device.

## Covered
- Caps: per day (1 or 2, hard cap 2), already done today, 3 active tidied apps, quiet hours return nothing.
- Never touch set, dock, ESSENTIAL and FOCUS roles, messages, work and tool kinds, launcher names, apps with a daily limit, apps not on home, apps added to home in the last 14 days, cooling down, fewer than 3 days of data.
- Already haunted apps get no action.
- Empty usage and empty app list give an empty plan.
- Ties: score, then average per day, then package name; same output for reordered input.
- Level SUGGEST only suggests, level HAUNT haunts. OFF_HOME is not in this slice.
- Score: kind weights, goals (scroll, time, focus raise it, tasks and find do not, sleep doubles late night), why rule (time, late, checks).
- Copy: states only facts present, handles blank label, no em dash, arrow, "haunt" or "usage" in sentences.
- Dry run: does nothing unless meta `tidy.dry_run` is `1`; then appends one line to `tidy.dry.log` (last 60 lines) with what the plan would do and why each other app was skipped. Never changes the layout.

## Not covered
- Nothing calls the planner yet: no AppKind resolver, no usage reader (Sessionizer, TimeWaste input), no worker or home show hook, no apply, no Undo, no journal, no settings row. Those are T2 and later.
- The `TimeWaste` rule ids are taken as input; the mapping from sessions to `TidyUse` is not written or tested.
- Thresholds are untuned constants in `Tidy`.
- `tidy.dry.log` holds package names. `DeleteAll` does not clear the `tidy.` prefix yet (owner X0, step 1 list). Until then the log exists only when the debug flag is set by hand; X0 must include `tidy.`.
- Quiet hours end (7) and late night end (6) are the caller's concern, not in this slice (plan-review-7 P8).
- Not checked on a device or emulator.
