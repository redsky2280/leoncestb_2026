# LEONCESTB+ Browser ⚡

The trimmed project now includes an embedded Android WebView browser inside the Watch It panel.
It does not launch Chrome, Opera, Firefox, or another external browser.

## Implemented

- Browser ⚡ entry point and branded dark toolbar.
- Functional premium Browser Home page shown when a new browser session opens, with central search, a Magnet Shelf tile, and four configurable website shortcut tiles.
- Website shortcuts open inside the existing embedded WebView: Movies New Released, TV Series Recently Aired, Galaxy HD New Movies, and Galaxy HD New Movies (TV).
- URL/domain/search input with HTTPS normalization and Google search fallback.
- Back, forward, refresh, new tab, tab selector, bookmark, menu, and fullscreen controls.
- Up to 10 WebView tabs, retaining each tab's WebView and navigation state while switching.
- Persistent bookmarks and browsing history using app-local SharedPreferences/JSON storage.
- Browser history list and clear-history action.
- Android DownloadManager handoff to the Downloads folder.
- Loading progress, page titles, navigation errors, SSL-error rejection, and popup suppression.
- Basic ad/tracker request blocking for common advertising hosts.
- Android TV-friendly focusable controls and Back-key behavior.
- Direct magnet interception through WebView navigation and a controlled JavaScript bridge for magnet anchors.
- Full-screen Magnet Shelf catalogue with six poster cards per row, search, visible titles, runtime text, and plot excerpts.
- Magnet Shelf scanning the loaded page for up to 100 genuine magnet anchors and de-duplicating them.
- Magnet validation and an explicit confirmation dialog before engine handoff.
- BrowserMagnetAdapter uses the existing MagnetEngine.fetchInfo and MagnetEngine.startStream methods.
- Existing PlaylistEntry, PlaybackRequest, PlayerScreen, and MagnetEngine components remain in use.

## Main files

- `app/src/main/java/com/example/leoncestb/BrowserScreen.kt`
- `app/src/main/java/com/example/leoncestb/BrowserMagnetAdapter.kt`
- `app/src/main/java/com/example/leoncestb/WatchItScreen.kt`

## Build and test

Open the `project` folder in Android Studio, allow Gradle sync, and build the debug APK. The development
sandbox does not contain the Android SDK, so the final compile and device test must be performed in Android
Studio with an installed Android SDK.

Verify on an Android TV and phone:

1. Watch It opens and the Browser ⚡ button stays inside the app.
2. A new browser session opens to the premium Browser Home page rather than immediately launching a website.
3. The central search field opens URLs and search terms inside the WebView.
4. Quick Access opens Magnet Shelf and the four configured website shortcuts without leaving the app.
5. Bookmarks, History, and Downloads remain available from the top-right browser menu.
6. URLs, domains, and search terms load in the WebView.
7. TV remote focus, Back, tabs, bookmarks, history, fullscreen, and downloads work.
8. The ⚡ Magnet Shelf opens as a full-screen catalogue with six cards per row.
9. Each card shows a best-effort poster image, title, runtime, and plot excerpt from the loaded page.
10. The shelf scans the page, removes duplicate links, and searches the detected list.
11. Selecting a shelf item opens the confirmation dialog rather than starting automatically.
12. Send to Player uses the existing MagnetEngine and built-in PlayerScreen.
13. The existing Magnet page and all other main-menu panels still behave as before.

Poster, runtime, and plot values depend on what the website exposes near each magnet anchor. When a site
does not expose those fields, the card uses a placeholder poster and an unavailable-metadata label.

## Browser full screen, remote cursor, compact layout

- While the browser is open, the app hides its side menu and header, so the browser fills the screen.
- A remote cursor: arrows move it, OK presses what is under it (toolbar buttons, menu items, Home page cards, links on the page). It scrolls the page or the Home page at the top and bottom edges.
- Smaller toolbar buttons and address bar; the Home page title, tiles and search are smaller, and the Home page scrolls.
- The brand line is removed from the Home page.
- Sidebar menu items and the menu toggle show the emerald focus ring when the remote is on them.

## Shelf paging, poster loading, Back

- The Magnet Shelf shows six magnets (one row). "Load N more" adds the next row of six; the list scrolls.
- Posters are cached, downsampled to about 360 px, and downloaded three at a time with timeouts.
- Back closes the shelf first, then goes back through the page history, skipping duplicate and blank entries.

## Loading bar and Home search bar

