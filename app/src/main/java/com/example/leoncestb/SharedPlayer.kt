package com.example.leoncestb

import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay

/**
 * One player for the whole app. The preview and the full-screen player share it, so a stream keeps
 * playing when the screen changes instead of being loaded again.
 */
object SharedPlayer {

    private var player: ExoPlayer? = null
    private var httpFactory: DefaultHttpDataSource.Factory? = null

    /** The channel (or title) whose stream is loaded in the player. */
    var currentKey: String = ""

    /** The volume the user chose, from 0 to 1. */
    /** Set when the preview hands its stream to full screen, so leaving the preview does not pause it. */
    var handoffToFullscreen: Boolean = false

    var level: Float = 1f

    /** True while the preview is muted. */
    var muted: Boolean = false

    /** Applies the chosen volume to the player, or silence while muted. */
    fun applyVolume() {
        player?.volume = if (muted) 0f else level
    }

    /** Volume Up / Down on the remote change the level in steps. */
    fun adjustLevel(delta: Float) {
        level = (level + delta).coerceIn(0f, 1f)
        applyVolume()
    }

    /** The address of the stream last loaded (shown in error messages). */
    var lastUrl: String = ""

    /** True once a stream has been loaded into the player. */
    var hasMedia: Boolean = false

    /**
     * Headers sent with every stream from now on. Stalker portals check these (the set-top box identity),
     * so streams play only when they are sent.
     */
    fun setHeaders(headers: Map<String, String>) {
        pendingHeaders = headers
        httpFactory?.setDefaultRequestProperties(headers)
    }
    private var pendingHeaders: Map<String, String> = emptyMap()

    /** Picture height chosen for the next video (for example 720, 1080, 2160). null = automatic. Used once. */
    @Volatile var pendingVideoHeight: Int? = null

    /** Applies the chosen picture height to the video about to load, or returns to automatic quality. Call on the main thread. */
    fun applyQuality(player: ExoPlayer) {
        val height = pendingVideoHeight
        pendingVideoHeight = null
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_VIDEO)
        if (height != null && height > 0) {
            // Only this height is wanted. If the stream has no such picture, the player uses the nearest it can play.
            builder.setMaxVideoSize(Int.MAX_VALUE, height).setMinVideoSize(0, height)
        } else {
            builder.clearVideoSizeConstraints().setMinVideoSize(0, 0)
        }
        player.trackSelectionParameters = builder.build()
    }

    const val STB_USER_AGENT =
        "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"

    /** The set-top box identity a Stalker portal checks, for a stream from this portal. */
    fun headersFor(account: PortalAccount, token: String): Map<String, String> =
        if (account.type == AccountType.STALKER) {
            mapOf(
                "User-Agent" to STB_USER_AGENT,
                "Referer" to account.portalUrl,
                "Cookie" to "mac=${account.username}",
                "Authorization" to "Bearer $token"
            )
        } else {
            emptyMap()
        }

    /** Stops the stream. Nothing plays again until a channel is chosen. */
    fun stopPlayback() {
        player?.stop()
        hasMedia = false
        currentKey = ""
    }

    /** Releases the player so the next one starts with the current settings. */
    fun reset() {
        player?.release()
        player = null
        hasMedia = false
        currentKey = ""
    }

    fun get(context: Context): ExoPlayer {
        player?.let { return it }

        val factory = DefaultHttpDataSource.Factory()
            .setUserAgent(STB_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            // Without a read timeout a stalled source could hang the player forever;
            // with one, ExoPlayer surfaces an error instead of an endless spinner.
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
        httpFactory = factory
        factory.setDefaultRequestProperties(pendingHeaders)

        val prefs = context.getSharedPreferences("leonce_settings", Context.MODE_PRIVATE)
        val hardware = prefs.getBoolean("hw_decoding", true)
        val bufferLevel = prefs.getString("buffer_level", "medium") ?: "medium"

        // Hardware decoding: the default chooses the chip's decoder; off prefers the software decoder.
        val codecSelector = MediaCodecSelector { mimeType, secure, tunnelling ->
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunnelling)
            if (hardware) all else all.filter { !it.hardwareAccelerated }.ifEmpty { all }
        }
        val renderers = DefaultRenderersFactory(context.applicationContext)
            .setMediaCodecSelector(codecSelector)

        // Buffer size: how much is loaded ahead before playback starts and after a stall.
        val (minMs, maxMs, startMs, rebufferMs) = when (bufferLevel) {
            "low" -> listOf(2_000, 8_000, 500, 1_000)
            "high" -> listOf(15_000, 50_000, 2_500, 5_000)
            else -> listOf(5_000, 15_000, 1_000, 2_000)
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minMs, maxMs, startMs, rebufferMs)
            .build()

        val created = ExoPlayer.Builder(context.applicationContext, renderers)
            // Web streams use the HTTP source above; files saved on the device (browser downloads) are read directly.
            .setMediaSourceFactory(DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(context.applicationContext, factory)))
            .setLoadControl(loadControl)
            .build()

        created.volume = if (muted) 0f else level
        // Measurements for the stream health score.
        created.addAnalyticsListener(object : AnalyticsListener {
            override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
                StreamHealth.recordDropped(droppedFrames)
            }

            override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
                if (state == Player.STATE_BUFFERING && created.playWhenReady) StreamHealth.recordStall()
            }

            override fun onBandwidthEstimate(
                eventTime: AnalyticsListener.EventTime,
                totalLoadTimeMs: Int,
                totalBytesLoaded: Long,
                bitrateEstimate: Long
            ) {
                StreamHealth.bitrateBps = bitrateEstimate
            }

            override fun onMediaItemTransition(eventTime: AnalyticsListener.EventTime, mediaItem: MediaItem?, reason: Int) {
                StreamHealth.reset()
            }
        })
        player = created
        return created
    }
}

