# 2.58: Catch up page with Continue watching

Changed files:
- app/src/main/java/com/example/leoncestb/CinematicHome.kt: CinematicCatchUp replaced. It now shows a "Catch up" heading,
  a premium dark-gold background, and a "Continue watching" row of saved web streams. The hero, tabs and rows are removed.
- app/src/main/java/com/example/leoncestb/WebResume.kt (new): saved web-stream store (address, title, referer, stop time).
  Nothing is downloaded; only these values are kept (up to 20 items).
- app/src/main/java/com/example/leoncestb/BrowserScreen.kt: takeOver() records the stream handed to the player.
- app/src/main/java/com/example/leoncestb/MainActivity.kt: on player close, WebResume.onPlayerClosed() saves the position.

Behaviour:
- Closing a browser stream before the end at 5 s or later saves its stop time.
- Watched to 95% or more: the saved entry is removed.
- Continue watching plays the stream from the saved time (startPositionMs).
- Remove deletes one saved entry.

Limits:
- Cards have no poster image yet (a gradient is shown).
- Only streams started from the browser are saved; torrent and playlist playback are unchanged.

Not compiled here (no Android SDK in this sandbox). Build in Android Studio and test on the TV.

## Poster on Continue watching cards

- When a browser stream is handed to the player, the page's poster is read first: the video's poster attribute, else the page's og:image or twitter:image. It is turned into a full address and saved with the entry.
- Continue watching cards show that image behind the title; the gradient shows when there is no image.
- Not every site provides a poster; those cards keep the gradient.

## Watch It opens the browser

- Tapping Watch It in the main menu opens the Watch It browser directly (WatchItBrowser.open = true). The magnet engine stays in the Magnet panel.
- The browser's Back returns to the Watch It panel.

## Browser Home button and Quick access

- The browser's top-left button is now "Home": it leaves the browser and opens the app's Home page.
- The Magnet Shelf card is removed from the browser's Quick access grid. The shelf still opens from the ☰ menu.

## ☰ menu: Bookmarks, Downloads and History

- The ☰ menu lists Bookmarks, Downloads and History directly under Home.
- The menu panel scrolls, so the items at the bottom (Clear history and the rest) can be reached. The focused item scrolls into view.
- The Bookmarks, History and Downloads lists are a fixed-height scrolling list. The focused row moves the list to the last item.

## Address bar text

- The outlined address field with its floating label is replaced by a plain 44 dp box with a border.
- The address text (12 sp) sits inside the box, so it is no longer covered by the label.
- "Address or search" appears only while the box is empty. Go on the keyboard still opens the address.

## Magnet: save position only (no storage)

- "Save position" on the close prompt keeps only the magnet link, file, title and stop time. The downloaded files are deleted.
- Resume joins the torrent again and downloads its pieces from peers, then plays from the saved time.
- The saved magnet also shows in Catch up > Continue watching, next to the saved web streams. Remove deletes it.
- Needs peers: if the torrent has no seeds, resume will fail.

## Magnet bolt, banner and list

- ⚡ n works like ▶ n: it shows the number of magnets on the page, is enabled only when there are some, and opens the magnet list.
- A magnet banner, styled like the stream banner, appears at the bottom right when the page has magnets. It hides after 12 seconds. Its "⚡ Open list" button opens the list.
- The magnet list shows five magnets at a time, each with its title and magnet link. When focus reaches the fifth row, the next five load, until all are shown.
- Pressing a magnet opens the Send to Magnet Engine dialog. Cancel returns to the list.

## ⚡ button has no action

- The ⚡ n button in the top bar shows the magnet count only. Pressing it does nothing.
- The magnet list still opens from the banner's "⚡ Open list" button and from the ☰ menu's Magnet Shelf item.

## Magnet list opens on top of the web page

- The magnet list is now a dialog window. The web page is a native view, which draws over ordinary screen content, so the list was hidden behind it.

## Smoother scrolling on ad-heavy pages

- The background pop-up scan now runs every 6 seconds, and skips any run while the page is scrolling.
- The ✕ Close pop-up check runs every 6 seconds instead of 3, so it does less work during a scroll.

