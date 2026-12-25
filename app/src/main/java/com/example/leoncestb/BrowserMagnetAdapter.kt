package com.example.leoncestb

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Adapter boundary between the embedded browser and the existing torrent engine. */
object BrowserMagnetAdapter {
    fun isSupported(uri: String): Boolean =
        uri.trim().startsWith("magnet:?", ignoreCase = true) &&
            uri.contains("xt=urn:btih:", ignoreCase = true)

    suspend fun inspect(context: Context, uri: String): MagnetInfo {
        require(isSupported(uri)) { "This is not a supported magnet URI." }
        return MagnetEngine.fetchInfo(context.applicationContext, uri.trim())
    }

    fun playbackRequest(context: Context, magnet: String, file: MagnetFile): PlaybackRequest {
        val appContext = context.applicationContext
        MagnetProgress.setLastPlayed(appContext, magnet, file.path)
        val entry = PlaylistEntry(
            title = file.name,
            onWatched = { MagnetProgress.markWatched(appContext, magnet, file.path) }
        ) {
            withContext(Dispatchers.IO) { MagnetEngine.startStream(appContext, file.index) }
        }
        return PlaybackRequest(
            entries = listOf(entry),
            startIndex = 0,
            player = PlayerChoice.BUILT_IN
        )
    }
}
