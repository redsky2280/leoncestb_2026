# LeonceSTB+ changes (pass 1)

- Version 2.48 (versionCode 248): Watch It now reads paginated release metadata and magnets from a
  configurable HTTPS backend API. The existing Watch It magnet engine and built-in player are unchanged;
  backend deployment files are in `watchit-backend/`.

## Wiring
- Accounts tab now shows the portal list and Add Portal form (PortalScreen / AddPortalScreen).
- Live TV tab now shows LiveTvScreen instead of a placeholder.
- First portal added is set as active automatically.

## Playback
- Added Media3 ExoPlayer (exoplayer, exoplayer-hls, ui) with a full-screen PlayerScreen.
- "Play" button in the Live TV preview calls action=create_link for the selected channel,
  then plays the returned stream. Back or Close returns to the app.

## Stalker/Ministra
- After handshake, get_profile is called (non-fatal if the portal rejects it).
- Active portal is read fresh each time, so switching accounts takes effect.

## Network
- Cleartext HTTP allowed via network_security_config (most Stalker portals are http://).

## Not done yet
- Movies, Series, EPG: still placeholders. Need portal response samples to build.
- VLC: not added. ExoPlayer is the primary player.
- Multi-account verification: not added yet.
- URL building is still duplicated in PortalAuthenticator and PortalRepository.
- Not compiled. Build in Android Studio and report any errors.

## Pass 2
- Accounts added to the phone bottom navigation bar (was only reachable from Home before).

## Pass 3: Movies, Series, EPG
- Movies: type=vod, get_categories, then get_ordered_list (page 1 per category). Play uses create_link.
- Series: type=series with the same flow. Episodes are shown as buttons when the portal lists them,
  and create_link is called with series=<episode>.
- EPG tab: channel list on the left. Selecting a channel loads get_short_epg (next 10 programmes).
- Not yet: pagination beyond page 1, EPG in the Live TV preview, search, posters.
- These use standard Stalker/Ministra calls and are unverified against your portal. Fields may differ.

## Pass 3
- Movies/Series: detail card (title, Play, episodes) moved above the title list so it is visible.
- Live TV: channel category match falls back to genre_id when tv_genre_id is missing.
- Not verified on a device: EPG and category results depend on the portal's real responses.

## Pass 4: media player
- PlayerScreen rewritten: seek slider, play/pause, previous/next, subtitles, audio tracks,
  playlist panel, time display, tap-to-show/hide controls (auto-hide during playback),
  fullscreen (landscape + hidden system bars).
- Playback now receives a playlist (PlaybackRequest). Live TV playlist = channels in the
  current category. Movies playlist = titles in the current category. Series playlist = episodes.
- Stream links are requested only when an item is played (not for the whole playlist up front).
- MainActivity handles rotation without restarting playback (configChanges).
- Not verified on a device.

## Rebrand check
- App name (launcher label) is "LeonceSTB+" in res/values/strings.xml.
- Project name is "LeonceSTB+" in settings.gradle.kts.
- No other visible "LeonceSTB" text found in the UI. Theme names and the package
  com.example.leoncestb are internal and unchanged, so existing installs can still update.

## Pass 5: settings and branding
- Settings screen replaces the placeholder: start page, hide player controls automatically,
  play next item automatically, and version info. Saved on the device.
- Visible branding already reads LeonceSTB+ (launcher name, project name, headings).
  Internal names (LeonceSTBTheme, Theme.LeonceSTB, the saved-data key) are unchanged on purpose.
- Not verified on a device.

## Pass 6: grid views and thumbnails
- Movies and Series: titles shown as a poster grid (artwork from screenshot_uri).
- Live TV: List / Grid toggle. Grid shows channel logos as thumbnails.
- Thumbnails.kt: shared image loader with an in-memory cache. Titles show as text if no image loads.
- Not verified on a device. Artwork depends on the portal returning absolute image URLs.

## Pass 7: Home previews
- Home shows Continue watching, Recently watched, Favourite channels, and Recently added.
- Recently watched and Continue watching are saved on the device when you play something.
- Playback position is saved every 5 seconds and on exit. Continue watching resumes from there.
- Live TV preview has an "Add to favourites" button. Favourites show on Home.
- Recently added uses the portal's ordering by added date (sortby=added). If the portal ignores this, the row will be empty.
- Not verified on a device.

## Pass 8: Live TV layout and remote focus
- Categories are a vertical column on every screen size, between the main menu and the channels.
- Focused category, channel, and tile items show a visible blue ring, so the remote cursor is easy to see.
- When a category opens, focus moves to its first channel.
- Moving focus onto a channel updates the Live Preview, so you can see it before pressing OK.
- On narrow screens the preview sits below the channel list.
- Not verified on a device.

## Pass 9: Live TV preview
- New ChannelPreview.kt: the preview shows a live picture of the focused channel (muted), the channel name,
  a category and portal line, a Now and Next schedule with a progress bar for the programme on air,
  and two buttons: Play and Favourite (filled star when saved).
- Picture: starts 600 ms after focus settles, so fast remote movement doesn't request every stream.
- Now and Next: uses get_short_epg. Uses start_timestamp and stop_timestamp when the portal sends them;
  otherwise shows the first two programmes without times.
- OK on a channel plays it straight away in the main player.
- On phones the preview sits below the channel list and scrolls if needed.
- Not verified on a device. Depends on the portal's guide data.

## Pass 10: navigation, Live TV, player
- Main menu collapses to icons (76 dp). It expands (225 dp, animated) when any menu item has focus,
  or when the ☰ button is pressed. Labels fade and slide in with the expansion.
- Focus ring on menu items, Live TV items and channel tiles is now emerald green (3 dp).
- Live TV keeps its loaded channels when you leave and come back, so it doesn't reload.
  Pressing Retry still reloads.
- Live TV preview sits at the top right of the screen, sized to its content.
- Player: CC (subtitles) and Track (audio) buttons are at the top right. The bottom row has
  Prev, Play/Pause, Next, Playlist (Episodes for series), and Full.
- Player remote control: any key shows the controls, Play/Pause keys work, focus starts on Play,
  and Left/Right on the seek bar jump 10 seconds.
- Playlist opens scrolled to the item that is playing.
- Not done yet: full-screen movie and series details, the seasons page, and the EPG channel preview.
- Not verified on a device.

## Pass 11: subcategories in Live TV
- A subcategory column sits between the categories and the channels.
- Subcategories come from the channel name before ":" or "|" (for example "US: FOX SPORTS 1" is under "US").
  Channels without that pattern are listed under "Other".
- Selecting a subcategory shows only its channels. The subcategory list resets when you pick another category.
- Not verified on a device. If your portal groups channels another way, send a sample of its channel list.

## Pass 12: Live TV reopening
- Live TV remembers the last category, subcategory, channel, and list/grid view, so reopening it lands where you left off.
- Channel preview keeps stream links for 90 seconds and programme guide data for 5 minutes, so reopening shows the picture and Now/Next immediately.
- Not verified on a device.

## Pass 13: Live TV preview as the playback area
- OK on a channel plays it in the preview with sound. Moving the cursor keeps the preview muted.
- Full screen button under the picture opens the channel in the full player (with its playlist).
- Under the picture: channel name, Favourite button, and the line-up: NOW (time, progress bar, description),
  NEXT, and LATER (up to three programmes with start times).
- Not verified on a device. Descriptions and times depend on the portal's guide data.

## Pass 14: menu on phones and TV, Home accounts, smaller Accounts text
- The collapsing menu now works on phones and TV. On phones it replaces the bottom bar: it
  shows icons and expands over the content (☰ button, or focus on TV). Choosing a page closes it.
- Home: the welcome panel is replaced by saved portal accounts, lined up to the right. Tapping one
  makes it the active portal. With no accounts, it shows "Add portal".
- My Accounts and Add Portal: smaller text, buttons and padding so the whole panel fits.
- Not verified on a device.

## Pass 15: add card on Home
- The saved accounts row starts with a "+" card at the far left. Tapping it opens Accounts on the Add Portal form.
- New portals appear to the right of the "+" card. The row scrolls sideways if there are many accounts.
- Not verified on a device.

## Pass 16: visible focus on buttons
- Every Button and OutlinedButton now uses TvButton / TvOutlinedButton (TvButtons.kt).
  When focused, they show a 4 dp purple ring, so the remote cursor is always visible.
- Not verified on a device.

## Pass 17: full-screen movie details
- Tapping a movie opens a full-screen page: the poster as the backdrop, a poster card, and the details:
  release date, duration, genre, ratings, description, director and cast.
- Play starts the movie from the beginning. Resume appears when a saved position exists and starts there.
- Back returns to the grid. Series still use the existing card.
- The movie details request uses the field names get_info, description, releasedate, duration, genres_str,
  rating_imdb, rating_kinopoisk, director, and actors. Fields the portal doesn't send show "—".
  A sample of the portal's movie details response is needed to confirm these names.
- Not verified on a device.

## Pass 18: series details, seasons, episodes
- Tapping a series opens the full-screen series page (poster, description, release date, duration,
  genre, ratings, director, cast) with a View Seasons button.
- View Seasons opens the seasons list. Opening a season shows its episodes. Tapping an episode plays it.
- Seasons come from the portal's get_seasons request if it answers. Otherwise the episodes the portal
  already lists are shown as one season. Confirm the request name and season fields against a sample.
- Back steps back one level at a time: episodes, seasons, details, then the grid.
- Not verified on a device.

## Pass 18: full-screen series page and seasons
- Tapping a series opens a full-screen page: poster backdrop, description, release date, duration, genre,
  ratings, director, and cast. Buttons: View Seasons, Play (first episode), and Resume (last watched episode).
- View Seasons opens a page with the seasons on the left and the episodes of the chosen season on the right.
  Each episode has a Play button.
- Seasons come from the portal's details response if it sends a "seasons" list. Otherwise all episodes
  appear as "Season 1". A sample of the details response is needed to confirm the season data.
- Not verified on a device.

## Pass 19: series Play, Resume, View Seasons; top-right clock
- View Seasons now uses the season list the page loads from the portal. The page used to show an empty
  local copy, so the button appeared to do nothing.
- Seasons: if the portal has no season list, the app tries the series' episode list. If it still finds
  nothing, the seasons page says so.
- Play starts the first episode of the first season. If there are no episodes, it shows a message.
- Resume is always shown. It continues the last watched episode, or starts episode 1 if nothing was watched.
- Top-right of the header: small time and date, refreshed every 15 seconds. Shown on TV and phone.
- Not verified on a device. Season data depends on the portal's responses.

## Pass 20: Resume after playback starts
- Series Resume appears only once an episode has a saved position (after playback has started).
  Movie Resume already worked this way.
- Not verified on a device.

## Pass 21: app icon, TV banner, and opening screen
- New app icon: emerald ring with a sky-to-purple play mark on a dark background.
  Adaptive icon for Android 8 and newer; PNG-style icons (webp) for Android 7 and older.
- Android TV banner (640x360) shown on the TV home screen, with the mark and LEONCE STB+ wordmark.
- Opening screen: the dark background with the app mark while the app starts (Android splash screen API,
  using the androidx core-splashscreen library).
- Not verified on a device.

## Pass 22: TV menu and panel selection
- Menu items, category and channel rows, and cards used two focus targets (focusable() plus clickable()).
  On Android TV the OK key could land on the wrapper that doesn't run the click, so selecting Live TV,
  Movies, Series, or EPG did nothing. Each item now has one focus target: the clickable itself.
- Focus highlights use hasFocus, which works with this layout.
- The player's seek row is unchanged.
- Not verified on a device.

## Pass 23: Accounts panel
- Accounts text is smaller (8–14 sp) and the content uses about 70% of the panel width.
- Tapping an account opens a full-screen dialog with its name, URL, MAC address, status,
  Use this portal, and Delete. Back or the remote's Back key closes it.
- Add Portal form text is smaller too.
- Not verified on a device.

## Pass 24: Accounts names and account overlay
- Account names are medium size (14 sp).
- Opening an account shows an overlay over the Accounts area only, so the left menu stays visible.
  A "<" button at the top left returns to the account list. The remote's Back key does the same.
- Not verified on a device.

## Pass 25: account types on the Accounts panel
- Rounded type bar at the top of Accounts: Stalker Portal, Xtream Codes, M3U Playlist.
- Stalker Portal form: Name, Portal URL, MAC address. Buttons: Save & Connect, Cancel.
- Xtream Codes form: Name, Username, Password, Server address. Buttons: Save & Connect, Cancel.
- M3U Playlist form: Name, Playlist link. Buttons: Save & Connect, Cancel, Attach File.
  An attached file is copied into the app's private storage.
- Save & Connect checks the account before saving: Stalker handshake, Xtream player_api login, or M3U playlist header.
- Accounts store their type and extra fields. Account details show the fields for each type.
- Browsing (Live TV, Movies, Series, EPG) works for Stalker accounts only; Xtream and M3U browsing is the next step.
- Passwords are stored in the app's private storage, not encrypted.
- Not verified on a device.

## Pass 26: Playlist page and encrypted passwords
- New Playlist page in the left menu (between Series and EPG).
- Xtream Codes accounts: choose the account, then Live TV, Movies, or Series. Each shows its categories.
  Series open to their seasons and episodes, each with a play action.
- M3U accounts: the playlist's groups are the categories. Entries play directly.
- Xtream passwords are encrypted with an Android Keystore key. Values saved before this change still open.
- Browsing uses the standard Xtream Codes API (get_live_categories, get_vod_streams, get_series, get_series_info).
- Not verified on a device or against a real Xtream server.

## Pass 27: Playlist overview
- Playlist opens to an overview with a mini panel per saved playlist, in two sections:
  XTREAM CODES and M3U PLAYLISTS. Each mini panel shows the name, type, server or link, and ACTIVE if set.
- Opening a mini panel shows that playlist's content (Live TV, Movies, Series for Xtream; the grouped list for M3U).
- When there are several playlists of the same type, a row of buttons at the top switches between them.
- "<" or the remote's Back key returns to the overview.
- Not verified on a device.

## Pass 28: menu, header, Accounts layout, prefilled fields, Attach File
- Left menu: the page list scrolls, and the focused item scrolls into view (TV and phone).
- Header: shows "CONNECTED · name" when an active account exists, otherwise "NOT CONNECTED".
- Clock: time and date on one line, the same on TV and phone.
- Accounts: the form is on the left and saved accounts on the right, so both fit without scrolling. The
  saved list scrolls only when there are many accounts. The keyboard resizes the screen (adjustResize).
- Portal URL and Xtream server address start with "http://". MAC address starts with "00:1A:79:".
- Attach File uses the system file picker. If the device has none, a message suggests pasting the link.
- Not verified on a device.

## Pass 29: branded opening screen
- After the app icon appears, a branded opening screen shows the mark, LEONCE STB+ in the app colours,
  a green rule, and the tagline, on a dark glow. It fades in and out over about two seconds.
- Android's built-in splash still shows only the app mark, because it supports a single icon.
- Not verified on a device.

## Pass 30: clock in the player
- The player's top bar shows the time and date, next to the CC and Track buttons.
- Not verified on a device.

## Pass 31: main area takes 90% of the width
- One layout for TV and phone: the left menu takes 10% of the width (at least 64 dp), and the page fills the rest.
  On TV that is 90%. On phones the 64 dp minimum makes it about 82%.
- An expanded menu floats over the page instead of pushing it, so the page keeps its width.
- Not verified on a device.

## Pass 32: player clock shows time only
- The player's top bar clock shows only the time, without the date.

## Pass 33: emerald focus on thumbnails
- Home preview cards (Continue watching, Recently watched, Favourite channels, Recently added) show an
  emerald ring when the remote cursor is on them.
- Movies and Series posters show the same emerald ring.
- Not verified on a device.

## Pass 34: manifest fix
- Removed a duplicate android:windowSoftInputMode on the MainActivity element, which caused a build error.

## Pass 34: manifest fix
- Removed a duplicate android:windowSoftInputMode on the MainActivity element, which caused a build error.

## Pass 35: Live TV and Accounts layout
- Live TV: the "Watch Live Television" header is removed. The page title and welcome line are smaller
  (14 sp and 7 sp), so the content starts higher.
- Categories and the new channel column have rounded corners and start at the top of the page.
- The column beside Categories lists the channels of the selected category. Tapping one plays it in the preview.
- Accounts: the page title and welcome line are removed. The Accounts content uses 70% of the page height, starting at the top.
- Not verified on a device.

## Pass 35: Live TV and Accounts layout
- Live TV: the "Watch Live Television" header is removed. The page title and welcome line are smaller
  (14 sp and 7 sp), so the content starts higher.
- Categories and the new channel column have rounded corners and start at the top of the page.
- The column beside Categories lists the channels of the selected category. Tapping one plays it in the preview.
- Accounts: the page title and welcome line are removed. The Accounts content uses 70% of the page height, starting at the top.
- Not verified on a device.

## Pass 36: About page in Settings
- The About card in Settings has an About button. It opens a page with the app version, Android version,
  device, device type, package name, saved accounts and the active account, and notes on what the app does,
  data storage, and content use. Back or the remote's Back key returns to Settings.
- Not verified on a device.

## Pass 37: emerald account type labels
- The Stalker Portal, Xtream Codes, and M3U Playlist choices are emerald green and bold. The selected
  choice has a soft emerald background.
- The type label on each saved account card is emerald green.
- Not verified on a device.

## Pass 38: season loading
- Seasons are read from the portal's season list (get_ordered_list with season_id=0), and each season's
  episodes from its own request. The old get_seasons request is no longer used.
- If the portal gives episodes without seasons, they appear as one season. The episode list from the series
  list is the last fallback.
- Not verified on a device against your portal.

## Pass 39: opening screen timing
- The branded opening screen stays on screen for about 4 seconds, 2 seconds longer than before.

## Pass 40: Open button on playlist panels
- Each playlist mini panel has an Open button, in addition to tapping the panel.

## Pass 41: Open button removed
- The Open button on playlist panels is removed. Tapping the panel opens the playlist.

## Pass 42: Accounts height
- The Accounts content uses 60% of the page height, starting at the top. The lower 40% is left for the virtual keyboard.

## Pass 43: M3U playlist in Live TV
- A connected M3U playlist shows its groups as categories and its entries as channels in Live TV.
  Previews and playback use the playlist's own addresses.
- Xtream Codes accounts are not yet shown in Live TV or the EPG panel.
- Not verified on a device.
- Live TV for M3U playlists: groups become categories and entries become channels; previews and playback use the playlist's addresses.

## Pass 44: Home shortcuts, playlist preview, player changes
- Home: an active Stalker card opens Live TV. An M3U or Xtream card opens the Playlist page.
- Playlist: the page title is smaller. The open playlist is remembered, so returning from the player
  goes back to that playlist's content, not the overview.
- Playlist: a preview at the top right plays the first channel muted, or the channel under the cursor.
  A "Full screen" button below it opens the channel in the player.
- Player: the Close button is "<". The playlist list opens on the left and groups channels by category;
  each group expands, and "<" closes the list.
- Not verified on a device. Stalker Live TV loading and crash need the device log.

## Pass 45: subscription end on Home cards
- Each saved account stores its subscription end date when it is saved. Xtream Codes reports it (exp_date).
  Stalker portals report it if the profile includes expire_billing_date. M3U playlists have no expiry.
- Home account cards show "Sub active until: <Month day, year>", or "Not provided", "Unlimited", or "No expiry".
- Not verified on a device. The Stalker date field name is a best guess.

## Pass 46: full movie and series lists; category focus
- Movies and Series load every page of a category, not only the first 14 titles.
- Moving the remote cursor onto a category chip at the top selects that category, so left and right move between categories. Series use the same screen.
- Not verified on a device.

## Pass 47: Live TV main display redesigned
- Layout: categories on the left. Top: the live picture with a channel info card beside it (name, number,
  category, portal, and Full screen). Middle: the category's channels as a row of cards with LIVE badges.
  Bottom: recently watched channels.
- Moving the cursor onto a channel card selects it (muted). OK plays it with sound.
- The separate channel list and the List/Grid switch are removed from Live TV.
- Built in LeonceSTB+'s own colours. Not verified on a device.

## Pass 48: playlist opens its EPG page and streams
- Clicking a playlist opens the EPG page for it, with its channels on the left and the stream on the right.
  The first channel starts streaming with sound.
- Full screen on that page opens the channel in the player with the playlist's channels.
- Choosing EPG from the left menu shows the Stalker guide, as before.
- M3U playlists have no programme guide, so the line-up shows "isn't available."
- Not verified on a device.

## Pass 49: Home, Live TV start, player focus, playlist EPG, saved channels
- Home: the Portal Connection card is removed; the Explore cards follow Saved Portal Accounts.
- Home cards are taller and the subscription caption wraps, so the date is fully visible.
- Missing subscription dates are looked up in the background for saved accounts (Stalker tries more fields).
- Live TV: focus moves to the first channel shortly after the page opens, not to the menu.
- Live TV shows the channels saved from the last visit at once, then refreshes them in the background.
- Player: when the playlist opens, focus moves to the current channel in it.
- Playlist EPG: categories on the left, the channels of the chosen category in the middle, and the stream on
  the right. A channel plays when chosen; the previous channel keeps streaming until another is chosen.
- Not verified on a device. Stalker subscription field names are best guesses.

## Pass 50: Live TV full screen
- Live TV fills the whole screen: the left menu and header are hidden while it is open.
- A "<" button at the top left returns to Home. The Back key does the same.
- Not verified on a device.

## Pass 51: Playlist and EPG full screen
- The Playlist and EPG pages fill the whole screen, like Live TV. The "<" button at the top left (or the Back key)
  returns to Home.
- Not verified on a device.

## Pass 52: Playlist profile and navigation
- The Playlist page no longer shows the playlist cards. Choosing a playlist card on Home opens its profile.
- Profile: the playlist name, three cards (Live TV, Movies, Series), then rows for Continue Watching,
  Recently Added, Favourite Channels, Favourite Movies, Favourite Series, and Recently Watched.
- Live TV (and Movies, Series) opens the group cards. A group opens its channels: a scrolling list on the left,
  and the stream on the right with Play/Pause, Full screen, and Favourite below it.
- Back steps one page at a time: channels, groups, profile, then the empty Playlist page, then Home.
- Returning from the full-screen player lands on the same channel page.
- Recently Added is not available for playlists yet. M3U playlists have Live TV only.
- Not verified on a device.

## Pass 53: profile row order
- On the playlist profile page, Recently Watched follows Continue Watching, then Recently Added, then the favourites rows.

## Pass 54: small circle buttons on the playlist stream
- Play/Pause, Full screen, and Favourite are small round icon buttons below the stream, with the emerald focus ring.

## Pass 55: full-screen background
- The window and the full-screen pages use the app's dark background, so no white shows at the edges.
- The Playlist page is edge to edge, with no title above its profile.

## Pass 56: Live TV categories collapse
- Choosing a category collapses the category list into a narrow strip at the left. The channels of that category
  appear as a vertical list beside the strip.
- The button at the top of the strip shows the full category list again.
- Not verified on a device.

## Pass 57: Live TV fills the screen
- Live TV has no page margins and no title above it. The blue content reaches the screen edges.
- The "<" button sits over the top-left corner, on the blue area, and the Live TV panels start just below it.
- Not verified on a device.

## Pass 58: Home card routing
- An M3U playlist card on Home opens Live TV. A Stalker portal card opens the Playlist page.
- Xtream Codes cards still open the Playlist page.
- The Playlist page shows a note for Stalker portals, because their playlist content isn't built yet.
- Not verified on a device.

## Pass 59: profile name on Live TV
- The Live TV page shows the active profile's name beside the "<" at the top left.
- Not verified on a device.

## Pass 60: Stalker Live TV card
- For a Stalker portal, the Live TV card on the playlist profile opens the full Live TV page inside it.
  The "<" and the profile name sit at the top left; "<" or the Back key returns to the three cards.
- Movies and Series cards for Stalker portals are unchanged.
- Not verified on a device.

## Pass 61: Stalker Movie card flow
- Stalker profile > Movie card: a full-screen Movie Categories page (smaller cards, "<" back).
- Choosing a category opens the movie grid: a collapsed category strip on the left (short labels, chosen one
  highlighted, ☰ shows the full list), and six movies per row with thumbnail, name, and year.
- Choosing a movie opens its detail: poster on the left; title, Play, description, and Resume on the right.
- Back steps one page at a time: detail, grid, categories, profile, playlist.
- Movies store their year from the portal's list. Not verified on a device.

## Pass 61: Stalker Movies and Series pages
- Movies and Series cards on a Stalker profile open their own full-screen pages (StalkerVod.kt).
- Categories page: the full list of categories as smaller cards.
- Grid page: a collapsed strip of short category labels (the chosen one highlighted, ☰ shows the full list),
  and the titles six to a row, each with a poster, name, and year.
- Detail page: the poster on the left; the title, Play, Resume, and description on the right.
- Back steps one page at a time: detail, grid, categories, profile.
- Years come from a "(YYYY)" in the title, when present.
- Not done: per-playlist Continue Watching and favourites; the Live TV preview start and full-screen reload.
- Not verified on a device.

## Pass 62: one shared player
- The Live TV preview, the playlist preview, and the full-screen player use one shared player (SharedPlayer.kt).
- Opening full screen for a channel that is already playing keeps the stream going; it is not loaded again.
- Returning from full screen to the preview resumes the same channel without reloading.
- Leaving a preview pauses the stream instead of releasing the player.
- Not verified on a device.

## Pass 63: the stream changes only on click
- Moving the cursor across channels highlights them but keeps the current channel streaming.
- Pressing OK (or clicking) on a channel starts it; the preview and info card then show that channel.
- The first channel of a category starts when the list loads.
- Not verified on a device.

## Pass 64: no automatic start
- Opening a category no longer starts its first channel. A channel starts only when you press OK on it.

## Pass 65: Movies and Series load in pages
- The grid shows the first page of titles as soon as a category opens, and loads the next page as you scroll
  near the bottom. "Loading more..." appears while a page loads.
- Movies and Series both use this grid.
- Not verified on a device.

## Pass 66: back from the player returns to the channel page
- The channel page remembers the channel that was showing; returning from the player lands on that channel.
- The page's Back step is ignored while the player is open, so closing the player does not also step back to the group page.
- Not verified on a device. If the page still jumps to the group list, tell me the exact steps.

## Pass 67: channel memory fix
- The channel page keeps the channel that was showing when the player is closed (the empty list on return no longer clears it).
- Back steps are ignored for about a second after the player closes.
- Not verified on a device.

## Pass 68: Stalker stream headers
- Stalker streams are requested with the set-top box identity (MAG user agent, MAC cookie, referer, token).
- Not verified on a device. If a Stalker channel still stops, the preview message and the MAC value used
  (account username) need checking.

## Pass 69: audio and return to the same screen
- The full-screen player and the playlist preview always play at full volume.
- The preview's audio setting follows the channel after the player closes.
- Live TV keeps its category, collapsed list, playing channel, and audio setting across the player.
- Not verified on a device.

## Pass 70: user volume control
- Volume Up and Down on the remote change the level of the full-screen player and the previews (in steps of 10%),
  and the level shows on screen for a moment.
- The preview's mute still applies: a muted preview stays silent until a channel is clicked.
- The level is kept while the app runs; it resets when the app restarts.
- Not verified on a device.

## Pass 71: Home rows per saved account
- Each saved account has its own watch history, favourites, and resume points (the file is named for the account).
- Continue Watching, Recently Watched, Favourite Channels, and Recently Added show the selected account's content only.
- History recorded before this change stays in the old shared file and does not appear.
- Not verified on a device.

## Pass 72: Home without Explore; Accounts half size
- The "Explore Leonce STB+" row is removed from Home; the content below moves up.
- The Accounts page has no outer margins, and its typed text is white.
- The Accounts content (my portals, the form, and the saved accounts) is shown at half size.
- Not verified on a device.

## Pass 73: VLC as a switchable player
- The player's top-right controls have a VLC button. It sends the current stream to VLC.
- The VLC screen has "Use built-in player" to switch back. The choice is saved and used for the next Play.
- VLC must be installed on the device. Pressing Back in VLC returns to the app.
- Not verified on a device.

## Pass 74: premium player controls
- Controls float over the video on a transparent gradient instead of a solid panel.
- Timeline is blue; the programme end time shows above its right side.
- Round controls: rewind, play/pause, fast-forward, and audio track.
- Not done: the top-bar logo and profile icon, the Fit Screen button, and the down-arrow settings button.
- Not verified on a device.

## Pass 75: playlist at the bottom left
- The Playlist button sits at the far left of the bottom row; Full is at the far right.
- The current item in the opened playlist has an emerald selector.
- Not verified on a device.

## Pass 76: previous and next, icon options
- Previous and Next buttons appear only when there is an earlier or later item.
- The Playlist and Full buttons use icons (☰, ⛶, and ✕ to leave full screen) instead of words.
- Not verified on a device.

## Pass 77: compile fix
- LiveTvScreen: the audio state is saved after it is declared (fixes "Unresolved reference 'previewAudible'").

## Pass 78: compile fix
- LiveTvScreen: the state-saving block is placed after every state it uses (fixes "Unresolved reference 'selectedChannel'").

## Pass 79: compile fix
- PlayerChoice.kt: removed an import that does not exist (spacedBy is used through Arrangement).

## Pass 80: compile fix
- PlayerScreen.kt: imports clip (fixes "Unresolved reference 'clip'").

## Pass 81: compile fix
- SharedPlayer.kt: uses the factory's setDefaultRequestProperties (the field is private).

## Pass 82: Stalker movies and series, player, Accounts fonts
- Player: the top-left "<" is removed (the remote's Back closes the player); closing pauses the stream.
- Movie and series pages: Resume always sits beside Play (series: beside View Seasons).
- Movie and episode playback records progress, so Continue Watching and Recently Watched update.
- Grid: going back from a title returns to the same place in the grid.
- Series: View Seasons opens the seasons; choosing one opens its episodes; choosing an episode plays it.
- Accounts: all font sizes are 2 larger.
- Not verified on a device. Stalker Live TV streaming is not changed here.

## Pass 83: playlist cursor in the player
- Each playlist row shows a round emerald marker. The row under the remote's cursor has a solid emerald border;
  the playing item keeps its emerald highlight.
- Not verified on a device.

## Pass 84: playback diagnostics
- The preview and the full-screen player show the player's error code, the server's HTTP status when it sends one,
  the error reason, and the start of the stream address.
- A failed link request shows its reason instead of "Preview unavailable".

## Pass 85: Stalker live link
- The create_link request also sends forced_storage=0 and disable_ad=0, as the portal's own player does.
- If the returned link has the channel number missing (stream=&), the number from the channel command (/ch/NNNN) is put in.
- Not verified on a device.

## Pass 86: Stalker link retry with the channel ID
- If the portal returns a link with the channel number missing (stream=&), the app asks again using the channel's ID.
  If that also comes back empty, the channel ID is put into the link.
- The channel ID is passed from the Live TV preview, the Live TV full screen, and the Home preview.
- Not verified on a device.

## Pass 87: series seasons
- The seasons reader accepts more of the portal's season shapes (season flag, season_id, a "series" episode list, or "Season" in the name).
- A season is kept even when its episodes are loaded separately; it is no longer dropped when the episode list is empty.
- If the first request returns nothing, the plain series request is tried.
- Not verified on a device.

## Pass 88: local.properties
- Added local.properties with the Android SDK path for the Windows machine.

## Pass 89: live channels keep playing
- When a live channel's timeline reaches the end, the player jumps back to the live edge and keeps the same channel
  (it no longer moves to the next item in the list).
- The Live TV preview does the same.
- Not verified on a device.

## Pass 90: series episodes from the series details
- When the portal's season requests return nothing, the app reads the series' episode list from its details
  (get_info) and shows it as Season 1.
- Not verified on a device.

## Pass 91: Season 1 fallback
- If no seasons are found, the app asks the portal for season 1's episodes directly before using the series details.
- Not verified on a device.

## Pass 92: Live TV sound and cursor
- Moving the cursor across categories and channels no longer mutes the playing preview.
- Coming back to Live TV, the cursor goes to the last selected category (when the list is open) and to the last
  selected channel (when the channel list is open), not the first.
- Not verified on a device.

## Pass 93: compile fix
- LiveTvScreen: the category focus target is declared before it is used.

## Pass 94: stream details in the player
- Left of the progress bar: source or channel name, show title, year, country code, and season/episode on the first line;
  the episode title (e.g. "Episode 1") in large bold text on the second line; and format pills (HD or 4K, H.264,
  frame rate, audio channels) on the third line.
- The end time stays on the right.
- Not verified on a device.

## Pass 95: player top bar; VLC install
- The Track button is removed from the top bar (audio tracks are still on the round ♫ button).
- The CC and VLC buttons are round, translucent controls.
- When VLC isn't installed, the VLC screen shows an Install VLC button that opens VLC in the Play Store.
- Not verified on a device.

## Pass 96: series content type and portal answers on screen
- Season and episode requests for a series use the portal's series content type first, then the vod type.
- When no seasons are found, the Seasons screen shows the portal's raw answers (truncated), so they can be checked.
- Not verified on a device.

## Pass 97: stream unavailable message
- When a Live TV stream can't be played, the preview and the full-screen player show a premium message:
  "This channel can't be streamed right now", with the likely reasons and what to do (try another portal, or try later).
- The technical detail stays in small text at the bottom.
- Not verified on a device.

## Pass 98: unavailable guidance steps
- The stream-unavailable card gives the steps in order: try other channels; if one plays, come back to this channel later;
  if all channels are offline, try another portal.
- Not verified on a device.

## Pass 99: buffer size, hardware decoding, Live TV after fullscreen
- Settings: Buffer size (Low, Medium, High, with a caption of what each does) and Enable hardware decoding
  (with the caption "Try Hardware Decoder or Hardware Acceleration in your IPTV player's settings.").
- Changing either setting restarts the player with the new settings.
- Live TV: a channel changed inside fullscreen keeps playing in the preview after exiting; the emerald cursor stays on the
  channel it was on before fullscreen. Choosing a channel anywhere switches the stream.
- Not verified on a device.

## Pass 100: buffer applies immediately
- Medium is the default buffer size.
- Choosing a buffer level (or changing hardware decoding) rebuilds the player at once, so the new setting is in use for the next stream.
- Not verified on a device.

## Pass 101: episode links
- An episode's stream link is requested with the vod type and the series number, then with the series type.
  The standard extra parameters are sent too.
- If no link is returned, the error lists each attempt's answer, shown on the player's unavailable message.
- Not verified on a device.

## Pass 102: Appearance and premium themes
- Settings > Appearance chooses the theme: Default (navy, sky-blue accents), Black Premium (pure black, gold accents),
  Emerald Premium (deep green-black, emerald accents), and Glass Premium (colourless frosted-glass panels, white focus rings).
- All screens read their background, panel, accent, and focus colours from AppTheme, so a change recolours the app.
- Not verified on a device.

## Pass 103: theme names
- The premium themes are now Obsidian Luxe (near-black with gold accents), Emerald Executive (deep green with emerald accents),
  and Royal Violet (violet-black with lavender accents and violet focus rings).
- A theme saved under an earlier name (Black or Glass) returns to Default.
- Not verified on a device.

## Pass 104: compile fix
- LiveTvScreen.kt: LiveTvCache is public, so MainActivity can read and set the Live TV channel it returns to (fixes "it is private in file").

## Pass 105: unavailable message
- The stream-unavailable card shows only its heading and the steps; the error code, the URL, and the source error are no longer shown.

## Pass 106: exit, settings scroll, episode streams
- Leaving the player stops the stream. The Live TV preview shows nothing until a channel is clicked.
- The Settings page scrolls to its last option.
- Movie and episode streams from Stalker portals send the set-top box identity, as Live TV streams do.
- Not verified on a device.

## Pass 107: keep the channel playing after fullscreen
- Leaving the player keeps the channel that was playing (including one changed to in fullscreen) streaming in the preview,
  while browsing categories and channels, until another channel is clicked. The cursor stays where it was.
- Not verified on a device.

## Pass 108: episode diagnostics in Logcat
- Each episode link request, and each player error, is written to Logcat under the tag LeonceLink.
- Not verified on a device.

## Pass 109: raw error shown in the player (temporary)
- The full-screen player shows the raw error text again, so it can be read. The stream-unavailable card is kept in the code for later.

## Pass 110: episode command
- The episode list keeps each episode's own command, and an episode is streamed with that command (not the series command
  plus an episode number). The earlier link came back with stream=. because the episode was not identified.
- Not verified on a device.

## Pass 111: saved account menu
- Long-press a saved account card on Home to open its menu.
- TV: Selected, Edit, Delete. Phone: Edit, Send to Device, Delete.
- Edit: name, portal URL, MAC or username and password (or playlist link), with Save & Connect. Applies to Stalker, Xtream, and M3U.
- Delete: asks for confirmation first.
- Send to Device: opens the sending screen with the searching indicator. The transfer and the receiving screen are not built yet.
- Not verified on a device.

## Pass 112: live channel keeps playing after fullscreen
- Closing the player no longer pauses a live channel, so the channel changed to in fullscreen keeps streaming in the preview
  until another channel is clicked. Movies and episodes still stop when the player closes.
- Not verified on a device.

## Pass 113: episode list logging
- The series episode list response is written to Logcat under LeonceLink (first 900 characters).

## Pass 114: blank series command
- Logcat showed the episode request was sent with an empty command (cmd=). A series with no command now uses /media/<id>.mpg.
- Not verified on a device.

## Pass 115: stream unavailable card restored on the player
- The full-screen player shows the premium stream-unavailable card again instead of the raw error text.

## Pass 116: full season list in Logcat
- The season list is logged in chunks (not cut at 900 characters), so the episode fields are visible.

## Pass 117: season command for episodes
- Each season's own command (base64 of series id, season number and type) is kept from the season list.
- Episodes are streamed with that season command plus the episode number.
- Not verified on a device.

## Pass 118: stream health
- Stream health score (0 to 100) from buffer (40), smoothness (40: stalls in the last minute and dropped frames) and speed (20: estimated bandwidth).
- Shown as a badge in the full-screen player and beside the Live TV channel info, with the three measurements in small text.
- Saved account cards on Home do not show a score yet.
- Not verified on a device.

## Pass 119: Home account health score
- Each saved account is checked when Home opens, if it has not been checked in the last 30 minutes.
- The check times the portal's (or playlist's) response and download speed, and gives a score out of 100.
- The score shows as "Health N%" on the account's Home card.
- This is an estimate from the account's address, not a test of a specific channel.
- Not verified on a device.

