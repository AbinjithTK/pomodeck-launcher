# v1.6 Auto-tidy: "Let Pomo tidy my home"

Spec only. No app code, no build, no commit of app code. Written 2026-11-30 against main f799cc0 (android/ at schema version 8).

## 0. What it is, in one paragraph

An opt-in mode, off by default. When it is on, Pomo looks at the person's own usage on the phone, works out which apps take the most of the day, decides what kind of app each one is (video, social, game, news, shopping, work, tool, messages), and picks at most one or two apps a day to calm down. Calming down means one of three things, chosen by the person when they turn the mode on: only suggest, haunt the app, or haunt it and later move it off the home screen to All apps. Every change is named in a Pomo bubble line with the reason, has a one tap Undo, and is listed in a Tidy history in Deck. Any app can be marked "Never touch this app". Removed apps stay in All apps and in search. Nothing is hidden, blocked or deleted.

Product rules this obeys:

- Never block: tapping a tidied app still opens it. A haunted app opens on the third tap or a long-press, as today. An app moved off home is one swipe down away.
- Never hide without a way back: the mode never uses the "Hide" list (`LayoutStore.hidden`), because hidden apps leave search too. It only uses haunt and "off home", and both keep the app in All apps and search.
- The layout never moves on its own unless the person turned this on: the mode is a Deck switch, off by default, and it says in plain words what it may do before it turns on.
- Opt-in for usage: the switch cannot turn on without Usage access, and it uses the same Usage access primer as check-ins.
- Usage data stays on the phone. The decision is pure code on the phone. The cloud is only ever asked to reword one line, and only when the person has turned on the existing cloud usage summary (`live.cloud`), with the same limited facts (section 2.4).

## 1. Signals

All of these already exist or are small additions. Nothing new is read from Android beyond what check-ins already read.

### 1.1 Usage from usage.db

Real schema (version 8, `SqliteUsageStore.onCreate` and `domain/Schema.kt`):

- `events(pkg, type, ts)` primary key (pkg, type, ts). `type` is `EventType` ordinal: FOREGROUND, BACKGROUND, SCREEN_OFF. Filled by `UsageIngestor.ingest` from UsageStatsManager when Usage access is on.
- `dodges(pkg, ts, opened)`, `haunted(pkg)`, `insights(...)`, `meta(k, v)`, `layout(k, v)`, `haunt_spot(pkg, slot)`, `limits(pkg, minutes_per_day, enabled)`.

The planner reads sessions the same way `LayoutPomo` and `CheckIns` do: `Sessionizer.build(store.events(now - 8 days, now), now)`. From sessions, existing helpers give:

- `Analytics.daily(sessions, zone)` returns `AppDay(day, pkg, foregroundMs, opens, checks)`. `checks` counts opens shorter than `Analytics.CHECK_MS`, the "just checking" habit.
- `Analytics.lateNightMs(sessions, zone, fromHour, toHour)` for late night use. Use the existing wind-down hour (`AgentContext.windDownHour`, default 23) to 5.
- `Analytics.bursts(...)` for repeat opens (same app opened 4 or more times with gaps under 10 minutes), as in `TimeWaste.reopenLoop`.

### 1.2 The time-waste rules already in the code

`domain/TimeWaste.kt` has four pure rules: `lateNightScroll` (20 min or more between 23 and 5), `reopenLoop` (4 or more opens in 10 minute gaps, within an hour), `longSession` (45 min or more in one go), `heavyDay` (today at least 1.5 times the 7 day average and 45 min more). Each skips ESSENTIAL and FOCUS apps and anything with "launcher" or ".home" in the package. Auto-tidy reuses these as evidence, not as the whole decision:

- It calls `TimeWaste.evaluate` for the last 8 days and records which rule fired for which package. A fired rule adds to the score and becomes the "why" fact. It does not replace the weekly numbers, because those rules look at the last hour or three, and tidy needs a week.
- It reuses `TimeWaste`'s `ok()` filter idea (flaggable roles only). Copy the launcher name check as a shared function so the planner never touches a launcher.

### 1.3 App kind: ApplicationInfo.category plus a small on-phone list

Today `AgentRunner.categories()` maps `ApplicationInfo.category` to one of social, video, game, news, productivity, maps, other, and `RoleModel` turns that into AppRole (DISTRACTION for social, video, game, news; FOCUS for productivity and maps; NEUTRAL otherwise). Two gaps matter for tidy: many apps report `CATEGORY_UNDEFINED`, and the role is too coarse (shopping, audio, messages all land in NEUTRAL).

New pure type `AppKind` in `domain/TidyKinds.kt`: VIDEO, SOCIAL, GAME, NEWS, SHOPPING, MESSAGES, WORK, TOOL, OTHER. It is decided in this order, first match wins:

