# Hippo for Android

[APK](Hippo.apk) · [Player](docs/logoMain.png) · [Equalizer](docs/logoEQ.png) · [Launch animation](docs/Hippo-Launch.mp4)

Open this directory in Android Studio. The native Java player uses Media3. It supports Android 8.0 and later. Keep the sibling Shared folder for media, font licenses and shaders.

- **src/main** contains the manifest, Java code, device fonts, icons and launch theme.
- **checks** contains JVM checks and an optional ADB diagnostic helper for the original test phone.
- **docs** contains design previews, the launch recording and [frame timing measurements](docs/Hippo-120Hz.csv).

## Build

Use Gradle 8.7, JDK 17 or 21 and Android SDK 34. In PowerShell, run `.\build.ps1` from this directory. It builds and copies the debug package to Hippo.apk. Android Studio and `gradle assembleDebug` also produce the APK under build/outputs/apk/debug.

## JVM checks

Run from this directory with a JDK installed.

```powershell
javac -d build/checks src/main/java/in/hippo/player/Engine.java src/main/java/in/hippo/player/TrackOrder.java checks/SignalTest.java checks/TrackOrderTest.java
java -cp build/checks in.hippo.player.SignalTest
java -cp build/checks in.hippo.player.TrackOrderTest
```
