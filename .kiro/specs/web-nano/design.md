# Web Nano page: design

- Files: `web/nano/index.html`, `app.js`, `style.css`, `config.example.js`, `.gitignore` (ignores `config.js`).
- `app.js` loads the Firebase web SDK as modules, calls `getAI` with `GoogleAIBackend`, and builds the model with `mode: InferenceMode.PREFER_ON_DEVICE`, the cloud model from config, a 256 token limit and English on-device options.
- The chip compares the result's `inferenceSource` with the SDK's `InferenceSource` values (lowercase `on_device` and `in_cloud`) and shows the raw value in a line below the answer.
- "Check this browser" reads the Prompt API availability. "Download the model" starts the download and shows a progress bar.
- Chip colours follow the launcher: green for on the device, blue for cloud.
- Run it with a plain static server on localhost (see README). Localhost needs no origin trial. A public deploy would need an App Check site key and a Prompt API origin trial token.
