# Watch It browser: Desktop site (2.50)

Changed files:
- app/src/main/java/com/example/leoncestb/BrowserScreen.kt
  - `BrowserSettings.desktopSite`, saved in SharedPreferences `leoncestb_browser` / `desktop_site`.
  - `applyDesktopMode()`: desktop Chrome user agent, `useWideViewPort` and `loadWithOverviewMode`.
    Off restores the device's own user agent and the previous layout settings.
  - `DESKTOP_VIEWPORT_JS`: sets the page's viewport to `width=1280` and keeps it if the site rewrites it.
    Run at page start, first paint and page finish.
  - ☰ menu item is now "Desktop site: On/Off". It applies to all open tabs and to new tabs (before: user agent only, active tab only, not remembered).
- app/build.gradle.kts: version 2.50 (versionCode 250).
- WATCHIT_BROWSER.md: new section.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. Open cinejoy.pk, then ☰ > Desktop site. The page reloads with the full top menu (Home / Movies / Shows / My List).
2. Open a new tab and another site: it also opens in the computer layout.
3. Close and reopen the app: Desktop site is still On.
4. ☰ > Desktop site again: pages return to the normal layout.
