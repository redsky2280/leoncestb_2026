package com.example.leoncestb

import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val CBg get() = AppTheme.background
private val CPanel get() = AppTheme.panel
private val CSel = Color(0xFF192F4A)
private val CAcc get() = AppTheme.accent
private val CWhite = Color(0xFFF5F8FF)
private val CMuted = Color(0xFF8C9BB2)
private val CErr = Color(0xFFFF6B6B)

data class VodItem(
    val id: String,
    val name: String,
    val cmd: String,
    val description: String,
    val episodes: List<Int>,
    val poster: String = "",
    val added: String = "",
    val year: String = ""
)

/** One season of a series. The episodes are episode numbers. */
/** One page of titles from the portal. */
data class VodPage(
    val items: List<VodItem>,
    val total: Int
)

/** The portal's own command for each episode, so the right episode is streamed. */
object EpisodeCmds {
    private val map = mutableMapOf<String, String>()
    fun put(seriesId: String, episode: Int, cmd: String) {
        map["$seriesId:$episode"] = cmd
    }
    fun get(seriesId: String, episode: Int): String? = map["$seriesId:$episode"]
}

data class SeasonItem(
    val id: String,
    val number: Int,
    val title: String,
    val episodes: List<Int>,
    val cmd: String = ""
)

/** Movie details from the portal. Every field may be blank if the portal doesn't send it. */
data class MovieDetails(
    val description: String,
    val releaseDate: String,
    val duration: String,
    val genres: String,
    val ratings: String,
    val director: String,
    val cast: String,
    val poster: String,
    val seasons: List<SeriesSeason> = emptyList()
)

/** A season and its episode numbers. */
data class SeriesSeason(
    val title: String,
    val episodes: List<Int>,
    // The season's own stream command. Each season needs its own, or it plays season 1.
    val cmd: String = ""
)

/**
 * The episode number to ask the portal for. A season with its own command uses its own number.
 * A season without one is numbered on from the earlier seasons, so it doesn't play season 1 again.
 */
fun portalEpisodeNumber(seasons: List<SeriesSeason>, si: Int, ep: Int): Int {
    if (si == 0 || seasons[si].cmd.isNotBlank()) return ep
    val before = seasons.take(si).sumOf { it.episodes.size }
    val within = seasons[si].episodes.indexOf(ep) + 1
    return before + within
}

/** The season's name for display: "Season 2", whatever the portal calls it. */
fun seasonLabel(season: SeriesSeason, index: Int): String {
    val title = season.title.trim()
    return when {
        title.isBlank() -> "Season ${index + 1}"
        title.contains("eason", ignoreCase = true) -> title
        title.all { it.isDigit() } -> "Season $title"
        else -> title
    }
}

data class EpgProgramme(
    val title: String,
    val start: String,
    val end: String,
    val description: String
)

private data class VodLoad(
    val token: String,
    val categories: List<PortalCategory>,
    val items: List<VodItem>,
    val categoryId: String
)

/** Handshake plus the optional profile step. Call off the main thread. */
/** A portal session is reused for 10 minutes, so search, titles and playback do not log in again each time. */
private object PortalSessionCache {
    private val tokens = HashMap<String, Pair<String, Long>>()
    private const val LIFETIME_MS = 10 * 60_000L

    fun get(accountId: String): String? =
        tokens[accountId]?.takeIf { System.currentTimeMillis() - it.second < LIFETIME_MS }?.first

    fun put(accountId: String, token: String) {
        tokens[accountId] = token to System.currentTimeMillis()
    }
}

fun openPortalSession(account: PortalAccount, repo: PortalRepository): String {
    PortalSessionCache.get(account.id)?.let { return it }
    val auth = PortalAuthenticator().handshake(account)
    if (!auth.success || auth.token.isNullOrBlank()) throw Exception(auth.message)
    val token = auth.token
    runCatching { repo.getProfile(account, token) }
    PortalSessionCache.put(account.id, token)
    return token
}

private fun dataArray(json: JSONObject): JSONArray {
    return when (val js = json.opt("js")) {
        is JSONArray -> js
        is JSONObject -> js.optJSONArray("data") ?: JSONArray()
        else -> JSONArray()
    }
}

private fun hhmm(s: String): String = if (s.length >= 16) s.substring(11, 16) else s

/** Movies, series, and EPG calls. */
class PortalContentRepository(private val repo: PortalRepository) {

