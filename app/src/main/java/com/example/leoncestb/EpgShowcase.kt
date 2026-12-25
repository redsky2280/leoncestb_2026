package com.example.leoncestb

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// EPG colours. They sit here rather than in AppTheme, so the other screens keep their theme.
internal val EpgInk = Color(0xFF0C1014)
internal val EpgAmber = Color(0xFFF0A33A)
private val EpgRailBg = Color(0xFF080A0D)
private val EpgLine = Color(0xFF4A5566)
private val EpgLive = Color(0xFFE5484D)
private val EpgWhite = Color(0xFFF5F8FF)
private val EpgGrey = Color(0xFFB9C2CF)
private val EpgPalette = listOf(
    Color(0xFFF0A33A), Color(0xFF7FB3E6), Color(0xFF8BD3A8), Color(0xFFE6A0A0)
)

/**
 * Tile with a remote focus ring, used for every Catch-up button and card.
 * [framed] false draws no border at rest (used for the top-bar tabs and the poster cards).
 */
@Composable
fun EpgTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    framed: Boolean = true,
    center: Boolean = false,
    shape: Shape = RoundedCornerShape(10.dp),
    focusColor: Color = AppTheme.focus,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) EpgAmber else Color.Transparent, shape)
            .border(
                width = if (focused) 3.dp else if (framed) 1.dp else 0.dp,
                color = if (focused) focusColor else EpgLine,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = if (center) Alignment.Center else Alignment.TopStart
    ) {
        content()
    }
}