## Smoother scrolling on ad-heavy pages

- The page's ad script no longer watches style and class changes, which scrolling triggers constantly.
- Its full page scan runs about every 5 seconds, and not while the page is scrolling.
- The ✕ Close pop-up check runs every 6 seconds.

## Magnet stream stopping

- The engine's idle watchdog ended a stream after 45 seconds with no player connection (240 seconds before the first connection). A pause or a buffering stall could end the stream. It now waits 10 minutes.

## Magnet connection: reconnect instead of failing

- When a magnet stream's connection fails, the player reconnects at the same place. It tries up to 3 times, waiting 2, 4 and 6 seconds.
- The stream unavailable card shows "RECONNECTING" with the attempt number and the time it will resume from.
- After 3 failed attempts, the card changes to "CAN'T REACH THIS MAGNET" with the advice to try a different magnet, a Retry button, and Exit.
- Retry starts the 3 attempts again. Playing again clears the card.
- Other streams keep the "STREAM UNAVAILABLE" card as before.

## Pop-ups appearing briefly

- The page's ad script again checks a box the moment a page changes its style or class, so a pop-up is removed before it is drawn.
- That check is skipped while the page is scrolling, so scrolling stays smooth.

## Pop-ups never stay on screen

- Each newly added or restyled box is checked straight away, even while the page is scrolling.
- The full page scan still runs while scrolling, but at most every 3 seconds, so floating boxes are removed during a scroll too.

## Pop-up schedule restored to the earlier version

- The page's ad scan runs about every second, with no pause during a scroll, so floating boxes are removed as they appear.
- The ✕ Close pop-up check runs every 3 seconds.
- Trade-off: heavy ad pages may stutter during a scroll.

## Settings screen

- The ☰ menu has one "Settings" item. It opens a settings screen with four switches: Block ads, Remote (Pointer or Focus), Scroll debug, and Desktop site.
- Scroll debug is off by default.
- The four switches are removed from the ☰ menu. Their behaviour is unchanged.

## Magnet stalls and the error log

- Magnet stalls: a piece that gets no progress for 60 seconds is asked again. Any progress resets the clock. After 3 asks with no progress, the stream stops with the message "No peers are sending this part of the video. Try a different magnet."
- Error log: the app keeps the latest errors and crashes on the device (up to about 200 KB). Player errors, magnet stalls and crashes are recorded.
- Settings > Error log: shows the log, with a Clear button.

## Streams per page, magnet dialog, Catch up layout

- Pages that change address without a full load (common on streaming sites) now clear the previous page's streams, so the ▶ list shows only the current page's streams.
- The magnet dialog shows a seeder line above the buttons (checking, then seeders and peers, with a good / weak / no-seeders status).
- The magnet dialog shows the movie poster (the page's image, or a TMDB poster when a key is saved), and the file name in the inner card instead of the magnet link.
- Catch up: the heading area is 20% of the screen height, and the page scrolls with the remote.
- The pop-up schedule is the earlier version (about once a second, no pause during scroll).

## Catch up: Movies and Series panels

- The Catch up page has two premium panels side by side: Movies and Series. Each shows a count and its saved cards in a row that scrolls with the remote.
- A saved video goes to Series when its title or address shows an episode (S01E02, season 2, episode 4), or a series or TV page. Everything else goes to Movies.
- Magnets saved by position are sorted the same way, by their title.
- The header still takes 20% of the screen height, and the whole page scrolls with the remote.

## Catch up: six posters per row

- The Movies and Series panels stack one above the other, each full width.
- Each row holds six posters with 10 dp between them. Each poster cell has 6 dp of padding, and the poster is a 2:3 frame (height 1.5 × width).
- Each panel's grid is part of the page, so the page scrolls with the remote.

## CAF on the League panel

- The League panel lists "CAF Champions League" (code CAFCL). Its standings come from football-data.org, which doesn't cover CAF, so the panel shows the "no league table on your plan" notice until a second data source is connected.
- Fixtures for CAF also need that second source (for example API-Football). The channel picker's CAF keywords aren't added yet.
