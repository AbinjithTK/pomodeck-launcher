# Remote Config template published (v1.4 T1 follow-up)

Project fb-ailogic26vrt-3305, app com.ajstudio.pomodecklauncher. Not committed. No android code touched.

## Result
Template version **1** published 2026-11-29 20:55:53 UTC through the REST API (PUT, update origin REST_API). Before this the template was empty (`{}`, no ETag), so the PUT used `If-Match: *`. No other parameters existed, so nothing was kept or overwritten.

| Key | Type | Value (equals the code default) | Description |
|---|---|---|---|
| `cloud_model` | STRING | `gemini-3.5-flash-lite` (the `firebase.cloudModel` value in local.properties) | Cloud Gemini model for Pomo when on-device is not used. |
| `ondevice_prompt_token_cap` | NUMBER | `2500` | Max estimated prompt tokens (length/4) for on-device. Range 200 to 8000. |
| `cloud_jobs` | STRING | `line,ask,chat,task` | Jobs allowed to use cloud. `none` turns cloud off. |

App behaviour does not change: the values match the defaults in `AiConfig.kt`.

## How it was verified
1. GET of the server template after the PUT shows the three parameters and `versionNumber` 1.
2. Client fetch endpoint (`POST .../projects/<number>/namespaces/firebase:fetch`, API key header, package header, the app id) returned state `UPDATE`, `templateVersion` 1 and entries: cloud_jobs `line,ask,chat,task`, cloud_model `gemini-3.5-flash-lite`, ondevice_prompt_token_cap `2500`.
Auth for the template calls: `gcloud auth print-access-token` from the active `buildhybrid` configuration (not changed). No keys, tokens or app id are written here.

## Not verified
- No device or emulator check: the app's own `fetchAndActivate` was not run, so the Android SDK path (and that `Routing.of` reads these as expected) is covered only by the REST fetch and the unit tests from T1.
- The fetch used a made-up instance id, so it proves the template is served to this app, not that a real install registered.
- A changed value applies from the next app start (models are built on first use).
