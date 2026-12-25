package com.example.leoncestb

import androidx.compose.animation.Crossfade
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import org.json.JSONObject
import org.json.JSONArray
import android.content.Context
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import androidx.compose.foundation.horizontalScroll

// Colours from the NOCTURNE reference.
private val CinePage = Color(0xFF101820)
private val CineText = Color(0xFFFFFFFF)
private val CineSecondary = Color(0xFFD0D6DC)
private val CineMuted = Color(0xFF64717B)
private val CinePrimary = Color(0xFFF0F0F0)
private val CinePrimaryText = Color(0xFF17202A)

// Colours of the Stalker portal grid, so the cards look the same.
private val GridCard = Color(0xFF151F30)
private val GridSelected = Color(0xFF192F4A)
private val GridWhite = Color(0xFFF5F8FF)
private val GridMuted = Color(0xFF8C9BB2)

private const val FIRST_SHOW = 6
private const val ROW_STEP = 6

/** The New Release rows add this many posters each time the viewer reaches the end. */
private const val NEW_RELEASE_STEP = 6
private const val HERO_COUNT = 5

/** At most this many portal categories are read for each streaming service row. */
private const val MAX_SERVICE_CATEGORIES = 3

/** Every row has this height, so a row never grows or shrinks while its titles change. */
private val ROW_HEIGHT = 310.dp

/** Rows load one at a time. */
internal val rowLoadLock = Mutex()

/** A row in the link chain: its focus target, and whether it has titles to show. */
private class RowLink(val anchor: FocusRequester, val filled: Boolean)

/** A DE tag ("DE|", "DE -") and a language tag (EN-, ENG|, English:, NL|, GR|, FR|, MULTI|) in the same title: left out. */
private val DeTag = Regex("(^|[^A-Za-z])DE\\s*[|:-]", RegexOption.IGNORE_CASE)
private val LanguageTag = Regex("(EN|ENG|ENGLISH|NL|GR|FR|MULTI)\\s*[-|:]", RegexOption.IGNORE_CASE)
private fun hasBothDeAndLanguage(name: String): Boolean = DeTag.containsMatchIn(name) && LanguageTag.containsMatchIn(name)

/** A title that contains "MULTI|" anywhere ("MULTI |" too). */
private val MultiAnywhere = Regex("MULTI\\s*\\|", RegexOption.IGNORE_CASE)

/** New Release: MULTI| and the current year (2026). */
private val newReleaseKeep: (VodItem) -> Boolean = { v ->
    MultiAnywhere.containsMatchIn(v.name) && (v.name.contains("2026") || v.year.startsWith("2026"))
}

/** Series New Release: an approved prefix and the 2026 year. */
private val newSeriesKeep: (VodItem) -> Boolean = { v ->
    v.name.contains("2026") || v.year.startsWith("2026")
}

/** A series row from the portal's categories: the category names that match the words. */
private data class ServiceSpec(val title: String, val key: String, val words: List<String>, val allWords: Boolean = false) {
    fun matches(categoryTitle: String): Boolean =
        if (allWords) words.all { categoryTitle.contains(it, ignoreCase = true) }
        else words.any { categoryTitle.contains(it, ignoreCase = true) }
}

private val ServiceRows: List<ServiceSpec> = emptyList()

/** You Might Have Missed: MULTI|, whatever the year. */
private val missedKeep: (VodItem) -> Boolean = { v -> MultiAnywhere.containsMatchIn(v.name) }
private const val ROW_CAP = 50

/**
 * The language prefixes Catch-Up keeps: EN-, ENG|, English:, NL|, GR|, FR| and MULTI|. The spacing is free: "MULTI |" also matches.
 */
private val LanguagePrefix = Regex("^\\s*(EN|ENG|ENGLISH|NL|GR|FR|MULTI)\\s*[-|:]", RegexOption.IGNORE_CASE)

/**
 * How many days back a series counts as recently updated. A series whose portal "added" date falls in this window
 * is kept even when its year is old, so a new episode of an old series appears in Catch-Up.
 */
private const val SERIES_RECENT_DAYS = 30L

/**
 * A title is kept when it has a language prefix, when it has the current year (2026), or, for a series, when the
 * portal's "added" date is within SERIES_RECENT_DAYS.
 */
private fun keepTitle(name: String, year: String, addedMs: Long, isSeries: Boolean): Boolean {
    if (LanguagePrefix.containsMatchIn(name) || year.startsWith("2026")) return true
    if (!isSeries || addedMs <= 0L) return false
    val windowMs = SERIES_RECENT_DAYS * 24L * 60L * 60L * 1000L
    return System.currentTimeMillis() - addedMs <= windowMs
}

/** One title in a row: the playlist item, its playable record, and the account it plays through. */
internal data class CatalogEntry(
    val item: PlaylistItem,
    val record: HomeItem,
    val account: PortalAccount?,
    val year: String = "",
    val added: Long = 0L,
    val vod: VodItem? = null
)

/** A row's list: what has been fetched, how many are shown, and the paging state. Capped at 20. */
internal class RowFeed {
    var items by mutableStateOf<List<CatalogEntry>>(emptyList())
    var visible by mutableStateOf(5)
    var nextPage by mutableStateOf(1)
    var done by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var revealing by mutableStateOf(false)
    val catPages = HashMap<String, Int>()
    val catDone = HashSet<String>()
    var loadedAt by mutableStateOf(0L)
    var key: String = ""
    var queued: Boolean = false

    /** Starts the row again from the newest titles, but keeps the titles already on screen. */
    fun refreshFromStart() {
        nextPage = 1
        done = false
        catPages.clear()
        catDone.clear()
    }

