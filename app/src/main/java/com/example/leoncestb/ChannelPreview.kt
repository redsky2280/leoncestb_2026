package com.example.leoncestb

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PvPanel get() = AppTheme.panel
private val PvCard = Color(0xFF0B1424)
private val PvVideoBg = Color(0xFF050A13)
private val PvTrack = Color(0xFF26364E)
private val PvWhite = Color(0xFFF5F8FF)
private val PvMuted = Color(0xFF8C9BB2)
private val PvAccent get() = AppTheme.accent
private val PvErr = Color(0xFFFF6B6B)
private val PvDivider = Color(0xFF1E2C42)

/** One programme from the portal guide. Times are Unix seconds, or 0 if the portal omits them. */
data class PreviewProgramme(
    val title: String,
    val description: String,
    val startSec: Long,
    val endSec: Long
)

/** The line-up: what is on now, next, and then up to three later programmes. */
data class NowNext(
    val now: PreviewProgramme?,
    val next: PreviewProgramme?,
    val later: List<PreviewProgramme> = emptyList()
)

/** Reads the guide for one channel and builds the NOW, NEXT, LATER line-up across Stalker, Xtream, and M3U. */
fun fetchNowNext(
    repo: PortalRepository,
    account: PortalAccount,
    token: String,
    channelId: String
): NowNext {
    if (account.type == AccountType.M3U) {
        // M3U playlists do not carry inline EPG; return an empty lineup gracefully without network calls.
        return NowNext(null, null, emptyList())
    }

    if (account.type == AccountType.XTREAM) {
        return fetchXtreamNowNext(account, channelId)
    }

    val json = repo.request(
        account, token, "itv", "get_short_epg",
        mapOf("ch_id" to channelId, "size" to "10")
    )
    val arr = when (val js = json.opt("js")) {
        is JSONArray -> js
        is JSONObject -> js.optJSONArray("data") ?: JSONArray()
        else -> JSONArray()
    }

    val list = mutableListOf<PreviewProgramme>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val title = item.optString("name")
        if (title.isBlank()) continue
        list.add(
            PreviewProgramme(
                title = title,
                description = item.optString("descr"),
                startSec = item.optLong("start_timestamp", 0L),
                endSec = item.optLong("stop_timestamp", 0L)
            )
        )
    }

    return buildNowNext(list)
}

private fun fetchXtreamNowNext(account: PortalAccount, streamId: String): NowNext {
    val json = runCatching { PlaylistSource.shortEpgJson(account, streamId) }.getOrNull()
        ?: return NowNext(null, null, emptyList())
    val arr = json.optJSONArray("epg_listings") ?: return NowNext(null, null, emptyList())
    val list = mutableListOf<PreviewProgramme>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val rawTitle = item.optString("title")
        val title = decodeXtreamEpgText(rawTitle)
        if (title.isBlank()) continue
        val desc = decodeXtreamEpgText(item.optString("description"))
        val startSec = item.optLong("start_timestamp", 0L)
            .takeIf { it > 0L }
            ?: item.optString("start_timestamp").toLongOrNull()
            ?: parseEpgDateSec(item.optString("start"))
        val endSec = item.optLong("stop_timestamp", 0L)
            .takeIf { it > 0L }
            ?: item.optString("stop_timestamp").toLongOrNull()
            ?: parseEpgDateSec(item.optString("end"))
        list.add(PreviewProgramme(title = title, description = desc, startSec = startSec, endSec = endSec))
    }
    return buildNowNext(list)
}

private fun buildNowNext(list: List<PreviewProgramme>): NowNext {
    val hasTimes = list.any { it.startSec > 0L && it.endSec > 0L }
    if (!hasTimes) {
        return NowNext(list.getOrNull(0), list.getOrNull(1), list.drop(2).take(3))
    }
    val nowSec = System.currentTimeMillis() / 1000
    val now = list.firstOrNull { it.startSec <= nowSec && nowSec < it.endSec }
    val upcoming = list.filter { it.startSec > nowSec }.sortedBy { it.startSec }
    return NowNext(now, upcoming.firstOrNull(), upcoming.drop(1).take(3))
}

