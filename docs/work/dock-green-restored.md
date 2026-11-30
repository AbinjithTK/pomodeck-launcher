# Dock green tint restored

Owner request: keep the dock icons green, so undo the uncommitted dock tint removal.

## The diff before

File: android/app/src/main/java/com/ajstudio/pomodecklauncher/ui/HomeScreen.kt

One hunk only, in Dock (line 374 area). It removed `tint = Green` from the Dock AppTile call. Nothing else in the file was changed.

## Command run

    git -C F:\Abin\Buildhybridai restore -- android/app/src/main/java/com/ajstudio/pomodecklauncher/ui/HomeScreen.kt

## Result

- `git diff` for that file is now empty.
- HEAD line 377 of that file reads `AppTile(a, showLabel = true, tint = Green, still = true, ...`.
- No other file was touched. docs/design/home-v13-brief.md stays modified, as before.
- No Gradle build and no commit, since HEAD already has the green tint. Any APK built earlier from the working tree still has the untinted dock until the next build.