    /** Clears the row so it loads again from the newest titles. */
    fun reset() {
        items = emptyList()
        visible = FIRST_SHOW
        nextPage = 1
        done = false
        catPages.clear()
        catDone.clear()
        loadedAt = 0L
    }
}

/** Series rows are reloaded from the newest titles when the Series tab opens, if they were loaded longer ago. */
private const val SERIES_REFRESH_MS = 5L * 60L * 1000L

/** The Catch-Up screen's place, kept while a title plays, so closing the player returns to the same step. */
internal object CatchUpReturn {
    var pendingReturn = false
    var tab = "Movies"
    var detail: CatalogEntry? = null
    var detailScreen = "detail"
    var scrollValue = 0
    var seasonIndex = 0
}

/** Catch-Up rows kept in memory for the life of the app, so reopening Catch-Up shows them without reloading. */
internal fun vodToJson(v: VodItem): JSONObject = JSONObject()
    .put("id", v.id).put("name", v.name).put("cmd", v.cmd).put("description", v.description)
    .put("episodes", JSONArray(v.episodes)).put("poster", v.poster).put("added", v.added).put("year", v.year)

internal fun vodFromJson(o: JSONObject): VodItem {
    val arr = o.optJSONArray("episodes")
    val eps = (0 until (arr?.length() ?: 0)).map { arr!!.getInt(it) }
    return VodItem(
        id = o.optString("id"), name = o.optString("name"), cmd = o.optString("cmd"),
        description = o.optString("description"), episodes = eps, poster = o.optString("poster"),
        added = o.optString("added"), year = o.optString("year")
    )
}

internal object CatchUpMemory {
    private val feeds = HashMap<String, RowFeed>()
    private val categoryCache = HashMap<String, List<PortalCategory>>()
    private var appContext: Context? = null
    private const val PREFS = "catchup_rows"

    fun attach(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    /** The row for [key]. A row saved on the device is restored, so it shows straight away. */
    fun feed(key: String): RowFeed = synchronized(feeds) {
        feeds.getOrPut(key) { RowFeed().also { it.key = key; restore(it) } }
    }

    /** The portal's own title data (episode list included) for a title already loaded in a Catch-Up row, if there is one. */
    fun findVod(itemId: String): VodItem? = synchronized(feeds) {
        feeds.values.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.item.id == itemId }?.vod
    }

    /** Saves a row's titles on the device, so reopening the app shows them without waiting for the portal. */
    fun persist(feed: RowFeed) {
        val ctx = appContext ?: return
        val arr = JSONArray()
        feed.items.forEach { arr.put(encode(it)) }
        val json = JSONObject().put("loadedAt", feed.loadedAt).put("items", arr).toString()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(feed.key, json).apply()
    }

    private fun restore(feed: RowFeed) {
        val ctx = appContext ?: return
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(feed.key, null) ?: return
        try {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("items") ?: return
            val accounts = PortalStorage(ctx).getPortals()
            val list = mutableListOf<CatalogEntry>()
            for (i in 0 until arr.length()) {
                decode(arr.getJSONObject(i), accounts)?.let { list.add(it) }
            }
            feed.items = list.filterNot { hasBothDeAndLanguage(it.item.title) }
            feed.loadedAt = obj.optLong("loadedAt", 0L)
            feed.visible = minOf(FIRST_SHOW, list.size)
            feed.refreshFromStart()
        } catch (e: Exception) {
            // A damaged saved row is ignored; the portal is asked again.
        }
    }

    private fun encode(e: CatalogEntry): JSONObject {
        val r = e.record
        return JSONObject()
            .put("id", e.item.id).put("title", e.item.title).put("logo", e.item.logo)
            .put("kind", e.item.kind).put("url", e.item.url)
            .put("year", e.year).put("added", e.added).put("account", e.account?.id ?: "")
            .put("rid", r.id).put("rtitle", r.title).put("rthumb", r.thumb).put("rkind", r.kind)
            .put("rcmd", r.cmd).put("repisode", r.episode ?: -1).put("rpos", r.positionMs)
            .put("rdur", r.durationMs).put("rupd", r.updatedAt).put("rseason", r.season)
            .put("rseasoncmd", r.seasonCmd).put("rdesc", r.description).put("raccount", r.accountId).also { o -> e.vod?.let { o.put("vod", vodToJson(it)) } }
    }

    private fun decode(o: JSONObject, accounts: List<PortalAccount>): CatalogEntry? {
        val acc = accounts.firstOrNull { it.id == o.optString("account") } ?: return null
        val ep = o.optInt("repisode", -1)
        return CatalogEntry(
            item = PlaylistItem(
                id = o.optString("id"),
                title = o.optString("title"),
                logo = o.optString("logo"),
                kind = o.optString("kind"),
                url = o.optString("url")
            ),
            record = HomeItem(
                id = o.optString("rid"),
                title = o.optString("rtitle"),
                thumb = o.optString("rthumb"),
                kind = o.optString("rkind"),
                cmd = o.optString("rcmd"),
                episode = if (ep < 0) null else ep,
                positionMs = o.optLong("rpos"),
                durationMs = o.optLong("rdur"),
                updatedAt = o.optLong("rupd"),
                season = o.optString("rseason"),
                seasonCmd = o.optString("rseasoncmd"),
                description = o.optString("rdesc"),
                accountId = o.optString("raccount")
            ),
            account = acc,
            year = o.optString("year"),
            added = o.optLong("added"),
            vod = o.optJSONObject("vod")?.let { vodFromJson(it) }
        )
    }

    /** The portal's series categories, loaded once per profile. */
    fun categoriesFor(accountId: String, load: () -> List<PortalCategory>): List<PortalCategory> {
        synchronized(categoryCache) { categoryCache[accountId]?.let { return it } }
        val loaded = load()
        synchronized(categoryCache) { categoryCache[accountId] = loaded }
        return loaded
    }
}

