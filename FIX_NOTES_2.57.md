# 2.57: auto-hide toolbar, tab strip

Changed file: app/src/main/java/com/example/leoncestb/BrowserScreen.kt (and app/build.gradle.kts: 2.57 / 257)
- `BrowserSettings.autoHideToolbar` (prefs `auto_hide_toolbar`, default on) and menu item.
- `barVisible`, `remoteTick`, `barMayHide` and a `LaunchedEffect` timer. The toolbar is inside `AnimatedVisibility` (expand/shrink + fade).
  `moveCursor`: Up at the top edge shows the toolbar; scrolling down at the bottom edge hides it.
- Tab strip (`LazyRow`) under the toolbar when `tabs.size > 1`. `selectTab()` and `closeTab()` are shared with the ▣ list.

Limits:
- Auto-hide works in Pointer mode only. In Focus mode the toolbar always stays, so it can be reached with the arrows.
- The page changes height when the toolbar hides or returns; some pages re-arrange slightly when that happens.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV:
1. Open a page and move the cursor into it: after 2.5 seconds the toolbar slides away.
2. Move the cursor to the top edge: the toolbar returns.
3. Open a second tab: the strip appears; press a tab to switch, × to close.
