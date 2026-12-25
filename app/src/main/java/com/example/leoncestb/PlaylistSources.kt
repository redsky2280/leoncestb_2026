package com.example.leoncestb

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** A category shown on the Playlist page: a group, or an Xtream category. */
data class PlaylistCategory(val id: String, val title: String)

/** One entry on the Playlist page. [url] is ready to play. */
data class PlaylistItem(
    val id: String,
    val title: String,
    val logo: String,
    val kind: String,            // "live", "movie", or "series"
    val url: String = "",
    val seriesId: String = "",
    val extension: String = "",
    val categoryId: String = "",
    // Catch-up: how many days back the provider keeps, and the URL template for a replay.
    val catchupDays: Int = 0,
    val catchupTemplate: String = "",
    val year: String = "",
    val added: String = "",
    val rating: String = "",
    val description: String = ""
)

data class XtreamEpisode(
    val id: String,
    val episodeNum: Int,
    val title: String,
    val url: String,
    val thumb: String = "",
    val duration: String = ""
)

data class XtreamSeason(
    val number: Int,
    val title: String,
    val episodes: List<XtreamEpisode>
)

/** Reads Xtream Codes accounts (over the Xtream API) and M3U playlists. */
object PlaylistSource {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val m3uCache = ConcurrentHashMap<String, List<PlaylistItem>>()
    private val xtreamVodCache = ConcurrentHashMap<String, List<PlaylistItem>>()
    private val xtreamSeriesCache = ConcurrentHashMap<String, List<PlaylistItem>>()

    /** Every entry of an M3U playlist, for Live TV. */
    fun allItems(account: PortalAccount): List<PlaylistItem> = m3uItems(account)

