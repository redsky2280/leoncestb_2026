# 2.53: stronger ad and pop-up blocking

Reported: a round floating ad with an × stays on top of pages (photo: 1moreseed.org) although pop-up blocking is on.

Cause (from the code): the remover only looked at floating boxes covering at least 4% of the screen and only inside the page body.
A small bubble, or one attached outside the body, was never checked. It also ran only after the page finished loading.
The ad itself could not be inspected from here (the site refused the request), so the cause is taken from the code, not from the live ad.

Changed files:
- app/src/main/java/com/example/leoncestb/BrowserScreen.kt
  - `AUTO_POPUP_JS` rewritten: small fixed ads (very high layer, ad frame, link or picture from another site, pulsing picture bubble, lone × mark),
    elements outside body, empty holders, immediate check of newly added boxes, hide rule for removed ads, players kept.
  - Injected in `onPageCommitVisible` as well as `onPageFinished`.
  - `AD_HOSTS` list enlarged; `shouldOverrideUrlLoading` stops page jumps to those hosts.
  - `onCreateWindow`: with Block ads on, a new tab opens only for the pressed link or the same site (`sameSite`).
- app/build.gradle.kts: version 2.53 (versionCode 253).
- WATCHIT_BROWSER.md: new section.

Checked here: the remover script was run in a desktop Chromium on a test page with five kinds of floating ads that are re-added every 1.5 seconds.
All ads were removed and stayed away; the page header, a back-to-top button and a video player stayed.
Not checked here: the Android build, the TV, and the real ad on 1moreseed.org.

Test on the TV:
1. Open 1moreseed.org/movies with Block ads On. The round ad and its × should not appear, or should disappear within about a second and not return.
2. If it still shows, send a photo and say whether the ad moves when the page scrolls.

## After review (same version)
- A box already on the page that is restyled into a floating ad is checked at once (style and class changes are watched).
- The hide rule for a removed ad uses its classes only when no other element on the page has them, so page content is not hidden by it.
- Browser streams and downloaded files no longer carry portal sign-in headers left from earlier portal playback. A detected stream is sent with its page address (Referer).
- SharedPlayer.kt: repeated import lines removed.
