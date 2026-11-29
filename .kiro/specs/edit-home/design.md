# Edit home: design

- `data/LayoutStore.kt`: the saved arrangement (grid order, dock, quick buttons) in the `layout` table, how it meets the apps installed now, and one level of Undo kept 24 hours. New apps go to the end. Uninstalled apps drop out. Loading never writes.
- `home/Reorder.kt`: pure maths for moves, pages, drop slots, side edges and dock moves.
- `home/EditMode.kt`: the edit screen, its own press, hold and drag handler, the quick button row and the five place dock.
- `home/UndoLabel.kt`: names the change Undo reverses. The label is saved in `meta` so it survives a restart.
- `home/LayoutSuggest.kt` (pure) and `agents/LayoutPomo.kt`: reads the last week of usage, only with Usage Access, at most once a day. A calmer page 1: time sinks go to the end, work apps join page 1. At most 5 moves, every move named in words.
- `home/GhostHop.kt` (pure) and `ui/Haunted.kt`: the hop plan and the see-through copy drawn with graphicsLayer only.
- Database version 5 adds the `layout` table with a create-only step.