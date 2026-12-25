package com.example.leoncestb

import android.content.Context

/**
 * Remembers, for each magnet link, which file was played last and which files were watched to the end.
 * Files are keyed by their path inside the torrent, so the marks stay with the file.
 */
object MagnetProgress {

    private const val PREFS = "leonce_magnet_progress"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(link: String) = "m" + link.hashCode()

    fun lastPlayed(context: Context, link: String): String? =
        prefs(context).getString(key(link) + "_last", null)

    fun setLastPlayed(context: Context, link: String, path: String) {
        prefs(context).edit().putString(key(link) + "_last", path).apply()
    }

    fun watched(context: Context, link: String): Set<String> =
        prefs(context).getStringSet(key(link) + "_watched", emptySet()).orEmpty()

    fun markWatched(context: Context, link: String, path: String) {
        // Copy the set first: the set returned by SharedPreferences must not be changed in place.
        val updated = HashSet(watched(context, link))
        if (updated.add(path)) {
            prefs(context).edit().putStringSet(key(link) + "_watched", updated).apply()
        }
    }
}

private val episodeTag = Regex("""S(\d{1,2})\s*E(\d{1,3})""", RegexOption.IGNORE_CASE)

/**
 * Season and episode order. Files named like S01E02 come first, sorted by season, then episode.
 * Everything else follows in natural order (Part 2 before Part 10).
 */
fun sortEpisodes(files: List<MagnetFile>): List<MagnetFile> =
    files.sortedWith(Comparator { a, b ->
        val ea = episodeTag.find(a.name)
        val eb = episodeTag.find(b.name)
        when {
            ea != null && eb != null -> {
                val bySeason = ea.groupValues[1].toInt().compareTo(eb.groupValues[1].toInt())
                if (bySeason != 0) {
                    bySeason
                } else {
                    val byEpisode = ea.groupValues[2].toInt().compareTo(eb.groupValues[2].toInt())
                    if (byEpisode != 0) byEpisode else naturalCompare(a.path, b.path)
                }
            }
            ea != null -> -1
            eb != null -> 1
            else -> naturalCompare(a.path, b.path)
        }
    })

/** Compares digit runs by number, so "2" comes before "10". */
private fun naturalCompare(a: String, b: String): Int {
    val pa = Regex("\\d+|\\D+").findAll(a.lowercase()).map { it.value }.toList()
    val pb = Regex("\\d+|\\D+").findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(pa.size, pb.size)) {
        val x = pa[i]
        val y = pb[i]
        val c = if (x[0].isDigit() && y[0].isDigit()) {
            x.toBigInteger().compareTo(y.toBigInteger())
        } else {
            x.compareTo(y)
        }
        if (c != 0) return c
    }
    return pa.size.compareTo(pb.size)
}
