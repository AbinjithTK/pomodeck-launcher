# Local agents: tasks

- [x] 1. Usage store interface, in-memory double, SQLite store
- [x] 2. Usage ingest from Usage Access
- [x] 3. Sessionizer (tests: `foreground then background is one session`, `switching apps closes the previous one without a background event`, `screen off closes the open app`, `still open at the end is closed at now`, `missing close is capped at four hours`, `short gaps in the same app merge`, `longer gaps stay separate`, `input order does not matter`, `zero length sessions are dropped`)
- [x] 4. Analytics (tests: `session across midnight is split, open counts on the start day`, `opens under a minute are checks`, `hourly splits at hour boundaries and filters apps`, `bursts find rapid repeated opens`, `late night wraps past midnight`, `role model prefers user choice over category`)
- [x] 5. Agents (tests: `checking habit fires and suggests haunting`, `checking habit ignores essential apps and light use`, `already haunted app gets no haunt suggestion`, `late night agent reports average minutes`, `haunt effect counts changed minds`, `ghosts agent needs at least three ghosts`)
- [x] 6. Orchestrator with failure isolation, cooldown and optional rewording (tests: `orchestrator survives a failing agent, ranks, and applies cooldown`, `orchestrator uses phrasing when it works and keeps own text when it fails`)
- [x] 7. Agent runner wired to home and the on-device reword
- [ ] 8. Watch the agents on a phone over a few days of real use
