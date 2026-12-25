package com.example.leoncestb

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Magnet links the user added to a list, kept on the device so several can be found again. */
object MagnetList {
    private const val PREFS = "magnet_list"
    private const val KEY = "links"

    var links by mutableStateOf<List<String>>(emptyList())
        private set

    fun load(context: Context) {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        links = raw.split("\n").map { it.trim() }.filter { it.startsWith("magnet:", ignoreCase = true) }
    }

    fun add(context: Context, link: String) {
        val clean = link.trim()
        if (!clean.startsWith("magnet:", ignoreCase = true) || links.contains(clean)) return
        save(context, links + clean)
    }

    fun remove(context: Context, link: String) = save(context, links - link)

    /** A name for the list: the file name in the link (its dn part) when there is one, otherwise a short form of its ID. */
    fun titleOf(link: String): String {
        val raw = Regex("[?&]dn=([^&]+)").find(link)?.groupValues?.get(1)
        val name = raw?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }?.trim()
        if (!name.isNullOrBlank()) return name
        val hash = Regex("btih:([A-Za-z0-9]+)").find(link)?.groupValues?.get(1).orEmpty()
        return if (hash.isNotEmpty()) "Magnet ${hash.take(8)}..." else "Magnet link"
    }

    private fun save(context: Context, list: List<String>) {
        links = list
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, list.joinToString("\n"))
            .apply()
    }
}
