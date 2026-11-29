---
inclusion: always
---
# Tech rules

- Android: Kotlin + Jetpack Compose, minSdk 26, compileSdk 36, AGP 8.10, Kotlin 2.4 (firebase-ai-ondevice needs stdlib 2.4).
- Firebase AI Logic: firebase-ai 18.2.0 + firebase-ai-ondevice 16.0.0-beta08, App Check debug provider.
- Firebase config lives only in android/local.properties (git-ignored). Never commit keys or print them.
- Build on Windows: JAVA_HOME=F:\DevCache\jdk17\..., GRADLE_USER_HOME=F:\DevCache\gradle, small heap (page file is small).
- On-device prompts stay under ~2,500 tokens and ask for short output (<= 256 tokens). Single turn only.
- Everyday commands are parsed by LocalParser first (instant, offline); only the rest goes to the model.
- Device screenshots only when the launcher is the resumed activity (privacy).
