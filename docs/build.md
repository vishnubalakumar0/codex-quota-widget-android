# Build and test

[Project](../README.md) · [Widget guide](guide.md) · [Security](../SECURITY.md)

Use **JDK 17**, **Android SDK Platform 35**, SDK Build Tools **34.0.0** and **35.0.0**, and Platform Tools. Set `JAVA_HOME` and `ANDROID_HOME` for terminal builds. Android Studio can install the SDK components through SDK Manager. The Gradle 8.11.1 wrapper is included.

```sh
git clone https://github.com/vishnubalakumar0/codex-usage-tracker-android.git
cd codex-usage-tracker-android
```

**Windows PowerShell**

```powershell
.\gradlew.bat assembleDebug
```

**macOS / Linux**

```sh
./gradlew assembleDebug
```

The local development APK is `app/build/outputs/apk/debug/app-debug.apk`. To install on an authorized USB device, enable USB debugging, confirm the computer on the phone, and run:

```sh
adb devices
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
```

Use `adb -s SERIAL` instead of `adb -d` to choose a specific emulator or device. Disable USB debugging when finished. Debug APKs are intended for development.

## Updating an installation

The app uses `io.github.vishnubalakumar0.codexquota`. Updates installed over a GitHub release use its release key and retain your saved logins and widgets. Android cannot install that APK over a copy signed with a different key, including a debug build. If preserving the debug installation matters, keep that copy and build updates with its original key. Uninstalling or clearing storage removes its saved logins and widget settings. Apps with other package IDs stay separate.

## Verification

Replace `./gradlew` with `.\gradlew.bat` on Windows.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

GitHub Actions runs these checks without any ChatGPT account credentials. It compiles the instrumentation APK. To run the instrumentation suite yourself, use an Android 8+ test device with default font scaling and both APKs from the same build:

```sh
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -d shell am instrument -w io.github.vishnubalakumar0.codexquota.test/androidx.test.runner.AndroidJUnitRunner
```

Tests use synthetic quota data. The phone tests exercise the Android Keystore with a separate test alias and render sample widgets. The local tests cover browser callbacks, quota parsing, refresh behavior, layout switching and resizing. They do not perform live account approval.

## Code map

The Android app is a single Kotlin module. Start in [the source directory](../app/src/main/java/io/github/vishnubalakumar0/codexquota).

| Area | Files |
| --- | --- |
| Dashboard and settings | `MainActivity`, `QuotaActivity`, `WidgetSettingsActivity`, `UsageDial` |
| Home screen | `CodexQuotaWidgetProvider`, `MonitorQuotaWidget`, `WidgetStyle`, `QuotaIllustration`, `DeviceUsage`, [layouts](../app/src/main/res/layout) |
| Sign-in and HTTP | `BrowserLogin`, `LoginCoordinator`, `CodexAuth`, `CodexHttp` |
| Account storage | `AccountStore`, `AccountCodec` |
| Quota and forecasts | `Quota`, `QuotaPresentation` |
| Refresh | `QuotaRuntime`, `QuotaRepository`, `ForegroundPolling`, `PollingSettings`, `QuotaRefreshJob` |
| Tests | [Unit and Robolectric](../app/src/test/java/io/github/vishnubalakumar0/codexquota) · [Android device](../app/src/androidTest/java/io/github/vishnubalakumar0/codexquota) |

The five account layout files intentionally use distinct view IDs. Launchers can reuse a `RemoteViews` instance across refreshes. When changing a row, update all five and test both removal and resize.

## Local signing

In Android Studio choose **Build → Generate Signed Bundle / APK → APK**. Keep your signing key and passwords outside the repository. Use the same key for future updates.
