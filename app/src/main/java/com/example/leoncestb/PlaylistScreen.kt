package com.example.leoncestb

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private val PlBackground get() = AppTheme.background
private val PlCard = Color(0xFF151F30)
private val PlSelected = Color(0xFF192F4A)
private val PlWhite = Color(0xFFF5F8FF)
private val PlMuted = Color(0xFF8C9BB2)
private val PlAccent get() = AppTheme.accent
private val PlEmerald get() = AppTheme.focus
private val PlRed = Color(0xFFFF6B6B)

/**
 * Where the user is in the Playlist pages: "main", "profile", "groups", or "channels".
 * Kept here so that returning from the full-screen player lands on the same page.
 */
object PlaylistNav {
    var screen by mutableStateOf("main")
    var accountId by mutableStateOf<String?>(null)
    var tab by mutableStateOf("live")
    var groupId by mutableStateOf("")
    var groupTitle by mutableStateOf("")
    var channelId by mutableStateOf("")
    var playerOpen by mutableStateOf(false)
    var closedAt by mutableStateOf(0L)
    var vodCategoryId by mutableStateOf("")
    var vodCategoryTitle by mutableStateOf("")
    var vodSection by mutableStateOf("home")
    var vodItem by mutableStateOf<VodItem?>(null)
    var gridIndex by mutableStateOf(0)
    var seasonIndex by mutableStateOf(0)
    // The page a title was opened from, so closing its player returns there (for example, the favourite rows).
    var returnScreen by mutableStateOf("")
}

/** Playlist page. Opening a playlist from Home shows its profile; Back steps back one page at a time. */
@Composable
fun PlaylistScreen(
    onPlay: (PlaybackRequest) -> Unit,
    onOpenEpg: () -> Unit = {},
    onBackHome: () -> Unit = {}
) {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }
    val accounts = remember { storage.getPortals() }
    val account = accounts.firstOrNull { it.id == PlaylistNav.accountId }

    fun back() {
        // A Back press right after the player closes belongs to the player, not to this page.
        if (System.currentTimeMillis() - PlaylistNav.closedAt < 1200L) return
        when (PlaylistNav.screen) {
            "channels" -> PlaylistNav.screen = "groups"
            "stalkerLive" -> PlaylistNav.screen = "profile"
            // A title opened from a row (Continue watching, Recently watched, Recently added) returns to that row;
            // a title opened from the Hub returns to the Hub.
            "vodDetail" -> PlaylistNav.screen = PlaylistNav.returnScreen.ifBlank { "vodHub" }
            "vodGrid" -> PlaylistNav.screen = "vodHub"
            "vodCats" -> PlaylistNav.screen = "vodHub"
            "vodHub" -> PlaylistNav.screen = "profile"
            "vodSeasons" -> PlaylistNav.screen = "vodDetail"
            "vodEpisodes" -> PlaylistNav.screen = "vodSeasons"
            "groups" -> PlaylistNav.screen = "profile"
            "profile" -> {
                PlaylistNav.accountId = null
                PlaylistNav.screen = "main"
            }
        }
    }

    // While the player is open, its own Back handling applies; this page does not step back.
    BackHandler(enabled = PlaylistNav.screen != "main" && !PlaylistNav.playerOpen) { back() }

    if (account == null || PlaylistNav.screen == "main") {
        PlaylistMainPlaceholder(onBackHome = onBackHome)
        return
    }

    when (PlaylistNav.screen) {
        "profile" -> PlaylistProfilePage(
            account = account,
            onPlay = onPlay,
            onOpen = { tab ->
                PlaylistNav.tab = tab
                if (tab == "live") {
                    PlaylistNav.screen = "stalkerLive"
                } else {
                    PlaylistNav.vodSection = "home"
                    PlaylistNav.screen = "vodHub"
                }
            },
            onCatchUp = {
                // The Catch-Up page opens for this playlist. Stalker portals use the active portal, as before.
                EpgRoute.playlistId = if (account.type != AccountType.STALKER) account.id else null
                onOpenEpg()
            },
            onBack = { back() }
        )

        "vodHub" -> VodProHubScreen(
            account = account,
            tab = PlaylistNav.tab,
            onOpenItem = { item ->
                PlaylistNav.vodItem = item
                PlaylistNav.returnScreen = "vodHub"
                PlaylistNav.screen = "vodDetail"
            },
            onPlay = onPlay,
            onBack = { back() }
        )

        "groups" -> PlaylistGroupsPage(
            account = account,
            tab = PlaylistNav.tab,
            onPick = { id, title ->
                PlaylistNav.groupId = id
                PlaylistNav.groupTitle = title
                PlaylistNav.screen = "channels"
            },
            onPlay = onPlay,
            onBack = { back() }
        )

        "vodCats" -> StalkerVodCategoriesScreen(
            account = account,
            tab = PlaylistNav.tab,
            onPick = { id, title ->
                PlaylistNav.vodCategoryId = id
                PlaylistNav.vodCategoryTitle = title
                PlaylistNav.screen = "vodGrid"
            },
            onBack = { back() }
        )

        "vodGrid" -> StalkerVodGridScreen(
            account = account,
            tab = PlaylistNav.tab,
            categoryId = PlaylistNav.vodCategoryId,
            categoryTitle = PlaylistNav.vodCategoryTitle,
            onCategory = { id, title ->
                PlaylistNav.vodCategoryId = id
                PlaylistNav.vodCategoryTitle = title
            },
            onShowAll = { PlaylistNav.screen = "vodCats" },
            onOpenItem = { item ->
                PlaylistNav.vodItem = item
                PlaylistNav.returnScreen = ""
                PlaylistNav.screen = "vodDetail"
            },
            onBack = { back() }
        )

        "vodSeasons" -> PlaylistNav.vodItem?.let { item ->
            VodProSeasonsScreen(
                account = account,
                item = item,
                onOpen = { index ->
                    PlaylistNav.seasonIndex = index
                    PlaylistNav.screen = "vodEpisodes"
                },
                onBack = { back() }
            )
        }

        "vodEpisodes" -> PlaylistNav.vodItem?.let { item ->
            VodProEpisodesScreen(
                account = account,
                item = item,
                seasonIndex = PlaylistNav.seasonIndex,
                onPlay = onPlay,
                onBack = { back() }
            )
        }

        "vodDetail" -> PlaylistNav.vodItem?.let { item ->
            VodProDetailScreen(
                account = account,
                tab = PlaylistNav.tab,
                item = item,
                onPlay = onPlay,
                onViewSeasons = { PlaylistNav.screen = "vodSeasons" },
                onBack = { back() }
            )
        }

        "stalkerLive" -> StalkerLiveCard(
            account = account,
            onPlay = onPlay,
            onBack = { back() }
        )

        else -> PlaylistChannelsPage(
            account = account,
            tab = PlaylistNav.tab,
            groupId = PlaylistNav.groupId,
            groupTitle = PlaylistNav.groupTitle,
            onPlay = onPlay,
            onBack = { back() }
        )
    }
}

