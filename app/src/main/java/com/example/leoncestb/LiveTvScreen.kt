package com.example.leoncestb

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Keeps the last loaded Live TV data across navigation and player handoffs. */
object LiveTvCache {
    var portalId: String? = null
    var token: String? = null
    var categories: List<PortalCategory> = emptyList()
    var channels: List<PortalChannel> = emptyList()
    var category: String = "all"
    var sub: String = "all"
    var channelId: String = ""
    var grid: Boolean = false
    var playingId: String = ""
    var collapsed: Boolean = false
    var audible: Boolean = true
}

@Composable
fun LiveTvScreen(
    onPlay: (PlaybackRequest) -> Unit = {},
    searchQuery: String = "",
    showSearch: Boolean = false,
    accountOverride: PortalAccount? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current

    val styleMode = LiveTvProStyle.current
    val isNocturne = styleMode == LiveTvProStyle.NOCTURNE
    val palette = LiveTvProStyle.paletteFor(styleMode)

    val storage = remember { PortalStorage(context) }
    val repository = remember { PortalRepository() }
    val authenticator = remember { PortalAuthenticator() }
    val watchStore = remember { WatchStore(context) }
    val settings = remember { AppSettings(context) }
    val player = remember { SharedPlayer.get(context) }

    val activePortal = remember(accountOverride?.id) {
        accountOverride ?: storage.getPortals().firstOrNull { it.isActive }
    }

    var localSearch by remember { mutableStateOf("") }
    var appliedSearch by remember { mutableStateOf("") }

    var categories by remember { mutableStateOf<List<PortalCategory>>(emptyList()) }
    var channels by remember { mutableStateOf<List<PortalChannel>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf(LiveTvCache.category) }
    var activeFilter by remember { mutableStateOf(LiveFilter.ALL) }
    var selectedChannel by remember { mutableStateOf(LiveTvCache.channelId) }
    var playingId by remember { mutableStateOf(LiveTvCache.playingId) }
    var previewAudible by remember { mutableStateOf(LiveTvCache.audible) }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var retryCount by remember { mutableIntStateOf(0) }
    var sessionToken by remember { mutableStateOf<String?>(null) }

    var favVersion by remember { mutableIntStateOf(0) }
    var recentVersion by remember { mutableIntStateOf(0) }

    // Single-player 0ms fullscreen & instant OSD state.
    var isFullscreen by remember(styleMode) { mutableStateOf(isNocturne) }
    var drawerOpen by remember(styleMode) { mutableStateOf(isNocturne) }
    var osdVisible by remember(styleMode) { mutableStateOf(isNocturne) }
    var osdInteraction by remember { mutableIntStateOf(0) }
    var replayChannel by remember { mutableStateOf<PortalChannel?>(null) }

    // Live playback & EPG state.
    var videoReady by remember { mutableStateOf(false) }
    var videoLoading by remember { mutableStateOf(false) }
    var videoError by remember { mutableStateOf("") }
    var tunedGuide by remember { mutableStateOf<NowNext?>(null) }
    var guideLoading by remember { mutableStateOf(false) }
    val epgMap = remember(activePortal?.id) { mutableStateMapOf<String, NowNext>() }

    // Keep state in cache so reopening Live TV or returning from Player Tools is instant.
    LaunchedEffect(playingId, selectedCategory, selectedChannel, previewAudible) {
        LiveTvCache.playingId = playingId
        LiveTvCache.category = selectedCategory
        LiveTvCache.channelId = selectedChannel
        LiveTvCache.audible = previewAudible
    }

    LaunchedEffect(previewAudible) {
        SharedPlayer.muted = !previewAudible
        SharedPlayer.applyVolume()
    }

    // Unified fast loader: Stalker, Xtream Codes, and M3U.
    LaunchedEffect(activePortal?.id, retryCount) {
        if (
            retryCount == 0 &&
            activePortal != null &&
            LiveTvCache.portalId == activePortal.id &&
            LiveTvCache.channels.isNotEmpty()
        ) {
            categories = LiveTvCache.categories
            channels = LiveTvCache.channels
            sessionToken = LiveTvCache.token
            loading = false
            return@LaunchedEffect
        }

        loading = true
        error = ""
        categories = emptyList()
        channels = emptyList()
        sessionToken = null

        if (activePortal == null) {
            error = "No active portal. Select or add an account in Accounts."
            loading = false
            return@LaunchedEffect
        }

        // Instant disk cache hydration before network refresh.
        ChannelCache.read(context, activePortal.id)?.let { saved ->
            if (saved.second.isNotEmpty()) {
                categories = saved.first
                channels = saved.second
                if (activePortal.type == AccountType.XTREAM) sessionToken = "xtream"
                if (activePortal.type == AccountType.M3U) sessionToken = "m3u"
                loading = false
            }
        }

        try {
            when (activePortal.type) {
                AccountType.M3U -> {
                    val chans = withContext(Dispatchers.IO) { PlaylistSource.allLiveChannels(activePortal) }
                    val cats = chans.map { it.categoryId }.distinct().map { PortalCategory(it, it) }
                    categories = cats
                    channels = chans
                    sessionToken = "m3u"
                    ChannelCache.write(context, activePortal.id, cats, chans)
                    LiveTvCache.portalId = activePortal.id
                    LiveTvCache.token = "m3u"
                    LiveTvCache.categories = cats
                    LiveTvCache.channels = chans
                }

                AccountType.XTREAM -> {
                    val result = withContext(Dispatchers.IO) {
                        val cats = PlaylistSource.categories(activePortal, "live")
                            .map { PortalCategory(it.id, it.title) }
                        val chans = PlaylistSource.allLiveChannels(activePortal)
                        cats to chans
                    }
                    categories = result.first
                    channels = result.second
                    sessionToken = "xtream"
                    ChannelCache.write(context, activePortal.id, result.first, result.second)
                    LiveTvCache.portalId = activePortal.id
                    LiveTvCache.token = "xtream"
                    LiveTvCache.categories = result.first
                    LiveTvCache.channels = result.second
                }

                else -> {
                    val result = withContext(Dispatchers.IO) {
                        val auth = authenticator.handshake(activePortal)
                        if (!auth.success || auth.token.isNullOrBlank()) {
                            throw Exception(auth.message)
                        }
                        val token = auth.token
                        runCatching { repository.getProfile(activePortal, token) }
                        val categoryResult = repository.getLiveCategories(activePortal, token)
                        val channelResult = repository.getLiveChannels(activePortal, token)
                        if (!categoryResult.success) throw Exception(categoryResult.message)
                        if (!channelResult.success) throw Exception(channelResult.message)
                        Triple(token, categoryResult.data, channelResult.data)
                    }
                    sessionToken = result.first
                    categories = result.second
                    channels = result.third
                    ChannelCache.write(context, activePortal.id, result.second, result.third)
                    LiveTvCache.portalId = activePortal.id
                    LiveTvCache.token = result.first
                    LiveTvCache.categories = result.second
                    LiveTvCache.channels = result.third
                }
            }
        } catch (e: Exception) {
            if (channels.isEmpty()) {
                error = e.message ?: "Unable to load Live TV"
            }
        }
        loading = false
    }

    // Favourites, Recent, and Catch-Up sets.
    val favIds = remember(favVersion, activePortal?.id) {
        watchStore.favourites()
            .filter { it.kind == "live" }
            .map { it.id }
            .toSet()
    }
    val recentIds = remember(recentVersion, activePortal?.id) {
        watchStore.recent()
            .filter { it.kind == "live" }
            .map { it.id }
    }
    val recentOrderMap = remember(recentIds) {
        recentIds.withIndex().associate { it.value to it.index }
    }

    val effectiveQuery = if (searchQuery.isNotBlank()) searchQuery.trim() else appliedSearch.trim()

    val baseFilteredChannels = remember(channels, activeFilter, favIds, recentOrderMap) {
        when (activeFilter) {
            LiveFilter.ALL -> channels
            LiveFilter.FAVOURITES -> channels.filter { it.id in favIds }
            LiveFilter.RECENT -> channels
                .filter { it.id in recentOrderMap }
                .sortedBy { recentOrderMap[it.id] ?: Int.MAX_VALUE }
            LiveFilter.CATCHUP -> channels.filter { it.catchupDays > 0 }
        }
    }

    val categoryCounts = remember(baseFilteredChannels) {
        baseFilteredChannels.groupingBy { it.categoryId }.eachCount()
    }

    val filterCounts = remember(channels, favIds, recentOrderMap) {
        mapOf(
            LiveFilter.ALL to channels.size,
            LiveFilter.FAVOURITES to channels.count { it.id in favIds },
            LiveFilter.RECENT to channels.count { it.id in recentOrderMap },
            LiveFilter.CATCHUP to channels.count { it.catchupDays > 0 }
        )
    }

    // Reset category to "all" if current category has 0 channels under a newly chosen filter pill.
    LaunchedEffect(activeFilter, baseFilteredChannels) {
        if (selectedCategory != "all" && baseFilteredChannels.none { it.categoryId == selectedCategory }) {
            selectedCategory = "all"
        }
    }

    val filteredChannels = remember(channels, baseFilteredChannels, selectedCategory, effectiveQuery) {
        if (effectiveQuery.isNotBlank()) {
            channels.filter { it.name.contains(effectiveQuery, ignoreCase = true) }
        } else if (selectedCategory == "all") {
            baseFilteredChannels
        } else {
            baseFilteredChannels.filter { it.categoryId == selectedCategory }
        }
    }

    // Auto-select first visible channel & auto-tune on arrival (or restore SharedPlayer stream with 0ms).
    LaunchedEffect(channels, filteredChannels) {
        if (channels.isNotEmpty()) {
            if (SharedPlayer.hasMedia && channels.any { it.id == SharedPlayer.currentKey }) {
                playingId = SharedPlayer.currentKey
                if (selectedChannel.isBlank()) selectedChannel = SharedPlayer.currentKey
            } else if (playingId.isBlank() || channels.none { it.id == playingId }) {
                val initial = recentIds.firstNotNullOfOrNull { id -> channels.firstOrNull { it.id == id } }
                    ?: filteredChannels.firstOrNull()
                    ?: channels.firstOrNull()
                if (initial != null) {
                    playingId = initial.id
                    selectedChannel = initial.id
                }
            }
        }
        if (filteredChannels.isNotEmpty() && filteredChannels.none { it.id == selectedChannel }) {
            selectedChannel = filteredChannels.first().id
        }
    }

    val tunedChannel = channels.firstOrNull { it.id == playingId }

    // Single SharedPlayer listener for 0ms video state without teardown.
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    player.seekToDefaultPosition()
                    player.prepare()
                    player.playWhenReady = true
                }
                videoReady = playbackState == Player.STATE_READY
                videoLoading = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                videoError = playbackErrorDetails(error)
                videoLoading = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            if (!SharedPlayer.handoffToFullscreen) {
                player.playWhenReady = false
            }
        }
    }

    // Tune stream into SharedPlayer whenever playingId changes (reuses already-active stream with 0ms!).
    LaunchedEffect(tunedChannel?.id, sessionToken, activePortal?.id) {
        val ch = tunedChannel
        val p = activePortal
        val tok = sessionToken
        if (ch == null || p == null || tok == null) return@LaunchedEffect

        if (SharedPlayer.currentKey == ch.id && SharedPlayer.hasMedia) {
            videoReady = player.playbackState == Player.STATE_READY
            videoLoading = false
            videoError = ""
            SharedPlayer.muted = !previewAudible
            SharedPlayer.applyVolume()
            player.playWhenReady = true
            return@LaunchedEffect
        }

        player.stop()
        videoReady = false
        videoLoading = true
        videoError = ""

        val key = "${p.id}:${ch.id}"
        val url = PreviewCache.link(key) ?: try {
            val fresh = withContext(Dispatchers.IO) { repository.streamFor(p, tok, ch.command, ch.id) }
            PreviewCache.putLink(key, fresh)
            fresh
        } catch (e: Exception) {
            videoError = "Link error: ${e.message}"
            videoLoading = false
            return@LaunchedEffect
        }

        SharedPlayer.setHeaders(SharedPlayer.headersFor(p, tok))
        SharedPlayer.currentKey = ch.id
        SharedPlayer.hasMedia = true
        SharedPlayer.lastUrl = url
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    // Priority Now/Next/Later EPG fetch for the tuned channel.
    LaunchedEffect(tunedChannel?.id, sessionToken, activePortal?.id) {
        val ch = tunedChannel
        val p = activePortal
        val tok = sessionToken
        if (ch == null || p == null || tok == null) {
            tunedGuide = null
            guideLoading = false
            return@LaunchedEffect
        }
        if (p.type == AccountType.M3U) {
            tunedGuide = NowNext(null, null, emptyList())
            guideLoading = false
            return@LaunchedEffect
        }
        val key = "${p.id}:${ch.id}"
        val cached = PreviewCache.guide(key)
        if (cached != null) {
            epgMap[key] = cached
            tunedGuide = cached
            guideLoading = false
            return@LaunchedEffect
        }
        tunedGuide = null
        guideLoading = true
        val fetched = try {
            withContext(Dispatchers.IO) { fetchNowNext(repository, p, tok, ch.id) }
                .also { PreviewCache.putGuide(key, it) }
        } catch (_: Exception) {
            NowNext(null, null, emptyList())
        }
        epgMap[key] = fetched
        tunedGuide = fetched
        guideLoading = false
    }

    // Gentle inline EPG prefetch for the visible channel list so rows show NOW title + progress bar.
    val prefetchIds = remember(filteredChannels, selectedChannel) {
        val around = filteredChannels.indexOfFirst { it.id == selectedChannel }.coerceAtLeast(0)
        val start = (around - 2).coerceAtLeast(0)
        val slice = filteredChannels.drop(start).take(12)
        (listOfNotNull(filteredChannels.firstOrNull { it.id == selectedChannel }) + slice)
            .distinctBy { it.id }
            .map { it.id }
    }
    LaunchedEffect(prefetchIds, sessionToken, activePortal?.id) {
        val p = activePortal ?: return@LaunchedEffect
        val tok = sessionToken ?: return@LaunchedEffect
        if (p.type == AccountType.M3U) return@LaunchedEffect
        delay(220)
        for (id in prefetchIds) {
            val key = "${p.id}:$id"
            val cached = PreviewCache.guide(key)
            if (cached != null) {
                if (epgMap[key] == null) epgMap[key] = cached
                continue
            }
            val loaded = runCatching {
                withContext(Dispatchers.IO) { fetchNowNext(repository, p, tok, id) }
            }.getOrNull()
            if (loaded != null) {
                PreviewCache.putGuide(key, loaded)
                epgMap[key] = loaded
            }
            delay(80)
        }
    }

    // Auto-hide bottom OSD bar in clean fullscreen when drawer is closed.
    LaunchedEffect(osdVisible, drawerOpen, osdInteraction, isFullscreen) {
        if (isFullscreen && osdVisible && !drawerOpen && settings.autoHideControls) {
            delay(4500)
            osdVisible = false
        }
    }

    fun toggleFavFor(ch: PortalChannel?) {
        val target = ch ?: return
        watchStore.toggleFavourite(liveRecord(target).copy(accountId = activeAccountId(context)))
        favVersion++
    }

    fun tuneOrToggleFullscreen(ch: PortalChannel) {
        selectedChannel = ch.id
        if (playingId == ch.id) {
            if (isNocturne) {
                drawerOpen = false
                osdVisible = false
            } else if (!isFullscreen) {
                isFullscreen = true
                drawerOpen = false
                osdVisible = true
                osdInteraction++
            } else {
                drawerOpen = false
                osdVisible = false
            }
        } else {
            playingId = ch.id
            previewAudible = true
            watchStore.addRecent(liveRecord(ch).copy(accountId = activeAccountId(context)))
            recentVersion++
            if (isFullscreen && !drawerOpen) {
                osdVisible = true
                osdInteraction++
            }
        }
    }

    fun zapRelative(delta: Int) {
        val list = filteredChannels.ifEmpty { channels }
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == playingId }.let { if (it < 0) 0 else it }
        val next = list[(idx + delta + list.size) % list.size]
        selectedChannel = next.id
        playingId = next.id
        previewAudible = true
        watchStore.addRecent(liveRecord(next).copy(accountId = activeAccountId(context)))
        recentVersion++
        osdVisible = true
        osdInteraction++
    }

    fun launchFullPlayerTools(ch: PortalChannel) {
        val p = activePortal ?: return
        val tok = sessionToken ?: return
        val list = filteredChannels.ifEmpty { channels }
        val start = list.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
        val entries = list.map { item ->
            PlaylistEntry(
                item.name,
                record = liveRecord(item),
                group = categories.firstOrNull { it.id == item.categoryId }?.title.orEmpty(),
                guide = {
                    withContext(Dispatchers.IO) { fetchNowNext(repository, p, tok, item.id) }
                }
            ) {
                withContext(Dispatchers.IO) { repository.streamFor(p, tok, item.command, item.id) }
            }
        }
        SharedPlayer.handoffToFullscreen = true
        onPlay(PlaybackRequest(entries, start))
    }

    fun launchReplaySlot(ch: PortalChannel, startMs: Long, label: String) {
        if (ch.catchupTemplate.isBlank()) return
        val url = catchUpUrl(ch.catchupTemplate, startMs, 30)
        val entry = PlaylistEntry(
            title = "${ch.name} · $label",
            group = categories.firstOrNull { it.id == ch.categoryId }?.title.orEmpty()
        ) { url }
        replayChannel = null
        onPlay(PlaybackRequest(listOf(entry), 0))
    }

    // Unified Back handling across overlays, fullscreen, and split-stage.
    BackHandler(enabled = replayChannel != null || drawerOpen || osdVisible || (isFullscreen && !isNocturne) || onBack != null) {
        when {
            replayChannel != null -> replayChannel = null
            drawerOpen -> drawerOpen = false
            osdVisible -> osdVisible = false
            isFullscreen && !isNocturne -> isFullscreen = false
            else -> onBack?.invoke()
        }
    }

    // Track root & 16:9 stage coordinates so the single PlayerView transitions with 0ms re-buffering.
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var stageBounds by remember { mutableStateOf<Rect?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                if (!isFullscreen || drawerOpen || replayChannel != null) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft, Key.Menu -> {
                        drawerOpen = true
                        osdVisible = true
                        osdInteraction++
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        osdVisible = !osdVisible
                        if (osdVisible) osdInteraction++
                        true
                    }
                    Key.DirectionUp, Key.ChannelUp -> {
                        if (!osdVisible) {
                            zapRelative(-1)
                            true
                        } else false
                    }
                    Key.DirectionDown, Key.ChannelDown -> {
                        if (!osdVisible) {
                            zapRelative(1)
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        // LAYER 1: Persistent single PlayerView (never unmounted between stage and fullscreen -> 0ms re-buffering).
        val stageRect = stageBounds
        val playerModifier = when {
            isFullscreen || isNocturne -> Modifier.fillMaxSize()
            stageRect != null && stageRect.width > 4f && stageRect.height > 4f -> {
                val relX = (stageRect.left - rootOrigin.x).roundToInt()
                val relY = (stageRect.top - rootOrigin.y).roundToInt()
                val wDp = with(density) { stageRect.width.toDp() }
                val hDp = with(density) { stageRect.height.toDp() }
                Modifier
                    .offset { IntOffset(relX, relY) }
                    .size(wDp, hDp)
            }
            else -> Modifier.size(1.dp).alpha(0f)
        }

        if (tunedChannel != null && sessionToken != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = if (isFullscreen || isNocturne) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                        this.player = player
                    }
                },
                update = { view ->
                    if (view.player !== player) view.player = player
                    view.resizeMode = if (isFullscreen || isNocturne) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                modifier = playerModifier
            )
        }

        // LAYER 2: Active Pro Interface Chrome
        if (isFullscreen || isNocturne) {
            // Tap anywhere on clean fullscreen to toggle OSD.
            if (!drawerOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            osdVisible = !osdVisible
                            if (osdVisible) osdInteraction++
                        }
                )
            }

            // Fullscreen channel artwork fallback while tuning/buffering or error.
            if (tunedChannel != null && (!videoReady || videoError.isNotEmpty())) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteThumb(
                        url = tunedChannel.logo,
                        fallback = tunedChannel.name,
                        modifier = Modifier.size(220.dp, 130.dp).clip(RoundedCornerShape(16.dp))
                    )
                    if (videoLoading) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
            }

            LiveTvInstantOsdLayer(
                palette = palette,
                isNocturne = isNocturne,
                portal = activePortal,
                categories = categories,
                categoryCounts = categoryCounts,
                selectedCategory = selectedCategory,
                activeFilter = activeFilter,
                filterCounts = filterCounts,
                searchText = localSearch,
                onSearchChange = {
                    localSearch = it
                    if (it.isBlank()) appliedSearch = ""
                },
                onSearchSubmit = { appliedSearch = localSearch.trim() },
                channels = filteredChannels,
                tunedChannel = tunedChannel,
                focusedChannelId = selectedChannel,
                epgMap = epgMap,
                tunedGuide = tunedGuide,
                guideLoading = guideLoading,
                favIds = favIds,
                loading = loading,
                error = error,
                drawerOpen = drawerOpen,
                osdVisible = osdVisible,
                onSelectFilter = { activeFilter = it },
                onSelectCategory = { catId ->
                    selectedCategory = catId
                    CategoryUsage.bump(context, activePortal?.id.orEmpty(), catId)
                },
                onFocusChannel = { ch -> selectedChannel = ch.id },
                onActivateChannel = { ch -> tuneOrToggleFullscreen(ch) },
                onToggleDrawer = { open ->
                    drawerOpen = open
                    if (open) osdVisible = true
                    osdInteraction++
                },
                onHideOsd = { osdVisible = false },
                onToggleFavourite = { toggleFavFor(tunedChannel) },
                onOpenReplay = { ch -> replayChannel = ch },
                onOpenTools = { tunedChannel?.let { launchFullPlayerTools(it) } },
                onExitFullscreenOrLive = {
                    if (isNocturne) {
                        onBack?.invoke()
                    } else {
                        drawerOpen = false
                        osdVisible = false
                        isFullscreen = false
                    }
                },
                onRetry = { retryCount++ },
                onBumpInteraction = { osdInteraction++ }
            )

            if (videoError.isNotEmpty() && !drawerOpen) {
                StreamUnavailableCard(
                    details = videoError,
                    onExit = { videoError = "" },
                    onSwitch = { zapRelative(1) },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(460.dp)
                )
            }
        } else {
            // AURUM CINE-GLASS: Cinema Split-Stage Browser
            val wideLayout = maxWidth >= 700.dp
            val stageMaxHeight = (maxHeight - 84.dp) * 0.54f
            val groupFocus = remember { FocusRequester() }
            val firstChannelFocus = remember { FocusRequester() }
            val stageFullscreenFocus = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                delay(180)
                runCatching { firstChannelFocus.requestFocus() }
            }

            val categoryTitle = categories.firstOrNull { it.id == selectedCategory }?.title ?: "All Channels"

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 0.dp, vertical = 0.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // TOP BAR: Back + Portal Name + Filter Pills (All, Favourites, Recent, Catch-Up) + Search
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onBack != null) {
                        ProIconButton(label = "‹", palette = palette, onClick = onBack)
                    }

                    Column(modifier = Modifier.width(if (wideLayout) 170.dp else 120.dp)) {
                        Text(
                            activePortal?.name ?: "Live TV",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            AccountType.label(activePortal?.type ?: AccountType.STALKER).uppercase(),
                            color = palette.accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }

                    // Top Filter Pills (replacing cramped bottom scroll rows)
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(LiveFilter.entries) { filter ->
                            val count = filterCounts[filter] ?: 0
                            val pillLabel = when (filter) {
                                LiveFilter.ALL -> "All ($count)"
                                LiveFilter.FAVOURITES -> "★ Favourites ($count)"
                                LiveFilter.RECENT -> "◷ Recent ($count)"
                                LiveFilter.CATCHUP -> "↺ Catch-Up ($count)"
                            }
                            ProPillButton(
                                text = pillLabel,
                                palette = palette,
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter }
                            )
                        }
                    }

                    if (showSearch || onBack != null) {
                        AurumSearchPill(
                            text = localSearch,
                            palette = palette,
                            onChange = {
                                localSearch = it
                                if (it.isBlank()) appliedSearch = ""
                            },
                            onSubmit = {
                                appliedSearch = localSearch.trim()
                                focusManager.clearFocus()
                            },
                            onClear = {
                                localSearch = ""
                                appliedSearch = ""
                            }
                        )
                    }
                }

                // SPLIT-STAGE 3-COLUMN BODY
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // COLUMN 1: Full-width readable categories (210dp)
                    val totalCount = categoryCounts.values.sum()
                    Column(
                        modifier = Modifier
                            .width(if (wideLayout) 210.dp else 150.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.glass, RoundedCornerShape(16.dp))
                            .border(1.dp, palette.borderHairline, RoundedCornerShape(16.dp))
                            .padding(10.dp)
                            .focusGroup()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "CATEGORIES",
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                "${categories.size}",
                                color = palette.textMuted,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "all") {
                                ProCategoryRow(
                                    title = "All Channels",
                                    count = totalCount,
                                    selected = selectedCategory == "all",
                                    palette = palette,
                                    focusRequester = if (selectedCategory == "all") groupFocus else null,
                                    rightFocus = firstChannelFocus,
                                    onClick = { selectedCategory = "all" }
                                )
                            }
                            items(categories, key = { it.id }) { cat ->
                                ProCategoryRow(
                                    title = cat.title,
                                    count = categoryCounts[cat.id] ?: 0,
                                    selected = selectedCategory == cat.id,
                                    palette = palette,
                                    focusRequester = if (selectedCategory == cat.id) groupFocus else null,
                                    rightFocus = firstChannelFocus,
                                    onClick = {
                                        selectedCategory = cat.id
                                        CategoryUsage.bump(context, activePortal?.id.orEmpty(), cat.id)
                                    }
                                )
                            }
                        }
                    }

                    // COLUMN 2: Channel rows with inline NOW title + Champagne Gold progress bar + ↺ Replay
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.glass.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            .border(1.dp, palette.borderHairline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(10.dp)
                            .focusGroup()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (effectiveQuery.isNotBlank()) "RESULTS · \"${effectiveQuery.uppercase()}\""
                                else categoryTitle.uppercase(),
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${filteredChannels.size} channels",
                                color = palette.textMuted,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))

                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            when {
                                loading && filteredChannels.isEmpty() -> CircularProgressIndicator(
                                    color = palette.accent,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                error.isNotEmpty() && filteredChannels.isEmpty() -> Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(error, color = palette.textPrimary, fontSize = 12.sp)
                                    ProPillButton(text = "Retry", palette = palette, selected = true) { retryCount++ }
                                }
                                filteredChannels.isEmpty() -> Text(
                                    "No channels match this filter.",
                                    color = palette.textMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                else -> {
                                    val listState = rememberLazyListState()
                                    val listScope = rememberCoroutineScope()
                                    val restoreId = remember(filteredChannels, selectedChannel) {
                                        filteredChannels.firstOrNull { it.id == selectedChannel }?.id
                                            ?: filteredChannels.firstOrNull()?.id.orEmpty()
                                    }

                                    LazyColumn(
                                        state = listState,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(filteredChannels, key = { _, ch -> ch.id }) { index, ch ->
                                            val epgKey = "${activePortal?.id.orEmpty()}:${ch.id}"
                                            ProChannelRow(
                                                channel = ch,
                                                isM3u = activePortal?.type == AccountType.M3U,
                                                now = epgMap[epgKey]?.now,
                                                tuned = ch.id == playingId,
                                                selected = ch.id == selectedChannel,
                                                isFavourite = ch.id in favIds,
                                                palette = palette,
                                                compact = false,
                                                focusRequester = if (ch.id == restoreId) firstChannelFocus else null,
                                                leftFocus = groupFocus,
                                                rightFocus = stageFullscreenFocus,
                                                onFocus = { selectedChannel = ch.id },
                                                onClick = {
                                                    listScope.launch { listState.animateScrollToItem((index - 1).coerceAtLeast(0)) }
                                                    tuneOrToggleFullscreen(ch)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // COLUMN 3: Clean 16:9 Stage + Unified Now / Next / Later Card (zero duplicated metadata)
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Clean 16:9 Stage Slot (transparent when video is playing so Layer 1 PlayerView shines through!)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .heightIn(max = stageMaxHeight)
                                .onGloballyPositioned { coords -> stageBounds = coords.boundsInRoot() }
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (videoReady && tunedChannel != null && videoError.isEmpty()) Color.Transparent
                                    else palette.glass,
                                    RoundedCornerShape(14.dp)
                                )
                                .border(1.dp, palette.borderHairline, RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (tunedChannel != null) {
                                        isFullscreen = true
                                        drawerOpen = false
                                        osdVisible = true
                                        osdInteraction++
                                    }
                                }
                        ) {
                            if (tunedChannel == null) {
                                Text(
                                    "Select a channel to watch",
                                    color = palette.textMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            } else if (!videoReady || videoError.isNotEmpty()) {
                                RemoteThumb(
                                    url = tunedChannel.logo,
                                    fallback = tunedChannel.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            if (videoLoading) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }

                            if (tunedChannel != null) {
                                // Minimal top-left LIVE + channel number pill
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xB8050507))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.liveBadge)
                                    )
                                    Text("LIVE", color = palette.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                    if (tunedChannel.number.isNotBlank()) {
                                        Text("CH ${tunedChannel.number}", color = palette.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Minimal top-right stage actions (Mute, Fav, Instant 0ms Fullscreen)
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProIconButton(
                                        label = if (previewAudible) "🔊" else "🔇",
                                        palette = palette,
                                        onClick = { previewAudible = !previewAudible }
                                    )
                                    ProIconButton(
                                        label = if (tunedChannel.id in favIds) "★" else "☆",
                                        palette = palette,
                                        highlighted = tunedChannel.id in favIds,
                                        onClick = { toggleFavFor(tunedChannel) }
                                    )
                                    ProIconButton(
                                        label = "⛶",
                                        palette = palette,
                                        modifier = Modifier.focusRequester(stageFullscreenFocus),
                                        onClick = {
                                            isFullscreen = true
                                            drawerOpen = false
                                            osdVisible = true
                                            osdInteraction++
                                        }
                                    )
                                }
                            }

                            if (videoError.isNotEmpty()) {
                                StreamUnavailableCard(
                                    details = videoError,
                                    onExit = { videoError = "" },
                                    onSwitch = { zapRelative(1) },
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(12.dp)
                                )
                            }
                        }

                        // Unified Now / Next / Later Card (zero duplicated metadata!)
                        UnifiedGuideCard(
                            channel = tunedChannel,
                            portal = activePortal,
                            categoryTitle = categories.firstOrNull { it.id == tunedChannel?.categoryId }?.title.orEmpty(),
                            guide = tunedGuide,
                            guideLoading = guideLoading,
                            palette = palette,
                            leftFocus = firstChannelFocus,
                            onOpenReplay = { ch -> replayChannel = ch },
                            onOpenTools = { tunedChannel?.let { launchFullPlayerTools(it) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }

        // Catch-Up Replay Slots Modal (when user clicks ↺ Replay on a catch-up channel)
        replayChannel?.let { ch ->
            CatchUpReplayDialog(
                channel = ch,
                palette = palette,
                onPlayReplay = { startMs, label -> launchReplaySlot(ch, startMs, label) },
                onDismiss = { replayChannel = null }
            )
        }
    }
}

@Composable
private fun AurumSearchPill(
    text: String,
    palette: LiveTvPalette,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50.dp)
    Row(
        modifier = Modifier
            .width(210.dp)
            .height(34.dp)
            .clip(shape)
            .background(palette.glass, shape)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) palette.focusRing else palette.borderHairline,
                shape = shape
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("⌕", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) {
                Text("Search channels", color = palette.textMuted, fontSize = 11.sp, maxLines = 1)
            }
            BasicTextField(
                value = text,
                onValueChange = onChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 12.sp),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (text.isNotEmpty()) {
            Text(
                "✕",
                color = palette.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.clickable { onClear() }
            )
        }
    }
}

/**
 * Unified Now / Next / Later card below the 16:9 Stage with zero duplicated metadata.
 */
@Composable
private fun UnifiedGuideCard(
    channel: PortalChannel?,
    portal: PortalAccount?,
    categoryTitle: String,
    guide: NowNext?,
    guideLoading: Boolean,
    palette: LiveTvPalette,
    leftFocus: FocusRequester,
    onOpenReplay: (PortalChannel) -> Unit,
    onOpenTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) {
        while (true) {
            nowSec = System.currentTimeMillis() / 1000
            delay(30_000)
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.glass, shape)
            .border(1.dp, palette.borderHairline, shape)
            .padding(14.dp)
            .focusProperties { left = leftFocus }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    event.key == Key.DirectionDown && scroll.value < scroll.maxValue -> {
                        scope.launch { scroll.animateScrollTo((scroll.value + 80).coerceAtMost(scroll.maxValue)) }
                        true
                    }
                    event.key == Key.DirectionUp && scroll.value > 0 -> {
                        scope.launch { scroll.animateScrollTo((scroll.value - 80).coerceAtLeast(0)) }
                        true
                    }
                    else -> false
                }
            }
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Single clean metadata header (channel name, category, replay badge, server health, player tools)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    channel?.name ?: "No channel selected",
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    categoryTitle.takeIf { it.isNotBlank() },
                    portal?.let { AccountType.label(it.type) }
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, color = palette.textMuted, fontSize = 11.sp, maxLines = 1)
                }
            }

            if (channel != null && channel.catchupDays > 0 && channel.catchupTemplate.isNotEmpty()) {
                ProPillButton(
                    text = "↺ Replay ${channel.catchupDays}d",
                    palette = palette,
                    selected = false,
                    onClick = { onOpenReplay(channel) }
                )
            }

            if (channel != null) {
                ProIconButton(
                    label = "⚙",
                    palette = palette,
                    onClick = onOpenTools
                )
            }
        }

        if (channel != null) {
            ConnectionRow(onlyServer = true)
            HorizontalDivider(color = palette.borderHairline)

            val now = guide?.now
            val next = guide?.next
            val later = guide?.later ?: emptyList()

            when {
                portal?.type == AccountType.M3U -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("LIVE BROADCAST", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "Programme guide isn't included in this M3U playlist.",
                            color = palette.textMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                guideLoading && now == null -> Text(
                    "Loading programme guide…",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )

                now == null && next == null && later.isEmpty() -> Text(
                    "Programme information isn't available for this channel.",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )

                else -> {
                    if (now != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("NOW ON AIR", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                val range = previewTimeRange(now)
                                if (range.isNotEmpty()) {
                                    Text(range, color = palette.textMuted, fontSize = 11.sp)
                                }
                            }
                            Text(now.title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            if (now.endSec > now.startSec) {
                                val fraction = ((nowSec - now.startSec).toFloat() / (now.endSec - now.startSec).toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(palette.trackBg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(4.dp)
                                            .background(palette.accent)
                                    )
                                }
                            }
                            if (now.description.isNotBlank()) {
                                Text(now.description, color = palette.textMuted, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (next != null) {
                        HorizontalDivider(color = palette.borderHairline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("NEXT", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp))
                            Text(
                                if (next.startSec > 0L) "${previewClockTime(next.startSec)} · ${next.title}" else next.title,
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (later.isNotEmpty()) {
                        HorizontalDivider(color = palette.borderHairline.copy(alpha = 0.5f))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("LATER", color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            later.forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        if (p.startSec > 0L) previewClockTime(p.startSec) else "•",
                                        color = palette.accent,
                                        fontSize = 11.sp,
                                        modifier = Modifier.width(58.dp)
                                    )
                                    Text(
                                        p.title,
                                        color = palette.textMuted,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Kept for PlaylistEpgView compatibility in PlaylistScreen.kt. */
@Composable
fun CategoryItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.hasFocus }
            .background(
                if (selected || focused) Color(0xFF192F4A) else Color.Transparent,
                shape
            )
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AppTheme.focus else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("●", color = if (selected) AppTheme.accent else Color(0xFF8C9BB2), fontSize = 10.sp)
        Spacer(Modifier.width(9.dp))
        Text(
            title,
            color = if (selected || focused) Color(0xFFF5F8FF) else Color(0xFF8C9BB2),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
