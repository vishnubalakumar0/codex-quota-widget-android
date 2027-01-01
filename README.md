<p align="center"><img src="docs/images/logo.svg" width="96" alt="Codex Usage Tracker app logo"></p>
<h1 align="center">Codex Usage Tracker for Android</h1>
<p align="center">Check your OpenAI Codex rate limits from an Android home-screen widget. See how much of your 5-hour and weekly quota is left and when it resets.</p>
<p align="center">
  <a href="https://github.com/vishnubalakumar0/codex-usage-tracker-android/releases/latest">Download APK</a> ·
  <a href="#build-and-run">Build from source</a> ·
  <a href="docs/guide.md">Widget guide</a> ·
  <a href="SECURITY.md">Privacy</a>
</p>
<p align="center">
  <a href="https://github.com/vishnubalakumar0/codex-usage-tracker-android/actions/workflows/android.yml"><img src="https://github.com/vishnubalakumar0/codex-usage-tracker-android/actions/workflows/android.yml/badge.svg" alt="Android build checks"></a>
</p>

<p align="center"><img src="docs/images/gauges.png" width="380" alt="Android Codex quota widget with gauge meters, remaining 5-hour and weekly percentages, and reset countdowns for two sample accounts"></p>
<p align="center"><em>Gauges shows the remaining quota and reset countdown for each account at a glance.</em></p>

## What it tracks

- **Codex quota:** percentage remaining in the five-hour and weekly windows, plus monthly quota when the service supplies one. Reset timestamps use day/month and the phone's local 12-hour clock. The dashboard also shows a usage forecast.
- **Up to five accounts:** connect ChatGPT workspaces separately, including Business where supported. Each account keeps its own login, quota snapshot and retry status.
- **Six home-screen layouts:** Gauges, Aurora, Liquid, Rings, Segments and Compact bars. Choose a style per widget and resize to show more accounts. The widget follows Android's light or dark theme.
- **Phone readings:** device-wide RAM and internal-storage usage stay visible after you close the dashboard. Android schedules a local update about every 30 minutes, subject to its power settings. Tap the RAM and storage line for a fresh reading without contacting ChatGPT.

This is an unofficial app. Codex access and usage data depend on your plan and workspace policy. The ChatGPT usage endpoint may change.

## Install and set up

1. On **Android 8.0 or newer**, download the signed APK from the [latest GitHub release](https://github.com/vishnubalakumar0/codex-usage-tracker-android/releases/latest). Open it on your phone. If prompted, allow installation from the browser or file manager you used.
2. Open **Codex Usage Tracker → Sign in with ChatGPT**, select your account and workspace in the browser, approve, and return to the app. You can also [sign in with a browser on another device](#sign-in-using-another-device) or use [a device code](docs/guide.md#connect-an-account).
3. Tap **Add account** for another workspace. Use **⋯ → Rename** to give the account a short label suitable for your home screen.
4. Tap **Add widget**, or long-press the home screen and choose **Widgets → Codex Usage Tracker**. Tap the grid to switch styles, the sliders to choose settings, or **↻** to request new quota data.

If you installed a debug build, Android may reject a signed release as an update. See [how to keep your saved logins](docs/build.md#updating-an-installation) before changing or removing an existing app.

## Sign in using another device

Use this if you're already signed in to ChatGPT in a browser on another phone or computer. You don't need to install the tracker on that device. The account will be added to the phone where you started.

1. **On the phone with the widget:** open the tracker and choose **Sign in on another phone**. If you already have an account connected, start from **Add account**. Tap **Share browser sign-in link** and transfer the link privately to your other device.
2. **In the other device's browser:** open the link, choose your ChatGPT account and workspace, and approve. The last address starts with `http://127.0.0.1:`. The browser may say the page couldn't load. That's expected: the address points back to the browser's own device. Copy the **entire address** from the address bar, including everything after the `?`.
3. **Back on the phone with the widget:** return to the same sign-in attempt. Tap **Paste callback link**, paste the final address, then tap **Connect**. Complete this within **10 minutes** of starting the attempt, or start again with a new link.

Use only devices you control. Treat both links as private, and don't post them in GitHub issues or send them to anyone else. If you can't copy the full address, try **Use a device code instead**.

## How refresh works

Tap **Auto** on the home-screen widget to request a quota check now and enable recurring checks even when the app is closed. The widget shows **Auto · 15m** when enabled. Android schedules these checks about every 15 minutes and may delay them when offline or saving battery. Widget Auto is off by default and turns off when you remove the last widget.

The dashboard has separate **5, 10, 30, 60 and 300 second** intervals that run only while it is open. For manual-only checks, turn widget Auto off, choose **Manual** in Settings, and turn off **Refresh on open**. The widget keeps the last successful balances and updates RAM and storage locally. Reset countdowns can tick without network access. Per-account retry delays still apply; if a quota looks stuck, check the dashboard for the last successful refresh or a sign-in message.

The app stores credentials and quota snapshots using Android Keystore encryption and contacts ChatGPT directly. It sends no prompts or quota-reset requests. Whether checking usage can start the five-hour window is unverified. See the [privacy details](SECURITY.md).

## Layout previews

| Aurora | Liquid | Compact bars |
| :---: | :---: | :---: |
| ![Aurora showing quotas, phone RAM, and internal storage](docs/images/device-usage.png) | ![Liquid with two sample accounts](docs/images/liquid.png) | ![Compact bars with two sample accounts](docs/images/bars.png) |

[See all six layouts and resizing examples](docs/guide.md#layouts). All screenshots use sample data.

## Build and run

Install **JDK 17** and **Android SDK Platform 35** (Build Tools 34.0.0 and 35.0.0). In [Android Studio](https://developer.android.com/studio), clone the project, let Gradle sync, connect a device or start an emulator, and run the `app` configuration. Or build from a terminal:

```sh
git clone https://github.com/vishnubalakumar0/codex-usage-tracker-android.git
cd codex-usage-tracker-android
./gradlew assembleDebug
```

On Windows, use `.\gradlew.bat assembleDebug`. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. See [build, verification and signing instructions](docs/build.md).

[Report a bug](https://github.com/vishnubalakumar0/codex-usage-tracker-android/issues/new/choose) · [Report a security issue privately](SECURITY.md)