@Composable
private fun PlaylistMainPlaceholder(onBackHome: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlBackground)
            .padding(16.dp)
    ) {
        TvOutlinedButton(onClick = onBackHome) {
            Text("<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun tabLabel(tab: String): String = when (tab) {
    "movie" -> "Movies"
    "series" -> "Series"
    else -> "Live TV"
}

/** Starts one item from a Home row. */
/** Opens a Stalker movie or series page inside the Playlist screen, the same way the playlist's own rows do. */
fun openStalkerTitle(item: HomeItem, account: PortalAccount) {
    val isSeries = item.kind == "series"
    PlaylistNav.accountId = account.id
    PlaylistNav.vodItem = VodItem(
        id = item.id.removePrefix("series:").removePrefix("vod:").substringBefore(":E"),
        name = if (isSeries) item.title.substringBeforeLast(" E").ifBlank { item.title } else item.title,
        cmd = item.cmd,
        description = item.description,
        episodes = emptyList(),
        poster = item.thumb
    )
    PlaylistNav.tab = if (isSeries) "series" else "movie"
    PlaylistNav.returnScreen = "profile"
    PlaylistNav.screen = "vodDetail"
}

/** A movie or series opens its own page, with synopsis and its buttons. A live channel plays straight away. */
private fun openItem(item: HomeItem, onPlay: (PlaybackRequest) -> Unit, account: PortalAccount) {
    if (item.kind == "series" || item.kind == "vod" || item.kind == "movie") {
        val isSeries = item.kind == "series"
        PlaylistNav.vodItem = VodItem(
            id = item.id.removePrefix("series:").removePrefix("vod:").substringBefore(":E"),
            name = if (isSeries) item.title.substringBeforeLast(" E").ifBlank { item.title } else item.title,
            cmd = item.cmd,
            description = item.description,
            episodes = emptyList(),
            poster = item.thumb
        )
        PlaylistNav.tab = if (isSeries) "series" else "movie"
        PlaylistNav.returnScreen = "profile"
        PlaylistNav.screen = "vodDetail"
    } else {
        playItem(item, onPlay, account)
    }
}

private fun playItem(item: HomeItem, onPlay: (PlaybackRequest) -> Unit, account: PortalAccount) {
    if (item.cmd.isBlank()) return
    // Ask the portal for the playable address first, the same way the Live TV list does.
    val entry = PlaylistEntry(item.title, record = item) {
        withContext(Dispatchers.IO) {
            val repo = PortalRepository()
            val token = openPortalSession(account, repo)
            repo.streamFor(account, token, item.cmd, item.id)
        }
    }
    onPlay(PlaybackRequest(listOf(entry), 0, item.positionMs))
}

/** Profile of one playlist: four cards, then the preview rows. */
@Composable
private fun PlaylistProfilePage(
    account: PortalAccount,
    onPlay: (PlaybackRequest) -> Unit,
    onOpen: (String) -> Unit,
    onCatchUp: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val watch = remember(account.id) { WatchStore(context, account.id) }
    val isM3u = account.type == AccountType.M3U
    val favourites = watch.favourites()

    // The portal's latest 20 movies and series, shown in Recently Added.
    var recentAdded by remember(account.id) { mutableStateOf<List<HomeItem>>(emptyList()) }
    var recentLoading by remember(account.id) { mutableStateOf(false) }
    LaunchedEffect(account.id) {
        if (isM3u) return@LaunchedEffect
        VodListMemory.recent(account.id)?.let { recentAdded = it; return@LaunchedEffect }
        recentLoading = true
        recentAdded = try {
            withContext(Dispatchers.IO) {
                if (account.type == AccountType.XTREAM) {
                    val movies = PlaylistSource.recentItems(account, 20).map { it.toVodItem().asRecent(isSeries = false) }
                    val series = PlaylistSource.recentSeries(account, 20).map { it.toVodItem().asRecent(isSeries = true) }
                    val merged = mutableListOf<HomeItem>()
                    for (i in 0 until maxOf(movies.size, series.size)) {
                        movies.getOrNull(i)?.let { merged.add(it) }
                        series.getOrNull(i)?.let { merged.add(it) }
                    }
                    merged.take(20)
                } else {
                    val repo = PortalRepository()
                    val token = openPortalSession(account, repo)
                    val content = PortalContentRepository(repo)
                    val movies = content.latest(account, token, "vod", 20).map { it.asRecent(isSeries = false) }
                    val series = content.latest(account, token, "series", 20).map { it.asRecent(isSeries = true) }
                    // Movies and series take turns, so both kinds show, up to 20 in all.
                    val merged = mutableListOf<HomeItem>()
                    for (i in 0 until maxOf(movies.size, series.size)) {
                        movies.getOrNull(i)?.let { merged.add(it) }
                        series.getOrNull(i)?.let { merged.add(it) }
                    }
                    merged.take(20)
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
        VodListMemory.saveRecent(account.id, recentAdded)
        recentLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvOutlinedButton(onClick = onBack) {
                Text("<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(
                    account.name,
                    color = PlWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(AccountType.label(account.type), color = PlMuted, fontSize = 11.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PlProfileCard("Live TV", "Live channels", Modifier.weight(1f)) { onOpen("live") }
            PlProfileCard("Movies", if (isM3u) "Not in M3U playlists" else "Continue · 2026 · Recent", Modifier.weight(1f)) { onOpen("movie") }
            PlProfileCard("Series", if (isM3u) "Not in M3U playlists" else "Continue · 2026 · Seasons", Modifier.weight(1f)) { onOpen("series") }
            PlProfileCard("Catch up", "Guide and replay", Modifier.weight(1f)) { onCatchUp() }
        }

        PlProfileSection("Continue Watching", watch.continueWatching(), "Start something and it will appear here.", onPlay, account)
        PlProfileSection("Recently Watched", watch.recent(), "Nothing watched yet.", onPlay, account)
        PlProfileSection(
            "Recently Added",
            if (!isM3u) recentAdded else emptyList(),
            if (recentLoading) "Loading the latest titles…" else "Recently added titles aren't available for this playlist yet.",
            onPlay,
            account
        )
        PlProfileSection(
            "Favourite Channels",
            favourites.filter { it.kind == "live" },
            "No favourite channels yet.",
            onPlay,
            account
        )
        PlProfileSection(
            "Favourite Movies",
            favourites.filter { it.kind == "vod" },
            "No favourite movies yet.",
            onPlay,
            account
        )
        PlProfileSection(
            "Favourite Series",
            favourites.filter { it.kind == "series" },
            "No favourite series yet.",
            onPlay,
            account
        )
    }
}

@Composable
private fun PlProfileCard(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .height(120.dp)
            .clip(shape)
            .background(if (focused) PlSelected else PlCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) PlEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, color = PlWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = PlMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PlProfileSection(
    title: String,
    items: List<HomeItem>,
    emptyText: String,
    onPlay: (PlaybackRequest) -> Unit,
    account: PortalAccount
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), color = PlAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (items.isEmpty()) {
            Text(emptyText, color = PlMuted, fontSize = 10.sp)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items.forEach { item ->
                    PlPreviewTile(item = item, onClick = { openItem(item, onPlay, account) })
                }
            }
        }
    }
}

@Composable
private fun PlPreviewTile(item: HomeItem, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .width(200.dp)
            .clip(shape)
            .background(if (focused) PlSelected else PlCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) PlEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(8.dp)
    ) {
        RemoteThumb(
            url = item.thumb,
            fallback = item.title,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            item.title,
            color = if (focused) PlWhite else PlMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The categories or groups of Live TV, Movies, or Series, as smaller cards. */
@Composable
private fun PlaylistGroupsPage(
    account: PortalAccount,
    tab: String,
    onPick: (String, String) -> Unit,
    onPlay: (PlaybackRequest) -> Unit = {},
    onBack: () -> Unit
) {
    var groups by remember(account.id, tab) { mutableStateOf<List<PlaylistCategory>>(emptyList()) }
    var loading by remember(account.id, tab) { mutableStateOf(true) }
    var error by remember(account.id, tab) { mutableStateOf("") }
    val unsupported = account.type == AccountType.STALKER || (account.type == AccountType.M3U && tab != "live")

    // Xtream and M3U Live TV: the search covers every channel of the playlist, across all groups, like Stalker's search.
    val searchable = tab == "live" && account.type != AccountType.STALKER
    var query by remember(account.id, tab) { mutableStateOf("") }
    var appliedQuery by remember(account.id, tab) { mutableStateOf("") }
    var allChannels by remember(account.id, tab) { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    LaunchedEffect(account.id, tab, appliedQuery) {
        if (appliedQuery.isNotBlank() && searchable && allChannels.isEmpty()) {
            allChannels = withContext(Dispatchers.IO) { runCatching { PlaylistSource.allItems(account) }.getOrDefault(emptyList()) }
        }
    }
    val matches = if (appliedQuery.isBlank()) emptyList() else
        allChannels.filter { it.kind != "series" && it.url.isNotBlank() && it.title.contains(appliedQuery.trim(), ignoreCase = true) }

    LaunchedEffect(account.id, tab) {
        if (unsupported) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = ""
        try {
            groups = withContext(Dispatchers.IO) { PlaylistSource.categories(account, tab) }
        } catch (e: Exception) {
            error = e.message ?: "Could not load the groups"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TvOutlinedButton(onClick = onBack) {
                Text("<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(tabLabel(tab), color = PlWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(account.name, color = PlMuted, fontSize = 10.sp)
            }
            Spacer(modifier = Modifier.weight(1f))
            if (searchable) ChannelSearchBox(text = query, onChange = { query = it }, onSubmit = { appliedQuery = query.trim() })
        }

        when {
            searchable && appliedQuery.isNotBlank() -> if (matches.isEmpty()) {
                Text("No channels match \"${appliedQuery.trim()}\".", color = PlMuted, fontSize = 12.sp)
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(matches, key = { _, item -> item.id }) { index, item ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF151F30))
                                .clickable {
                                    val entries = matches.map { x ->
                                        val u = x.url
                                        PlaylistEntry(
                                            x.title,
                                            record = HomeItem(id = x.id, title = x.title, thumb = x.logo, kind = "live", cmd = x.url)
                                        ) { u }
                                    }
                                    onPlay(PlaybackRequest(entries, index))
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(item.title, color = PlWhite, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            unsupported -> Text(
                if (account.type == AccountType.STALKER) "Stalker portals show their content on the Live TV page."
                else "M3U playlists only have Live TV channels.",
                color = PlMuted,
                fontSize = 12.sp
            )
            loading -> CircularProgressIndicator(color = PlAccent)
            error.isNotEmpty() -> Text(error, color = PlRed, fontSize = 12.sp)
            groups.isEmpty() -> Text("No groups were found.", color = PlMuted, fontSize = 12.sp)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(groups, key = { it.id }) { group ->
                    PlGroupCard(title = group.title, onClick = { onPick(group.id, group.title) })
                }
            }
        }
    }
}

@Composable
private fun PlGroupCard(title: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(if (focused) PlSelected else PlCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) PlEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = if (focused) PlWhite else PlMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text("\u203A", color = PlAccent, fontSize = 20.sp)
    }
}

/** The channels of one group: a list on the left and the stream on the right, with three buttons below it. */
@Composable
private fun PlaylistChannelsPage(
    account: PortalAccount,
    tab: String,
    groupId: String,
    groupTitle: String,
    onPlay: (PlaybackRequest) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val watch = remember { WatchStore(context) }

    var items by remember(account.id, tab, groupId) { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var loading by remember(account.id, tab, groupId) { mutableStateOf(true) }
    var error by remember(account.id, tab, groupId) { mutableStateOf("") }
    var index by remember(account.id, tab, groupId) { mutableStateOf(0) }
    var playing by remember(account.id, tab, groupId) { mutableStateOf(true) }
    var favVersion by remember(account.id, tab, groupId) { mutableIntStateOf(0) }
    var query by remember(account.id, tab, groupId) { mutableStateOf("") }
    var catalog by remember(account.id, tab) { mutableStateOf<List<PlaylistItem>>(emptyList()) }
    var pick by remember(account.id, tab, groupId) { mutableStateOf<PlaylistItem?>(null) }

    // M3U playlists load every channel, so the search covers all categories.
    LaunchedEffect(account.id, tab) {
        catalog = if (account.type == AccountType.M3U) {
            withContext(Dispatchers.IO) { runCatching { PlaylistSource.allItems(account) }.getOrDefault(emptyList()) }
        } else {
            emptyList()
        }
    }

    LaunchedEffect(account.id, tab, groupId) {
        loading = true
        error = ""
        try {
            items = withContext(Dispatchers.IO) {
                if (account.type == AccountType.M3U) {
                    PlaylistSource.allItems(account).filter { it.categoryId == groupId }
                } else {
                    PlaylistSource.items(account, tab, groupId)
                }
            }
            // Return to the channel that was showing, if it is still in this group.
            index = items.indexOfFirst { it.id == PlaylistNav.channelId }.coerceAtLeast(0)
        } catch (e: Exception) {
            error = e.message ?: "Could not load the channels"
        }
        loading = false
    }

    val selected = pick ?: items.getOrNull(index)
    val searchSource = if (catalog.isNotEmpty()) catalog else items
    val shownItems = if (query.isBlank()) items else searchSource.filter { it.title.contains(query.trim(), ignoreCase = true) }

    LaunchedEffect(index, items) {
        if (items.isNotEmpty()) {
            PlaylistNav.channelId = items.getOrNull(index)?.id.orEmpty()
        }
    }
    val favKind = when (tab) {
        "movie" -> "vod"
        "series" -> "series"
        else -> "live"
    }
    fun favKey(item: PlaylistItem): String = if (tab == "live") item.id else "$tab:${item.id}"
    fun favRecord(item: PlaylistItem): HomeItem =
        HomeItem(id = favKey(item), title = item.title, thumb = item.logo, kind = favKind, cmd = item.url)
    val favourite = favVersion >= 0 && selected != null && watch.isFavourite(favKey(selected))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlBackground)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TvOutlinedButton(onClick = onBack) {
                Text("<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(groupTitle, color = PlWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${tabLabel(tab)}  ·  ${account.name}", color = PlMuted, fontSize = 10.sp)
            }
            Spacer(modifier = Modifier.weight(1f))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Search channels", fontSize = 10.sp) },
                textStyle = TextStyle(color = PlWhite, fontSize = 12.sp),
                modifier = Modifier.width(260.dp).height(52.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            loading -> CircularProgressIndicator(color = PlAccent, modifier = Modifier.padding(12.dp))
            error.isNotEmpty() -> Text(error, color = PlRed, fontSize = 12.sp)
            items.isEmpty() -> Text("No channels in this group.", color = PlMuted, fontSize = 12.sp)
            else -> Row(modifier = Modifier.weight(1f).fillMaxWidth()) {

                // Left: the channels, scrolling up and down.
                LazyColumn(
                    modifier = Modifier.width(340.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(shownItems, key = { _, item -> item.id }) { i, item ->
                        PlChannelRow(
                            item = item,
                            number = i + 1,
                            tabLabel = tabLabel(tab),
                            selected = if (query.isBlank()) i == index else item.id == selected?.id,
                            onChoose = {
                                if (query.isBlank()) {
                                    index = i
                                    pick = null
                                } else {
                                    pick = item
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Right: the stream, in the middle, with three buttons below it.
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlaylistStreamPreview(
                        item = selected,
                        playing = playing,
                        modifier = Modifier.fillMaxWidth(0.9f)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlCircleButton(
                            symbol = if (playing) "\u275A\u275A" else "\u25B6",
                            onClick = { playing = !playing }
                        )
                        PlCircleButton(
                            symbol = "\u26F6",
                            enabled = selected != null,
                            onClick = {
                                selected?.let { ch ->
                                    if (ch.kind != "series" && ch.url.isNotBlank()) {
                                        val list = items.filter { it.kind != "series" && it.url.isNotBlank() }
                                        val start = list.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
                                        val entries = list.map { x ->
                                            val u = x.url
                                            PlaylistEntry(
                                            x.title,
                                            record = HomeItem(id = favKey(x), title = x.title, thumb = x.logo, kind = favKind, cmd = x.url, accountId = account.id)
                                        ) { u }
                                        }
                                        onPlay(PlaybackRequest(entries, start))
                                    }
                                }
                            }
                        )
                        PlCircleButton(
                            symbol = if (favourite) "\u2605" else "\u2606",
                            enabled = selected != null,
                            onClick = {
                                selected?.let {
                                    watch.toggleFavourite(favRecord(it))
                                    favVersion++
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** A small round icon button with the emerald focus ring. */
@Composable
private fun PlCircleButton(symbol: String, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (focused) PlSelected else PlCard, CircleShape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) PlEmerald else PlAccent.copy(alpha = if (enabled) 0.6f else 0.2f),
                shape = CircleShape
            )
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            color = if (enabled) PlWhite else PlMuted,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PlChannelRow(
    item: PlaylistItem,
    number: Int,
    tabLabel: String,
    selected: Boolean,
    onChoose: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    // The stream follows the row under the remote cursor.
    LaunchedEffect(focused) {
        if (focused) onChoose()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected || focused) PlSelected else PlCard, shape)
            .border(
                width = if (selected || focused) 3.dp else 0.dp,
                color = if (selected || focused) PlEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onChoose)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RemoteThumb(
            url = item.logo,
            fallback = item.title,
            modifier = Modifier.width(56.dp).height(34.dp).clip(RoundedCornerShape(6.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.title,
                color = if (selected || focused) PlWhite else PlMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("CH $number  ·  $tabLabel", color = PlMuted, fontSize = 9.sp, maxLines = 1)
        }
    }
}

/** The live stream of the chosen item. Pause stops it; it resumes with Play. */
@Composable
private fun PlaylistStreamPreview(item: PlaylistItem?, playing: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember { SharedPlayer.get(context) }

    DisposableEffect(player) {
        SharedPlayer.muted = false
        SharedPlayer.applyVolume()
        onDispose { player.playWhenReady = false }
    }

    LaunchedEffect(item?.id) {
        if (item != null && SharedPlayer.currentKey == item.id && SharedPlayer.hasMedia) {
            player.playWhenReady = playing
            return@LaunchedEffect
        }
        val url = item?.url.orEmpty()
        if (url.isEmpty()) {
            player.stop()
            return@LaunchedEffect
        }
        SharedPlayer.currentKey = item?.id.orEmpty()
        SharedPlayer.hasMedia = true
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = playing
    }

    LaunchedEffect(playing) {
        player.playWhenReady = playing
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (item != null && item.url.isNotEmpty()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                    }
                },
                update = { view -> view.player = player },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            RemoteThumb(
                url = item?.logo.orEmpty(),
                fallback = item?.title.orEmpty(),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** The playlist whose EPG page is open. Set when a playlist is clicked; cleared by the menu. */
object EpgRoute {
    var playlistId: String? = null
}

/**
 * EPG page for a playlist: categories on the left, the channels of the chosen category in the middle,
 * and the stream on the right. A channel plays when it is chosen, and keeps playing until another is chosen.
 */
@Composable
fun PlaylistEpgView(account: PortalAccount, onPlay: (PlaybackRequest) -> Unit) {
    val context = LocalContext.current
    val watch = remember { WatchStore(context) }

    var groups by remember(account.id) { mutableStateOf<List<PlaylistCategory>>(emptyList()) }
    var channels by remember(account.id) { mutableStateOf<List<PortalChannel>>(emptyList()) }
    var groupId by remember(account.id) { mutableStateOf("") }
    var selectedId by remember(account.id) { mutableStateOf("") }
    var loading by remember(account.id) { mutableStateOf(true) }
    var error by remember(account.id) { mutableStateOf("") }
    var favVersion by remember(account.id) { mutableIntStateOf(0) }

    val token = if (account.type == AccountType.XTREAM) "xtream" else "m3u"

    LaunchedEffect(account.id) {
        loading = true
        error = ""
        try {
            val loaded = withContext(Dispatchers.IO) { loadPlaylistChannels(account) }
            groups = loaded.first
            channels = loaded.second
            groupId = groups.firstOrNull()?.id.orEmpty()
            selectedId = channels.firstOrNull { it.categoryId == groupId }?.id.orEmpty()
        } catch (e: Exception) {
            error = e.message ?: "Could not load the playlist"
        }
        loading = false
    }

    val visible = channels.filter { it.categoryId == groupId }
    val selected = channels.firstOrNull { it.id == selectedId }
    val favourite = favVersion >= 0 && selected != null && watch.isFavourite(selected.id)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(PlBackground)
            .padding(12.dp)
    ) {

        // Left: the playlist's categories.
        Column(modifier = Modifier.width(180.dp).fillMaxHeight()) {
            Text(
                "EPG  ·  ${account.name.uppercase()}",
                color = PlAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(groups, key = { it.id }) { group ->
                    CategoryItem(
                        title = group.title,
                        selected = group.id == groupId,
                        onClick = {
                            groupId = group.id
                            selectedId = channels.firstOrNull { it.categoryId == group.id }?.id.orEmpty()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Middle: the channels of the chosen category.
        Column(modifier = Modifier.width(300.dp).fillMaxHeight()) {
            when {
                loading -> CircularProgressIndicator(color = PlAccent, modifier = Modifier.padding(12.dp))
                error.isNotEmpty() -> Text(error, color = PlRed, fontSize = 11.sp)
                visible.isEmpty() -> Text("No channels in this category.", color = PlMuted, fontSize = 11.sp)
                else -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(visible, key = { it.id }) { channel ->
                        PlaylistEpgRow(
                            channel = channel,
                            selected = channel.id == selectedId,
                            onChoose = { selectedId = channel.id }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Right: the stream and its line-up.
        ChannelPreviewPanel(
            channel = selected,
            subtitle = "${account.name}  ·  ${AccountType.label(account.type)}",
            portal = account,
            token = token,
            isFavourite = favourite,
            playError = "",
            compact = false,
            audible = true,
            onPlay = {
                selected?.let { ch ->
                    val index = visible.indexOf(ch).coerceAtLeast(0)
                    val entries = visible.map { item ->
                        val url = item.command
                        PlaylistEntry(item.name, record = liveRecord(item)) { url }
                    }
                    onPlay(PlaybackRequest(entries, index))
                }
            },
            onToggleFavourite = {
                selected?.let { ch ->
                    watch.toggleFavourite(liveRecord(ch))
                    favVersion++
                }
            },
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
    }
}

/** A channel row: logo, name, and number. The chosen channel has the emerald ring. */
@Composable
private fun PlaylistEpgRow(channel: PortalChannel, selected: Boolean, onChoose: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) PlSelected else PlCard, shape)
            .border(
                width = if (selected || focused) 3.dp else 0.dp,
                color = if (selected || focused) PlEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onChoose)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RemoteThumb(
            url = channel.logo,
            fallback = channel.name,
            modifier = Modifier.width(56.dp).height(34.dp).clip(RoundedCornerShape(6.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                channel.name,
                color = if (selected || focused) PlWhite else PlMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.number.isNotBlank()) {
                Text("CH ${channel.number}", color = PlMuted, fontSize = 9.sp)
            }
        }
    }
}

/** All channels of a playlist, with the categories they belong to. */
private fun loadPlaylistChannels(account: PortalAccount): Pair<List<PlaylistCategory>, List<PortalChannel>> {
    if (account.type != AccountType.XTREAM) {
        val items = PlaylistSource.allItems(account)
        val groups = items.map { it.categoryId }.distinct().map { PlaylistCategory(it, it) }
        val chans = items.map {
            PortalChannel(id = it.id, name = it.title, number = "", logo = it.logo, command = it.url, categoryId = it.categoryId, catchupDays = it.catchupDays, catchupTemplate = it.catchupTemplate)
        }
        return groups to chans
    }

    val cats = PlaylistSource.categories(account, "live")
    val out = mutableListOf<PortalChannel>()
    for (cat in cats) {
        if (out.size >= 3000) break
        PlaylistSource.items(account, "live", cat.id).forEach {
            out.add(PortalChannel(id = it.id, name = it.title, number = "", logo = it.logo, command = it.url, categoryId = cat.id, catchupDays = it.catchupDays, catchupTemplate = it.catchupTemplate))
        }
    }
    return cats to out
}

/** Unified Live TV experience (Aurum Cine-Glass / Velvet Nocturne) for Stalker, Xtream, and M3U profiles. */
@Composable
private fun StalkerLiveCard(account: PortalAccount, onPlay: (PlaybackRequest) -> Unit, onBack: () -> Unit) {
    LiveTvScreen(
        onPlay = onPlay,
        showSearch = true,
        accountOverride = account,
        onBack = onBack
    )
}


/** The replay window: the last six hours, in 30-minute slots. */
private const val REPLAY_SLOT_MS = 30 * 60_000L
private const val REPLAY_SLOTS = 12

/** The start times of the last complete 30-minute slots, newest first. */
private fun replaySlotStarts(nowMs: Long): List<Long> {
    val lastFinished = (nowMs / REPLAY_SLOT_MS) * REPLAY_SLOT_MS - REPLAY_SLOT_MS
    return (0 until REPLAY_SLOTS).map { lastFinished - it * REPLAY_SLOT_MS }
}

/** Fills the provider's replay template for one slot. Supports the common placeholders. */
fun catchUpUrl(template: String, startMs: Long, minutes: Int): String {
    val endMs = startMs + minutes * 60_000L
    fun fmt(ms: Long, pattern: String): String =
        java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date(ms))
    return template
        .replace("{utc}", (startMs / 1000).toString())
        .replace("{utcend}", (endMs / 1000).toString())
        .replace("{duration}", minutes.toString())
        .replace("{xtime}", fmt(startMs, "yyyy-MM-dd:HH-mm"))
        .replace("\${start}", fmt(startMs, "yyyyMMddHHmmss"))
        .replace("\${end}", fmt(endMs, "yyyyMMddHHmmss"))
}

/** Height of the catch-up area. The page scrolls below it, so this needs a fixed size. */
private val CATCHUP_HEIGHT = 420.dp

/**
 * Catch-up page, styled as the reference: a slim icon rail, a top bar with Movies and Series tabs, a full-width hero,
 * a Recently Added row of poster cards, then the catch-up channels and replay slots below.
 * Movies and Series are separate lists of the newest titles across all Stalker portals. The row shows 10 at a time,
 * and the next 10 appear as the viewer scrolls. The hero takes the first 5.
 */
@Composable
fun CatchUpPanel(account: PortalAccount?, onPlay: (PlaybackRequest) -> Unit) {
    val isPlaylist = account != null && account.type != AccountType.STALKER
    val context = LocalContext.current
    val watchStore = remember { WatchStore(context) }
    val scope = rememberCoroutineScope()
    var favTick by remember { mutableStateOf(0) }

    var channels by remember(account?.id) { mutableStateOf<List<PortalChannel>>(emptyList()) }
    var selectedId by remember(account?.id) { mutableStateOf("") }
    var loading by remember(account?.id) { mutableStateOf(false) }
    var error by remember(account?.id) { mutableStateOf("") }

    // Movies or Series. The lists are paged: nextPage holds the next page for each portal, and donePortals
    // holds the portals with no pages left. titles is everything fetched so far, newest first.
    var tab by remember { mutableStateOf("Movies") }
    var titles by remember { mutableStateOf<List<PortalNewest>>(emptyList()) }
    var nextPage by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var donePortals by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadingMore by remember { mutableStateOf(false) }
    var visibleCount by remember { mutableStateOf(10) }
    var titlesLoading by remember { mutableStateOf(false) }
    var featureIndex by remember { mutableStateOf(0) }

    // Catch-up channels: playlists only, as before.
    LaunchedEffect(account?.id) {
        channels = emptyList()
        selectedId = ""
        error = ""
        if (account == null || !isPlaylist) return@LaunchedEffect

        loading = true
        try {
            val loaded = withContext(Dispatchers.IO) { loadPlaylistChannels(account) }
            channels = loaded.second.filter { it.catchupDays > 0 && it.catchupTemplate.isNotEmpty() }
            selectedId = channels.firstOrNull()?.id.orEmpty()
            if (channels.isEmpty()) error = "No channels in this playlist offer catch-up."
        } catch (e: Exception) {
            error = e.message ?: "Could not load the channels"
        }
        loading = false
    }

    // Fetches the next page of recent titles from every Stalker portal that still has more, and adds them to titles.
    suspend fun loadNextPage() {
        if (loadingMore) return
        loadingMore = true
        try {
            val type = if (tab == "Series") "series" else "vod"
            val done = donePortals
            val pages = nextPage
            val outcome = withContext(Dispatchers.IO) {
                val stalkers = PortalStorage(context).getPortals()
                    .filter { it.type == AccountType.STALKER && it.id !in done }
                stalkers.map { portal ->
                    val page = pages[portal.id] ?: 1
                    val got = try {
                        loadStalkerPage(portal, type, page)
                    } catch (e: Exception) {
                        emptyList()
                    }
                    Triple(portal.id, page, got)
                }
            }
            val newDone = donePortals.toMutableSet()
            val newPages = nextPage.toMutableMap()
            val fresh = mutableListOf<PortalNewest>()
            for ((id, page, got) in outcome) {
                if (got.isEmpty()) {
                    newDone.add(id)
                } else {
                    newPages[id] = page + 1
                    fresh.addAll(got)
                }
            }
            donePortals = newDone
            nextPage = newPages
            titles = (titles + fresh).distinctBy { it.item.id }.sortedByDescending { it.added }
        } finally {
            loadingMore = false
        }
    }

    // Reloads when the tab changes: the first page, then the first 10 are shown.
    LaunchedEffect(tab) {
        titles = emptyList()
        nextPage = emptyMap()
        donePortals = emptySet()
        visibleCount = 10
        featureIndex = 0
        titlesLoading = true
        loadNextPage()
        titlesLoading = false
    }

    val muted = Color(0xFF8C9BB2)
    val white = Color(0xFFF5F8FF)
    val selected = channels.firstOrNull { it.id == selectedId }
    val slots = replaySlotStarts(System.currentTimeMillis())

    val tabs = listOf("Movies", "Series")
    val rowItems = titles.take(visibleCount).map { it.item }
    val heroItems = rowItems.take(5)
    val feature = heroItems.getOrNull(featureIndex)

    // Called when the viewer nears the end of the row: reveal the next 10, or fetch more if none are left.
    val onNearEnd: () -> Unit = {
        if (visibleCount < titles.size) {
            visibleCount = minOf(visibleCount + 10, titles.size)
        } else if (!loadingMore) {
            scope.launch {
                loadNextPage()
                visibleCount = minOf(visibleCount + 10, titles.size)
            }
        }
    }

    // The hero moves to the next item every 4 seconds. Arrow presses restart the countdown.
    LaunchedEffect(featureIndex, heroItems.size) {
        if (heroItems.size > 1) {
            delay(4_000L)
            featureIndex = (featureIndex + 1) % heroItems.size
        }
    }

    // Play or favourite a title from the list. Each one plays through its own portal.
    fun playTitle(item: PlaylistItem) {
        val entry = titles.firstOrNull { it.item.id == item.id } ?: return
        onPlay(playbackFor(entry.record, entry.account))
    }

    fun toggleFav(item: PlaylistItem) {
        val entry = titles.firstOrNull { it.item.id == item.id } ?: return
        watchStore.toggleFavourite(entry.record)
        favTick++
    }

    Row(modifier = Modifier.fillMaxSize().background(EpgInk)) {
        EpgRail()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            // The top of the page: the hero, with the top bar over it.
            Box(modifier = Modifier.fillMaxWidth().height(if (feature != null) 380.dp else 90.dp)) {
                if (feature != null) {
                    Crossfade(targetState = feature, animationSpec = tween(700), label = "epg-hero") { current ->
                        EpgHeroBanner(
                            item = current,
                            colorIndex = heroItems.indexOf(current).coerceAtLeast(0),
                            isFavourite = favTick >= 0 && watchStore.isFavourite(current.id),
                            onPrev = { featureIndex = (featureIndex - 1 + heroItems.size) % heroItems.size },
                            onNext = { featureIndex = (featureIndex + 1) % heroItems.size },
                            onWatch = { playTitle(it) },
                            onFavourite = { toggleFav(it) }
                        )
                    }
                }
                EpgTopBar(
                    tabs = tabs,
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    rowItems.isNotEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recently Added", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        EpgRecentRow(list = rowItems, onPlay = { playTitle(it) }, onNearEnd = onNearEnd)
                    }
                    titlesLoading -> Text("Loading…", color = muted, fontSize = 12.sp)
                    else -> Text(
                        "No ${if (tab == "Series") "series" else "movies"} found on your Stalker portals yet.",
                        color = muted,
                        fontSize = 12.sp
                    )
                }

                if (isPlaylist) {
                    Text("Catch-up", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Box(modifier = Modifier.fillMaxWidth().height(CATCHUP_HEIGHT)) {
                        when {
                            loading -> CircularProgressIndicator(color = PlAccent)
                            error.isNotEmpty() -> Text(error, color = muted, fontSize = 12.sp)
                            else -> Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Left: the channels that offer replay.
                                LazyColumn(
                                    modifier = Modifier.width(260.dp).fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(channels, key = { it.id }) { channel ->
                                        val on = channel.id == selectedId
                                        EpgTile(
                                            onClick = { selectedId = channel.id },
                                            selected = on,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                channel.name,
                                                color = if (on) EpgInk else white,
                                                fontSize = 12.sp,
                                                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Right: the replay slots for the chosen channel.
                                if (selected != null) {
                                    val slotCount = (selected.catchupDays * 48).coerceIn(1, REPLAY_SLOTS)
                                    LazyColumn(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(slots.take(slotCount), key = { it }) { start ->
                                            val end = start + REPLAY_SLOT_MS
                                            val label = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                                .let { f -> "${f.format(java.util.Date(start))} – ${f.format(java.util.Date(end))}" }
                                            EpgTile(
                                                onClick = {
                                                    val entry = PlaylistEntry(title = "${selected.name} · $label") {
                                                        catchUpUrl(selected.catchupTemplate, start, 30)
                                                    }
                                                    onPlay(PlaybackRequest(listOf(entry), 0))
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(label, color = white, fontSize = 12.sp)
                                                    Text("Replay", color = muted, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A portal title as a row tile, for the Recently Added list. */
private fun VodItem.asRecent(isSeries: Boolean): HomeItem = HomeItem(
    id = if (isSeries) "series:$id" else "vod:$id",
    title = name,
    thumb = poster,
    kind = if (isSeries) "series" else "vod",
    cmd = cmd
)

/** The search box in the top-right corner of Live TV: the same look as the Stalker Live TV search. */
@Composable
private fun ChannelSearchBox(text: String, onChange: (String) -> Unit, onSubmit: () -> Unit = {}) {
    Box(
        modifier = Modifier
            .width(240.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0xFF0B1220), RoundedCornerShape(50.dp))
            .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(50.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (text.isEmpty()) {
            Text("Search channels", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        BasicTextField(
            value = text,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            cursorBrush = SolidColor(Color(0xFF38BDF8)),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
