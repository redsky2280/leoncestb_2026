package com.example.leoncestb

import android.content.Context

/** How often each category is opened, per playlist, kept on the device. */
object CategoryUsage {
    private const val PREFS = "category_usage"

    fun bump(context: Context, portalId: String, categoryId: String) {
        if (portalId.isBlank() || categoryId.isBlank() || categoryId == "all") return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = "$portalId|$categoryId"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    /** The category ids most opened in this playlist, most opened first. */
    fun top(context: Context, portalId: String, limit: Int): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefix = "$portalId|"
        return prefs.all.filterKeys { it.startsWith(prefix) }
            .map { it.key.removePrefix(prefix) to ((it.value as? Int) ?: 0) }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }
}
