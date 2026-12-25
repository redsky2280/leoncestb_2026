# Watch It browser: page top fix (2.49)

Changed files:
- app/src/main/java/com/example/leoncestb/BrowserScreen.kt
  - Page area: `Modifier.weight(1f).fillMaxWidth().clipToBounds()` instead of `fillMaxSize()`; toolbar `zIndex(1f)`.
  - New `scrollWebToTop()` used by ⤒ Top: zoom out to normal size, `WebView.scrollTo(0,0)`, then the stronger `SCROLL_TOP_JS` (resets every scrolled box, `body` too).
  - `scrollPageJs()` reports `moved` / `edge`; scrolls the window first, otherwise the page's scrolling box. Native `WebView.scrollBy` fallback.
  - Up at the top of a page in Pointer mode moves the cursor to the toolbar.
  - ☰ "TV edge margin" toggle (SharedPreferences `leoncestb_browser` / `tv_margin`).
  - Scroll debug shows zoom and visual viewport offset.
- app/build.gradle.kts: version 2.49 (versionCode 249).
- WATCHIT_BROWSER.md: new section.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. Open cinejoy.pk, scroll down, press ⤒ Top: the site's logo and header show directly under the toolbar.
2. Move the cursor to the top edge and keep pressing Up: the page scrolls to the top, then the cursor moves onto the toolbar.
3. If anything is still hidden, turn on ☰ Scroll debug at the top and send a photo of the readout (window=, inner=, zoom=, vvTop=).
