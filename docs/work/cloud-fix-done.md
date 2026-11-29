# Cloud Gemini fix (QA F1)

Status: fixed from the command line. A real answer text came back.

## Cause
The Firebase AI Logic config resource for the project (projects/fb-ailogic26vrt-3305/locations/global/config) did not exist any more. Every generateContent call, with any key, returned HTTP 400 "Firebase AI Logic genai config not found". A GET on the config returned 404 with the same message.

Everything else was fine: gcloud configuration buildhybrid active (account devstar3305@gcplab.me), billing enabled, firebasevertexai, generativelanguage and firebase APIs enabled. Both auto-created keys (Android and Browser) allow firebasevertexai.googleapis.com and firebaseml.googleapis.com in their API restrictions. Neither key has generativelanguage in its list, which is not needed any more.

I could not see why the config vanished. It may have been reset when the Gemini Developer API provider was toggled in the console.

## What I changed
One call: PATCH https://firebasevertexai.googleapis.com/v1beta/projects/fb-ailogic26vrt-3305/locations/global/config with updateMask=generativeLanguageConfig and body {"generativeLanguageConfig":{}} using the gcloud access token. It returned 200. No API key material is needed (the field is deprecated). No repo files, keys or gcloud settings were changed.

## Status codes (generateContent, same request)
| Key | Model | Before | After |
| --- | --- | --- | --- |
| Android | gemini-3.5-flash-lite | 400 | 200 |
| Web | gemini-3.5-flash-lite | 400 | 200 |
| Android | gemini-2.5-flash-lite | 400 | 404 |
| Web | gemini-2.5-flash-lite | 400 | 404 |

Real answer text: yes, 20 characters came back on both keys for gemini-3.5-flash-lite (text not recorded here).

## Notes
- gemini-2.5-flash-lite now returns 404 "no longer available to new users". Keep gemini-3.5-flash-lite, which the app already uses.
- If the 400 comes back, run the same PATCH again. If the hackathon account expires (around Nov 30 to Dec 1), cloud calls will stop and this cannot be fixed from here.
- Not tested: a live answer from the Redmi app itself after the fix, and App Check enforcement.