- Opening a shortcut from the Home page shows the gold loading bar straight away.
- The loading bar is 6 dp thick.
- The Home search bar is about half its previous height (about 34 dp instead of about 70 dp), with a smaller ⌕ icon and a smaller "Start browsing" button.

## Address bar and buttons

- The toolbar address bar and the Home search box can be clicked with the remote cursor, so you can start typing.
- Go on the on-screen keyboard opens the address (or starts a search on the Home page).
- Start browsing with an empty search box moves focus to the search box.
- Every toolbar button, menu item and Home page card has an action.

## Home search

- While the Home search box is being typed in, the remote passes arrows, OK and Enter to the text box, so the keyboard's Go starts the search.
- OK with nothing under the remote cursor goes to the focused control, so the Start browsing button works.

## Address text, complete pages, pop-up ads, cursor

- The address bar text is white and easy to read.
- Pages are no longer cut short: the browser hides only known ad elements, not any element whose name contains "ad", "banner" or "overlay".
- A "✕ Close pop-up" button appears on the page when a large floating box covers it. It presses the pop-up's own close button, or removes the box if it has none.
- The remote cursor is drawn above the web page, so it stays visible over ads.

## Scrolling a page to the top

- The remote cursor's edge scrolling runs the page's own scroll script, so pages scroll up and down.
- A "⤒ Top" button at the bottom right of the page jumps to the top of the page.

## Top button

- The ⤒ Top button now scrolls the page window and every scrolled box inside the page back to the very top, so sites that scroll an inner box also reach the top.

## Pop-ups, Back and the Block ads switch

- Pop-ups are removed automatically as they appear, unless the ☰ menu's "Block ads" is Off. A large floating box is removed, or its close button is pressed when it has one. Boxes with many links (page content) are left alone.
- ☰ menu: "Block ads: On/Off" (on by default). It also controls ad-host blocking and ad-box hiding for pages that load after the change.
- Back goes to the previous page of the tab, then to Home. From Home, Back returns to Watch It. The ‹ button does the same.

## Pop-ups, Back and the Block ads switch

- Pop-ups are removed automatically as they appear, unless the ☰ menu's "Block ads" is Off. A large floating box is removed, or its close button is pressed when it has one. Boxes with many links (page content) are left alone.
- ☰ menu: "Block ads: On/Off" (on by default). It also controls ad-host blocking and ad-box hiding for pages that load after the change.
- Back goes to the previous page of the tab, then to Home. From Home, Back returns to Watch It. The ‹ button does the same.

## Lighter page scripts

- The pop-up remover no longer watches every page change. It checks every 3 seconds.
- The ✕ Close pop-up check runs every 3 seconds instead of every 1.5 seconds.

## Bolt button count

- The ⚡ button shows how many magnets the shelf is showing: 6 at first, then 12, 18 and so on as you press Load more. It returns to 6 when the shelf closes.

## Remote mode: Pointer or Focus

- ☰ menu: "Remote: Pointer" or "Remote: Focus".
- Pointer: the round cursor moves with the arrows; an emerald outline shows what it is over; OK presses it.
- Focus: no cursor. The arrows move the emerald focus ring from one control to the next; OK presses the focused control.

## Bolt button

- The ⚡ button shows the total number of magnets found on the page. It does nothing when pressed. The Magnet Shelf is opened from the ☰ menu.

## Magnet Shelf (☰ menu)

- A plain list: one magnet per row with its name and link, a search box, and a count (for example "12 of 50").
- Pressing a magnet closes the list and opens the Send to Magnet Engine confirmation.
- No posters are loaded, so the list opens without waiting for images.

## Magnet Shelf list: Load more

- The list shows the first 10 magnets. A "Load N more" button at the bottom adds the next 10 each time.
- The header shows how many are showing out of the total, for example "20 of 50".
- A new search starts again from the first 10.

## Smaller pop-ups

- Pop-up detection now catches boxes covering about 4% of the screen or more (was 15%), on any layer above the page, and any box marked as a dialog.
- Cancel, Not now and Later count as close buttons. Accept is never pressed.
- Pop-ups inside a separate frame from another website cannot be reached by the browser.

## Scroll debug readout

- ☰ menu: "Scroll debug: On/Off". When On, a small box at the top left of the page shows how far the page window is scrolled (window=) and how far its most-scrolled box is scrolled (inner=), with that box's name. It updates every second.

## Send to Magnet Engine dialog

