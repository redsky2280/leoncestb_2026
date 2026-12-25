package com.example.leoncestb

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/** Cached hub payloads per (accountId|tab) so navigating back or switching layouts is instant. */
internal object VodHubMemory {
    data class HubFeed(
        val categories: List<PortalCategory>,
        val recent: List<VodItem>,
        val currentYear: List<VodItem>
    )

    private val feeds = ConcurrentHashMap<String, HubFeed>()
    private val xtreamSeasons = ConcurrentHashMap<String, Pair<MovieDetails, List<XtreamSeason>>>()

    fun feed(key: String): HubFeed? = feeds[key]
    fun saveFeed(key: String, feed: HubFeed) {
        feeds[key] = feed
    }

    fun xtreamSeries(key: String): Pair<MovieDetails, List<XtreamSeason>>? = xtreamSeasons[key]
    fun saveXtreamSeries(key: String, data: Pair<MovieDetails, List<XtreamSeason>>) {
        xtreamSeasons[key] = data
    }
}

internal fun currentYearString(): String =
    Calendar.getInstance().get(Calendar.YEAR).toString()

internal fun isCurrentYearVod(item: VodItem, targetYear: String = currentYearString()): Boolean {
    if (item.year.trim().startsWith(targetYear)) return true
    return item.name.contains(targetYear)
}

internal fun vodYearLabel(item: VodItem): String {
    val explicit = item.year.trim().take(4)
    if (explicit.length == 4 && explicit.all(Char::isDigit)) return explicit
    return Regex("\\((\\d{4})\\)").find(item.name)?.groupValues?.get(1)
        ?: Regex("\\b(20\\d{2}|19\\d{2})\\b").find(item.name)?.groupValues?.get(1).orEmpty()
}

internal fun vodProgressFraction(positionMs: Long, durationMs: Long): Float {
    if (positionMs <= 0L) return 0f
    if (durationMs <= 0L) return 0.15f
    return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0.03f, 1f)
}

internal fun formatRemainOrStopped(item: HomeItem): String {
    val pos = item.positionMs.coerceAtLeast(0L)
    val dur = item.durationMs.coerceAtLeast(0L)
    val prefix = if (item.kind == "series") {
        val seasonNum = Regex("(\\d+)").find(item.season)?.groupValues?.get(1)?.padStart(2, '0')
        val epNum = item.episode?.toString()?.padStart(2, '0')
        when {
            seasonNum != null && epNum != null -> "S$seasonNum · E$epNum · "
            epNum != null -> "E$epNum · "
            else -> ""
        }
    } else ""

    if (dur > pos && dur > 0L) {
        val leftMin = ((dur - pos) / 60_000L).coerceAtLeast(1L)
        val pct = ((pos * 100) / dur).toInt().coerceIn(1, 99)
        val leftStr = if (leftMin >= 60L) "${leftMin / 60}h ${leftMin % 60}m left" else "${leftMin}m left"
        return "$prefix$leftStr · $pct%"
    }
    return "${prefix}Stopped at ${formatWatchClock(pos)}"
}

internal fun formatWatchClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total / 60L) % 60L
    val s = total % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

internal fun PlaylistItem.toVodItem(): VodItem = VodItem(
    id = if (kind == "series") seriesId.ifBlank { id } else id,
    name = title,
    cmd = url,
    description = description,
    episodes = emptyList(),
    poster = logo,
    added = added,
    year = year
)

internal fun vodRecordFor(account: PortalAccount, item: VodItem, isSeries: Boolean): HomeItem = HomeItem(
    id = (if (isSeries) "series:" else "vod:") + item.id,
    title = item.name,
    thumb = item.poster,
    kind = if (isSeries) "series" else "vod",
    cmd = item.cmd,
    description = item.description,
    accountId = account.id
)

private fun vodEpisodeRecord(
    base: HomeItem,
    seriesName: String,
    episode: Int,
    seasonLabel: String,
    seasonCmd: String,
    episodeCmd: String = ""
): HomeItem = base.copy(
    id = "${base.id}:E$episode",
    title = "$seriesName E$episode",
    episode = episode,
    season = seasonLabel,
    seasonCmd = seasonCmd,
    cmd = episodeCmd.ifBlank { base.cmd }
)

private fun unifiedPlayEntry(
    account: PortalAccount,
    title: String,
    cmd: String,
    episode: Int?,
    record: HomeItem?
): PlaylistEntry = PlaylistEntry(title, record = record) {
    if (account.type == AccountType.XTREAM) {
        if (cmd.startsWith("http", ignoreCase = true)) {
            cmd
        } else if (record != null && record.kind == "series") {
            withContext(Dispatchers.IO) {
                val seriesId = record.id.removePrefix("series:").substringBefore(":E")
                val (_, seasons) = PlaylistSource.seriesDetails(account, seriesId, record.thumb)
                val epNum = episode ?: record.episode ?: 1
                val matched = seasons.firstOrNull { s ->
                    (record.season.isBlank() || s.title.equals(record.season, ignoreCase = true)) &&
                        s.episodes.any { it.episodeNum == epNum }
                }?.episodes?.firstOrNull { it.episodeNum == epNum }
                    ?: seasons.flatMap { it.episodes }.firstOrNull { it.episodeNum == epNum }
                matched?.url ?: throw Exception("Could not find stream URL for Episode $epNum")
            }
        } else {
            cmd
        }
    } else {
        withContext(Dispatchers.IO) {
            val repo = PortalRepository()
            val token = openPortalSession(account, repo)
            SharedPlayer.setHeaders(SharedPlayer.headersFor(account, token))
            val seriesKey = record?.id?.substringAfter(":")?.substringBefore(":E").orEmpty()
            val episodeCmd = if (episode != null) EpisodeCmds.get(seriesKey, episode) else null
            val fallbackCmd = if (seriesKey.isNotBlank()) "/media/$seriesKey.mpg" else cmd
            val playCmd = cmd.ifBlank { fallbackCmd }
            if (episodeCmd != null) {
                PortalContentRepository(repo).playLink(account, token, episodeCmd, null)
            } else {
                PortalContentRepository(repo).playLink(account, token, playCmd, episode)
            }
        }
    }
}

private fun continuePlaybackRequest(account: PortalAccount, saved: HomeItem): PlaybackRequest {
    val entry = unifiedPlayEntry(
        account = account,
        title = saved.title,
        cmd = saved.seasonCmd.ifBlank { saved.cmd },
        episode = saved.episode,
        record = saved
    )
    return PlaybackRequest(listOf(entry), 0, saved.positionMs, PlayerChoice.BUILT_IN)
}

private fun HomeItem.toVodItem(): VodItem {
    val isSeries = kind == "series"
    val cleanId = id.removePrefix("series:").removePrefix("vod:").substringBefore(":E")
    val cleanTitle = if (isSeries && id.contains(":E")) title.substringBeforeLast(" E").ifBlank { title } else title
    return VodItem(
        id = cleanId,
        name = cleanTitle,
        cmd = cmd,
        description = description,
        episodes = emptyList(),
        poster = thumb
    )
}

private enum class HubSection(val key: String, val label: String, val shortIcon: String) {
    HOME("home", "Home", "\u2302"),
    CONTINUE("continue", "Continue Watching", "\u25B6"),
    YEAR("year", "${currentYearString()} Releases", "\u2726"),
    RECENT("recent", "Recently Added", "\u2605"),
    FAVS("favs", "Favourites", "\u2665"),
    CATEGORIES("cats", "All Categories", "\u2630"),
    CATEGORY("category", "Category", "\u25A4"),
    SEARCH("search", "Search", "\uD83D\uDD0D")
}

