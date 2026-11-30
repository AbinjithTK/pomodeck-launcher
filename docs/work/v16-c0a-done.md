# v1.6 C0a: widget schema v9

Commit: 18e4743 on local main (not pushed). Code commit only; this note is committed after it.

## What changed
- `Schema.VERSION` 8 to 9. New step `old < 9`: `widget.thread`, `widget_old.note`, `widget_old.src` (all with defaults), index `widget_row_w`.
- Column `by` from the spec is named `src` (SQL keyword, plan review 7 P3). No PRAGMA guard (P3): the step is gated by `old < 9` and `onUpgrade` runs in one transaction.
- Docs columns (`docs_url`, `docs_at`, `tested`) are left out (plan review 7, K1: docs reader deferred). No new tables: the spec and review name none for C0a, so `WIDGET_TABLES` is unchanged and still clears both altered tables.
- `versionName` 1.6, `versionCode` 17.
- Tests: `SchemaTest.kt` (class `SchemaV7Test`) renamed to `SchemaStepsTest.kt`; added exact v8 to v9 SQL, "only ADD COLUMN with DEFAULT", chain equals fresh, every created table is cleared by Delete everything. `TasksTest` version asserts 9. `DeleteAllTest` checks `chat.wcloud.`, `w.changes.`, `w.docs.`, `w.bg.` meta keys are wiped.
- Not touched: `HomeScreen.kt` (uncommitted dock tint diff left as is), Redmi, branches.

## Checked
- Full unit suite: 652 tests, 0 failures. `assembleDebug` built.
- Own emulator qa_pomo on port 5596 (not 5554), starting from the installed v1.5 build (usage.db v8). Seeded one widget, one widget_old and one widget_row row (python, pushed with run-as). `adb install -r` of the v1.6 debug APK over it, launcher resumed, no FATAL seen in the error log.
- Pulled usage.db after: user_version 9; row counts identical to before (events 27, messages 5, meta 18, layout 3, threads 1, widget 1, widget_old 1, widget_row 1); `widget` gained `thread`, `widget_old` gained `note`, `src`. Files in `docs/work/c0a/` (before, after, dump.py).

## Not checked
- Fresh install on a device (only the `upgrade(1)` equals chain unit test).
- No real SQLite in JVM tests, so the ALTER SQL itself ran only on the emulator.
- Downgrade (v8 build on a v9 file): not tried, `onDowngrade` is unchanged.
- Remote Config keys, widget store code reading the new columns: later slices.
- Redmi: not touched, still on v8.
