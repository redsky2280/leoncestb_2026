# 2.55: auto play streams, resume in page, per-site ads, quality picker

Changed files:
- BrowserScreen.kt
  - `BrowserSettings.autoTakeOver` (prefs `auto_take_over`) and menu item; `onStreamFound` starts `takeOver` through `autoStream`.
  - `BrowserSettings.adsAllowedSites` (prefs `ads_allowed_sites`), `adsBlocked(pageUrl)` used by every ad check inside the page view; menu item per site.
    The page-finished script is split: ad-box hiding only where ads are blocked, magnet collection always.
  - `readStreamQualities()` downloads the HLS/DASH list with the page's headers and reads the picture heights. `StreamDetectedDialog` has a quality step (`QualityChip`).
  - `BrowserSession.resumeTabId`, `BrowserResume.positionMs`, `resumeMediaJs()`: on return the page video is moved to the player's last position and played.
    `STOP_MEDIA_JS` marks the video that was playing.
- SharedPlayer.kt: `pendingVideoHeight` and `applyQuality()` (exact picture height through the player's size limits; automatic otherwise).
- PlayerScreen.kt: calls `SharedPlayer.applyQuality(player)` before each video loads; Quality > Auto clears the size limits.
- MainActivity.kt: stores the player's last position in `BrowserResume.positionMs` when the player closes.
- app/build.gradle.kts: version 2.55 (versionCode 255).

Limits:
- Resume in page works for a video in the page itself or in a frame of the same site. A video inside a frame from another site cannot be moved from here.
- Auto play takes the first stream the page loads. On pages that load an advert video first, that advert is what plays; use the ▶ list there.
- A chosen quality the device cannot decode falls back to the nearest one the player can play.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. ☰ > Auto play streams: On. Start a video on a page: the built-in player opens by itself.
2. Watch a few minutes, close the player: the page video continues from that time.
3. ☰ > Ads on <site>: Allowed. That site shows its ads; other sites stay blocked.
4. ▶ > choose an HLS stream: quality choices appear; choose 720p; the player's Quality panel shows 720p playing.
