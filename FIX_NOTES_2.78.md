# 2.78: Smart Portal Health, Auto-Recovery & Expiry Monitoring

New files:
- `app/src/main/java/com/example/leoncestb/PortalMonitor.kt` (new):
  - `PortalStatus` (Online, Offline, Checking, Authentication Failed, Expired, Expiry Unknown, Error) and `ExpiryState` (Active, Expiring Soon, Expired, Expiry Unknown).
  - `PortalHealthRecord`: per-portal status, auth result, provider expiry, manual expiry, last success/failure, response time, failure count, next check time, internet-down flag.
  - `PortalExpiryManager`: expiry classification (7-day "Expiring Soon" window), remaining days, local-timezone date formatting. Provider expiry and manual expiry are stored in separate fields; a manual date never overwrites provider data.
  - `PortalHealthMonitor`: checks every saved portal (including inactive ones), distinguishes no-internet from portal-down, classifies HTTP 401/403 as Authentication Failed, uses exponential backoff (1 min up to 30 min) for unreachable servers, persists records in its own SharedPreferences store, and schedules a 15-minute WorkManager job.
  - `PortalRecoveryManager`: posts on-screen notices for selected-portal outage, recovery, an available alternative, and the original portal coming back online. Never switches portals automatically.
  - `PortalSwitchController`: switches the active portal only when the user taps the offered action.
  - `PortalNotificationManager`: on-screen notice queue (no system notifications).
  - `PortalMonitorWorker`: background refresh while the app is closed.
- `app/src/main/java/com/example/leoncestb/PortalMonitorScreen.kt` (new):
  - Portal management screen with a status/expiry table, per-portal cards (connection status, auth status, expiry status, expiry date, remaining days, last success, last failure, last checked, response time, recovery state), Check now / Refresh all, manual expiry-date dialog, and Switch to this portal.
  - `PortalStatusLabel` for the Home cards and `PortalNoticeBar` for on-screen notices.

Edited files:
- `PortalAuthenticator.kt`: `PortalAuthResult` now reports `networkError` and `httpCode`, so a network failure is not confused with a rejected login.
- `AccountConnect.kt`: `expiry()` accepts an existing token, so a health check does not handshake twice.
- `PortalScreen.kt`: added the "Portal health & expiry" button and the health screen overlay.
- `MainActivity.kt`: loads the monitor, schedules the background job, starts the in-app loop, shows the notice bar on Home and the status label on saved-portal cards.

Notes:
- Saved portal URLs, MAC addresses and credentials are never modified by monitoring or recovery; health data lives in a separate preferences file.
- A stream/playback error does not mark the portal offline; only the portal probe does.
- No new permissions or dependencies were needed (WorkManager and ACCESS_NETWORK_STATE were already present).
- This code was written and reviewed by hand in the sandbox. It was NOT compiled here: the sandbox has no Android SDK and refuses to download one. Open the project in Android Studio, let Gradle sync, and build to confirm.
