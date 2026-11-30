# Cloud timeout and warm line (QA r13 fix)

Item it_ffa254d8. Local main, not pushed.

## Changed
- New ai/CloudGuard.kt: runs one cloud call with a time limit. Timeout, attestation error or any other failure returns the warm line (Warm.CANT_REACH). A cancel from the caller still passes through.
- HybridAi.askCloud, askCloudTool and ask (the cloud-capable typed ask) now run inside CloudGuard with ASK_CALL_MS = 25 s. shortcut: a constant, not a Remote Config key (no typed-ask timeout key existed; LiveCfg cloud_timeout_ms is 8 s for live lines and stays for them). Add a key if it needs field tuning.
- lineCloud already has the 8 s limit from LiveEngine. buildWidget already had 45 s. No other cloud call found.
- Callers already show r.error as the Pomo line (ChatViewModel.cloud, HomeViewModel, TaskRunner retries on failure), so a timeout ends "Sending" with the warm line and the existing retry path.
- Tests: ai/CloudGuardTest.kt, 5 tests (pass-through, limit at 25 s on a virtual clock, slow but in time, attestation error, caller cancel not swallowed).

## Tests
:app:testDebugUnitTest: 645 tests, 0 failed. assembleDebug built.

## App Check token
The emulator install (qa_pomo, emulator-5554) logged "Debug token was rejected". Registered its token through the App Check REST API (debugTokens, gcloud buildhybrid account), name "emulator qa_pomo cloud-timeout". Delete it in the Firebase console when finished. Enforcement and the API key restriction were not touched. No token value printed or stored here.

## Emulator proof
- Switch off, typed ask (no on-device model): "tell me a kind thing about my day" showed "Send just this question?", I tapped Send, and a Pomo reply with the cloud chip appeared: "Quiet evening, want to wind down or check one last thing?". This is the first real cloud text line seen on the emulator. 
- Switch on, usage line, and "See what is sent" compared with the sent text: NOT DONE. The shared emulator was cold restarted by another chat mid-run and uiautomator dumps went stale, so I could not reach Usage insight to turn the switch on in the time left. The switch is in the usage screen (UsageScreen.kt), not under Privacy.
- The opt-in path itself is unchanged by this commit.

## Not checked
Switch-on cloud line; the timeout firing on a device (covered by unit tests only); Redmi.
