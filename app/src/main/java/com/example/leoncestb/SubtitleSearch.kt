package com.example.leoncestb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Subtitle search through OpenSubtitles. It needs your own API key: create a free one at opensubtitles.com
 * and type it into the subtitle search card. The key is saved on this device.
 */
object SubtitleService {

    private const val PREFS = "leonce_subtitles"

    /** The OpenSubtitles key the user typed in the search card, if any. */
    fun savedKey(context: android.content.Context): String =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getString("api_key", "").orEmpty()

    fun saveKey(context: android.content.Context, key: String) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString("api_key", key.trim()).apply()
    }

    private const val BASE = "https://api.opensubtitles.com/api/v1"
    private const val USER_AGENT = "LeonceSTB/1.0"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** A busy server (503) or rate limit (429) is retried a few times, a few seconds apart. */
    private fun <T> retryBusy(block: () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: Exception) {
                val busy = e.message.orEmpty().let { it.contains("(503)") || it.contains("(429)") }
                if (!busy || attempt >= 2) throw e
                attempt++
                Thread.sleep(3000L * attempt)
            }
        }
    }

    private fun busyMessage(code: Int, what: String): String =
        if (code == 503 || code == 429) "$what: the subtitle service is busy (${code}). Try the same subtitle again in a moment."
        else "$what (${code})."

    /** One subtitle file the search found. */
    data class Result(val fileId: Long, val title: String, val language: String, val downloads: Int)

    /** Finds English subtitles for a title, and for a season and episode when they are given. */
    suspend fun search(query: String, season: Int?, episode: Int?, apiKey: String): List<Result> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw Exception("Type your OpenSubtitles API key in the search card first (free at opensubtitles.com).")
        }
        val url = "$BASE/subtitles".toHttpUrl().newBuilder()
            .addQueryParameter("query", query)
            .addQueryParameter("languages", "en")
            .apply {
                season?.let { addQueryParameter("season_number", it.toString()) }
                episode?.let { addQueryParameter("episode_number", it.toString()) }
            }
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Api-Key", apiKey)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("Subtitle search failed (${response.code}).")
            val data = JSONObject(response.body?.string().orEmpty()).optJSONArray("data") ?: return@use emptyList()
            (0 until data.length()).mapNotNull { i ->
                val item = data.getJSONObject(i)
                val file = item.optJSONArray("attributes")?.optJSONObject(0)
                    ?: item.optJSONObject("attributes")?.optJSONArray("files")?.optJSONObject(0)
                    ?: return@mapNotNull null
                val fileId = file.optLong("file_id", 0L)
                if (fileId == 0L) return@mapNotNull null
                val attributes = item.optJSONObject("attributes") ?: return@mapNotNull null
                Result(
                    fileId = fileId,
                    title = attributes.optString("release").ifBlank { attributes.optString("feature_details", "Subtitle") },
                    language = attributes.optString("language", "en"),
                    downloads = attributes.optInt("download_count", 0)
                )
            }
        }
    }

    /** Downloads one subtitle file (SRT) to [dest]. */
    suspend fun download(fileId: Long, dest: File, apiKey: String): List<File> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("file_id", fileId).toString()
            .toRequestBody("application/json".toMediaType())
        val linkRequest = Request.Builder()
            .url("$BASE/download")
            .header("Api-Key", apiKey)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        val link = retryBusy {
            client.newCall(linkRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    val reply = response.body?.string().orEmpty()
                    // The daily download allowance is used up. Waiting for it to reset is the only fix.
                    if (response.code == 406 || reply.contains("allowed", ignoreCase = true)) throw Exception(QUOTA_MESSAGE)
                    // A web page instead of subtitle data means the site is blocking the app. Retrying will not help.
                    if (looksLikeWebPage(reply)) throw Exception(BLOCKED_MESSAGE)
                    throw Exception(busyMessage(response.code, "Download failed") + " Server reply: " + reply.take(160))
                }
                JSONObject(response.body?.string().orEmpty()).optString("link")
            }
        }
        if (link.isBlank()) throw Exception("The subtitle has no download link.")

        val fileRequest = Request.Builder().url(link).header("User-Agent", USER_AGENT).build()
        val archive = retryBusy {
            client.newCall(fileRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception(busyMessage(response.code, "Could not fetch the subtitle file"))
                }
                response.body?.bytes() ?: ByteArray(0)
            }
        }
        extractSubtitles(archive, dest)
    }
}