    fun categories(account: PortalAccount, tab: String): List<PlaylistCategory> {
        if (account.type == AccountType.M3U) {
            return m3uItems(account)
                .map { it.categoryId }
                .distinct()
                .map { PlaylistCategory(it, it) }
        }

        val action = when (tab) {
            "movie" -> "get_vod_categories"
            "series" -> "get_series_categories"
            else -> "get_live_categories"
        }
        val arr = array(call(account, action, emptyMap()))
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            PlaylistCategory(
                id = o.optString("category_id"),
                title = o.optString("category_name").ifBlank { "Other" }
            )
        }
    }

    fun items(account: PortalAccount, tab: String, categoryId: String): List<PlaylistItem> {
        if (account.type == AccountType.M3U) {
            return m3uItems(account).filter { it.categoryId == categoryId }
        }

        val base = account.portalUrl.trimEnd('/')
        val user = enc(account.username)
        val pass = enc(account.password)
        val extra = if (categoryId.isBlank() || categoryId == "*") emptyMap() else mapOf("category_id" to categoryId)

        return when (tab) {
            "movie" -> {
                val arr = array(call(account, "get_vod_streams", extra))
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    parseXtreamMovie(o, base, user, pass, categoryId)
                }
            }
            "series" -> {
                val arr = array(call(account, "get_series", extra))
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    parseXtreamSeries(o, categoryId)
                }
            }
            else -> {
                val arr = array(call(account, "get_live_streams", extra))
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("stream_id")
                    val archive = o.optInt("tv_archive") == 1
                    PlaylistItem(
                        id = id,
                        title = o.optString("name"),
                        logo = o.optString("stream_icon"),
                        kind = "live",
                        url = "$base/live/$user/$pass/$id.ts",
                        categoryId = categoryId,
                        catchupDays = if (archive) o.optInt("tv_archive_duration", 1).coerceAtLeast(1) else 0,
                        catchupTemplate = if (archive) "$base/timeshift/$user/$pass/{duration}/{xtime}/$id.ts" else ""
                    )
                }
            }
        }
    }

    private fun parseXtreamMovie(
        o: JSONObject,
        base: String,
        user: String,
        pass: String,
        fallbackCategoryId: String = ""
    ): PlaylistItem? {
        val id = o.optString("stream_id")
        val name = o.optString("name")
        if (id.isBlank() || name.isBlank()) return null
        val ext = o.optString("container_extension").ifBlank { "mp4" }
        val catId = o.optString("category_id").ifBlank { fallbackCategoryId }
        val rawYear = o.optString("year").ifBlank { o.optString("releasedate") }.take(4)
        return PlaylistItem(
            id = id,
            title = name,
            logo = o.optString("stream_icon"),
            kind = "movie",
            url = "$base/movie/$user/$pass/$id.$ext",
            extension = ext,
            categoryId = catId,
            year = rawYear.takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty(),
            added = o.optString("added"),
            rating = o.optString("rating")
        )
    }

    private fun parseXtreamSeries(o: JSONObject, fallbackCategoryId: String = ""): PlaylistItem? {
        val id = o.optString("series_id")
        val name = o.optString("name")
        if (id.isBlank() || name.isBlank()) return null
        val catId = o.optString("category_id").ifBlank { fallbackCategoryId }
        val rawYear = o.optString("releaseDate").ifBlank { o.optString("year") }.take(4)
        return PlaylistItem(
            id = id,
            title = name,
            logo = o.optString("cover"),
            kind = "series",
            seriesId = id,
            categoryId = catId,
            year = rawYear.takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty(),
            added = o.optString("last_modified"),
            rating = o.optString("rating"),
            description = o.optString("plot")
        )
    }

    /** Cached full catalog of Xtream movies or series for instant 2026 filtering, recent rows, and search. */
    fun allVodCatalog(account: PortalAccount, tab: String): List<PlaylistItem> {
        if (account.type != AccountType.XTREAM) return emptyList()
        val key = "${account.id}|${account.portalUrl}|${account.username}"
        return if (tab == "series") {
            xtreamSeriesCache[key]?.let { return it }
            val list = items(account, "series", "")
            xtreamSeriesCache[key] = list
            list
        } else {
            xtreamVodCache[key]?.let { return it }
            val list = items(account, "movie", "")
            xtreamVodCache[key] = list
            list
        }
    }

    /** Metadata for one Xtream movie via get_vod_info. */
    fun vodInfo(account: PortalAccount, vodId: String): MovieDetails {
        val root = JSONObject(call(account, "get_vod_info", mapOf("vod_id" to vodId)))
        val info = root.optJSONObject("info") ?: JSONObject()
        fun pick(vararg keys: String): String {
            for (k in keys) {
                val v = info.optString(k).trim()
                if (v.isNotBlank() && v != "null") return v
            }
            return ""
        }
        val rating = pick("rating").takeIf { it.isNotBlank() }?.let { "Rating $it" }.orEmpty()
        return MovieDetails(
            description = pick("description", "plot"),
            releaseDate = pick("releasedate", "release_date", "year"),
            duration = pick("duration", "duration_secs"),
            genres = pick("genre"),
            ratings = rating,
            director = pick("director"),
            cast = pick("actors", "cast"),
            poster = pick("movie_image", "cover_big")
        )
    }

    /** Full metadata + structured seasons & episodes for an Xtream series via get_series_info. */
    fun seriesDetails(account: PortalAccount, seriesId: String, fallbackPoster: String = ""): Pair<MovieDetails, List<XtreamSeason>> {
        val base = account.portalUrl.trimEnd('/')
        val user = enc(account.username)
        val pass = enc(account.password)
        val root = JSONObject(call(account, "get_series_info", mapOf("series_id" to seriesId)))
        val info = root.optJSONObject("info") ?: JSONObject()
        fun pick(vararg keys: String): String {
            for (k in keys) {
                val v = info.optString(k).trim()
                if (v.isNotBlank() && v != "null") return v
            }
            return ""
        }
        val details = MovieDetails(
            description = pick("plot", "description"),
            releaseDate = pick("releaseDate", "releasedate", "year"),
            duration = pick("episode_run_time"),
            genres = pick("genre"),
            ratings = pick("rating").takeIf { it.isNotBlank() }?.let { "Rating $it" }.orEmpty(),
            director = pick("director"),
            cast = pick("cast"),
            poster = pick("cover").ifBlank { fallbackPoster }
        )
        val episodesObj = root.optJSONObject("episodes") ?: return details to emptyList()
        val seasonsList = episodesObj.keys().asSequence()
            .sortedBy { it.toIntOrNull() ?: 0 }
            .mapNotNull { seasonKey ->
                val arr = episodesObj.optJSONArray(seasonKey) ?: return@mapNotNull null
                val eps = (0 until arr.length()).mapNotNull { i ->
                    val e = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = e.optString("id")
                    if (id.isBlank()) return@mapNotNull null
                    val ext = e.optString("container_extension").ifBlank { "mp4" }
                    val epNum = e.optString("episode_num").toIntOrNull() ?: (i + 1)
                    val epInfo = e.optJSONObject("info")
                    val epTitle = e.optString("title").trim()
                    val epThumb = epInfo?.optString("movie_image").orEmpty().ifBlank { fallbackPoster }
                    val epDur = epInfo?.optString("duration").orEmpty()
                    XtreamEpisode(
                        id = id,
                        episodeNum = epNum,
                        title = epTitle.ifBlank { "Episode $epNum" },
                        url = "$base/series/$user/$pass/$id.$ext",
                        thumb = epThumb,
                        duration = epDur
                    )
                }.sortedBy { it.episodeNum }
                if (eps.isEmpty()) return@mapNotNull null
                val sNum = seasonKey.toIntOrNull() ?: 1
                XtreamSeason(number = sNum, title = "Season $sNum", episodes = eps)
            }.toList()
        return details to seasonsList
    }

    /** Newest Xtream series sorted by last_modified descending. */
    fun recentSeries(account: PortalAccount, limit: Int = 20): List<PlaylistItem> {
        if (account.type != AccountType.XTREAM) return emptyList()
        return allVodCatalog(account, "series")
            .sortedByDescending { it.added.toLongOrNull() ?: 0L }
            .take(limit)
    }

    /** Seasons and episodes of an Xtream series, as (season title, episodes) pairs. */
    fun seasons(account: PortalAccount, series: PlaylistItem): List<Pair<String, List<PlaylistItem>>> {
        val (_, list) = seriesDetails(account, series.seriesId.ifBlank { series.id }, series.logo)
        return list.map { season ->
            season.title to season.episodes.map { ep ->
                PlaylistItem(
                    id = ep.id,
                    title = "E${ep.episodeNum}  ${ep.title}".trim(),
                    logo = ep.thumb.ifBlank { series.logo },
                    kind = "series",
                    url = ep.url,
                    seriesId = series.seriesId.ifBlank { series.id },
                    categoryId = series.categoryId
                )
            }
        }
    }

    /**
     * Fetches every live channel of an Xtream Codes or M3U account in a single fast request,
     * preserving channel numbers, logos, categories, and tv_archive replay metadata.
     */
    fun allLiveChannels(account: PortalAccount): List<PortalChannel> {
        if (account.type == AccountType.M3U) {
            return m3uItems(account).mapIndexed { idx, it ->
                PortalChannel(
                    id = it.id,
                    name = it.title,
                    number = (idx + 1).toString(),
                    logo = it.logo,
                    command = it.url,
                    categoryId = it.categoryId,
                    catchupDays = it.catchupDays,
                    catchupTemplate = it.catchupTemplate
                )
            }
        }
        val base = account.portalUrl.trimEnd('/')
        val user = enc(account.username)
        val pass = enc(account.password)
        val arr = array(call(account, "get_live_streams", emptyMap()))
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("stream_id")
            if (id.isBlank()) return@mapNotNull null
            val archive = o.optInt("tv_archive", 0) == 1
            val num = o.optString("num").takeIf { it.isNotBlank() && it != "0" } ?: (i + 1).toString()
            PortalChannel(
                id = id,
                name = o.optString("name"),
                number = num,
                logo = o.optString("stream_icon"),
                command = "$base/live/$user/$pass/$id.ts",
                categoryId = o.optString("category_id"),
                catchupDays = if (archive) o.optInt("tv_archive_duration", 1).coerceAtLeast(1) else 0,
                catchupTemplate = if (archive) "$base/timeshift/$user/$pass/{duration}/{xtime}/$id.ts" else ""
            )
        }
    }

    /** Short EPG JSON for one Xtream Codes live stream. */
    fun shortEpgJson(account: PortalAccount, streamId: String): JSONObject {
        val body = call(
            account,
            "get_short_epg",
            mapOf("stream_id" to streamId, "limit" to "10")
        )
        return JSONObject(body)
    }

    private fun call(account: PortalAccount, action: String, extra: Map<String, String>): String {
        val url = "${account.portalUrl.trimEnd('/')}/player_api.php".toHttpUrl().newBuilder()
            .addQueryParameter("username", account.username)
            .addQueryParameter("password", account.password)
            .addQueryParameter("action", action)
            .apply { extra.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()

        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("Server returned HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun array(body: String): JSONArray = JSONArray(body)

    private fun m3uItems(account: PortalAccount): List<PlaylistItem> {
        val key = account.id + "|" + account.playlistFile + "|" + account.playlistUrl
        m3uCache[key]?.let { return it }

        val text = if (account.playlistFile.isNotBlank()) {
            File(account.playlistFile).readText()
        } else {
            client.newCall(Request.Builder().url(account.playlistUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw Exception("Playlist server returned HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        }

        val parsed = M3uParser.parse(text)
        m3uCache[key] = parsed
        return parsed
    }

    /**
     * Newest entries of a playlist, for the EPG hero and Recently Added row.
     * Xtream: movies sorted by the portal's own "added" time. M3U has no date, so the last entries in the file are used.
     */
    fun recentItems(account: PortalAccount, limit: Int = 20): List<PlaylistItem> {
        if (account.type == AccountType.M3U) {
            return m3uItems(account).asReversed().take(limit)
        }
        return allVodCatalog(account, "movie")
            .sortedByDescending { it.added.toLongOrNull() ?: 0L }
            .take(limit)
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

/** Reads an M3U playlist: each #EXTINF line gives the name, logo, and group, and the next line is the stream. */
object M3uParser {

    private val logoRegex = Regex("tvg-logo=\"([^\"]*)\"")
    private val groupRegex = Regex("group-title=\"([^\"]*)\"")
    private val catchupSourceRegex = Regex("catchup-source=\"([^\"]*)\"")
    private val catchupDaysRegex = Regex("catchup-days=\"(\\d+)\"")

    fun parse(text: String): List<PlaylistItem> {
        val out = mutableListOf<PlaylistItem>()
        var pendingName: String? = null
        var pendingLogo = ""
        var pendingGroup = ""
        var pendingCatchupSource = ""
        var pendingCatchupDays = 0

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF") -> {
                    pendingName = line.substringAfterLast(',', "").trim().ifBlank { "Channel" }
                    pendingLogo = logoRegex.find(line)?.groupValues?.get(1).orEmpty()
                    pendingGroup = groupRegex.find(line)?.groupValues?.get(1).orEmpty().ifBlank { "Other" }
                    pendingCatchupSource = catchupSourceRegex.find(line)?.groupValues?.get(1).orEmpty()
                    pendingCatchupDays = catchupDaysRegex.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    out.add(
                        PlaylistItem(
                            id = "m3u-${out.size}",
                            title = pendingName ?: line.substringAfterLast('/'),
                            logo = pendingLogo,
                            kind = "live",
                            url = line,
                            categoryId = pendingGroup.ifBlank { "Other" },
                            catchupDays = if (pendingCatchupSource.isNotEmpty()) pendingCatchupDays else 0,
                            catchupTemplate = pendingCatchupSource
                        )
                    )
                    pendingName = null
                    pendingCatchupSource = ""
                    pendingCatchupDays = 0
                    pendingLogo = ""
                    pendingGroup = ""
                }
            }
        }
        return out
    }
}