private fun decodeXtreamEpgText(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    // Xtream short_epg returns base64-encoded UTF-8 strings; fall back to plain text if not valid base64.
    val looksBase64 = trimmed.length >= 4 && trimmed.length % 4 == 0 &&
        trimmed.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '/' || it == '=' }
    if (!looksBase64) return trimmed
    return try {
        val decoded = String(android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT), Charsets.UTF_8).trim()
        if (decoded.isNotBlank() && decoded.none { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' }) decoded else trimmed
    } catch (_: Exception) {
        trimmed
    }
}

private fun parseEpgDateSec(text: String): Long {
    if (text.isBlank()) return 0L
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(text.trim())?.time?.div(1000) ?: 0L
    } catch (_: Exception) {
        0L
    }
}

/** Keeps recent stream links and guide data, so reopening Live TV shows the preview at once. */
internal object PreviewCache {
    private const val LINK_TTL = 90_000L
    private const val GUIDE_TTL = 300_000L
    private val links = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()
    private val guides = java.util.concurrent.ConcurrentHashMap<String, Pair<NowNext, Long>>()

    fun link(key: String): String? =
        links[key]?.takeIf { System.currentTimeMillis() - it.second < LINK_TTL }?.first

    fun putLink(key: String, url: String) {
        links[key] = url to System.currentTimeMillis()
    }

    fun guide(key: String): NowNext? =
        guides[key]?.takeIf { System.currentTimeMillis() - it.second < GUIDE_TTL }?.first

    fun putGuide(key: String, value: NowNext) {
        guides[key] = value to System.currentTimeMillis()
    }
}

internal fun previewClockTime(sec: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(sec * 1000))

internal fun previewTimeRange(p: PreviewProgramme): String =
    if (p.startSec > 0L && p.endSec > 0L) "${previewClockTime(p.startSec)} – ${previewClockTime(p.endSec)}" else ""

private fun clockTime(sec: Long): String = previewClockTime(sec)

private fun timeRange(p: PreviewProgramme): String = previewTimeRange(p)

/**
 * The Live TV preview. The picture plays the focused channel (muted while browsing,
 * with sound once the channel is opened with OK). Under it: the channel name, the
 * Full screen and Favourite buttons, and the NOW, NEXT, LATER line-up.
 */