## Pass 120: compile fix
- PortalHealth.kt: imports padding and Modifier.

## Pass 121: Magnet page
- New "Magnet" item in the main menu, after Series. Paste a magnet link (or tap Paste), tap Find files, pick a file.
- The built-in player plays it. A torrent engine (jlibtorrent) downloads the chosen file in order and serves it on
  http://127.0.0.1; the player gets that address as its stream, so seeking, subtitles, audio tracks and the playlist panel work.
- A magnet: link tapped in a browser or message can open the app straight on the Magnet page.
- When the player closes, the stream stops by itself (about 45 seconds after the connection drops) and the downloaded file is deleted.
- New files: MagnetEngine.kt (all torrent code), MagnetScreen.kt (the page).
- Small edits: MainActivity.kt (menu entry, page, start page for a tapped link), AndroidManifest.xml (magnet: link filter),
  app/build.gradle.kts (jlibtorrent), rules.keep.
- Not changed: PlayerScreen, SharedPlayer, Live TV, Movies, Series, portals. Their streaming code is untouched.
- Not compiled or run. Build in Android Studio and report any errors. If the jlibtorrent version or a method name differs, the fix is in MagnetEngine.kt only.

## Pass 122: delete or keep when a magnet video is closed early
- Closing the player before the end of a magnet video asks: "Delete this video now?" with Keep to resume / Delete now.
  Back or tapping outside the box counts as Keep. At the end of the video (last 10 seconds) the download is deleted without asking.