/** The focus target when a link exists, otherwise the system's own search. */
private fun linkTo(exists: Boolean, requester: FocusRequester): FocusRequester =
    if (exists) requester else FocusRequester.Default

/**
 * Recently Added rule: the title must start with an approved prefix, and then either be a 2026 movie, or a series whose
 * portal "added" date falls within SERIES_RECENT_DAYS.
 */
private fun recentRowKeep(name: String, year: String, addedMs: Long, isSeries: Boolean): Boolean {
    // VO|STFR titles from 2026 are always kept.
    if (name.contains("VO|STFR", ignoreCase = true) && (name.contains("2026") || year.startsWith("2026"))) return true
    if (!LanguagePrefix.containsMatchIn(name)) return false
    if (!isSeries) return year.startsWith("2026")
    if (addedMs <= 0L) return false
    val windowMs = SERIES_RECENT_DAYS * 24L * 60L * 60L * 1000L
    return System.currentTimeMillis() - addedMs <= windowMs
}

/**
 * Fetches the next page for one row. Movies keep only titles released in 2026. Series keep every title, newest updated
 * first. A Stalker page with nothing kept is skipped and the next one read. Other playlists load once.
 */
private suspend fun fetchRowPageLocked(
    feed: RowFeed,
    account: PortalAccount,
    type: String,
    keep: ((VodItem) -> Boolean)? = null
) {
    if (feed.loading || feed.done) return
    feed.loading = true
    try {
        val start = feed.nextPage
        val result: Triple<List<CatalogEntry>, Int, Boolean> = withContext(Dispatchers.IO) {
            if (account.type == AccountType.STALKER) {
                // Recently Added: approved prefix, plus the 2026 year (movies) or the 30-day window (series).
                val filter: (VodItem) -> Boolean = keep ?: { v ->
                    recentRowKeep(v.name, v.year, addedMillis(v.added), type != "vod")
                }
                var page = start
                var raw = 1
                var tries = 0
                val out = mutableListOf<CatalogEntry>()
                while (out.isEmpty() && raw > 0 && tries < (if (keep != null) 4 else 12)) {
                    val (count, kept) = loadStalkerPageFiltered(account, type, page, filter)
                    raw = count
                    out.addAll(kept.map { CatalogEntry(it.item, it.record, account, it.year, it.added, it.vod) })
                    page++
                    tries++
                }
                Triple(out, page, raw == 0)
            } else if (type == "vod" && keep == null) {
                val all = PlaylistSource.recentItems(account, limit = ROW_CAP).map { p ->
                    CatalogEntry(
                        item = p,
                        record = HomeItem(
                            id = p.id,
                            title = p.title,
                            thumb = p.logo,
                            kind = "vod",
                            cmd = p.url,
                            accountId = account.id
                        ),
                        account = account
                    )
                }
                Triple(all, start, true)
            } else {
                Triple(emptyList(), start, true)
            }
        }
        val (got, next, exhausted) = result
        if (got.isNotEmpty()) {
            feed.items = (feed.items + got).distinctBy { it.item.id }.filterNot { hasBothDeAndLanguage(it.item.title) }.sortedByDescending { it.added }.take(ROW_CAP)
        }
        feed.nextPage = next
        feed.loadedAt = System.currentTimeMillis()
        CatchUpMemory.persist(feed)
        if (exhausted) feed.done = true
    } catch (e: Exception) {
        feed.done = true
    } finally {
        feed.loading = false
    }
}

/** Loads one step of a row. Only one row loads at a time, so the app is not slowed by several at once. */
private suspend fun fetchRowPage(feed: RowFeed, account: PortalAccount, type: String, keep: ((VodItem) -> Boolean)? = null) {
    rowLoadLock.withLock { fetchRowPageLocked(feed, account, type, keep) }
}

/** Loads one step of a streaming service row, one row at a time. */
private suspend fun fetchServiceRow(feed: RowFeed, account: PortalAccount, spec: ServiceSpec) {
    rowLoadLock.withLock { fetchServiceRowLocked(feed, account, spec) }
}

/** A series entry from a portal category, with the record needed to play it. */
/** Puts the series flagged by the episode sync at the front of the New Release row, newest change first. */
private fun mergeChangedSeries(feed: RowFeed, account: PortalAccount, ctx: Context) {
    val changed = EpisodeSync.changedSeries(ctx, account.id).map { (v, at) ->
        // A value above any portal date, so a flagged series sorts ahead of the rest. Newer changes sort higher.
        seriesEntry(account, v).copy(added = Long.MAX_VALUE / 2 + at)
    }
    if (changed.isEmpty()) return
    feed.items = (changed + feed.items).distinctBy { it.item.id }.sortedByDescending { it.added }.take(ROW_CAP)
}

private fun seriesEntry(account: PortalAccount, v: VodItem): CatalogEntry {
    val key = "${account.id}:${v.id}"
    return CatalogEntry(
        item = PlaylistItem(id = key, title = v.name, logo = v.poster, kind = "series"),
        record = vodRecord(v, null, "series").copy(id = key, accountId = account.id),
        account = account,
        year = v.year,
        added = addedMillis(v.added),
        vod = v
    )
}

