# Web Nano page: requirements

## Story
As a judge or developer without the phone, I want a small web page that shows the same hybrid idea: Pomo answers on the device when the browser has a local model, and in the cloud when it does not.

## Acceptance criteria (EARS)
1. THE page SHALL ask Pomo a short question with the Firebase AI Logic web SDK and `InferenceMode.PREFER_ON_DEVICE`.
2. THE page SHALL show a chip, "On this device" in green or "Cloud" in blue, read from the SDK's own `inferenceSource`, and SHALL show the raw value under the answer.
3. THE page SHALL limit output to 256 tokens and declare English for on-device input and output.
4. THE page SHALL have "Check this browser" and "Download the model" for the local model.
5. THE Firebase config SHALL live in `web/nano/config.js`, which git ignores. A `config.example.js` SHALL show the keys by name only.
6. THE App Check debug token SHALL be used only on localhost and 127.0.0.1.
7. WHEN the browser has no local model THE page SHALL still answer from the cloud.
