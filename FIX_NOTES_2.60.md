# 2.60: Movies & Series Pro Hub (Aurum Cine-Glass Hub, Velvet Nocturne Theatre & Obsidian Split-Drawer)

Changed / added files:
- `app/src/main/java/com/example/leoncestb/VodProStyle.kt` (new): defines and persists the 3 selectable Movies & Series Pro interfaces (`aurum`, `nocturne`, `obsidian`).
- `app/src/main/java/com/example/leoncestb/VodProHub.kt` (new): unified Movies & Series hub + detail/seasons/episodes experience for both **Stalker Portals** and **Xtream Codes**, featuring:
  - **Continue Watching** row with live progress bars, percentage/remaining time (and `Sxx · Exx` labels for Series), and 1-click resume.
  - **Current Year (2026) Releases** row + dedicated filter view with year badges.
  - **Recently Added** content row + filter view.
  - **Favourites**, **All Categories** (6-column poster grid with infinite paging), and instant **Search** directly from the Hub.
  - **Live 3-Style Switcher** pill in the Hub header + full **Settings -> Movies & Series Pro Interface** selector (`SettingsScreen.kt`).
  - **Upgraded Detail, Seasons & Episodes**: surfaces full metadata (release date, duration, genres, ratings, director, cast, synopsis), shows the Resume banner only when watch progress exists, and enables full Xtream Movies (`get_vod_info`) and Xtream Series (`get_series_info` seasons & episodes).
- `app/src/main/java/com/example/leoncestb/PlaylistSources.kt`: added `allVodCatalog`, `vodInfo`, `seriesDetails`, `recentSeries`, and year/added/rating parsing for Xtream Movies & Series.
- `app/src/main/java/com/example/leoncestb/PlaylistScreen.kt`, `HomePreviews.kt`, `MainActivity.kt`, `SettingsScreen.kt`: wired `VodProHubScreen`, account-scoped `WatchStore(context, account.id)`, Xtream `Recently Added` on the playlist profile, and `VodProStyle` startup loading.
- `app/src/test/java/com/example/leoncestb/VodProTest.kt` (new): unit tests for all 3 `VodProStyle` palettes, current-year matching, Continue Watching progress/time formatting, and Xtream item mapping.