/**
 * Unified Movies & Series Pro Hub supporting Stalker Portals and Xtream Codes,
 * with 3 switchable premium interfaces (Aurum Cine-Glass Hub, Velvet Nocturne Theatre, Obsidian Split-Drawer).
 */
@Composable
fun VodProHubScreen(
    account: PortalAccount,
    tab: String,
    onOpenItem: (VodItem) -> Unit,
    onPlay: (PlaybackRequest) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val watch = remember(account.id) { WatchStore(context, account.id) }
    val styleMode = VodProStyle.current
    val palette = VodProStyle.paletteFor(styleMode)
    val isSeries = tab == "series"
    val targetYear = remember { currentYearString() }
    val tabTitle = if (isSeries) "SERIES" else "MOVIES"

    if (account.type == AccountType.M3U) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProPillButton("<  Back", palette, onClick = onBack)
            Text(tabTitle, color = palette.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "M3U playlists only carry Live TV channels. Use a Stalker Portal or Xtream Codes playlist for $tabTitle.",
                color = palette.textMuted,
                fontSize = 14.sp
            )
        }
        return
    }

    var section by remember(account.id, tab) { mutableStateOf(PlaylistNav.vodSection.ifBlank { "home" }) }
    var selectedCatId by remember(account.id, tab) { mutableStateOf(PlaylistNav.vodCategoryId) }
    var selectedCatTitle by remember(account.id, tab) { mutableStateOf(PlaylistNav.vodCategoryTitle) }

    var categories by remember(account.id, tab) { mutableStateOf<List<PortalCategory>>(emptyList()) }
    var recentItems by remember(account.id, tab) { mutableStateOf<List<VodItem>>(emptyList()) }
    var yearItems by remember(account.id, tab) { mutableStateOf<List<VodItem>>(emptyList()) }
    var hubLoading by remember(account.id, tab) { mutableStateOf(true) }
    var hubError by remember(account.id, tab) { mutableStateOf("") }

    var catItems by remember(account.id, tab, selectedCatId) { mutableStateOf<List<VodItem>>(emptyList()) }
    var catPage by remember(account.id, tab, selectedCatId) { mutableIntStateOf(1) }
    var catHasMore by remember(account.id, tab, selectedCatId) { mutableStateOf(true) }
    var catLoading by remember(account.id, tab, selectedCatId) { mutableStateOf(false) }
    var catLoadingMore by remember(account.id, tab, selectedCatId) { mutableStateOf(false) }
    var catError by remember(account.id, tab, selectedCatId) { mutableStateOf("") }

    val searchKey = "${account.id}|$tab"
    var query by remember(account.id, tab) { mutableStateOf(VodSearchMemory.query(searchKey)) }
    var searchResults by remember(account.id, tab) { mutableStateOf(VodSearchMemory.results(searchKey)) }
    var searching by remember(account.id, tab) { mutableStateOf(false) }
    var searchError by remember(account.id, tab) { mutableStateOf("") }
    LaunchedEffect(query, searchResults) { VodSearchMemory.save(searchKey, query, searchResults) }

    var showStylePicker by remember { mutableStateOf(false) }
    var spotlightItem by remember(account.id, tab) { mutableStateOf<VodItem?>(null) }
    var spotlightResume by remember(account.id, tab) { mutableStateOf<HomeItem?>(null) }

    val scope = rememberCoroutineScope()
    val searchFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    // Continue watching & Favourites filtered by tab ("vod" vs "series").
    val continueList = remember(account.id, tab, PlaylistNav.closedAt, PlaylistNav.screen) {
        watch.continueWatching().filter { item ->
            if (isSeries) item.kind == "series" else item.kind == "vod" || item.kind == "movie"
        }
    }
    val favList = remember(account.id, tab, PlaylistNav.closedAt, PlaylistNav.screen) {
        watch.favourites().filter { item ->
            if (isSeries) item.kind == "series" else item.kind == "vod" || item.kind == "movie"
        }
    }

    LaunchedEffect(section) {
        PlaylistNav.vodSection = section
    }

    // Handle Back inside sub-views of the Hub cleanly.
    BackHandler(enabled = section != "home" || showStylePicker) {
        if (showStylePicker) {
            showStylePicker = false
        } else if (section == "category" && styleMode != VodProStyle.OBSIDIAN) {
            section = "cats"
        } else {
            section = "home"
        }
    }

    // Load categories, Recently Added, and 2026 Current Year releases (cached).
    val feedKey = "${account.id}|$tab"
    LaunchedEffect(feedKey) {
        VodHubMemory.feed(feedKey)?.let { cached ->
            categories = cached.categories
            recentItems = cached.recent
            yearItems = cached.currentYear
            hubLoading = false
            return@LaunchedEffect
        }
        hubLoading = true
        hubError = ""
        try {
            val loaded = withContext(Dispatchers.IO) {
                if (account.type == AccountType.XTREAM) {
                    val cats = PlaylistSource.categories(account, tab).map { PortalCategory(it.id, it.title) }
                    val all = PlaylistSource.allVodCatalog(account, tab)
                    val recent = all.sortedByDescending { it.added.toLongOrNull() ?: 0L }
                        .take(24)
                        .map { it.toVodItem() }
                    val yearMatches = all.asSequence()
                        .map { it.toVodItem() }
                        .filter { isCurrentYearVod(it, targetYear) }
                        .take(36)
                        .toList()
                    VodHubMemory.HubFeed(cats, recent, yearMatches)
                } else {
                    val repo = PortalRepository()
                    val token = openPortalSession(account, repo)
                    val content = PortalContentRepository(repo)
                    val cats = content.categories(account, token, if (isSeries) "series" else "vod")
                    val type = if (isSeries) "series" else "vod"
                    val seen = HashSet<String>()
                    val recentCollected = mutableListOf<VodItem>()
                    val yearCollected = mutableListOf<VodItem>()
                    for (p in 1..4) {
                        val pageItems = runCatching {
                            content.itemsPage(account, token, type, "*", p, sortBy = "added").items
                        }.getOrDefault(emptyList())
                        if (pageItems.isEmpty()) break
                        pageItems.forEach { v ->
                            if (seen.add(v.id)) {
                                if (recentCollected.size < 24) recentCollected.add(v)
                                if (isCurrentYearVod(v, targetYear) && yearCollected.size < 36) yearCollected.add(v)
                            }
                        }
                        if (recentCollected.size >= 24 && yearCollected.size >= 18) break
                    }
                    // If the portal groups 2026 titles under a dedicated category, supplement from it.
                    if (yearCollected.size < 12) {
                        val yearCat = cats.firstOrNull { it.title.contains(targetYear) }
                        if (yearCat != null) {
                            runCatching { content.itemsPage(account, token, type, yearCat.id, 1).items }
                                .getOrDefault(emptyList())
                                .forEach { v ->
                                    if (yearCollected.none { it.id == v.id } && yearCollected.size < 36) {
                                        yearCollected.add(v)
                                    }
                                }
                        }
                    }
                    VodHubMemory.HubFeed(cats, recentCollected, yearCollected)
                }
            }
            VodHubMemory.saveFeed(feedKey, loaded)
            categories = loaded.categories
            recentItems = loaded.recent
            yearItems = loaded.currentYear
            if (spotlightItem == null) {
                spotlightResume = continueList.firstOrNull()
                spotlightItem = continueList.firstOrNull()?.toVodItem()
                    ?: loaded.currentYear.firstOrNull()
                    ?: loaded.recent.firstOrNull()
            }
        } catch (e: Exception) {
            hubError = e.message ?: "Could not load $tabTitle"
        }
        hubLoading = false
    }

    // Load items for a chosen category (Stalker paged / Xtream chunked).
    suspend fun fetchCategoryPage(catId: String, page: Int) {
        if (account.type == AccountType.XTREAM) {
            val all = withContext(Dispatchers.IO) {
                PlaylistSource.allVodCatalog(account, tab)
                    .let { list -> if (catId == "*") list else list.filter { it.categoryId == catId } }
                    .map { it.toVodItem() }
            }
            val chunk = 42
            val from = (page - 1) * chunk
            val slice = if (from < all.size) all.subList(from, minOf(from + chunk, all.size)) else emptyList()
            val known = catItems.map { it.id }.toHashSet()
            catItems = catItems + slice.filter { known.add(it.id) }
            catHasMore = from + slice.size < all.size
            catPage = page + 1
        } else {
            val res = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                PortalContentRepository(repo).itemsPage(account, token, if (isSeries) "series" else "vod", catId, page)
            }
            val known = catItems.map { it.id }.toHashSet()
            catItems = catItems + res.items.filter { known.add(it.id) }
            catHasMore = res.items.isNotEmpty() && (res.total <= 0 || catItems.size < res.total)
            catPage = page + 1
        }
    }

    val listKey = "${account.id}|$tab|$selectedCatId"
    LaunchedEffect(section, selectedCatId) {
        if (section != "category" || selectedCatId.isBlank()) return@LaunchedEffect
        VodListMemory.titles(listKey)?.let { cached ->
            catItems = cached.items
            catPage = cached.nextPage
            catHasMore = cached.hasMore
            catLoading = false
            return@LaunchedEffect
        }
        catLoading = true
        catError = ""
        catItems = emptyList()
        catPage = 1
        catHasMore = true
        try {
            fetchCategoryPage(selectedCatId, 1)
            catLoading = false
            val target = PlaylistNav.gridIndex
            while (catHasMore && catItems.size <= target + 12) {
                fetchCategoryPage(selectedCatId, catPage)
            }
            if (target > 0 && catItems.isNotEmpty()) {
                gridState.scrollToItem(target.coerceAtMost(catItems.lastIndex))
            }
        } catch (e: Exception) {
            catError = e.message ?: "Could not load category"
        }
        catLoading = false
    }

    LaunchedEffect(catItems, catHasMore, catLoading) {
        if (section == "category" && selectedCatId.isNotBlank() && !catLoading && catItems.isNotEmpty()) {
            VodListMemory.saveTitles(listKey, catItems, catPage, catHasMore)
        }
    }

    LaunchedEffect(gridState, section, selectedCatId) {
        if (section != "category") return@LaunchedEffect
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { lastVisible ->
                if (catHasMore && !catLoading && !catLoadingMore && catItems.isNotEmpty() &&
                    lastVisible >= catItems.size - 6
                ) {
                    catLoadingMore = true
                    runCatching { fetchCategoryPage(selectedCatId, catPage) }
                        .onFailure { catHasMore = false }
                    catLoadingMore = false
                }
            }
    }

    fun openCategory(cat: PortalCategory) {
        PlaylistNav.gridIndex = 0
        PlaylistNav.vodCategoryId = cat.id
        PlaylistNav.vodCategoryTitle = cat.title
        selectedCatId = cat.id
        selectedCatTitle = cat.title
        section = "category"
    }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) {
            searchResults = null
            searchError = ""
            if (section == "search") section = "home"
            return
        }
        searching = true
        searchError = ""
        section = "search"
        scope.launch {
            try {
                searchResults = withContext(Dispatchers.IO) {
                    if (account.type == AccountType.XTREAM) {
                        PlaylistSource.allVodCatalog(account, tab)
                            .filter { it.title.contains(q, ignoreCase = true) }
                            .take(120)
                            .map { it.toVodItem() }
                    } else {
                        val repo = PortalRepository()
                        val token = openPortalSession(account, repo)
                        PortalContentRepository(repo).search(account, token, if (isSeries) "series" else "vod", q)
                    }
                }
            } catch (e: Exception) {
                searchResults = emptyList()
                searchError = e.message ?: "Search failed"
            }
            searching = false
        }
    }

    fun openPoster(item: VodItem) {
        PlaylistNav.gridIndex = gridState.firstVisibleItemIndex
        PlaylistNav.returnScreen = "vodHub"
        onOpenItem(item)
    }

    // Shared Stage Content (renders Home rails OR a focused 6-col grid/categories list depending on `section`)
    @Composable
    fun StageBody(modifier: Modifier = Modifier) {
        Box(modifier = modifier) {
            when (section) {
                "cats" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ALL CATEGORIES  ·  ${categories.size}", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                            ProPillButton("Back to $tabTitle Home", palette, onClick = { section = "home" })
                        }
                        if (hubLoading) {
                            CircularProgressIndicator(color = palette.accent)
                        } else if (categories.isEmpty()) {
                            Text(hubError.ifBlank { "No categories found." }, color = palette.textMuted, fontSize = 13.sp)
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(categories, key = { _, c -> c.id }) { _, cat ->
                                    ProCategoryTile(
                                        title = cat.title,
                                        selected = cat.id == selectedCatId,
                                        palette = palette,
                                        onClick = { openCategory(cat) }
                                    )
                                }
                            }
                        }
                    }
                }

                "category", "year", "recent", "continue", "favs", "search" -> {
                    val sectionHeader = when (section) {
                        "category" -> selectedCatTitle.ifBlank { "Category" }
                        "year" -> "$targetYear NEW RELEASES"
                        "recent" -> "RECENTLY ADDED"
                        "continue" -> "CONTINUE WATCHING"
                        "favs" -> "FAVOURITE $tabTitle"
                        else -> "SEARCH RESULTS FOR \"${query.trim()}\""
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(sectionHeader, color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (section == "category" && styleMode != VodProStyle.OBSIDIAN) {
                                    ProPillButton("Categories", palette, onClick = { section = "cats" })
                                }
                                if (section == "search") {
                                    ProPillButton("Clear", palette) {
                                        query = ""
                                        searchResults = null
                                        section = "home"
                                    }
                                }
                                ProPillButton("Home", palette, onClick = { section = "home" })
                            }
                        }

                        if (section == "continue") {
                            if (continueList.isEmpty()) {
                                EmptyHubNotice(
                                    title = "Nothing in Continue Watching yet",
                                    subtitle = "Start watching any ${if (isSeries) "series episode" else "movie"} and your progress bar will appear here.",
                                    palette = palette
                                )
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(continueList, key = { _, it -> it.id }) { _, saved ->
                                        ContinueWatchingCard(
                                            item = saved,
                                            palette = palette,
                                            modifier = Modifier.fillMaxWidth(),
                                            onFocus = {
                                                spotlightResume = saved
                                                spotlightItem = saved.toVodItem()
                                            },
                                            onClick = { onPlay(continuePlaybackRequest(account, saved)) }
                                        )
                                    }
                                }
                            }
                        } else {
                            val gridItems: List<VodItem> = when (section) {
                                "year" -> yearItems
                                "recent" -> recentItems
                                "favs" -> favList.map { it.toVodItem() }
                                "search" -> searchResults.orEmpty()
                                else -> catItems
                            }
                            val isLoadingGrid = (section == "category" && catLoading) ||
                                (section == "search" && searching) ||
                                ((section == "year" || section == "recent") && hubLoading)
                            val errText = when (section) {
                                "category" -> catError
                                "search" -> searchError
                                else -> hubError
                            }
                            when {
                                isLoadingGrid -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = palette.accent)
                                }
                                errText.isNotEmpty() -> Text(errText, color = Color(0xFFFF6B6B), fontSize = 13.sp)
                                gridItems.isEmpty() -> EmptyHubNotice(
                                    title = "No titles found",
                                    subtitle = when (section) {
                                        "year" -> "No $targetYear releases were tagged by this playlist yet."
                                        "favs" -> "Open any title and press Favourite to save it here."
                                        "search" -> "Try a shorter keyword."
                                        else -> "Try another category or check your connection."
                                    },
                                    palette = palette
                                )
                                else -> Box(Modifier.fillMaxSize()) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(6),
                                        state = gridState,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(gridItems, key = { idx, it -> "${it.id}_$idx" }) { _, item ->
                                            ProPosterTile(
                                                item = item,
                                                badge = when {
                                                    section == "year" || isCurrentYearVod(item, targetYear) -> targetYear
                                                    section == "recent" -> "NEW"
                                                    else -> null
                                                },
                                                palette = palette,
                                                onFocus = {
                                                    spotlightResume = null
                                                    spotlightItem = item
                                                },
                                                onClick = { openPoster(item) }
                                            )
                                        }
                                    }
                                    if (section == "category" && catLoadingMore) {
                                        Text(
                                            "Loading more…",
                                            color = palette.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(12.dp)
                                                .clip(RoundedCornerShape(50.dp))
                                                .background(palette.surfaceElevated)
                                                .border(1.dp, palette.accent, RoundedCornerShape(50.dp))
                                                .padding(horizontal = 16.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    // HOME VIEW (shared curated rails, tailored by selected style!)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // Velvet Nocturne includes the live Focused Spotlight stage at the top.
                        if (styleMode == VodProStyle.NOCTURNE) {
                            NocturneSpotlightStage(
                                item = spotlightItem,
                                resumeItem = spotlightResume,
                                isSeries = isSeries,
                                targetYear = targetYear,
                                palette = palette,
                                onPrimary = {
                                    val r = spotlightResume
                                    if (r != null) {
                                        onPlay(continuePlaybackRequest(account, r))
                                    } else {
                                        spotlightItem?.let { openPoster(it) }
                                    }
                                },
                                onDetails = { spotlightItem?.let { openPoster(it) } }
                            )
                        }

                        // 1. CONTINUE WATCHING (always visible at top with progress bar)
                        SectionHeaderRow(
                            title = "CONTINUE WATCHING",
                            countText = if (continueList.isNotEmpty()) "${continueList.size} in progress" else "",
                            palette = palette,
                            onSeeAll = if (continueList.size > 3) { { section = "continue" } } else null
                        )
                        if (continueList.isEmpty()) {
                            EmptyHubNotice(
                                title = "Pick up right where you left off",
                                subtitle = "Start watching any ${if (isSeries) "series episode" else "movie"} — your progress bar and resume time will show right here.",
                                palette = palette
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(continueList, key = { it.id }) { saved ->
                                    ContinueWatchingCard(
                                        item = saved,
                                        palette = palette,
                                        modifier = Modifier.width(260.dp),
                                        onFocus = {
                                            spotlightResume = saved
                                            spotlightItem = saved.toVodItem()
                                        },
                                        onClick = { onPlay(continuePlaybackRequest(account, saved)) }
                                    )
                                }
                            }
                        }

                        // 2. CURRENT YEAR (2026) RELEASES
                        SectionHeaderRow(
                            title = "$targetYear NEW RELEASES",
                            countText = if (yearItems.isNotEmpty()) "${yearItems.size} titles" else "",
                            palette = palette,
                            onSeeAll = if (yearItems.isNotEmpty()) { { section = "year" } } else null
                        )
                        when {
                            hubLoading -> CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                            yearItems.isEmpty() -> Text(
                                "No $targetYear releases found on the initial feed yet — browse All Categories or Search.",
                                color = palette.textMuted,
                                fontSize = 12.sp
                            )
                            else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(yearItems.take(18), key = { "yr_${it.id}" }) { item ->
                                    ProPosterTile(
                                        item = item,
                                        badge = targetYear,
                                        palette = palette,
                                        modifier = Modifier.width(136.dp),
                                        onFocus = {
                                            spotlightResume = null
                                            spotlightItem = item
                                        },
                                        onClick = { openPoster(item) }
                                    )
                                }
                            }
                        }

                        // 3. RECENTLY ADDED CONTENT
                        SectionHeaderRow(
                            title = "RECENTLY ADDED",
                            countText = if (recentItems.isNotEmpty()) "Latest updates" else "",
                            palette = palette,
                            onSeeAll = if (recentItems.isNotEmpty()) { { section = "recent" } } else null
                        )
                        when {
                            hubLoading -> CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                            hubError.isNotEmpty() -> Text(hubError, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                            recentItems.isEmpty() -> Text("No recent titles returned by this playlist.", color = palette.textMuted, fontSize = 12.sp)
                            else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recentItems.take(18), key = { "rec_${it.id}" }) { item ->
                                    ProPosterTile(
                                        item = item,
                                        badge = "NEW",
                                        palette = palette,
                                        modifier = Modifier.width(136.dp),
                                        onFocus = {
                                            spotlightResume = null
                                            spotlightItem = item
                                        },
                                        onClick = { openPoster(item) }
                                    )
                                }
                            }
                        }

                        // 4. FAVOURITES ROW (when present)
                        if (favList.isNotEmpty()) {
                            SectionHeaderRow(
                                title = "YOUR FAVOURITES",
                                countText = "${favList.size} saved",
                                palette = palette,
                                onSeeAll = { section = "favs" }
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(favList, key = { "fav_${it.id}" }) { fav ->
                                    val vod = fav.toVodItem()
                                    ProPosterTile(
                                        item = vod,
                                        badge = "\u2605",
                                        palette = palette,
                                        modifier = Modifier.width(136.dp),
                                        onFocus = {
                                            spotlightResume = null
                                            spotlightItem = vod
                                        },
                                        onClick = { openPoster(vod) }
                                    )
                                }
                            }
                        }

                        // 5. QUICK CATEGORY ACCESS CHIPS (in Aurum & Nocturne; Obsidian already has the full left drawer)
                        if (styleMode != VodProStyle.OBSIDIAN && categories.isNotEmpty()) {
                            SectionHeaderRow(
                                title = "BROWSE CATEGORIES",
                                countText = "${categories.size} genres",
                                palette = palette,
                                onSeeAll = { section = "cats" }
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(categories.take(20), key = { "cat_${it.id}" }) { cat ->
                                    ProPillButton(cat.title, palette, onClick = { openCategory(cat) })
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }

    // Top-level layout frame per chosen style
    when (styleMode) {
        VodProStyle.NOCTURNE -> {
            // Option 2: Velvet Nocturne Theatre (Top Pill Navigation + Full-Width Stage)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProPillButton("<", palette, onClick = onBack)
                    Text(tabTitle, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProNavChip("All", section == "home", palette) { section = "home" }
                        ProNavChip("Continue", section == "continue", palette) { section = "continue" }
                        ProNavChip(targetYear, section == "year", palette) { section = "year" }
                        ProNavChip("Recent", section == "recent", palette) { section = "recent" }
                        ProNavChip("Categories", section == "cats" || section == "category", palette) { section = "cats" }
                        ProNavChip("Favourites", section == "favs", palette) { section = "favs" }
                    }
                    ProSearchBox(
                        text = query,
                        placeholder = if (isSeries) "Search series…" else "Search movies…",
                        palette = palette,
                        focusRequester = searchFocus,
                        onChange = { query = it },
                        onSubmit = { runSearch() }
                    )
                    StyleBadgeButton(styleMode, palette) { showStylePicker = true }
                }
                StageBody(Modifier.weight(1f).fillMaxWidth())
            }
        }

        VodProStyle.OBSIDIAN -> {
            // Option 3: Obsidian Split-Drawer (210dp Readable Left Category Drawer + Main Content)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left 210dp Drawer
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.borderHairline, RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        ProPillButton("<", palette, onClick = onBack)
                        Column {
                            Text(tabTitle, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(account.name, color = palette.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    ProDrawerItem("\u2302  Home Overview", section == "home", palette) { section = "home" }
                    ProDrawerItem("\u25B6  Continue Watching", section == "continue", palette) { section = "continue" }
                    ProDrawerItem("\u2726  $targetYear Releases", section == "year", palette) { section = "year" }
                    ProDrawerItem("\u2605  Recently Added", section == "recent", palette) { section = "recent" }
                    ProDrawerItem("\u2665  Favourites", section == "favs", palette) { section = "favs" }

                    HorizontalDivider(color = palette.borderHairline, modifier = Modifier.padding(vertical = 4.dp))
                    Text("CATEGORIES", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(categories, key = { it.id }) { cat ->
                            ProDrawerItem(
                                label = cat.title,
                                selected = section == "category" && selectedCatId == cat.id,
                                palette = palette,
                                onClick = { openCategory(cat) }
                            )
                        }
                    }
                }

                // Right Content Area
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProSearchBox(
                            text = query,
                            placeholder = if (isSeries) "Search series…" else "Search movies…",
                            palette = palette,
                            focusRequester = searchFocus,
                            modifier = Modifier.weight(1f),
                            onChange = { query = it },
                            onSubmit = { runSearch() }
                        )
                        ProNavChip("All", section == "home", palette) { section = "home" }
                        ProNavChip(targetYear, section == "year", palette) { section = "year" }
                        ProNavChip("Recent", section == "recent", palette) { section = "recent" }
                        StyleBadgeButton(styleMode, palette) { showStylePicker = true }
                    }
                    StageBody(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }

        else -> {
            // Option 1: Aurum Cine-Glass Hub (Slim Left Quick-Access Rail + Gold Glass Stage)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Slim Left Rail (76dp)
                Column(
                    modifier = Modifier
                        .width(76.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.borderHairline, RoundedCornerShape(18.dp))
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (isSeries) "TV" else "VOD",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    ProRailButton("\u2302", "Home", section == "home", palette) { section = "home" }
                    ProRailButton("\u25B6", "Continue", section == "continue", palette) { section = "continue" }
                    ProRailButton("\u2726", targetYear, section == "year", palette) { section = "year" }
                    ProRailButton("\u2605", "Recent", section == "recent", palette) { section = "recent" }
                    ProRailButton("\u2665", "Favs", section == "favs", palette) { section = "favs" }
                    ProRailButton("\u2630", "Cats", section == "cats" || section == "category", palette) { section = "cats" }
                    ProRailButton("\uD83D\uDD0D", "Search", section == "search", palette) {
                        runCatching { searchFocus.requestFocus() }
                    }
                }

                // Main Content Stage
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProPillButton("<", palette, onClick = onBack)
                        Column {
                            Text(tabTitle, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text(account.name, color = palette.textMuted, fontSize = 11.sp, maxLines = 1)
                        }
                        Spacer(Modifier.weight(1f))
                        ProSearchBox(
                            text = query,
                            placeholder = if (isSeries) "Search series…" else "Search movies…",
                            palette = palette,
                            focusRequester = searchFocus,
                            onChange = { query = it },
                            onSubmit = { runSearch() }
                        )
                        StyleBadgeButton(styleMode, palette) { showStylePicker = true }
                    }

                    StageBody(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }

    if (showStylePicker) {
        VodStylePickerDialog(
            currentStyle = styleMode,
            onSelect = { chosen ->
                VodProStyle.set(context, chosen)
                showStylePicker = false
            },
            onDismiss = { showStylePicker = false }
        )
    }
}

@Composable
private fun NocturneSpotlightStage(
    item: VodItem?,
    resumeItem: HomeItem?,
    isSeries: Boolean,
    targetYear: String,
    palette: VodProPalette,
    onPrimary: () -> Unit,
    onDetails: () -> Unit
) {
    if (item == null) return
    val year = vodYearLabel(item)
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.borderHairline, shape)
    ) {
        RemoteThumb(
            url = item.poster,
            fallback = item.name,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.48f)
                .fillMaxHeight()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to palette.surface,
                        0.55f to palette.surface.copy(alpha = 0.94f),
                        1f to palette.surface.copy(alpha = 0.25f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .fillMaxHeight()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (resumeItem != null) "RESUME WATCHING" else if (year == targetYear) "$targetYear SPOTLIGHT" else "FEATURED",
                        color = palette.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp
                    )
                    if (year.isNotBlank()) {
                        Text("·  $year", color = palette.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    item.name,
                    color = palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.description.ifBlank {
                        if (resumeItem != null) formatRemainOrStopped(resumeItem)
                        else if (isSeries) "Open to explore seasons, episodes, and resume playback."
                        else "Open to view full details and stream instantly."
                    },
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProPillButton(
                    label = if (resumeItem != null) "\u25B6  Resume" else "\u25B6  Open",
                    palette = palette,
                    primary = true,
                    onClick = onPrimary
                )
                if (resumeItem != null) {
                    ProPillButton(
                        label = if (isSeries) "Seasons & Info" else "Details",
                        palette = palette,
                        onClick = onDetails
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: HomeItem,
    palette: VodProPalette,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {},
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) {
        if (focused) {
            bring.bringIntoView()
            onFocus()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val fraction = vodProgressFraction(item.positionMs, item.durationMs)
    val cleanTitle = if (item.kind == "series" && item.id.contains(":E")) {
        item.title.substringBeforeLast(" E").ifBlank { item.title }
    } else item.title

    Column(
        modifier = modifier
            .bringIntoViewRequester(bring)
            .clip(shape)
            .background(if (focused) palette.selectedSurface else palette.surface, shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRing else palette.borderHairline,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            RemoteThumb(
                url = item.thumb,
                fallback = cleanTitle,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1f to Color(0xE6050507)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    cleanTitle,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    formatRemainOrStopped(item),
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(palette.progressTrack)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50.dp))
                            .background(palette.progressFill)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProPosterTile(
    item: VodItem,
    badge: String?,
    palette: VodProPalette,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {},
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) {
        if (focused) {
            bring.bringIntoView()
            onFocus()
        }
    }
    val shape = RoundedCornerShape(12.dp)
    val year = vodYearLabel(item)

    Column(
        modifier = modifier
            .bringIntoViewRequester(bring)
            .clip(shape)
            .background(if (focused) palette.selectedSurface else palette.surface, shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRing else Color(0x18FFFFFF),
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
        ) {
            RemoteThumb(
                url = item.poster,
                fallback = item.name,
                modifier = Modifier.fillMaxSize()
            )
            if (!badge.isNullOrBlank()) {
                Text(
                    badge,
                    color = palette.badgeText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.badgeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.name,
            color = if (focused) palette.textPrimary else palette.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(year.ifBlank { "On demand" }, color = palette.textMuted.copy(alpha = 0.8f), fontSize = 9.sp)
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    countText: String,
    palette: VodProPalette,
    onSeeAll: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            if (countText.isNotBlank()) {
                Text("·  $countText", color = palette.textMuted, fontSize = 11.sp)
            }
        }
        if (onSeeAll != null) {
            ProPillButton("See all \u203A", palette, onClick = onSeeAll)
        }
    }
}

@Composable
private fun EmptyHubNotice(title: String, subtitle: String, palette: VodProPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.borderHairline, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = palette.textMuted, fontSize = 12.sp)
    }
}

@Composable
private fun ProCategoryTile(
    title: String,
    selected: Boolean,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(if (focused || selected) palette.selectedSurface else palette.surface, shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRing else if (selected) palette.accent else palette.borderHairline,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = if (focused || selected) palette.textPrimary else palette.textMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text("\u203A", color = palette.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProRailButton(
    icon: String,
    label: String,
    selected: Boolean,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected || focused) palette.selectedSurface else Color.Transparent, shape)
            .border(
                width = if (focused) 2.5.dp else if (selected) 1.dp else 0.dp,
                color = if (focused) palette.focusRing else if (selected) palette.accent else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(icon, color = if (selected || focused) palette.accent else palette.textPrimary, fontSize = 16.sp)
        Text(
            label,
            color = if (selected || focused) palette.textPrimary else palette.textMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProDrawerItem(
    label: String,
    selected: Boolean,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected || focused) palette.selectedSurface else Color.Transparent, shape)
            .border(
                width = if (focused) 2.5.dp else if (selected) 1.dp else 0.dp,
                color = if (focused) palette.focusRing else if (selected) palette.accent else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            label,
            color = if (selected || focused) palette.textPrimary else palette.textMuted,
            fontSize = 12.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProNavChip(
    label: String,
    selected: Boolean,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                when {
                    selected -> palette.accent.copy(alpha = 0.22f)
                    focused -> palette.selectedSurface
                    else -> palette.surface
                },
                shape
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) palette.focusRing else if (selected) palette.accent else palette.borderHairline,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (selected || focused) palette.textPrimary else palette.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun ProPillButton(
    label: String,
    palette: VodProPalette,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50.dp)
    Box(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(shape)
            .background(
                when {
                    primary -> palette.accent
                    focused -> palette.selectedSurface
                    else -> palette.surface
                },
                shape
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) palette.focusRing else if (primary) palette.accent else palette.borderHairline,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (primary) palette.onAccentText else palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProSearchBox(
    text: String,
    placeholder: String,
    palette: VodProPalette,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50.dp)
    Row(
        modifier = modifier
            .height(36.dp)
            .width(220.dp)
            .clip(shape)
            .background(palette.surface, shape)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) palette.focusRing else palette.borderHairline,
                shape = shape
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) {
                Text(placeholder, color = palette.textMuted, fontSize = 12.sp, maxLines = 1)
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
                    .focusRequester(focusRequester)
            )
        }
        Text(
            "Go",
            color = palette.accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .clickable(interactionSource = source, indication = null, onClick = onSubmit)
                .padding(start = 8.dp)
        )
    }
}

@Composable
private fun StyleBadgeButton(
    styleMode: String,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(palette.accent.copy(alpha = 0.16f), shape)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) palette.focusRing else palette.accent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(palette.focusRing)
        )
        Text(
            VodProStyle.shortLabel(styleMode),
            color = palette.accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun VodStylePickerDialog(
    currentStyle: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val currentPalette = VodProStyle.paletteFor(currentStyle)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(currentPalette.surface)
                .border(1.5.dp, currentPalette.accent, RoundedCornerShape(20.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "MOVIES & SERIES INTERFACE",
                color = currentPalette.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.8.sp
            )
            Text(
                "Choose your preferred layout",
                color = currentPalette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            VodProStyle.allStyles.forEach { style ->
                val p = VodProStyle.paletteFor(style)
                val selected = style == currentStyle
                val source = remember { MutableInteractionSource() }
                val focused by source.collectIsFocusedAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) p.selectedSurface else p.background)
                        .border(
                            width = if (focused) 3.dp else if (selected) 1.5.dp else 1.dp,
                            color = when {
                                focused -> p.focusRing
                                selected -> p.accent
                                else -> p.borderHairline
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable(interactionSource = source, indication = null) { onSelect(style) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(p.surface)
                            .border(2.dp, p.accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(p.focusRing))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(VodProStyle.label(style), color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(VodProStyle.caption(style), color = p.textMuted, fontSize = 10.sp, maxLines = 2)
                    }
                    if (selected) {
                        Text("ACTIVE", color = p.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                ProPillButton("Close", currentPalette, onClick = onDismiss)
            }
        }
    }
}

/**
 * Unified Detail screen for both Stalker Portals and Xtream Codes Movies/Series.
 * Surfaces full metadata, Favourite toggle, Play, View Seasons, and Resume card (when progress exists).
 */
@Composable
fun VodProDetailScreen(
    account: PortalAccount,
    tab: String,
    item: VodItem,
    onPlay: (PlaybackRequest) -> Unit,
    onViewSeasons: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val watch = remember(account.id) { WatchStore(context, account.id) }
    val palette = VodProStyle.paletteFor()
    val isSeries = tab == "series"
    val recordId = vodRecordId(item, isSeries)
    val record = vodRecordFor(account, item, isSeries)

    var details by remember(item.id) { mutableStateOf<MovieDetails?>(null) }
    var description by remember(item.id) { mutableStateOf(item.description) }
    var poster by remember(item.id) { mutableStateOf(item.poster) }
    var message by remember(item.id) { mutableStateOf("") }

    var stalkerSeasons by remember(item.id) { mutableStateOf<List<SeasonItem>>(emptyList()) }
    var xtreamSeasons by remember(item.id) { mutableStateOf<List<XtreamSeason>>(emptyList()) }

    val playAndReturn: (PlaybackRequest) -> Unit = { request ->
        if (PlaylistNav.returnScreen.isNotBlank()) PlaylistNav.screen = PlaylistNav.returnScreen
        onPlay(request)
    }

    LaunchedEffect(account.id, item.id, isSeries) {
        try {
            if (account.type == AccountType.XTREAM) {
                if (isSeries) {
                    val key = "${account.id}|${item.id}"
                    val (info, seasons) = VodHubMemory.xtreamSeries(key) ?: withContext(Dispatchers.IO) {
                        PlaylistSource.seriesDetails(account, item.id, item.poster)
                    }.also { VodHubMemory.saveXtreamSeries(key, it) }
                    details = info
                    xtreamSeasons = seasons
                    description = info.description.ifBlank { item.description }
                    poster = info.poster.ifBlank { item.poster }
                } else {
                    val info = withContext(Dispatchers.IO) { PlaylistSource.vodInfo(account, item.id) }
                    details = info
                    description = info.description.ifBlank { item.description }
                    poster = info.poster.ifBlank { item.poster }
                }
            } else {
                val (info, fallback, seasons) = withContext(Dispatchers.IO) {
                    val repo = PortalRepository()
                    val token = openPortalSession(account, repo)
                    val content = PortalContentRepository(repo)
                    val info = content.movieInfo(account, token, item.id)
                    val fallback = if (info.description.isBlank()) {
                        runCatching { content.search(account, token, if (isSeries) "series" else "vod", item.name) }
                            .getOrNull()?.firstOrNull { it.id == item.id }
                    } else null
                    val seasons = if (isSeries) {
                        runCatching { content.seasons(account, token, item.id, item.episodes) }.getOrDefault(emptyList())
                    } else emptyList()
                    Triple(info, fallback, seasons)
                }
                details = info
                stalkerSeasons = seasons
                description = info.description.ifBlank { fallback?.description ?: item.description }
                poster = info.poster.ifBlank { fallback?.poster ?: item.poster }
            }
        } catch (_: Exception) {
            // Buttons remain usable even if metadata fetch fails
        }
    }

    val movieResume = if (!isSeries) watch.positionFor(recordId) else 0L
    val lastEpisode = if (isSeries) watch.lastEpisodeFor(recordId) else null

    var favVersion by remember(item.id) { mutableIntStateOf(0) }
    val favourite = favVersion >= 0 && watch.isFavourite(record.id)

    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(220)
        runCatching { playFocus.requestFocus() }
    }

    val playScope = rememberCoroutineScope()

    fun playFirstSeriesEpisode() {
        playScope.launch {
            if (account.type == AccountType.XTREAM) {
                val list = xtreamSeasons.ifEmpty {
                    message = "Loading episodes…"
                    runCatching {
                        withContext(Dispatchers.IO) { PlaylistSource.seriesDetails(account, item.id, item.poster).second }
                    }.getOrDefault(emptyList()).also { xtreamSeasons = it }
                }
                val flat = list.flatMap { s -> s.episodes.map { s to it } }
                if (flat.isEmpty()) {
                    message = "No episodes were found for this series."
                    return@launch
                }
                message = ""
                val entries = flat.map { (season, ep) ->
                    unifiedPlayEntry(
                        account = account,
                        title = "${item.name} · S${season.number} E${ep.episodeNum}",
                        cmd = ep.url,
                        episode = ep.episodeNum,
                        record = vodEpisodeRecord(record, item.name, ep.episodeNum, season.title, ep.url, ep.url)
                    )
                }
                playAndReturn(PlaybackRequest(entries, 0, 0L, PlayerChoice.BUILT_IN))
            } else {
                val list = stalkerSeasons.ifEmpty {
                    message = "Loading episodes…"
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val repo = PortalRepository()
                            val token = openPortalSession(account, repo)
                            PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
                        }
                    }.getOrDefault(emptyList()).also { stalkerSeasons = it }
                }
                val first = list.firstOrNull()
                if (first == null || first.episodes.isEmpty()) {
                    message = "No episodes were found for this series."
                    return@launch
                }
                message = ""
                val label = seasonLabel(SeriesSeason(first.title, first.episodes, first.cmd), 0)
                val entries = first.episodes.map { e ->
                    unifiedPlayEntry(
                        account = account,
                        title = "${item.name} E$e",
                        cmd = first.cmd.ifBlank { item.cmd },
                        episode = e,
                        record = vodEpisodeRecord(record, item.name, e, label, first.cmd)
                    )
                }
                playAndReturn(PlaybackRequest(entries, 0, 0L, PlayerChoice.BUILT_IN))
            }
        }
    }

    val metaLine = listOfNotNull(
        details?.releaseDate?.takeIf { it.isNotBlank() } ?: vodYearLabel(item).takeIf { it.isNotBlank() },
        details?.duration?.takeIf { it.isNotBlank() }?.let { d -> if (d.all(Char::isDigit)) "$d min" else d },
        details?.genres?.takeIf { it.isNotBlank() },
        details?.ratings?.takeIf { it.isNotBlank() }
    ).joinToString("  ·  ")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        RemoteThumb(url = poster, fallback = item.name, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to palette.background.copy(alpha = 0.96f),
                        0.55f to palette.background.copy(alpha = 0.88f),
                        1f to palette.background.copy(alpha = 0.52f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProPillButton("<  Back", palette, onClick = onBack)

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                RemoteThumb(
                    url = poster,
                    fallback = item.name,
                    modifier = Modifier
                        .width(240.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, palette.borderHairline, RoundedCornerShape(14.dp))
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(item.name, color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    if (metaLine.isNotBlank()) {
                        Text(metaLine, color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProPillButton(
                            label = if (favourite) "\u2605  Favourited" else "\u2606  Favourite",
                            palette = palette,
                            onClick = {
                                watch.toggleFavourite(record)
                                favVersion++
                            }
                        )
                        if (isSeries) {
                            ProPillButton(
                                label = "\u25B6  Play S1 E1",
                                palette = palette,
                                primary = true,
                                focusRequester = playFocus,
                                onClick = { playFirstSeriesEpisode() }
                            )
                            ProPillButton(
                                label = "View Seasons",
                                palette = palette,
                                onClick = onViewSeasons
                            )
                        } else {
                            ProPillButton(
                                label = "\u25B6  Play",
                                palette = palette,
                                primary = true,
                                focusRequester = playFocus,
                                onClick = {
                                    playAndReturn(
                                        PlaybackRequest(
                                            listOf(unifiedPlayEntry(account, item.name, item.cmd, null, record)),
                                            0,
                                            0L,
                                            PlayerChoice.BUILT_IN
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // Resume card only when actual saved progress exists (> 5 seconds)
                    if (!isSeries && movieResume > 5_000L) {
                        DetailResumeBanner(
                            headline = "RESUME MOVIE",
                            detail = item.name,
                            subtext = "Stopped at ${formatWatchClock(movieResume)}",
                            palette = palette,
                            onClick = {
                                playAndReturn(
                                    PlaybackRequest(
                                        listOf(unifiedPlayEntry(account, item.name, item.cmd, null, record)),
                                        0,
                                        movieResume,
                                        PlayerChoice.BUILT_IN
                                    )
                                )
                            }
                        )
                    } else if (isSeries && lastEpisode != null && lastEpisode.positionMs > 5_000L) {
                        DetailResumeBanner(
                            headline = "RESUME SERIES",
                            detail = listOfNotNull(
                                lastEpisode.season.ifBlank { null },
                                lastEpisode.episode?.let { "Episode $it" }
                            ).joinToString("  ·  ").ifBlank { "Continue watching" },
                            subtext = formatRemainOrStopped(lastEpisode),
                            palette = palette,
                            onClick = { playAndReturn(continuePlaybackRequest(account, lastEpisode)) }
                        )
                    }

                    Text(
                        description.ifBlank { "Synopsis not available from this playlist." },
                        color = palette.textPrimary,
                        fontSize = 13.sp
                    )

                    details?.director?.takeIf { it.isNotBlank() }?.let {
                        Text("Director: $it", color = palette.textMuted, fontSize = 12.sp)
                    }
                    details?.cast?.takeIf { it.isNotBlank() }?.let {
                        Text("Cast: $it", color = palette.textMuted, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    if (message.isNotEmpty()) {
                        Text(message, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailResumeBanner(
    headline: String,
    detail: String,
    subtext: String,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth(0.65f)
            .clip(shape)
            .background(palette.selectedSurface, shape)
            .border(
                width = if (focused) 3.dp else 1.5.dp,
                color = if (focused) palette.focusRing else palette.accent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(headline, color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
        Text(detail, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(subtext, color = palette.textMuted, fontSize = 11.sp)
    }
}

/** Unified Seasons screen for Stalker & Xtream series. */
@Composable
fun VodProSeasonsScreen(
    account: PortalAccount,
    item: VodItem,
    onOpen: (Int) -> Unit,
    onBack: () -> Unit
) {
    val palette = VodProStyle.paletteFor()
    var stalkerSeasons by remember(item.id) { mutableStateOf<List<SeasonItem>>(emptyList()) }
    var xtreamSeasons by remember(item.id) { mutableStateOf<List<XtreamSeason>>(emptyList()) }
    var loading by remember(item.id) { mutableStateOf(true) }
    var error by remember(item.id) { mutableStateOf("") }

    LaunchedEffect(account.id, item.id) {
        loading = true
        error = ""
        try {
            if (account.type == AccountType.XTREAM) {
                val key = "${account.id}|${item.id}"
                val pair = VodHubMemory.xtreamSeries(key) ?: withContext(Dispatchers.IO) {
                    PlaylistSource.seriesDetails(account, item.id, item.poster)
                }.also { VodHubMemory.saveXtreamSeries(key, it) }
                xtreamSeasons = pair.second
            } else {
                stalkerSeasons = withContext(Dispatchers.IO) {
                    val repo = PortalRepository()
                    val token = openPortalSession(account, repo)
                    PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
                }
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not load seasons"
        }
        loading = false
    }

    val seasonRows: List<Pair<String, Int>> = if (account.type == AccountType.XTREAM) {
        xtreamSeasons.map { it.title to it.episodes.size }
    } else {
        stalkerSeasons.map { "Season ${it.number}" to it.episodes.size }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProPillButton("<  Back", palette, onClick = onBack)
            Column {
                Text(item.name, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Seasons", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        when {
            loading -> CircularProgressIndicator(color = palette.accent)
            error.isNotEmpty() -> Text(error, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            seasonRows.isEmpty() -> Text("No seasons returned for this series.", color = palette.textMuted, fontSize = 13.sp)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(seasonRows) { index, (title, count) ->
                    ProCategoryTile(
                        title = "$title  ·  $count episodes",
                        selected = false,
                        palette = palette,
                        onClick = { onOpen(index) }
                    )
                }
            }
        }
    }
}

/** Unified Episodes grid for Stalker & Xtream series. */
@Composable
fun VodProEpisodesScreen(
    account: PortalAccount,
    item: VodItem,
    seasonIndex: Int,
    onPlay: (PlaybackRequest) -> Unit,
    onBack: () -> Unit
) {
    val palette = VodProStyle.paletteFor()
    val record = vodRecordFor(account, item, isSeries = true)
    var stalkerSeason by remember(item.id, seasonIndex) { mutableStateOf<SeasonItem?>(null) }
    var xtreamSeason by remember(item.id, seasonIndex) { mutableStateOf<XtreamSeason?>(null) }
    var loading by remember(item.id, seasonIndex) { mutableStateOf(true) }
    var error by remember(item.id, seasonIndex) { mutableStateOf("") }

    LaunchedEffect(account.id, item.id, seasonIndex) {
        loading = true
        error = ""
        try {
            if (account.type == AccountType.XTREAM) {
                val key = "${account.id}|${item.id}"
                val pair = VodHubMemory.xtreamSeries(key) ?: withContext(Dispatchers.IO) {
                    PlaylistSource.seriesDetails(account, item.id, item.poster)
                }.also { VodHubMemory.saveXtreamSeries(key, it) }
                xtreamSeason = pair.second.getOrNull(seasonIndex)
                if (xtreamSeason == null) error = "This season isn't available."
            } else {
                val seasons = withContext(Dispatchers.IO) {
                    val repo = PortalRepository()
                    val token = openPortalSession(account, repo)
                    PortalContentRepository(repo).seasons(account, token, item.id, item.episodes)
                }
                stalkerSeason = seasons.getOrNull(seasonIndex)
                if (stalkerSeason == null) error = "This season isn't available."
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not load episodes"
        }
        loading = false
    }

    val subtitle = when {
        xtreamSeason != null -> "${xtreamSeason!!.title}  ·  ${xtreamSeason!!.episodes.size} episodes"
        stalkerSeason != null -> "Season ${stalkerSeason!!.number}  ·  ${stalkerSeason!!.episodes.size} episodes"
        else -> "Episodes"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProPillButton("<  Back", palette, onClick = onBack)
            Column {
                Text(item.name, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        when {
            loading -> CircularProgressIndicator(color = palette.accent)
            error.isNotEmpty() -> Text(error, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            xtreamSeason != null -> {
                val season = xtreamSeason!!
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(season.episodes, key = { _, ep -> ep.id }) { idx, ep ->
                        ProEpisodeTile(
                            title = "E${ep.episodeNum}  ·  ${ep.title}",
                            sub = ep.duration,
                            palette = palette,
                            onClick = {
                                val entries = season.episodes.map { x ->
                                    unifiedPlayEntry(
                                        account = account,
                                        title = "${item.name} · S${season.number} E${x.episodeNum}",
                                        cmd = x.url,
                                        episode = x.episodeNum,
                                        record = vodEpisodeRecord(record, item.name, x.episodeNum, season.title, x.url, x.url)
                                    )
                                }
                                onPlay(PlaybackRequest(entries, idx, 0L, PlayerChoice.BUILT_IN))
                            }
                        )
                    }
                }
            }
            stalkerSeason != null -> {
                val current = stalkerSeason!!
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(current.episodes) { idx, epNum ->
                        ProEpisodeTile(
                            title = "Episode $epNum",
                            sub = "",
                            palette = palette,
                            onClick = {
                                val label = seasonLabel(SeriesSeason(current.title, current.episodes, current.cmd), seasonIndex)
                                val entries = current.episodes.map { e ->
                                    unifiedPlayEntry(
                                        account = account,
                                        title = "${item.name} E$e",
                                        cmd = current.cmd.ifBlank { item.cmd },
                                        episode = e,
                                        record = vodEpisodeRecord(record, item.name, e, label, current.cmd)
                                    )
                                }
                                onPlay(PlaybackRequest(entries, idx, 0L, PlayerChoice.BUILT_IN))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProEpisodeTile(
    title: String,
    sub: String,
    palette: VodProPalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(shape)
            .background(if (focused) palette.selectedSurface else palette.surface, shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRing else palette.borderHairline,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            color = if (focused) palette.textPrimary else palette.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(sub, color = palette.accent, fontSize = 10.sp, maxLines = 1)
        }
    }
}