/**
 * Wraps a screen that plays video: Volume Up and Down on the remote change the player's volume,
 * and the level shows for a moment.
 */
@Composable
fun VolumeKeysControl(content: @Composable () -> Unit) {
    var shownTick by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(shownTick) {
        if (shownTick > 0) {
            visible = true
            delay(1500)
            visible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.VolumeUp -> {
                        SharedPlayer.adjustLevel(0.1f)
                        shownTick++
                        true
                    }
                    Key.VolumeDown -> {
                        SharedPlayer.adjustLevel(-0.1f)
                        shownTick++
                        true
                    }
                    else -> false
                }
            }
    ) {
        content()

        if (visible) {
            Text(
                "Volume ${(SharedPlayer.level * 100).toInt()}%",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color(0xAA000000))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

/** The error code, the server's HTTP status if it sent one, and the start of the stream address. */
fun playbackErrorDetails(e: PlaybackException): String {
    var http = ""
    var cause: Throwable? = e
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            http = " · HTTP ${cause.responseCode}"
            break
        }
        cause = cause.cause
    }
    val reason = e.message.orEmpty().take(120)
    val address = SharedPlayer.lastUrl.take(90)
    return "${e.errorCodeName}$http\n$reason\nURL: $address"
}

/** A premium message for a stream that can't be played. The technical details sit small at the bottom. */
@Composable
fun StreamUnavailableCard(
    details: String,
    modifier: Modifier = Modifier,
    onExit: (() -> Unit)? = null,
    onSwitch: (() -> Unit)? = null,
    switchLabel: String = "Switch to next channel",
    escapeFocus: FocusRequester? = null,
    headline: String = "STREAM UNAVAILABLE",
    body: String? = null,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "Retry"
) {
    val hasOptions = onExit != null || onSwitch != null || onRetry != null
    val firstButton = remember { FocusRequester() }
    LaunchedEffect(hasOptions) {
        if (hasOptions) firstButton.requestFocus()
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xE60B1220), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
            .onPreviewKeyEvent { event ->
                // Up and Down from the card go to the nearest control, not the top-left of the screen.
                if (escapeFocus != null && event.type == KeyEventType.KeyDown &&
                    (event.key == Key.DirectionUp || event.key == Key.DirectionDown)
                ) {
                    runCatching { escapeFocus.requestFocus() }
                    true
                } else {
                    false
                }
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            headline,
            color = AppTheme.accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            body ?: "This channel can't be streamed right now.",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (hasOptions) {
                "Choose an option below."
            } else {
                "This may be a temporary interruption, high traffic, or a server issue.\n" +
                    "1. Try other channels. If one of them plays, come back to this channel later.\n" +
                    "2. If all channels are offline, try another portal and carry on with the service."
            },
            color = Color(0xFFD0D6E2),
            fontSize = 11.sp
        )
        if (hasOptions) {
            // Space above and around the buttons, so the focus ring stays inside the card and clear of the text.
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (onRetry != null) {
                    TvButton(
                        onClick = onRetry,
                        modifier = Modifier.focusRequester(firstButton)
                    ) {
                        Text(retryLabel, fontSize = 12.sp)
                    }
                }
                if (onSwitch != null) {
                    TvButton(
                        onClick = onSwitch,
                        modifier = if (onRetry == null) Modifier.focusRequester(firstButton) else Modifier
                    ) {
                        Text(switchLabel, fontSize = 12.sp)
                    }
                }
                if (onExit != null) {
                    TvOutlinedButton(
                        onClick = onExit,
                        modifier = if (onSwitch == null && onRetry == null) Modifier.focusRequester(firstButton) else Modifier
                    ) {
                        Text("Exit, try again later", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
