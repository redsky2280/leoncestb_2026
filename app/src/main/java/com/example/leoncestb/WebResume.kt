package com.example.leoncestb

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A web video the user closed before the end: its address, title, referer and where it stopped. */
data class WebResumeItem(
    val url: String,
    val title: String,
    val referer: String,
    val positionMs: Long,
    val savedAt: Long,
    val poster: String = ""
)

/** The stream the Watch It browser handed to the player, so the player's close can save its position. */
data class WebResumePending(val url: String, val title: String, val referer: String, val poster: String = "")

/** Saved web-stream positions. Nothing is downloaded: only the address and the stop time are kept. */
object WebResume {
    private const val PREFS = "web_resume"
    private const val KEY = "items"
    private const val MAX_ITEMS = 20

    /** Set when the browser starts a stream; cleared when the player closes. */
    @Volatile var pending: WebResumePending? = null

    fun list(context: Context): List<WebResumeItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WebResumeItem(
                    url = o.getString("url"),
                    title = o.optString("title"),
                    referer = o.optString("referer"),
                    positionMs = o.getLong("positionMs"),
                    savedAt = o.getLong("savedAt"),
                    poster = o.optString("poster")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, items: List<WebResumeItem>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("url", it.url)
                    .put("title", it.title)
                    .put("referer", it.referer)
                    .put("positionMs", it.positionMs)
                    .put("savedAt", it.savedAt)
                    .put("poster", it.poster)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun remove(context: Context, url: String) {
        write(context, list(context).filterNot { it.url == url })
    }

    /** Called when the player closes: saves the stream's stop time, or forgets it when it was watched to the end. */
    fun onPlayerClosed(context: Context, positionMs: Long, durationMs: Long) {
        android.util.Log.i("WebResume", "player closed pending=${pending?.url} position=$positionMs duration=$durationMs")
        val p = pending ?: return
        pending = null
        val others = list(context).filterNot { it.url == p.url }
        val finished = durationMs > 0L && positionMs >= durationMs * 95 / 100
        if (finished || positionMs < 5_000L) {
            write(context, others)
            return
        }
        val saved = WebResumeItem(p.url, p.title, p.referer, positionMs, System.currentTimeMillis(), p.poster)
        write(context, (listOf(saved) + others).take(MAX_ITEMS))
    }
}
