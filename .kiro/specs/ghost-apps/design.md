# Ghost apps: design

- `data/Ghosts.kt`
  - `hasAccess()`: AppOpsManager `OPSTR_GET_USAGE_STATS`.
  - `find(apps)`: `UsageStatsManager.queryAndAggregateUsageStats(now-60d, now)`; ghost if `lastTimeUsed < now-21d`, skipping apps installed in the last 21 days and apps the user brought back.
  - `keep(pkg)`, offer-dismissed flag: SharedPreferences `ghosts`.
  - `line(label, lastUsed)`: plain words, computed locally.
  - `uninstallIntent(pkg)`: `ACTION_DELETE`, the system confirms.
- `HomeViewModel.refreshApps()`: computes ghosts for grid apps only (dock excluded) off the main thread, on every return to home.
- `ui/HomeScreen.kt`
  - `AppTile(ghost = true)`: `graphicsLayer` alpha 0.38 + infinite 2.6 s drift, border instead of fill; `combinedClickable` for long-press.
  - `GhostCard` and `GhostOffer` reuse the Pomo card slot, so there is one card at a time.
  - Reduced motion: `ANIMATOR_DURATION_SCALE == 0` disables drift.
- Manifest: `PACKAGE_USAGE_STATS` (user grants in Settings), `REQUEST_DELETE_PACKAGES`.
