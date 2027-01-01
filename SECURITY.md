# Security and privacy

For a security concern, use [GitHub's private vulnerability report form](https://github.com/vishnubalakumar0/codex-usage-tracker-android/security/advisories/new). Include the app version, Android version, impact and steps using invented data. Keep account identifiers, tokens, device codes, sign-in links, callbacks and real usage screenshots out of reports.

## What the app stores

- Account labels, identifiers, tokens, snapshots, pending device sign-in and per-account retry state are kept in an AES-GCM encrypted document. Android Keystore holds the key. The app opts out of Android cloud backup and device transfer.
- Layout and refresh preferences and a short diagnostic history are stored separately in app-private preferences. **? → Diagnostics → Clear** removes diagnostic entries.
- The launcher receives the names and quota data needed for the widget. An account label can initially be an email address. Use **⋯ → Rename** before adding the widget to a visible home screen.
- The widget samples total and available phone RAM and internal storage through Android. Those readings are computed on-device and sent only to the launcher for display.

## Network and sign-in

The app uses `auth.openai.com` for sign-in and token renewal. Browser sign-in uses PKCE and a temporary local callback on `127.0.0.1` (port 1455 or 1457). The browser password stays with the sign-in provider. A code or callback you copy or share can be visible to other apps; use only trusted devices and private channels.

Usage is read with an authenticated `GET` to `https://chatgpt.com/backend-api/wham/usage` for each account. This is an unofficial integration. Server behavior can change. The app has no hosted quota proxy, analytics service or inference client.

Successful quota requests are deduplicated for five seconds from request start. Failures back off per account from 30 seconds to six hours, respecting longer server retry delays. Background quota checks are off by default. If you turn on widget Auto, Android requests quota checks every 5, 15, or 30 seconds with the same endpoint and credentials when the OS permits exact alarms. Turn it off or remove the last widget to cancel future checks. The system's normal widget redraw only reads cached quota data.

If you expose a credential, revoke the associated session through your account provider and reconnect. Removing a local account alone does not revoke a server session.
