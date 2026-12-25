# 2.52: new tab links, in-app downloads list, built-in player only

Changed files:
- BrowserScreen.kt
  - New tab links: `setSupportMultipleWindows(true)`; `onCreateWindow` accepts only user-pressed links, reads the
    new window's address with a short-lived helper WebView, then calls `openInNewTab()`. Tab limit stays 10.
  - `BrowserTab.openerId`: Back at the first page of a link-opened tab closes it and returns to its opener tab.
  - The page view is keyed by tab id, so each tab shows its own page (switching between two loaded tabs showed the first tab's page before).
  - Downloads: `BrowserDownloadsDialog` reads this app's downloads from DownloadManager every second.
    Finished video/audio plays through `onPlay` with the built-in player. Delete calls `DownloadManager.remove`.
  - Downloads are saved with `setDestinationInExternalFilesDir` (app's own folder; no storage permission needed, readable by the player).
    Before, they went to the public Downloads folder. Older downloads there are still listed and are opened through DownloadManager's content address.
- SharedPlayer.kt: the player's source is wrapped in `DefaultDataSource.Factory`, so it can read device files (file:// and content://) as well as web streams.
- PlayerChoice.kt: only the `BUILT_IN` constant is left. `VlcHandoff`, the VLC intent and the Play Store link are deleted.
- MainActivity.kt: VLC hand-off branch removed. SettingsScreen.kt: "Video player" setting removed.
  PlayerScreen.kt: "VLC" button removed. MagnetScreen.kt: "VLC" button removed; the remaining button is "Play".
- app/build.gradle.kts: version 2.52 (versionCode 252).

Limits:
- A new tab does not keep a link to the page that opened it (sites that pass data back to the first window, such as some login pop-ups, will not complete).
- A device that had VLC selected in Settings plays in the built-in player from now on.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. Press a link that opens a new window: a new tab opens; ▣ shows both tabs; Back returns to the first page.
2. Download a video, open ☰ > Downloads, wait for "Finished", press it: it plays in the built-in player.
3. Settings has no Video player setting; Magnet files show one Play button; the player has no VLC button.