    fun categories(account: PortalAccount, token: String, type: String): List<PortalCategory> {
        val arr = dataArray(repo.request(account, token, type, "get_categories"))
        val out = mutableListOf<PortalCategory>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val title = item.optString("title")
            if (id.isNotBlank() && title.isNotBlank()) out.add(PortalCategory(id, title))
        }
        return out
    }

    /** One page of a category's titles, with the portal's total, so the grid knows when to stop. */
    fun itemsPage(
        account: PortalAccount,
        token: String,
        type: String,
        categoryId: String,
        page: Int,
        sortBy: String? = null
    ): VodPage {
        val params = mutableMapOf("category" to categoryId, "p" to page.toString())
        if (sortBy != null) params["sortby"] = sortBy
        val json = repo.request(account, token, type, "get_ordered_list", params)
        val total = (json.opt("js") as? JSONObject)?.optInt("total_items", 0) ?: 0
        return VodPage(items = parseVod(json), total = total)
    }

    fun items(account: PortalAccount, token: String, type: String, categoryId: String): List<VodItem> {
        val all = mutableListOf<VodItem>()
        val seen = HashSet<String>()
        var page = 1
        while (page <= 300) {
            val json = repo.request(
                account, token, type, "get_ordered_list",
                mapOf("category" to categoryId, "p" to page.toString())
            )
            val fresh = parseVod(json).filter { seen.add(it.id) }
            if (fresh.isEmpty()) break
            all.addAll(fresh)

            // Stop when the portal says how many titles there are in total and we have them all.
            val total = (json.opt("js") as? JSONObject)?.optInt("total_items", 0) ?: 0
            if (total > 0 && all.size >= total) break
            page++
        }
        return all
    }

    /** The newest titles the portal added, newest first. */
    fun latest(account: PortalAccount, token: String, type: String, count: Int): List<VodItem> {
        val json = repo.request(
            account, token, type, "get_ordered_list",
            mapOf("category" to "*", "sortby" to "added", "p" to "1")
        )
        return parseVod(json).distinctBy { it.id }.take(count)
    }

    fun search(account: PortalAccount, token: String, type: String, query: String): List<VodItem> {
        val json = repo.request(
            account, token, type, "get_ordered_list",
            mapOf("category" to "*", "search" to query, "p" to "1")
        )
        val q = query.trim().lowercase()
        return parseVod(json)
            .filter { it.name.lowercase().contains(q) }
            .distinctBy { it.id }
    }

    /** Newest titles first. Used by the Home screen. */
    fun recentlyAdded(account: PortalAccount, token: String, type: String): List<VodItem> =
        parseVod(
            repo.request(
                account, token, type, "get_ordered_list",
                mapOf("sortby" to "added", "p" to "1")
            )
        )

    /** Recently added titles over several pages, newest first. Page 1 alone is often too few to filter. */
    fun recentlyAddedPages(account: PortalAccount, token: String, type: String, pages: Int): List<VodItem> {
        val out = mutableListOf<VodItem>()
        for (p in 1..pages) {
            val page = parseVod(
                repo.request(
                    account, token, type, "get_ordered_list",
                    mapOf("sortby" to "added", "p" to p.toString())
                )
            )
            if (page.isEmpty()) break
            out.addAll(page)
        }
        return out
    }

    /** One page of recently added titles, newest first. An empty list means there are no more pages. */
    fun recentlyAddedPage(account: PortalAccount, token: String, type: String, page: Int): List<VodItem> =
        parseVod(
            repo.request(
                account, token, type, "get_ordered_list",
                mapOf("sortby" to "added", "p" to page.toString())
            )
        )

    private fun parseVod(json: JSONObject): List<VodItem> {
        val arr = dataArray(json)
        val out = mutableListOf<VodItem>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val name = item.optString("name")
            if (id.isBlank() || name.isBlank()) continue

            val episodes = mutableListOf<Int>()
            item.optJSONArray("series")?.let { eps ->
                for (e in 0 until eps.length()) {
                    val n = eps.optInt(e, 0)
                    if (n > 0) episodes.add(n)
                }
            }

            out.add(
                VodItem(
                    id = id,
                    name = name,
                    cmd = item.optString("cmd"),
                    description = item.optString("description"),
                    episodes = episodes,
                    poster = item.optString("screenshot_uri"),
                    added = item.optString("added"),
                    year = item.optString("year")
                )
            )
        }
        return out
    }

    /** Builds seasons from a list whose entries carry episode numbers in a "series" array. */
    private fun seasonsFrom(arr: JSONArray): List<SeasonItem> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val eps = mutableListOf<Int>()
            o.optJSONArray("series")?.let { list ->
                for (k in 0 until list.length()) {
                    val n = list.optInt(k, 0)
                    if (n > 0) eps.add(n)
                }
            }
            if (eps.isEmpty()) return@mapNotNull null
            val number = o.optInt("season_number", o.optInt("number", i + 1))
            SeasonItem(
                id = o.optString("id", "$number"),
                number = number,
                title = o.optString("name", "").ifBlank { "Season $number" },
                episodes = eps
            )
        }

    /** Raw answers from the portal for a series, so they can be checked when no seasons are found. */
    fun seriesDebug(account: PortalAccount, seriesId: String): String {
        val token = openPortalSession(account, repo)
        val tries = listOf(
            Triple("series", "get_ordered_list", mapOf("movie_id" to seriesId, "season_id" to "0", "episode_id" to "0", "p" to "1")),
            Triple("vod", "get_ordered_list", mapOf("movie_id" to seriesId, "season_id" to "0", "episode_id" to "0", "p" to "1")),
            Triple("vod", "get_info", mapOf("movie_id" to seriesId))
        )
        val out = StringBuilder()
        for ((type, action, params) in tries) {
            val text = runCatching { repo.request(account, token, type, action, params).toString() }
                .getOrElse { "error: ${it.message}" }
            out.append("$type/$action: ${text.take(260)}\n")
        }
        return out.toString()
    }

    /** Episode numbers listed in an entry's "series" array. */
    private fun seriesNumbers(o: JSONObject): List<Int> {
        val out = mutableListOf<Int>()
        o.optJSONArray("series")?.let { list ->
            for (k in 0 until list.length()) {
                val n = list.optInt(k, 0)
                if (n > 0) out.add(n)
            }
        }
        return out
    }

    /** Seasons of a series, read from the portal's season and episode lists. */
    fun seasons(account: PortalAccount, token: String, seriesId: String, fallback: List<Int>): List<SeasonItem> {
        // 1. The top level of the series. Some portals answer only with the plain series request.
        var top = listArray(account, token, mapOf("movie_id" to seriesId, "season_id" to "0", "episode_id" to "0", "p" to "1"), "series")
        if (top.length() == 0) {
            top = listArray(account, token, mapOf("movie_id" to seriesId, "season_id" to "0", "episode_id" to "0", "p" to "1"), "vod")
        }
        if (top.length() == 0) {
            top = listArray(account, token, mapOf("movie_id" to seriesId, "p" to "1"), "series")
        }

        // Log the whole season list in chunks, because Logcat cuts long lines.
        val fullList = top.toString()
        fullList.chunked(3000).forEachIndexed { i, part ->
            android.util.Log.d("LeonceLink", "series $seriesId top list [$i]: $part")
        }
        val found = mutableListOf<SeasonItem>()
        for (i in 0 until top.length()) {
            val o = top.optJSONObject(i) ?: continue
            val seasonId = o.optString("season_id").ifBlank { o.optString("id") }
            val inline = seriesNumbers(o)
            val looksLikeSeason = o.has("season_id") ||
                o.optBoolean("is_season", false) ||
                o.optString("is_season") == "1" ||
                o.optString("name").contains("season", ignoreCase = true) ||
                inline.isNotEmpty()
            if (!looksLikeSeason || seasonId.isBlank()) continue

            val number = o.optInt("season_number", o.optInt("number", found.size + 1))
            val episodes = if (inline.isNotEmpty()) inline else episodesOf(account, token, seriesId, seasonId)
            found.add(
                SeasonItem(
                    id = seasonId,
                    number = number,
                    title = o.optString("name").ifBlank { "Season $number" },
                    episodes = episodes,
                    cmd = o.optString("cmd")
                )
            )
        }
        if (found.isNotEmpty()) return found

        // 2. Episodes listed directly under the series, with no seasons.
        val direct = episodeNumbers(top, seriesId)
        if (direct.isNotEmpty()) {
            return listOf(SeasonItem(id = "1", number = 1, title = "Season 1", episodes = direct))
        }

        // 3. Ask the portal directly for the first season's episodes.
        val firstSeason = runCatching {
            episodeNumbers(listArray(account, token, mapOf("movie_id" to seriesId, "season_id" to "1", "episode_id" to "0", "p" to "1"), "series"), seriesId)
        }.getOrDefault(emptyList())
        if (firstSeason.isNotEmpty()) {
            return listOf(SeasonItem(id = "1", number = 1, title = "Season 1", episodes = firstSeason))
        }

        // 3. The series' own details list its episode numbers.
        val fromInfo = episodesFromInfo(account, token, seriesId)
        if (fromInfo.isNotEmpty()) {
            return listOf(SeasonItem(id = "1", number = 1, title = "Season 1", episodes = fromInfo))
        }

        // 4. The episodes already known from the series list.
        if (fallback.isNotEmpty()) {
            return listOf(SeasonItem(id = "1", number = 1, title = "Season 1", episodes = fallback))
        }
        return emptyList()
    }

    /** The episode numbers in a series' details (its "series" list, or a count). */
    private fun episodesFromInfo(account: PortalAccount, token: String, seriesId: String): List<Int> {
        val json = try {
            repo.request(account, token, "vod", "get_info", mapOf("movie_id" to seriesId))
        } catch (e: Exception) {
            return emptyList()
        }
        val obj = when (val js = json.opt("js")) {
            is JSONObject -> js
            is JSONArray -> js.optJSONObject(0) ?: JSONObject()
            else -> JSONObject()
        }
        val info = obj.optJSONObject("info") ?: obj
        for (src in listOf(info, obj)) {
            when (val series = src.opt("series")) {
                is JSONArray -> {
                    val out = (0 until series.length()).map { series.optInt(it, 0) }.filter { it > 0 }
                    if (out.isNotEmpty()) return out
                }
                is Number -> {
                    val count = series.toInt()
                    if (count > 0) return (1..count).toList()
                }
            }
        }
        return emptyList()
    }

    /** Episode numbers for one season of a series. */
    private fun episodesOf(account: PortalAccount, token: String, seriesId: String, seasonId: String): List<Int> {
        val arr = try {
            listArray(account, token, mapOf("movie_id" to seriesId, "season_id" to seasonId, "episode_id" to "0", "p" to "1"))
        } catch (e: Exception) {
            JSONArray()
        }
        return episodeNumbers(arr, seriesId)
    }

    /** Reads episode numbers from a list: either a "series" array per entry, or an episode number field. */
    private fun episodeNumbers(arr: JSONArray, seriesId: String = ""): List<Int> {
        val out = mutableListOf<Int>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val list = o.optJSONArray("series")
            if (list != null) {
                for (k in 0 until list.length()) {
                    val n = list.optInt(k, 0)
                    if (n > 0) out.add(n)
                }
            } else {
                val n = o.optInt("episode_num", o.optInt("series_number", 0))
                if (n > 0) {
                    out.add(n)
                    val episodeCmd = o.optString("cmd")
                    if (episodeCmd.isNotBlank() && seriesId.isNotBlank()) EpisodeCmds.put(seriesId, n, episodeCmd)
                }
            }
        }
        return out.distinct().sorted()
    }

    /** The list inside a get_ordered_list reply, whether the portal sends it as an array or under "data". */
    private fun listArray(account: PortalAccount, token: String, params: Map<String, String>, type: String = "series"): JSONArray {
        val json = repo.request(account, token, type, "get_ordered_list", params)
        return when (val js = json.opt("js")) {
            is JSONArray -> js
            is JSONObject -> js.optJSONArray("data") ?: JSONArray()
            else -> JSONArray()
        }
    }

    /** Movie details. Field names are read from the top level and from an "info" block. */
    fun movieInfo(account: PortalAccount, token: String, vodId: String): MovieDetails {
        val json = repo.request(account, token, "vod", "get_info", mapOf("movie_id" to vodId))
        val obj = when (val js = json.opt("js")) {
            is JSONObject -> js
            is JSONArray -> js.optJSONObject(0) ?: JSONObject()
            else -> JSONObject()
        }
        val info = obj.optJSONObject("info") ?: obj

        fun pick(vararg keys: String): String {
            for (k in keys) {
                for (source in listOf(info, obj)) {
                    val v = source.optString(k).trim()
                    if (v.isNotBlank() && v != "null") return v
                }
            }
            return ""
        }

        val imdb = pick("rating_imdb")
        val kinopoisk = pick("rating_kinopoisk")
        val ratings = listOfNotNull(
            imdb.takeIf { it.isNotBlank() }?.let { "IMDb $it" },
            kinopoisk.takeIf { it.isNotBlank() }?.let { "Kinopoisk $it" },
            pick("rating").takeIf { it.isNotBlank() && imdb.isBlank() && kinopoisk.isBlank() }
        ).joinToString(" · ")

        return MovieDetails(
            description = pick("description", "plot"),
            releaseDate = pick("releasedate", "release_date", "year"),
            duration = pick("duration", "runtime", "movie_length"),
            genres = pick("genres_str", "genre", "category_name"),
            ratings = ratings,
            director = pick("director"),
            cast = pick("actors", "cast"),
            poster = pick("screenshot_uri", "cover_big", "cover"),
            seasons = parseSeasons(obj, info)
        )
    }

    /** Seasons from the portal's details, if it sends them. Otherwise the caller falls back. */
    private fun parseSeasons(obj: JSONObject, info: JSONObject): List<SeriesSeason> {
        val arr = obj.optJSONArray("seasons") ?: info.optJSONArray("seasons") ?: return emptyList()
        val out = mutableListOf<SeriesSeason>()
        for (i in 0 until arr.length()) {
            val season = arr.optJSONObject(i) ?: continue
            val eps = season.optJSONArray("series") ?: season.optJSONArray("episodes") ?: JSONArray()
            val numbers = (0 until eps.length()).map { eps.optInt(it, 0) }.filter { it > 0 }
            val title = season.optString("name").ifBlank { season.optString("title") }
                .ifBlank { "Season ${i + 1}" }
            out.add(SeriesSeason(title = title, episodes = numbers, cmd = season.optString("cmd")))
        }
        return out
    }

    fun playLink(account: PortalAccount, token: String, cmd: String, episode: Int?): String {
        val base = mapOf("cmd" to cmd, "forced_storage" to "0", "disable_ad" to "0")
        val attempts = mutableListOf<Pair<String, Map<String, String>>>()
        if (episode != null) {
            val withEpisode = base + ("series" to episode.toString())
            attempts.add(Pair("vod", withEpisode))
            attempts.add(Pair("series", withEpisode))
        } else {
            attempts.add(Pair("vod", base))
        }

        val problems = mutableListOf<String>()
        for ((type, params) in attempts) {
            try {
                val json = repo.request(account, token, type, "create_link", params)
                val raw = when (val js = json.opt("js")) {
                    is JSONObject -> js.optString("cmd")
                    is String -> js
                    else -> ""
                }
                android.util.Log.d("LeonceLink", "create_link type=$type params=$params -> ${raw.take(300)}")
                val start = raw.indexOf("http")
                if (start >= 0) return raw.substring(start).trim()
                problems.add("$type: no URL (${raw.take(80)})")
            } catch (e: Exception) {
                android.util.Log.d("LeonceLink", "create_link type=$type params=$params failed: ${e.message}")
                problems.add("$type: ${e.message}")
            }
        }
        throw Exception(problems.joinToString(" | ").take(300))
    }

    fun shortEpg(account: PortalAccount, token: String, channelId: String): List<EpgProgramme> {
        val arr = dataArray(
            repo.request(
                account, token, "itv", "get_short_epg",
                mapOf("ch_id" to channelId, "size" to "10")
            )
        )
        val out = mutableListOf<EpgProgramme>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            out.add(
                EpgProgramme(
                    title = item.optString("name"),
                    start = item.optString("time"),
                    end = item.optString("time_to"),
                    description = item.optString("descr")
                )
            )
        }
        return out
    }
}

