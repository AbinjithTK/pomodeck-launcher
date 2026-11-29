# Working on: design

- `domain/Tasks.kt`: `TaskItem`, `TaskStep`, `StepKind`, `StepState`, `TaskEngine.next` (pure), `StepAction` (timer and alarm arguments), `TaskTemplates` (exam plan: one cloud plan, then for each day left, 1 to 5, a wait until 09:00, a 25 minute timer ask, a 30 minute wait and a check-in on the phone), `TaskPrompts` (big and small), `NotifyPolicy`.
- `domain/Schema.kt`: database v4 adds `tasks` and `task_steps`.
- `data/TaskRunner.kt`: `TaskRunner.advance` does what the engine says under a lock. `TaskScheduler` uses WorkManager with one request per wake minute and one `ensure` at app start so waits resume after a restart. `TaskWorker` runs waits and big thinks in the background, never small thinks and never app steps. It posts a notification only for a step that needs the user, once per step, and only with the user's yes.
- `ai/HybridAi.kt`: `askCloud` uses `ONLY_IN_CLOUD` for big thinks. Small thinks use the normal `PREFER_ON_DEVICE` path.
- `actions/Actions.kt`: `StartTask` action and the exam template in `LocalParser`.
- `ui/Deck.kt`: Working on card at the top of Helpers.
- Delete everything on the Privacy page also clears tasks.