/** Shifts every subtitle line in an SRT file by a number of milliseconds. Positive later, negative earlier. */
object SrtShift {

    private val timing = Regex("""(\d{2}):(\d{2}):(\d{2}),(\d{3}) --> (\d{2}):(\d{2}):(\d{2}),(\d{3})""")

    fun shift(srt: String, offsetMs: Long): String = timing.replace(srt) { m ->
        fun ms(h: String, mi: String, se: String, mss: String): Long =
            h.toLong() * 3_600_000L + mi.toLong() * 60_000L + se.toLong() * 1_000L + mss.toLong()
        val start = (ms(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4]) + offsetMs).coerceAtLeast(0L)
        val end = (ms(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8]) + offsetMs).coerceAtLeast(0L)
        "${stamp(start)} --> ${stamp(end)}"
    }

    private fun stamp(ms: Long): String {
        val h = ms / 3_600_000L
        val mi = (ms / 60_000L) % 60
        val se = (ms / 1_000L) % 60
        val mss = ms % 1_000L
        return "%02d:%02d:%02d,%03d".format(h, mi, se, mss)
    }
}

/** The season number inside a label such as "Season 2"; null if there is none. */
fun seasonNumber(label: String): Int? = Regex("\\d+").find(label)?.value?.toIntOrNull()

/** The title to search for: the series or movie name, with the season and episode in the search. */
fun subtitleQueryFor(entry: PlaylistEntry?): String {
    val record = entry?.record
    return (record?.title ?: entry?.title.orEmpty()).substringBeforeLast(" E").ifBlank { entry?.title.orEmpty() }
}

const val QUOTA_MESSAGE = "You have used your subtitle downloads for today (5 per 24 hours). The allowance resets later today. Wait for the reset, or use Import subtitle file for a subtitle you already have."

const val BLOCKED_MESSAGE = "The subtitle site is blocking downloads from the app right now. Download the subtitle in a browser, then press Import subtitle file to use it."

private fun looksLikeWebPage(text: String): Boolean =
    text.trimStart().startsWith("<") || text.contains("<html", ignoreCase = true) || text.contains("DOCTYPE", ignoreCase = true)

/** Subtitles from a file the user picked: a plain subtitle file or a ZIP archive. */
fun importSubtitleBytes(bytes: ByteArray, cacheDir: java.io.File): List<java.io.File> =
    extractSubtitles(bytes, java.io.File(cacheDir, "sub_import.srt"))

/**
 * A plain subtitle file is returned as it is (.srt, or .ass when it has a script header).
 * A ZIP archive is opened and every .srt, .ass or .ssa file inside is saved and returned.
 */
private fun extractSubtitles(bytes: ByteArray, dest: File): List<File> {
    val isZip = bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
    if (!isZip) {
        val ext = if (String(bytes, Charsets.UTF_8).contains("[Script Info]")) "ass" else "srt"
        val out = File(dest.parentFile, dest.nameWithoutExtension + "." + ext)
        out.writeBytes(bytes)
        return listOf(out)
    }
    val found = mutableListOf<File>()
    java.util.zip.ZipInputStream(bytes.inputStream()).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            val name = entry.name.lowercase()
            if (!entry.isDirectory && (name.endsWith(".srt") || name.endsWith(".ass") || name.endsWith(".ssa"))) {
                val ext = name.substringAfterLast('.')
                val label = File(entry.name).nameWithoutExtension
                val out = File(dest.parentFile, "${dest.nameWithoutExtension}_${found.size + 1}_$label.$ext")
                out.writeBytes(zip.readBytes())
                found.add(out)
            }
            entry = zip.nextEntry
        }
    }
    if (found.isEmpty()) throw Exception("The download contained no subtitle file (.srt or .ass).")
    return found
}

/** One subtitle line with its start and end time, in milliseconds on the video's timeline. */
data class SubCue(val startMs: Long, val endMs: Long, val text: String)

