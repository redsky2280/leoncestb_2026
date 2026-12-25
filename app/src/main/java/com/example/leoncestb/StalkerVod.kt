package com.example.leoncestb

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.background
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

private val VdBackground get() = AppTheme.background
private val VdCard = Color(0xFF151F30)
private val VdSelected = Color(0xFF192F4A)
private val VdWhite = Color(0xFFF5F8FF)
private val VdMuted = Color(0xFF8C9BB2)
private val VdEmerald get() = AppTheme.focus
private val VdRed = Color(0xFFFF6B6B)

private fun vodTitle(tab: String): String = if (tab == "series") "Series" else "Movies"
private fun vodType(tab: String): String = if (tab == "series") "series" else "vod"

private fun yearOf(name: String): String =
    Regex("\\((\\d{4})\\)").find(name)?.groupValues?.get(1).orEmpty()

private fun shortLabel(title: String): String =
    title.split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifBlank { "*" }

/** The watch-history id for a title: one id for each movie or series, so Continue Watching finds it. */
fun vodRecordId(item: VodItem, isSeries: Boolean): String =
    (if (isSeries) "series:" else "vod:") + item.id

/** The history entry for a title, shown in Continue Watching and Recently Watched. */
fun stalkerRecord(item: VodItem, isSeries: Boolean): HomeItem = HomeItem(
    id = vodRecordId(item, isSeries),
    title = item.name,
    thumb = item.poster,
    kind = if (isSeries) "series" else "vod",
    cmd = item.cmd,
    description = item.description
)

/** A playable entry that asks the portal for its link only when it starts. */
private fun vodEntry(account: PortalAccount, title: String, cmd: String, episode: Int?, record: HomeItem?): PlaylistEntry =
    PlaylistEntry(title, record = record) {
        withContext(Dispatchers.IO) {
            val repo = PortalRepository()
            val token = openPortalSession(account, repo)
            SharedPlayer.setHeaders(SharedPlayer.headersFor(account, token))
            val seriesKey = record?.id?.substringAfter(":")?.substringBefore(":E").orEmpty()
            val episodeCmd = if (episode != null) EpisodeCmds.get(seriesKey, episode) else null
            // Some series come with an empty command. The portal names the file /media/<id>.mpg.
            val fallbackCmd = if (seriesKey.isNotBlank()) "/media/$seriesKey.mpg" else cmd
            val playCmd = cmd.ifBlank { fallbackCmd }
            if (episodeCmd != null) {
                PortalContentRepository(repo).playLink(account, token, episodeCmd, null)
            } else {
                PortalContentRepository(repo).playLink(account, token, playCmd, episode)
            }
        }
    }

/** The history entry for one episode, with its season, so the last watched episode can be found again. */
private fun episodeRecord(base: HomeItem?, name: String, episode: Int, seasonLabel: String, seasonCmd: String): HomeItem? =
    base?.copy(
        id = "${base.id}:E$episode",
        title = "$name E$episode",
        episode = episode,
        season = seasonLabel,
        seasonCmd = seasonCmd
    )

/** Time as h:mm:ss or m:ss. */
private fun stoppedAt(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total / 60) % 60
    val sec = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** A remote-friendly button: emerald ring when the cursor is on it. */