- Keep moves the downloaded part to app storage and remembers the position. The Magnet page then shows a
  "Saved to resume" card with Resume from <time> and Delete saved. Only one video is kept at a time; keeping another replaces it.
- Resume rechecks the saved files, then plays from the saved position in the same built-in player.
- Fixed: a torrent whose start failed (for example, no seeders) was left running in the background.
- Hooks: MainActivity.kt calls magnetPlayerClosed(...) in the two onClose lambdas and shows MagnetClosePrompt().
  PlayerScreen, SharedPlayer and the Live TV, Movies and Series code are still unchanged.
- With VLC as the player the stopping position is not known, so Resume starts from the beginning of the saved part.
- Not compiled or run.


## Pass 123: magnet streaming fix (engine replaced with libtorrent4j)
- The old engine used jlibtorrent 1.2.19.0 from dl.frostwire.com. Those artifacts have a
  broken SwiftSocket dependency, so the torrent session could not open any peer connections:
  metadata and buffering stalled for ever (the endless "Buffering…" the Magnet page showed).
- Replaced with libtorrent4j 2.1.0-39 from Maven Central (org.libtorrent4j), the maintained
  fork of the same engine. No extra repository is needed any more. Same calls, new package
  names (org.libtorrent4j.*), and fetchMagnet now takes a real metadata directory.
- Buffer before the player starts raised from 6 MB to 16 MB, and the buffering wait from
  2 to 3 minutes, so playback no longer runs out of downloaded pieces on high-bitrate files.
- Extra public trackers are added to each torrent, and DHT is confirmed running, so magnets
  that rely only on DHT find peers faster.
- The built-in player now sets a connect and read timeout, so a dead source shows an error
  instead of buffering for ever.
- Files changed: MagnetEngine.kt (imports, engine session, prebuffer, trackers),
  SharedPlayer.kt (HTTP timeouts), app/build.gradle.kts (libraries), settings.gradle.kts
  (removed the FrostWire maven repo), keepRules/rules.keep (kept classes renamed).
- Not compiled here (no Android SDK in this environment). Build in Android Studio and
  report any errors.

## Pass 124: VLC as an alternative player (two ways)
- New choice in Settings > Video player, saved on the device:
  1. Built-in (ExoPlayer) - unchanged default.
  2. VLC (in app) - NEW. VLC's engine (libVLC 3.6.2, official VideoLAN artifact from Maven
     Central) plays inside the app in its own full-screen view. Same PlaybackRequest as the
     built-in player, so Live TV, Movies, Series and magnet streams all reach it unchanged.
     It sends the STB user-agent, uses a 3 s network cache, and follows the hardware decoding
     setting. Engine and player are released when the screen closes.
  3. VLC app - the existing hand-off: opens the stream in the VLC app installed on the device,
     with a store link if VLC is not installed (PlayerChoice / VlcHandoff, unchanged).
- The "VLC" button in the built-in player still switches to the VLC app hand-off.
- Files changed: app/build.gradle.kts (libvlc-all dependency), VlcPlayerScreen.kt (new,
  embedded libVLC screen), PlayerChoice.kt (added the EMBEDDED choice constant),
  MainActivity.kt (routes the embedded VLC screen), SettingsScreen.kt (Video player setting).
- libvlc-all 3.6.2 adds roughly 80 MB to the APK (native libraries for every CPU type).
- Not compiled here (no Android SDK in this environment). Build in Android Studio and report
  any errors; all libVLC calls used (LibVLC, Media, MediaPlayer.attachViews/detachViews/
  setEventListener) match the 3.6.2 API.

## Magnet: files screen
- "Find files" now opens a files screen when the torrent has more than one file (a single file still plays straight away).
- Files screen: thumbnail on the left; title and description at the top right; the file list fills the bottom 65% and scrolls.
- Each file has a "Built-in" button (the row also plays in the built-in player) and a "VLC" button.
- PlaybackRequest has an optional `player` override, so Magnet can pick the player without changing the Settings choice.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: stream unavailable options
- When a live channel fails in the player, the card offers "Switch to next channel" (wraps to the first channel in the group) and "Exit, try again later".
- The Live TV preview shows the same card, with a switch to the next channel in the list and an exit that clears the message.
- Movies and episodes keep the original card without buttons.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: episode order, last played, watched
- Files are sorted by season and episode (S01E02 before S01E10). Other files follow in natural order (Part 2 before Part 10).
- "Last played" is shown on the file that was started last.
- A file is marked "Watched" once playback reaches 90% of its length.
- Progress is stored per magnet link (MagnetProgress.kt).
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: seed and peer check before Find files
- A moment after a magnet link is typed or pasted, the app asks the link's UDP trackers (and the trackers it already uses) for seed and peer counts (UDP scrape).
- The line above the buttons shows the counts in colour: green for a good chance, amber for few seeds or no tracker answer, red when trackers report no seeds or peers.
- The check is advice only. Find files still works, because a torrent can connect through DHT.
- Counts come from trackers only; DHT peers are not counted. HTTP trackers are skipped.
- Not compiled here. Build in Android Studio and report any errors.

