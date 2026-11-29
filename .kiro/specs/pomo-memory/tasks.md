# Pomo memory: tasks

- [x] 1. Database v2 with `memories` table and a safe upgrade (test: `old prefs import once as goal and notes`)
- [x] 2. Memory store and facade (tests: `goal is replaced not stacked and blank clears it`, `forget removes matching told items and not learned ones`, `clearAll wipes everything`)
- [x] 3. Learning weights (tests: `weights move with accept and dismiss and stay in range`, `orchestrator ranks by learned weights`)
- [x] 4. Recall with privacy filter and cap (tests: `cloud recall holds goal text only`, `cloud prompts built by Pomo never carry notes or facts`, `on-device recall may use notes and facts but not learned weights`, `recall stays under the cap with eight long memories`, `empty memory gives empty recall and the no-goal line`)
- [x] 5. Parser commands (test: `remember and forget commands`)
- [x] 6. Phone upgrade from v1 to v2 with 9768 events kept
- [ ] 7. Check typing "remember: ..." and "forget ..." and the accept and dismiss buttons by hand on a phone
