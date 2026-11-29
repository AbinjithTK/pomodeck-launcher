import { initializeApp } from "https://www.gstatic.com/firebasejs/13.4.0/firebase-app.js";
import { initializeAppCheck, ReCaptchaEnterpriseProvider } from "https://www.gstatic.com/firebasejs/13.4.0/firebase-app-check.js";
import { getAI, getGenerativeModel, GoogleAIBackend, InferenceMode, InferenceSource } from "https://www.gstatic.com/firebasejs/13.4.0/firebase-ai.js";

const $ = (id) => document.getElementById(id);
const chip = $("chip"), answer = $("answer"), meta = $("meta");

const POMO = "You are Pomo, a warm, calm helper inside a phone launcher. Reply in one or two short sentences. " +
  "Ask, never order. Never claim to be human or a doctor. Plain words. No lists.\n\nUser: ";

function setChip(text, kind) { chip.textContent = text; chip.className = "chip " + kind; }

const LANG = { expectedInputs: [{ type: "text", languages: ["en"] }], expectedOutputs: [{ type: "text", languages: ["en"] }] };
// Chrome's Prompt API. Older builds expose window.LanguageModel only.
async function deviceAvailability() {
  if (!("LanguageModel" in self)) return "missing";
  try { return await self.LanguageModel.availability(LANG); } catch (e) { return "error: " + e.message; }
}

async function check() {
  const st = $("check-status"), dl = $("download");
  const a = await deviceAvailability();
  dl.hidden = a !== "downloadable";
  if (a === "missing") st.textContent = "Not available. This browser has no built-in model API. Follow the steps below.";
  else if (a === "available") st.textContent = "Ready. The built-in model is on this computer.";
  else if (a === "downloadable") st.textContent = "Downloadable. The model is not on this computer yet.";
  else if (a === "downloading") st.textContent = "Downloading. Try again in a few minutes.";
  else if (a === "unavailable") st.textContent = "Unavailable. This computer or browser cannot run the model.";
  else st.textContent = "Could not check: " + a;
  return a;
}
$("check").addEventListener("click", check);

let model = null, initError = "";
async function setup() {
  let cfg;
  try { cfg = await import("./config.js"); }
  catch { initError = "Missing config.js. Copy config.example.js to config.js and fill it in."; return; }
  const app = initializeApp(cfg.firebaseConfig);
  // App Check. On localhost a debug token registered in the console (kept in git-ignored config.js)
  // stands in for attestation. The provider below is still required by the SDK but is not called in debug mode.
  const local = ["localhost", "127.0.0.1"].includes(location.hostname);
  if (local && cfg.appCheckDebugToken) self.FIREBASE_APPCHECK_DEBUG_TOKEN = cfg.appCheckDebugToken;
  if (cfg.appCheckSiteKey || (local && cfg.appCheckDebugToken)) {
    initializeAppCheck(app, {
      provider: new ReCaptchaEnterpriseProvider(cfg.appCheckSiteKey || "debug-only"),
      isTokenAutoRefreshEnabled: true,
    });
  }
  const ai = getAI(app, { backend: new GoogleAIBackend() });
  model = getGenerativeModel(ai, {
    mode: InferenceMode.PREFER_ON_DEVICE,
    onDeviceParams: { createOptions: {
      expectedInputs: [{ type: "text", languages: ["en"] }],
      expectedOutputs: [{ type: "text", languages: ["en"] }],
    } },
    inCloudParams: { model: "gemini-3.5-flash-lite", generationConfig: { maxOutputTokens: 256 } },
  });
}
const ready = setup().catch((e) => { initError = "Setup failed: " + e.message; });

$("download").addEventListener("click", async () => {
  await ready;
  if (!model) return;
  const bar = $("progress"); bar.hidden = false;
  try {
    await model.initializeDeviceModel((v) => { bar.value = v; });
    await check();
  } catch (e) { $("check-status").textContent = "Download failed: " + e.message; }
  bar.hidden = true;
});

$("form").addEventListener("submit", async (ev) => {
  ev.preventDefault();
  const text = $("ask").value.trim();
  if (!text) return;
  $("send").disabled = true; setChip("Thinking", "idle"); meta.textContent = ""; answer.textContent = "...";
  await ready;
  if (!model) { answer.textContent = initError; setChip("Not set up", "idle"); $("send").disabled = false; return; }
  const t0 = performance.now();
  try {
    // initializeDeviceModel needs a user click, which this submit is.
    // Not awaited on purpose: Firebase falls back to cloud while the model is still missing.
    model.initializeDeviceModel().catch(() => {});
    const result = await model.generateContent(POMO + text);
    const src = result.response.inferenceSource; // InferenceSource value from the SDK ("on_device" or "in_cloud")
    answer.textContent = result.response.text();
    if (src === InferenceSource.ON_DEVICE) setChip("On this device", "device");
    else if (src === InferenceSource.IN_CLOUD) setChip("Cloud", "cloud");
    else setChip("Source unknown", "idle");
    meta.textContent = "inferenceSource: " + src + " | " + Math.round(performance.now() - t0) + " ms";
  } catch (e) {
    answer.textContent = "Pomo could not answer: " + e.message;
    setChip("Error", "idle");
  }
  $("send").disabled = false;
});

check();
