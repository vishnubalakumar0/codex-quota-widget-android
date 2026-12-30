<p align="center">
  <img src="docs/images/logo.svg" width="84" alt="Codex Quota logo">
</p>

<h1 align="center">Codex Quota Widget for Android</h1>

<p align="center">
  See how much of your <strong>5-hour and weekly Codex allowance</strong> is left and when it resets, right on your home screen.
</p>

<p align="center">
  <a href="https://github.com/vishnubalakumar0/codex-quota-widget-android/actions/workflows/android.yml"><img src="https://github.com/vishnubalakumar0/codex-quota-widget-android/actions/workflows/android.yml/badge.svg" alt="Android checks"></a>
  <br>
  <a href="#install">Install</a> · <a href="#first-use">First use</a> · <a href="docs/guide.md">Widget guide</a> · <a href="SECURITY.md">Privacy</a> · <a href="docs/build.md">Build and test</a>
</p>

<p align="center">
  <img src="docs/images/gauges.png" width="31%" alt="Gauges: five-hour and weekly balances with reset countdowns">
  <img src="docs/images/aurora.png" width="31%" alt="Aurora: large percentages and local reset dates">
  <img src="docs/images/liquid.png" width="31%" alt="Liquid: remaining quotas shown as fill levels">
</p>

<p align="center"><em>Gauges, Aurora and Liquid with two sample accounts. <a href="docs/guide.md#layouts">See all six layouts</a>.</em></p>

Check your limits before starting a coding session, or compare workspaces without switching your desktop login. Each account has its own percentages, refresh status and usage forecast. The widget stacks up to **five accounts** and adapts as you resize it.

This is an **unofficial** Android app for ChatGPT accounts with Codex access, including ChatGPT Business. The usage endpoint can change, and availability depends on your plan and workspace policy. OpenAI does not maintain or endorse this project.

## Install

**Android 8.0 or newer.** Build the app from source with Android Studio or the included Gradle wrapper.

1. In [Android Studio](https://developer.android.com/studio), choose **Get from VCS** or **Clone Repository** and paste:
   ```text
   https://github.com/vishnubalakumar0/codex-quota-widget-android.git
   ```
2. Let Gradle sync. Install Android SDK Platform 35 if prompted.
3. Connect your Android device with USB debugging enabled, select it, and press **Run ▶** for `app`.

Prefer the terminal? See [Windows, macOS and Linux instructions](docs/build.md). If you already have Codex Quota installed, check [update compatibility](docs/build.md#updating-an-installation) first.

## First use

1. Open **Codex Quota** → **Sign in with ChatGPT**. Select your account and workspace in the browser, approve, then return to the app.
2. Use **Add account** for another login. Tap **⋯ → Rename** to choose a short, private label for each account.
3. Tap **Add widget**, or long-press the home screen and choose **Widgets → Codex Quota**. Drag the bottom edge down to show more accounts.
4. Tap the **grid** to switch designs, **sliders** to set a layout and account limit, or **↻** to refresh without opening the app.

**Example:** If the widget shows `5h 72%` and `Week 67%`, you have 72% of the five-hour allowance and 67% of the weekly allowance remaining. Each has its own reset time. Monthly quota appears only when the service supplies a monthly window.

## Refresh and privacy

- **Manual** is the default interval. **Refresh on open** is enabled separately. Optional automatic refresh runs only while the app's main screen is visible.
- Android Keystore protects saved logins and quota snapshots. The app contacts OpenAI directly. It needs no API key, desktop client or hosted proxy.
- The app sends no prompts or quota-reset requests. Whether checking usage can start a five-hour window is unverified.
- Keep sign-in links, device codes and callback addresses private. Anyone who can see your home screen can read the widget.

See [sign-in options, refresh settings and troubleshooting](docs/guide.md) or [report a bug](https://github.com/vishnubalakumar0/codex-quota-widget-android/issues/new/choose). Use [private reporting](SECURITY.md) for sensitive issues.

Maintained by [@vishnubalakumar0](https://github.com/vishnubalakumar0).