1. User override stored in meta (`tidy.kind.<pkg>`), set from Deck. Wins over everything.
2. Essentials (dock apps), the phone app, messages and contacts, maps, the launcher, Settings, camera, clock: kind MESSAGES or TOOL, which are protected (section 2.2).
3. `ApplicationInfo.category` when it is not undefined: SOCIAL, VIDEO, GAME, NEWS, PRODUCTIVITY (WORK), MAPS (TOOL), AUDIO (OTHER, never a tidy target), IMAGE (TOOL).
4. A small list shipped in the app, `res/raw/app_kinds.txt`, about 60 lines of `package_or_prefix=kind`. It covers the common apps whose category is undefined. This is data, never shown in UI copy, so the no-brand rule for copy is not affected.
5. Keyword fallback on the lowercase package and label: "video", "tube", "stream", "tv" give VIDEO; "social", "chat" only when the package has no known messages prefix, "game", "games", "play" with the games category hint give GAME; "shop", "store", "mart" give SHOPPING.
6. Otherwise OTHER.

Shopping and OTHER count as weaker targets (weights in 2.1). A wrong kind is never silent: the "why" line says the kind in words ("a video app"), and the history row has "Not a video app" which sets the override.

### 1.4 Late night use and repeat opens

Late night minutes per app over 7 days and repeat open count (`AppDay.checks` per day, plus `bursts`) feed the score as small bonuses (2.1).

### 1.5 The person's goals from onboarding

`Onboarding.GOALS` (meta `ob.goals`) holds ids from `OnboardingCopy.GOALS`: for example `focus`, `time`, `scroll`, `sleep`, `tasks`, `find`. Read once, as a set. Use:

- `scroll`, `time`, or `focus` in the set: sink weight times 1.25 (the person asked for this kind of help).
- `sleep`: late night bonus times 2.
- None of `scroll`, `time`, `focus`, `sleep`: the mode still works, but the turn-on primer says "You did not pick a goal about screen time. I will go gently." and the weights stay at 1.0. A user with only `tasks` or `find` is never tidied faster.
- Goal text the person typed in Deck (MemKind.GOAL) is not read by the planner. It is only added to the why line when a model words it (2.4), and then only the person's own goal words, which never leave the phone unless cloud summary is on.

## 2. Decision: a pure, testable function

### 2.1 Types and signature

New file `domain/TidyPlan.kt`. No Android, no clock, no random, no IO. Everything is passed in.

```
enum class TidyAction { SUGGEST, HAUNT, OFF_HOME }
enum class TidyLevel { SUGGEST, HAUNT, OFF_HOME }        // what the person allowed (max action)

data class TidyApp(
    val pkg: String, val label: String, val kind: AppKind, val role: AppRole,
    val onHome: Boolean,            // on the home grid or dock right now
    val inDock: Boolean,
    val haunted: Boolean,
    val addedToHomeAt: Long?,       // when the person put it on home (null if unknown)
)
data class TidyUse(
    val pkg: String,
    val avgDayMs: Long,             // average foreground per day over the days with data, last 7
    val todayMs: Long,
    val lateNightMs7: Long,         // windDown..05:00 over 7 days
    val checksPerDay: Double,
    val rules: Set<String>,         // TimeWaste rule ids that fired for this pkg
    val daysWithData: Int,
)
data class TidyConfig(
    val level: TidyLevel, val maxPerDay: Int,       // 1 or 2, hard cap 2
    val goals: Set<String>, val now: Long, val zone: ZoneId,
    val quiet: Boolean,                              // inside quiet hours: plan returns empty
    val doneToday: Int,                              // actions already taken today
    val activeTidied: Int,                           // apps currently haunted or moved off by tidy
)
data class TidyState(                               // from tables, per pkg
    val never: Set<String>, val coolUntil: Map<String, Long>,
    val hauntedSince: Map<String, Long>,             // only apps tidy itself haunted
)
data class TidyChoice(val pkg: String, val action: TidyAction, val score: Double, val why: TidyWhy)
data class TidyWhy(val rule: String, val facts: Map<String, String>)   // facts are numbers and labels only

object TidyPlan {
    fun plan(apps: List<TidyApp>, use: Map<String, TidyUse>, state: TidyState, cfg: TidyConfig): List<TidyChoice>
    fun score(app: TidyApp, u: TidyUse, goals: Set<String>): Double
    fun eligible(app: TidyApp, u: TidyUse, state: TidyState, cfg: TidyConfig): Boolean
    fun nextAction(app: TidyApp, level: TidyLevel, hauntedDays: Int, stillHeavy: Boolean): TidyAction
}
```

### 2.2 Who is never touched (eligible)

An app is not a candidate when any of these is true:

