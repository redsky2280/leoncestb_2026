package com.example.leoncestb

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Finds new episodes and new seasons for the Catch-Up New Release row. Every 6 hours, for each Stalker profile, the newest
 * prefixed series are read and their season and episode counts are saved. A higher count later means a new episode or
 * season, and that series is flagged with the time it changed. The first sync only records the starting counts.
 */
object EpisodeSync {
    private const val PREFS = "episode_sync"
    private const val INTERVAL_MS = 6L * 60L * 60L * 1000L
    private const val CHANGE_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L
    private const val CANDIDATES = 30

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private val prefix = Regex("(EN|ENG|ENGLISH|NL|GR|FR|MULTI)\\s*[-|:]", RegexOption.IGNORE_CASE)
    private val deTag = Regex("(^|[^A-Za-z])DE\\s*[|:-]", RegexOption.IGNORE_CASE)

    /** Called on the main screen after a sync finishes, so the New Release row can be updated. */
    @Volatile
    var onSynced: ((PortalAccount) -> Unit)? = null

    private class Snap(val seasons: Int, val episodes: Int, val changedAt: Long, val vod: VodItem)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Starts a sync for this profile if the last one was more than 6 hours ago. It runs in the background. */
    fun maybeSync(ctx: Context, account: PortalAccount) {
        if (account.type != AccountType.STALKER) return
        val now = System.currentTimeMillis()
        val last = prefs(ctx).getLong("last:${account.id}", 0L)
        if (now - last < INTERVAL_MS) return
        if (!running.compareAndSet(false, true)) return
        prefs(ctx).edit().putLong("last:${account.id}", now).apply()
        scope.launch {
            try {
                syncNow(ctx, account)
                onSynced?.invoke(account)
            } catch (e: Exception) {
                // The sync failed; the next one starts after the interval.
            } finally {
                running.set(false)
            }
        }
    }

    private suspend fun syncNow(ctx: Context, account: PortalAccount) {
        // The first sync only records the starting list. After that, a new series is flagged if the portal added it
        // since the previous sync.
        val baselined = prefs(ctx).getBoolean("baseline:${account.id}", false)
        val previousSync = prefs(ctx).getLong("done:${account.id}", 0L)
        val repo = PortalRepository()
        val content = PortalContentRepository(repo)
        val token = openPortalSession(account, repo)
        val recent = mutableListOf<VodItem>()
        for (page in 1..2) recent.addAll(rowLoadLock.withLock { content.recentlyAddedPage(account, token, "series", page) })
        val picked = recent
            .filter { prefix.containsMatchIn(it.name) && !deTag.containsMatchIn(it.name) }
            .distinctBy { it.id }
            .take(CANDIDATES)
        for (v in picked) {
            val seasons = try {
                // Each series waits its turn behind any row that is loading.
                rowLoadLock.withLock { content.seasons(account, token, v.id, v.episodes) }
            } catch (e: Exception) {
                continue
            }
            val count = seasons.size
            val total = seasons.sumOf { it.episodes.size }
            val now = System.currentTimeMillis()
            val key = "snap:${account.id}:${v.id}"
            val old = read(ctx, key)
            val changedAt = when {
                old == null -> if (baselined && addedMillis(v.added) >= previousSync) now else 0L
                total > old.episodes || count > old.seasons -> now
                else -> old.changedAt
            }
            write(ctx, key, Snap(count, total, changedAt, v))
            delay(300L)
        }
        prefs(ctx).edit()
            .putBoolean("baseline:${account.id}", true)
            .putLong("done:${account.id}", System.currentTimeMillis())
            .apply()
    }

    /** Series whose episodes or seasons changed in the last 30 days, newest change first. */
    fun changedSeries(ctx: Context, accountId: String): List<Pair<VodItem, Long>> {
        val now = System.currentTimeMillis()
        val out = mutableListOf<Pair<VodItem, Long>>()
        for ((k, _) in prefs(ctx).all) {
            if (!k.startsWith("snap:$accountId:")) continue
            val snap = read(ctx, k) ?: continue
            if (snap.changedAt > 0L && now - snap.changedAt <= CHANGE_WINDOW_MS) out.add(snap.vod to snap.changedAt)
        }
        return out.sortedByDescending { it.second }
    }

    private fun read(ctx: Context, key: String): Snap? {
        val raw = prefs(ctx).getString(key, null) ?: return null
        return try {
            val o = JSONObject(raw)
            Snap(o.optInt("seasons"), o.optInt("episodes"), o.optLong("changedAt"), vodFromJson(o.getJSONObject("vod")))
        } catch (e: Exception) {
            null
        }
    }

    private fun write(ctx: Context, key: String, snap: Snap) {
        val json = JSONObject()
            .put("seasons", snap.seasons)
            .put("episodes", snap.episodes)
            .put("changedAt", snap.changedAt)
            .put("vod", vodToJson(snap.vod))
        prefs(ctx).edit().putString(key, json.toString()).apply()
    }
}
