# 2.54: stream button, Stream detected card, safe take-over

Changed files:
- BrowserScreen.kt
  - `BrowserTab.streams`: streams per tab; cleared in `onPageStarted`. `StreamFound` has `kind`, `host`, `path`, `key`.
  - Toolbar button "▶ N"; `StreamDetectedCard` (page card), `StreamDetectedDialog`, `StreamRow`, `StreamBadge`, `StreamPulse`.
    The old "Video stream detected" AlertDialog and toast are removed.
  - `handOver()` / `takeOver()`: `STOP_MEDIA_JS` + `WebView.onPause()` on every tab, 450 ms wait, then `onPlay`. A second press is ignored.
    Headers: Referer, User-Agent, Cookie.
  - `BrowserSession` (new object) holds tabs, active tab, address and Home state. WebViews are no longer destroyed when the player opens;
    they are destroyed in `BrowserSession.close()` when the browser is left. Page callbacks go through `BrowserSession`, so kept pages report to the new screen.
- WatchItScreen.kt: "browser is open" is held in `WatchItBrowser.open`, so the browser shows again when the player closes.
- app/build.gradle.kts: version 2.54 (versionCode 254).

Why the app could stop during take-over (from the code, not reproduced on a device):
1. The page kept playing its video while the built-in player started. Two video decoders at once is more than many TV boxes allow.
2. Starting the player removed the browser screen, which destroyed every WebView while a video was still playing in it.
Both are removed by this change. If the app still stops, a logcat capture of the stop is needed to find the cause.

Limits:
- Streams that the page builds in memory (blob: addresses) and DRM-protected streams cannot be handed to the built-in player.
- A video inside a frame from another site is paused by putting the page to sleep, not by the pause command.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. Open a page with a video and start it: the card appears and "▶ 1" shows in the toolbar.
2. Press "▶ Play in player": the page goes quiet, the built-in player starts.
3. Close the player: the browser shows the same page and tabs.
4. Press ▶ in the toolbar: the list opens; choose another stream.
