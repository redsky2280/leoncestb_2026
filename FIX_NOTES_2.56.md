# 2.56: skip advert streams, blocked ads counter, page zoom

Changed file: app/src/main/java/com/example/leoncestb/BrowserScreen.kt (and app/build.gradle.kts: 2.56 / 256)
- Skip advert streams: `isShortClip()` with `hlsSeconds()`, `dashSeconds()`, `fetchStreamSize()`, `ADVERT_ADDRESS`. `onStreamFound` checks every stream off the main thread
  when Auto play is On. `BrowserTab.shortClips`, `BrowserTab.autoDone`. `StreamRow` shows "SHORT CLIP".
- Blocked ads counter: `BrowserTab.blocked`; counted in `shouldInterceptRequest`, `shouldOverrideUrlLoading`, `onCreateWindow`, and by the page's ad remover
  through the new `LeonceMagnet.ad()` call (each different ad box once). Toolbar button "⊘ N".
- Page zoom: `BrowserSettings.pageZoom` (prefs `page_zoom`), `applyPageZoom()`. Normal layout uses the WebView text zoom; Desktop site changes the layout width
  (`desktopViewportJs()`: 1280 px at 100%). Buttons A− / size / A+ beside ⤒ Top.

Limits:
- The short-clip check costs one or two small requests per stream, only while Auto play is On.
- A real video shorter than 2 minutes (or a file under 12 MB) is treated as a short clip and must be started from the card or the ▶ list.
- A long advert (over 2 minutes) from an unknown host is not recognised.
- The counter counts what this browser stopped; it is not a count of every ad a page tried to show.

Checked here: the ad remover script, with the new counting, still removes all test ads on the test page in a desktop browser.
Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV.