## Built-in player: sleep timer
- Subtitles and audio-track selection were already in the built-in player; nothing was changed there.
- New moon button in the player's options row opens a Sleep timer panel: Off, 15, 30 or 60 minutes. Each option shows the time it will pause.
- When the time is up, playback pauses. Closing the player also cancels the timer.
- Not compiled here. Build in Android Studio and report any errors.

## EPG: catch-up / replay
- The EPG page's main display is replaced by a catch-up panel. Its header shows the profile the guide comes from: the playlist chosen in Playlist, otherwise the active Live TV portal.
- Channels that offer replay are listed. For the chosen channel, the last six hours are shown in 30-minute slots, each with a Replay button.
- M3U: reads catchup-source and catchup-days from each channel. Supported placeholders: {utc}, {utcend}, {duration}, ${start}, ${end}.
- Xtream: reads tv_archive and tv_archive_duration and builds /timeshift/ URLs. Replay times use UTC in the form yyyy-MM-dd:HH-mm; check this against your provider.
- Stalker portals: catch-up is not supported yet, and the panel says so.
- The old guide content on the EPG page has been removed.
- Not compiled here. Build in Android Studio and report any errors.

## Home cards: expiry, hold menu
- Account cards grow to fit their content, so the subscription line is no longer cut off.
- The line now reads "Expires: <date>", "Expires: never (unlimited)", or "Expires: not provided by the portal". M3U playlists show "Expires: not set in the playlist", because the playlist format carries no end date.
- Back closes the open dialogue (menu, Edit, Send, or Delete) and returns focus to the card that was held.
- Selected, Edit, and Delete were already wired to actions; the menu now opens with focus on its first button.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker: search in movies and series, focus back to the saved account
- The movies and series panels have a search bar above the titles. It searches the whole portal by name (Stalker get_ordered_list with search), and only names that contain the text are shown. Clear returns to the category.
- Opening a saved account remembers its card. When the user comes back to Home, focus returns to that card.
- The search parameter is part of the standard Stalker API, but some portals may ignore it. The name filter on the phone still keeps only matching titles.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: focus stays in the main display
- When the files screen opens, focus goes to the first file's Built-in button.
- Pressing Left from the leftmost buttons (Resume, Paste, the magnet field, View files, the files screen's Back button, and each file's Built-in button) no longer jumps into the side menu.
- When the files screen closes, focus returns to View files.
- Not compiled here. Build in Android Studio and report any errors.

## Build size: ABI filter
- The app now packages native libraries only for arm64-v8a and armeabi-v7a. libVLC and libtorrent4j no longer add x86 and x86_64 copies, which cuts the APK size.
- To test on an x86 emulator, add "x86_64" to the abiFilters list in app/build.gradle.kts.
- Not built here. Build in Android Studio and compare the APK size with Build > Analyze APK.

## Magnet: compile fix
- The showFiles state is declared before the focus effect that reads it.

## Stalker series: episode cards, Next, playlist
- The whole episode card plays its episode. The separate Play button is removed.
- Series playback builds one playlist of every episode of every season, grouped by season. The player's Next button carries on into the next season, and the playlist panel can jump to any episode.
- Play, Resume, and the season list all use the same playlist.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: Now and Next in the channel info card
- The Now/Next guide no longer sits under the video preview.
- It now appears in the channel info card, under the channel details. The stream percentage badge stays at the top of the card.
- The card scrolls, so the full Now, Next, and Later list can be read. Each guide section can take focus, so the D-pad scrolls the card.
- Not compiled here. Build in Android Studio and report any errors.

## Channel info card: trimmed
- The Category and Portal lines are removed. The card shows the stream percentage, the channel name, and the channel number, then the Now/Next/Later guide.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: focus returns to the last channel
- Coming back from full screen, focus goes to the last selected channel, which is scrolled into view first. Focus is retried until the channel is on screen, instead of one request after a fixed delay.
- Focus no longer falls back to the top-left back button.
- The live stream keeps playing when leaving full screen (existing behaviour, unchanged).
- Not compiled here. Build in Android Studio and report any errors.

## Live TV preview, full screen hand-off, home card focus
- Favourite and Full screen sit in a row directly under the video, inside the preview card. The duplicate Full screen button is removed from the channel info card.
- Pressing Full screen marks the stream as handed over. Leaving the preview then no longer pauses it, so the stream keeps playing. Closing full screen clears the mark.
- Coming back to Home scrolls to the saved account card you came from, then focuses it. The retry window is longer, so focus lands even if the card is drawn late.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker movies and series grid: search bar
- The Stalker movie and series thumbnail grid now has a search bar under its header. It searches the whole portal by name, and Clear returns to the category.
- The same search remains on the separate Movies and Series panel.
- Not compiled here. Build in Android Studio and report any errors.

## Main menu, exit card, Accounts
- Movies and Series are removed from the main menu. Their screens stay in the code.
- The top-left "<" on Live TV and EPG is removed. The remote's Back key still returns to Home.
- Back on the main menu opens a small exit card: Exit closes the app; Cancel, or Back again, stays. Cancel has focus first.
- Accounts: "MY PORTALS" is twice its previous size, and "SAVED ACCOUNTS" is twice its previous size.
- Accounts fills the screen and lifts above the keyboard, so the gap above the keyboard is gone.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: Edit, Use, Delete, and device transfer
- Each saved account on the Accounts page has Edit, Use this portal, and Delete buttons under its card.
- Receive from device (Accounts page): shows a 4-digit code, waits for one playlist, and shows "<name> is added successfully".
- Send to Device: four steps with working buttons: search for devices on the same Wi-Fi, choose the device, enter its code, send. The result shows on both devices.
- The transfer uses local network discovery (NSD) and an HTTP request on the local network. Permissions added: ACCESS_WIFI_STATE and CHANGE_WIFI_MULTICAST_STATE.
- File-based M3U playlists are not transferred; only links and portal details are.
- Not compiled or tested on two devices here. Build in Android Studio and report any errors.

## Stalker series: episode card plays the pressed episode
- The player reloads every new request. Before, a reused player could skip the load for the item already playing.
- The "keep playing" shortcut now applies to live channels only. Episodes and movies always load the episode that was pressed.
- A log line (tag LeonceSeries) records which season and episode was requested and its playlist position.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: restored guide block (compile fix)
- The GuideLineup block and the guide hook for the channel info card had not been saved in an earlier edit. They are restored in ChannelPreview.kt.
- The old Now/Next line-up under the video is removed (it had also not been saved).
- Not compiled here. Build in Android Studio and report any errors.

## Send to Device: no longer closes the app
- The device search is guarded. If the Wi-Fi discovery service is missing or fails to start, the screen shows the reason instead of crashing.
- When several devices are found, the app no longer asks Android to resolve them all at once, which could crash the app.
- The receiving screen shows a message if it cannot start receiving, instead of crashing.
- Not compiled or tested on a phone here. Build in Android Studio and report any errors.

## Series: Resume shows season, episode, and time
- Each episode's watch record stores its season name (for example "Season 2").
- The Resume button is a card: RESUME, then "Season 2 · Episode 3", then "Stopped at 12:40".
- Watch records saved before this change have no season name, so their Resume card shows the episode and time only, until the episode is watched again.
- Not compiled here. Build in Android Studio and report any errors.

## Movies: Resume shows the movie and time
- The Resume button on a movie's page is a card: RESUME, then the movie's name, then "Stopped at 12:40".
- Not compiled here. Build in Android Studio and report any errors.

## Live TV player: info button and NOW/NEXT card
- A circular "i" button sits above the full screen button in the player, for live channels only.
- Pressing "i" shows a transparent card at the bottom right, above the controls, with NOW (title and times) and NEXT (title and start time).
- Back closes the card first; the next Back closes the player.
- Live playlist entries carry a guide loader, so the player loads the same guide as the preview.
- Not compiled here. Build in Android Studio and report any errors.

## Live info card: right end, next programme detail
- The NOW/NEXT card sits at the right edge of the player, vertically centred, clear of the buttons.
- NEXT shows a short description (up to two lines) under the title and start time, when the guide provides one.
- Not compiled here. Build in Android Studio and report any errors.

## Live info card: NOW synopsis and scrolling
- The card shows the NOW programme's synopsis, and the NEXT programme's synopsis in full.
- The card takes focus when it opens. Up and down on the remote scroll it. Back closes it.
- The card is at most 340 dp tall, so long synopses scroll instead of covering the screen.
- Not compiled here. Build in Android Studio and report any errors.

## Live player: progress bar fades while the info card is open
- While the NOW/NEXT card is open, the progress bar and its times fade to 20% opacity. Closing the card restores them.
- Not compiled here. Build in Android Studio and report any errors.

## Live info card: LATER list
- The NOW/NEXT card has a LATER section listing the following programmes, each with its start time and title only.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: missing imports in the live player
- PlayerScreen.kt was missing the scroll, focus, key, coroutine, and text imports used by the info card. They are added.
- Every changed file was scanned for other unimported names; none are missing.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV preview: video is 70% of the card
- The video frame takes 70% of the preview card's height, in both the wide and the narrow layouts.
- The favourite and full screen buttons, and the channel name below the video, use the remaining 30%. If they don't fit, the card scrolls.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV preview: video is 80% of the card
- The video frame takes 80% of the preview card's height (changed from 70%).
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: key event imports in the live player
- PlayerScreen.kt now imports the key event properties (type and key) that the info card's scroll keys use.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: scroll import in the live info card
- PlayerScreen.kt imports animateScrollBy, used to scroll the info card with the remote.
- Not compiled here. Build in Android Studio and report any errors.

## Home: saved account card height
- The saved portal account card on Home now has a minimum height of 120 dp (was 150 dp).
- Not compiled here. Build in Android Studio and report any errors.

## Live TV preview: video 70%, details fit without scrolling
- The video takes 70% of the preview card's height.
- The card no longer scrolls. The Favourite and Full screen buttons, the channel name, and the subtitle share the remaining space; the name is one line, with a slightly smaller font.
- Card padding and spacing are reduced to fit.
- Not compiled here. Build in Android Studio and report any errors.

## Live player: info card colour and button position
- The NOW/NEXT info card has a deep yellow background with dark text.
- The "i" button sits to the left of the full screen button, on the same row, so the controls stay in one line.
- Not compiled here. Build in Android Studio and report any errors.

## Live info card: yellow text, no background
- The NOW/NEXT info card has no background colour. Titles and times are deep yellow, and synopses and labels are a darker yellow. A thin dark-yellow border marks the card's edge.
- Not compiled here. Build in Android Studio and report any errors.

## Live info card: text twice the size
- Every font size in the NOW/NEXT info card is doubled, including the synopsis line height. The card's width is unchanged, so the text wraps more and the card scrolls.
- Not compiled here. Build in Android Studio and report any errors.

## Live info card: white text
- All text in the NOW/NEXT info card is white. The card keeps its dark-yellow border and has no background.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: second click goes fullscreen, card focus moves one card at a time
- A first click on a channel selects it and starts it in the preview. A second click on the channel already playing opens it fullscreen.
- When focus moves onto a channel card, the list scrolls so the neighbouring card is on screen. Left and right then move to the next card in that direction, without skipping one.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker series: each season plays its own episodes
- Each season's stream command is kept with the season. Episodes of season 2 and later are requested with their own season's command, not season 1's.
- Season 1 is unchanged. If a season has no command of its own, the series command is used as before.
- Not compiled here. Build in Android Studio and report any errors.

## Home: thumbnails play; series resume from its own season
- A series thumbnail with no chosen episode (Recently Added) starts at episode 1, the same as the series page's Play. Before, it asked the portal for a series with no episode and failed with "Stream unavailable".
- Each watch record stores its season's stream command, so Continue Watching and Recently Watched resume the right season.
- Not compiled here. Build in Android Studio and report any errors.

## Series: Resume fixed; Home series thumbnails open the series page
- Resume opens the episode and season the user left in. It matches the saved season name first, so Season 2 Episode 1 no longer resumes Season 1 Episode 1.
- Resume opens directly in the built-in player.
- A series thumbnail on Home (Continue watching, Recently watched, Recently added) opens the series synopsis page, with its Play and Resume buttons.
- Not compiled here. Build in Android Studio and report any errors.

## Home: saved portal cards open on one tap
- Holding a saved portal card on Home no longer opens the options. One tap opens the account.
- The Edit, Use, and Delete options remain on the Accounts page.
- Not compiled here. Build in Android Studio and report any errors.

## Search bars: visible on the movie and series pages
- The search field on the Stalker movie and series pages has a dark panel behind it and white text, so it is visible. Before, its text was dark on a dark background.
- Not compiled here. Build in Android Studio and report any errors.

## Resume: saved position is not overwritten
- A resumed item starts at 0 until the saved position is reached. The player no longer saves that starting 0 over the saved position, so Resume keeps the place the user left.
- Not compiled here. Build in Android Studio and report any errors.

## Series page: Resume card on its own
- The Resume card is separate from Play and View Seasons. It shows RESUME, the season, the episode, and "Stopped at" the saved time. Pressing it resumes there.
- Play and View Seasons sit together on the row below.
- Not compiled here. Build in Android Studio and report any errors.

## Series: Resume starts the player, or says why it cannot
- Pressing Resume starts the saved season and episode in the built-in player at the saved time.
- If the portal is still connecting, or the episode list is still loading, the series page shows a message instead of doing nothing.
- Each Resume press is logged under the tag LeonceResume.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker series: season and episode request
- A season with no stream command of its own is requested with a running episode number across the earlier seasons, instead of Season 1's episode number. This is a guess at the portal's numbering; the LeonceLink log shows what is requested.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: Edit and Delete dialogs take focus
- The Edit and Delete dialogs are now dialog windows, so the remote stays inside them and no longer falls back to the Accounts page behind.
- Edit starts with focus on the Name field. Saving returns focus to the account card.
- Delete starts with focus on Cancel; Delete is next to it. Delete removes the account.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: keyboard Next moves between fields
- In the Edit account form, the keyboard's Next key moves to the next field, on every field. Done on the last field closes the keyboard.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker movies and series grids: focus does not skip the search bar
- Down from the search field goes to the first poster. Up from the top row goes back to the search field.
- When focus lands on a poster, the grid scrolls so the row above is on screen, so moving back up never skips the search bar.
- Not compiled here. Build in Android Studio and report any errors.

