package com.example.leoncestb

import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One thing the app remembers: a channel, movie, or episode. */
data class HomeItem(
    val id: String,
    val title: String,
    val thumb: String,
    val kind: String,          // "live", "vod", or "series"
    val cmd: String,
    val episode: Int? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L,
    // Series only: the season the episode belongs to, for example "Season 2".
    val season: String = "",
    // The season's own stream command, so a resumed episode plays from its own season.
    val seasonCmd: String = "",
    // The synopsis from the portal, kept so the title page can show it from Continue watching and Recently watched.
    val description: String = "",
    // The playlist this favourite belongs to, so favourites travel with their playlist.
    val accountId: String = ""
)

fun liveRecord(ch: PortalChannel): HomeItem =
    HomeItem(id = ch.id, title = ch.name, thumb = ch.logo, kind = "live", cmd = ch.command)

fun vodRecord(v: VodItem, episode: Int?, kind: String): HomeItem =
    HomeItem(
        id = if (episode == null) v.id else "${v.id}:E$episode",
        title = if (episode == null) v.name else "${v.name} E$episode",
        thumb = v.poster,
        kind = kind,
        cmd = v.cmd,
        episode = episode
    )

/** Builds a playlist that plays one remembered item, resuming where it stopped. */
fun playbackFor(item: HomeItem, portal: PortalAccount): PlaybackRequest {
    val entry = PlaylistEntry(item.title, record = item) {
        withContext(Dispatchers.IO) {
            val repo = PortalRepository()
            val content = PortalContentRepository(repo)
            val token = openPortalSession(portal, repo)
            if (item.kind == "live") {
                repo.streamFor(portal, token, item.cmd, item.id)
            } else {
                // A series with no chosen episode starts at episode 1, as the series page's Play does.
                val episode = item.episode ?: if (item.kind == "series") 1 else null
                content.playLink(portal, token, item.seasonCmd.ifBlank { item.cmd }, episode)
            }
        }
    }
    return PlaybackRequest(listOf(entry), 0, item.positionMs)
}

/** Saves recently watched items, playback positions, and favourite channels on the device. */
/** The history file of the account that is selected now. */
private fun prefsNameFor(context: Context, accountId: String? = null): String {
    val active = accountId?.takeIf { it.isNotBlank() }
        ?: PortalStorage(context).getPortals().firstOrNull { it.isActive }?.id
        ?: "none"
    return "leonce_watch_$active"
}

class WatchStore(context: Context, accountId: String? = null) {
    // Each saved account keeps its own watch history, favourites, and resume points.
    private val prefs = context.getSharedPreferences(prefsNameFor(context, accountId), Context.MODE_PRIVATE)

    fun recent(): List<HomeItem> = readList(KEY_RECENT)

    fun continueWatching(): List<HomeItem> =
        readList(KEY_PROGRESS)
            .filter { it.positionMs > 0L }
            .sortedByDescending { it.updatedAt }

    fun favourites(): List<HomeItem> = readList(KEY_FAVS)

    /** Takes a title out of Continue Watching, so it counts as finished. */
    fun markCompleted(id: String) {
        writeList(KEY_PROGRESS, readList(KEY_PROGRESS).filterNot { it.id == id })
    }

    fun isFavourite(id: String): Boolean = favourites().any { it.id == id }

    /** Every favourite id, read once, so a screen can check many items without reading the list each time. */
    fun favouriteIds(): Set<String> = favourites().map { it.id }.toSet()

    /** The most recently watched episode of a series, with its saved position. */
    fun lastEpisodeFor(seriesId: String): HomeItem? =
        readList(KEY_PROGRESS)
            .filter { it.id.startsWith("$seriesId:E") }
            .maxByOrNull { it.updatedAt }

    /** Saved playback position for an item, or 0 if there is none. */
    fun positionFor(id: String): Long =
        readList(KEY_PROGRESS).firstOrNull { it.id == id }?.positionMs ?: 0L

    fun addRecent(item: HomeItem) {
        val list = recent().filterNot { it.id == item.id }.toMutableList()
        list.add(0, item.copy(updatedAt = System.currentTimeMillis()))
        writeList(KEY_RECENT, list.take(20))
    }