/** Reads the next page of every matching category. Kids titles and DE| titles are left out. */
private fun loadServicePage(
    feed: RowFeed,
    account: PortalAccount,
    spec: ServiceSpec
): Pair<List<CatalogEntry>, Boolean> {
    if (account.type != AccountType.STALKER) return emptyList<CatalogEntry>() to true
    val repo = PortalRepository()
    val content = PortalContentRepository(repo)
    val token = openPortalSession(account, repo)
    val cats = CatchUpMemory.categoriesFor(account.id) { content.categories(account, token, "series") }
        .filter { spec.matches(it.title) }
        .take(MAX_SERVICE_CATEGORIES)
    val out = mutableListOf<CatalogEntry>()
    for (cat in cats) {
        if (feed.catDone.contains(cat.id)) continue
        val page = feed.catPages[cat.id] ?: 1
        val vp = content.itemsPage(account, token, "series", cat.id, page, sortBy = "added")
        if (vp.items.isEmpty()) {
            feed.catDone.add(cat.id)
            continue
        }
        feed.catPages[cat.id] = page + 1
        for (v in vp.items) {
            if (v.name.contains("Kids", ignoreCase = true)) continue
            if (v.name.trimStart().startsWith("DE|", ignoreCase = true)) continue
            out.add(seriesEntry(account, v))
        }
    }
    return out to cats.all { feed.catDone.contains(it.id) }
}

/** Loads the next step of a streaming service row. */
private suspend fun fetchServiceRowLocked(feed: RowFeed, account: PortalAccount, spec: ServiceSpec) {
    if (feed.loading || feed.done) return
    feed.loading = true
    try {
        val (fresh, finished) = withContext(Dispatchers.IO) { loadServicePage(feed, account, spec) }
        if (fresh.isNotEmpty()) {
            feed.items = (feed.items + fresh).distinctBy { it.item.id }.filterNot { hasBothDeAndLanguage(it.item.title) }.sortedByDescending { it.added }.take(ROW_CAP)
        }
        feed.loadedAt = System.currentTimeMillis()
        CatchUpMemory.persist(feed)
        if (finished) feed.done = true
    } catch (e: Exception) {
        feed.done = true
    } finally {
        feed.loading = false
    }
}

/**
 * Catch-Up page in the NOCTURNE layout, covering the whole screen. Top: Home and the Movies / Series tabs.
 * Then the featured title with its buttons and carousel dots. Then Continue Watching and Recently Added for the
 * chosen tab. Every control is linked to its neighbours in all four directions.
 */
@Composable
fun CinematicCatchUp(account: PortalAccount?, onPlay: (PlaybackRequest) -> Unit, onHome: () -> Unit = {}, onExit: () -> Unit = onHome) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(WebResume.list(context)) }
    var selectedTab by remember { mutableStateOf(CatchUpReturn.tab) }
    val premium = Brush.verticalGradient(listOf(Color(0xFF0D0B06), Color(0xFF1E1606), Color(0xFF0B0B10)))
    val magnetKept = MagnetEngine.kept
    val entries = buildList {
        magnetKept?.let { add(ResumeEntry(WebResumeItem(it.magnet, it.title, "", it.positionMs, 0L, ""), magnet = true)) }
        items.forEach { add(ResumeEntry(it, magnet = false)) }
    }
    val movies = entries.filter { resumeKind(it.item.title, it.item.url) == ResumeKind.MOVIE }
    val series = entries.filter { resumeKind(it.item.title, it.item.url) == ResumeKind.SERIES }

    fun playEntry(e: ResumeEntry) {
        if (e.magnet) {
            val kept = magnetKept ?: return
            onPlay(
                PlaybackRequest(
                    entries = listOf(PlaylistEntry(title = kept.title.ifBlank { "Video" }) { MagnetEngine.startKept(context) }),
                    startIndex = 0,
                    startPositionMs = kept.positionMs,
                    player = PlayerChoice.BUILT_IN
                )
            )
        } else {
            val referer = e.item.referer
            onPlay(
                PlaybackRequest(
                    entries = listOf(PlaylistEntry(title = e.item.title.ifBlank { "Video" }) {
                        SharedPlayer.setHeaders(if (referer.isBlank()) emptyMap() else mapOf("Referer" to referer))
                        e.item.url
                    }),
                    startIndex = 0,
                    startPositionMs = e.item.positionMs,
                    player = PlayerChoice.BUILT_IN
                )
            )
        }
    }

    fun removeEntry(e: ResumeEntry) {
        if (e.magnet) {
            MagnetEngine.deleteKept(context)
        } else {
            WebResume.remove(context, e.item.url)
            items = WebResume.list(context)
        }
    }

    fun selectTab(tab: String) {
        selectedTab = tab
        CatchUpReturn.tab = tab
    }

    Column(
        Modifier.fillMaxSize().background(premium).padding(horizontal = 40.dp, vertical = 28.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        TopBar(
            tab = selectedTab,
            onHome = onHome,
            onTab = ::selectTab,
            homeReq = remember { FocusRequester() },
            moviesReq = remember { FocusRequester() },
            seriesReq = remember { FocusRequester() },
            below = null
        )
        Column(
            Modifier.fillMaxWidth().height(LocalConfiguration.current.screenHeightDp.dp * 0.2f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(selectedTab, color = Color(0xFFFFD86B), fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text("Continue watching your saved ${selectedTab.lowercase()}.", color = Color(0xFFD8C9A0), fontSize = 13.sp)
        }
        ResumePanel(
            title = selectedTab,
            entries = if (selectedTab == "Series") series else movies,
            modifier = Modifier.fillMaxWidth(),
            onPlay = { playEntry(it) },
            onRemove = { removeEntry(it) }
        )
    }
}

/** A saved video: a web stream, or the magnet saved by position. */
private data class ResumeEntry(val item: WebResumeItem, val magnet: Boolean)

private enum class ResumeKind { MOVIE, SERIES }

/** Series when the title or address shows an episode, season, series page, or common episode numbering. */
private fun resumeKind(title: String, url: String): ResumeKind {
    val text = "$title $url"
    val series = Regex("(?i)S\\d{1,2}\\s*E\\d{1,3}|\\b\\d{1,2}x\\d{1,3}\\b|season\\s*\\d|episode\\s*\\d|/series(?:[/?.#]|$)|/tv(?:[/?.#]|$)|/shows?(?:[/?.#]|$)|tv[-_ ]?series|\\bepisodes?\\b|\\bseasons?\\b").containsMatchIn(text)
    return if (series) ResumeKind.SERIES else ResumeKind.MOVIE
}

/** One poster in the panel grid: 6 dp padding inside the cell, a 2:3 poster, and its title, stop time and Remove. */
@Composable
private fun ResumeGridCell(item: WebResumeItem, modifier: Modifier, onPlay: () -> Unit, onRemove: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF5A3D0C), Color(0xFF14110A))))
                .onFocusChanged { focused = it.hasFocus }
                .border(if (focused) 4.dp else 0.dp, if (focused) AppTheme.focus else Color.Transparent, RoundedCornerShape(10.dp))
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.BottomStart
        ) {
            RemoteThumb(url = item.poster, fallback = item.title, modifier = Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000)))))
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title.ifBlank { "Video" }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Stopped at ${resumeClock(item.positionMs)}", color = Color(0xFFFFD86B), fontSize = 10.sp)
            }
        }
        Text(resumeHost(item.url), color = Color(0xFFB8AE92), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TvButton(
            onClick = onRemove,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2B1D0F),
                contentColor = Color(0xFFC99A3D)
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 0.dp)
        ) { Text("Remove", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
    }
}

