# Android API key restriction (judge r3 rank 7)

Project fb-ailogic26vrt-3305, app com.ajstudio.pomodecklauncher. The Android key ("Android key (auto created by Firebase)", ends S0O0, matches android/local.properties) is now limited to the app and to five APIs. The web key (ends 8xxQ, used by web/nano) was not touched. Nothing was committed, no gcloud config was changed (config buildhybrid used via CLOUDSDK_ACTIVE_CONFIG_NAME only). No Android code changed.

## Before
- androidKeyRestrictions: empty (any app could use the key)
- apiTargets (27): firebasedatabase.googleapis.com, firebasehosting.googleapis.com, firebaserules.googleapis.com, sqladmin.googleapis.com, cloudconfig.googleapis.com, datastore.googleapis.com, fcmregistrations.googleapis.com, firebase.googleapis.com, firebaseappcheck.googleapis.com, firebaseappdistribution.googleapis.com, firebaseapphosting.googleapis.com, firebaseapptesters.googleapis.com, firebasedataconnect.googleapis.com, firebaseinappmessaging.googleapis.com, firebaseinstallations.googleapis.com, firebaseml.googleapis.com, firebaseremoteconfig.googleapis.com, firebaseremoteconfigrealtime.googleapis.com, firebasestorage.googleapis.com, firebasevertexai.googleapis.com, firestore.googleapis.com, identitytoolkit.googleapis.com, logging.googleapis.com, mlkit.googleapis.com, play.googleapis.com, securetoken.googleapis.com, fpnv.googleapis.com

## After
- androidKeyRestrictions.allowedApplications: package com.ajstudio.pomodecklauncher with 2 SHA-1 values: debug keystore (ends E945) and release signing key (ends 5C7D). Release values were read from the release.* entries in android/local.properties; nothing was printed.
- apiTargets (5): firebasevertexai, firebaseinstallations, firebaseremoteconfig, firebaseappcheck, firebaseml (all *.googleapis.com)

## Tests
Request: POST firebasevertexai.googleapis.com/v1beta/projects/fb-ailogic26vrt-3305/models/gemini-3.5-flash-lite:generateContent with the Android key, one short prompt.
| Step | Headers | Result |
| --- | --- | --- |
| Before PATCH | none | 200 |
| Before PATCH | package + debug SHA-1 | 200 |
| After PATCH, first poll | package + debug SHA-1 | 200 |
| After PATCH, first poll | none | 200 (not propagated yet) |
| After about 30 s | none | 403 |
| After | package + debug SHA-1 | 200 |
| After | package + release SHA-1 | 200 |
| After | wrong package + debug SHA-1 | 403 |

Not checked: the real app on the Redmi (Remote Config fetch, App Check, installations), only the AI Logic call by REST. If a phone call fails with 403, restore (below). Firebase ML and Remote Config targets were kept on the list but not exercised by REST.

## Undo
The previous restrictions are saved outside the repo in F:\tmp\android-key-before.json (apiTargets list above is the same data). Restore with PATCH on the key's name (projects/613126209527/locations/global/keys/bc59e9ce-203c-4f8c-9bb2-832ddeaebdac) with updateMask=restrictions and body {"restrictions":{"androidKeyRestrictions":{},"apiTargets":[...27 services listed above...]}}, using gcloud auth print-access-token. Or in the console: APIs & Services > Credentials > Android key > clear the application restriction. Propagation takes about 30 s to a few minutes.