    fun saveProgress(item: HomeItem, positionMs: Long, durationMs: Long) {
        if (item.kind == "live") return
        // Treat 95% or more as finished, so it leaves Continue watching.
        val finished = durationMs > 0L && positionMs >= durationMs * 95 / 100
        val list = readList(KEY_PROGRESS).filterNot { it.id == item.id }.toMutableList()
        if (!finished) {
            list.add(
                0,
                item.copy(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        writeList(KEY_PROGRESS, list.take(30))
    }

    /** The favourites that belong to one playlist. */
    fun favouritesFor(accountId: String): List<HomeItem> = favourites().filter { it.accountId == accountId }

    /** Adds favourites received with a playlist, skipping any already saved for that playlist. */
    fun addFavourites(items: List<HomeItem>) {
        val list = favourites().toMutableList()
        items.forEach { item ->
            if (list.none { it.id == item.id && it.accountId == item.accountId }) list.add(item)
        }
        writeList(KEY_FAVS, list)
    }

    fun toggleFavourite(item: HomeItem) {
        val list = favourites().toMutableList()
        val index = list.indexOfFirst { it.id == item.id }
        if (index >= 0) list.removeAt(index) else list.add(item)
        writeList(KEY_FAVS, list)
    }

    private fun readList(key: String): List<HomeItem> {
        return try {
            val arr = JSONArray(prefs.getString(key, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                HomeItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    thumb = o.optString("thumb"),
                    kind = o.optString("kind"),
                    cmd = o.optString("cmd"),
                    episode = if (o.has("episode")) o.optInt("episode") else null,
                    positionMs = o.optLong("pos"),
                    durationMs = o.optLong("dur"),
                    updatedAt = o.optLong("ts"),
                    season = o.optString("season"),
                    seasonCmd = o.optString("seasonCmd"),
                    description = o.optString("desc"),
                    accountId = o.optString("acc")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeList(key: String, list: List<HomeItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val o = JSONObject()
            o.put("id", item.id)
            o.put("title", item.title)
            o.put("thumb", item.thumb)
            o.put("kind", item.kind)
            o.put("cmd", item.cmd)
            item.episode?.let { o.put("episode", it) }
            if (item.accountId.isNotEmpty()) o.put("acc", item.accountId)
            o.put("pos", item.positionMs)
            o.put("dur", item.durationMs)
            o.put("ts", item.updatedAt)
            if (item.season.isNotEmpty()) o.put("season", item.season)
            if (item.seasonCmd.isNotEmpty()) o.put("seasonCmd", item.seasonCmd)
            if (item.description.isNotEmpty()) o.put("desc", item.description)
            arr.put(o)
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    companion object {
        private const val KEY_RECENT = "recent"
        private const val KEY_PROGRESS = "progress"
        private const val KEY_FAVS = "favs"
    }
}

private val HPanel get() = AppTheme.panel
private val HAccent get() = AppTheme.accent
private val HWhite = Color(0xFFF5F8FF)
private val HMuted = Color(0xFF8C9BB2)

private fun kindLabel(kind: String): String = when (kind) {
    "live" -> "Live TV"
    "series" -> "Series"
    else -> "Movie"
}

/** The Home previews: Continue watching, Recently watched, Favourite channels, Recently added. */
@Composable
fun HomePreviews(
    onPlay: (PlaybackRequest) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSeries: (VodItem) -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember { WatchStore(context) }
    val storage = remember { PortalStorage(context) }
    val portal = storage.getPortals().firstOrNull { it.isActive }


    val continueList = remember { store.continueWatching() }
    val recentList = remember { store.recent() }
    val favList = remember { store.favourites() }

    var added by remember(portal?.id) { mutableStateOf<List<HomeItem>>(emptyList()) }
    var addedLoading by remember(portal?.id) { mutableStateOf(portal != null) }
    var addedError by remember(portal?.id) { mutableStateOf("") }

    LaunchedEffect(portal?.id) {
        val p = portal ?: return@LaunchedEffect
        addedLoading = true
        addedError = ""
        try {
            added = withContext(Dispatchers.IO) {
                val repo = PortalRepository()
                val content = PortalContentRepository(repo)
                val token = openPortalSession(p, repo)
                val movies = content.recentlyAdded(p, token, "vod")
                    .take(8)
                    .map { vodRecord(it, null, "vod") }
                val series = content.recentlyAdded(p, token, "series")
                    .take(8)
                    .map { vodRecord(it, null, "series") }
                movies + series
            }
        } catch (e: Exception) {
            addedError = e.message ?: "Could not load recent additions"
        }
        addedLoading = false
    }

    fun play(item: HomeItem) {
        val p = portal ?: return
        onPlay(playbackFor(item, p))
    }

    // A tap on Continue watching, Recently watched, Favourites or Recently added opens the same page as the playlist:
    // a Stalker movie or series opens its own page; anything else plays as before.
    fun openHomeItem(tapped: HomeItem) {
        val active = portal
        if (active != null && (active.type == AccountType.STALKER || active.type == AccountType.XTREAM) &&
            (tapped.kind == "series" || tapped.kind == "vod")
        ) {
            openStalkerTitle(tapped, active)
            onNavigate("Playlist")
        } else if (tapped.kind == "series") {
            onOpenSeries(seriesTarget(tapped))
        } else {
            play(tapped)
        }
    }

    if (portal == null) {
        Text(
            "Add a portal in Accounts to see your previews here.",
            color = HMuted,
            fontSize = 13.sp
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            PreviewRow(
                title = "Continue watching",
                list = continueList,
                emptyText = "Movies and episodes you start will appear here, with your place saved.",
                showProgress = true,
                onTap = { tapped -> openHomeItem(tapped) }
            )

            PreviewRow(
                title = "Recently watched",
                list = recentList,
                emptyText = "Channels, movies and episodes you play will appear here.",
                onTap = { tapped -> openHomeItem(tapped) }
            )

            PreviewRow(
                title = "Favourite channels",
                list = favList,
                emptyText = "Open Live TV and tap Add to favourites on a channel.",
                onTap = { tapped -> openHomeItem(tapped) }
            )

            PreviewRow(
                title = "Recently added",
                list = added,
                emptyText = when {
                    addedError.isNotEmpty() -> addedError
                    addedLoading -> "Loading..."
                    else -> "No recent additions found."
                },
                onTap = { item -> openHomeItem(item) }
            )
        }
    }
}

@Composable
private fun PreviewRow(
    title: String,
    list: List<HomeItem>,
    emptyText: String,
    showProgress: Boolean = false,
    onTap: (HomeItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(),
            color = HAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        if (list.isEmpty()) {
            Text(emptyText, color = HMuted, fontSize = 12.sp)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list) { item ->
                    PreviewCard(
                        item = item,
                        showProgress = showProgress,
                        onClick = { onTap(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(item: HomeItem, showProgress: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val cardShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier
            .width(150.dp)
            .clip(cardShape)
            .background(HPanel, cardShape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AppTheme.focus else Color.Transparent,
                shape = cardShape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(6.dp)
    ) {
        RemoteThumb(
            url = item.thumb,
            fallback = item.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
        )

        if (showProgress && item.durationMs > 0L) {
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth(),
                color = HAccent
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            item.title,
            color = HWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(kindLabel(item.kind), color = HMuted, fontSize = 10.sp)
    }
}

/** The series page for a series thumbnail: the series itself, not one of its episodes. */
fun seriesTarget(item: HomeItem): VodItem = VodItem(
    // Stalker series records look like "series:<id>:E5"; the series page needs just the <id>.
    id = item.id.removePrefix("series:").substringBefore(":E"),
    name = item.title.substringBeforeLast(" E").ifBlank { item.title },
    cmd = item.cmd,
    description = "",
    episodes = emptyList(),
    poster = item.thumb
)

/** Set when a series thumbnail on Home is opened; the Home page then shows that series' page. */
object SeriesOpen {
    var target by mutableStateOf<VodItem?>(null)
}

/** The playlist that is active, used to tag a favourite with the playlist it was added from. */
fun activeAccountId(context: Context): String =
    PortalStorage(context).getPortals().firstOrNull { it.isActive }?.id ?: ""
