# Widget Studio: requirements

Full detail: `docs/design/v15-widget-studio.md` (section numbers below point into it).

## Story
As someone who wants a small tool on my home screen that no store app gives me, I want to draw a box, say what I want in my own words, and get a working widget that I can place, change, move and resize, so I do not need to find, install or learn another app.

## Acceptance criteria (EARS)

### Spec and safety
1. THE widget SHALL be a declarative JSON spec (section 2). THE launcher SHALL NOT download, load or evaluate code.
2. THE validator SHALL reject any spec with an unknown key, op, component or type, a reference that does not resolve, a cycle, or a cap over (section 3). It SHALL return at most 5 errors with code, path and reason.
3. WHEN a spec passes validation THE launcher SHALL run every action once on a throwaway state before it is shown (dry run).
4. IF any step of a run fails THEN THE launcher SHALL write nothing from that run (staged commit).
5. THE spec SHALL never hold a host, key, token, header or package name.

### Privacy and cloud
6. Widget rows, vars, inputs, notes, usage data, app lists, keys and tool results SHALL NOT appear in any model prompt.
7. WHEN a build needs the cloud THE launcher SHALL show the exact text to send and wait for Send. Keep it here SHALL send nothing.
8. THE launcher SHALL try, in order: a rules match to a template, the on-device model filling a template, then the cloud after Send.
9. THE chip SHALL show the real source of each build, never a guess.
10. THE launcher SHALL allow at most 5 cloud builds a day, and Remote Config SHALL be able to turn the widget job off.

### Drawing and placing
11. WHEN the person long presses a free cell on a Widgets page, or taps Make a widget or Add widget, THE launcher SHALL start draw mode.
12. THE rectangle SHALL snap to whole cells, 1 to 4 wide and 1 to 4 tall, with cell guides, size presets and a live size label.
13. IF the rectangle overlaps another widget THEN THE launcher SHALL refuse the release with the line "That spot is taken" and SHALL NOT move or resize any other widget.
14. THE widgets SHALL live on their own pages after the last app page. THE launcher SHALL NOT move, hide or reorder any app because of a widget.
15. THE launcher SHALL hold at most 12 placed widgets (3 pages) and 5 drafts.
16. THE build MAY run in the background. WHEN it finishes THE launcher SHALL post a notification if allowed, and SHALL always keep the widget in Drafts. THE person SHALL preview it before it is placed.

### Change, move, resize
17. WHEN the person writes a new request for a widget THE launcher SHALL build, validate and preview it, keep the old spec for 24 hour Undo, and keep entries when ids match or ask when they do not.
18. THE person SHALL be able to move a widget (long press then drag) and resize it (end handle) in edit mode, with snap, overlap refusal and Undo.
19. THE person SHALL pick the frame (Card, Tile, Outline, Green edge, Bare). THE model SHALL NOT.

### Connections
20. THE person MAY add an HTTP API connection (https only, one host, optional key) and, in a later slice, a remote MCP server with a pasted access token.
21. THE key SHALL be stored encrypted with an Android Keystore key, SHALL never be shown after saving, logged, backed up or sent anywhere except in the request to its own host.
22. THE launcher SHALL refuse private, loopback and link local addresses, redirects, non JSON replies and replies over 256 KB.
23. WHEN a tool might change data THE launcher SHALL show a Confirm card each time and SHALL NOT run it from a schedule.
24. THE launcher SHALL add no new permission.

### Bubble and guidance
25. WHEN the person taps Pomo's bubble on home THE launcher SHALL open the ask inside the bubble and answer inline, using the same lanes and consent as the panel ask. Open full chat SHALL stay one tap away.
26. THE launcher SHALL show first run help once per topic, never auto advance, and SHALL offer six templates that work with no cloud.
27. EVERY failure in section 11 SHALL show its plain line and its buttons. No screen SHALL be blank or blocked.

### Data and copy
28. Delete everything on this phone SHALL clear every widget table, every `w.` setting, every connection key and every widget worker.
29. THE database SHALL upgrade from version 6 to 7 by creating tables only, keeping all existing data.
30. Every target SHALL be at least 48dp, 8dp apart. Text SHALL be at least 12sp. Motion SHALL be 0 when animations are off.
31. Copy SHALL have no em dashes, arrows or brand names, and SHALL ask, not order.
32. THE launcher SHALL NOT edit `home/GhostHop.kt`, `ui/Haunted.kt` or `HauntStop` in this work.