## Live player: Search subtitles in the CC list
- The CC list has a "Search subtitles" row. It opens a search card with the title, season, and episode of the playing item.
- Pressing a result downloads its .srt file and applies it to the playing video, continuing from the same position.
- Earlier and Later (half a second each) shift the subtitle timing and reapply it.
- Searching needs an OpenSubtitles API key: set API_KEY in SubtitleSearch.kt. Until then, the search says the key is missing.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle search: API key typed in the app
- The OpenSubtitles API key is typed into the search card and saved on the device. No code edit is needed.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle search: contact in the user-agent
- Subtitle requests identify the app as "LeonceSTB/1.0". No email address or password is stored in the app.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle search: Save key button
- The OpenSubtitles API key box has a Save key button. Pressing it saves the key on the device and shows "Key saved on this device. Press Search."
- Not compiled here. Build in Android Studio and report any errors.

## Player: CC list focus is visible
- Each row in the CC list (subtitles, audio, playlist) shows a green outline when the remote is on it.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: saved account text twice as large
- The saved account cards use twice their previous font sizes (name 28 sp, details 22 sp and 20 sp). The Edit, Use this portal, and Delete buttons are unchanged.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: Send to Device on each account
- Each saved account has a Send to Device button to the right of Delete. It opens the four-step send screen with that playlist.
- The send screen opens in a dialog window, and its first step has focus, so the remote works straight away.
- Every step button on that screen acts: search, choose the device, send with the code, and close.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: Receive from device card
- The Receive from device card opens as a dialog window. Back closes it, and the remote stays inside it.
- Its Cancel (or Done, once a playlist arrives) button has focus when the card opens.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: received playlist appears on Home
- A playlist received from another device is saved and immediately appears as a card on Home, to the right of the Add card, and in Saved Accounts.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: received playlist appears on Home
- A playlist received from another device is saved and immediately appears as a card on Home, to the right of the Add card, and in Saved Accounts.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: move a saved playlist on Home
- Each account card on the Accounts page has a Move button. It opens a dialog with Left, Right, and numbered places (1 to N), each moving the card at once.
- Home shows the accounts in the same order as the Accounts list. The Accounts list now runs in Home's left-to-right order.
- Editing an account keeps its place. A new or received account still goes to the far right.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: Edit form keyboard
- The keyboard hides whenever focus leaves a field, so it no longer covers Save & Connect or Cancel.
- Back while typing hides the keyboard and moves to Save & Connect. The Edit dialog stays open; a second Back closes it.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: buttons fit on each card
- The Edit, Use this portal, and Delete buttons are on one row; Send to Device and Move are on a second row, so all five fit the column and none is cut off.
- Not compiled here. Build in Android Studio and report any errors.

