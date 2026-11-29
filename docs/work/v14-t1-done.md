# v1.4 T1: on-device states, enum compare, Remote Config

## SDK findings (read from the jars in F:\DevCache\gradle with javap, not guessed)
- `com.google.firebase.ai.InferenceSource` is a class with constants `ON_DEVICE` and `IN_CLOUD`. `GenerateContentResponse.getInferenceSource()` returns it. Compared with `==` now.
- `GenerativeModel.onDeviceExtension` (nullable) has `checkStatus(): OnDeviceModelStatus`, `download(): Flow<DownloadStatus>`, `warmUp()`. `OnDeviceModelStatus` constants: `UNAVAILABLE`, `DOWNLOADABLE`, `DOWNLOADING`, `AVAILABLE`.
- `DownloadStatus` subclasses: `DownloadStarted`, `DownloadInProgress(totalBytesDownloaded)`, `DownloadCompleted`, `DownloadFailed(exception)`.
- Exceptions (all extend `FirebaseAIException`, a RuntimeException): `QuotaExceededException`, `RequestTimeoutException`, `FirebaseAIOnDeviceNotAvailableException`, `FirebaseAIOnDeviceInvalidRequestException`, `FirebaseAIOnDeviceUnknownException`. The wrapped interop types live in firebase-ai-ondevice-interop and are not on the compile classpath.
- Constructors of `QuotaExceededException` are internal in Kotlin but public in bytecode, so tests build them by reflection.
- All of this is `@PublicPreviewAPI`, so the new files opt in.

## Changes
- `ai/OnDevice.kt` (new): `enum OnDevice { Ready, Downloading, Busy, Unsupported, Error }`, `fromStatus` (SDK status), `fromError` (SDK exception types, follows up to 5 causes), `needsCloudOffer`, `line`, and `sourceOf(InferenceSource)`.
- `ai/HybridAi.kt`: `askOnDevice` classifies the failure. If the call fails as unsupported or error it asks `checkStatus()` once; a DOWNLOADING or DOWNLOADABLE answer becomes Downloading. `AiReply` gained `device`. `unavailable` is true only for Unsupported and Error, so the consent flow ("Send just this question?") is unchanged for a phone with no model. Downloading and Busy show their own line and no cloud offer. All `inferenceSource.toString()` compares are gone. Model name now comes from `AiConfig.routing`.
- `domain/Warm.kt`: `MODEL_GETTING_READY` ("Getting the on-device model ready. Try again in a few minutes."), `ON_DEVICE_BUSY` ("On-device is busy, try again in a moment."), `CLOUD_PAUSED`.
- `HomeViewModel.kt`: line job tag, calm mood for Downloading and Busy. `data/TaskRunner.kt`: one call tagged `Job.TASK` (outside the listed owners, one argument). Chat needed no change: it already shows `reply.error` for the non-unavailable case.
- `ai/AiConfig.kt` (new) and `PomoApp.kt`: Remote Config, `firebase-config:24.0.1` (needs firebase-common 23.0.0, already resolved; there is no BoM in this project, so it is pinned like the AI libraries). One background `fetchAndActivate`, minimum interval 60 s in debug and 12 h in release, 10 s timeout, never blocks, failures keep defaults. Values are sanitised (`Routing.of`).
- README rows for HybridAi.kt updated, two rows added.

## Remote Config parameters for the owner (template not published from here: needs the console or gcloud auth)
| Key | Type | Default in code |
|---|---|---|
| `cloud_model` | String | value of `firebase.cloudModel` in local.properties (gemini-3.5-flash-lite) |
| `ondevice_prompt_token_cap` | Number | 2500 (accepted range 200 to 8000; estimate is length / 4) |
| `cloud_jobs` | String | `line,ask,chat,task`. Use `none` to turn the cloud off for every job. |
A job left out of `cloud_jobs` answers on the phone only (or says the cloud is paused). A prompt over the cap is treated as "no on-device model" and goes through the consent offer. Defaults are in code, not in res/xml, because the model name comes from BuildConfig.

## Tests
Full `testDebugUnitTest`: 258 tests, 0 failures (7 new in `OnDeviceStateTest`: status mapping, exception mapping including wrapped and not-available, lines, enum source, routing sanitising, token cap).

## Checks on emulator qa_pomo, port 5582 (debug APK installed with install -r)
- Ask "why is the sky blue" in a chat on a no-Nano emulator: "Send just this question?" card appeared. PASS.
- Tap Send: answer arrived with the "cloud" chip. PASS.
- Airplane mode on, ask again, Send: "I can't reach my helper right now. Try again in a bit." PASS. Airplane mode turned off afterwards.
- No AiConfig or AndroidRuntime errors in logcat.

## Not done
- Downloading and Busy lines were never seen on a device: no emulator or phone here has Gemini Nano, so those paths are covered by unit tests only.
- DOWNLOADABLE is shown as "getting ready" because the SDK starts the model fetch itself on use; not confirmed on hardware.
- Remote Config fetch was not confirmed to succeed (no template published, so it returns defaults). The Redmi was not connected, so no install there.
- A fetched value applies from the next model build (next app start), not mid-session.

Commit: see work_report artifacts.