/** One premium panel (Movies or Series) with its saved cards in a row that scrolls with the remote. */
@Composable
private fun ResumePanel(
    title: String,
    entries: List<ResumeEntry>,
    modifier: Modifier,
    onPlay: (ResumeEntry) -> Unit,
    onRemove: (ResumeEntry) -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0x33FFD86B), Color(0x14FFD86B))))
            .border(1.dp, Color(0x66FFD86B), RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color(0xFFFFD86B), fontSize = 24.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.weight(1f))
            Text("${entries.size} saved", color = Color(0xFFD8C9A0), fontSize = 13.sp)
        }
        if (entries.isEmpty()) {
            Text("Nothing saved here yet.", color = Color(0xFFB8AE92), fontSize = 14.sp)
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                entries.chunked(6).forEach { rowEntries ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowEntries.forEach { e ->
                            ResumeGridCell(item = e.item, modifier = Modifier.weight(1f), onPlay = { onPlay(e) }, onRemove = { onRemove(e) })
                        }
                        repeat(6 - rowEntries.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** One saved web video: a card with its title and where it stopped, the page it came from, and a Remove button. */
@Composable
private fun WebResumeCard(item: WebResumeItem, onPlay: () -> Unit, onRemove: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF5A3D0C), Color(0xFF14110A))))
                .onFocusChanged { focused = it.hasFocus }
                .border(if (focused) 4.dp else 0.dp, if (focused) AppTheme.focus else Color.Transparent, RoundedCornerShape(10.dp))
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.BottomStart
        ) {
            // The page's poster, when the browser found one; the gradient shows otherwise.
            RemoteThumb(url = item.poster, fallback = item.title, modifier = Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000)))))
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title.ifBlank { "Video" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Stopped at ${resumeClock(item.positionMs)}", color = Color(0xFFFFD86B), fontSize = 11.sp)
            }
        }
        Text(resumeHost(item.url), color = Color(0xFFB8AE92), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TvOutlinedButton(onClick = onRemove) { Text("Remove", fontSize = 11.sp) }
    }
}

private fun resumeClock(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun resumeHost(url: String): String = runCatching { java.net.URI(url).host }.getOrNull().orEmpty()

/** The stream address, for the audio check. Null when it cannot be found. */
private suspend fun streamUrlFor(e: CatalogEntry): String? {
    val acc = e.account ?: return null
    if (acc.type != AccountType.STALKER) return e.item.url.ifBlank { null }
    return try {
        withContext(Dispatchers.IO) {
            playbackFor(e.record, acc).entries.firstOrNull()?.let { it.load() }
        }
    } catch (ex: Exception) {
        null
    }
}

/**
 * The Resume label. A movie shows the saved time (such as 42:10 or 1:12:05). A series shows its episode code (S01E02).
 */
private fun resumeLabel(record: HomeItem): String {
    if (record.kind == "series") {
        val season = Regex("\\d+").find(record.season)?.value?.toIntOrNull() ?: 1
        val episode = record.episode ?: 1
        return "Resume S%02dE%02d".format(season, episode)
    }
    val total = record.positionMs / 1000L
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val sec = total % 60L
    return if (h > 0L) "Resume %d:%02d:%02d".format(h, m, sec) else "Resume %d:%02d".format(m, sec)
}

/** The portal's title record, in the form its own title screens use. */
private fun vodOf(e: CatalogEntry): VodItem {
    e.vod?.let { return it }
    val account = e.account
    // A saved record id is "series:<id>:E<n>" or "vod:<id>"; the title id is the part after the prefix.
    val fromRecord = Regex("^(?:series|vod):([^:]+)").find(e.record.id)?.groupValues?.get(1)
    val rawId = fromRecord ?: if (account != null) e.item.id.removePrefix("${account.id}:") else e.item.id
    return VodItem(
        id = rawId,
        name = e.item.title,
        cmd = e.record.cmd,
        description = e.record.description,
        episodes = emptyList(),
        poster = e.item.logo,
        added = "",
        year = e.year
    )
}

/** Starts a title. Stalker titles play through their portal, with a saved position when there is one. */
private fun play(e: CatalogEntry, onPlay: (PlaybackRequest) -> Unit) {
    val acc = e.account
    if (acc != null && acc.type == AccountType.STALKER) {
        onPlay(playbackFor(e.record, acc))
    } else {
        onPlay(PlaybackRequest(listOf(PlaylistEntry(title = e.item.title) { e.item.url }), 0))
    }
}

/** Top bar: a Home control, then the Movies and Series tabs. Each one links down to the hero. */
@Composable
private fun TopBar(
    tab: String,
    onHome: () -> Unit,
    onTab: (String) -> Unit,
    homeReq: FocusRequester,
    moviesReq: FocusRequester,
    seriesReq: FocusRequester,
    below: FocusRequester?
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ActionTile(onClick = onHome, focusRequester = homeReq, down = linkTo(below != null, below ?: homeReq), modifier = Modifier.height(34.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF3A4450)),
                    contentAlignment = Alignment.Center
                ) { Text("⌂", color = CineText, fontSize = 13.sp) }
                Text("Home", color = CineText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        TabButton(
            label = "Movies",
            selected = tab == "Movies",
            onClick = { onTab("Movies") },
            requester = moviesReq,
            down = linkTo(below != null, below ?: moviesReq)
        )
        TabButton(
            label = "Series",
            selected = tab == "Series",
            onClick = { onTab("Series") },
            requester = seriesReq,
            down = linkTo(below != null, below ?: seriesReq)
        )
    }
}

