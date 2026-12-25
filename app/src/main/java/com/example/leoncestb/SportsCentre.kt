package com.example.leoncestb

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Sports dashboard palette matching the approved dark broadcast mockup.
private val SportsBgTop = Color(0xFF0A111D)
private val SportsBgBottom = Color(0xFF05080F)
private val SportsPanel = Color(0xFF0E1625)
private val SportsCard = Color(0xFF141E30)
private val SportsCardAlt = Color(0xFF182438)
private val SportsSelected = Color(0xFF102B29)
private val SportsGreen = Color(0xFF2ECC9A)
private val SportsGreenText = Color(0xFF061611)
private val SportsGold = Color(0xFFF5B731)
private val SportsWhite = Color(0xFFF5F8FF)
private val SportsMuted = Color(0xFF8C9BB2)
private val SportsBorder = Color(0x22FFFFFF)

private data class SportChip(val label: String, val words: List<String>)

private val SportChips = listOf(
    SportChip("All sports", listOf("sport", "sports", "bein", "eurosport", "espn", "dazn", "supersport", "fox sport")),
    SportChip("Fixtures", emptyList()),
    SportChip("League", emptyList())
)

/** Provider hubs. A channel belongs to a hub when its name or group contains the hub brand. */
private data class SportsHub(val name: String, val description: String, val words: List<String>)

private const val HUB_ALL = "All Channels"
private const val HUB_FAVOURITES = "Favourites"

private val SportsHubs = listOf(
    SportsHub(HUB_ALL, "Every sports channel found in your profile", emptyList()),
    SportsHub("Hub Premier", "English Premier League content", listOf("hub premier")),
    SportsHub("Sky Sports", "Premier League, EFL and Scottish football", listOf("sky sports", "skysports")),
    SportsHub("BeIN Sports", "Premier League, LaLiga, Ligue 1 and UEFA", listOf("bein sports", "beinsports", "bein")),
    SportsHub("SuperSport", "African and international live sports", listOf("supersport", "super sport")),
    SportsHub("TNT Sports", "Premier League and UEFA competitions", listOf("tnt sports", "tntsport")),
    SportsHub("ESPN", "Football, NBA, NFL, MLB and live events", listOf("espn")),
    SportsHub("DAZN", "European football, boxing and live sports", listOf("dazn")),
    SportsHub("Eurosport", "Tennis, cycling, motorsports and football", listOf("eurosport")),
    SportsHub("Magenta Sports", "German football and European cups", listOf("magenta sports", "magenta sport")),
    SportsHub("M+ Liga", "LaLiga, LaLiga Hypermotion and Copa del Rey", listOf("m+ liga", "m liga", "movistar liga")),
    SportsHub("Fubo Sports", "NFL, NBA, MLB, NHL, MLS and global football", listOf("fubo sports", "fubo")),
    SportsHub("Bundesliga", "Bundesliga and German football", listOf("bundesliga")),
    SportsHub("Play Sports", "Premier League, Belgian, Eredivisie and UEFA", listOf("play sports", "playsports")),
    SportsHub("Ziggo Sports", "LaLiga, Serie A and UEFA competitions", listOf("ziggo sports", "ziggo")),
    SportsHub("Premium Sports", "LaLiga, Scottish football and Coppa Italia", listOf("premium sports", "premium sport"))
)

/** The competitions on the League panel: name and football-data.org code. */
private val LeagueTables = listOf(
    "Premier League" to "PL",
    "Champions League" to "CL",
    "Bundesliga" to "BL1",
    "La Liga" to "PD",
    "Serie A" to "SA",
    "Europa League" to "EL",
    "FA Cup" to "FAC"
)

/** PNG competition crests. PNG is used because the app image loader decodes BitmapFactory images. */
private fun leagueLogo(code: String): String = when (code) {
    "PL" -> "https://crests.football-data.org/PL.png"
    "CL" -> "https://crests.football-data.org/CL.png"
    "BL1" -> "https://crests.football-data.org/BL1.png"
    "PD" -> "https://crests.football-data.org/PD.png"
    "SA" -> "https://crests.football-data.org/SA.png"
    "EL" -> "https://crests.football-data.org/EL.png"
    "FAC" -> "https://upload.wikimedia.org/wikipedia/en/thumb/d/d5/FA_Cup_logo_%282020%29.svg/250px-FA_Cup_logo_%282020%29.svg.png"
    else -> ""
}

/** A channel that may carry sport, from any enabled profile. Stalker channels keep their record to play. */
private data class SportsChannel(
    val name: String,
    val group: String,
    val logo: String,
    val account: PortalAccount,
    val record: HomeItem?,
    val url: String
)

private data class SportsScanResult(
    val channels: List<SportsChannel>,
    val error: String = ""
)

/** Persistent Sports Centre data. Completed non-empty channel searches survive reopening for 24 hours. */
private object SportsData {
    private const val PREFS = "sports_centre_data"
    private const val CHANNELS_PREFIX = "channels_"
    private const val CACHE_VERSION = 2
    private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

    fun get(context: android.content.Context, account: PortalAccount): List<SportsChannel>? {
        val raw = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(CHANNELS_PREFIX + account.id, null) ?: return null
        return runCatching {
            val wrapper = JSONObject(raw)
            if (wrapper.optInt("version") != CACHE_VERSION) return@runCatching null
            val savedAt = wrapper.optLong("savedAt", 0L)
            if (System.currentTimeMillis() - savedAt > CACHE_TTL_MS) return@runCatching null
            val array = wrapper.optJSONArray("channels") ?: return@runCatching null
            if (array.length() == 0) return@runCatching null
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val record = item.optJSONObject("record")?.let { saved ->
                    HomeItem(
                        id = saved.optString("id"),
                        title = saved.optString("title"),
                        thumb = saved.optString("thumb"),
                        kind = "live",
                        cmd = saved.optString("cmd"),
                        accountId = account.id
                    )
                }
                SportsChannel(
                    name = item.optString("name"),
                    group = item.optString("group"),
                    logo = item.optString("logo"),
                    account = account,
                    record = record,
                    url = item.optString("url")
                )
            }
        }.getOrNull()
    }

    fun put(context: android.content.Context, account: PortalAccount, channels: List<SportsChannel>) {
        if (channels.isEmpty()) return
        val array = JSONArray()
        channels.forEach { channel ->
            val item = JSONObject()
                .put("name", channel.name)
                .put("group", channel.group)
                .put("logo", channel.logo)
                .put("url", channel.url)
            channel.record?.let { record ->
                item.put(
                    "record", JSONObject()
                        .put("id", record.id)
                        .put("title", record.title)
                        .put("thumb", record.thumb)
                        .put("cmd", record.cmd)
                )
            }
            array.put(item)
        }
        val wrapper = JSONObject()
            .put("version", CACHE_VERSION)
            .put("savedAt", System.currentTimeMillis())
            .put("channels", array)
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(CHANNELS_PREFIX + account.id, wrapper.toString())
            .apply()
    }

    fun clear(context: android.content.Context, account: PortalAccount) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .remove(CHANNELS_PREFIX + account.id)
            .apply()
    }
}

private const val SPORTS_BATCH = 20

/** Preserves the active tab, hub, and channel while the fullscreen player is open. */
private object SportsReturn {
    var pending = false
    var sportLabel = "All sports"
    var hubName = HUB_ALL
    var channelKey = ""
}

private fun chanKey(c: SportsChannel): String = "${c.account.id}:${c.name}:${c.url}"

private fun resolveSportsProfile(context: android.content.Context): PortalAccount? {
    val storage = PortalStorage(context)
    return EpgRoute.playlistId?.let { id -> storage.getPortals().firstOrNull { it.id == id } }
        ?: storage.getPortals().firstOrNull { it.isActive }
}