- Dark card layout: a 142 × 213 dp poster with 8 dp corners, the title, runtime, quality and playable file count, the description, and the magnet link.
- Cancel returns to the Magnet Shelf if the release was picked from it.
- Add to list saves the magnet to Added Magnets without starting playback.
- Send to Player resolves the magnet and opens the built-in player.

## Toolbar: larger address bar, smaller buttons

- The address bar keeps its original height, with smaller text, and takes all the width left by the buttons.
- The buttons on both sides are smaller (28 dp high, 10 sp text; the bolt button is narrower).

## Page top fix (version 2.49)

- The web page area now takes only the space below the toolbar (it is sized to what is left and clipped to it), and the toolbar is layered above it, so nothing of the page can sit under the toolbar.
- ⤒ Top now also undoes any page zoom and resets the WebView's own scroll before running the page's scroll-to-top script, so the site's header strip comes fully into view.
- Remote cursor edge scrolling scrolls the page window first, then the box the site really scrolls (also when that box has not been scrolled yet), and falls back to the WebView's own scroll when the page is zoomed.
- Pointer mode: pressing Up at the top edge of a page that is already at its very top moves the cursor onto the toolbar (before, the cursor stayed stuck at the top edge).
- ☰ menu: "TV edge margin: On/Off" (off by default, remembered). On adds a safe margin around the browser for TVs that cut off the screen edges.
- Scroll debug readout also shows the page zoom and visual viewport offset (zoom=, vvTop=).
- Fullscreen and all toolbar buttons are unchanged.

## Desktop site (version 2.50)

- ☰ menu: "Desktop site: On/Off" (off by default, remembered between sessions).
- On: every tab, including new tabs, shows sites in their full computer layout with the top menu.
  The browser presents itself as a desktop Chrome, lays each page out 1280 pixels wide and shrinks it to fit the TV screen.
- Off: pages load in the normal layout, as before.
- Switching reloads the open tabs so each site sends the right version.

## Everything stays in the browser (version 2.51)