@Composable
fun VodPanel(series: Boolean, onPlay: (PlaybackRequest) -> Unit, startWith: VodItem? = null) {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }
    val portal = storage.getPortals().firstOrNull { it.isActive }
    val repo = remember { PortalRepository() }
    val content = remember { PortalContentRepository(repo) }
    val scope = rememberCoroutineScope()
    val watch = remember { WatchStore(context) }
    val type = if (series) "series" else "vod"

    var token by remember { mutableStateOf<String?>(null) }
    var categories by remember { mutableStateOf<List<PortalCategory>>(emptyList()) }
    var selectedCat by remember { mutableStateOf("") }
    var vodItems by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var selected by remember { mutableStateOf<VodItem?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var playError by remember { mutableStateOf("") }
    var reloadKey by remember { mutableIntStateOf(0) }
    var detailItem by remember { mutableStateOf<VodItem?>(null) }
    var detailInfo by remember { mutableStateOf<MovieDetails?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf("") }
    var seriesSeasonsOpen by remember { mutableStateOf(false) }
    var seasonIndex by remember { mutableIntStateOf(0) }
    var seasonsOpen by remember { mutableStateOf(false) }
    var seasons by remember { mutableStateOf<List<SeasonItem>>(emptyList()) }
    var openSeason by remember { mutableStateOf<SeasonItem?>(null) }
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<VodItem>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    val firstTile = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    val gridScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var gridCols by remember { mutableIntStateOf(4) }

    fun runSearch() {
        val p = portal ?: return
        val t = token ?: return
        val q = query.trim()
        if (q.isEmpty()) {
            searchResults = null
            searchError = ""
            return
        }
        searching = true
        searchError = ""
        scope.launch {
            try {
                searchResults = withContext(Dispatchers.IO) { content.search(p, t, type, q) }
            } catch (e: Exception) {
                searchResults = emptyList()
                searchError = e.message ?: "Search failed"
            }
            searching = false
        }
    }

    LaunchedEffect(portal?.id, series, reloadKey) {
        categories = emptyList()
        vodItems = emptyList()
        selected = null
        token = null
        error = ""
        playError = ""

        if (portal == null) {
            error = "No active portal. Add one in Accounts."
            loading = false
            return@LaunchedEffect
        }

        loading = true
        try {
            val load = withContext(Dispatchers.IO) {
                val t = openPortalSession(portal, repo)
                val cats = content.categories(portal, t, type)
                val firstId = cats.firstOrNull()?.id ?: ""
                val list = if (firstId.isNotEmpty()) {
                    content.items(portal, t, type, firstId)
                } else {
                    emptyList()
                }
                VodLoad(t, cats, list, firstId)
            }
            token = load.token
            categories = load.categories
            selectedCat = load.categoryId
            vodItems = load.items
        } catch (e: Exception) {
            error = e.message ?: "Could not load content"
        }
        loading = false
    }

    fun loadCategory(catId: String) {
        val p = portal ?: return
        val t = token ?: return
        selectedCat = catId
        selected = null
        loading = true
        error = ""
        scope.launch {
            try {
                vodItems = withContext(Dispatchers.IO) {
                    content.items(p, t, type, catId)
                }
            } catch (e: Exception) {
                vodItems = emptyList()
                error = e.message ?: "Could not load titles"
            }
            loading = false
        }
    }

    fun openDetail(item: VodItem) {
        val p = portal ?: return
        val t = token ?: return
        detailItem = item
        seriesSeasonsOpen = false
        detailInfo = null
        detailError = ""
        seasonsOpen = false
        openSeason = null
        seasons = emptyList()
        detailLoading = true
        scope.launch {
            try {
                detailInfo = withContext(Dispatchers.IO) { content.movieInfo(p, t, item.id) }
                if (series) {
                    seasons = withContext(Dispatchers.IO) {
                        content.seasons(p, t, item.id, item.episodes)
                    }
                }
            } catch (e: Exception) {
                detailError = e.message ?: "Could not load details"
            }
            detailLoading = false
        }
    }

    // Opened from Home: go straight to the series page once the session is ready.
    LaunchedEffect(startWith, token) {
        val target = startWith ?: return@LaunchedEffect
        if (token != null && detailItem == null) openDetail(target)
    }

    /**
     * Plays one episode. The playlist holds every episode of every season, grouped by season,
     * so the player's Next button carries on into the next season.
     */
    fun playSeriesEpisode(
        item: VodItem,
        seasonList: List<SeriesSeason>,
        seasonIndex: Int,
        episode: Int,
        resumeMs: Long = 0L,
        player: String? = null
    ) {
        val p = portal
        val t = token
        if (p == null || t == null) {
            detailError = "Still connecting to the portal. Press Resume again in a moment."
            return
        }
        playError = ""
        val flat: List<Pair<Int, Int>> = seasonList.flatMapIndexed { si, season ->
            season.episodes.map { ep -> Pair(si, ep) }
        }
        if (flat.isEmpty()) {
            detailError = "No episodes were found for this series."
            return
        }
        val entries = flat.map { (si, ep) ->
            PlaylistEntry(
                "${item.name} E$ep",
                record = vodRecord(item, ep, "series").copy(
                    season = seasonLabel(seasonList[si], si),
                    seasonCmd = seasonList[si].cmd
                ),
                group = seasonList[si].title
            ) {
                withContext(Dispatchers.IO) {
                    content.playLink(p, t, seasonList[si].cmd.ifBlank { item.cmd }, portalEpisodeNumber(seasonList, si, ep))
                }
            }
        }
        val start = flat.indexOf(Pair(seasonIndex, episode)).coerceAtLeast(0)
        android.util.Log.d(
            "LeonceSeries",
            "requested season ${seasonIndex + 1} episode $episode -> playlist position $start of ${flat.size}"
        )
        onPlay(PlaybackRequest(entries, start, resumeMs, player))
    }

    fun play(item: VodItem, episode: Int?, resumeMs: Long = 0L, episodes: List<Int>? = null) {
        val p = portal ?: return
        val t = token ?: return
        playError = ""
        if (episode != null) {
            // Playing one episode: the playlist is that series' episodes.
            val eps = episodes ?: item.episodes
            val entries = eps.map { ep ->
                PlaylistEntry("${item.name} E$ep", record = vodRecord(item, ep, "series")) {
                    withContext(Dispatchers.IO) {
                        content.playLink(p, t, item.cmd, ep)
                    }
                }
            }
            onPlay(PlaybackRequest(entries, eps.indexOf(episode).coerceAtLeast(0), resumeMs))
        } else {
            // Playing a movie: the playlist is the titles in the current category.
            val list = vodItems.filter { it.episodes.isEmpty() }
            val entries = list.map { v ->
                PlaylistEntry(v.name, record = vodRecord(v, null, "vod")) {
                    withContext(Dispatchers.IO) {
                        content.playLink(p, t, v.cmd, null)
                    }
                }
            }
            val start = list.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
            onPlay(PlaybackRequest(entries, start, resumeMs))
        }
    }

    val open = detailItem
    if (open != null) {
        if (!series) {
            BackHandler { detailItem = null }
            MovieDetailScreen(
                item = open,
                info = detailInfo,
                loading = detailLoading,
                error = detailError,
                resumeMs = watch.positionFor(open.id),
                onBack = { detailItem = null },
                onPlay = { play(open, null, 0L) },
                onResume = { play(open, null, watch.positionFor(open.id)) }
            )
        } else {
            val seasonList: List<SeriesSeason> = seasons.map { SeriesSeason(it.title, it.episodes, it.cmd) }
            val last = watch.lastEpisodeFor(open.id)

            if (seriesSeasonsOpen) {
                BackHandler { seriesSeasonsOpen = false }
                SeriesSeasonsScreen(
                    item = open,
                    seasons = seasonList,
                    selectedIndex = seasonIndex,
                    onSelectSeason = { seasonIndex = it },
                    onBack = { seriesSeasonsOpen = false },
                    onPlayEpisode = { si, ep -> playSeriesEpisode(open, seasonList, si, ep) }
                )
            } else {
                BackHandler { detailItem = null }
                SeriesDetailScreen(
                    item = open,
                    info = detailInfo,
                    loading = detailLoading,
                    error = detailError,
                    seasons = seasonList,
                    lastEpisode = last,
                    onBack = { detailItem = null },
                    onViewSeasons = {
                        seasonIndex = 0
                        seriesSeasonsOpen = true
                    },
                    onPlayFirst = {
                        val first = seasonList.firstOrNull()
                        val ep = first?.episodes?.firstOrNull()
                        if (first != null && ep != null) {
                            playSeriesEpisode(open, seasonList, 0, ep)
                        } else {
                            detailError = "No episodes were found for this series."
                        }
                    },
                    onResume = resumeAction@{
                        android.util.Log.d("LeonceResume", "Resume pressed: episodes=${seasonList.size} saved=${last?.season} ${last?.episode} at ${last?.positionMs}")
                        if (seasonList.isEmpty()) {
                            detailError = "Episodes are still loading. Press Resume again in a moment."
                            return@resumeAction
                        }
                        val rec = last
                        val ep = rec?.episode
                        if (rec != null && ep != null) {
                            // The season the user left in, by its name; episode numbers repeat across seasons.
                            val si = seasonList.withIndex()
                                .firstOrNull { (i, s) -> rec.season.isNotBlank() && seasonLabel(s, i) == rec.season && ep in s.episodes }
                                ?.index
                                ?: seasonList.indexOfFirst { ep in it.episodes }.coerceAtLeast(0)
                            playSeriesEpisode(open, seasonList, si, ep, rec.positionMs, PlayerChoice.BUILT_IN)
                        } else {
                            // Nothing watched yet: start from the first episode.
                            val first = seasonList.firstOrNull()
                            val firstEp = first?.episodes?.firstOrNull()
                            if (first != null && firstEp != null) {
                                playSeriesEpisode(open, seasonList, 0, firstEp)
                            } else {
                                detailError = "No episodes were found for this series."
                            }
                        }
                    }
                )
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories, key = { it.id }) { cat ->
                CategoryChip(
                    title = cat.title,
                    selected = cat.id == selectedCat,
                    onClick = { loadCategory(cat.id) },
                    onFocus = { if (cat.id != selectedCat) loadCategory(cat.id) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search: finds titles by name across the portal.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (series) "Search series" else "Search movies") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp),
                modifier = Modifier
                    .weight(1f)
                    .background(androidx.compose.ui.graphics.Color(0xFF111A2B), RoundedCornerShape(10.dp))
                    .focusRequester(searchFocus)
                    .focusProperties { down = firstTile }
            )
            TvButton(onClick = { runSearch() }) { Text("Search", fontSize = 12.sp) }
            if (searchResults != null) {
                TvOutlinedButton(onClick = {
                    query = ""
                    searchResults = null
                    searchError = ""
                }) { Text("Clear", fontSize = 12.sp) }
            }
        }
        if (searching) Text("Searching…", color = CMuted, fontSize = 11.sp)
        if (searchError.isNotEmpty()) Text(searchError, color = CErr, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))

        // Detail card sits ABOVE the list. A weight(1f) list placed first would
        // take all remaining height and push the card off-screen.
        selected?.let { item ->
            DetailCard(
                item = item,
                playError = playError,
                onPlay = { ep -> play(item, ep) }
            )
            Spacer(Modifier.height(10.dp))
        }

        // Search results replace the category's titles until Clear is pressed.
        val shownTitles = searchResults ?: vodItems

        Box(modifier = Modifier.weight(1f).fillMaxWidth().onSizeChanged { gridCols = maxOf(1, (it.width / density.density / 140f).toInt()) }) {
            when {
                loading && searchResults == null -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                error.isNotEmpty() -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error, color = CErr)
                    Spacer(Modifier.height(10.dp))
                    TvButton(onClick = { reloadKey++ }) { Text("Retry") }
                }

                shownTitles.isEmpty() -> Text(
                    if (searchResults != null) "No matches for \"${query.trim()}\"" else "No titles in this category",
                    color = CMuted,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(gridCols),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(shownTitles, key = { _, it -> it.id }) { index, item ->
                        Box(
                            modifier = Modifier
                                .onFocusChanged { if (it.hasFocus) gridScope.launch { gridState.animateScrollToItem((index - gridCols).coerceAtLeast(0)) } }
                                .then(if (index < gridCols) Modifier.focusProperties { up = searchFocus } else Modifier)
                                .then(if (index == 0) Modifier.focusRequester(firstTile) else Modifier)
                        ) {
                        PosterTile(
                            item = item,
                            selected = selected?.id == item.id,
                            onClick = {
                                openDetail(item)
                            }
                        )
                        }
                    }
                }
            }
        }

    }
}