private suspend fun loadProfileChannels(
    context: android.content.Context,
    account: PortalAccount,
    forceRefresh: Boolean = false,
    onChunk: suspend (List<SportsChannel>) -> Unit
): SportsScanResult =
    withContext(Dispatchers.IO) {
        if (forceRefresh) {
            SportsData.clear(context, account)
        } else {
            SportsData.get(context, account)?.let { cached ->
                val unique = cached.distinctBy { chanKey(it).lowercase(Locale.ROOT) }
                withContext(Dispatchers.Main) { onChunk(unique) }
                return@withContext SportsScanResult(unique)
            }
        }
        val out = mutableListOf<SportsChannel>()
        val seenKeys = HashSet<String>()
        val batch = mutableListOf<SportsChannel>()
        var errorMessage = ""
        val words = (SportChips.flatMap { it.words } + SportsHubs.flatMap { it.words }).distinct()
        fun looksLikeSport(name: String, group: String): Boolean {
            val text = "$name $group"
            return words.any { text.contains(it, ignoreCase = true) }
        }
        suspend fun add(c: SportsChannel) {
            val dedupeKey = chanKey(c).lowercase(Locale.ROOT)
            if (!seenKeys.add(dedupeKey)) return
            out.add(c)
            batch.add(c)
            if (batch.size >= SPORTS_BATCH) {
                val chunk = batch.toList()
                batch.clear()
                withContext(Dispatchers.Main) { onChunk(chunk) }
            }
        }
        try {
            if (account.type == AccountType.STALKER) {
                val repo = PortalRepository()
                val token = openPortalSession(account, repo)
                for (ch in repo.getLiveChannels(account, token).data) {
                    if (looksLikeSport(ch.name, ch.categoryId)) {
                        add(SportsChannel(ch.name, ch.categoryId, ch.logo, account, liveRecord(ch), ""))
                    }
                }
            } else {
                for (item in PlaylistSource.allItems(account)) {
                    if (looksLikeSport(item.title, item.categoryId)) {
                        add(SportsChannel(item.title, item.categoryId, item.logo, account, null, item.url))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "Could not load sports channels"
        }
        if (batch.isNotEmpty()) {
            val chunk = batch.toList()
            withContext(Dispatchers.Main) { onChunk(chunk) }
        }
        if (errorMessage.isEmpty() && out.isNotEmpty()) {
            SportsData.put(context, account, out)
        }
        SportsScanResult(out, errorMessage)
    }

private fun SportsChannel.belongsTo(hub: SportsHub): Boolean {
    if (hub.words.isEmpty()) return true
    val text = "$name $group"
    return hub.words.any { text.contains(it, ignoreCase = true) }
}

private fun hubForChannel(channel: SportsChannel): SportsHub =
    SportsHubs.firstOrNull { it.words.isNotEmpty() && channel.belongsTo(it) } ?: SportsHubs.first()

private val TeamNoiseWords = setOf("fc", "cf", "sc", "ac", "afc", "rc", "cd", "ud", "sv", "bv", "fk", "sk", "bc", "club", "the")

private fun normalizeSportsText(raw: String): String =
    raw.lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9+ ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun competitionKeywords(competition: String): List<String> {
    val c = normalizeSportsText(competition)
    return when {
        c.contains("premier league") -> listOf("premier league", "hub premier", "epl", "sky sports premier")
        c.contains("champions league") -> listOf("champions league", "ucl")
        c.contains("europa league") -> listOf("europa league", "uel")
        c.contains("conference league") -> listOf("conference league", "uecl")
        c.contains("bundesliga") -> listOf("bundesliga")
        c.contains("primera division") || c.contains("la liga") || c.contains("laliga") -> listOf("laliga", "la liga", "m+ liga", "m liga", "movistar liga")
        c.contains("serie a") -> listOf("serie a")
        c.contains("fa cup") -> listOf("fa cup")
        c.contains("ligue 1") -> listOf("ligue 1")
        c.contains("eredivisie") -> listOf("eredivisie")
        c.contains("championship") -> listOf("championship", "sky sports football", "efl")
        c.length >= 4 -> listOf(c)
        else -> emptyList()
    }
}

private fun teamMatchesChannel(team: String, channelText: String): Boolean {
    val normalized = normalizeSportsText(team)
    if (normalized.length < 3) return false
    if (channelText.contains(normalized)) return true
    val tokens = normalized.split(" ").filter { it.length >= 4 && it !in TeamNoiseWords }
    return tokens.any { token -> Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(channelText) }
}

private fun findChannelForMatch(match: FdMatch, allChannels: List<SportsChannel>): SportsChannel? {
    if (allChannels.isEmpty()) return null
    val teamHit = allChannels.firstOrNull { ch ->
        val text = normalizeSportsText("${ch.name} ${ch.group}")
        teamMatchesChannel(match.home, text) || teamMatchesChannel(match.away, text)
    }
    if (teamHit != null) return teamHit
    val compWords = competitionKeywords(match.competition)
    if (compWords.isEmpty()) return null
    return allChannels.firstOrNull { ch ->
        val text = normalizeSportsText("${ch.name} ${ch.group}")
        compWords.any { text.contains(it) }
    }
}

private fun channelQualityBadge(name: String): String {
    val upper = name.uppercase(Locale.ROOT)
    return when {
        Regex("\\b(4K|UHD|2160P?)\\b").containsMatchIn(upper) -> "UHD"
        Regex("\\b(FHD|1080P?)\\b").containsMatchIn(upper) -> "FHD"
        Regex("\\b(HD|720P?)\\b").containsMatchIn(upper) -> "HD"
        else -> ""
    }
}

private fun linkTo(exists: Boolean, target: FocusRequester): FocusRequester =
    if (exists) target else FocusRequester.Default

/**
 * Sports Central: 3-column broadcast dashboard matching the reference layout:
 * - Header: SPORTS CENTRAL /, segmented pill tabs (All sports / Fixtures / League), Profile badge, Rescan, Clock.
 * - Left: HUBS sidebar with counts.
 * - Center: Live inline preview with floating LIVE badge, Watch/Prev/Next & Mute overlays + 3-column channel grid.
 * - Right: MATCHDAY (Today / Results / Table) + STANDINGS preview table.
 */
@Composable
fun SportsCentreScreen(onPlay: (PlaybackRequest) -> Unit, onExit: () -> Unit = {}) {
    val context = LocalContext.current
    var exitPrompt by remember { mutableStateOf(false) }
    val stayReq = remember { FocusRequester() }
    BackHandler(enabled = !exitPrompt) { exitPrompt = true }
    LaunchedEffect(exitPrompt) {
        if (exitPrompt) {
            delay(150L)
            runCatching { stayReq.requestFocus() }
        }
    }
    if (exitPrompt) {
        Dialog(onDismissRequest = { exitPrompt = false }) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(SportsPanel)
                    .border(1.dp, SportsBorder, RoundedCornerShape(18.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text("Leave Sports Central?", color = SportsWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SportsPill(
                        label = "Stay",
                        selected = false,
                        onClick = { exitPrompt = false },
                        anchor = stayReq,
                        up = FocusRequester.Default,
                        down = FocusRequester.Default
                    )
                    SportsPill(
                        label = "Exit",
                        selected = false,
                        onClick = onExit,
                        anchor = null,
                        up = FocusRequester.Default,
                        down = FocusRequester.Default
                    )
                }
            }
        }
    }

    remember { FootballData.loadSaved(context) }
    val account = remember { resolveSportsProfile(context) }
    val store = remember { WatchStore(context) }
    var favVersion by remember { mutableStateOf(0) }
    var channels by remember { mutableStateOf<List<SportsChannel>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var searchComplete by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf("") }
    var scanTick by remember { mutableStateOf(0) }

    val returning = remember { SportsReturn.pending.also { SportsReturn.pending = false } }
    val returnKey = remember { if (returning) SportsReturn.channelKey else "" }
    var sport by remember {
        mutableStateOf(
            if (returning) SportChips.firstOrNull { it.label == SportsReturn.sportLabel } ?: SportChips.first()
            else SportChips.first()
        )
    }
    var selectedHubName by remember {
        mutableStateOf(if (returning && SportsReturn.hubName.isNotBlank()) SportsReturn.hubName else HUB_ALL)
    }

    var matches by remember { mutableStateOf<List<FdMatch>>(emptyList()) }
    var matchesLoading by remember { mutableStateOf(true) }
    var matchesError by remember { mutableStateOf("") }
    var reloadTick by remember { mutableStateOf(0) }
    var matchesForceRefresh by remember { mutableStateOf(false) }
    var segment by remember { mutableStateOf("Fixtures") }
    var keyText by remember { mutableStateOf("") }
    var keyNotice by remember { mutableStateOf("") }

    var leagueCode by remember { mutableStateOf("PL") }
    var leagueTables by remember { mutableStateOf<List<FdStandingTable>>(emptyList()) }
    var leagueLoading by remember { mutableStateOf(false) }
    var leagueError by remember { mutableStateOf("") }
    var leagueReloadTick by remember { mutableStateOf(0) }
    var leagueForceRefresh by remember { mutableStateOf(false) }

    val chipTop = remember { FocusRequester() }
    val keyBox = remember { FocusRequester() }
    val applyKey = remember { FocusRequester() }
    val segmentFirst = remember { FocusRequester() }
    val fixturesFirst = remember { FocusRequester() }
    val leaguePillFirst = remember { FocusRequester() }
    val hubFirst = remember { FocusRequester() }
    val previewFocus = remember { FocusRequester() }
    val firstChannel = remember { FocusRequester() }
    val matchdayFirst = remember { FocusRequester() }

    LaunchedEffect(account?.id, scanTick) {
        val acc = account
        if (acc == null) {
            loading = false
            searchComplete = true
            scanError = ""
            return@LaunchedEffect
        }
        channels = emptyList()
        loading = true
        searchComplete = false
        scanError = ""
        val result = loadProfileChannels(context, acc, forceRefresh = scanTick > 0) { chunk ->
            channels = channels + chunk
            loading = false
        }
        scanError = result.error
        loading = false
        searchComplete = true
    }

    LaunchedEffect(reloadTick) {
        var forceNext = matchesForceRefresh
        matchesForceRefresh = false
        while (true) {
            if (FootballData.key.isBlank()) {
                matches = emptyList()
                matchesError = ""
                matchesLoading = false
                return@LaunchedEffect
            }
            matchesLoading = true
            FootballData.matches(-3, 7, forceRefresh = forceNext).fold(
                onSuccess = { matches = it; matchesError = "" },
                onFailure = { matchesError = it.message ?: "Could not load matches" }
            )
            forceNext = false
            matchesLoading = false
            delay(if (matches.any { it.isLive }) 60_000L else 300_000L)
        }
    }

    LaunchedEffect(leagueCode, sport.label, leagueReloadTick) {
        if ((sport.label != "League" && sport.label != "All sports") || FootballData.key.isBlank()) return@LaunchedEffect
        val force = leagueForceRefresh
        leagueForceRefresh = false
        leagueLoading = true
        leagueError = ""
        FootballData.standings(leagueCode, forceRefresh = force).fold(
            onSuccess = { leagueTables = it },
            onFailure = { leagueError = it.message ?: "Could not load the table"; leagueTables = emptyList() }
        )
        leagueLoading = false
    }

    val favKeys = remember(favVersion) { store.favouriteIds() }
    val favChannels = remember(channels, favKeys) { channels.filter { favKeys.contains(chanKey(it)) } }

    // Build hub entries: All Channels first, Favourites (when populated), then populated provider hubs.
    val hubCounts = remember(channels) {
        SportsHubs.associate { hub ->
            hub.name to if (hub.words.isEmpty()) channels.size else channels.count { it.belongsTo(hub) }
        }
    }
    val visibleHubs = remember(channels, favChannels, hubCounts) {
        val list = mutableListOf<Pair<SportsHub, Int>>()
        list.add(SportsHubs.first() to channels.size)
        if (favChannels.isNotEmpty()) {
            list.add(SportsHub(HUB_FAVOURITES, "Your starred sports channels", emptyList()) to favChannels.size)
        }
        val brandHubs = SportsHubs.drop(1)
        val populated = brandHubs.filter { (hubCounts[it.name] ?: 0) > 0 }
        val toShow = if (populated.isNotEmpty()) populated else brandHubs.take(8)
        toShow.forEach { hub -> list.add(hub to (hubCounts[hub.name] ?: 0)) }
        list
    }

    val effectiveHubName = remember(selectedHubName, visibleHubs) {
        if (visibleHubs.any { it.first.name == selectedHubName }) selectedHubName else HUB_ALL
    }
    val selectedHub = remember(effectiveHubName, visibleHubs) {
        visibleHubs.firstOrNull { it.first.name == effectiveHubName }?.first ?: SportsHubs.first()
    }

    val hubChannels = remember(channels, selectedHub, favKeys, favChannels) {
        when (selectedHub.name) {
            HUB_FAVOURITES -> favChannels.sortedBy { it.name.lowercase(Locale.ROOT) }
            HUB_ALL -> channels.sortedWith(
                compareByDescending<SportsChannel> { favKeys.contains(chanKey(it)) }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
            else -> channels
                .filter { it.belongsTo(selectedHub) }
                .sortedWith(
                    compareByDescending<SportsChannel> { favKeys.contains(chanKey(it)) }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                )
        }
    }

    // Track currently previewed channel, restoring the returning channel after fullscreen playback.
    var selectedInHub by remember(effectiveHubName) { mutableStateOf<SportsChannel?>(null) }
    var matchOverride by remember { mutableStateOf<SportsChannel?>(null) }
    var pendingReturnKey by remember { mutableStateOf(returnKey) }
    LaunchedEffect(channels, pendingReturnKey) {
        val target = pendingReturnKey
        if (target.isNotEmpty() && channels.isNotEmpty()) {
            val found = channels.firstOrNull { chanKey(it) == target }
            if (found != null) {
                if (hubChannels.contains(found)) selectedInHub = found else matchOverride = found
            }
            pendingReturnKey = ""
        }
    }

    val previewChannel = matchOverride ?: selectedInHub?.takeIf { hubChannels.contains(it) } ?: hubChannels.firstOrNull()
    val previewSource = if (matchOverride != null && !hubChannels.contains(matchOverride)) channels else hubChannels

    fun toggleFav(c: SportsChannel) {
        val rec = HomeItem(id = chanKey(c), title = c.name, thumb = c.logo, kind = "live", cmd = c.url, accountId = c.account.id)
        store.toggleFavourite(rec)
        favVersion++
    }

    fun entryFor(c: SportsChannel): PlaylistEntry? {
        val rec = c.record
        return if (rec != null && c.account.type == AccountType.STALKER) {
            playbackFor(rec, c.account).entries.firstOrNull()
        } else {
            PlaylistEntry(title = c.name) { c.url }
        }
    }

    fun watch(c: SportsChannel) {
        val source = when {
            hubChannels.contains(c) -> hubChannels
            channels.contains(c) -> channels
            else -> favChannels
        }
        val pairs = source.mapNotNull { ch -> entryFor(ch)?.let { ch to it } }
        val start = pairs.indexOfFirst { it.first == c }.coerceAtLeast(0)
        SportsReturn.pending = true
        SportsReturn.sportLabel = sport.label
        SportsReturn.hubName = effectiveHubName
        SportsReturn.channelKey = chanKey(c)
        onPlay(
            PlaybackRequest(
                entries = pairs.map { it.second },
                startIndex = start,
                player = PlayerChoice.BUILT_IN
            )
        )
    }

    val todayMatches = remember(matches) { matches.filter { isTodayLocal(it.utcMs) }.sortedBy { it.utcMs } }
    val upcomingMatches = remember(matches) { matches.filter { it.label == "UPCOMING" }.sortedBy { it.utcMs } }
    val resultMatches = remember(matches) { matches.filter { it.label == "FULL TIME" }.sortedByDescending { it.utcMs } }
    val liveMatches = remember(matches) { matches.filter { it.isLive } }
    val segmentMatches = when (segment) {
        "Results" -> resultMatches
        "Live" -> liveMatches
        else -> upcomingMatches
    }

    val chipDown = when (sport.label) {
        "Fixtures" -> keyBox
        "League" -> leaguePillFirst
        else -> linkTo(visibleHubs.isNotEmpty(), hubFirst)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SportsBgTop, SportsBgBottom)))
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SportsTopBar(
            accountName = account?.name ?: "No profile",
            channelCount = channels.size,
            loading = loading,
            selectedSport = sport,
            onSelectSport = { sport = it },
            onRescan = { if (!loading) scanTick++ },
            chipTop = chipTop,
            chipDown = chipDown
        )

        if (scanError.isNotBlank() && channels.isEmpty()) {
            Notice("Could not load sports channels ($scanError). Press Rescan to try again.")
        }

        when (sport.label) {
            "League" -> {
                Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    LeagueSection(
                        selected = leagueCode,
                        onSelect = { leagueCode = it },
                        tables = leagueTables,
                        loading = leagueLoading,
                        error = leagueError,
                        hasKey = FootballData.key.isNotBlank(),
                        onRefresh = {
                            leagueForceRefresh = true
                            leagueReloadTick++
                        },
                        chipTop = chipTop,
                        firstPill = leaguePillFirst
                    )
                }
            }
            "Fixtures" -> {
                Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    FixturesPanel(
                        segment = segment,
                        onSegment = { segment = it },
                        list = segmentMatches,
                        counts = mapOf(
                            "Fixtures" to upcomingMatches.size,
                            "Results" to resultMatches.size,
                            "Live" to liveMatches.size
                        ),
                        loading = matchesLoading,
                        error = matchesError,
                        hasKey = FootballData.key.isBlank().not(),
                        keyText = keyText,
                        onKeyText = { keyText = it },
                        keyNotice = keyNotice,
                        onApply = {
                            if (keyText.isBlank()) {
                                keyNotice = "Type your key first."
                            } else {
                                FootballData.saveKey(context, keyText)
                                keyText = ""
                                keyNotice = "Key saved. Loading matches."
                                matchesForceRefresh = true
                                reloadTick++
                                leagueForceRefresh = true
                                leagueReloadTick++
                            }
                        },
                        onClearKey = {
                            FootballData.clearKey(context)
                            keyText = ""
                            keyNotice = "Key cleared."
                            matches = emptyList()
                            matchesError = ""
                            leagueTables = emptyList()
                            leagueError = ""
                            reloadTick++
                        },
                        onRefresh = {
                            keyNotice = "Refreshing matches\u2026"
                            matchesForceRefresh = true
                            reloadTick++
                        },
                        onTuneMatch = { match ->
                            val found = findChannelForMatch(match, channels)
                            if (found != null) {
                                val targetHub = hubForChannel(found)
                                selectedHubName = targetHub.name
                                matchOverride = found
                                sport = SportChips.first()
                            } else {
                                keyNotice = "No channel matched ${match.home} vs ${match.away}."
                            }
                        },
                        chipTop = chipTop,
                        keyBox = keyBox,
                        applyKey = applyKey,
                        segmentFirst = segmentFirst,
                        fixturesFirst = fixturesFirst
                    )
                }
            }
            else -> {
                SportsDashboard(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    hubs = visibleHubs,
                    selectedHub = selectedHub,
                    onSelectHub = { hub ->
                        matchOverride = null
                        selectedHubName = hub.name
                    },
                    hubChannels = hubChannels,
                    previewChannel = previewChannel,
                    loading = loading,
                    onSelectChannel = { ch ->
                        if (previewChannel == ch) {
                            SharedPlayer.handoffToFullscreen = true
                            watch(ch)
                        } else {
                            matchOverride = null
                            selectedInHub = ch
                        }
                    },
                    onPreviousPreview = {
                        if (previewSource.isEmpty()) return@SportsDashboard
                        val i = previewSource.indexOfFirst { it == previewChannel }
                        val next = if (i >= 0) previewSource[(i - 1 + previewSource.size) % previewSource.size] else previewSource.first()
                        if (matchOverride != null && !hubChannels.contains(next)) matchOverride = next
                        else {
                            matchOverride = null
                            selectedInHub = next
                        }
                    },
                    onNextPreview = {
                        if (previewSource.isEmpty()) return@SportsDashboard
                        val i = previewSource.indexOfFirst { it == previewChannel }
                        val next = if (i >= 0) previewSource[(i + 1) % previewSource.size] else previewSource.first()
                        if (matchOverride != null && !hubChannels.contains(next)) matchOverride = next
                        else {
                            matchOverride = null
                            selectedInHub = next
                        }
                    },
                    onWatchFullscreen = { ch ->
                        SharedPlayer.handoffToFullscreen = true
                        watch(ch)
                    },
                    isFavourite = { favKeys.contains(chanKey(it)) },
                    onToggleFavourite = { toggleFav(it) },
                    todayMatches = if (todayMatches.isNotEmpty()) todayMatches else upcomingMatches.take(8),
                    resultMatches = resultMatches,
                    matchesLoading = matchesLoading,
                    matchesError = matchesError,
                    hasFootballKey = FootballData.key.isNotBlank(),
                    onOpenFixturesKey = { sport = SportChips[1] },
                    onTuneMatch = { match ->
                        val found = findChannelForMatch(match, channels)
                        if (found != null) {
                            val targetHub = hubForChannel(found)
                            if (targetHub.name != selectedHub.name) selectedHubName = targetHub.name
                            matchOverride = found
                            "Previewing ${found.name} (${targetHub.name})"
                        } else {
                            "No channel matched ${match.home} vs ${match.away}."
                        }
                    },
                    leagueCode = leagueCode,
                    onCycleLeague = {
                        val idx = LeagueTables.indexOfFirst { it.second == leagueCode }
                        leagueCode = LeagueTables[(idx + 1) % LeagueTables.size].second
                    },
                    onSelectLeagueCode = { leagueCode = it },
                    leagueTables = leagueTables,
                    leagueLoading = leagueLoading,
                    leagueError = leagueError,
                    chipTop = chipTop,
                    hubFirst = hubFirst,
                    previewFocus = previewFocus,
                    firstChannel = firstChannel,
                    matchdayFirst = matchdayFirst
                )
            }
        }
    }
}