/** Reads an .srt or .ass file into timed lines. Styling tags are removed. */
fun parseSubtitleCues(text: String): List<SubCue> {
    val cues = mutableListOf<SubCue>()
    val clean = text.replace("\r\n", "\n").replace("\r", "\n").removePrefix("\uFEFF")
    if (clean.lines().any { it.startsWith("Dialogue:") }) {
        clean.lines().filter { it.startsWith("Dialogue:") }.forEach { line ->
            val fields = line.removePrefix("Dialogue:").split(",", limit = 10)
            if (fields.size < 10) return@forEach
            val start = assTime(fields[1].trim())
            val end = assTime(fields[2].trim())
            val body = fields[9].replace("\\N", "\n").replace("\\n", "\n").replace(Regex("\\{[^}]*\\}"), "").trim()
            if (end > start && body.isNotEmpty()) cues.add(SubCue(start, end, body))
        }
    } else {
        clean.split(Regex("\n\\s*\n")).forEach { block ->
            val lines = block.lines().filter { it.isNotBlank() }
            val timingLine = lines.firstOrNull { it.contains("-->") } ?: return@forEach
            val parts = timingLine.split("-->")
            val start = srtTime(parts[0].trim())
            val end = srtTime(parts[1].trim())
            val body = lines.dropWhile { !it.contains("-->") }.drop(1).joinToString("\n").trim()
            if (end > start && body.isNotEmpty()) cues.add(SubCue(start, end, body))
        }
    }
    return cues.sortedBy { it.startMs }
}

private fun srtTime(text: String): Long {
    val m = Regex("""(\d+):(\d{2}):(\d{2})[,.](\d{1,3})""").find(text) ?: return 0L
    val (h, mi, se, frac) = m.destructured
    return h.toLong() * 3_600_000L + mi.toLong() * 60_000L + se.toLong() * 1_000L + frac.padEnd(3, '0').toLong()
}

private fun assTime(text: String): Long {
    val m = Regex("""(\d+):(\d{2}):(\d{2})\.(\d{1,3})""").find(text) ?: return 0L
    val (h, mi, se, frac) = m.destructured
    return h.toLong() * 3_600_000L + mi.toLong() * 60_000L + se.toLong() * 1_000L + frac.padEnd(3, '0').toLong()
}

/**
 * The subtitle files saved for each video in this run of the app, so they stay in the CC list
 * when the player is left and returned to. They are removed only when the user chooses Delete.
 */
object SubtitleMemory {
    private class Saved(val files: List<File>, val current: File?, val session: List<File>)
    private val store = HashMap<String, Saved>()
    private var prefs: android.content.SharedPreferences? = null
    private var loaded = false

    /** Loads the subtitles remembered on this device, so they come back after the app restarts. */
    fun init(context: android.content.Context) {
        if (loaded) return
        loaded = true
        prefs = context.applicationContext.getSharedPreferences("subtitle_memory", android.content.Context.MODE_PRIVATE)
        val raw = prefs?.getString("json", null) ?: return
        runCatching {
            val root = org.json.JSONObject(raw)
            root.keys().forEach { key ->
                val o = root.getJSONObject(key)
                fun paths(name: String): List<File> {
                    val arr = o.optJSONArray(name) ?: return emptyList()
                    return (0 until arr.length()).map { File(arr.getString(it)) }.filter { it.exists() }
                }
                val current = o.optString("current").takeIf { it.isNotEmpty() }?.let { File(it) }?.takeIf { it.exists() }
                store[key] = Saved(paths("files"), current, paths("session"))
            }
        }
    }

    fun files(key: String): List<File> = store[key]?.files.orEmpty()
    fun current(key: String): File? = store[key]?.current
    fun session(key: String): List<File> = store[key]?.session.orEmpty()

    fun save(key: String, files: List<File>, current: File?, session: List<File>) {
        if (key.isEmpty()) return
        store[key] = Saved(files, current, session)
        persist()
    }

    fun clear(key: String) {
        store.remove(key)
        persist()
    }

    private fun persist() {
        val root = org.json.JSONObject()
        store.forEach { (key, s) ->
            root.put(
                key,
                org.json.JSONObject()
                    .put("files", org.json.JSONArray(s.files.map { it.absolutePath }))
                    .put("session", org.json.JSONArray(s.session.map { it.absolutePath }))
                    .put("current", s.current?.absolutePath ?: "")
            )
        }
        prefs?.edit()?.putString("json", root.toString())?.apply()
    }
}