@Composable
fun EpgPanel(onPlay: (PlaybackRequest) -> Unit = {}, onHome: () -> Unit = {}, onExit: () -> Unit = onHome) {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }

    // The profile: the playlist opened from the Playlist page, otherwise the active Live TV portal.
    val account = EpgRoute.playlistId?.let { id ->
        storage.getPortals().firstOrNull { it.id == id && it.type != AccountType.STALKER }
    } ?: storage.getPortals().firstOrNull { it.isActive }

    CinematicCatchUp(account = account, onPlay = onPlay, onHome = onHome, onExit = onExit)
}

@Composable
private fun ProgrammeRow(p: EpgProgramme) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CPanel)
            .padding(12.dp)
    ) {
        Text(
            "${hhmm(p.start)} – ${hhmm(p.end)}",
            color = CAcc,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(p.title, color = CWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (p.description.isNotBlank()) {
            Text(p.description, color = CMuted, fontSize = 12.sp, maxLines = 3)
        }
    }
}

@Composable
private fun CategoryChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    onFocus: () -> Unit = {}
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    // Moving the remote cursor onto a chip selects that category.
    LaunchedEffect(focused) {
        if (focused) onFocus()
    }

    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) CAcc else CPanel, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AppTheme.focus else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            title,
            color = if (selected) CBg else CWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun TitleRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        title,
        color = if (selected) CWhite else CMuted,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        fontSize = 14.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) CSel else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(12.dp)
    )
}

