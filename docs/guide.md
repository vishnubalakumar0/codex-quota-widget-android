# Using Codex Usage Tracker

[Back to the project](../README.md) · [Install from source](build.md) · [Privacy](../SECURITY.md)

## Layouts

Tap the grid on the widget to cycle through these designs. Each widget remembers its own choice. To select a layout directly, open the **sliders on that widget**, choose **Layout**, then **Save settings**.

| Gauges | Aurora | Liquid |
| :---: | :---: | :---: |
| ![Gauges](images/gauges.png) | ![Aurora](images/aurora.png) | ![Liquid](images/liquid.png) |
| Dials and countdowns | Large numbers and reset dates | Filled spheres and reset dates |

| Rings | Segments | Compact bars |
| :---: | :---: | :---: |
| ![Rings](images/rings.png) | ![Segments](images/segments.png) | ![Compact bars](images/bars.png) |
| Circular meters | Stepped meters | Simple horizontal meters |

These Android widget previews use invented accounts. Color follows your phone's light or dark theme.

**Need more space?** Long-press the widget and drag its edges. `+2 ↓` means two more accounts are available. Increase the height or the **Accounts in app order** limit. Larger system fonts and monthly data need more space. Compare the [short two-account view](images/compact.png) with the [five-account view](images/five-accounts.png).

## Connect an account

Use only accounts you control and follow your organization's sign-in policy. Start with **Sign in with ChatGPT** on the same phone. Check the account and workspace in the browser before approving. If the confirmation page stalls, return to the app. Restart the attempt if Android closed it.

- **Another phone you control:** choose **Sign in on another phone → Share browser sign-in link**. Transfer the URL privately, approve on the second phone, and copy the full final address even if the local page fails to load. On the original phone tap **Paste callback link → Connect** within ten minutes. Never send that address to another person.
- **Device code:** select **Use a device code instead** and follow the verification instructions. Some organizations disable device login. Only approve a code you personally requested.
- **Reconnect:** select **Add account** (or **Reconnect** at the five-account limit) and sign in to the same identity and workspace. This renews the existing entry.
- **Remove:** use **⋯ → Remove** to delete an account's local credentials and snapshot. This leaves your ChatGPT account intact.

## Read the widget

The large values show **remaining allowance**. In the app, expand **Usage forecast** to see projected **consumption** at the current pace. If you have used 30% halfway through a window, the projection is 60% used by reset. It can exceed 100% if you are likely to run out early.

| Display | Meaning and next step |
| --- | --- |
| `Standby` | Five-hour usage was reported as zero. Small amounts may round to zero. |
| `—` or `Unavailable` | No usable value was returned for that window. A weekly-only account can still show its weekly balance. |
| `Cached` / `Stale` | Check the last successful refresh. The widget flags data at least one hour old or a failed refresh when it next renders. Values older than seven days are hidden on render. |
| `Reset due`, `*` or a negative timer | The reported deadline passed. Tap **↻** to check the new balance. A timer alone cannot confirm a refill. |
| `Sign in again` | Reconnect the affected account. Other accounts keep their own data. |
| `Rate limited` | Wait for the retry delay. Repeated taps cannot bypass it. |

Dates use **day/month** and the phone's local **12-hour AM/PM** clock. The last-success time at the top reflects the oldest displayed account. A countdown can tick locally without a network request.

## Read phone RAM and storage

The widget header shows approximate device RAM in use and the percentage of internal data storage in use. Android's storage screen can use different totals. Android can refresh the readings about every 30 minutes while the dashboard is closed, subject to system scheduling. Tap the RAM and storage line for an immediate local update. These readings are available even without a signed-in account and are never sent with quota requests.

## Choose when to refresh

Open **Settings → Refresh**. For strictly manual checks, select **Manual**, turn off **Refresh on open**, and save. Tap **Refresh** in the app or **↻** on the widget when you want an update.

**Turn on auto refresh** starts a check from the dashboard and restores your last interval, initially 30 seconds. The widget's **Auto** button changes the same setting. If you enable it from the home screen while the dashboard is closed, automatic quota checks wait for the dashboard to open. The available intervals are 5, 10, 30, 60 and 300 seconds. Leaving the main screen stops periodic checks. An in-flight request can finish, and Android may defer a one-time manual request until connected.

If data looks stuck, check connectivity and the last-success time, then open **? → Diagnostics**. Never post unredacted account details, browser links or codes in an issue.