@Composable
fun ChannelPreviewPanel(
    channel: PortalChannel?,
    subtitle: String,
    portal: PortalAccount?,
    token: String?,
    isFavourite: Boolean,
    playError: String,
    compact: Boolean,
    audible: Boolean,
    onPlay: () -> Unit,
    onToggleFavourite: () -> Unit,
    favouriteFocus: FocusRequester? = null,
    channelsFocus: FocusRequester? = null,
    infoFocus: FocusRequester? = null,
    favRowFocus: FocusRequester? = null,
    modifier: Modifier = Modifier,
    onSwitchNext: (() -> Unit)? = null,
    onDismissError: () -> Unit = {},
    onGuide: (NowNext?, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val repo = remember { PortalRepository() }

    val player = remember { SharedPlayer.get(context) }

    var videoReady by remember { mutableStateOf(false) }
    var videoLoading by remember { mutableStateOf(false) }
    var videoError by remember { mutableStateOf("") }
    var nowNext by remember { mutableStateOf<NowNext?>(null) }
    var guideLoading by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    // A live channel never ends: go back to the live edge and keep playing.
                    player.seekToDefaultPosition()
                    player.prepare()
                    player.playWhenReady = true
                }
                videoReady = playbackState == Player.STATE_READY
                videoLoading = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                videoError = playbackErrorDetails(error)
                videoLoading = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            // Leaving for full screen keeps the stream playing. Leaving Live TV altogether stops it.
            if (!SharedPlayer.handoffToFullscreen) player.playWhenReady = false
        }
    }

    // Sound only once the user has opened the channel with OK.
    LaunchedEffect(nowNext, guideLoading) {
        onGuide(nowNext, guideLoading)
    }

    LaunchedEffect(audible) {
        SharedPlayer.muted = !audible
        SharedPlayer.applyVolume()
    }

    // Refresh the "on air" progress every 30 seconds.
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }

    val channelId = channel?.id

    // Start the picture for the focused channel. A recent link is reused at once.
    // Otherwise the request waits briefly, so fast remote movement doesn't request every stream.
    LaunchedEffect(channelId, token, portal?.id) {
        if (channelId != null && SharedPlayer.currentKey == channelId && SharedPlayer.hasMedia) {
            // This channel is already playing (for example, back from full screen): keep it going.
            videoReady = player.playbackState == Player.STATE_READY
            videoLoading = false
            videoError = ""
            SharedPlayer.muted = !audible
        SharedPlayer.applyVolume()
            player.playWhenReady = true
            return@LaunchedEffect
        }

        player.stop()
        videoReady = false
        videoLoading = false
        videoError = ""

        val ch = channel
        val p = portal
        if (ch == null || p == null || token == null) return@LaunchedEffect

        val key = "${p.id}:${ch.id}"
        val url: String = PreviewCache.link(key) ?: run {
            delay(600)
            videoLoading = true
            try {
                val fresh = withContext(Dispatchers.IO) { repo.streamFor(p, token, ch.command, ch.id) }
                PreviewCache.putLink(key, fresh)
                fresh
            } catch (e: Exception) {
                videoError = "Link error: ${e.message}"
                videoLoading = false
                return@LaunchedEffect
            }
        }

        // Stalker portals only serve streams to a set-top box identity, so send it with the stream.
        SharedPlayer.setHeaders(
            if (p.type == AccountType.STALKER) {
                mapOf(
                    "User-Agent" to SharedPlayer.STB_USER_AGENT,
                    "Referer" to p.portalUrl,
                    "Cookie" to "mac=${p.username}",
                    "Authorization" to "Bearer $token"
                )
            } else {
                emptyMap()
            }
        )
        SharedPlayer.currentKey = ch.id
        SharedPlayer.hasMedia = true
        SharedPlayer.lastUrl = url
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    // Load the line-up for the focused channel. Recent data is reused at once.
    LaunchedEffect(channelId, token, portal?.id) {
        val ch = channel
        val p = portal
        if (ch == null || p == null || token == null) {
            nowNext = null
            return@LaunchedEffect
        }

        val key = "${p.id}:${ch.id}"
        val cached = PreviewCache.guide(key)
        if (cached != null) {
            nowNext = cached
            guideLoading = false
            return@LaunchedEffect
        }

        nowNext = null
        delay(400)
        guideLoading = true
        nowNext = try {
            withContext(Dispatchers.IO) { fetchNowNext(repo, p, token, ch.id) }
                .also { PreviewCache.putGuide(key, it) }
        } catch (e: Exception) {
            NowNext(null, null)
        }
        guideLoading = false
    }

    BoxWithConstraints(modifier = modifier.background(PvPanel, RoundedCornerShape(14.dp))) {
    // The picture takes 70% of the card's height. The controls and details fit in the rest, without scrolling.
    val videoHeight = maxHeight * 0.7f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // The picture, with the channel logo until the stream is ready.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(videoHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(PvVideoBg),
            contentAlignment = Alignment.Center
        ) {

            if (channel != null && token != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            this.player = player
                        }
                    },
                    update = { view -> view.player = player },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (channel != null && (!videoReady || videoError.isNotEmpty())) {
                RemoteThumb(
                    url = channel.logo,
                    fallback = channel.name,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (channel == null) {
                Text("Select a channel", color = PvMuted, fontSize = 12.sp)
            }

            if (videoLoading) {
                CircularProgressIndicator(
                    color = PvAccent,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (channel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        channel.number.ifBlank { "TV" },
                        color = PvWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        if (channel != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircleActionButton(
                    symbol = if (isFavourite) "\u2605" else "\u2606",
                    description = "Favourite",
                    modifier = Modifier
                        .then(if (favouriteFocus != null) Modifier.focusRequester(favouriteFocus) else Modifier)
                        .then(if (channelsFocus != null) Modifier.focusProperties { left = channelsFocus } else Modifier)
                        .then(if (favRowFocus != null) Modifier.focusProperties { down = favRowFocus } else Modifier),
                    onClick = onToggleFavourite
                )
                CircleActionButton(
                    symbol = "\u26F6",
                    description = "Full screen",
                    modifier = Modifier
                        .then(if (infoFocus != null) Modifier.focusProperties { right = infoFocus } else Modifier)
                        .then(if (favRowFocus != null) Modifier.focusProperties { down = favRowFocus } else Modifier),
                    onClick = {
                        SharedPlayer.handoffToFullscreen = true
                        onPlay()
                    }
                )
            }
        }

        if (channel != null) {
            Text(
                channel.name,
                color = PvWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = PvMuted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )

        }

        }

        val message = playError.ifEmpty { videoError }
        if (message.isNotEmpty()) {
            val dismiss: () -> Unit = {
                videoError = ""
                onDismissError()
            }
            StreamUnavailableCard(
                details = message,
                onExit = dismiss,
                onSwitch = onSwitchNext,
                escapeFocus = favouriteFocus
            )
        }
    }
    }
}

/** Now, Next and Later for a channel. Sections take focus, so a scrolling card can follow the remote. */
@Composable
fun GuideLineup(result: NowNext?, loading: Boolean, modifier: Modifier = Modifier) {
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) {
        while (true) {
            nowSec = System.currentTimeMillis() / 1000
            delay(30_000)
        }
    }

    val now = result?.now
    val next = result?.next
    val later = result?.later ?: emptyList()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            loading -> Text("Loading programme information…", color = PvMuted, fontSize = 12.sp)

            now == null && next == null && later.isEmpty() -> Text(
                "Programme information isn't available for this channel",
                color = PvMuted,
                fontSize = 12.sp
            )

            else -> {
                if (now != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth().focusable(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("NOW", color = PvAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(now.title, color = PvWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        if (timeRange(now).isNotEmpty()) {
                            Text(timeRange(now), color = PvMuted, fontSize = 11.sp)
                            if (now.endSec > now.startSec) {
                                val fraction = ((nowSec - now.startSec).toFloat() /
                                    (now.endSec - now.startSec).toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(PvTrack)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(4.dp)
                                            .background(PvAccent)
                                    )
                                }
                            }
                        }
                        if (now.description.isNotBlank()) {
                            Text(now.description, color = PvMuted, fontSize = 11.sp, maxLines = 4)
                        }
                    }
                }

                if (next != null) {
                    HorizontalDivider(color = PvDivider)
                    Column(
                        modifier = Modifier.fillMaxWidth().focusable(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("NEXT", color = PvMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(next.title, color = PvWhite, fontSize = 13.sp, maxLines = 2)
                        if (next.startSec > 0L) {
                            Text("Starts ${clockTime(next.startSec)}", color = PvMuted, fontSize = 11.sp)
                        }
                    }
                }

                if (later.isNotEmpty()) {
                    HorizontalDivider(color = PvDivider)
                    Text("LATER", color = PvMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    later.forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth().focusable(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                if (p.startSec > 0L) clockTime(p.startSec) else "",
                                color = PvAccent,
                                fontSize = 11.sp,
                                modifier = Modifier.width(64.dp)
                            )
                            Text(p.title, color = PvWhite, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

/** A round button for the preview: a symbol in a circle, with a green ring when the remote is on it. */
@Composable
private fun CircleActionButton(
    symbol: String,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(36.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(Color(0xFF111A2B), CircleShape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Color(0xFF10B981) else Color(0xFF38BDF8),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