/** Top broadcast bar: SPORTS CENTRAL /, segmented sport tabs, profile badge, Rescan, and time. */
@Composable
private fun SportsTopBar(
    accountName: String,
    channelCount: Int,
    loading: Boolean,
    selectedSport: SportChip,
    onSelectSport: (SportChip) -> Unit,
    onRescan: () -> Unit,
    chipTop: FocusRequester,
    chipDown: FocusRequester
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("SPORTS CENTRAL", color = SportsWhite, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
                Text(" /", color = SportsGreen, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("Your world of live sports.", color = SportsMuted, fontSize = 11.sp)
        }

        // Center segmented pill tabs
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SportsPanel, RoundedCornerShape(50))
                .border(1.dp, SportsBorder, RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SportChips.forEach { chip ->
                val active = chip == selectedSport
                val source = remember { MutableInteractionSource() }
                val focused by source.collectIsFocusedAsState()
                val mod = if (active) Modifier.focusRequester(chipTop) else Modifier
                Box(
                    modifier = mod
                        .focusProperties { down = chipDown }
                        .clip(RoundedCornerShape(50))
                        .background(if (active) SportsGreen else Color.Transparent, RoundedCornerShape(50))
                        .border(
                            width = if (focused) 2.dp else 0.dp,
                            color = if (focused) (if (active) SportsWhite else AppTheme.focus) else Color.Transparent,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable(interactionSource = source, indication = null) { onSelectSport(chip) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        chip.label,
                        color = if (active) SportsGreenText else if (focused) SportsWhite else SportsMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile & channel count badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SportsPanel, RoundedCornerShape(50))
                    .border(1.dp, SportsBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UserGlyph(modifier = Modifier.size(13.dp), color = SportsMuted)
                Text(
                    "$accountName \u00B7 $channelCount channels",
                    color = SportsWhite,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            SportsPill(
                label = if (loading) "Scanning\u2026" else "\u21BB Rescan",
                selected = false,
                onClick = onRescan,
                up = FocusRequester.Default,
                down = chipDown,
                compact = true
            )
            Spacer(Modifier.width(12.dp))
            SportsClock()
        }
    }
}

/** 3-column layout (TV/Tablet) with responsive stacked fallback for narrow phone screens. */
@Composable
private fun SportsDashboard(
    modifier: Modifier,
    hubs: List<Pair<SportsHub, Int>>,
    selectedHub: SportsHub,
    onSelectHub: (SportsHub) -> Unit,
    hubChannels: List<SportsChannel>,
    previewChannel: SportsChannel?,
    loading: Boolean,
    onSelectChannel: (SportsChannel) -> Unit,
    onPreviousPreview: () -> Unit,
    onNextPreview: () -> Unit,
    onWatchFullscreen: (SportsChannel) -> Unit,
    isFavourite: (SportsChannel) -> Boolean,
    onToggleFavourite: (SportsChannel) -> Unit,
    todayMatches: List<FdMatch>,
    resultMatches: List<FdMatch>,
    matchesLoading: Boolean,
    matchesError: String,
    hasFootballKey: Boolean,
    onOpenFixturesKey: () -> Unit,
    onTuneMatch: (FdMatch) -> String,
    leagueCode: String,
    onCycleLeague: () -> Unit,
    onSelectLeagueCode: (String) -> Unit,
    leagueTables: List<FdStandingTable>,
    leagueLoading: Boolean,
    leagueError: String,
    chipTop: FocusRequester,
    hubFirst: FocusRequester,
    previewFocus: FocusRequester,
    firstChannel: FocusRequester,
    matchdayFirst: FocusRequester
) {
    var rightTab by remember { mutableStateOf("Today") }
    var matchNotice by remember { mutableStateOf("") }
    val hubListState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val hubFirstTarget = linkTo(hubs.isNotEmpty() && hubListState.firstVisibleItemIndex == 0, hubFirst)
    val channelFirstTarget = linkTo(hubChannels.isNotEmpty() && gridState.firstVisibleItemIndex == 0, firstChannel)

    BoxWithConstraints(modifier = modifier) {
        val wide = maxWidth >= 680.dp
        if (wide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HubsSidebar(
                    modifier = Modifier.weight(0.22f).fillMaxHeight(),
                    listState = hubListState,
                    hubs = hubs,
                    selectedHub = selectedHub,
                    onSelectHub = {
                        matchNotice = ""
                        onSelectHub(it)
                    },
                    chipTop = chipTop,
                    hubFirst = hubFirst,
                    rightTarget = previewFocus
                )

                Column(
                    modifier = Modifier.weight(0.50f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SportsDashboardPreview(
                        modifier = Modifier.fillMaxWidth().weight(0.54f),
                        channel = previewChannel,
                        onPrevious = onPreviousPreview,
                        onNext = onNextPreview,
                        onWatch = { previewChannel?.let(onWatchFullscreen) },
                        previewFocus = previewFocus,
                        upTarget = chipTop,
                        downTarget = channelFirstTarget,
                        leftTarget = hubFirstTarget,
                        rightTarget = matchdayFirst
                    )

                    ChannelGridSection(
                        modifier = Modifier.fillMaxWidth().weight(0.46f),
                        gridState = gridState,
                        hubName = selectedHub.name,
                        channels = hubChannels,
                        activeChannel = previewChannel,
                        loading = loading,
                        onSelectChannel = onSelectChannel,
                        isFavourite = isFavourite,
                        onToggleFavourite = onToggleFavourite,
                        leftTarget = hubFirstTarget,
                        rightTarget = matchdayFirst,
                        firstChannel = firstChannel
                    )
                }

                MatchdayAndStandingsPanel(
                    modifier = Modifier.weight(0.28f).fillMaxHeight(),
                    rightTab = rightTab,
                    onRightTab = { rightTab = it },
                    todayMatches = todayMatches,
                    resultMatches = resultMatches,
                    matchesLoading = matchesLoading,
                    matchesError = matchesError,
                    hasFootballKey = hasFootballKey,
                    onOpenFixturesKey = onOpenFixturesKey,
                    matchNotice = matchNotice,
                    onClickMatch = { match -> matchNotice = onTuneMatch(match) },
                    leagueCode = leagueCode,
                    onCycleLeague = onCycleLeague,
                    onSelectLeagueCode = onSelectLeagueCode,
                    leagueTables = leagueTables,
                    leagueLoading = leagueLoading,
                    leagueError = leagueError,
                    chipTop = chipTop,
                    leftTarget = previewFocus,
                    firstItem = matchdayFirst
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SportsDashboardPreview(
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                    channel = previewChannel,
                    onPrevious = onPreviousPreview,
                    onNext = onNextPreview,
                    onWatch = { previewChannel?.let(onWatchFullscreen) },
                    previewFocus = previewFocus,
                    upTarget = chipTop,
                    downTarget = hubFirstTarget,
                    leftTarget = FocusRequester.Default,
                    rightTarget = FocusRequester.Default
                )
                HubsSidebar(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    listState = hubListState,
                    hubs = hubs,
                    selectedHub = selectedHub,
                    onSelectHub = {
                        matchNotice = ""
                        onSelectHub(it)
                    },
                    chipTop = previewFocus,
                    hubFirst = hubFirst,
                    rightTarget = channelFirstTarget
                )
                ChannelGridSection(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    gridState = gridState,
                    hubName = selectedHub.name,
                    channels = hubChannels,
                    activeChannel = previewChannel,
                    loading = loading,
                    onSelectChannel = onSelectChannel,
                    isFavourite = isFavourite,
                    onToggleFavourite = onToggleFavourite,
                    leftTarget = FocusRequester.Default,
                    rightTarget = FocusRequester.Default,
                    firstChannel = firstChannel
                )
                MatchdayAndStandingsPanel(
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                    rightTab = rightTab,
                    onRightTab = { rightTab = it },
                    todayMatches = todayMatches,
                    resultMatches = resultMatches,
                    matchesLoading = matchesLoading,
                    matchesError = matchesError,
                    hasFootballKey = hasFootballKey,
                    onOpenFixturesKey = onOpenFixturesKey,
                    matchNotice = matchNotice,
                    onClickMatch = { match -> matchNotice = onTuneMatch(match) },
                    leagueCode = leagueCode,
                    onCycleLeague = onCycleLeague,
                    onSelectLeagueCode = onSelectLeagueCode,
                    leagueTables = leagueTables,
                    leagueLoading = leagueLoading,
                    leagueError = leagueError,
                    chipTop = channelFirstTarget,
                    leftTarget = FocusRequester.Default,
                    firstItem = matchdayFirst
                )
            }
        }
    }
}

/** Left column: HUBS panel with brand icons and channel counts. */
@Composable
private fun HubsSidebar(
    modifier: Modifier,
    listState: androidx.compose.foundation.lazy.LazyListState,
    hubs: List<Pair<SportsHub, Int>>,
    selectedHub: SportsHub,
    onSelectHub: (SportsHub) -> Unit,
    chipTop: FocusRequester,
    hubFirst: FocusRequester,
    rightTarget: FocusRequester
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SportsPanel, RoundedCornerShape(18.dp))
            .border(1.dp, SportsBorder, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            GridGlyph(modifier = Modifier.size(13.dp), color = SportsMuted)
            Text("HUBS", color = SportsMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(hubs, key = { _, pair -> pair.first.name }) { index, (hub, count) ->
                val selected = hub.name == selectedHub.name
                val source = remember { MutableInteractionSource() }
                val focused by source.collectIsFocusedAsState()
                val bring = remember { BringIntoViewRequester() }
                LaunchedEffect(focused) { if (focused) bring.bringIntoView() }

                val shape = RoundedCornerShape(11.dp)
                val rowMod = if (index == 0) Modifier.focusRequester(hubFirst) else Modifier
                Row(
                    modifier = rowMod
                        .fillMaxWidth()
                        .height(42.dp)
                        .bringIntoViewRequester(bring)
                        .focusProperties {
                            if (index == 0) up = chipTop
                            right = rightTarget
                        }
                        .clip(shape)
                        .background(if (selected) SportsSelected else SportsCard, shape)
                        .border(
                            width = if (focused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
                            color = when {
                                focused -> AppTheme.focus
                                selected -> SportsGreen
                                else -> Color(0x18FFFFFF)
                            },
                            shape = shape
                        )
                        .clickable(interactionSource = source, indication = null) { onSelectHub(hub) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    HubBrandBadge(hub.name)
                    Text(
                        hub.name,
                        color = if (selected || focused) SportsWhite else Color(0xFFDCE4F2),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SportsGreen)
                        )
                    }
                    Text(
                        count.toString(),
                        color = if (selected) SportsWhite else SportsMuted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** Center top: 16:9 inline player with floating LIVE badge, Prev / WATCH / Next, and Mute button. */
@Composable
private fun SportsDashboardPreview(
    modifier: Modifier,
    channel: SportsChannel?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onWatch: () -> Unit,
    previewFocus: FocusRequester,
    upTarget: FocusRequester,
    downTarget: FocusRequester,
    leftTarget: FocusRequester,
    rightTarget: FocusRequester
) {
    val context = LocalContext.current
    val player = remember { SharedPlayer.get(context) }
    var audible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun toggleAudio() {
        audible = !audible
        SharedPlayer.muted = !audible
        SharedPlayer.applyVolume()
    }

    LaunchedEffect(channel) {
        error = ""
        val current = channel
        if (current == null) {
            player.stop()
            SharedPlayer.currentKey = ""
            SharedPlayer.hasMedia = false
            loading = false
            return@LaunchedEffect
        }
        val expectedKey = current.record?.id ?: chanKey(current)
        if (SharedPlayer.currentKey == expectedKey && SharedPlayer.hasMedia) {
            SharedPlayer.muted = !audible
            SharedPlayer.applyVolume()
            loading = false
            player.playWhenReady = true
            return@LaunchedEffect
        }
        loading = true
        delay(450L)
        player.stop()
        SharedPlayer.muted = !audible
        SharedPlayer.applyVolume()
        try {
            val url = if (current.account.type == AccountType.STALKER && current.record != null) {
                withContext(Dispatchers.IO) {
                    val repo = PortalRepository()
                    val token = openPortalSession(current.account, repo)
                    SharedPlayer.setHeaders(SharedPlayer.headersFor(current.account, token))
                    repo.streamFor(current.account, token, current.record.cmd, current.record.id)
                }
            } else {
                SharedPlayer.setHeaders(emptyMap())
                current.url
            }
            if (url.isBlank()) {
                SharedPlayer.currentKey = ""
                SharedPlayer.hasMedia = false
                error = "This channel has no playable stream."
            } else {
                SharedPlayer.currentKey = expectedKey
                SharedPlayer.hasMedia = true
                SharedPlayer.lastUrl = url
                player.setMediaItem(MediaItem.fromUri(url))
                player.prepare()
                player.playWhenReady = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SharedPlayer.currentKey = ""
            SharedPlayer.hasMedia = false
            error = e.message ?: "Preview unavailable"
        }
        loading = false
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!SharedPlayer.handoffToFullscreen) {
                SharedPlayer.stopPlayback()
            }
        }
    }

    val boxSource = remember { MutableInteractionSource() }
    val boxFocused by boxSource.collectIsFocusedAsState()
    val watchFocus = remember { FocusRequester() }
    val prevFocus = remember { FocusRequester() }
    val nextFocus = remember { FocusRequester() }
    val muteFocus = remember { FocusRequester() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF050A13), RoundedCornerShape(16.dp))
            .border(
                width = if (boxFocused) 2.5.dp else 1.dp,
                color = if (boxFocused) AppTheme.focus else SportsBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .focusRequester(previewFocus)
            .focusProperties {
                up = upTarget
                down = watchFocus
                left = leftTarget
                right = rightTarget
            }
            .onPreviewKeyEvent { event ->
                if (!boxFocused || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onPrevious(); true }
                    Key.DirectionRight -> { onNext(); true }
                    else -> false
                }
            }
            .clickable(interactionSource = boxSource, indication = null) { toggleAudio() },
        contentAlignment = Alignment.Center
    ) {
        if (channel != null) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = player } },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize()
            )
            if (loading || error.isNotBlank()) {
                RemoteThumb(channel.logo, channel.name, Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(Color(0x99060B14)))
            }

            // Top-left live channel pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB809101B))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(SportsGreen))
                Text("LIVE", color = SportsGreen, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                Text(channel.name, color = SportsWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (error.isNotBlank()) {
                Text(
                    error,
                    color = Color(0xFFFF9B9B),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC060B14))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Bottom-center floating Prev / WATCH / Next controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PreviewSquareButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .focusRequester(prevFocus)
                        .focusProperties {
                            up = previewFocus
                            down = downTarget
                            left = leftTarget
                            right = watchFocus
                        }
                ) {
                    Text("\u25C0", color = SportsWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                val watchSource = remember { MutableInteractionSource() }
                val watchFocused by watchSource.collectIsFocusedAsState()
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SportsGreen, RoundedCornerShape(10.dp))
                        .border(
                            width = if (watchFocused) 2.5.dp else 0.dp,
                            color = if (watchFocused) SportsWhite else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .focusRequester(watchFocus)
                        .focusProperties {
                            up = previewFocus
                            down = downTarget
                            left = prevFocus
                            right = nextFocus
                        }
                        .clickable(interactionSource = watchSource, indication = null, onClick = onWatch)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("\u25B6", color = SportsGreenText, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    Text("WATCH", color = SportsGreenText, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                }

                PreviewSquareButton(
                    onClick = onNext,
                    modifier = Modifier
                        .focusRequester(nextFocus)
                        .focusProperties {
                            up = previewFocus
                            down = downTarget
                            left = watchFocus
                            right = muteFocus
                        }
                ) {
                    Text("\u25B6", color = SportsWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Bottom-right Mute / Unmute icon button
            PreviewSquareButton(
                onClick = { toggleAudio() },
                active = audible,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 12.dp)
                    .focusRequester(muteFocus)
                    .focusProperties {
                        up = previewFocus
                        down = downTarget
                        left = nextFocus
                        right = rightTarget
                    }
            ) {
                SpeakerGlyph(
                    muted = !audible,
                    color = if (audible) SportsGreen else SportsMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Text("Select a hub or channel to preview", color = SportsMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PreviewSquareButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .background(if (active) SportsSelected else Color(0xC2111A2B), shape)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) AppTheme.focus else if (active) SportsGreen else Color(0x28FFFFFF),
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Center bottom: 3-column grid of channel cards with logo, quality pill, star, and channel title. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelGridSection(
    modifier: Modifier,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    hubName: String,
    channels: List<SportsChannel>,
    activeChannel: SportsChannel?,
    loading: Boolean,
    onSelectChannel: (SportsChannel) -> Unit,
    isFavourite: (SportsChannel) -> Boolean,
    onToggleFavourite: (SportsChannel) -> Unit,
    leftTarget: FocusRequester,
    rightTarget: FocusRequester,
    firstChannel: FocusRequester
) {
    when {
        loading && channels.isEmpty() -> Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SportsPanel)
                .border(1.dp, SportsBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Searching your profile for $hubName channels\u2026", color = SportsMuted, fontSize = 12.sp)
        }
        channels.isEmpty() -> Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SportsPanel)
                .border(1.dp, SportsBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("No $hubName channels found in this profile.", color = SportsMuted, fontSize = 12.sp)
        }
        else -> LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 2.dp)
        ) {
            gridItemsIndexed(channels, key = { _, ch -> chanKey(ch) }) { index, channel ->
                val isSelected = channel == activeChannel
                val fav = isFavourite(channel)
                val quality = remember(channel.name) { channelQualityBadge(channel.name) }
                val source = remember { MutableInteractionSource() }
                val focused by source.collectIsFocusedAsState()
                val bring = remember { BringIntoViewRequester() }
                LaunchedEffect(focused) { if (focused) bring.bringIntoView() }

                val shape = RoundedCornerShape(12.dp)
                val cardMod = if (index == 0) Modifier.focusRequester(firstChannel) else Modifier
                Column(
                    modifier = cardMod
                        .height(94.dp)
                        .bringIntoViewRequester(bring)
                        .focusProperties {
                            if (index % 3 == 0) left = leftTarget
                            if (index % 3 == 2) right = rightTarget
                        }
                        .clip(shape)
                        .background(if (isSelected) SportsSelected else SportsCard, shape)
                        .border(
                            width = if (focused) 2.5.dp else if (isSelected) 1.5.dp else 1.dp,
                            color = when {
                                focused -> AppTheme.focus
                                isSelected -> SportsGreen
                                else -> Color(0x1EFFFFFF)
                            },
                            shape = shape
                        )
                        .combinedClickable(
                            interactionSource = source,
                            indication = null,
                            onClick = { onSelectChannel(channel) },
                            onLongClick = { onToggleFavourite(channel) }
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RemoteThumb(
                            url = channel.logo,
                            fallback = channel.name,
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (quality.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF1A263B))
                                        .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(quality, color = SportsMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .focusProperties { canFocus = false }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onToggleFavourite(channel) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (fav) "\u2605" else "\u2606",
                                    color = if (fav) SportsGold else SportsMuted,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Text(
                        channel.name,
                        color = SportsWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Right column: MATCHDAY (Today / Results / Table) + STANDINGS preview table. */
@Composable
private fun MatchdayAndStandingsPanel(
    modifier: Modifier,
    rightTab: String,
    onRightTab: (String) -> Unit,
    todayMatches: List<FdMatch>,
    resultMatches: List<FdMatch>,
    matchesLoading: Boolean,
    matchesError: String,
    hasFootballKey: Boolean,
    onOpenFixturesKey: () -> Unit,
    matchNotice: String,
    onClickMatch: (FdMatch) -> Unit,
    leagueCode: String,
    onCycleLeague: () -> Unit,
    onSelectLeagueCode: (String) -> Unit,
    leagueTables: List<FdStandingTable>,
    leagueLoading: Boolean,
    leagueError: String,
    chipTop: FocusRequester,
    leftTarget: FocusRequester,
    firstItem: FocusRequester
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SportsPanel, RoundedCornerShape(18.dp))
            .border(1.dp, SportsBorder, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("MATCHDAY", color = SportsMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)

        // Sub-tabs: Today / Results / Table
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Today", "Results", "Table").forEachIndexed { index, label ->
                    val active = rightTab == label
                    val source = remember { MutableInteractionSource() }
                    val focused by source.collectIsFocusedAsState()
                    val tabMod = if (index == 0) Modifier.focusRequester(firstItem) else Modifier
                    Column(
                        modifier = tabMod
                            .weight(1f)
                            .focusProperties {
                                up = chipTop
                                if (index == 0) left = leftTarget
                            }
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .border(
                                width = if (focused) 1.5.dp else 0.dp,
                                color = if (focused) AppTheme.focus else Color.Transparent,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable(interactionSource = source, indication = null) { onRightTab(label) }
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            label,
                            color = if (active || focused) SportsWhite else SportsMuted,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (active) SportsGreen else Color.Transparent)
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x18FFFFFF)))
        }

        if (matchNotice.isNotBlank()) {
            Text(matchNotice, color = SportsGreen, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        if (rightTab == "Table") {
            // Expanded standings inside the right panel
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(LeagueTables) { _, (name, code) ->
                    val active = code == leagueCode
                    val source = remember { MutableInteractionSource() }
                    val focused by source.collectIsFocusedAsState()
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) SportsSelected else SportsCard, RoundedCornerShape(50))
                            .border(
                                width = if (focused) 2.dp else 1.dp,
                                color = if (focused) AppTheme.focus else if (active) SportsGreen else Color(0x20FFFFFF),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable(interactionSource = source, indication = null) { onSelectLeagueCode(code) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(code, color = if (active) SportsWhite else SportsMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            CompactStandingsBlock(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                leagueCode = leagueCode,
                onCycleLeague = onCycleLeague,
                tables = leagueTables,
                loading = leagueLoading,
                error = leagueError,
                hasKey = hasFootballKey,
                onOpenFixturesKey = onOpenFixturesKey,
                showHeader = false
            )
        } else {
            val activeList = if (rightTab == "Results") resultMatches else todayMatches
            Box(modifier = Modifier.weight(0.54f).fillMaxWidth()) {
                when {
                    !hasFootballKey -> CompactApiNotice(
                        message = "Connect football-data.org key to view live scores and matchday fixtures.",
                        actionLabel = "Set API Key",
                        onAction = onOpenFixturesKey
                    )
                    matchesLoading && activeList.isEmpty() -> Text("Loading matches\u2026", color = SportsMuted, fontSize = 12.sp)
                    matchesError.isNotBlank() && activeList.isEmpty() -> Text("Could not load matches ($matchesError).", color = SportsMuted, fontSize = 11.sp)
                    activeList.isEmpty() -> Text(
                        if (rightTab == "Results") "No recent results." else "No fixtures in range.",
                        color = SportsMuted,
                        fontSize = 12.sp
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        itemsIndexed(activeList, key = { _, m -> "${rightTab}:${m.id}" }) { _, match ->
                            CompactMatchRow(
                                match = match,
                                leftTarget = leftTarget,
                                onClick = { onClickMatch(match) }
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x18FFFFFF)))

            CompactStandingsBlock(
                modifier = Modifier.weight(0.46f).fillMaxWidth(),
                leagueCode = leagueCode,
                onCycleLeague = onCycleLeague,
                tables = leagueTables,
                loading = leagueLoading,
                error = leagueError,
                hasKey = hasFootballKey,
                onOpenFixturesKey = onOpenFixturesKey,
                showHeader = true
            )
        }
    }
}

@Composable
private fun CompactMatchRow(
    match: FdMatch,
    leftTarget: FocusRequester,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }

    val shape = RoundedCornerShape(10.dp)
    val timeStr = remember(match.utcMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(match.utcMs)) }
    val summary = remember(match) {
        when {
            match.homeScore != null && match.awayScore != null ->
                "${match.home} ${match.homeScore}-${match.awayScore} ${match.away}"
            else ->
                "${match.home} vs ${match.away}"
        }
    }
    val tag = when {
        match.status == "IN_PLAY" -> "LIVE"
        match.status == "PAUSED" -> "HT"
        match.label == "FULL TIME" -> "FT"
        else -> timeStr
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bring)
            .focusProperties { left = leftTarget }
            .clip(shape)
            .background(SportsCard, shape)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) AppTheme.focus else Color(0x1CFFFFFF),
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RemoteThumb(
            url = match.homeLogo,
            fallback = match.home,
            modifier = Modifier.size(22.dp).clip(CircleShape)
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                summary,
                color = SportsWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                " \u00B7 $tag",
                color = if (match.isLive) SportsGreen else SportsMuted,
                fontSize = 11.sp,
                fontWeight = if (match.isLive) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
        if (match.isLive) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0x332ECC9A)),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SportsGreen))
            }
        } else {
            RemoteThumb(
                url = match.awayLogo,
                fallback = match.away,
                modifier = Modifier.size(22.dp).clip(CircleShape)
            )
        }
    }
}

@Composable
private fun CompactStandingsBlock(
    modifier: Modifier,
    leagueCode: String,
    onCycleLeague: () -> Unit,
    tables: List<FdStandingTable>,
    loading: Boolean,
    error: String,
    hasKey: Boolean,
    onOpenFixturesKey: () -> Unit,
    showHeader: Boolean
) {
    val leagueName = LeagueTables.firstOrNull { it.second == leagueCode }?.first ?: leagueCode
    val rows = tables.firstOrNull()?.rows.orEmpty()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("STANDINGS", color = SportsMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                val pillSource = remember { MutableInteractionSource() }
                val pillFocused by pillSource.collectIsFocusedAsState()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SportsCard, RoundedCornerShape(50))
                        .border(1.dp, if (pillFocused) AppTheme.focus else Color(0x28FFFFFF), RoundedCornerShape(50))
                        .clickable(interactionSource = pillSource, indication = null, onClick = onCycleLeague)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("$leagueCode \u25BE", color = SportsGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        when {
            !hasKey -> CompactApiNotice(
                message = "$leagueName table appears once your API key is set.",
                actionLabel = "Add Key",
                onAction = onOpenFixturesKey
            )
            loading && rows.isEmpty() -> Text("Loading $leagueName table\u2026", color = SportsMuted, fontSize = 11.sp)
            error.isNotBlank() && rows.isEmpty() -> Text("Could not load table ($error).", color = SportsMuted, fontSize = 11.sp)
            rows.isEmpty() -> Text("No league table available for $leagueName.", color = SportsMuted, fontSize = 11.sp)
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#", color = SportsMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                    Text("Team", color = SportsMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("P", color = SportsMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
                    Text("GD", color = SportsMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                    Text("Pts", color = SportsMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(rows, key = { _, r -> "${leagueCode}:${r.position}:${r.team}" }) { _, r ->
                        val gd = if (r.goalDiff > 0) "+${r.goalDiff}" else r.goalDiff.toString()
                        val posColor = when {
                            r.position == 1 -> SportsGold
                            r.position <= 4 -> SportsGreen
                            else -> SportsMuted
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(r.position.toString(), color = posColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                            Text(r.team, color = SportsWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(r.played.toString(), color = SportsMuted, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
                            Text(gd, color = SportsMuted, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                            Text(r.points.toString(), color = SportsWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(28.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactApiNotice(message: String, actionLabel: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SportsCard)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(message, color = SportsMuted, fontSize = 11.sp)
        SportsPill(
            label = actionLabel,
            selected = true,
            onClick = onAction,
            up = FocusRequester.Default,
            down = FocusRequester.Default,
            compact = true
        )
    }
}

/** The Fixtures tab: API key input, Apply / Refresh / Clear key, segments, and matches grouped by day. */
@Composable
private fun FixturesPanel(
    segment: String,
    onSegment: (String) -> Unit,
    list: List<FdMatch>,
    counts: Map<String, Int>,
    loading: Boolean,
    error: String,
    hasKey: Boolean,
    keyText: String,
    onKeyText: (String) -> Unit,
    keyNotice: String,
    onApply: () -> Unit,
    onClearKey: () -> Unit,
    onRefresh: () -> Unit,
    onTuneMatch: (FdMatch) -> Unit,
    chipTop: FocusRequester,
    keyBox: FocusRequester,
    applyKey: FocusRequester,
    segmentFirst: FocusRequester,
    fixturesFirst: FocusRequester
) {
    val groupedByDay = remember(list) { list.groupBy { localDayKey(it.utcMs) }.entries.toList() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SportsPanel)
                .border(1.dp, SportsBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("API KEY", color = SportsMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            BasicTextField(
                value = keyText,
                onValueChange = onKeyText,
                singleLine = true,
                textStyle = TextStyle(color = SportsWhite, fontSize = 13.sp),
                modifier = Modifier
                    .focusRequester(keyBox)
                    .focusProperties {
                        up = chipTop
                        down = segmentFirst
                    }
                    .width(340.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SportsCard)
                    .border(1.dp, SportsBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                decorationBox = { inner ->
                    Box {
                        if (keyText.isEmpty()) {
                            Text("Type your football-data.org key", color = SportsMuted, fontSize = 12.sp)
                        }
                        inner()
                    }
                }
            )
            SportsPill(
                label = "Apply",
                selected = true,
                onClick = onApply,
                anchor = applyKey,
                up = chipTop,
                down = segmentFirst
            )
            if (hasKey) {
                SportsPill(
                    label = "\u21BB Refresh",
                    selected = false,
                    onClick = onRefresh,
                    up = chipTop,
                    down = segmentFirst
                )
                SportsPill(
                    label = "Clear key",
                    selected = false,
                    onClick = onClearKey,
                    up = chipTop,
                    down = segmentFirst
                )
            }
            Text(
                if (hasKey) "Connected" else "Not set",
                color = if (hasKey) SportsGreen else SportsMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (keyNotice.isNotBlank()) {
            Text(keyNotice, color = SportsGreen, fontSize = 12.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Fixtures", "Results", "Live").forEachIndexed { index, s ->
                val count = counts[s] ?: 0
                val label = if (hasKey && count > 0) "$s ($count)" else s
                SportsPill(
                    label = label,
                    selected = s == segment,
                    onClick = { onSegment(s) },
                    anchor = if (index == 0) segmentFirst else null,
                    up = keyBox,
                    down = linkTo(list.isNotEmpty(), fixturesFirst)
                )
            }
        }

        when {
            !hasKey -> Notice("Type your football-data.org key above and press Apply to load fixtures, live scores and league tables.")
            loading && list.isEmpty() -> Notice("Loading matches\u2026")
            error.isNotBlank() && list.isEmpty() -> Notice("Could not load matches ($error).")
            list.isEmpty() -> Notice(
                when (segment) {
                    "Results" -> "No finished matches in the last 3 days."
                    "Live" -> "No live matches right now."
                    else -> "No upcoming fixtures in the next 7 days."
                }
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                groupedByDay.forEachIndexed { dayIndex, (_, dayMatches) ->
                    Text(
                        dayHeading(dayMatches.first().utcMs),
                        color = SportsGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(dayMatches, key = { _, m -> m.id }) { matchIndex, m ->
                            MatchCard(
                                match = m,
                                anchor = if (dayIndex == 0 && matchIndex == 0) fixturesFirst else null,
                                up = segmentFirst,
                                onClick = { onTuneMatch(m) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SportsPanel)
            .border(1.dp, SportsBorder, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text(text, color = SportsMuted, fontSize = 12.sp)
    }
}

@Composable
private fun MatchCard(
    match: FdMatch,
    anchor: FocusRequester?,
    up: FocusRequester,
    onClick: () -> Unit = {}
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) bring.bringIntoView() }
    val shape = RoundedCornerShape(14.dp)
    val statusDetail = matchStatusDetail(match)
    val linked = if (anchor != null) Modifier.focusRequester(anchor) else Modifier
    Column(
        modifier = linked
            .focusProperties { this.up = up }
            .bringIntoViewRequester(bring)
            .width(290.dp)
            .clip(shape)
            .background(SportsCard, shape)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) AppTheme.focus else SportsBorder,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                match.competition,
                color = SportsMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                match.label,
                color = if (match.isLive) SportsGreen else SportsMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RemoteThumb(match.homeLogo, match.home, Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
            Text(match.home, color = SportsWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(match.homeScore?.toString().orEmpty(), color = SportsWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RemoteThumb(match.awayLogo, match.away, Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
            Text(match.away, color = SportsWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(match.awayScore?.toString().orEmpty(), color = SportsWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(statusDetail, color = if (match.isLive) SportsGreen else SportsMuted, fontSize = 11.sp)
    }
}

@Composable
private fun SportsPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    anchor: FocusRequester? = null,
    up: FocusRequester,
    down: FocusRequester,
    iconUrl: String = "",
    compact: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    val linked = if (anchor != null) Modifier.focusRequester(anchor) else Modifier
    Box(
        modifier = linked
            .focusProperties {
                this.up = up
                this.down = down
            }
            .height(if (compact) 30.dp else 36.dp)
            .clip(shape)
            .background(if (selected) SportsGreen else SportsPanel, shape)
            .border(
                width = if (focused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
                color = when {
                    focused -> if (selected) SportsWhite else AppTheme.focus
                    selected -> SportsGreen
                    else -> SportsBorder
                },
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (iconUrl.isNotBlank()) {
                RemoteThumb(
                    url = iconUrl,
                    fallback = label,
                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                )
            }
            Text(
                label,
                color = if (selected) SportsGreenText else SportsWhite,
                fontSize = if (compact) 11.sp else 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SportsClock() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            val ms = System.currentTimeMillis()
            now = Date(ms)
            val delayMs = (60_000L - (ms % 60_000L)).coerceAtLeast(1_000L)
            delay(delayMs)
        }
    }
    val clockTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    Text(clockTime, color = SportsWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

/** Brand mini-badge for each broadcaster hub in the left sidebar. */
@Composable
private fun HubBrandBadge(hubName: String) {
    val (bg, fg, tag) = when (hubName) {
        HUB_ALL -> Triple(Color(0xFF1A2840), SportsWhite, "TV")
        HUB_FAVOURITES -> Triple(Color(0xFF2D2512), SportsGold, "\u2605")
        "Hub Premier" -> Triple(Color(0xFF231838), Color(0xFFE5B8FF), "HP")
        "Sky Sports" -> Triple(Color(0xFF0E336E), Color(0xFFFDFDFF), "sky")
        "BeIN Sports" -> Triple(Color(0xFF3E1C59), Color(0xFFEBD9FF), "beIN")
        "SuperSport" -> Triple(Color(0xFF122C4A), Color(0xFFFF5A5F), "SS")
        "TNT Sports" -> Triple(Color(0xFF4F1254), Color(0xFFFF7CE5), "TNT")
        "ESPN" -> Triple(Color(0xFF5A1418), Color(0xFFFF6B6B), "E")
        "DAZN" -> Triple(Color(0xFF1C2330), SportsWhite, "DZ")
        "Eurosport" -> Triple(Color(0xFF16274B), Color(0xFF7CB8FF), "ES")
        else -> Triple(Color(0xFF1A2840), SportsGreen, hubName.take(2).uppercase(Locale.ROOT))
    }
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg, RoundedCornerShape(7.dp))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(tag, color = fg, fontSize = if (tag.length >= 3) 8.sp else 10.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun GridGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val gap = size.width * 0.18f
        val cell = (size.width - gap) / 2f
        val r = CornerRadius(cell * 0.28f, cell * 0.28f)
        for (row in 0..1) {
            for (col in 0..1) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = r
                )
            }
        }
    }
}

@Composable
private fun UserGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val headR = size.minDimension * 0.22f
        drawCircle(
            color = color,
            radius = headR,
            center = Offset(size.width / 2f, size.height * 0.30f)
        )
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.88f)
            quadraticTo(size.width / 2f, size.height * 0.50f, size.width * 0.84f, size.height * 0.88f)
        }
        drawPath(path, color = color, style = Stroke(width = size.minDimension * 0.14f, cap = StrokeCap.Round))
    }
}

@Composable
private fun SpeakerGlyph(muted: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val speaker = Path().apply {
            moveTo(w * 0.14f, h * 0.36f)
            lineTo(w * 0.34f, h * 0.36f)
            lineTo(w * 0.56f, h * 0.18f)
            lineTo(w * 0.56f, h * 0.82f)
            lineTo(w * 0.34f, h * 0.64f)
            lineTo(w * 0.14f, h * 0.64f)
            close()
        }
        drawPath(speaker, color = color, style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
        if (muted) {
            drawLine(color, Offset(w * 0.68f, h * 0.34f), Offset(w * 0.90f, h * 0.66f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.90f, h * 0.34f), Offset(w * 0.68f, h * 0.66f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
        } else {
            drawArc(
                color = color,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w * 0.54f, h * 0.28f),
                size = Size(w * 0.26f, h * 0.44f),
                style = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w * 0.58f, h * 0.14f),
                size = Size(w * 0.36f, h * 0.72f),
                style = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun isTodayLocal(utcMs: Long): Boolean {
    val f = SimpleDateFormat("yyyyMMdd", Locale.US)
    return f.format(Date(utcMs)) == f.format(Date())
}

private fun localDayKey(utcMs: Long): String =
    SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(utcMs))

private fun dayHeading(utcMs: Long): String {
    val today = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = utcMs }
    val sameYear = today.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    val dayDiff = target.get(Calendar.DAY_OF_YEAR) - today.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "TODAY"
        sameYear && dayDiff == 1 -> "TOMORROW"
        sameYear && dayDiff == -1 -> "YESTERDAY"
        else -> SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(utcMs)).uppercase(Locale.getDefault())
    }
}

private fun matchStatusDetail(match: FdMatch): String {
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(match.utcMs))
    val date = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(match.utcMs))
    return when (match.label) {
        "UPCOMING" -> if (isTodayLocal(match.utcMs)) "Kick-off $time" else "$date \u00B7 $time"
        "HALF TIME" -> "Half time"
        "LIVE" -> "Live now"
        "FULL TIME" -> if (isTodayLocal(match.utcMs)) "Full time \u00B7 $time" else "Full time \u00B7 $date"
        "DELAYED" -> match.status.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
        else -> ""
    }
}

private fun formatGroupName(raw: String): String {
    val cleaned = raw.trim()
    if (cleaned.isBlank() || cleaned.equals("REGULAR_SEASON", ignoreCase = true)) return ""
    return cleaned.split("_")
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            if (part.length == 1) part.uppercase(Locale.ROOT)
            else part.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
        }
}

/** The League tab: competition switcher, refresh pill, and full standings table. */
@Composable
private fun LeagueSection(
    selected: String,
    onSelect: (String) -> Unit,
    tables: List<FdStandingTable>,
    loading: Boolean,
    error: String,
    hasKey: Boolean,
    onRefresh: () -> Unit,
    chipTop: FocusRequester,
    firstPill: FocusRequester
) {
    val tablesFocus = remember { FocusRequester() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(LeagueTables) { index, (name, code) ->
                    SportsPill(
                        label = name,
                        selected = code == selected,
                        onClick = { onSelect(code) },
                        anchor = if (index == 0) firstPill else null,
                        up = chipTop,
                        down = if (tables.isEmpty()) FocusRequester.Default else tablesFocus,
                        iconUrl = leagueLogo(code)
                    )
                }
            }
            if (hasKey) {
                SportsPill(
                    label = if (loading) "Loading\u2026" else "\u21BB Refresh",
                    selected = false,
                    onClick = { if (!loading) onRefresh() },
                    up = chipTop,
                    down = if (tables.isEmpty()) FocusRequester.Default else tablesFocus
                )
            }
        }
        when {
            !hasKey -> Notice("Add your football-data.org key in Fixtures to see league tables.")
            loading && tables.isEmpty() -> Notice("Loading the table\u2026")
            error.isNotBlank() -> Notice("Could not load the table ($error).")
            tables.isEmpty() -> Notice("This competition has no league table on your plan. Knockout cups such as the FA Cup have none.")
            else -> {
                val tableScroll = rememberScrollState()
                val scope = rememberCoroutineScope()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp)
                        .focusRequester(tablesFocus)
                        .focusProperties { up = firstPill }
                        .verticalScroll(tableScroll)
                        .focusable()
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (e.key) {
                                Key.DirectionDown -> {
                                    scope.launch { tableScroll.animateScrollBy(180f) }
                                    true
                                }
                                Key.DirectionUp -> {
                                    if (tableScroll.value == 0) return@onPreviewKeyEvent false
                                    scope.launch { tableScroll.animateScrollBy(-180f) }
                                    true
                                }
                                else -> false
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    tables.forEach { StandingsTable(it, leagueLogo(selected)) }
                }
            }
        }
    }
}

@Composable
private fun StandingsTable(table: FdStandingTable, competitionLogo: String) {
    val formattedGroup = formatGroupName(table.group)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SportsPanel)
            .border(1.dp, SportsBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RemoteThumb(
                url = competitionLogo,
                fallback = "League",
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(9.dp))
            )
            Column {
                Text("LEAGUE TABLE", color = SportsWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (formattedGroup.isNotBlank()) {
                    Text(formattedGroup, color = SportsGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        TableLine(listOf("#", "Team", "P", "W", "D", "L", "GF", "GA", "GD", "Pts"), bold = true, muted = true)
        table.rows.forEach { r ->
            val gd = if (r.goalDiff > 0) "+${r.goalDiff}" else r.goalDiff.toString()
            TableLine(
                listOf(
                    r.position.toString(),
                    r.team,
                    r.played.toString(),
                    r.won.toString(),
                    r.draw.toString(),
                    r.lost.toString(),
                    r.goalsFor.toString(),
                    r.goalsAgainst.toString(),
                    gd,
                    r.points.toString()
                ),
                bold = false,
                muted = false
            )
        }
    }
}

@Composable
private fun TableLine(cells: List<String>, bold: Boolean, muted: Boolean) {
    val widths = listOf(36, 0, 36, 36, 36, 36, 42, 42, 42, 46)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { i, text ->
            val color = if (muted) SportsMuted else SportsWhite
            val weight = if (bold || i == 9) FontWeight.Bold else FontWeight.Normal
            if (widths[i] == 0) {
                Text(text, color = color, fontSize = 12.sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            } else {
                Text(text, color = color, fontSize = 12.sp, fontWeight = weight, modifier = Modifier.width(widths[i].dp))
            }
        }
    }
}
