# Widget Studio: tasks

Run the slices one after another. Unit tests are written before the code they cover. Each slice ends with the emulator list in section 12.2 of the design doc and a note in `docs/work/widget-wN-done.md`. Do not touch `home/GhostHop.kt`, `ui/Haunted.kt` or `HauntStop`. Check `git log` on `HomeViewModel.kt`, `ui/HomeScreen.kt`, `ui/PomoBubble.kt` and `domain/Speech.kt` before editing them.

## W1. Studio core, templates, drawing (no cloud)
- [ ] 0. Step 0 owner, one commit: `Schema.VERSION = 7`, all widget and connector tables, `WIDGET_TABLES`, store DAO functions, version 1.5 / code 16. Update `SchemaTest` and add a v6 fixture upgrade test.
- [ ] 1. Tests first: `WidgetGridTest`, `WidgetSpecParseTest`, `WidgetValidatorTest`, `WidgetCalcTest`, `WidgetEngineTest`, `WidgetDryRunTest`, `TemplatesTest`, `TemplateMatchTest`, `WidgetMigrationTest`, `DeleteAllTest`, `CopyScanTest`.
- [ ] 2. `WidgetSpec`, `WidgetValidator`, `WidgetCalc`, `WidgetEngine` (pure), `WidgetRunner`.
- [ ] 3. Six templates (API card hidden until W3), `TemplateMatch` (lane R).
- [ ] 4. `WidgetUi` renderer and the five frames.
- [ ] 5. Widgets page, empty state, page dots, Drafts, first run help.
- [ ] 6. Draw mode (snap, guides, presets, overlap line), Ask sheet, Preview, Place.
- [ ] 7. Home owner commit: pager count and dots in `HomeScreen.kt`, Add widget pill and edge cap and widget edit layer in `EditMode.kt`.
- [ ] 8. Move, resize, delete with Undo, frame picker, data choice sheet.
- [ ] 9. Delete everything clears widget data. Settings rows for Widget Studio and tips.
- [ ] 10. Emulator list W1, Redmi upgrade check, done note.

## W2. Quick chat and the cloud builder
- [ ] 1. Quick chat in the bubble (tests first: `QuickChatTest`). Settings switch. Ships alone.
- [ ] 2. Compile check: `generationConfig` with `OnDeviceConfig` on one model. Live schema check. Record fallbacks used.
- [ ] 3. `Job.WIDGET`, `DEFAULT_JOBS`, `HybridAi.buildWidget`, `WidgetSchema`, `WidgetPrompts`.
- [ ] 4. Tests first: `PromptPrivacyTest`, `RepairLoopTest`. Then `RepairLoop`, daily cap.
- [ ] 5. Consent sheet, build placeholder, `BuildWorker`, notification channel and copy.
- [ ] 6. Lane D (`TemplateFill`), edit by request, `widget_old` Undo.
- [ ] 7. Emulator list W2 with a fake model reply, Redmi check, done note.

## W3. HTTP connections
- [ ] 1. Tests first: `ConnectorGuardTest`, `JsonPointerMapTest`, `KeyVaultTest`.
- [ ] 2. `KeyVault`, `ConnectorHttp`, pointer mapping, call step in the engine and validator (`E_CONN`, `E_FEED`).
- [ ] 3. Connections screens, API card template, schedules, lazy refresh, caps.
- [ ] 4. Connector shape in the build prompt after Send. Extend `PromptPrivacyTest`.
- [ ] 5. Error strips for every HTTP line in section 11.
- [ ] 6. Emulator list W3, key never in logcat or files, done note.

## W4. MCP connections
- [ ] 1. Tests first: `McpClientTest`.
- [ ] 2. `McpClient` (initialize, tools/list, tools/call, JSON and SSE replies, session id), token storage.
- [ ] 3. Setup screen, tool picker, `call kind mcp`, write tool Confirm, result mapping, prompt additions.
- [ ] 4. Emulator list W4 with a local test server, done note.

## Cut until after v1.5
- [ ] OAuth for MCP, calendar and contacts sources, charts and images, sharing and import, widgets on page 0, system widgets, links between widgets, model chosen tool calls, exact alarms, LAN access, voice input for the Ask sheet.