## Home: expiry date for playlists that carry a login
- A playlist link with a username and password in its address (common for providers) now reads the real expiry date from the server, as Xtream accounts do. It shows "Expires: <date>".
- A plain playlist link with no login still shows "Expires: not provided by the playlist link", because the playlist file itself has no end date.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: saved account text larger again
- The text in the saved account cards on the Accounts page is doubled again (name 56 sp, details 44 sp and 40 sp, in the page's half-scale units).
- The Home saved account cards keep their text sizes.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle search card: focus stays inside
- The search card opens in its own dialog window over the video, so the remote stays inside it and never reaches the player controls.
- The first control (Close) has focus when the card opens. The card scrolls to the focused item, so every subtitle can be reached by the remote.
- Back closes the card and returns to the video controls.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle download: busy server and stuck focus
- A busy server (503) or rate limit (429) is retried up to twice, a few seconds apart. If it still fails, the message says the subtitle service is busy and to try again.
- When a download or search finishes, focus returns to Close if the focused result had been disabled, so the remote is never left with nothing selected.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle search: no longer stuck while searching
- While a search or download runs, focus moves to Close, so the remote always has something selected. The Search button shows "Searching…" while it runs.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker grid, Loading more, Send to Device fallback
- The search text and results stay when the user opens a title and comes back, so the match list is still there.
- "Loading more..." is 20 sp, bold and white on a dark box.
- The receive screen shows the TV's address (IP:port). The send screen has a "TV address" box: if the TV is not found, type its address and press Use this address.
- Not compiled here. Build in Android Studio and report any errors.

## Send to Device: white code and address text
- The typed code and TV address are white on the dark field, and the 4-digit code on the TV is white.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: saved account text halved
- The text in the saved account cards is halved from the last size (name 28 sp, details 22 sp and 20 sp).
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle results: download button
- Each subtitle result has a download button with a tray-and-arrow icon. Pressing it downloads the .srt file and applies it to the video, the same as pressing the result.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle results: download button
- Each subtitle result has a download button (tray with arrow, as in the reference icon). Pressing it downloads the .srt file and applies it to the playing video.
- A failed download shows the server's reply, so the exact reason is visible.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle results: download button
- Each subtitle result has a download button (tray with arrow, as in the reference icon). Pressing it downloads the .srt file and applies it to the playing video.
- A failed download shows the server's reply, so the exact reason is visible.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker series page: Resume plays the saved season and episode
- Each episode is saved with its own record, including its season name and season command. The last watched episode is found again on the series page.
- The Resume card shows RESUME, the season and episode, and the stop time. Pressing it plays that episode in the built-in player at the saved time.
- A Play button starts the first episode. View Seasons is unchanged.
- Episodes watched before this update have no record of their own, so the card shows once an episode is watched again.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker grid: focus moves to the search bar
- The search field is now the focus target for the grid's Up key. This was missing, which is why focus skipped the search bar.
- Down from the top-left back button goes to the search bar.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: ZIP download, .srt or .ass
- A subtitle download is treated as the ZIP archive it usually is. The app extracts the .srt or .ass file from it, saves it, and applies it to the playing video.
- Plain subtitle files are still accepted as they are.
- Timing shift (Earlier/Later) works on .srt files. .ass files are applied as they are.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: plain files apply directly; ZIP files are listed in the CC list
- A download that is a plain .srt or .ass file is applied straight away to the playing video.
- A ZIP download is extracted. Each .srt or .ass inside is listed in the CC list as "Downloaded: <name>", and pressing one applies it.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: subtitle apply uses the player after it is created
- The subtitle apply functions are declared after the player, so they can use it.
- Not compiled here. Build in Android Studio and report any errors.

## Series page: Resume card shows all its lines
- The Resume card on the series page shows RESUME, the season and episode, and the stop time, each on its own line. Before, only RESUME was visible because the button showed one line.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitle results: names slide to be read
- When the remote is on a subtitle result, its name slides sideways so the whole name can be read. Other results show the start of their name.
- Not compiled here. Build in Android Studio and report any errors.

## Series page: Play starts the first episode
- Play loads the episode list if it has not loaded yet, then starts the first episode in the built-in player.
- If no episodes are found, or the list cannot load, the page shows the reason.
- Not compiled here. Build in Android Studio and report any errors.

## Home: open WatchSoMuch in the browser
- A single button on Home opens https://watchsomuch.to/ in the device's browser. The app does not read, sync, or import anything from the site.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: Browse button opens WatchSoMuch in the browser
- The Home button is removed. The Magnet main display has a Browse button at the top right, beside its description. It opens https://watchsomuch.to/ in the device's browser. The app does not sync with the site.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: play your own video links
- Paste a direct http or https link to a video file you own (for example on your own server or NAS), then press Find files. It plays in the built-in player, without the torrent step.
- Magnet links work as before.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: Browse opens the top movies page
- The Browse button opens https://watchsomuch.to/Movies/Top/ in the device's browser.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: Browse button label
- The button is labelled "Browse Top New Movies".
- Not compiled here. Build in Android Studio and report any errors.

## Live player: quality button
- The live controls have an HD button. It opens a Quality panel listing Auto and each quality the stream offers (for example 1080p, 720p, 480p).
- Auto lets the player adjust quality to the connection. Choosing a quality locks the player to it.
- A single-quality stream shows only Auto. Separate HD and SD channels are not switched by this panel yet.
- Not compiled here. Build in Android Studio and report any errors.

## Edit account: remote returns to the card when the keyboard closes
- When the keyboard closes (for example, the remote's Back key), focus moves to Save & Connect, so the remote can move through the fields and buttons.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: larger form fields
- The text and labels in the account entry fields (Stalker portal, Xtream Codes, M3U playlist) are twice the previous size (28 sp).
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: white button text
- The Paste and Find files button text is white.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: category focus returns to the last chosen category
- Moving Left from the channels goes to the last chosen category, not the top of the list.
- Not compiled here. Build in Android Studio and report any errors.

## Edit account: experimental API marked
- The Edit account form opts in to the keyboard-visibility API, which is experimental. This clears the warning. Behaviour is unchanged.
- Not compiled here. Build in Android Studio and report any errors.

## Channel and category lists survive Clear cache
- Loaded channel and category lists are saved in the app's data folder, not the cache. Clear cache no longer removes them. Clear data or uninstalling the app still does.
- Not compiled here. Build in Android Studio and report any errors.

## Edit account: separate Save and Connect
- Save & Connect is split into two buttons. Save stores the changes. Connect checks the portal, stores the changes, and makes the account active. Cancel and the account Delete button are unchanged.
- Not compiled here. Build in Android Studio and report any errors.

## Continue Watching: series thumbnails open the series page
- A Stalker series thumbnail opens its series page. The series ID is read without the "series:" prefix and the episode part.
- Not compiled here. Build in Android Studio and report any errors.

## Playlist panel: opens on the channel being played
- When the playlist opens, the list scrolls to the channel being played and the emerald ring lands on it, instead of the top of the list.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: blocked downloads and import from a file
- When the subtitle site returns a web page instead of subtitle data, the app says it is blocking downloads from the app and does not retry.
- An Import subtitle file button lets you pick a .srt, .ass or ZIP file you downloaded in a browser. The app applies it the same way as a download.
- Not compiled here. Build in Android Studio and report any errors.

## Accounts: MAC address kept; HD button for every stream
- The Stalker MAC field loads the saved MAC address. Clearing it keeps the previous MAC.
- The HD quality button appears for movies and series as well as live channels. Its panel lists only the qualities the stream offers, with Auto first.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker movies and series: faster search and no reload on return
- A portal session is reused for 10 minutes, so search, opening a title, and playback skip the login steps.
- The grid keeps its categories and loaded titles, so returning from a title shows them immediately.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: subtitle import handler order
- The subtitle import handler is declared after the subtitle state and apply function it uses.
- Not compiled here. Build in Android Studio and report any errors.

## Build: Kotlin compile in-process
- gradle.properties compiles Kotlin inside the Gradle process, so the Kotlin compile daemon is not needed. The Gradle JVM gets 3 GB of memory.
- Not compiled here. Build in Android Studio and report any errors.

## Posters: saved in the app's data folder
- Stalker movie and series posters are saved in the app's data folder when first downloaded. A poster already saved is shown without downloading again, even after leaving a portal or restarting the app.
- Clear data or uninstalling the app removes the saved posters. Clear cache does not.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker portal: Continue Watching and Recently Watched open titles
- A movie or series thumbnail opens its own Stalker page, with its synopsis and Play, Resume, and View Seasons buttons. A live channel still plays straight away.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker portal: live channel thumbnails play
- A live channel thumbnail in Continue Watching and Recently Watched asks the portal for its playable address first, the same way the Live TV list does, so it plays instead of showing "Stream unavailable".
- Not compiled here. Build in Android Studio and report any errors.

## Stalker portal: Recently Added shows the latest titles
- Inside a Stalker portal, Recently Added shows the newest 20 movies and series the portal added, sorted by date added. Movies and series alternate.
- The list is kept while the app runs, so returning to the portal is instant.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker portal: Recently Added shows the latest 20 titles
- Inside a Stalker portal, Recently Added shows the newest 20 movies and series the portal added. Each thumbnail opens its synopsis page.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker movie and series pages: Favourite button
- The movie and series synopsis pages have a Favourite button beside Play and Resume. It saves the title to Favourite Movies or Favourite Series, and it shows as filled when saved.
- The Favourite Movies and Favourite Series rows open the title's own synopsis page.
- Not compiled here. Build in Android Studio and report any errors.

## Home: content rows open the same pages as the active playlist
- On Home, a Stalker movie or series in Continue watching, Recently watched, Favourites, or Recently added opens that title's page in the Playlist screen, the same as the playlist's own rows.
- Live channels and other items play as before.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: Home tap handler order
- The Home tap handler is declared after the play function it calls.
- Not compiled here. Build in Android Studio and report any errors.

## Favourite titles: synopsis, return, and stop on close
- A title page always shows a synopsis section. If the portal gives none, it says so.
- Playing a title opened from the favourite rows returns to those rows when the player closes.
- Movies and episodes stop when the player closes, so no sound carries on.
- Not compiled here. Build in Android Studio and report any errors.

## Favourite button on movie and series pages
- The Favourite button now appears on both movie and series synopsis pages. Before, it was shown on series pages only.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: JSON requests to the API
- The search and download requests to the subtitle API ask for a JSON reply, so the server answers with data instead of a web page.
- Not compiled here. Build in Android Studio and report any errors.

## Player and Live TV: three readings in a row
- The player and Live TV show Network, Server, and Stream in a row, each in the same pill style as the stream badge.
- Network is the Wi-Fi signal strength. Server is how quickly the TV connects to the stream's server. Stream is the playback score.
- Not compiled here. Build in Android Studio and report any errors.

## Player: connection row under the title
- The Network, Server, and Stream pills sit between the bold title and the buffer and stream details.
- Not compiled here. Build in Android Studio and report any errors.

## Player: connection row back at the bottom left
- The Network, Server, and Stream pills are back in the bottom-left stream details, directly above the progress slider, as in the previous version.
- Not compiled here. Build in Android Studio and report any errors.

## Connection pills: Wi-Fi label and compare on click
- The first pill is labelled Wi-Fi.
- Pressing a pill opens a comparison: what each reading measures, the current values, and which one is the weakest link.
- Not compiled here. Build in Android Studio and report any errors.

## Connection comparison: controls fade and Back closes it
- While a connection comparison is open, the player's controls fade to near transparent, so the readings stand out.
- The Back key closes the comparison first and brings the controls back. A second Back leaves the player as before.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: ask before deleting on exit
- Subtitle files downloaded or imported in a session are kept in the app's cache folder.
- When the player is closed (Back), if any were saved, it asks whether to delete them, with Delete and Keep. Without any, the player closes as before.
- Not compiled here. Build in Android Studio and report any errors.

## Tablets and phones: same account menu as Android TV
- The account menu is the same on every device, so tablets and phones get the same options and labels as Android TV. The Android TV layout is unchanged.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker portal expiry: month and year
- The expiry is read from more of the portal's fields and date formats, including timestamps in seconds or milliseconds.
- The Home card shows a Stalker portal's expiry as month and year (for example "Expires: December 2026"). Other accounts keep the full date.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker portal expiry: full date
- The Home card shows a Stalker portal's expiry with the day, month name and year (for example "Expires: 5 December 2026").
- Not compiled here. Build in Android Studio and report any errors.

## Connection comparison: visible text, focus ring, Wi-Fi reading
- The Network, Server, and Stream pills and their comparison stay bright while the play controls fade. The comparison text is white.
- A focused pill has a green ring, so the remote's position is visible.
- Wi-Fi shows the signal strength when Android gives it. Otherwise it shows how quickly the router answers.
- A refused connection to the router or server still counts as reachable and is timed.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: keep the audio track, apply and select the download
- Applying a subtitle keeps the audio track that was chosen, and the playback position.
- A downloaded subtitle is applied at once, listed in the CC list, and marked as selected. Any earlier subtitle choice is replaced.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: overlay on the playing video, no reload
- An applied subtitle (.srt or .ass) is drawn over the video as the line for the current moment. The video is not rebuilt, so playback, the audio track and the position stay as they are.
- The Earlier and Later buttons move the overlay's timing without reloading.
- Choosing Off, or an embedded subtitle, removes the overlay.
- Not compiled here. Build in Android Studio and report any errors.

## Stalker movies and series: first rows appear sooner
- The grid shows as soon as the first page of titles arrives. The following pages load in the background, instead of holding the grid until several pages are in.
- Not compiled here. Build in Android Studio and report any errors.

## Continue watching and recently added titles: synopsis and back
- A title opened from Continue watching, Recently watched, or Recently added shows its synopsis. If the portal's detail call has none, the description comes from the portal's title list.
- Back from such a title returns to the row it was opened from. Titles opened from the category grid still go back to the grid, then the categories.
- Not compiled here. Build in Android Studio and report any errors.

## Player: title removed above the pills; exit stops movies and episodes
- The bold show title above the Wi-Fi, Server and Stream pills is removed. The episode number stays for series.
- Leaving the player stops a movie or episode completely, video and audio, from Back and from the Delete or Keep prompt. Live channels keep their stream.
- Not compiled here. Build in Android Studio and report any errors.

## Player: top title shows what is playing
- A movie shows its title and its playlist. A series shows the show, its episode and its playlist. Live TV shows the channel, its category and its playlist.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: collapsed category labels show four characters
- When the category list is squeezed to the left, each category shows its first four characters, instead of two initials.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: exit functions after the player
- The exit functions use the player, so they are declared after it is created.
- Not compiled here. Build in Android Studio and report any errors.

## Player: connection pills above the buffer details
- The Wi-Fi, Server and Stream pills sit higher, above the buffer details and clear of the progress slider.
- Not compiled here. Build in Android Studio and report any errors.

## Wi-Fi pill: router of the active network
- The Wi-Fi reading measures the router of the active network, so it shows a percentage on Wi-Fi and on Ethernet.
- Not compiled here. Build in Android Studio and report any errors.

## Player: connection pills replace the bold line above the buffer details
- The Wi-Fi, Server and Stream pills sit where the bold line was, between the title and the buffer details. The floating copy over the slider is removed.
- The bold line itself is removed, so the episode label no longer shows separately.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV channel info: pills next to the channel details
- The Wi-Fi, Server and Stream pills sit directly under the channel details, instead of under the card label with a large gap.
- Not compiled here. Build in Android Studio and report any errors.

## Connection pills: smaller
- The Wi-Fi, Server and Stream pills are smaller, with less padding, a smaller dot and smaller text.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: focus moves from channels to the preview and back
- Up from the channel list, or Right from the last channel, moves focus to the preview's Favourite button, not the channel info card.
- Left from Favourite returns to the channel list. Right from Favourite goes to Full screen, and Left from Full screen returns to Favourite.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: focus from the preview buttons to the info card and recently watched
- Right from Full screen moves focus to the channel info card. The card scrolls with Up and Down while there is more to see.
- Left from the info card returns to Favourite. Down at the bottom of the card moves to the first recently watched card.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: key event imports
- The Live TV screen imports the key event properties it reads (type and key).
- Not compiled here. Build in Android Studio and report any errors.

## Live TV channel info: Server pill only, tighter guide
- The channel info card shows only the Server pill. The Wi-Fi and Stream pills stay on the player.
- The divider and the programme details are grouped and sit closer to the pill, without the large gap.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: Key import
- The Live TV screen imports the Key type used by the remote key handling.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: info card scrolling
- The info card scrolls with animateScrollTo, which the scroll state supports.
- Not compiled here. Build in Android Studio and report any errors.

## Movie Resume card shows the stop time; synopsis kept from Continue watching
- The movie Resume card shows RESUME, the title, and the stop time, the same layout as the series card.
- Each saved title keeps its synopsis, so Continue watching, Recently watched and Recently added show it on the title page. Titles saved before this version show the synopsis once they are opened from the category grid again.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles kept until Delete; Live TV list Right goes to Favourite
- Subtitles downloaded for a video stay in the CC list when the player is left and returned to. They are removed only when the user chooses Delete at the exit prompt.
- In the vertical channel list, Right goes to the preview's Favourite button, not the info card.
- Not compiled here. Build in Android Studio and report any errors.

## Player: pills stay bright; series title shows the season
- While a comparison is open, only the top bar and the transport buttons dim. The Wi-Fi, Server and Stream pills and their comparison stay bright and can be selected.
- A series title shows the show, the season, the episode and the playlist name.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: full category names; smaller preview buttons
- The collapsed category list shows the full category name, wrapped over up to four lines, instead of four characters.
- The Favourite and Full screen buttons in the preview are shorter (30 dp high) with smaller text. The video size is unchanged.
- Not compiled here. Build in Android Studio and report any errors.

## Preview buttons: round
- Favourite (a star, filled when saved) and Full screen (a fullscreen symbol) are 36 dp circles. The green ring shows when the remote is on one. Their focus links are unchanged.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: favourite channels row below recently watched
- A row of favourite channels sits under the recently watched row. Down from recently watched moves to it, and Up returns to recently watched.
- Pressing a favourite channel behaves like pressing a recently watched one.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: duplicate subKey
- The per-video subtitle key is named videoKey, so it no longer clashes with the API key named subKey.
- Not compiled here. Build in Android Studio and report any errors.

## Connection comparison stays open until Back
- The Wi-Fi, Server and Stream comparison stays open while the user reads it. The controls do not auto-hide while it is open, and it closes only with Back.
- Not compiled here. Build in Android Studio and report any errors.

## Player: favourite star for live channels
- A star button sits in the top bar, next to CC. For a live channel it adds the channel to the favourite channels, or removes it when it's already there. It shows filled when the channel is a favourite.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: the lower rows scroll to the favourite channels
- The recently watched and favourite channel rows sit in a column that scrolls with the remote, so the favourites row can be reached below the recently watched row.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: channel list as before; recent and favourite rows below it
- The channel list keeps its full height as before. The recently watched and favourite rows sit in a fixed-height area below it that scrolls, so both rows stay focusable with the remote.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: favourite row scrolls into view below recently watched
- The lower area is taller, and each recently watched and favourite row scrolls into view when focus reaches it, so the favourites row can be reached with Down.
- Not compiled here. Build in Android Studio and report any errors.

## Playlist transfer carries its favourites
- Each favourite is tagged with the playlist it was added from. Stalker movie and series favourites and live channel favourites are tagged.
- Sending a playlist sends its favourites with it. The receiving TV adds them to the same playlist, without duplicates.
- Not compiled here. Build in Android Studio and report any errors.

## Player: full screen button returns a live channel to the preview
- For a live channel, the full screen button in the player returns to the Live TV preview, which keeps playing the channel until another channel is chosen.
- Movies and episodes keep the full screen toggle as before.
- Not compiled here. Build in Android Studio and report any errors.

## Subtitles: clear message when the daily download allowance is used
- A 406 reply, or one saying the allowance is used, shows a clear message: the daily subtitle downloads are used up and reset later. Import subtitle file still works.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: download your own direct video links
- A Download button appears when a direct http or https link is pasted. It saves the video into the app's Movies folder on the device and shows where it was saved.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: download removed
- The Download button for direct video links is removed, with its save function and status line.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: a list of added magnets
- Each pasted magnet can be added to a list with Add to list, instead of replacing the previous one. The list stays on the device after the app is closed.
- Each magnet in the list can be found again with Find files, or removed.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet list: file name instead of the link
- Each added magnet shows its file name, read from the link. A link without a name shows a short form of its ID.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet list: TMDB posters
- The Magnet page has a TMDB API key field until a key is saved. The key is kept on the device only, and it is not built into the app.
- Each added magnet with a file name shows a poster from TMDB beside its name, when TMDB finds a match.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet page: no title or welcome line
- The Magnet title and the welcome line are removed. The Magnet page content starts right under the app header.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: aspectRatio import
- The Magnet screen imports the aspectRatio modifier used for the poster.
- Not compiled here. Build in Android Studio and report any errors.

## Main menu collapses when a page is chosen
- Choosing Home, Live TV, Magnet, Playlist, EPG, Accounts or Settings moves focus out of the menu, so the menu collapses and the chosen page is in full view.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet downloads stored in the app's data folder
- Torrent downloads (in progress and kept) are stored in the app's data folder, so Clear cache does not remove them. Clear data removes them, and so does Delete saved.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet downloads stored in the cache folder
- Kept torrent downloads and the download in progress are stored in the app's cache folder. Clear cache removes them, including any saved resume point.
- Not compiled here. Build in Android Studio and report any errors.

## Kept magnet downloads stored in the data folder
- Kept torrent downloads are stored in the app's data folder. Clear cache does not remove them; Clear data and Delete saved do.
- The download in progress stays in the cache folder.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet downloads back in the data folder (as v191)
- The download in progress and the kept downloads are both stored in the app's data folder. Clear cache does not remove them; Clear data and Delete saved do.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet: kept downloads card with delete
- The Magnet page shows a Kept downloads card with the size of everything kept on the device, and a Delete all kept button that removes the kept downloads and any left behind.
- Not compiled here. Build in Android Studio and report any errors.

## Settings: Storage card
- A Storage card on the Settings page opens a window that searches the app's cache and data files, showing each item's size.
- Select the items to delete, then press Delete selected. Clear app data is a separate step below, with a confirmation, and it removes all app data and closes the app.
- Not compiled here. Build in Android Studio and report any errors.

## Storage window: playlists excluded; confirmations; clear cache
- The storage list leaves out playlist files, which are removed only from the Accounts page.
- Deleting saved progress (kept downloads and an unfinished download) asks for a final confirmation that lists what will be deleted.
- Clear app cache is a new button with a confirmation. It removes only the cache.
- Clear app data lists what will be removed, then asks to confirm.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV (Stalker): channel search across all categories
- A small search bar sits to the right of the playlist name at the top of the Live TV page. Search lists the matching channels from every category of the playlist.
- Picking a result opens the Live TV page on that channel's category with the channel selected. The category and channel lists keep their full height.
- Not compiled here. Build in Android Studio and report any errors.

## Stream unavailable: focus returns to the nearest control
- Up or Down from the Stream unavailable card moves focus to the preview's Favourite button, instead of the top-left of the screen.
- Not compiled here. Build in Android Studio and report any errors.

## Stream unavailable: focus ring clear of the text
- The buttons on the Stream unavailable card have more space above them and padding around them, so the focus ring stays inside the card and does not cross the STREAM UNAVAILABLE text.
- Not compiled here. Build in Android Studio and report any errors.

## Playlist Live tab: channel search in the top row
- A Search channels field sits in the top row, to the right of the playlist name.
- For M3U playlists, typing searches every channel in the playlist, across all categories. Stalker and Xtream playlists search the channels already loaded for the open category.
- Choosing a result plays it in the preview; the lists keep their size.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: preview buttons link down to the favourite channels
- Down from the preview's Favourite and Full screen buttons moves focus to the first favourite channel, even while the preview is playing.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: favourite channels row shows all favourites
- The favourite channels row is no longer limited to 12 channels; it lists every favourite and scrolls sideways.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: most selected categories row
- Each category opened is counted for its playlist, and the counts are kept on the device.
- A row of the 8 most selected categories sits below the favourite channels. Pressing one opens it.
- Down from the favourites row goes to this row, and Up from this row goes back to the favourites. Left and Right move along the row.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: scroll bar for the lower rows
- Recently watched, favourite channels and most selected categories have a slim scroll bar on their right: a track with a blue thumb showing the position in the list.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: scroll bars on the channel list and channel info card
- The channel list and the channel info card have the same slim scroll bar as the lower rows.
- The channel strip (the horizontal channel row) has no bar, because it scrolls sideways.
- Not compiled here. Build in Android Studio and report any errors.

## Compile fix: Text import in the storage window
- The storage window imports the Text composable it uses.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet page: scrollable with a slim scroll bar
- The Magnet page scrolls with a slim scroll bar on its right, so everything below the kept downloads can be reached.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV scroll bars: blue thumb only
- The track of each Live TV scroll bar is almost invisible, and only the blue thumb shows the current position. The thumb can be shorter, so the blue no longer looks like the whole bar.
- Not compiled here. Build in Android Studio and report any errors.

## Stream unavailable card: solid thin blue border
- The Stream unavailable card has a solid thin blue border around its text.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: scroll bars sit in their own gutter
- The channel list and the lower rows keep their scroll bar in a gutter on the right, so the rows and their focus rings no longer run into the bar.
- Not compiled here. Build in Android Studio and report any errors.

## Channel info card: scroll bar in its own gutter
- The channel info card's text and progress bar stop before the scroll bar, so the bar no longer overlaps them.
- Not compiled here. Build in Android Studio and report any errors.

## Most selected categories: emerald borders and access from the sides
- Each most selected category has an emerald green border, like the most watched cards.
- Left from the first category goes to the channel list. Up goes to the favourite channels, and Left and Right move along the row. Each category is pressable.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: getting back to the lower rows
- Recently watched: Up goes to the preview's Favourite button.
- Channel list: Down from the last channel goes to the recently watched row.
- Together with the existing links, every card now leads back to the lower rows.
- Not compiled here. Build in Android Studio and report any errors.

## Magnet page: the typed link stays visible above the keyboard
- The Magnet page shrinks above the on-screen keyboard, so the link box you are typing in stays in view.
- Not compiled here. Build in Android Studio and report any errors.

## Most selected categories: purple cursor, white names
- The emerald border is removed from the most selected category buttons, so the purple focus ring is the only cursor.
- The category names are white and bold, like the channel names.
- Not compiled here. Build in Android Studio and report any errors.

## Settings and storage window: white button text
- The button labels on the Settings page and in the storage window are white, including Select, Clear app cache, Close and Clear app data.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV: Down and Up between the lower rows
- Down and Up between recently watched, favourite channels and most selected categories retry until the next row is ready, so the cursor moves down to the next row instead of staying in the row above.
- Not compiled here. Build in Android Studio and report any errors.

## Player: aspect ratio button
- An AR button sits left of HD. It opens Default, Fill and Zoom, which change how the picture fills the screen. It works for movies, episodes and live channels.
- Not compiled here. Build in Android Studio and report any errors.

## Player: aspect ratio options
- The AR list is Auto, 16:9, 4:3, Fill Screen, Fit Screen, Zoom, 21:9 and Original.
- 16:9, 4:3 and 21:9 set a fixed ratio on the picture frame. Auto, Fit Screen and Original keep the video's own ratio.
- Not compiled here. Build in Android Studio and report any errors.

## Player: aspect ratio button labelled 16:9
- The aspect ratio button beside HD is labelled 16:9.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV page: channel search in the top row
- A Search channels field sits in the top row of the Live TV page, to the right of the profile name.
- Typing searches every channel of the playlist, across all categories, and the channel list shows the matches.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV page: search moved to the top-right corner
- The Search channels field sits in the empty top-right corner, above the channel info card, so it does not overlap the category list, the channel list, or the preview.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV search: compact, visible, above the info card
- The search box is shorter (32 dp), sits in the top-right corner, and shows a bright Search channels label while empty.
- Not compiled here. Build in Android Studio and report any errors.

## Live TV search: rounded edges
- The search field has fully rounded edges instead of square corners.
- Not compiled here. Build in Android Studio and report any errors.

## Pass 12: EPG layout
- EPG page: a hero banner sits above the catch-up area. It shows the featured item (live channel or movie),
  a Live or Movie tag, Watch Now (amber), a "+" watchlist button, and arrows to step through up to eight items.
- Recently Added row under the hero: newest items of the selected playlist. Xtream sorts movies by the
  portal's "added" time. M3U has no date, so the last entries in the file are used.
- Catch-up channels and replay slots are unchanged, and now sit below the hero and row.
- EPG colours are local to the EPG (EpgShowcase.kt), so other screens keep their theme.
- Stalker portals also get the hero and Recently Added row, from the portal's recently-added list.
  Play and the + button use the portal's own playback path. Catch-up is still playlist-only.
- Not compiled or verified on a device. Xtream "Recently Added" downloads the full movie list, which can be slow on large libraries.
- EPG page: removed the "CATCH-UP" header, its description line, and the "Choose a playlist" prompt.
- EPG page scrolls as one page. The catch-up area has a fixed height (420 dp) and the hero and row sit above it.
- Main menu shows the EPG item as "Catch-Up". The page id is still "EPG" internally.
- EPG visuals follow the preview: charcoal page, rounded tiles with the remote focus ring, colour letter blocks when a title has no artwork, and no page title or welcome line.
- Catch-up page restyled to the Tvmov reference: icon rail on the left, top bar with Movies / Tv shows / Series / Animations tabs,
  full-width hero with the artwork fading into the dark page, round arrows, tall poster cards in Recently Added
  (amber ring when focused). The tabs filter by the playlist's category; if nothing is tagged, the row shows everything.
  The rail icons and search/bell/avatar are display only. Catch-up channels and replay slots sit below.
- Catch-up hero moves to the next item every 4 seconds, with a 0.7 s fade. Arrow presses restart the countdown.
- Catch-up hero shows the newest 5 items of the selected playlist (the newest first). Tabs filter only the Recently Added row.
- Catch-up hero shows the newest 5 titles across all Stalker portals, sorted by each portal's added time.
  Each title keeps its own portal, so Watch Now and + use the right account. Portals that fail are skipped.
  VodItem keeps the portal's added field for this.
- Catch-up hero shows only titles containing "MULTI|" (spaces around the bar allowed, case ignored), newest first, 5 at most.
  The filter runs before the top 5 are chosen. Stalker's recently-added list is one page per portal, so only those titles are checked.
- Catch-up hero follows the tab. Movies shows the newest 5 titles containing "MULTI |" (spaces around the bar allowed)
  across all Stalker portals, read over 5 pages per portal. Other tabs show the newest 5 of all.
  PortalContentRepository.recentlyAddedPages reads several pages of recent titles.
- Catch-up tabs are now Movies and Series only (Tv shows and Animations removed).
  Movies and Series show the newest "MULTI |" titles across all Stalker portals: the hero shows the first 5 and the
  Recently Added row shows up to 20. Series tiles play from episode 1. The row no longer uses the selected playlist.
- MULTI filter removed. Movies and Series are separate lists of the newest titles across all Stalker portals (20 each).
  The hero shows the first 5 of the chosen tab.
- Movies and Series load in pages. The first 10 appear when the tab opens. As the Recently Added row nears its end,
  the next 10 appear, and another page is fetched from each Stalker portal only when the stored titles run out.
  The hero takes the first 5 of the shown titles.
- New page "Cinematic" (sidebar star icon). New file CinematicHome.kt: full-screen hero with cover artwork and overlays,
  top-left Home control, title, metadata, synopsis (from the portal), Resume / watchlist / info / next, hero dots,
  and a Continue Watching row with progress bars. Built from WatchStore history; plays through the active portal.
  Existing screens are unchanged.
- Catch-Up page replaced by the NOCTURNE layout (CinematicHome.kt). The side menu stays visible; the separate Cinematic menu item is removed.
  Tabs Movies / Series switch the featured title. Two rows from the selected playlist: Recently Added movies, then Recently Added series.
  Each row shows 5 and grows by 5 as the viewer scrolls, up to 20. Stalker portals page by their own pages; other playlists load once.
  The old channel replay list is not on this page.
- Catch-Up hero rotates every 4 seconds, with a 0.7 s fade on the artwork and the title block. Arrow and dot presses
  restart the countdown. After the last title it returns to the first. A single title does not rotate.
- Catch-Up is a full-screen page again, with no side menu or app header. The Back action on the remote returns to Home.
  The NOCTURNE layout fits one screen: top bar (Home control, Movies / Series tabs), the featured title and buttons,
  then Recently Added movies and series rows at the bottom. The Home control goes to Home. No page scrolling.
- Playlist profile page: a fourth card, Catch up (Guide and replay), opens the Catch-Up page for that playlist.
  Live TV, Movies, Series and Catch up share one row, each the same width (weight) and height (120 dp), with the same style.
- Catch-Up: the title is half size (18 sp) and shows in full, wrapping onto up to 3 lines. The Movies tab shows only
  Recently Added movies; the Series tab shows only Recently Added series. The carousel dots are focusable buttons.
- Catch-Up: when focus lands on a thumbnail in a row, the background switches to that thumbnail's picture. Changing tabs returns the background to the featured title.
- Catch-Up background follows the focused thumbnail in either row (Movies or Series): the background shows that card's picture.
  When focus leaves the rows, the background returns to the featured title. A tab switch clears it.
- Catch-Up Recently Added movies and series: only titles added to the portal in 2026 (by the portal's added date).
  Stalker portals are read page by page until 2026 titles are found. Other playlists have no added dates, so they are not filtered.
- Catch-Up movies: only titles released in 2026 (the portal's year field). Series: no year filter, newest updated first.
  Stalker pages with no kept titles are skipped (up to 6 pages). Non-Stalker movies are not year-filtered (no year in the playlist).
- Catch-Up cards copy the Stalker grid tile: 2:3 poster, title (11 sp, 2 lines), year (9 sp) underneath, same colours and focus ring.
- Continue Watching row above Recently Added: Movies tab shows movies in progress; Series tab shows series in progress.
  Resume plays from the saved position. Only titles from the current portal appear.
- Catch-Up remote navigation: every control has explicit links. Home and the tabs go down to the hero's Play;
  Play, +, i, › go up to the selected tab and down to the dots (or the first row); the dots go up to Play and down to the first row;
  Continue Watching goes up to the dots and down to Recently Added; Recently Added goes up to Continue Watching.
  Controls scroll into view when focused. Focus no longer jumps to Play each time the hero rotates; it is set once when the page opens.
- Catch-Up background: the focused poster is enlarged, blurred (55 dp) and darkened with a 55% black layer, with the
  dark gradient at the bottom. It crossfades over 650 ms. Only the background is blurred; thumbnails and text stay sharp.
  The blur needs Android 12 or newer; older TVs show the enlarged poster without the blur.
- Catch-Up background blur works on Android 11 and older: the poster is shrunk and stretched back up (softBlur).
  Android 12 and newer keep the on-screen blur.
- Catch-Up movies (Stalker): English titles only, recognised by the portal's language prefix (EN -, ENG |, English:).
  Titles without a prefix are left out. Checks up to 12 portal pages before giving up. Series are not language-filtered.
- Catch-Up English filter for movies and series: a title shows when its prefix says English (EN -, ENG |, English:),
  or when its stream has an English audio track (AudioCheck.kt, EnglishAudio). Unlabelled titles stay hidden until checked.
  A background check reads the newest 10 unlabelled titles of the open tab, one at a time, with a 1.5 s pause.
  Each stream's header is read once (8 s limit); unreadable titles stay hidden. Stalker titles resolve their stream through the portal.
  Series are now English-only too. Continue Watching is not filtered.
- Catch-Up movies and series use one rule: keep a title if it starts with a language prefix (EN-, ENG|, English:, NL|, GR|, FR|, MULTI|),
  or if it has the current year (2026). The background audio check is no longer used (AudioCheck.kt is kept, not run).
  Titles without a year from the portal (and without a prefix) are hidden.
- Catch-Up series: a series without a language prefix is kept when its portal "added" date is within the last 30 days
  (SERIES_RECENT_DAYS), whatever its year. A new episode of an old series appears here if the portal updates that date.
- Catch-Up Movies and Series tabs use the Home button's pill style (34 dp, same background, border and text).
  The chosen tab has a brighter border instead of the underline.
- Catch-Up i button expands and collapses the full synopsis (two lines when collapsed). The playlist line is removed.
- Catch-Up dots jump to that featured title and clear any card preview, so the background matches it.
- Catch-Up: after a title has been played and has saved progress, a Resume button appears next to Play.
  Movies show the saved time (Resume 42:10); series show the episode code (Resume S01E02). Resume starts at the saved position.
- Build fix: ThumbCache is internal (was private), so the Catch-Up blur fallback can load posters.
- Catch-Up: Home, Movies and Series are pinned at the top left; the content scrolls beneath them.
  The gap under the featured buttons is removed, so Continue Watching sits right under the dots.
- Catch-Up Recently Added movies: only titles from 2026 (the portal year), even when the language prefix passes.
  Series keep the prefix / 2026 / recently-added rule.
- Title screen (movies and series): the button row (Favourite, Play, View Seasons, Resume) scrolls sideways, so
  buttons off the right edge can be reached. Each button and the Resume card scrolls itself into view when focused.
- Sports: a new main menu item (full screen, no side menu). SportsCentre.kt: sports icon row, today's date,
  sports channels from every enabled profile (Stalker and playlists), Watch plays through the existing player.
  Live scores and fixtures show a notice: no sports data source is connected, so none are invented.
- Sports: channel cards always open in the built-in player (PlayerChoice.BUILT_IN), for Stalker and playlist channels.
- Sports: the sport icons and channel cards scroll into view when the remote reaches them. Each channel opens the built-in player.\n- Sports: today's matches from football-data.org (FootballData.kt). One request per refresh (cached 5 min, 60 s while live).\n  The key is read from local.properties as FOOTBALL_DATA_KEY (build.gradle.kts). Match cards show teams, scores and status.\n  No match minute (the free plan has no minute timeline). Channels are not linked to matches yet: that needs a guide (EPG) source.\n
- Sports: a Fixtures round button after All sports. Its panel takes the football-data.org key (typed on screen, saved on the device)
  and shows Fixtures (next 7 days), Results (last 3 days) and Live. One request covers the last 3 days and the next 7.
- Catch-Up Recently Added (movies and series): only titles with an approved prefix (EN-, ENG|, English:, NL|, GR|, FR|, MULTI|).
  Titles outside these prefixes are left out. The year and recently-added rules no longer apply to these rows.
- Catch-Up Recently Added: a title must start with an approved prefix AND meet its row rule:
  movies must have the 2026 year; series must have a portal added date within 30 days (SERIES_RECENT_DAYS).
- Build fix: build.gradle.kts imports java.util.Properties (Gradle's 'java' name clashed with the package path).
- Title screen (movies and series): the Play button takes focus when the screen opens, so the remote can move from it to the other buttons
  and the emerald focus ring shows. Both Play buttons are linked to this focus.
- Title screen: the first focus request (Play) waits 250 ms for the layout, so the remote gets a focus ring on open.
- Sports: channels are filtered as they load (only sport-looking channels, at most 400) and the profile list is read safely,
  so a large channel list no longer fills memory and closes the app. The profile count is read once.
- Sports Centre: every control is linked. Round buttons go down to the channel cards (or the key box on Fixtures);
  channel cards and match cards go up to the round buttons; the key box, Apply and the Fixtures / Results / Live pills
  link to each other and to the match list. Match cards can take focus. The whole page scrolls.
- Catch-Up keeps its loaded movie and series rows in memory (CatchUpMemory). Reopening Catch-Up shows them without reloading.
- Catch-Up Recently Added: a prefix title (EN-, ENG|, English:, NL|, GR|, FR|, MULTI|) under its row rule, or any title with VO|STFR that includes 2026.
- Catch-Up rows show 6 thumbnails first, then 6 more each time the row reaches its end (up to 20).
  A Loading more card shows at the end of the row while the next titles are loaded. The hero still uses the first 5.
- Catch-Up rows now stop at 50 titles (was 20), still in steps of 6.
- Catch-Up Movies: New Release row (between Continue Watching and Recently Added): titles containing MULTI| and the current year, newest first.
- Catch-Up Movies: You Might Have Missed row (below Recently Added): titles containing MULTI|, any year.
- Catch-Up Series rows, in order: Continue Watching, New Release (approved prefix + 2026), Netflix, Amazon Prime, Disney+,
  Apple TV+, Paramount, HBO Max, Hulu, Peacock, MGM+, Showtime, CANAL+|STARZ (both words in the category name),
  You Might Have Missed (MULTI|, any year), Recently Added. Service rows read the portal's series categories and
  leave out titles with Kids in the name and titles starting DE|.
- Catch-Up series rows load from the newest added titles: each category page is requested sorted by added date.
  When the Series tab opens and the rows were loaded more than 5 minutes ago, they are cleared and reloaded.
- Sports: only the General words and the Football words are used to find sports channels (18 words, down from 46).
  The round buttons are All sports, Fixtures and Football. The channel cap stays at 400.
- Build fix: CatalogEntry is internal, matching RowFeed (which is internal and holds CatalogEntry lists).
- Catch-Up rows link to each other: each row's cards go up to the nearest row above with titles, and down to the nearest row below.
  Movies and Series have separate chains, so the remote stays on the current tab's rows.
- Continue Watching: each card has a Remove button that takes the title out of Continue Watching.
- Stable layout: every row has a fixed height, and titles, captions and the hero text have fixed heights, so a change
  of title length no longer moves the rows below.
- Rows load one at a time (a shared lock), so a slow row does not run alongside another.
- Catch-Up rows load when they come near the screen, not when the tab opens. Each streaming service reads at most 3 portal
  categories (MAX_SERVICE_CATEGORIES). Loaded rows are saved on the device (SharedPreferences 'catchup_rows') and shown
  straight away when the app reopens; a saved row is refreshed in the background, keeping the titles on screen.
- Catch-Up: closing the player returns to the same step: the same tab, the title screen (and its seasons screen) that was open, and the scroll position. Only the step is restored; the episode list inside a series is reopened from its title screen.
- Catch-Up title screen: Play, View Seasons and Resume use the portal's own title data (episode list included), so a series
  finds its episodes as in the portal's search. The title data is saved with each Catch-Up row.
- Title screen back button: Up from Play goes to '<', and Down from '<' returns to Play.
- Catch-Up rows leave out titles that carry both a DE tag (DE|, DE -) and a language tag (EN-, ENG|, English:, NL|, GR|, FR|, MULTI|).
- Catch-Up Series: removed the rows Netflix, Amazon Prime, Disney+, Apple TV+, Paramount, HBO Max, Hulu, Peacock, MGM+ and Showtime. CANAL+|STARZ remains.
- Episode sync (EpisodeSync.kt): every 6 hours per Stalker profile, the newest 30 series with an approved prefix (anywhere in the title,
  DE-tagged titles excluded) have their season and episode counts saved. A higher count is flagged as a new episode or season and
  moves that series to the front of Catch-Up Series > New Release, newest change first. Flags last 30 days. The first sync only sets the baseline.
- Episode sync: after the first sync, a series the app has not recorded before is flagged if the portal's added date is newer than the previous sync.
  The first sync only records the starting list. Series with no added date are not flagged.
- Catch-Up Series: restored the rows Netflix, Amazon Prime, Disney+, Apple TV+, Paramount and HBO Max. Hulu, Peacock, MGM+ and Showtime remain removed.
- Catch-Up Series service rows reduced to: Netflix, Amazon Prime, Apple TV+, Paramount, HBO Max. Disney+ and CANAL+|STARZ removed.
- Build fix: the episode sync's effect is declared after the tab state it reads.
- Sports Centre loads only the selected profile (the one chosen on the Playlist screen, otherwise the active profile).
  All of its sports channels are kept in memory, so reopening Sports shows them at once. The 400-channel cap is removed.
- Catch-Up Series: removed the rows Netflix, Amazon Prime, Apple TV+, Paramount and HBO Max. No streaming-service rows remain.
- Catch-Up filtered rows (New Release, You Might Have Missed) search at most 4 portal pages, and stop at the first page with a match.
- Episode sync starts 4 seconds after the Series tab opens, and waits for any loading row before each series.
- Catch-Up filtered rows (New Release, You Might Have Missed) search at most 4 portal pages, and stop at the first page with a match.
- Episode sync starts 4 seconds after the Series tab opens, and waits for any loading row before each series.
- Build fix: ServiceRows is typed explicitly, since the list is empty now.
- Catch-Up New Release (movies and series): only the current year (2026) is required. The language-prefix condition is removed.
- You Might Have Missed rows (movies and series) removed. New Release still grows up to 50 titles.
- Catch-Up New Release (movies): only titles that contain MULTI| (spaces around the bar allowed) and the current year (2026).
  Series New Release still uses the current year only.
- Sports Centre: the link back up from the channel cards, Today's matches, the key box and Apply goes to the selected round button
  (All sports, Fixtures or Football), not always All sports.
- Sports Centre: Down from the round buttons goes to Today's matches when the selected sport has no channels.
- Sports Centre: playing a channel passes every channel of the chosen sport to the player, starting at that channel.
  When the player closes, Sports reopens on the same round button and scrolls the channel row back to the channel that was playing.
- Sports Centre: sports channels appear in groups of 20 as they are ready, instead of all at once after the profile loads.
  The Stalker portal sends a profile's channel list in one response, so the first group waits for that response.
  The player list is the channels loaded so far for the chosen sport.
- Sports Centre: the channel row shows 20 channels at first and adds 20 more as the viewer nears the end. The player list is the full sport list.
- Catch-Up Movies: the New Release row has a See all button. It finds the portal's NEW RELEASES movie category (MULTI | preferred) and opens
  the portal's own grid. Posters open the same title screen. Back returns to the Catch-Up page. The grid loads only when See all is pressed.
- Catch-Up Series New Release: See all opens the portal's NEW RELEASES series grid. If the portal has no NEW RELEASES category,
  it opens the All category, newest first. The portal grid takes an optional sort; the Movies menu keeps its default order.
- Build fix: Sports Centre declares the shown list before the watch handler that uses it.
- Catch-Up rows: Up and Down on poster cards and Remove buttons move focus to the linked row directly, so the remote reaches the row above and below.
- Catch-Up: Remove buttons and the Continue Watching cards link down to See all, and See all links down to the New Release posters, so See all is not skipped.
  See all links up to the row above. Recently Added · Series is removed from the Series tab.
- Catch-Up New Release rows (movies and series) add 10 posters each time the viewer reaches the end (NEW_RELEASE_STEP). Other rows add 6.
- Catch-Up New Release rows add 6 posters each time the viewer reaches the end (NEW_RELEASE_STEP is 6). This is the same step as the other rows.
- Title screen: Favourite, both Resume cards and the second Play button link up to the '<' back button, so Up from any of them reaches it.
- Title screen: every control links to its neighbours. Back goes down to Play and right to Favourite; Favourite, Play, View Seasons and Resume
  link left and right to each other and up to Back. Each control has a focus ring, and Back's ring shows when it has focus.
- Catch-Up: a Continue Watching title opens with the portal's own title data, taken from the Catch-Up rows already loaded.
  This gives View Seasons the same episode list as the portal's search. Titles not loaded in any row fall back to the saved record.
- Title screen: Resume and Play for movies go to the built-in player. A Continue Watching title takes its id from its saved record, so Resume finds the saved episode and plays it in the built-in player.
- Catch-Up New Release rows (movies and series): a thumbnail opens the title screen like Continue Watching (Favourite, Play, View Seasons, Resume).
- Sports Centre: a Favourite channels row sits between the All sports row and Today's matches. Each channel card has a star button
  to add or remove it from favourites. Favourite cards link up to the channel row and down to Today's matches.
- Sports Centre: a League round button (trophy). It shows league tables from football-data.org for Premier League, Champions League,
  Bundesliga, La Liga, Serie A, Europa League and FA Cup. Knockout competitions (FA Cup) show a notice, as they have no table.
- Sports Centre: League round button (cup icon) after Fixtures. It shows a switcher for Premier League, Champions League, Bundesliga,
  La Liga, Serie A, Europa League and FA Cup. Tables come from football-data.org standings, cached for an hour.
  The FA Cup is a knockout competition, so it shows a note instead of a table.
- Build configuration v2.27: minSdk 24 (Android 7 and up, for older TCL boxes), targetSdk 30 (Android 11 behaviour), compileSdk 37.
  ARM only: arm64-v8a and armeabi-v7a. Hardware features stay optional (leanback and touchscreen are not required).
  Release signing reads keystore.properties (see keystore.properties.example). Without it, release uses the debug key.
  Output: app/build/outputs/apk/release/app-release.apk.
  Switching from a debug-signed install to a release-signed one needs an uninstall first; Android refuses an update signed with a different key.
- Home (phone): saved-account cards are smaller on screens narrower than 600dp (178dp wide, smaller padding and text). TVs and tablets keep the full size.
- Home (phone): the left rail is 48dp on screens narrower than 600dp (was 64dp). It still opens with the menu button, and it collapses after a page is picked.
- Build fix: the Continue Watching down links are declared after the row link helper they use.
- Live TV (Xtream and M3U): a search box in the top-right corner of the group list. It searches every channel of the playlist and plays a result in the built-in player.
- Sports Centre: Down from the round buttons uses the system's focus search, so it still reaches the channel cards after the row has scrolled.
- Magnet: the files screen covers the whole display. The side menu and page margins are hidden while it is open, and closing it returns the side menu.
- Build fix: removed the duplicate League code (a second standings function, table data class and panel). The original League section and standings function are kept.
- Live TV (main menu): a Search channels box in the top-right corner, searching every channel of the active playlist, like the Stalker search.
  Xtream and M3U playlists now load through the playlist source (only Stalker uses the portal login).
- Build fix: the Live TV search box is placed inside the Live TV screen (it was misplaced in an unrelated function in v233).
- Stalker series episodes (Catch-Up and portal): pressing an episode plays it in the built-in player, full screen, not the player chosen in Settings.
- Build fix: the Live TV search box imports its text field, text style and cursor colour.
- Version 2.37 (versionCode 237): shown in the app details, so the installed build can be checked against the zip.
- Live TV search box: top-right of the main Live TV page. If it is missing, the installed build is older than this zip.
- Live TV search: typing stays in the box. The list filters when Search is pressed on the keyboard, or when the box is cleared.
- Version 2.38 (versionCode 238).
- Search boxes (Stalker Live TV, M3U and Xtream groups, main Live TV): the search runs on Search or Enter, not on every letter.
  The cursor stays in the box while typing. Version 2.38 (versionCode 238).
- Search boxes (Stalker Live TV, M3U and Xtream groups, main Live TV): the search runs on Search or Enter, not on every letter.
  The cursor stays in the box while typing. Version 2.38 (versionCode 238).
- Catch-Up: Back never leaves the main Catch-Up page by itself. It asks "Leave Catch-Up?" with Stay and Exit.
  Back closes an open grid or prompt first. Exit returns to the page Catch-Up was opened from (Playlist), keeping its place.
  Version 2.39 (versionCode 239).
- Catch-Up seasons and episodes: the first season or episode gets focus when the page opens. Up from the top row goes to "<", and Down from "<" goes to it.
  After the player closes, the episodes page returns to the same season. Back steps one page at a time: episodes, seasons, title, Catch-Up. Version 2.40.
- Compatibility: the APK includes Intel chip support (x86 and x86_64) as well as ARM (arm64-v8a, armeabi-v7a), so Intel-based TV boxes can install it. Version 2.41 (versionCode 241).
- Smaller APK: removed the full VLC library and the embedded VLC player option. Playback uses the built-in player, or the VLC app when installed.
  The Settings video player cycles between Built-in and VLC app. Version 2.42 (versionCode 242).
- Catch-Up See all: Up and Down use the same key handling as the poster cards, so focus no longer stalls when the row has scrolled.
  Version 2.43 (versionCode 243).
- Catch-Up: the bottom row keeps focus when Down is pressed, instead of jumping back up to See all. Version 2.43 (versionCode 243).
- Catch-Up Continue Watching: after Remove, focus moves to the card in the same place (or the new last card), not to the category list. Version 2.44 (versionCode 244).
- Sports Centre: favourites are read once per change instead of for every channel on each redraw. This was the cause of the freezing.
  The channel list and the sport filter are remembered between redraws.
  League tables scroll with Up and Down. Up at the top returns to the league buttons. Version 2.45 (versionCode 245).
- Catch-Up: focused buttons (action buttons, tabs, the leave prompt) use the bright emerald focus colour instead of white.
  The Stay button in the leave prompt uses the same style as Exit, so its label is visible. Version 2.46 (versionCode 246).
- Focus border: Sports Centre buttons use the emerald focus colour (AppTheme.focus), like Catch-Up.
- Sports Centre: Back asks "Leave Sports Centre?" with Stay and Exit. Exit returns to the page it came from.
- Version 2.46 (versionCode 246).
- Subtitles: the subtitles chosen for a video are saved on the device, so they stay in the CC list after an app restart.
  When the video opens again, its last subtitle switches back on by itself. Missing files are skipped. Version 2.47 (versionCode 247).
- Build fix: Sports Centre imports animateScrollBy for the league table scrolling.

## Pass 26: Watch It removed
- Removed the Watch It page (WatchItScreen.kt), its catalogue and backend client (WatchItCatalogue.kt),
  the Watch It menu entry, the WATCH_IT_API_URL build setting, and the watchit-backend/ folder.
- Kept MagnetEngine.kt (libtorrent engine) and the Magnet page, which still work as before.
- Not compiled. Build in Android Studio and report any errors.
- Watch It restored to the main menu. Its page is now a shell that opens the magnet player. The release
  catalogue and backend client were removed; next content is added in WatchItScreen.kt.

## Pass 27: LEONCESTB+ Browser (Watch It)
- Watch It has a Browser button that opens the LEONCESTB+ BROWSER screen inside the app. Back returns to Watch It.
- Browser uses an embedded WebView with address/search bar, back, forward, refresh, and up to 10 tabs.
- Bookmarks and history are stored on the device (SharedPreferences). History can be turned off.
- HTTP and HTTPS pages only. Other link types are blocked. SSL errors block the page.
- Downloads go to the app's Downloads folder and are never opened automatically.
- Not included: magnet detection on web pages, handoff to the Magnet Engine, ad blocking, full-screen mode,
  browser settings screen, and bookmark rename UI (the store supports it).
- Not compiled. Build in Android Studio and report any errors.


## Version 2.58 (versionCode 258): subscription access lock
- 30-day access with redeem codes. Codes are signed with the admin's private key and bound to one device ID.
- New files: LicenseManager.kt (codes, expiry, clock checks), LicenseGate.kt (gate and lock screen).
- MainActivity wraps the app in LicenseGate.
- Clock is corrected from an HTTPS server Date header on launch; offline, the last corrected clock is used.
- Before release: set PUBLIC_KEY_B64 (from license_admin.py keygen), LICENSE_RELEASE_MILLIS and LEGACY_ACCESS_UNTIL_SEC in LicenseManager.kt.

## Version 2.59 (versionCode 259): renewal reminders
- Daily background check (WorkManager). Within 5 days of expiry, a notification shows the end date, days left and the device ID for renewal.
- Notification permission is requested once on Android 13+.
- Added work-runtime-ktx 2.10.0 and POST_NOTIFICATIONS permission.

## Version 2.60 (versionCode 260): subscription info in Settings
- Settings now has a Subscription card at the top: access end date, days left, and the device ID (selectable, for renewal).
- LicenseManager.accessText() gives the read-only summary text.

## Version 2.61 (versionCode 261): release configuration
- Public key set for redeem code verification.
- Release time set to 15 Jan 2027 09:00 Dar es Salaam (1799992800000 ms). Installs before this count as existing users.
- Shared paid-until date for existing users: none (0). Existing users need a redeem code.

## Version 2.62 (versionCode 262): time starts when the code is redeemed
- Codes carry a length of access (for example 30 days), not an end date. The clock starts when the user taps Unlock, so a delay never uses up paid time.
- Renewal codes add to the time still left on the device.
- Each code can be used once; used codes are recorded (encrypted) on the device.
- Codes are about 139 characters.
- Lock screen redesigned: visible monospaced code field, focus ring on the code field and Unlock button (works with TV remote), device ID card, clearer messages.

## Version 2.78 (versionCode 278): Smart Portal Health, Auto-Recovery & Expiry Monitoring
- Every saved portal (including inactive ones) is monitored: Online, Offline, Checking, Authentication Failed, Expired, Expiry Unknown, Error.
- Expiry detection with provider dates, manual dates kept separate, remaining days, and Active / Expiring Soon (7 days) / Expired / Expiry Unknown.
- Backoff retries, no-internet vs portal-down distinction, on-screen notices, and an offered (never automatic) switch to a healthy portal or back to the original.
- New Portal health & expiry screen in Accounts; see FIX_NOTES_2.78.md.
