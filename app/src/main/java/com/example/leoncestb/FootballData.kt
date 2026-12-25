package com.example.leoncestb

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** One match from football-data.org, with the status shown as a Sports label. */
data class FdMatch(
    val id: Long,
    val utcMs: Long,
    val status: String,
    val competition: String,
    val home: String,
    val away: String,
    val homeLogo: String,
    val awayLogo: String,
    val homeScore: Int?,
    val awayScore: Int?
) {
    val label: String
        get() = when (status) {
            "IN_PLAY" -> "LIVE"
            "PAUSED" -> "HALF TIME"
            "FINISHED", "AWARDED" -> "FULL TIME"
            "POSTPONED", "SUSPENDED", "CANCELLED" -> "DELAYED"
            else -> "UPCOMING"
        }

    val isLive: Boolean get() = status == "IN_PLAY" || status == "PAUSED"
}

/** One row of a league table. */
data class FdTableRow(
    val position: Int,
    val team: String,
    val played: Int,
    val won: Int,
    val draw: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDiff: Int,
    val points: Int
)

/** One table: the whole competition, or one group of a group stage. */
data class FdStandingTable(val group: String, val rows: List<FdTableRow>)

/**
 * football-data.org (v4). The free plan allows 10 requests per minute. The API key is typed in the app and saved on the
 * device; a key set at build time in local.properties is used when none has been saved. The free plan has no
 * minute-by-minute timeline, so no minute is shown.
 */
object FootballData {
    private const val BASE = "https://api.football-data.org/v4"
    private const val PREFS = "football_data"
    private const val KEY_NAME = "api_key"
    private val client = OkHttpClient()
    private val cache = HashMap<String, Pair<Long, List<FdMatch>>>()

    /** The key in use: the one saved in the app, otherwise the one set at build time. */
    @Volatile
    var key: String = BuildConfig.FOOTBALL_DATA_KEY
        private set

    /** Loads the key saved in the app, if there is one. */
    fun loadSaved(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NAME, null)
        if (!saved.isNullOrBlank()) key = saved.trim()
    }

    /** Saves a key typed in the app, and clears the cache so the next request uses it. */
    fun saveKey(context: Context, newKey: String) {
        key = newKey.trim()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_NAME, key).apply()
        synchronized(cache) { cache.clear() }
        synchronized(standingsCache) { standingsCache.clear() }
    }

    /** Clears any saved API key and caches so the user can disconnect or re-enter a key cleanly. */
    fun clearKey(context: Context) {
        key = ""
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_NAME).apply()
        synchronized(cache) { cache.clear() }
        synchronized(standingsCache) { standingsCache.clear() }
    }

    private val standingsCache = HashMap<String, Pair<Long, List<FdStandingTable>>>()

    /** The league table(s) of a competition code (PL, CL, BL1, PD, SA, EL, FAC). Cached for 15 minutes. */
    suspend fun standings(code: String, forceRefresh: Boolean = false): Result<List<FdStandingTable>> = withContext(Dispatchers.IO) {
        val apiKey = key
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("No key"))
        val cacheKey = "$code|$apiKey"
        if (!forceRefresh) {
            synchronized(standingsCache) {
                standingsCache[cacheKey]?.let { (at, list) ->
                    if (System.currentTimeMillis() - at < 900_000L) return@withContext Result.success(list)
                }
            }
        }
        try {
            val request = Request.Builder()
                .url("$BASE/competitions/$code/standings")
                .header("X-Auth-Token", apiKey)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val arr = JSONObject(response.body?.string().orEmpty()).optJSONArray("standings")
                val tables = mutableListOf<FdStandingTable>()
                for (i in 0 until (arr?.length() ?: 0)) {
                    val st = arr!!.getJSONObject(i)
                    if (st.optString("type") != "TOTAL") continue
                    val rowsArr = st.optJSONArray("table") ?: continue
                    val rows = (0 until rowsArr.length()).map { j ->
                        val r = rowsArr.getJSONObject(j)
                        val team = r.optJSONObject("team")
                        FdTableRow(
                            position = r.optInt("position"),
                            team = team?.optString("shortName").orEmpty().ifBlank { team?.optString("name").orEmpty() },
                            played = r.optInt("playedGames"),
                            won = r.optInt("won"),
                            draw = r.optInt("draw"),
                            lost = r.optInt("lost"),
                            goalsFor = r.optInt("goalsFor"),
                            goalsAgainst = r.optInt("goalsAgainst"),
                            goalDiff = r.optInt("goalDifference"),
                            points = r.optInt("points")
                        )
                    }
                    val group = if (st.isNull("group")) "" else st.optString("group")
                    tables.add(FdStandingTable(group = group, rows = rows))
                }
                synchronized(standingsCache) { standingsCache[cacheKey] = System.currentTimeMillis() to tables }
                Result.success(tables)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Matches from [fromDays] days ago to [toDays] days ahead, in one request. Cached for 5 minutes, or 60 seconds
     * while a match in the range is live.
     */
    suspend fun matches(fromDays: Int, toDays: Int, forceRefresh: Boolean = false): Result<List<FdMatch>> = withContext(Dispatchers.IO) {
        val apiKey = key
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("No key"))
        val rangeKey = "$fromDays|$toDays|$apiKey"
        if (!forceRefresh) {
            synchronized(cache) {
                cache[rangeKey]?.let { (at, list) ->
                    val ttl = if (list.any { it.isLive }) 60_000L else 300_000L
                    if (System.currentTimeMillis() - at < ttl) return@withContext Result.success(list)
                }
            }
        }
        try {
            val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val now = System.currentTimeMillis()
            val from = day.format(Date(now + fromDays * 86_400_000L))
            val to = day.format(Date(now + toDays * 86_400_000L))
            val request = Request.Builder()
                .url("$BASE/matches?dateFrom=$from&dateTo=$to")
                .header("X-Auth-Token", apiKey)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val list = JSONObject(response.body?.string().orEmpty()).optJSONArray("matches")
                val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                val parsed = mutableListOf<FdMatch>()
                for (i in 0 until (list?.length() ?: 0)) {
                    val o = list!!.getJSONObject(i)
                    val full = o.optJSONObject("score")?.optJSONObject("fullTime")
                    parsed.add(
                        FdMatch(
                            id = o.optLong("id"),
                            utcMs = iso.parse(o.optString("utcDate"))?.time ?: 0L,
                            status = o.optString("status"),
                            competition = o.optJSONObject("competition")?.optString("name").orEmpty(),
                            home = o.optJSONObject("homeTeam")?.optString("shortName").orEmpty(),
                            away = o.optJSONObject("awayTeam")?.optString("shortName").orEmpty(),
                            homeLogo = o.optJSONObject("homeTeam")?.optString("crest").orEmpty(),
                            awayLogo = o.optJSONObject("awayTeam")?.optString("crest").orEmpty(),
                            homeScore = if (full == null || full.isNull("home")) null else full.getInt("home"),
                            awayScore = if (full == null || full.isNull("away")) null else full.getInt("away")
                        )
                    )
                }
                synchronized(cache) { cache[rangeKey] = System.currentTimeMillis() to parsed }
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