@Composable
fun VodEmeraldButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .bringIntoViewRequester(bring)
            .clip(shape)
            .background(if (primary) Color(0x3310B981) else VdCard, shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) VdEmerald else VdMuted.copy(alpha = 0.35f),
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) VdWhite else VdMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The Resume card: RESUME, the season and episode, and the stop time, each on its own line. */
@Composable
fun VodResumeCard(
    title: String,
    detail: String,
    stopped: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .bringIntoViewRequester(bring)
            .clip(shape)
            .background(Color(0x3310B981), shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) VdEmerald else VdMuted.copy(alpha = 0.35f),
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = VdEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(detail, color = VdWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (stopped.isNotBlank()) {
            Text(stopped, color = VdMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun VodHeader(title: String, subtitle: String, onBack: () -> Unit, backFocusDown: FocusRequester? = null, backFocus: FocusRequester? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        VodEmeraldButton(
            "<",
            modifier = if (backFocusDown != null) Modifier.focusProperties { down = backFocusDown } else Modifier,
            focusRequester = backFocus,
            onClick = onBack
        )
        Column {
            Text(
                title,
                color = VdWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = VdMuted, fontSize = 10.sp)
            }
        }
    }
}

/** The collapsed category strip: short labels, the chosen one highlighted, and ☰ to show the full list. */
@Composable
private fun VodCategoryStrip(
    categories: List<PortalCategory>,
    selectedId: String,
    onExpand: () -> Unit,
    onSelect: (PortalCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VdCard, RoundedCornerShape(16.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VodEmeraldButton("\u2630", modifier = Modifier.width(48.dp), onClick = onExpand)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories, key = { it.id }) { category ->
                VodStripItem(
                    label = shortLabel(category.title),
                    selected = category.id == selectedId,
                    onClick = { onSelect(category) }
                )
            }
        }
    }
}

@Composable
private fun VodStripItem(label: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(if (selected) VdSelected else VdCard, shape)
            .border(
                width = if (focused || selected) 3.dp else 0.dp,
                color = if (focused || selected) VdEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) VdEmerald else VdWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Screen 1: the full list of categories, as smaller cards. */
@Composable
fun StalkerVodCategoriesScreen(
    account: PortalAccount,
    tab: String,
    onPick: (String, String) -> Unit,
    onBack: () -> Unit
) {
    var categories by remember(account.id, tab) { mutableStateOf<List<PortalCategory>>(emptyList()) }
    var loading by remember(account.id, tab) { mutableStateOf(true) }
    var error by remember(account.id, tab) { mutableStateOf("") }

    LaunchedEffect(account.id, tab) {
        loading = true
        error = ""
        try {
            categories = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                PortalContentRepository(repo).categories(account, token, vodType(tab))
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not load the categories"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VdBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VodHeader(vodTitle(tab), "Categories  ·  ${account.name}", onBack)

        when {
            loading -> CircularProgressIndicator(color = VdEmerald)
            error.isNotEmpty() -> Text(error, color = VdRed, fontSize = 12.sp)
            categories.isEmpty() -> Text("No categories were found.", color = VdMuted, fontSize = 12.sp)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories, key = { it.id }) { category ->
                    VodCategoryCard(title = category.title, onClick = { onPick(category.id, category.title) })
                }
            }
        }
    }
}

@Composable
private fun VodCategoryCard(title: String, onClick: () -> Unit, focusRequester: FocusRequester? = null, up: FocusRequester? = null) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (up != null) Modifier.focusProperties { this.up = up } else Modifier)
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(if (focused) VdSelected else VdCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) VdEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = if (focused) VdWhite else VdMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text("\u203A", color = VdEmerald, fontSize = 20.sp)
    }
}

/**
 * Screen 2: the chosen category's titles, six to a row, with the strip of categories beside them.
 * The first page shows at once; the next page loads as the user scrolls toward the bottom.
 * Going back from a title returns to the same place in the grid.
 */
