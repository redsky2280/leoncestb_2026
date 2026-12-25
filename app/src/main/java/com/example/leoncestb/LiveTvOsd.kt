package com.example.leoncestb

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class LiveFilter(val label: String) {
    ALL("All"),
    FAVOURITES("Favourites"),
    RECENT("Recent"),
    CATCHUP("Catch-Up")
}

/**
 * Velvet Nocturne's Full-Bleed Ambient Overlay & Aurum's Instant 0ms Fullscreen OSD:
 * - Frosted left dual-drawer (Groups + Channels)
 * - Sleek bottom Now / Next OSD bar
 * - Zero player teardown/re-buffering when hiding or showing
 */
@Composable
internal fun LiveTvInstantOsdLayer(
    palette: LiveTvPalette,
    isNocturne: Boolean,
    portal: PortalAccount?,
    categories: List<PortalCategory>,
    categoryCounts: Map<String, Int>,
    selectedCategory: String,
    activeFilter: LiveFilter,
    filterCounts: Map<LiveFilter, Int>,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    channels: List<PortalChannel>,
    tunedChannel: PortalChannel?,
    focusedChannelId: String,
    epgMap: Map<String, NowNext>,
    tunedGuide: NowNext?,
    guideLoading: Boolean,
    favIds: Set<String>,
    loading: Boolean,
    error: String,
    drawerOpen: Boolean,
    osdVisible: Boolean,
    onSelectFilter: (LiveFilter) -> Unit,
    onSelectCategory: (String) -> Unit,
    onFocusChannel: (PortalChannel) -> Unit,
    onActivateChannel: (PortalChannel) -> Unit,
    onToggleDrawer: (Boolean) -> Unit,
    onHideOsd: () -> Unit,
    onToggleFavourite: () -> Unit,
    onOpenReplay: (PortalChannel) -> Unit,
    onOpenTools: () -> Unit,
    onExitFullscreenOrLive: () -> Unit,
    onRetry: () -> Unit,
    onBumpInteraction: () -> Unit
) {
    val drawerChannelFocus = remember { FocusRequester() }
    val drawerGroupFocus = remember { FocusRequester() }
    val osdActionFocus = remember { FocusRequester() }

    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            delay(60)
            runCatching { drawerChannelFocus.requestFocus() }
        }
    }

    LaunchedEffect(osdVisible, drawerOpen) {
        if (osdVisible && !drawerOpen) {
            delay(60)
            runCatching { osdActionFocus.requestFocus() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle ambient edge scrim when drawer or OSD is shown so glass cards pop cleanly.
        AnimatedVisibility(
            visible = drawerOpen || osdVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                if (drawerOpen) palette.background.copy(alpha = 0.78f) else Color.Transparent,
                                palette.background.copy(alpha = 0.18f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Frosted Left Dual-Drawer (Groups + Channels)
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 14.dp, bottom = if (osdVisible || drawerOpen) 128.dp else 16.dp)
        ) {
            FrostedDualDrawer(
                palette = palette,
                isNocturne = isNocturne,
                portal = portal,
                categories = categories,
                categoryCounts = categoryCounts,
                selectedCategory = selectedCategory,
                activeFilter = activeFilter,
                filterCounts = filterCounts,
                searchText = searchText,
                onSearchChange = onSearchChange,
                onSearchSubmit = onSearchSubmit,
                channels = channels,
                tunedChannelId = tunedChannel?.id.orEmpty(),
                focusedChannelId = focusedChannelId,
                epgMap = epgMap,
                favIds = favIds,
                loading = loading,
                error = error,
                groupFocus = drawerGroupFocus,
                channelFocus = drawerChannelFocus,
                onSelectFilter = {
                    onBumpInteraction()
                    onSelectFilter(it)
                },
                onSelectCategory = {
                    onBumpInteraction()
                    onSelectCategory(it)
                },
                onFocusChannel = {
                    onBumpInteraction()
                    onFocusChannel(it)
                },
                onActivateChannel = {
                    onBumpInteraction()
                    onActivateChannel(it)
                },
                onHideDrawer = { onToggleDrawer(false) },
                onExitLive = onExitFullscreenOrLive,
                onRetry = onRetry
            )
        }

        // Sleek Bottom Now / Next OSD Bar
        AnimatedVisibility(
            visible = osdVisible || drawerOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            SleekBottomOsdBar(
                palette = palette,
                isNocturne = isNocturne,
                portal = portal,
                channel = tunedChannel,
                guide = tunedGuide,
                guideLoading = guideLoading,
                isFavourite = tunedChannel?.id?.let { it in favIds } == true,
                drawerOpen = drawerOpen,
                primaryFocus = osdActionFocus,
                onToggleDrawer = {
                    onBumpInteraction()
                    onToggleDrawer(!drawerOpen)
                },
                onToggleFavourite = {
                    onBumpInteraction()
                    onToggleFavourite()
                },
                onOpenReplay = {
                    onBumpInteraction()
                    tunedChannel?.let(onOpenReplay)
                },
                onOpenTools = {
                    onBumpInteraction()
                    onOpenTools()
                },
                onHideOrExit = {
                    if (isNocturne) {
                        onToggleDrawer(false)
                        onHideOsd()
                    } else {
                        onExitFullscreenOrLive()
                    }
                }
            )
        }
    }
}

@Composable
private fun FrostedDualDrawer(
    palette: LiveTvPalette,
    isNocturne: Boolean,
    portal: PortalAccount?,
    categories: List<PortalCategory>,
    categoryCounts: Map<String, Int>,
    selectedCategory: String,
    activeFilter: LiveFilter,
    filterCounts: Map<LiveFilter, Int>,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    channels: List<PortalChannel>,
    tunedChannelId: String,
    focusedChannelId: String,
    epgMap: Map<String, NowNext>,
    favIds: Set<String>,
    loading: Boolean,
    error: String,
    groupFocus: FocusRequester,
    channelFocus: FocusRequester,
    onSelectFilter: (LiveFilter) -> Unit,
    onSelectCategory: (String) -> Unit,
    onFocusChannel: (PortalChannel) -> Unit,
    onActivateChannel: (PortalChannel) -> Unit,
    onHideDrawer: () -> Unit,
    onExitLive: () -> Unit,
    onRetry: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .width(500.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(palette.frostedGlass, shape)
            .border(1.dp, palette.borderHairline, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Drawer Header: Back/Exit + Portal + Source Badge + Hide Drawer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProIconButton(
                label = "‹",
                palette = palette,
                onClick = onExitLive,
                modifier = Modifier.size(32.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    portal?.name ?: "Live TV",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${AccountType.label(portal?.type ?: AccountType.STALKER)} · ${channels.size} channels",
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            ProPillButton(
                text = if (isNocturne) "Fullscreen" else "Hide OSD",
                palette = palette,
                selected = false,
                onClick = onHideDrawer
            )
        }

        // Filter Pills + Compact Search
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(LiveFilter.entries) { filter ->
                    val count = filterCounts[filter] ?: 0
                    val label = when (filter) {
                        LiveFilter.FAVOURITES -> "★ $count"
                        LiveFilter.CATCHUP -> "↺ $count"
                        else -> "${filter.label} ($count)"
                    }
                    ProPillButton(
                        text = label,
                        palette = palette,
                        selected = activeFilter == filter,
                        onClick = { onSelectFilter(filter) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(136.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(palette.background.copy(alpha = 0.7f), RoundedCornerShape(50.dp))
                    .border(1.dp, palette.borderHairline, RoundedCornerShape(50.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchText.isEmpty()) {
                    Text("Search…", color = palette.textMuted, fontSize = 11.sp)
                }
                BasicTextField(
                    value = searchText,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        onSearchSubmit()
                        focusManager.clearFocus()
                    }),
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 11.sp),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Dual Pane: Left Groups (172dp) + Right Channels (weight 1f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Drawer Column: Groups
            val totalCount = categoryCounts.values.sum()
            LazyColumn(
                modifier = Modifier
                    .width(168.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.background.copy(alpha = 0.45f))
                    .padding(6.dp)
                    .focusGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "all") {
                    ProCategoryRow(
                        title = "All Channels",
                        count = totalCount,
                        selected = selectedCategory == "all",
                        palette = palette,
                        focusRequester = if (selectedCategory == "all") groupFocus else null,
                        rightFocus = channelFocus,
                        onClick = { onSelectCategory("all") }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    ProCategoryRow(
                        title = cat.title,
                        count = categoryCounts[cat.id] ?: 0,
                        selected = selectedCategory == cat.id,
                        palette = palette,
                        focusRequester = if (selectedCategory == cat.id) groupFocus else null,
                        rightFocus = channelFocus,
                        onClick = { onSelectCategory(cat.id) }
                    )
                }
            }

            // Right Drawer Column: Channels
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.background.copy(alpha = 0.45f))
                    .padding(6.dp)
            ) {
                when {
                    loading && channels.isEmpty() -> CircularProgressIndicator(
                        color = palette.accent,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    error.isNotEmpty() && channels.isEmpty() -> Column(
                        modifier = Modifier.align(Alignment.Center).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(error, color = palette.textPrimary, fontSize = 11.sp)
                        ProPillButton(text = "Retry", palette = palette, selected = true, onClick = onRetry)
                    }
                    channels.isEmpty() -> Text(
                        "No channels match this view.",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    else -> {
                        val listState = rememberLazyListState()
                        val scope = rememberCoroutineScope()
                        val restoreId = remember(channels, tunedChannelId, focusedChannelId) {
                            channels.firstOrNull { it.id == tunedChannelId }?.id
                                ?: channels.firstOrNull { it.id == focusedChannelId }?.id
                                ?: channels.firstOrNull()?.id.orEmpty()
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().focusGroup(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            itemsIndexed(channels, key = { _, ch -> ch.id }) { index, ch ->
                                val epgKey = "${portal?.id.orEmpty()}:${ch.id}"
                                ProChannelRow(
                                    channel = ch,
                                    isM3u = portal?.type == AccountType.M3U,
                                    now = epgMap[epgKey]?.now,
                                    tuned = ch.id == tunedChannelId,
                                    selected = ch.id == focusedChannelId,
                                    isFavourite = ch.id in favIds,
                                    palette = palette,
                                    compact = true,
                                    focusRequester = if (ch.id == restoreId) channelFocus else null,
                                    leftFocus = groupFocus,
                                    onFocus = {
                                        onFocusChannel(ch)
                                        scope.launch { listState.animateScrollToItem((index - 1).coerceAtLeast(0)) }
                                    },
                                    onClick = { onActivateChannel(ch) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleekBottomOsdBar(
    palette: LiveTvPalette,
    isNocturne: Boolean,
    portal: PortalAccount?,
    channel: PortalChannel?,
    guide: NowNext?,
    guideLoading: Boolean,
    isFavourite: Boolean,
    drawerOpen: Boolean,
    primaryFocus: FocusRequester,
    onToggleDrawer: () -> Unit,
    onToggleFavourite: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenTools: () -> Unit,
    onHideOrExit: () -> Unit
) {
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) {
        while (true) {
            nowSec = System.currentTimeMillis() / 1000
            delay(30_000)
        }
    }

    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.frostedGlass, shape)
            .border(1.dp, palette.borderHairline, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: Channel Identity
        Row(
            modifier = Modifier.width(235.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RemoteThumb(
                url = channel?.logo.orEmpty(),
                fallback = channel?.name ?: "TV",
                modifier = Modifier
                    .width(58.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.liveBadge)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text("LIVE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    if (!channel?.number.isNullOrBlank()) {
                        Text("CH ${channel?.number}", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    if ((channel?.catchupDays ?: 0) > 0) {
                        ReplayBadge(days = channel!!.catchupDays, palette = palette)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    channel?.name ?: "Select a channel",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Center: Sleek NOW / NEXT EPG Progress
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val now = guide?.now
            val next = guide?.next
            when {
                channel == null -> Text("Choose a channel from the drawer to begin watching.", color = palette.textMuted, fontSize = 11.sp)
                portal?.type == AccountType.M3U -> {
                    Text("LIVE BROADCAST", color = palette.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(
                        channel.categoryId.ifBlank { "M3U Live Stream" } + " · Programme guide not provided",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                guideLoading && now == null -> Text("Loading Now / Next guide…", color = palette.textMuted, fontSize = 11.sp)
                now == null && next == null -> Text("No live programme guide for this channel.", color = palette.textMuted, fontSize = 11.sp)
                else -> {
                    if (now != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("NOW", color = palette.accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                now.title,
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val range = previewTimeRange(now)
                            if (range.isNotEmpty()) {
                                Text(range, color = palette.textMuted, fontSize = 10.sp)
                            }
                        }
                        if (now.endSec > now.startSec) {
                            val fraction = ((nowSec - now.startSec).toFloat() / (now.endSec - now.startSec).toFloat()).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(palette.trackBg)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(3.dp)
                                        .background(palette.accent)
                                )
                            }
                        }
                    }
                    if (next != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("NEXT", color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (next.startSec > 0L) "${previewClockTime(next.startSec)} · ${next.title}" else next.title,
                                color = palette.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Right: Instant OSD Actions
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProPillButton(
                text = if (drawerOpen) "Hide List" else "☰ Channels",
                palette = palette,
                selected = drawerOpen,
                modifier = Modifier.focusRequester(primaryFocus),
                onClick = onToggleDrawer
            )
            ProIconButton(
                label = if (isFavourite) "★" else "☆",
                palette = palette,
                highlighted = isFavourite,
                onClick = onToggleFavourite
            )
            if (channel != null && channel.catchupDays > 0 && channel.catchupTemplate.isNotEmpty()) {
                ProPillButton(
                    text = "↺ Replay",
                    palette = palette,
                    selected = false,
                    onClick = onOpenReplay
                )
            }
            ProIconButton(
                label = "⚙",
                palette = palette,
                onClick = onOpenTools
            )
            ProIconButton(
                label = if (isNocturne) "⛶" else "✕",
                palette = palette,
                onClick = onHideOrExit
            )
        }
    }
}

/**
 * Shared Category Row for both Split-Stage (210dp) and Velvet Dual-Drawer.
 */
@Composable
internal fun ProCategoryRow(
    title: String,
    count: Int,
    selected: Boolean,
    palette: LiveTvPalette,
    focusRequester: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (rightFocus != null) Modifier.focusProperties { right = rightFocus } else Modifier)
            .clip(shape)
            .background(
                when {
                    selected || focused -> palette.selectedSurface
                    else -> Color.Transparent
                },
                shape
            )
            .border(
                width = if (focused) 2.5.dp else if (selected) 1.dp else 0.dp,
                color = when {
                    focused -> palette.focusRing
                    selected -> palette.borderHairline
                    else -> Color.Transparent
                },
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) palette.accent else Color.Transparent)
        )
        Text(
            title,
            color = if (selected || focused) palette.textPrimary else palette.textMuted,
            fontSize = 12.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (count > 0) {
            Text(
                count.toString(),
                color = if (selected) palette.accent else palette.textMuted.copy(alpha = 0.7f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Shared Channel Row with inline NOW title, Gold/Rose-Bronze progress bar, and ↺ Replay archive badge.
 */
@Composable
internal fun ProChannelRow(
    channel: PortalChannel,
    isM3u: Boolean,
    now: PreviewProgramme?,
    tuned: Boolean,
    selected: Boolean,
    isFavourite: Boolean,
    palette: LiveTvPalette,
    compact: Boolean = false,
    focusRequester: FocusRequester? = null,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onFocus: () -> Unit,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    LaunchedEffect(focused) {
        if (focused) onFocus()
    }

    val nowSec = remember(now?.title) { System.currentTimeMillis() / 1000 }
    val progress = if (now != null && now.endSec > now.startSec) {
        ((nowSec - now.startSec).toFloat() / (now.endSec - now.startSec).toFloat()).coerceIn(0f, 1f)
    } else {
        -1f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties {
                if (leftFocus != null) left = leftFocus
                if (rightFocus != null) right = rightFocus
            }
            .clip(shape)
            .background(
                when {
                    tuned || selected || focused -> palette.selectedSurface
                    else -> palette.glass
                },
                shape
            )
            .border(
                width = if (focused) 2.5.dp else if (tuned) 1.dp else 1.dp,
                color = when {
                    focused -> palette.focusRing
                    tuned -> palette.accent
                    else -> palette.borderHairline.copy(alpha = 0.35f)
                },
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 7.dp else 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            RemoteThumb(
                url = channel.logo,
                fallback = channel.number.ifBlank { channel.name.take(2) },
                modifier = Modifier
                    .width(if (compact) 42.dp else 48.dp)
                    .height(if (compact) 26.dp else 30.dp)
                    .clip(RoundedCornerShape(6.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (tuned) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                    }
                    Text(
                        channel.name,
                        color = if (tuned || focused || selected) palette.textPrimary else palette.textMuted,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isFavourite) {
                        Text("★", color = palette.accent, fontSize = 10.sp)
                    }
                    if (channel.catchupDays > 0) {
                        ReplayBadge(days = channel.catchupDays, palette = palette)
                    }
                }

                val subLine = when {
                    now != null -> now.title
                    isM3u -> if (channel.number.isNotBlank()) "CH ${channel.number} · Live Broadcast" else "Live Broadcast"
                    channel.number.isNotBlank() -> "CH ${channel.number}"
                    else -> "Live Channel"
                }
                Text(
                    subLine,
                    color = if (now != null) palette.accent.copy(alpha = 0.92f) else palette.textMuted.copy(alpha = 0.78f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (progress >= 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.trackBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(palette.accent)
                )
            }
        }
    }
}

@Composable
internal fun ReplayBadge(days: Int, palette: LiveTvPalette) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.replayBg)
            .border(0.75.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = if (days > 0) "↺ ${days}d" else "↺ Replay",
            color = palette.replayText,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
internal fun ProPillButton(
    text: String,
    palette: LiveTvPalette,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    selected -> palette.accent
                    focused -> palette.selectedSurface
                    else -> palette.glass
                },
                shape
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = when {
                    focused -> palette.focusRing
                    selected -> palette.accent
                    else -> palette.borderHairline
                },
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) palette.onAccentText else palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
internal fun ProIconButton(
    label: String,
    palette: LiveTvPalette,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()

    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                when {
                    highlighted -> palette.accent.copy(alpha = 0.22f)
                    focused -> palette.selectedSurface
                    else -> palette.glass
                },
                CircleShape
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = when {
                    focused -> palette.focusRing
                    highlighted -> palette.accent
                    else -> palette.borderHairline
                },
                shape = CircleShape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (highlighted) palette.accent else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Catch-Up Replay Slots dialog for Xtream Codes / M3U channels with tv_archive / catchup-source.
 */
@Composable
internal fun CatchUpReplayDialog(
    channel: PortalChannel,
    palette: LiveTvPalette,
    onPlayReplay: (startMs: Long, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val slotMs = 30 * 60_000L
    val maxSlots = (channel.catchupDays * 48).coerceIn(1, 24)
    val nowMs = System.currentTimeMillis()
    val lastFinished = (nowMs / slotMs) * slotMs - slotMs
    val slots = remember(channel.id) { (0 until maxSlots).map { lastFinished - it * slotMs } }
    val timeFmt = remember { SimpleDateFormat("EEE · HH:mm", Locale.getDefault()) }
    val endFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(channel.id) {
        runCatching { firstFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.glass, RoundedCornerShape(18.dp))
                .border(1.5.dp, palette.accent, RoundedCornerShape(18.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("↺ CATCH-UP REPLAY", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        channel.name,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ProPillButton(text = "Close", palette = palette, selected = false, onClick = onDismiss)
            }

            HorizontalDivider(color = palette.borderHairline)

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(slots) { index, start ->
                    val label = "${timeFmt.format(Date(start))} – ${endFmt.format(Date(start + slotMs))}"
                    val source = remember { MutableInteractionSource() }
                    val focused by source.collectIsFocusedAsState()
                    val rowShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                            .clip(rowShape)
                            .background(if (focused) palette.selectedSurface else palette.background, rowShape)
                            .border(
                                width = if (focused) 2.5.dp else 1.dp,
                                color = if (focused) palette.focusRing else palette.borderHairline.copy(alpha = 0.4f),
                                shape = rowShape
                            )
                            .clickable(interactionSource = source, indication = null) {
                                onPlayReplay(start, label)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("Play ↺", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