/** The featured title, its details and buttons, and the carousel dots under them. */
@Composable
private fun HeroBlock(
    hero: CatalogEntry?,
    heroCount: Int,
    heroIndex: Int,
    isWatchlisted: Boolean,
    showInfo: Boolean,
    onPlay: () -> Unit,
    onWatchlist: () -> Unit,
    onInfo: () -> Unit,
    onNext: () -> Unit,
    onDot: (Int) -> Unit,
    playReq: FocusRequester,
    dotsReq: FocusRequester,
    above: FocusRequester,
    below: FocusRequester?,
    resume: CatalogEntry?,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Focus goes to Play once, when the page opens. Rotation does not move focus.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(hero != null) {
        if (hero != null && !started) {
            started = true
            playReq.requestFocus()
        }
    }
    val hasDots = heroCount > 1

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
        // The title block fades with the artwork (0.7 s).
        Crossfade(targetState = hero, animationSpec = tween(700), label = "hero-text") { current ->
            if (current != null) {
                Column(modifier = Modifier.fillMaxWidth(0.6f).height(250.dp)) {
                    Text(
                        current.item.title.uppercase(),
                        color = CineText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.18.em,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.height(50.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(20.dp).clip(CircleShape).background(Color(0xFF283240)),
                            contentAlignment = Alignment.Center
                        ) { Text("TV", color = CineText, fontSize = 7.sp, fontWeight = FontWeight.Bold) }
                        Text(
                            when (current.item.kind) {
                                "series" -> "TV Show"
                                "live" -> "Live channel"
                                else -> "Movie"
                            },
                            color = CineSecondary,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    // The description: two lines when collapsed, the full synopsis when the i button has opened it.
                    val synopsis = current.record.description.ifBlank {
                        if (showInfo) "No description available for this title." else ""
                    }
                    if (synopsis.isNotBlank()) {
                        Text(
                            synopsis,
                            color = CineSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            maxLines = if (showInfo) Int.MAX_VALUE else 2,
                            modifier = if (showInfo) Modifier else Modifier.height(40.dp),
                            overflow = if (showInfo) TextOverflow.Clip else TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ActionTile(
                            onClick = onPlay,
                            filled = true,
                            focusRequester = playReq,
                            up = above,
                            down = linkTo(hasDots, dotsReq).takeIf { hasDots } ?: linkTo(below != null, below ?: playReq),
                            modifier = Modifier.height(40.dp).width(170.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("▶", color = CinePrimaryText, fontSize = 13.sp)
                                Text(
                                    if (current.item.kind == "series") "Play episode 1" else "Play",
                                    color = CinePrimaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        if (resume != null) {
                            ActionTile(
                                onClick = onResume,
                                filled = true,
                                up = above,
                                down = linkTo(hasDots, dotsReq).takeIf { hasDots } ?: linkTo(below != null, below ?: playReq),
                                modifier = Modifier.height(40.dp).width(190.dp)
                            ) {
                                Text(
                                    resumeLabel(resume.record),
                                    color = CinePrimaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        ActionTile(
                            onClick = onWatchlist,
                            circle = true,
                            up = above,
                            down = linkTo(hasDots, dotsReq).takeIf { hasDots } ?: linkTo(below != null, below ?: playReq),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Text(if (isWatchlisted) "✓" else "+", color = CineText, fontSize = 16.sp)
                        }
                        ActionTile(
                            onClick = onInfo,
                            circle = true,
                            up = above,
                            down = linkTo(hasDots, dotsReq).takeIf { hasDots } ?: linkTo(below != null, below ?: playReq),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Text("i", color = CineText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        ActionTile(
                            onClick = onNext,
                            up = above,
                            down = linkTo(hasDots, dotsReq).takeIf { hasDots } ?: linkTo(below != null, below ?: playReq),
                            modifier = Modifier.size(width = 36.dp, height = 40.dp)
                        ) {
                            Text("›", color = CineText, fontSize = 20.sp)
                        }
                    }
                }
            }
        }

        if (hasDots) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(heroCount) { i ->
                    ActionTile(
                        onClick = { onDot(i) },
                        circle = true,
                        focusRequester = if (i == 0) dotsReq else null,
                        up = playReq,
                        down = linkTo(below != null, below ?: dotsReq),
                        modifier = Modifier.padding(horizontal = 3.dp).size(16.dp)
                    ) {
                        Box(
                            Modifier
                                .size(if (i == heroIndex) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (i == heroIndex) CineText else CineMuted)
                        )
                    }
                }
            }
        }
    }
}

/**
 * A tab, styled exactly as the Home button: the same 34 dp pill, background, border and text.
 * The chosen tab has a brighter border, so it can still be told apart.
 */
@Composable
private fun TabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    requester: FocusRequester,
    down: FocusRequester
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .height(34.dp)
            .focusRequester(requester)
            .bringIntoViewRequester(bring)
            .clip(shape)
            .background(if (selected) Color(0xFF3A2811) else Color(0xFF17283A), shape)
            .border(
                width = when {
                    focused -> 3.dp
                    selected -> 2.dp
                    else -> 1.dp
                },
                color = if (focused) AppTheme.focus else if (selected) Color(0xFF9B702E) else Color(0xFF6C83A0),
                shape = shape
            )
            .focusProperties { this.down = down }
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = if (selected) Color(0xFFC99A3D) else CineText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** A round or pill control with a focus ring, linked to the controls above and below it. */
@Composable
private fun ActionTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    circle: Boolean = false,
    focusRequester: FocusRequester? = null,
    up: FocusRequester = FocusRequester.Default,
    down: FocusRequester = FocusRequester.Default,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }
    val shape = if (circle) CircleShape else RoundedCornerShape(50)
    val linked = if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier
    Box(
        modifier = linked
            .bringIntoViewRequester(bring)
            .clip(shape)
            .background(if (filled) CinePrimary else Color(0xFF17283A), shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) AppTheme.focus else Color(0xFF6C83A0),
                shape = shape
            )
            .focusProperties {
                this.up = up
                this.down = down
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** A Continue Watching row, shown as the same cards. Hidden when nothing is in progress. */
@Composable
private fun ContinueRow(
    title: String,
    entries: List<CatalogEntry>,
    onPlay: (CatalogEntry) -> Unit,
    onFocus: (CatalogEntry) -> Unit,
    onRemove: (CatalogEntry) -> Unit,
    anchor: FocusRequester,
    above: FocusRequester,
    below: FocusRequester
) {
    if (entries.isEmpty()) return
    // Each card has its own focus target. After Remove, focus moves to the card now in the removed one's place,
    // or to the new last card when the removed one was last.
    val cardReqs = remember { HashMap<String, FocusRequester>() }
    var pendingRemoveIndex by remember { mutableStateOf(-1) }
    LaunchedEffect(entries.size) {
        val from = pendingRemoveIndex
        if (from >= 0) {
            delay(80L)
            val target = from.coerceIn(0, entries.lastIndex)
            val req = if (target == 0) anchor else cardReqs[entries[target].item.id]
            runCatching { req?.requestFocus() }
            pendingRemoveIndex = -1
        }
    }
    Column(modifier = Modifier.height(ROW_HEIGHT), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = CineSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.height(20.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(entries, key = { _, e -> e.item.id }) { index, entry ->
                val req = if (index == 0) anchor else cardReqs.getOrPut(entry.item.id) { FocusRequester() }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThumbCard(
                        entry = entry,
                        onClick = { onPlay(entry) },
                        onFocus = onFocus,
                        anchor = req,
                        up = above,
                        down = FocusRequester.Default
                    )
                    RemovePill(onClick = { pendingRemoveIndex = index; onRemove(entry) }, down = below)
                }
            }
        }
    }
}

/** A row of titles under a heading. Shows 5, and grows as the viewer scrolls to its end. */
@Composable
private fun CatalogRow(
    title: String,
    feed: RowFeed,
    emptyText: String,
    onNearEnd: () -> Unit,
    onPlay: (CatalogEntry) -> Unit,
    onFocus: (CatalogEntry) -> Unit,
    anchor: FocusRequester,
    above: FocusRequester,
    below: FocusRequester,
    onVisible: () -> Unit,
    isShown: (CatalogEntry) -> Boolean,
    onSeeAll: (() -> Unit)? = null,
    seeAllAnchor: FocusRequester? = null
) {
    val state = rememberLazyListState()
    val shown = feed.items.filter(isShown).take(feed.visible)

    // Tells the page when the viewer is near the end of what is shown, so more can appear.
    LaunchedEffect(feed.visible, feed.items.size) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last -> if (shown.isNotEmpty() && last >= shown.size - 2) onNearEnd() }
    }

    val viewportLimit = LocalConfiguration.current.screenHeightDp * LocalDensity.current.density * 1.2f
    Column(
        modifier = Modifier
            .height(ROW_HEIGHT)
            .onGloballyPositioned { c -> if (c.positionInRoot().y < viewportLimit) onVisible() },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.height(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = CineSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (onSeeAll != null) {
                Spacer(Modifier.width(12.dp))
                SeeAllPill(
                    onClick = onSeeAll,
                    requester = seeAllAnchor,
                    up = above,
                    down = if (shown.isNotEmpty()) anchor else FocusRequester.Default
                )
            }
        }
        if (shown.isEmpty()) {
            Text(if (feed.loading || feed.revealing) "Loading more\u2026" else emptyText, color = CineMuted, fontSize = 12.sp)
        } else {
            LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(shown, key = { _, e -> e.item.id }) { index, entry ->
                    ThumbCard(
                        entry = entry,
                        onClick = { onPlay(entry) },
                        onFocus = onFocus,
                        anchor = if (index == 0) anchor else null,
                        up = seeAllAnchor ?: above,
                        down = below
                    )
                }
                if (feed.loading || feed.revealing) {
                    item { LoadingMoreCard() }
                }
            }
        }
    }
}

/** The Stalker portal's grid tile: a 2:3 poster, then the title (11 sp, 2 lines at most) and the year (9 sp). */
@Composable
private fun ThumbCard(
    entry: CatalogEntry,
    onClick: () -> Unit,
    onFocus: (CatalogEntry) -> Unit,
    anchor: FocusRequester?,
    up: FocusRequester,
    down: FocusRequester
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }
    val shape = RoundedCornerShape(12.dp)
    val linked = if (anchor != null) Modifier.focusRequester(anchor) else Modifier
    Column(
        modifier = Modifier.verticalLinks(up, down).then(linked)
            .width(140.dp)
            .bringIntoViewRequester(bring)
            .onFocusChanged { if (it.isFocused) onFocus(entry) }
            .clip(shape)
            .background(if (focused) GridSelected else GridCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AppTheme.focus else Color.Transparent,
                shape = shape
            )
            .focusProperties {
                this.up = up
                this.down = down
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(6.dp)
    ) {
        RemoteThumb(
            url = entry.item.logo,
            fallback = entry.item.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(
            entry.item.title,
            color = if (focused) GridWhite else GridMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(30.dp)
        )
        Text(cardYear(entry.item.title), color = GridMuted, fontSize = 9.sp, maxLines = 1, modifier = Modifier.height(14.dp))
    }
}

/** A title from the portal's grid, shaped as a Catch-Up entry so the title screen opens with the same data. */
private fun gridEntry(account: PortalAccount, v: VodItem, isSeries: Boolean = false): CatalogEntry {
    val key = "${account.id}:${v.id}"
    return CatalogEntry(
        item = PlaylistItem(id = key, title = v.name, logo = v.poster, kind = if (isSeries) "series" else "movie"),
        record = stalkerRecord(v, isSeries).copy(id = key, accountId = account.id),
        account = account,
        year = v.year,
        added = addedMillis(v.added),
        vod = v
    )
}

/** The "See all" button on a row heading. */
@Composable
private fun SeeAllPill(onClick: () -> Unit, requester: FocusRequester?, up: FocusRequester, down: FocusRequester) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    val linked = if (requester != null) Modifier.focusRequester(requester) else Modifier
    // Up and Down use the same key handling as the poster cards: they go to the linked control when it is on screen,
    // and otherwise the remote finds the nearest control above or below, so focus never stalls.
    Box(
        modifier = Modifier
            .verticalLinks(up, down)
            .then(linked)
            .height(22.dp)
            .clip(shape)
            .background(GridCard, shape)
            .border(width = if (focused) 3.dp else 1.dp, color = if (focused) AppTheme.focus else GridMuted, shape = shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("See all \u203A", color = GridWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Up and Down move focus to the linked control, so the remote follows the row links even when the system's own
 * focus search does not find them. A target that is not set (Default or Cancel) leaves the key to the system.
 */
private fun Modifier.verticalLinks(up: FocusRequester?, down: FocusRequester?): Modifier =
    this.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val target = when (e.key) {
            Key.DirectionDown -> down
            Key.DirectionUp -> up
            else -> null
        } ?: return@onPreviewKeyEvent false
        if (target === FocusRequester.Default || target === FocusRequester.Cancel) return@onPreviewKeyEvent false
        runCatching { target.requestFocus() }.isSuccess
    }

/** Takes a title out of Continue Watching, so it counts as finished. Focusable, so the remote can reach it. */
@Composable
private fun RemovePill(onClick: () -> Unit, down: FocusRequester) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .verticalLinks(null, down)
            .width(140.dp)
            .height(30.dp)
            .focusProperties { this.down = down }
            .clip(shape)
            .background(GridCard, shape)
            .border(width = if (focused) 3.dp else 1.dp, color = if (focused) AppTheme.focus else GridMuted, shape = shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("Remove", color = GridWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** The "Loading more" card shown at the end of a row while more titles are loaded. */
@Composable
private fun LoadingMoreCard() {
    Box(
        modifier = Modifier
            .width(140.dp)
            .height(84.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(GridCard, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text("Loading more\u2026", color = GridMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** The year in a title, as the portal grid shows it under the title. "-" when there is none. */
private fun cardYear(name: String): String = Regex("(19|20)\\d{2}").find(name)?.value ?: "-"

/**
 * The background poster, blurred. Android 12 and newer blur it on screen. Android 11 and older cannot, so the poster
 * is shrunk to a tiny copy and stretched back up. The soft result looks blurred, though not exactly like a Gaussian blur.
 */
@Composable
private fun BlurredPoster(url: String, fallback: String, modifier: Modifier) {
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        RemoteThumb(url = url, fallback = fallback, modifier = modifier.blur(55.dp))
        return
    }
    val appContext = LocalContext.current.applicationContext
    var soft by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isNotBlank()) {
            ThumbCache.attach(appContext)
            soft = withContext(Dispatchers.IO) {
                ThumbCache.load(url)?.let { softBlur(it.asAndroidBitmap()) }?.asImageBitmap()
            }
        }
    }
    Box(modifier = modifier.background(Color(0xFF1B2A44)), contentAlignment = Alignment.Center) {
        soft?.let { image ->
            Image(bitmap = image, contentDescription = fallback, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Shrinks a poster to 1/24 of its size, then stretches it back up. The result is soft and blurred. */
private fun softBlur(src: android.graphics.Bitmap): android.graphics.Bitmap {
    val tinyW = (src.width / 24).coerceAtLeast(8)
    val tinyH = (src.height / 24).coerceAtLeast(8)
    val tiny = android.graphics.Bitmap.createScaledBitmap(src, tinyW, tinyH, true)
    return android.graphics.Bitmap.createScaledBitmap(tiny, 360, 540, true)
}