- It is in the `never` set (the per-app "Never touch this app" choice).
- It is in the dock, or its kind is MESSAGES, WORK or TOOL, or its role is ESSENTIAL or FOCUS. (A person's own work apps are never tidied.)
- It is a launcher (shared name check) or Pomo itself.
- It has an enabled daily limit in `limits` (the person already chose a rule for it; tidy does not stack on top).
- The person put it on home in the last 14 days (`addedToHomeAt`). They just chose it.
- It is cooling down (`coolUntil[pkg] > now`): see 2.5.
- Fewer than 3 days of data (`daysWithData < 3`). A new install or new Usage access never tidies on day one.
- It is not on home. A haunt or an off-home move has no meaning for an app that is already only in All apps, so the planner returns nothing for it.

Pomo reads `ESSENTIAL` from the dock, as `AgentRunner` and `LayoutPomo` already do.

### 2.3 Score and ranking

Time in minutes, `d = avgDayMs / 60000`.

```
kindWeight: GAME 1.0, SOCIAL 1.0, VIDEO 1.0, NEWS 0.7, SHOPPING 0.6, OTHER 0.3, others 0
timeTerm   = min(d / 60, 1.5) * kindWeight
lateTerm   = min(lateNightMs7 / (7 * 20 min), 1.0) * 0.4 * (2 if goal sleep else 1) * (kindWeight > 0 ? 1 : 0)
checkTerm  = min(checksPerDay / 30, 1.0) * 0.3 * (kindWeight > 0 ? 1 : 0)
ruleTerm   = 0.15 for each fired TimeWaste rule, at most 0.3
goalMul    = 1.25 if goals has scroll, time or focus, else 1.0
score      = (timeTerm + lateTerm + checkTerm + ruleTerm) * goalMul
```

Threshold to be a candidate: `d >= 30` minutes a day, or `checksPerDay >= 20`, and `score >= 0.5`. Both numbers are constants in one object so a test and a later tune change one place. These match the existing feel: check-ins flag 45 minute sessions, `LayoutSuggest.SINK_MS` is 60 min a week (very low), `CheckingHabitAgent` is 15 checks a day. 30 min a day and 20 checks are deliberately higher than those, because tidy changes the home screen.

Ranking: sort by score descending, ties by `avgDayMs` descending, then by package name (so the same input gives the same output).

### 2.4 How many, and which action

- `plan` returns at most `min(cfg.maxPerDay, 2) - cfg.doneToday` choices, never below zero, and nothing when `cfg.quiet` is true.
- At most 3 apps may be in the "tidied now" state at once (`activeTidied`). A fourth waits until one is undone, put back or its cool down ends. This keeps home from turning into a different phone.
- `nextAction` ladder, capped by the person's level:
  1. Not yet haunted by tidy: HAUNT if level is HAUNT or OFF_HOME, else SUGGEST.
  2. Haunted by tidy for 7 or more days, and the app is still heavy (`d >= 30` or score still at least 0.5): OFF_HOME if level is OFF_HOME, else it stays haunted and gets no new action.
  3. An app already moved off home is never touched again by tidy.
- SUGGEST means: Pomo says the line with a button "Haunt it" (and "Not now"). Nothing changes until a tap. The button's tap uses the existing haunt path.
- HAUNT uses the existing `setHaunted(app, true)` path in `HomeViewModel` (stores the base order once, `haunt.base`, flees by `HauntMove.flee`, records `haunt_spot`). The tidy journal row records `was_haunted = 0`, so Undo calls the existing Stop haunting path (`restoreHome`, `HauntStop.one`).
- OFF_HOME: if home is in favourites mode (`favMode`), it is `removeFromHome`'s effect, saved with `LayoutStore.replace` so the person's own 24 hour Undo is not overwritten (same reason H3 uses `replace`). If home is not in favourites mode (every app is in the grid), it moves the app to the end of the last page using `LayoutSuggest.arrange(grid, caps, sinks, work = empty)`. In both cases an app that tidy had haunted is first stopped through the Stop haunting path, so the haunt base is restored before the move.

`plan` also returns the "why" as data: `TidyWhy.rule` is one of `time`, `late`, `checks`, `reopen`, `long` and `facts` has `label`, `min` (average a day), `late` (minutes after wind-down, only when it drove the choice), `opens`, `kind` (word), `days` (days of data). These are the same shape as `WasteHit.facts` and `QueuedLine.facts`.

### 2.5 Cooling down and learning from Undo

- After a tidy action on an app: `coolUntil = now + 7 days`.
- After the person presses Undo on that action: `coolUntil = now + 14 days`.
- A second Undo on the same app: Pomo asks once, in the bubble, "Leave Name alone from now on?" with "Yes, leave it" (adds to `never`) and "Not yet". No auto change without the person tapping.
- If the person opens a haunted app by long-press three times in a week, nothing changes. Haunt already has that built in and the effect agent (`HauntEffectAgent`) reports it.

### 2.6 Where the model adds the "why" line, and the rule-only path

The decision never uses a model. The model only words the bubble line about a decision already made. This follows the v1.5 live line design (`LiveAi.line`, `LineKind`, `FactLines`).

- New `LineKind.TIDY` and a `FactLines.of(LineKind.TIDY, facts)` rule path. The rule path always returns a plain sentence from the facts, for example: "I haunted Name. It took about 70 minutes a day this week, most of it late at night." and for SUGGEST: "Name took about 70 minutes a day this week. Want me to haunt it?" The change is always named, with or without a model.
- On-device model on the phone: `LiveAi.line` rewords it in Pomo's voice from the facts. Existing rules apply: one or two sentences, asks never orders, never says it is a doctor, no brand names beyond the app's own label.
- No on-device model, cloud usage summary off: the rule path text is used as is. (Tidy is the one place where the "quiet bubble, never a canned sentence" rule from `HomeViewModel` line 480 does not apply: a change to the person's home must always be explained in words, so the fact sentence is shown.)
- No on-device model, cloud usage summary on (`CloudSummary.isOn`): the line may be reworded in the cloud. The request carries only what `CloudSummary` already allows: the short digest text, plus the facts of this one change (app label, kind, minutes a day, late minutes). No package names, no event lists, no goal text. If the cloud fails or is slow (more than 4 seconds), the rule path text is used. The change itself never waits for the model: it is applied, then the line is shown, and if the reworded line arrives within 4 seconds it replaces the plain one in place.
- Copy rules for all lines: plain words, no em dashes, no arrows, no brand names other than the person's own app label.

## 3. Schedule

### 3.1 Two triggers, one safe path

MIUI and similar phones hold back WorkManager (documented in `docs/work/haunt-h3-done.md`: the Redmi had no `haunt.roams` entry because the worker never ran). So:

1. WorkManager periodic job `pomo-tidy`, every 6 hours, `setRequiresBatteryNotLow(true)`, unique work with `KEEP`, scheduled only while the mode is on (cancel when it turns off or on Delete everything). It only decides. It never changes the layout and never says anything. It writes the proposal to meta `tidy.pending` (a list of at most 2 `TidyChoice` rows as `pkg\taction\tk=v;k=v`, same encoding style as `CheckIn.encode`).
2. Run on home show: when the home screen resumes (the same hook that runs the home roam from H3), if the last decision is older than 6 hours or `tidy.pending` is not empty, then: (a) if no pending, compute a plan now (cheap: a week of events), (b) apply the pending choices. This path is what actually works on the Redmi.

Decision and apply are separate on purpose. The worker can run at 3 in the night and the person sees the change only when they look at home, with the line next to it. Nothing moves while they are in another app.

### 3.2 When a change may be applied (all must be true)

- The mode is on and Usage access is on.
- Home is the resumed screen, not in edit mode, not searching, not dragging, no chat or sheet open, and no haunt trip in progress. Wait 1.5 seconds after resume (the same settle time as the home roam) and re-check.
- Outside quiet hours. Quiet hours are from the wind-down hour (default 23) to 07:00, local time. During quiet hours nothing is applied, and pending stays pending until the morning.
- Today's applied count is below `maxPerDay` (meta `tidy.day` as `YYYY-MM-DD:n`, same pattern as `CheckIn.runsToday`).
- At least 4 hours since the last applied change (meta `tidy.last_apply`), so two changes are not seen back to back.
- `activeTidied` is below 3.
- Pomo's bubble is not already showing a prompt. If it is, wait for the next resume.

### 3.3 Caps and battery

- At most 4 planning runs a day from the worker (meta `tidy.runs`, reuse `CheckIn.runsToday` and `bumpRuns` logic with a different key). The home show path plans at most once per 6 hours.
- Planning reads 8 days of events, the same cost as `CheckIns.run`. No wake locks, no foreground service, no exact alarms, no network. Battery not low is required for the worker only.
- Applying moves one app at a time. A haunt change reuses the existing 1.7 second ghost trip. Reduced motion or animations off: the same fade-in as H3.

### 3.4 First day

On turning the mode on, nothing changes right away. Pomo says what it will look at and when it will first speak: "I will look at your week and tell you tomorrow morning if one app is worth calming down." The first possible change is the next morning (not in quiet hours), and only if there are at least 3 days of data. If there are 3 or more days already (Usage access was on before), the first change can come at the next home show outside quiet hours, no sooner than 1 hour after turning on.

## 4. What the person sees

### 4.1 Turning it on (Deck, Look tab)

A new row under the haunted apps count in `LookPage` (file `ui/Deck.kt`): title "Let Pomo tidy my home", a switch, and one line under it. Off: "Off. Pomo never changes your home on its own." On: "On. Pomo may calm down one or two apps a day. Every change has Undo."

Turning the switch on opens the primer (a Pomo bubble prompt, same style as `CloudSummary.PRIMER`, or a Deck sheet when Deck is open):

> I can look at which apps take most of your day, on this phone only. Each day I may calm down one or two of them. You see every change and can undo it. Apps never go away, they stay in All apps and search. How far may I go?

Three buttons, the person must pick one: "Only suggest", "Haunt them", "Haunt, then move off home". There is also "Not now". The default is not pre-selected, so the person decides. Under the buttons, one line: "This needs Usage access. It stays on this phone."

If Usage access is off, the same primer first goes through the existing Usage access primer, and the switch stays off until access is granted.

### 4.2 The bubble line when a change happens

One Pomo bubble line per change, in the speech bubble, with a button row:

- HAUNT: "I haunted Name. About 70 minutes a day this week, most late at night." Buttons: "Undo" (primary), "Leave Name alone".
- OFF_HOME: "I moved Name off home. It is in All apps and search. About 70 minutes a day." Buttons: "Undo", "Leave Name alone".
- SUGGEST: "Name took about 70 minutes a day. Want me to haunt it?" Buttons: "Haunt it", "Not now".

"Undo" is one tap, calls the journal Undo for that row (4.4), and the bubble says "Put back." "Leave Name alone" adds the app to `never` and undoes the change if one was made. Line life is the existing `UNDO_LINE_MS`. The line is also kept in the history, so missing it costs nothing. No notification is ever posted for a tidy change (the person is not looking at home, so nothing changes until they are).

The line text and mood: Pomo mood CALM, not SPOOKY, for tidy lines (the haunt itself still shows its ghost trip).

### 4.3 Tidy history (Deck, Look tab)

A "Tidy history" list under the switch, newest first, at most 30 days, each row:

- App icon and name, the kind in words ("video app"), what was done ("Haunted", "Moved off home", "Suggested"), the date, and the reason line from the facts.
- Buttons per row: "Undo" (when not undone and the change is still in effect), "Leave alone" (adds to never), and "Not a video app" style correction (sets the kind override, 1.3). An undone row shows "Put back on Date".
- An "Apps I leave alone" section: list of `never` apps with "Allow tidy again" for each.
- A footer line: "Removed apps are in All apps and search."

The history uses a new composable `TidyHistory` in a new file `ui/TidyHistory.kt`, called from `LookPage`. Row Undo has no 24 hour limit (unlike `LayoutStore.undo`), because putting an app back is always safe.

### 4.4 Undo, exactly

Undo uses the journal row, not `LayoutStore.undo`, so the person's own last edit and its 24 hour Undo are never overwritten. By action:

- HAUNT: the existing Stop haunting path for that app (`restoreHome(pkg, rest)`, `HauntStop.one`, `tracker.wake`). With no other haunted apps, `HauntMove.restoreAll` returns the exact base order. With others still haunted, `HauntMove.restoreOne`. The person's own edit while haunted already replaces the base (H3 rule, "the user's edit wins"), so Undo never undoes a later manual change.
- OFF_HOME in favourites mode: put the app back on home at its old place. The row stores `prev_neighbour` (the key of the app before it on home) and `was_page`. Undo inserts after that neighbour, or at the end of the favourites if the neighbour is gone. Saved with `LayoutStore.replace`.
- OFF_HOME in grid mode: put it after its old neighbour on its old page when that neighbour is still on that page, else at the end of that page's apps. Same rule as `HauntMove.restoreOne`.
- If it was haunted before OFF_HOME, Undo also haunts it again only when the row says `was_haunted = 1`.
- If the app is no longer installed, the row shows "Not installed" and Undo is hidden.
- SUGGEST rows have no Undo.

### 4.5 Never touch this app

- In the app long-press menu (`domain/AppMenu.kt`, shown by home and All apps): a new item "Never touch this app" when the mode is on, and "Let Pomo tidy this app" when it is already on the never list. It sets or clears the `tidy_skip` row.
- In the bubble (4.2) and in Tidy history (4.3).
- It also works when the mode is off, so a person can prepare the list before they turn the mode on. The long-press item is only shown while the mode is on or the list is not empty, to keep the menu short for everyone else.

### 4.6 Turning it off

- The Deck switch off, any time. Pomo asks once: "Put back what I tidied, or keep it as it is?" with "Put it all back" (runs Undo for every row still in effect, newest first) and "Keep it". Either way the mode stops, the worker is cancelled, `tidy.pending` is cleared, and history is kept.
- Also off automatically (paused, with a line in the row, not silently): when Usage access is turned off ("Paused: Usage access is off. Nothing will change.") and when Pomo is not the home app for 14 days. A paused mode resumes when the cause is gone and keeps its settings.

## 5. Data

### 5.1 New tables (schema version 9)

Added to `domain/Schema.kt` as `tidy` statements, `VERSION = 9`, `upgrade()` gets `if (old < 9 && new >= 9) addAll(tidy)`. Each statement only creates, so the upgrade keeps all data.

```
CREATE TABLE IF NOT EXISTS tidy_log(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  at INTEGER NOT NULL,
  pkg TEXT NOT NULL,
  label TEXT NOT NULL,
  kind TEXT NOT NULL,             -- AppKind name at the time
  action TEXT NOT NULL,           -- SUGGEST, HAUNT, OFF_HOME
  why TEXT NOT NULL,              -- rule and facts, k=v joined by semicolons
  was_haunted INTEGER NOT NULL,   -- 1 when the app was haunted by the person before this change
  was_fav INTEGER NOT NULL,       -- 1 when it was on home in favourites mode
  prev_neighbour TEXT NOT NULL DEFAULT '',
  was_page INTEGER NOT NULL DEFAULT 0,
  undone_at INTEGER NOT NULL DEFAULT 0,
  accepted INTEGER NOT NULL DEFAULT 0   -- SUGGEST rows: 1 when the person tapped Haunt it
)
CREATE INDEX IF NOT EXISTS tidy_log_at ON tidy_log(at)
CREATE TABLE IF NOT EXISTS tidy_skip(
  pkg TEXT PRIMARY KEY,
  mode TEXT NOT NULL,             -- never | cool
  until INTEGER NOT NULL DEFAULT 0,
  undos INTEGER NOT NULL DEFAULT 0
)
```

`val TIDY_TABLES = listOf("tidy_log", "tidy_skip")`. Package names and app labels are stored on the phone only, in the same database as `events`.

### 5.2 New meta keys (all start with `tidy.`)

`tidy.on` ("1" or absent), `tidy.level` (SUGGEST, HAUNT, OFF_HOME), `tidy.max` ("1" or "2"), `tidy.pending`, `tidy.runs` (day:count), `tidy.day` (day:applied count), `tidy.last_apply`, `tidy.last_plan`, `tidy.kind.<pkg>` (override), `tidy.paused` (reason or absent), `tidy.offered` (the primer was answered). Prefix `tidy.` is used so one `clearMeta("tidy.")` removes all of them.

### 5.3 Delete everything

- `SqliteUsageStore.wipe()` adds `Schema.TIDY_TABLES` to the list it deletes (it already deletes `AGENT_TABLES` and `WIDGET_TABLES` this way).
- `HomeViewModel.deleteAll()` adds `store.clearMeta("tidy.")` next to `store.clearMeta("w.")`, and cancels the `pomo-tidy` unique work.
- The mode is therefore off again after Delete everything, like `live.cloud`. The privacy page count list (`PrivacyCopy.countLines`) gets one line, "Tidy history", with the row count, and `PrivacyCopy.onPhone` lists "what Pomo tidied and why" so the person can see this is stored.
- The layout table is already handled by the existing delete path. A test confirms the layout is not left pointing at a tidy state.

### 5.4 Migration and tests

- `Schema.upgrade(8, 9)` returns exactly the two tables and the index, and `upgrade(1, 9)` includes them. `fresh()` includes them.
- On the Redmi, `adb install -r` over the existing debug build: usage.db goes from version 8 to 9 with all events kept (compare `events` row count before and after, as the earlier install reports did).

## 6. Failure cases, with the copy Pomo uses

Copy is plain, short, no em dashes, no arrows.

| Case | What happens | Line or row text |
|---|---|---|
| Usage access off, or taken away | The mode is paused, nothing changes, the switch stays where it was, row shows why | "Paused: Usage access is off. Nothing will change." Button "Turn on access" |
| Fewer than 3 days of data | No plan | Row: "Still learning. I need a few more days." (Deck only, no bubble) |
| The worker never runs (MIUI) | The home show path plans and applies | No text. Deck row shows "Last looked: today 09:12" so the person can see it works |
| Phone has no on-device model | Rule path wording | The plain fact sentence (2.6) |
| Cloud is slow or fails | Plain sentence stays | None |
| App cannot be found on the grid (uninstalled, on another page, in a folder) | Choice skipped, next best app used | None, logged in `tidy.last_plan` for tests |
| Haunt has nowhere to go (page has one app) | HAUNT downgrades to SUGGEST for that app | "Name took about 70 minutes a day. I could not haunt it here. Want to move it off home instead?" only when level is OFF_HOME, else no line |
| Person edited the layout while a change is pending | Pending is dropped and re-planned at the next home show | None |
| Undo of OFF_HOME but the old neighbour is gone | App goes to the end of its old page | "Put back at the end of the page." |
| Undo but the app was uninstalled | Row says "Not installed" | Row text only |
| Planner returns nothing | Nothing is said. Pomo does not announce that it did nothing | None |
| Database error while writing the journal | The layout change is not made (journal first, then change) and the run is skipped | None. If it repeats 3 days in a row, the Deck row shows "Tidy is not working right now. Your home was not changed." |
| Person turns mode on with no goal about screen time | Works, but gentle (1.1 weights) | Primer line in 4.1 |
| Another launcher becomes the home app | Mode pauses after 14 days | "Paused: Pomo is not your home app." |

Order of writes for every applied change: journal row first, then the layout or haunt change, then the bubble line. If the change fails after the journal row, the row is deleted. This is so Undo never points at something that did not happen.

## 7. Files, owners, tests, emulator checks

Owner names are roles (this repo has one app team): P = pure domain worker, D = data and background worker, U = UI worker, Q = QA worker.

| File (under `android/app/src/main/java/com/ajstudio/pomodecklauncher/`) | New or changed | Owner | What |
|---|---|---|---|
| `domain/TidyKinds.kt` | new | P | `AppKind`, `kindOf(...)` with the order in 1.3 |
| `domain/TidyPlan.kt` | new | P | Types, `plan`, `score`, `eligible`, `nextAction`, constants |
| `domain/TidyCopy.kt` | new | P | Primer, lines, button labels, failure copy, `FactLines` rules for `LineKind.TIDY` |
| `domain/Schema.kt` | changed | D | Version 9, `tidy` statements, `TIDY_TABLES` |
| `domain/Store.kt` | changed | D | `UsageStore` interface: tidy log and skip calls; `InMemoryStore` copies |
| `data/SqliteUsageStore.kt` | changed | D | Implement the calls, add tables to `wipe()` |
| `data/AutoTidy.kt` | new | D | Gather inputs (sessions, roles, kinds, home state), call `TidyPlan.plan`, write `tidy.pending`; `TidyWorker`; `schedule` and `cancel` |
| `res/raw/app_kinds.txt` | new | D | The small package list (about 60 lines) |
| `PomoApp.kt` | changed | D | Schedule the worker when the mode is on |
| `HomeViewModel.kt` | changed | U | Apply on home show, journal write, Undo by row, `SayAction.TidyUndo`, `TidyNever`, `TidyHaunt`; `deleteAll` additions; reuse `setHaunted`, `removeFromHome`, `commitLayout` internals via a `replace`-based helper |
| `home/LayoutSuggest.kt` | reuse only | U | `arrange` for grid-mode OFF_HOME (no change expected) |
| `domain/AppMenu.kt` | changed | U | "Never touch this app" and "Let Pomo tidy this app" |
| `ui/Deck.kt` | changed | U | The switch row and primer in `LookPage`, paused state row |
| `ui/TidyHistory.kt` | new | U | History list, Never list, row buttons |
| `ui/PomoBubble.kt` | changed | U | Button rows for the tidy lines (uses the existing button model) |
| `ai/LiveAi.kt`, `domain/LiveLines.kt` | changed | U | `LineKind.TIDY`, facts allowed list for cloud (label, kind, minutes only) |
| `domain/CloudSummary.kt`, `PrivacyCopy` | changed | U | Privacy page lines (5.3) |
| `domain/Onboarding.kt` | read only | P | Goal ids; no change |

### 7.1 Unit tests (JVM, `android/app/src/test/...`)

- `TidyPlanTest`: ranking is stable and deterministic; the same input gives the same output; thresholds (29 vs 30 minutes, 19 vs 20 checks); `never`, dock, MESSAGES, WORK, TOOL, launcher, limit-set apps never chosen; added-to-home in the last 14 days skipped; under 3 days of data returns nothing; quiet hours return nothing; `maxPerDay` 1 and 2, hard cap 2, `doneToday` reduces the count; `activeTidied` 3 blocks; goal multiplier and sleep goal; no screen-time goal leaves weights at 1.0; ladder (HAUNT first, OFF_HOME only after 7 days and only at level OFF_HOME, never at level HAUNT); an app already off home is not chosen again; cool down 7 and 14 days.
- `TidyKindsTest`: order of rules (override, protected, category, list, keywords, other); undefined category falls to the list; wrong keyword guards.
- `TidyCopyTest`: every line has no em dash and no arrow; no brand names in the fixed copy; fact sentences use only given numbers; lines are one or two sentences.
- `SchemaV9Test`: `upgrade(8, 9)`, `upgrade(1, 9)`, `fresh()`, `TIDY_TABLES` lists every new table, `VERSION == 9`.
- `TidyJournalTest` (with `InMemoryStore`): write journal first, then change; failed change removes the row; Undo by row for HAUNT, OFF_HOME in favourites mode, OFF_HOME in grid mode (neighbour present and gone); Undo never touches `LayoutStore` UNDO keys; second Undo asks for never; `wipe` clears both tables; `clearMeta("tidy.")` clears all keys and leaves `live.cloud` alone.
- `TidyApplyGateTest`: the apply gate (3.2) as a pure function: each condition false blocks, all true allows.
- `TidyLineTest`: rule path text when no model; cloud path allowed only when `live.cloud` is on, and the facts it sends hold no package name.
- Existing tests to keep green: `HauntMoveTest`, `LayoutStoreTest`, `LayoutSuggestTest`, `HomeFavTest`, `CloudSummaryTest`, `SchemaV7Test`. `SchemaV7Test` may need its expected version updated.

Expected count: about 60 new tests.

### 7.2 Emulator checks (qa_pomo, debug build, one bounded wait then one capture, no screenshot loops)

1. Fresh install path: switch off by default, no worker scheduled (`adb shell dumpsys jobscheduler` has no `pomo-tidy`).
2. Turn on without Usage access: the access primer shows first and the switch stays off.
3. With Usage access and seeded usage (debug only: insert `events` rows with `run-as` and sqlite3, or a debug-only seeding intent that is not in the release build): turn on, pick "Haunt them", background the app, bring home back. Outside quiet hours: one app is haunted, the bubble line names it with a reason, Undo is in the line.
4. Press Undo: the grid order equals the order before (compare uiautomator bounds, as H3 did). The person's own Undo row in edit mode is unchanged.
5. Level "Haunt, then move off home": set the clock forward 8 days (emulator date change), the app moves off home, it is found in All apps and in search, Undo returns it to its old place.
6. Never touch: long-press menu item works, the app is skipped on the next plan, and appears in "Apps I leave alone".
7. Quiet hours: set the clock to 23:30, the pending change waits, and applies at 07:05.
8. Two undos on one app: the "Leave alone" ask shows once.
9. Usage access revoked: the row shows "Paused", nothing changes, then restored.
10. Delete everything: both tables empty, `tidy.` meta gone, the mode off, the job cancelled.
11. Upgrade: install the version 1.5 build, add data, `adb install -r` the new build: usage.db version 9, row counts kept.
12. Reduced motion and animations off: the change is shown with the fade, no ghost trip.
13. Redmi: install over the existing app, keep usage.db, open home, read `tidy.last_plan` through a debug dump or the Deck row "Last looked". No taps (MIUI blocks adb input), the owner checks the line and Undo by hand.

## 8. Effort in hours

| Slice | Hours |
|---|---|
| S1 Pure planner, kinds, copy, and their tests (`TidyPlan`, `TidyKinds`, `TidyCopy`) | 7 |
| S2 Schema v9, store calls, wipe, migration, journal tests | 3 |
| S3 Gather inputs, worker, schedule, home show hook, apply gate, apply and Undo by row | 7 |
| S4 UI: Deck switch and primer, bubble buttons, history, never list, menu item, privacy lines | 7 |
| S5 Live line (`LineKind.TIDY`), rule fallback, cloud facts limit | 2 |
| S6 Emulator checks, Redmi install check, fixes | 5 |
| Total | 31 |

S1 and S2 can run in parallel. S3 needs both. S4 needs S3 for the actions but can start with fake data. S5 can run after S1. S6 is last. With two workers, about 3 working days.

## 9. Decisions made in this spec (the owner can change any)

- Level is chosen by the person at turn on, no default pre-selected.
- At most 1 change a day by default, 2 as the top setting, never more.
- At most 3 apps tidied at once.
- Decide in the background, apply only when home is shown, never in quiet hours (wind-down hour to 07:00).
- Tidy never uses the Hide list and never uses `LayoutStore.commit`, so the person's own Undo is left alone.
- No notification for tidy changes.
- Never touched: dock apps, messages, work and tool apps, apps with a limit, apps added to home in the last 14 days.

## 10. Not checked, and risks

- Nothing was run on a device or emulator for this spec. Thresholds (30 minutes a day, 20 checks, score 0.5) are reasoned from the existing rules and are not tuned on real usage. Plan on tuning after a week of the owner's own data.
- I did not read `domain/AppMenu.kt`, `PrivacyCopy`, `DeleteAll.run`, or the Deck `LookPage` body in full. The file list names where changes go from the code I did read. The first step of S4 and S2 is to confirm these names and that `DeleteAll.run` does not already clear `layout` rows in a way that conflicts with 5.3.
- The `ApplicationInfo.category` mapping misses finance, health and shopping categories in `AgentRunner.categories`; the list file and keywords cover part of that. A wrong kind is possible and the history row has a correction.
- Grid mode (not favourites) OFF_HOME moves the app to the last page, which is still on home pages. This is weaker than favourites mode. If the owner wants a real "off home" in grid mode, that is a switch to favourites mode, which is a larger change and is not included.
- Haunt interacts with the single stored `haunt.base`. Tidy adds more haunts from the same path, so the "stop one while others stay haunted" case (`restoreOne`) is hit more often than before. The existing tests cover it, but a long run on a device was not done in H3 either.
- The apply-on-resume timing depends on the home screen resume hook added in H3 (`HomeViewModel` roam on show). Its exact name should be confirmed before S3.
