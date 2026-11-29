# Web Nano page: done report

Commits: `6819aa0` (page), `c6b6e10` (App Check debug token, SDK InferenceSource chip, English on-device options, owner steps).
Files: `web/nano/index.html`, `web/nano/app.js`, `web/nano/style.css`, `web/nano/config.example.js`, `web/nano/.gitignore` (ignores `config.js`).
Screenshot: `F:\Abin\Buildhybridai\docs\work\web-nano-cloud.png` (700x1000).

## What works

- Web app "PomoDeck Web" registered in the Firebase project through the Firebase Management REST API (gcloud config `buildhybrid`). Its config is only in `web/nano/config.js`, which git ignores.
- App Check debug token "PomoDeck Web localhost" registered for the web app through the firebaseappcheck REST API. The token is in `config.js` as `appCheckDebugToken` and is used only on localhost / 127.0.0.1.
- Cloud fallback answers. Headless Chrome 158 at http://127.0.0.1:8765/index.html: Pomo answered in about 2.7 s, `inferenceSource: in_cloud`, blue "Cloud" chip.
- The chip compares against the SDK's own `InferenceSource` enum. Note: the SDK returns lowercase `in_cloud` / `on_device`, not `IN_CLOUD` as the docs show.
- Firebase JS SDK 13.4.0 from gstatic. `getAI` + `GoogleAIBackend`, `InferenceMode.PREFER_ON_DEVICE`, cloud model `gemini-3.5-flash-lite`, max 256 output tokens, on-device options declare English in and out.

## What did not run

On-device did not run here. Headless Chrome reports `LanguageModel.availability()` as `unavailable` ("service is not running"). This PC meets the hardware bar (32 GB RAM, 8 cores, RTX 2060 with 6 GB), so it should work in the owner's normal desktop Chrome.

## Owner steps for "On this device"

1. Use desktop Chrome 139 or newer (chrome://settings/help). Not Edge, not headless.
2. Free at least 22 GB on the drive that holds the Chrome profile. Use an unmetered connection.
3. Open `chrome://flags/#prompt-api-for-gemini-nano-multimodal-input`, set it to Enabled. Restart Chrome.
4. Serve the page: `cd F:\Abin\Buildhybridai\web\nano` then `python -m http.server 8765 --bind 127.0.0.1`. Open http://127.0.0.1:8765/ (localhost needs no origin trial).
5. Press "Check this browser". If it says Downloadable, press "Download the model" and wait for the bar. In DevTools you can also run `await LanguageModel.availability()`, which should end as `available`.
6. If it stays unavailable or downloading, open `chrome://on-device-internals`, check the Broker State tab for errors and the model status, restart Chrome, and try again later.
7. Press "Ask Pomo". The chip turns green "On this device" and the line under the answer reads `inferenceSource: on_device`.

The debug token in `config.js` works only on localhost. A public deploy needs a reCAPTCHA Enterprise site key in `appCheckSiteKey` and, for on-device on a non-localhost origin, a Prompt API origin trial token.