/** Artwork when the portal or playlist has it. Otherwise a colour block with the title's first letter. */
@Composable
private fun EpgPoster(item: PlaylistItem, colorIndex: Int, modifier: Modifier, letterSize: TextUnit) {
    if (item.logo.isNotBlank()) {
        RemoteThumb(url = item.logo, fallback = item.title, modifier = modifier)
    } else {
        Box(
            modifier = modifier.background(EpgPalette[colorIndex % EpgPalette.size]),
            contentAlignment = Alignment.Center
        ) {
            Text(
                item.title.take(1).uppercase(),
                color = EpgInk,
                fontSize = letterSize,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** The slim icon rail on the left of the page, as in the reference. Display only. */
@Composable
fun EpgRail() {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(64.dp)
            .background(EpgRailBg)
            .padding(vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(EpgAmber),
            contentAlignment = Alignment.Center
        ) {
            Text("II", color = EpgInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        listOf("⌂", "◎", "★", "▤", "▦").forEachIndexed { i, glyph ->
            Text(glyph, color = if (i == 0) EpgWhite else EpgGrey, fontSize = 16.sp)
        }
    }
}

/** The top bar: wordmark, category tabs with an amber underline on the chosen tab, and display-only icons. */
@Composable
fun EpgTopBar(
    tabs: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 56.dp, end = 28.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        Text("LeonceSTB+", color = EpgAmber, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        tabs.forEach { tab ->
            val on = tab == selected
            EpgTile(
                onClick = { onSelect(tab) },
                framed = false,
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Column {
                    Text(
                        tab,
                        color = if (on) EpgWhite else EpgGrey,
                        fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium
                    )
                    Box(
                        Modifier
                            .height(2.dp)
                            .width(28.dp)
                            .background(if (on) EpgAmber else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("⌕", color = EpgGrey, fontSize = 18.sp)
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(EpgGrey),
            contentAlignment = Alignment.Center
        ) {
            Text("L", color = EpgInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Hero banner: full width, the artwork fading into the dark page, with the featured item's text and buttons. */
@Composable
fun EpgHeroBanner(
    item: PlaylistItem,
    colorIndex: Int,
    isFavourite: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onWatch: (PlaylistItem) -> Unit,
    onFavourite: (PlaylistItem) -> Unit
) {
    val live = item.kind == "live"
    val tag = if (live) EpgLive else EpgAmber
    val subtitle = buildString {
        append(if (live) "Live channel" else if (item.kind == "series") "Series" else "Movie")
        if (item.categoryId.isNotBlank()) append("  ·  ").append(item.categoryId)
        if (item.catchupDays > 0) append("  ·  Replay ${item.catchupDays} days")
    }

    Box(modifier = Modifier.fillMaxWidth().height(380.dp)) {
        if (item.logo.isNotBlank()) {
            RemoteThumb(url = item.logo, fallback = item.title, modifier = Modifier.fillMaxSize())
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(EpgPalette[colorIndex % EpgPalette.size].copy(alpha = 0.3f))
            )
        }
        // Fade from the left and from the bottom, so the text reads and the image melts into the page.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(EpgInk, EpgInk.copy(alpha = 0.75f), Color.Transparent))
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, EpgInk))
            )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 56.dp, end = 240.dp, bottom = 36.dp)
        ) {
            Text(
                if (live) "• Live" else if (item.kind == "series") "• Series" else "• Movie",
                color = tag,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .border(1.dp, tag, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                item.title,
                color = EpgWhite,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Text(subtitle, color = EpgGrey, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EpgTile(
                    onClick = { onWatch(item) },
                    selected = true,
                    center = true,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 11.dp)
                ) {
                    Text("Watch Now", color = EpgInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                EpgTile(
                    onClick = { onFavourite(item) },
                    center = true,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Text(if (isFavourite) "✓" else "+", color = EpgWhite, fontSize = 20.sp)
                }
            }
        }

        // Round arrows at the bottom right, as in the reference.
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EpgTile(
                onClick = onPrev,
                center = true,
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(38.dp)
            ) { Text("‹", color = EpgWhite, fontSize = 18.sp) }
            EpgTile(
                onClick = onNext,
                center = true,
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(38.dp)
            ) { Text("›", color = EpgWhite, fontSize = 18.sp) }
        }
    }
}

/** Row of tall poster cards. The focused card gets the amber ring from the reference. */
@Composable
fun EpgRecentRow(list: List<PlaylistItem>, onPlay: (PlaylistItem) -> Unit, onNearEnd: () -> Unit = {}) {
    val state = rememberLazyListState()
    // Tells the page when the viewer is within 3 cards of the end, so the next 10 can appear.
    LaunchedEffect(list.size) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last -> if (list.isNotEmpty() && last >= list.size - 3) onNearEnd() }
    }
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().height(236.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(list, key = { _, entry -> entry.id }) { index, entry ->
            EpgTile(
                onClick = { onPlay(entry) },
                framed = false,
                focusColor = EpgAmber,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.width(140.dp)
            ) {
                Column {
                    EpgPoster(
                        item = entry,
                        colorIndex = index,
                        modifier = Modifier.width(140.dp).height(200.dp).clip(RoundedCornerShape(12.dp)),
                        letterSize = 34.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        entry.title,
                        color = EpgGrey,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(140.dp).padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Recently Added for the EPG. Playlists use the playlist's own list. Stalker portals use the same
 * recently-added call as the Home screen, and keep each record so Play uses the portal's own playback path.
 */
fun loadEpgRecent(account: PortalAccount): Pair<List<PlaylistItem>, Map<String, HomeItem>> {
    if (account.type != AccountType.STALKER) {
        return PlaylistSource.recentItems(account) to emptyMap()
    }
    val repo = PortalRepository()
    val content = PortalContentRepository(repo)
    val token = openPortalSession(account, repo)
    val records = content.recentlyAdded(account, token, "vod")
        .take(20)
        .map { vodRecord(it, null, "vod") }
    val items = records.map { PlaylistItem(id = it.id, title = it.title, logo = it.thumb, kind = "movie") }
    return items to records.associateBy { it.id }
}

/** A Stalker title for the merged hero: the portal it came from, its playable record, and its added time. */
data class PortalNewest(
    val account: PortalAccount,
    val item: PlaylistItem,
    val record: HomeItem,
    val added: Long,
    val year: String = "",
    val vod: VodItem? = null
)

/** One page of the newest titles from one Stalker portal. An empty list means that portal has no more pages. */
fun loadStalkerPage(account: PortalAccount, type: String, page: Int): List<PortalNewest> {
    val repo = PortalRepository()
    val content = PortalContentRepository(repo)
    val token = openPortalSession(account, repo)
    val isSeries = type == "series"
    return content.recentlyAddedPage(account, token, type, page).map { v ->
        val key = "${account.id}:${v.id}"
        val record = vodRecord(v, null, if (isSeries) "series" else "vod").copy(id = key, accountId = account.id)
        PortalNewest(
            account = account,
            item = PlaylistItem(
                id = key,
                title = v.name,
                logo = v.poster,
                kind = if (isSeries) "series" else "movie"
            ),
            record = record,
            added = addedMillis(v.added)
        )
    }
}

/**
 * One page of a Stalker portal's recent titles, kept only where [keep] accepts it. Returns how many titles the page
 * held (0 means the portal has no more pages), and the kept ones.
 */
fun loadStalkerPageFiltered(
    account: PortalAccount,
    type: String,
    page: Int,
    keep: (VodItem) -> Boolean
): Pair<Int, List<PortalNewest>> {
    val repo = PortalRepository()
    val content = PortalContentRepository(repo)
    val token = openPortalSession(account, repo)
    val isSeries = type == "series"
    val raw = content.recentlyAddedPage(account, token, type, page)
    val kept = raw.filter(keep).map { v ->
        val key = "${account.id}:${v.id}"
        val record = vodRecord(v, null, if (isSeries) "series" else "vod").copy(id = key, accountId = account.id)
        PortalNewest(
            account = account,
            item = PlaylistItem(id = key, title = v.name, logo = v.poster, kind = if (isSeries) "series" else "movie"),
            record = record,
            added = addedMillis(v.added),
            year = v.year,
            vod = v
        )
    }
    return raw.size to kept
}

/** Reads a portal's added time: a Unix time (seconds or milliseconds), or a date and time text. 0 if unknown. */
internal fun addedMillis(raw: String): Long {
    raw.trim().toLongOrNull()?.let { return if (it < 10_000_000_000L) it * 1000L else it }
    for (pattern in listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")) {
        try {
            return java.text.SimpleDateFormat(pattern, java.util.Locale.US).parse(raw.trim())?.time ?: 0L
        } catch (e: Exception) {
            // Try the next format.
        }
    }
    return 0L
}