@Composable
private fun DetailCard(item: VodItem, playError: String, onPlay: (Int?) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CPanel)
            .padding(14.dp)
    ) {
        Text(item.name, color = CWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)

        if (item.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(item.description, color = CMuted, fontSize = 12.sp, maxLines = 3)
        }

        Spacer(Modifier.height(10.dp))

        if (item.episodes.isEmpty()) {
            TvButton(onClick = { onPlay(null) }) { Text("Play") }
        } else {
            Text("EPISODES", color = CAcc, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(item.episodes) { ep ->
                    TvOutlinedButton(onClick = { onPlay(ep) }) { Text("E$ep") }
                }
            }
        }

        if (playError.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(playError, color = CErr, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PosterTile(item: VodItem, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val tileShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(tileShape)
            .background(if (selected) CSel else CPanel, tileShape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AppTheme.focus else Color.Transparent,
                shape = tileShape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(6.dp)
    ) {
        RemoteThumb(
            url = item.poster,
            fallback = item.name,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(
            item.name,
            color = if (selected) CAcc else CWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Shared full-screen detail layout: poster backdrop, poster card, details, and action buttons. */
@Composable
private fun DetailScaffold(
    item: VodItem,
    info: MovieDetails?,
    poster: String,
    loading: Boolean,
    error: String,
    extraMeta: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    val meta = listOfNotNull(
        info?.releaseDate?.takeIf { it.isNotBlank() },
        info?.duration?.takeIf { it.isNotBlank() }?.let { durationText(it) },
        info?.genres?.takeIf { it.isNotBlank() },
        info?.ratings?.takeIf { it.isNotBlank() },
        extraMeta.takeIf { it.isNotBlank() }
    ).joinToString("  ·  ")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
    ) {

        RemoteThumb(
            url = poster,
            fallback = item.name,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xF2080D18), Color(0xD9080D18), Color(0x80080D18))
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {

            RemoteThumb(
                url = poster,
                fallback = item.name,
                modifier = Modifier
                    .width(200.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(14.dp))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                TvOutlinedButton(onClick = onBack) {
                    Text("Back", fontSize = 12.sp)
                }

                Text(
                    item.name,
                    color = CWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                if (meta.isNotEmpty()) {
                    Text(meta, color = CMuted, fontSize = 12.sp)
                }

                when {
                    loading -> CircularProgressIndicator(color = CAcc)
                    error.isNotEmpty() -> Text(error, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                }

                val description = info?.description?.takeIf { it.isNotBlank() } ?: item.description
                if (description.isNotBlank()) {
                    Text(description, color = CWhite, fontSize = 13.sp)
                }

                DetailField("Release date", info?.releaseDate.orEmpty())
                DetailField("Duration", info?.duration?.let { durationText(it) }.orEmpty())
                DetailField("Genre", info?.genres.orEmpty())
                DetailField("Ratings", info?.ratings.orEmpty())
                DetailField("Director", info?.director.orEmpty())
                DetailField("Cast", info?.cast.orEmpty())

                Spacer(Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    actions()
                }
            }
        }
    }
}

/** Full-screen movie page: Play, and Resume when a position is saved. */
@Composable
private fun MovieDetailScreen(
    item: VodItem,
    info: MovieDetails?,
    loading: Boolean,
    error: String,
    resumeMs: Long,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onResume: () -> Unit
) {
    DetailScaffold(
        item = item,
        info = info,
        poster = info?.poster?.takeIf { it.isNotBlank() } ?: item.poster,
        loading = loading,
        error = error,
        extraMeta = "",
        onBack = onBack
    ) {
        TvButton(onClick = onPlay) {
            Text("Play", fontSize = 13.sp)
        }
        if (resumeMs > 5_000L) {
            // Shows which movie and where the user stopped.
            TvOutlinedButton(onClick = onResume) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text("RESUME", color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Stopped at ${clockText(resumeMs)}", color = CMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

/** Full-screen series page: View Seasons, Play (first episode), and Resume (last watched episode). */
@Composable
private fun SeriesDetailScreen(
    item: VodItem,
    info: MovieDetails?,
    loading: Boolean,
    error: String,
    seasons: List<SeriesSeason>,
    lastEpisode: HomeItem?,
    onBack: () -> Unit,
    onViewSeasons: () -> Unit,
    onPlayFirst: () -> Unit,
    onResume: () -> Unit
) {
    val episodeCount = seasons.sumOf { it.episodes.size }

    DetailScaffold(
        item = item,
        info = info,
        poster = info?.poster?.takeIf { it.isNotBlank() } ?: item.poster,
        loading = loading,
        error = error,
        extraMeta = "${seasons.size} season(s)  ·  $episodeCount episodes",
        onBack = onBack
    ) {
        // Resume is its own card, above the Play and View Seasons buttons.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (lastEpisode != null && lastEpisode.positionMs > 5_000L) {
                ResumeCard(saved = lastEpisode, seasons = seasons, onResume = onResume)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton(onClick = onPlayFirst) {
                    Text("Play", fontSize = 13.sp)
                }
                TvButton(onClick = onViewSeasons) {
                    Text("View Seasons", fontSize = 13.sp)
                }
            }
        }
    }
}

/** The Resume card: the season, the episode, and the time the user stopped. Pressing it resumes there. */
@Composable
private fun ResumeCard(saved: HomeItem, seasons: List<SeriesSeason>, onResume: () -> Unit) {
    val episode = saved.episode
    val seasonIndex = seasons.indexOfFirst { episode != null && episode in it.episodes }
    val seasonName = when {
        saved.season.isNotBlank() -> saved.season
        seasonIndex >= 0 -> seasonLabel(seasons[seasonIndex], seasonIndex)
        else -> ""
    }
    val line = listOfNotNull(
        seasonName.ifBlank { null },
        episode?.let { "Episode $it" }
    ).joinToString("  ·  ").ifBlank { "Continue" }

    TvOutlinedButton(onClick = onResume) {
        Column(horizontalAlignment = Alignment.Start) {
            Text("RESUME", color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(line, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Stopped at ${clockText(saved.positionMs)}", color = CMuted, fontSize = 11.sp)
        }
    }
}

/** Seasons page: pick a season on the left, play any of its episodes on the right. */
@Composable
private fun SeriesSeasonsScreen(
    item: VodItem,
    seasons: List<SeriesSeason>,
    selectedIndex: Int,
    onSelectSeason: (Int) -> Unit,
    onBack: () -> Unit,
    onPlayEpisode: (Int, Int) -> Unit
) {
    val safeIndex = selectedIndex.coerceIn(0, (seasons.size - 1).coerceAtLeast(0))
    val season = seasons.getOrNull(safeIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
    ) {

        RemoteThumb(
            url = item.poster,
            fallback = item.name,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xE6080D18))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TvOutlinedButton(onClick = onBack) {
                    Text("Back", fontSize = 12.sp)
                }
                Text(
                    "${item.name}  ·  Seasons",
                    color = CWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {

                Column(
                    modifier = Modifier
                        .width(200.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    seasons.forEachIndexed { i, s ->
                        val label = "${s.title}  (${s.episodes.size})"
                        if (i == safeIndex) {
                            TvButton(
                                onClick = { onSelectSeason(i) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(label, fontSize = 12.sp) }
                        } else {
                            TvOutlinedButton(
                                onClick = { onSelectSeason(i) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(label, fontSize = 12.sp) }
                        }
                    }
                }

                if (season == null || season.episodes.isEmpty()) {
                    Text(
                        if (seasons.isEmpty()) {
                            "Your portal didn't return any seasons for this series."
                        } else {
                            "No episodes in this season."
                        },
                        color = CMuted,
                        fontSize = 13.sp
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        items(season.episodes) { ep ->
                            Column(
                                modifier = Modifier
                                    .clickable { onPlayEpisode(safeIndex, ep) }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xCC111A2B))
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Episode $ep",
                                    color = CWhite,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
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
private fun DetailField(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            label,
            color = CMuted,
            fontSize = 12.sp,
            modifier = Modifier.width(110.dp)
        )
        Text(
            value.ifBlank { "\u2014" },
            color = CWhite,
            fontSize = 13.sp
        )
    }
}

private fun durationText(raw: String): String =
    if (raw.isNotBlank() && raw.all { it.isDigit() }) "$raw min" else raw

private fun clockText(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val sec = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/** Seasons of a series, as a list of buttons. Opening one shows its episodes. */
@Composable
private fun SeasonsScreen(
    item: VodItem,
    seasons: List<SeasonItem>,
    onBack: () -> Unit,
    onOpen: (SeasonItem) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(AppTheme.background)) {
        RemoteThumb(url = item.poster, fallback = item.name, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(Color(0xE6080D18)))

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TvOutlinedButton(onClick = onBack) {
                Text("Back", fontSize = 12.sp)
            }

            Text(
                "${item.name}  ·  Seasons",
                color = CWhite,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            if (seasons.isEmpty()) {
                Text("No seasons available for this series.", color = CMuted, fontSize = 13.sp)
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(seasons, key = { it.id }) { season ->
                    TvButton(
                        onClick = { onOpen(season) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "${season.title}  ·  ${season.episodes.size} episodes",
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

/** Episodes of one season. Tap an episode to play it. */
@Composable
private fun EpisodesScreen(
    item: VodItem,
    season: SeasonItem,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(AppTheme.background)) {
        RemoteThumb(url = item.poster, fallback = item.name, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(Color(0xE6080D18)))

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TvOutlinedButton(onClick = onBack) {
                Text("Back", fontSize = 12.sp)
            }

            Text(
                "${item.name}  ·  ${season.title}",
                color = CWhite,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(season.episodes, key = { it }) { ep ->
                    TvButton(
                        onClick = { onPlay(ep) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Episode $ep", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
