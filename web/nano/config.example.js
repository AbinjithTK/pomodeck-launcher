// Copy to config.js (git-ignored) and fill from the Firebase console:
// Project settings > Your apps > Web app > SDK setup and configuration.
// A web app must be registered in the project. The Android app id will not work here.
export const firebaseConfig = {
  apiKey: "YOUR_WEB_API_KEY",
  authDomain: "YOUR_PROJECT_ID.firebaseapp.com",
  projectId: "YOUR_PROJECT_ID",
  appId: "YOUR_WEB_APP_ID",
};
// Optional. Needed only when App Check is enforced. Use a reCAPTCHA Enterprise site key.
// On localhost the debug provider is used and its token is printed in the console.
export const appCheckSiteKey = "";
// Optional. For localhost only: an App Check debug token registered under
// Security > App Check > this web app > Manage debug tokens.
export const appCheckDebugToken = "";
