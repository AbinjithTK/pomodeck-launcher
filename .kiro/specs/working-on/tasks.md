# Working on: tasks

- [x] 1. Step model and pure engine (tests: `big think runs any time, small think only with home showing`, `app step always asks the user and never runs by itself`, `wait starts, waits, then is due`, `steps go in order and finished means nothing pending`, `paused, stopped and done tasks do nothing`)
- [x] 2. Waits across daylight saving (test: `wait specs are DST safe and reject bad input`)
- [x] 3. Step arguments (test: `app step arguments parse and unknown ones do not`)
- [x] 4. Exam example (tests: `the exam example runs from plan to done, asking before every app step`, `prepare ask is recognised and others are not`, `the local parser offers the plan instead of sending the text to a model`, `days left follow the named weekday and stay between 1 and 5`, `the plan has one cloud step, waits, app steps and phone check-ins`)
- [x] 5. Prompt caps (tests: `big think prompt carries the goal and the step and nothing else`, `prompts stay far under the on-device budget even with huge input`)
- [x] 6. Status line (test: `status line is plain words`)
- [x] 7. Opt-in notifications (tests: `no notification without the user's yes and, on Android 13, the permission`, `ask once, only for tasks with a wait, never after Not now`)
- [x] 8. Database v4 (tests: `upgrade from 3 to 4 only creates the task tables`, `upgrades never drop, delete or rewrite existing data`, `from version 1 every later table is added in order, and a current database changes nothing`, `version 2 databases get helpers and tasks but not memories again`)
- [x] 9. WorkManager runner, bubble asks and the Deck card
- [ ] 10. Check the full flow by hand on a phone: start, ask, timer opens, check-in, pause, stop
- [ ] 11. Run a real cloud plan and an on-device check-in with the Firebase keys set
