# Watch It browser: everything stays in the app (2.51)

Finding: the browser code had no call that opens an outside browser. Web links already loaded in the tab.
Links for other apps (intent://, market://) were stopped without any message, so they looked like dead links.

Changed files:
- app/src/main/java/com/example/leoncestb/BrowserScreen.kt
  - New `keepLinkInApp()` and `inAppAddressOf()`, used by both `shouldOverrideUrlLoading` versions.
    intent:// links load their `browser_fallback_url` (or their http/https address) in the same tab.
    Links with no web address are stopped; a message is shown when the user pressed the link.
  - No `startActivity` call exists in the browser.
- app/build.gradle.kts: version 2.51 (versionCode 251).
- WATCHIT_BROWSER.md: new section.

Not changed: the VLC player option in the rest of the app (PlayerChoice.kt) still opens VLC when the user picks it.
The browser itself always uses the built-in player.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. Press links that normally open a new window or tab: they open in the current tab.
2. Press an "Open in app" / "Get the app" link: its web page opens in the tab, or the short message appears.
3. If any link still leaves the app, send the site address and which link it was.
