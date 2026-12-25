package com.example.leoncestb

import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads a stream's audio tracks to see whether it has an English one. Reads only the file header, with an
 * 8-second limit. Results are kept, so each stream is read once.
 */
object EnglishAudio {
    private val results = ConcurrentHashMap<String, Boolean>()

    /** true: an English audio track. false: audio tracks, none English. null: unreadable, or no audio found. */
    suspend fun hasEnglishAudio(url: String): Boolean? {
        results[url]?.let { return it }
        val found: Boolean? = withContext(Dispatchers.IO) {
            withTimeoutOrNull(8_000L) {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(url)
                    var audioTracks = 0
                    var english = false
                    for (i in 0 until extractor.trackCount) {
                        val format = extractor.getTrackFormat(i)
                        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                        if (!mime.startsWith("audio/")) continue
                        audioTracks++
                        val lang = format.getString(MediaFormat.KEY_LANGUAGE)?.lowercase().orEmpty()
                        if (lang == "eng" || lang == "en" || lang.startsWith("en-")) english = true
                    }
                    if (audioTracks == 0) null else english
                } catch (e: Exception) {
                    null
                } finally {
                    extractor.release()
                }
            }
        }
        if (found != null) results[url] = found
        return found
    }
}