- The Watch It browser never opens another browser or app for a link.
- Web links, links that ask for a new window, and pop-up links open in the current tab.
- Links written for another app (intent://): the web address inside them opens in the current tab. With no web address they are stopped and a short message is shown.
- Other link types (market://, tel:, mailto: and similar) are stopped and a short message is shown.
- Magnet links still open the in-app magnet player. Detected video streams still play in the built-in player.
- Downloads still use the device's download service and are saved to Downloads; no browser is opened.

## New tab links, downloads list, built-in player only (version 2.52)

- Links that ask for a new window open in a new Watch It tab. The page the link was on stays open in its own tab.
  A short message shows how many tabs are open. Back at the first page of such a tab closes it and returns to the page the link was on.
- With 10 tabs open, the link opens in the current tab and a message says so.
- Pages cannot open windows by themselves; only a link the user presses opens a tab. With Block ads on, new windows to ad hosts are dropped.
- ▣ Open tabs: choosing a tab now shows that tab's own page.
- ☰ > Downloads lists the files this browser downloaded, newest first, with progress. Press a finished video or audio file to play it in the built-in player. Delete removes the entry and its file.
- New downloads are saved in the app's own Downloads folder on the device (Android/data/com.example.leoncestb/files/Download). They are removed if the app is uninstalled.
- The VLC option is removed from the whole app. Every video plays in the built-in player.

## Stronger ad and pop-up blocking (version 2.53)

With ☰ "Block ads: On" (the default):
- Small floating ads are removed: round bubbles, corner boxes and fake notifications that stay on screen while the page scrolls, together with their × mark.
- Ads are checked the moment a script adds them to the page, so an ad that the site keeps putting back is removed again before it is drawn.
- An ad removed once is also hidden by a style rule on that page.
- The remover starts when the page first shows, not only when it has finished loading. It also covers ads placed outside the page body.
- More advertising, pop-up and push-notification hosts are blocked (about 120). Page jumps to those hosts are stopped as well.
- New windows: a press opens a new tab only for the link that was pressed or for a page of the same site. Other new windows are treated as ad windows and dropped, with the message "Blocked an ad window".
- Video players (boxes holding a video or a full-screen frame) are never removed.

Limits:
- Ads that are part of the page itself (same site, no floating box) are not removed.
- A site's own small floating picture button with a very high layer number can be removed as an ad. Turn Block ads Off for that site if a needed button disappears.

## Stream button, Stream detected card, safe take-over (version 2.54)

- Toolbar: a "▶ N" button next to ⚡ shows how many video streams the current page has loaded. It opens the stream list.
- When a page's first stream is found, a "STREAM DETECTED" card slides in at the bottom left of the page with a pulsing light, the stream type
  (HLS, DASH, MP4...) and the host. Buttons: "▶ Play in player", "All N" (when there are more) and "✕". The card leaves by itself after 12 seconds.
  It replaces the old dialog that interrupted the page.
- Stream list: each stream shows its type, host and file name. The remote starts on the first stream. Choosing one starts the built-in player.
- The list is per tab and is emptied when the tab opens another page. The same video asked for again counts once. At most 15 streams are listed.
- Take-over: before the built-in player starts, every page's video and sound are paused and the pages are put to sleep, then the player starts
  after a short wait. Only one player decodes video at a time.
- The stream is requested with the page's address (Referer), the browser's identity and the site's cookies.
- The browser, its tabs and pages are kept while the player is open. Closing the player returns to the same page. The page's video stays paused.
- Downloads and magnets played from the browser use the same safe hand-over.
- Leaving the browser (Watch It button or Back on the Home page) closes its pages as before.

## Auto play streams, resume in page, per-site ads, quality picker (version 2.55)

- ☰ "Auto play streams: On/Off" (off by default, remembered). On: the first video stream a page loads goes straight to the built-in player, with automatic quality.
  It does not start again within 8 seconds of coming back from the player.
- Resume in page: when the built-in player closes, the page's own video moves to the time where the player stopped and continues playing. A short message shows the time.
  Live streams continue from the live point.
- ☰ "Ads on <site>: Blocked/Allowed" (shown on a web page while Block ads is On, remembered). Allowed turns ad and pop-up blocking off for that website only; the page loads again.
- Magnet links are now collected on every page, also where ads are allowed or Block ads is Off.
- Quality picker: choosing an HLS or DASH stream in the ▶ list reads its picture qualities and shows Auto, 4K, 1080p, 720p and so on. The chosen quality is used by the built-in player.
  A stream with one quality, or one that cannot be read, plays straight away. MP4 and other single files play as they are.
- The card's second button is "Quality" (or "Streams N") and opens the list.
- In the built-in player, Quality > Auto also clears a quality chosen in the browser.

## Skip advert streams, blocked ads counter, page zoom (version 2.56)

- Auto play streams now checks each stream before it plays. A stream is a short clip (advert or preview) when it comes from an advertising host,
  has an advert word in its address (ad, ads, preroll, vast, promo...), is an HLS or DASH video shorter than 2 minutes, or is a single file smaller than 12 MB.
  Short clips are skipped; the first full-length or live video of the page goes to the built-in player. Once per page.
- A skipped clip still shows the "STREAM DETECTED" card, and is marked "SHORT CLIP" in the ▶ list, so it can be played by hand.
- Toolbar: "⊘ N" next to ☰ shows how many ads and pop-ups were stopped on the current page (blocked requests, removed ad boxes, blocked ad windows and jumps).
  It shows "⊘ off" on a website where ads are allowed. Pressing it shows the number in words. The count starts again on each page.
- Page zoom: "A−", the current size and "A+" sit next to "⤒ Top" at the bottom right of the page. Steps of 10%, from 50% to 200%, remembered.
  Pressing the size returns to 100%. Normal layout: the text gets bigger or smaller. Desktop site: the whole page gets bigger or smaller and still fits the screen width.

## Auto-hide toolbar and tab strip (version 2.57)

- ☰ "Auto-hide toolbar: On/Off" (on by default, remembered).
- On, in Pointer mode on a web page: the toolbar slides away 2.5 seconds after the last remote press once the cursor has left the top of the page,
  and at once when the page is scrolled down from the bottom edge. The page then uses the full height of the screen.
- Moving the cursor up to the top edge of the screen brings the toolbar back, with the cursor on it. That press does not scroll the page.
- The toolbar stays in place while a page is loading, while the ☰ menu or a list is open, while typing an address, on the Home page, and in Focus mode.
- The page is never drawn under the toolbar: the page area grows and shrinks with it.
- Tab strip: with two or more tabs open, a row under the toolbar shows every tab. One press switches to a tab; × closes it. The tab on display is marked ● and outlined.
  The strip hides and returns with the toolbar. The ▣ list still works.
- Closing the tab on display now shows the tab next to it, with its own address and page.
