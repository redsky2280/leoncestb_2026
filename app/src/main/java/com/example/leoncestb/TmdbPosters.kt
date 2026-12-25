package com.example.leoncestb

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** The TMDB API key, typed in once and kept on this device only. */
object TmdbKey {
    private const val PREFS = "tmdb"
    private const val KEY = "api_key"

    var value by mutableStateOf("")
        private set

    fun load(context: Context) {
        value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
    }

    fun save(context: Context, key: String) {
        value = key.trim()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, value).apply()
    }
}

/** Poster images found on TMDB for each magnet in the list, keyed by the magnet link. */
object MagnetPosters {
    val posters = mutableStateMapOf<String, String>()
}

object TmdbLookup {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** A search title from a release name: dots and underscores become spaces, and the year and anything after it are cut. */
    fun cleanTitle(name: String): String {
        val spaced = name.replace('.', ' ').replace('_', ' ')
        val cut = Regex("\\b(19|20)\\d{2}\\b").find(spaced)?.range?.first ?: spaced.length
        return spaced.substring(0, cut).trim()
    }

    /** The poster address of the first match on TMDB, or null when nothing matches. */
    fun posterFor(apiKey: String, title: String): String? {
        if (apiKey.isBlank() || title.isBlank()) return null
        val url = "https://api.themoviedb.org/3/search/multi".toHttpUrl().newBuilder()
            .addQueryParameter("api_key", apiKey)
            .addQueryParameter("query", title)
            .build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return null
            val results = JSONObject(response.body?.string().orEmpty()).optJSONArray("results") ?: return null
            for (i in 0 until results.length()) {
                val result = results.optJSONObject(i) ?: continue
                val path = result.optString("poster_path")
                if (path.isNotBlank() && path != "null") return "https://image.tmdb.org/t/p/w342$path"
            }
        }
        return null
    }
}