@Composable
fun StalkerVodGridScreen(
    account: PortalAccount,
    tab: String,
    categoryId: String,
    categoryTitle: String,
    onCategory: (String, String) -> Unit,
    onShowAll: () -> Unit,
    onOpenItem: (VodItem) -> Unit,
    onBack: () -> Unit,
    sortBy: String? = null
) {
    var categories by remember(account.id, tab) { mutableStateOf<List<PortalCategory>>(emptyList()) }
    var shownItems by remember(account.id, tab, categoryId) { mutableStateOf<List<VodItem>>(emptyList()) }
    var nextPage by remember(account.id, tab, categoryId) { mutableIntStateOf(1) }
    var hasMore by remember(account.id, tab, categoryId) { mutableStateOf(true) }
    var loading by remember(account.id, tab, categoryId) { mutableStateOf(true) }
    var loadingMore by remember(account.id, tab, categoryId) { mutableStateOf(false) }
    var error by remember(account.id, tab, categoryId) { mutableStateOf("") }
    val gridState = rememberLazyGridState()
    val gridScope = rememberCoroutineScope()
    val gridFirst = remember { FocusRequester() }

    // Search: finds titles by name across the whole portal. Results replace the grid until Clear.
    val searchKey = "${account.id}|$tab"
    var query by remember(account.id, tab) { mutableStateOf(VodSearchMemory.query(searchKey)) }
    var searchResults by remember(account.id, tab) { mutableStateOf(VodSearchMemory.results(searchKey)) }
    // Kept outside the screen, so the results are still there when the user comes back from a title.
    LaunchedEffect(query, searchResults) { VodSearchMemory.save(searchKey, query, searchResults) }
    var searching by remember(account.id, tab) { mutableStateOf(false) }
    var searchError by remember(account.id, tab) { mutableStateOf("") }
    val searchScope = rememberCoroutineScope()
    // Focus target for the search field, so the first row of posters can move up to it.
    val searchFocus = remember { FocusRequester() }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) {
            searchResults = null
            searchError = ""
            return
        }
        searching = true
        searchError = ""
        searchScope.launch {
            try {
                searchResults = withContext(Dispatchers.IO) {
                    val repo = PortalRepository()
                    val token = openPortalSession(account, repo)
                    PortalContentRepository(repo).search(account, token, vodType(tab), q)
                }
            } catch (e: Exception) {
                searchResults = emptyList()
                searchError = e.message ?: "Search failed"
            }
            searching = false
        }
    }

    val categoryKey = "${account.id}|$tab"
    val listKey = "${account.id}|$tab|$categoryId"
    LaunchedEffect(account.id, tab) {
        // Back on this page: the categories are already here, no reload.
        VodListMemory.categories(categoryKey)?.let { categories = it; return@LaunchedEffect }
        try {
            categories = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                PortalContentRepository(repo).categories(account, token, vodType(tab))
            }
            if (categories.isNotEmpty()) VodListMemory.saveCategories(categoryKey, categories)
        } catch (e: Exception) {
            // The strip stays empty; the grid still shows.
        }
    }

    // Loads one page and adds only titles that are not already shown.
    suspend fun loadPage(page: Int) {
        val result = withContext(Dispatchers.IO) {
            val repo = PortalRepository()
            val token = openPortalSession(account, repo)
            PortalContentRepository(repo).itemsPage(account, token, vodType(tab), categoryId, page, sortBy = sortBy)
        }
        val known = shownItems.map { it.id }.toHashSet()
        shownItems = shownItems + result.items.filter { known.add(it.id) }
        hasMore = result.items.isNotEmpty() && (result.total <= 0 || shownItems.size < result.total)
        nextPage = page + 1
    }

    // The first page as soon as the category opens, then back to the saved place in the grid.
    LaunchedEffect(account.id, tab, categoryId) {
        // Back on this category: the titles are already shown, no reload.
        VodListMemory.titles(listKey)?.let { remembered ->
            shownItems = remembered.items
            nextPage = remembered.nextPage
            hasMore = remembered.hasMore
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = ""
        shownItems = emptyList()
        nextPage = 1
        hasMore = true
        val target = PlaylistNav.gridIndex
        try {
            loadPage(1)
            // The first page is on screen now; the rest loads while the user browses.
            loading = false
            while (hasMore && shownItems.size <= target + 12) {
                loadPage(nextPage)
            }
            if (target > 0 && shownItems.isNotEmpty()) {
                gridState.scrollToItem(target.coerceAtMost(shownItems.lastIndex))
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not load the titles"
        }
        loading = false
    }

    // Keep the loaded titles so coming back to this page is instant.
    LaunchedEffect(shownItems, hasMore, loading) {
        if (!loading && shownItems.isNotEmpty()) {
            VodListMemory.saveTitles(listKey, shownItems, nextPage, hasMore)
        }
    }

    // When the last visible row is near the end, load the next page.
    LaunchedEffect(gridState, categoryId) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { lastVisible ->
                if (hasMore && !loading && !loadingMore && shownItems.isNotEmpty() &&
                    lastVisible >= shownItems.size - 6
                ) {
                    loadingMore = true
                    try {
                        loadPage(nextPage)
                    } catch (e: Exception) {
                        hasMore = false
                    }
                    loadingMore = false
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VdBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VodHeader(categoryTitle, "${vodTitle(tab)}  ·  ${account.name}", onBack, backFocusDown = searchFocus)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                // Down from the search field goes to the posters; Up from the first row returns here.
                onValueChange = { query = it },
                placeholder = { Text(if (tab == "series") "Search series" else "Search movies", fontSize = 12.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp),
                modifier = Modifier
                    .weight(1f)
                    .background(androidx.compose.ui.graphics.Color(0xFF111A2B), RoundedCornerShape(10.dp))
                    .focusRequester(searchFocus)
                    .focusProperties { down = gridFirst }
            )
            TvButton(onClick = { runSearch() }, modifier = Modifier.focusProperties { down = gridFirst }) { Text("Search", fontSize = 12.sp) }
            if (searchResults != null) {
                TvOutlinedButton(onClick = {
                    query = ""
                    searchResults = null
                    searchError = ""
                }) { Text("Clear", fontSize = 12.sp) }
            }
        }
        if (searching) Text("Searching…", color = VdMuted, fontSize = 11.sp)
        if (searchError.isNotEmpty()) Text(searchError, color = VdRed, fontSize = 11.sp)

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VodCategoryStrip(
                categories = categories,
                selectedId = categoryId,
                onExpand = onShowAll,
                onSelect = { category ->
                    PlaylistNav.gridIndex = 0
                    onCategory(category.id, category.title)
                },
                modifier = Modifier.width(64.dp).fillMaxHeight()
            )

            val listed = searchResults ?: shownItems

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when {
                    loading && searchResults == null -> CircularProgressIndicator(color = VdEmerald, modifier = Modifier.align(Alignment.Center))
                    error.isNotEmpty() -> Text(error, color = VdRed, fontSize = 12.sp)
                    listed.isEmpty() -> Text(
                        if (searchResults != null) "No matches for \"${query.trim()}\"" else "No titles in this category.",
                        color = VdMuted,
                        fontSize = 12.sp
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(listed, key = { _, it -> it.id }) { index, item ->
                            Box(
                                modifier = Modifier
                                    // Bringing focus onto a tile scrolls the row above into view, so Up never skips the search bar.
                                    .onFocusChanged { if (it.hasFocus) gridScope.launch { gridState.animateScrollToItem((index - 6).coerceAtLeast(0)) } }
                                    .then(if (index < 6) Modifier.focusProperties { up = searchFocus } else Modifier)
                                    .then(if (index == 0) Modifier.focusRequester(gridFirst) else Modifier)
                            ) {
                                VodPosterTile(
                                    item = item,
                                    onClick = {
                                        PlaylistNav.gridIndex = gridState.firstVisibleItemIndex
                                        onOpenItem(item)
                                    }
                                )
                            }
                        }
                    }
                }

                if (loadingMore) {
                    Text(
                        "Loading more...",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .background(Color(0xCC000000), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VodPosterTile(item: VodItem, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) VdSelected else VdCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) VdEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(6.dp)
    ) {
        RemoteThumb(
            url = item.poster,
            fallback = item.name,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            item.name,
            color = if (focused) VdWhite else VdMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(yearOf(item.name).ifBlank { "-" }, color = VdMuted, fontSize = 9.sp)
    }
}

/**
 * Screen 3: the poster on the left; the title on the right, with a primary button
 * (Play for a movie, View Seasons for a series) and Resume next to it.
 */
@Composable
fun StalkerVodDetailScreen(
    account: PortalAccount,
    tab: String,
    item: VodItem,
    onPlay: (PlaybackRequest) -> Unit,
    onViewSeasons: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val watch = remember { WatchStore(context) }
    val isSeries = tab == "series"
    val recordId = vodRecordId(item, isSeries)
    val record = stalkerRecord(item, isSeries)

    var description by remember(item.id) { mutableStateOf(item.description) }
    // Playing a title opened from the favourite rows returns there when the player closes.
    val playAndReturn: (PlaybackRequest) -> Unit = { request ->
        if (PlaylistNav.returnScreen.isNotBlank()) PlaylistNav.screen = PlaylistNav.returnScreen
        onPlay(request)
    }
    var poster by remember(item.id) { mutableStateOf(item.poster) }
    var message by remember(item.id) { mutableStateOf("") }

    LaunchedEffect(item.id) {
        try {
            val (info, fallback) = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                val content = PortalContentRepository(repo)
                val info = content.movieInfo(account, token, item.id)
                // The portal sometimes gives no synopsis by id; its title list has it.
                val fallback = if (info.description.isBlank()) {
                    runCatching { content.search(account, token, vodType(tab), item.name) }
                        .getOrNull()?.firstOrNull { it.id == item.id }
                } else {
                    null
                }
                info to fallback
            }
            description = info.description.ifBlank { fallback?.description ?: item.description }
            poster = info.poster.ifBlank { fallback?.poster ?: item.poster }
        } catch (e: Exception) {
            // The details may not load; the buttons still work.
        }
    }

    val movieResume = if (!isSeries) watch.positionFor(recordId) else 0L
    val lastEpisode = if (isSeries) watch.lastEpisodeFor(recordId) else null

    // Favourite: saved to the Favourite Movies or Favourite Series list. favVersion refreshes the button.
    var favVersion by remember(item.id) { mutableIntStateOf(0) }
    val favourite = favVersion >= 0 && watch.isFavourite(record.id)
    val playFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val favFocus = remember { FocusRequester() }
    val seasonsFocus = remember { FocusRequester() }
    val resumeFocus = remember { FocusRequester() }
    // Focus is asked for after the first layout. Asked too early, the request is lost and no button gets the ring.
    LaunchedEffect(Unit) {
        delay(250)
        runCatching { playFocus.requestFocus() }
    }

    var seasonList by remember(item.id) { mutableStateOf<List<SeasonItem>>(emptyList()) }
    LaunchedEffect(item.id, isSeries) {
        if (!isSeries) return@LaunchedEffect
        try {
            seasonList = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
            }
        } catch (e: Exception) {
            // The season list may not load; View Seasons then shows its own message.
        }
    }

    // The season the user left in: the saved name, or worked out from the season list.
    val resumeSeason = lastEpisode?.season?.ifBlank { null }
        ?: lastEpisode?.episode?.let { ep ->
            seasonList.withIndex().firstOrNull { ep in it.value.episodes }?.let { found ->
                seasonLabel(SeriesSeason(found.value.title, found.value.episodes, found.value.cmd), found.index)
            }
        }

    val playScope = rememberCoroutineScope()

    // Play starts the first episode. If the season list has not loaded yet, it is loaded now.
    fun playFirst() {
        playScope.launch {
            message = "Loading episodes…"
            val list = if (seasonList.isNotEmpty()) {
                seasonList
            } else {
                try {
                    withContext(Dispatchers.IO) {
                        val repo = PortalRepository()
                        val token = openPortalSession(account, repo)
                        PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
                    }
                } catch (e: Exception) {
                    message = e.message ?: "Could not load the episodes."
                    return@launch
                }
            }
            seasonList = list
            val first = list.firstOrNull()
            if (first == null || first.episodes.isEmpty()) {
                message = "No episodes were found for this series."
                return@launch
            }
            message = ""
            val label = seasonLabel(SeriesSeason(first.title, first.episodes, first.cmd), 0)
            val entries = first.episodes.map { e ->
                vodEntry(account, "${item.name} E$e", first.cmd.ifBlank { item.cmd }, e, episodeRecord(record, item.name, e, label, first.cmd))
            }
            playAndReturn(PlaybackRequest(entries, 0, 0L, PlayerChoice.BUILT_IN))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VdBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        VodEmeraldButton("<", focusRequester = backFocus, modifier = Modifier.focusProperties {
            down = playFocus
            right = favFocus
        }, onClick = onBack)

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            RemoteThumb(
                url = poster,
                fallback = item.name,
                modifier = Modifier
                    .width(280.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(14.dp))
            )

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(item.name, color = VdWhite, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                yearOf(item.name).takeIf { it.isNotBlank() }?.let {
                    Text(it, color = VdMuted, fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Favourite: shown for movies and series alike.
                    VodEmeraldButton(
                        if (favourite) "\u2605  Favourite" else "\u2606  Favourite",
                        primary = favourite,
                        focusRequester = favFocus,
                        modifier = Modifier.focusProperties {
                            up = backFocus
                            right = playFocus
                        },
                        onClick = {
                            watch.toggleFavourite(record.copy(accountId = account.id))
                            favVersion++
                        }
                    )
                    if (isSeries) {
                        VodEmeraldButton("\u25B6  Play", focusRequester = playFocus, primary = true, modifier = Modifier.focusProperties {
                            up = backFocus
                            left = favFocus
                            right = seasonsFocus
                        }, onClick = { playFirst() })
                        VodEmeraldButton("View Seasons", primary = true, focusRequester = seasonsFocus, modifier = Modifier.focusProperties {
                            up = backFocus
                            left = playFocus
                            right = resumeFocus
                        }, onClick = onViewSeasons)
                    } else {
                        VodEmeraldButton("\u25B6  Play", focusRequester = playFocus, primary = true, modifier = Modifier.focusProperties {
                            up = backFocus
                            left = favFocus
                            right = resumeFocus
                        }, onClick = {
                            playAndReturn(PlaybackRequest(listOf(vodEntry(account, item.name, item.cmd, null, record)), 0, 0L, PlayerChoice.BUILT_IN))
                        })
                    }

                    if (isSeries) {
                        val ep = lastEpisode?.episode
                        val saved = lastEpisode
                        val label = if (saved != null && ep != null) {
                            listOfNotNull(resumeSeason, "Episode $ep").joinToString(" · ") +
                                "\nStopped at ${stoppedAt(saved.positionMs)}"
                        } else {
                            "Resume"
                        }
                        VodResumeCard(
                            title = "RESUME",
                            detail = if (saved != null && ep != null) {
                                listOfNotNull(resumeSeason, "Episode $ep").joinToString(" · ")
                            } else {
                                "Continue"
                            },
                            stopped = if (saved != null) "Stopped at ${stoppedAt(saved.positionMs)}" else "",
                            modifier = Modifier.focusProperties {
                                up = backFocus
                                left = seasonsFocus
                            }.focusRequester(resumeFocus),
                            onClick = {
                            if (saved == null || ep == null) {
                                onViewSeasons()
                            } else {
                                // Straight into the built-in player, at the saved season, episode and time.
                                playAndReturn(
                                    PlaybackRequest(
                                        listOf(vodEntry(account, "${item.name} E$ep", saved.seasonCmd.ifBlank { item.cmd }, ep, saved)),
                                        0,
                                        saved.positionMs,
                                        PlayerChoice.BUILT_IN
                                    )
                                )
                            }
                        })
                    } else {
                        VodResumeCard(
                            title = "RESUME",
                            detail = item.name,
                            stopped = if (movieResume > 5_000L) "Stopped at ${stoppedAt(movieResume)}" else "",
                            modifier = Modifier.focusProperties {
                                up = backFocus
                                left = playFocus
                            }.focusRequester(resumeFocus),
                            onClick = {
                            playAndReturn(
                                PlaybackRequest(
                                    listOf(vodEntry(account, item.name, item.cmd, null, record)),
                                    0,
                                    movieResume,
                                    PlayerChoice.BUILT_IN
                                )
                            )
                            }
                        )
                    }
                }

                Text(
                    description.ifBlank { "Synopsis not available from this portal." },
                    color = VdWhite,
                    fontSize = 13.sp
                )

                if (message.isNotEmpty()) {
                    Text(message, color = VdRed, fontSize = 12.sp)
                }
            }
        }
    }
}

/** Series: the seasons, as cards. Choosing one opens its episodes. */
@Composable
fun StalkerVodSeasonsScreen(
    account: PortalAccount,
    item: VodItem,
    onOpen: (Int) -> Unit,
    onBack: () -> Unit
) {
    var seasons by remember(item.id) { mutableStateOf<List<SeasonItem>>(emptyList()) }
    var loading by remember(item.id) { mutableStateOf(true) }
    var error by remember(item.id) { mutableStateOf("") }
    var debugText by remember(item.id) { mutableStateOf("") }

    val backReq = remember { FocusRequester() }
    val firstSeasonReq = remember { FocusRequester() }
    LaunchedEffect(loading, seasons.size) {
        if (!loading && seasons.isNotEmpty()) {
            delay(150L)
            runCatching { firstSeasonReq.requestFocus() }
        }
    }

    LaunchedEffect(seasons.size, loading) {
        if (!loading && seasons.isEmpty()) {
            debugText = withContext(Dispatchers.IO) {
                runCatching { PortalContentRepository(PortalRepository()).seriesDebug(account, item.id) }
                    .getOrElse { "debug failed: ${it.message}" }
            }
        }
    }

    LaunchedEffect(item.id) {
        loading = true
        error = ""
        try {
            seasons = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not load the seasons"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VdBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VodHeader(item.name, "Seasons", onBack, backFocusDown = firstSeasonReq, backFocus = backReq)

        when {
            loading -> CircularProgressIndicator(color = VdEmerald)
            error.isNotEmpty() -> Text(error, color = VdRed, fontSize = 12.sp)
            seasons.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "The portal didn't return any seasons for this series.",
                    color = VdMuted,
                    fontSize = 12.sp
                )
                Text(debugText, color = VdMuted, fontSize = 9.sp)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(seasons.indices.toList()) { index ->
                    val season = seasons[index]
                    VodCategoryCard(
                        title = "Season ${season.number}  ·  ${season.episodes.size} episodes",
                        onClick = { onOpen(index) },
                        focusRequester = if (index == 0) firstSeasonReq else null,
                        up = if (index == 0) backReq else null
                    )
                }
            }
        }
    }
}

/** One season's episodes, six to a row. Choosing one plays it. */
@Composable
fun StalkerVodEpisodesScreen(
    account: PortalAccount,
    tab: String,
    item: VodItem,
    seasonIndex: Int,
    onPlay: (PlaybackRequest) -> Unit,
    onBack: () -> Unit
) {
    val record = stalkerRecord(item, tab == "series")
    var season by remember(item.id, seasonIndex) { mutableStateOf<SeasonItem?>(null) }
    var loading by remember(item.id, seasonIndex) { mutableStateOf(true) }
    var error by remember(item.id, seasonIndex) { mutableStateOf("") }

    LaunchedEffect(item.id, seasonIndex) {
        loading = true
        error = ""
        try {
            val seasons = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
            }
            season = seasons.getOrNull(seasonIndex)
            if (season == null) error = "This season isn't available."
        } catch (e: Exception) {
            error = e.message ?: "Could not load the episodes"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VdBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val backReq = remember { FocusRequester() }
        val firstEpisodeReq = remember { FocusRequester() }
        LaunchedEffect(loading, season) {
            if (!loading && season != null) {
                delay(150L)
                runCatching { firstEpisodeReq.requestFocus() }
            }
        }
        VodHeader(
            item.name,
            season?.let { "Season ${it.number}  ·  ${it.episodes.size} episodes" } ?: "Episodes",
            onBack,
            backFocusDown = firstEpisodeReq,
            backFocus = backReq
        )

        val current = season
        when {
            loading -> CircularProgressIndicator(color = VdEmerald)
            error.isNotEmpty() -> Text(error, color = VdRed, fontSize = 12.sp)
            current == null -> Text("No episodes were found.", color = VdMuted, fontSize = 12.sp)
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(current.episodes) { episode ->
                    VodEpisodeTile(
                        label = "Episode $episode",
                        focusRequester = if (current.episodes.firstOrNull() == episode) firstEpisodeReq else null,
                        up = if (current.episodes.indexOf(episode) < 6) backReq else null,
                        onClick = {
                            val label = seasonLabel(SeriesSeason(current.title, current.episodes, current.cmd), seasonIndex)
                            val entries = current.episodes.map { e ->
                                vodEntry(
                                    account,
                                    "${item.name} E$e",
                                    current.cmd.ifBlank { item.cmd },
                                    e,
                                    episodeRecord(record, item.name, e, label, current.cmd)
                                )
                            }
                            onPlay(PlaybackRequest(entries, current.episodes.indexOf(episode).coerceAtLeast(0), 0L, PlayerChoice.BUILT_IN))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VodEpisodeTile(label: String, onClick: () -> Unit, focusRequester: FocusRequester? = null, up: FocusRequester? = null) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (up != null) Modifier.focusProperties { this.up = up } else Modifier)
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(if (focused) VdSelected else VdCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) VdEmerald else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (focused) VdWhite else VdMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** The movie and series search text and results, per account and tab. They stay while the user is away. */
object VodSearchMemory {
    private val queries = HashMap<String, String>()
    private val results = HashMap<String, List<VodItem>>()

    fun query(key: String): String = queries[key].orEmpty()

    fun results(key: String): List<VodItem>? = results[key]

    fun save(key: String, query: String, found: List<VodItem>?) {
        queries[key] = query
        if (found == null) results.remove(key) else results[key] = found
    }
}

/** The categories and loaded titles of the movie and series grids, kept while the app runs. */
object VodListMemory {
    class Titles(val items: List<VodItem>, val nextPage: Int, val hasMore: Boolean)

    private val categoryLists = HashMap<String, List<PortalCategory>>()
    private val titleLists = HashMap<String, Titles>()

    fun categories(key: String): List<PortalCategory>? = categoryLists[key]

    fun saveCategories(key: String, list: List<PortalCategory>) {
        categoryLists[key] = list
    }

    fun titles(key: String): Titles? = titleLists[key]

    private val recentLists = HashMap<String, List<HomeItem>>()

    /** The latest titles a portal added, kept while the app runs. */
    fun recent(accountId: String): List<HomeItem>? = recentLists[accountId]

    fun saveRecent(accountId: String, list: List<HomeItem>) {
        recentLists[accountId] = list
    }

    fun saveTitles(key: String, items: List<VodItem>, nextPage: Int, hasMore: Boolean) {
        titleLists[key] = Titles(items, nextPage, hasMore)
    }
}
