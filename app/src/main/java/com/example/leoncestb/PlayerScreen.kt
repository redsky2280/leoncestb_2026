
package com.example.leoncestb

import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.input.key.key
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.KeyEvent as AndroidKeyEvent

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.media3.common.MimeTypes
import java.io.File
import android.net.Uri
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Text
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.viewinterop.AndroidView

import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** One playable item. */
class PlaylistEntry(
    val title: String,
    val record: HomeItem? = null,
    val group: String = "",
    val onWatched: (() -> Unit)? = null,
    // Live channels: loads the NOW and NEXT guide for the info card.
    val guide: (suspend () -> NowNext?)? = null,
    val load: suspend () -> String
)

/** Playback request. */
class PlaybackRequest(
    val entries: List<PlaylistEntry>,
    val startIndex: Int,
    val startPositionMs: Long = 0L,
    // Kept for existing callers. Every request plays in the built-in player.
    val player: String? = null
)

private enum class PlayerPanel {
    SUBTITLES, AUDIO, PLAYLIST, SLEEP, QUALITY, ASPECT
}

private class TrackOption(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val selected: Boolean
)

private class PanelRow(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

private val PAccent get() = AppTheme.accent
private val PWhite = Color(0xFFF5F8FF)
private val PMuted = Color(0xFF8C9BB2)
private val PErr = Color(0xFFFF6B6B)
private val PPanel = Color(0xF0080D18)
private val PSel = Color(0xFF192F4A)

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60

    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context = this

    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }

    return null
}

private fun applyFullscreen(activity: Activity?, on: Boolean) {
    if (activity == null) return

    activity.requestedOrientation = if (on) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    } else {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val window = activity.window
    val controller = WindowCompat.getInsetsController(
        window,
        window.decorView
    )

    if (on) {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

private fun trackOptions(
    tracks: Tracks,
    type: Int
): List<TrackOption> {

    val out = mutableListOf<TrackOption>()

    tracks.groups.forEach { group ->

        if (group.type != type) return@forEach

        for (ti in 0 until group.length) {

            if (!group.isTrackSupported(ti)) continue

            val f = group.getTrackFormat(ti)

            val language = f.language
                ?.let { Locale.forLanguageTag(it).displayLanguage }
                ?.takeIf { it.isNotBlank() }

            val label = f.label?.takeIf { it.isNotBlank() }
                ?: language
                ?: "Track ${out.size + 1}"

            out.add(
                TrackOption(
                    label,
                    group,
                    ti,
                    group.isTrackSelected(ti)
                )
            )
        }
    }

    return out
}

private fun selectOption(
    player: ExoPlayer,
    type: Int,
    option: TrackOption?
) {

    val b = player.trackSelectionParameters.buildUpon()

    b.clearOverridesOfType(type)

    if (option == null) {

        b.setTrackTypeDisabled(type, true)

    } else {

        b.setTrackTypeDisabled(type, false)

        b.setOverrideForType(
            TrackSelectionOverride(
                option.group.mediaTrackGroup,
                option.trackIndex
            )
        )
    }

    player.trackSelectionParameters = b.build()
}

@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    onClose: () -> Unit
) {

    val context = LocalContext.current
    val entries = request.entries
    val lastIndex = (entries.size - 1).coerceAtLeast(0)

    val settings = remember {
        AppSettings(context)
    }

    var currentIndex by remember(request) {
        mutableIntStateOf(
            request.startIndex.coerceIn(0, lastIndex)
        )
    }

    var loading by remember(request) {
        mutableStateOf(true)
    }

    var buffering by remember(request) {
        mutableStateOf(false)
    }

    var isPlaying by remember(request) {
        mutableStateOf(false)
    }

    // Magnet streams reconnect at the same place a few times before asking for another magnet.
    var reconnecting by remember(request) { mutableStateOf(false) }
    var magnetFailed by remember(request) { mutableStateOf(false) }
    var magnetAttempts by remember(request) { mutableIntStateOf(0) }
    var reconnectTick by remember(request) { mutableIntStateOf(0) }
    var resumeAt by remember(request) { mutableLongStateOf(0L) }
    var error by remember(request) {
        mutableStateOf("")
    }

    var tracks by remember(request) {
        mutableStateOf(Tracks.EMPTY)
    }

    var position by remember(request) {
        mutableLongStateOf(0L)
    }

    var duration by remember(request) {
        mutableLongStateOf(0L)
    }

    var dragging by remember(request) {
        mutableStateOf(false)
    }

    var dragFraction by remember(request) {
        mutableFloatStateOf(0f)
    }

    // Sleep timer: the wall-clock time (ms) when playback pauses, and the chosen length. 0 = off.
    var sleepEndsAt by remember(request) { mutableLongStateOf(0L) }
    var sleepMinutes by remember(request) { mutableIntStateOf(0) }

    // Subtitle search: the search card, its results, the chosen file, and the sync offset.
    val playerScope = rememberCoroutineScope()
    var subSearchOpen by remember(request) { mutableStateOf(false) }
    var subQuery by remember(request) { mutableStateOf("") }
    var subResults by remember(request) { mutableStateOf<List<SubtitleService.Result>>(emptyList()) }
    var subStatus by remember(request) { mutableStateOf("") }
    var subBusy by remember(request) { mutableStateOf(false) }
    var subOriginal by remember(request) { mutableStateOf("") }
    var subOffsetMs by remember(request) { mutableLongStateOf(0L) }
    var overlayCues by remember(request) { mutableStateOf<List<SubCue>>(emptyList()) }
    var subExt by remember(request) { mutableStateOf("srt") }
    var pickedHeight by remember(request) { mutableIntStateOf(0) }
    // The aspect ratio option chosen (an index into aspectOptions).
    // 5 = "Zoom": fills the screen without stretching. Users can still pick another option.
    var aspectMode by remember(request) { mutableIntStateOf(5) }
    // The video this player is showing: its subtitles are kept for it until the user chooses Delete.
    SubtitleMemory.init(context)
    val videoKey = remember(request) { entries.firstOrNull()?.record?.id ?: entries.firstOrNull()?.title.orEmpty() }
    var subFiles by remember(request) { mutableStateOf(SubtitleMemory.files(videoKey)) }
    var currentSubFile by remember(request) { mutableStateOf(SubtitleMemory.current(videoKey)) }
    // Subtitle files saved in this session (in the app's cache folder). Exit asks before deleting them.
    var subSession by remember(request) { mutableStateOf(SubtitleMemory.session(videoKey)) }
    var askDelete by remember(request) { mutableStateOf(false) }
    // Changes when the star is pressed, so the star redraws as filled or empty.
    var favTick by remember(request) { mutableIntStateOf(0) }
    LaunchedEffect(subFiles, currentSubFile, subSession) {
        SubtitleMemory.save(videoKey, subFiles, currentSubFile, subSession)
    }

    var subKey by remember(request) { mutableStateOf(SubtitleService.savedKey(context)) }

    // Live info card: the NOW and NEXT guide for the channel on screen, opened by the "i" button.
    var showInfo by remember(request) { mutableStateOf(false) }
    var guideNow by remember(request) { mutableStateOf<NowNext?>(null) }
    var guideBusy by remember(request) { mutableStateOf(false) }

    var controlsVisible by remember(request) {
        mutableStateOf(true)
    }

    var interaction by remember(request) {
        mutableIntStateOf(0)
    }

    var panel by remember(request) {
        mutableStateOf<PlayerPanel?>(null)
    }

    var fullscreen by remember(request) {
        mutableStateOf(false)
    }

    val player = remember(request) { SharedPlayer.get(context) }

    // Movies and episodes stop completely (video and audio) when the player is left. Live channels keep their stream.
    fun stopForExit() {
        if (entries.getOrNull(currentIndex)?.record?.kind != "live") {
            player.playWhenReady = false
            player.stop()
        }
    }
    fun requestExit() {
        if (subSession.isEmpty()) {
            stopForExit()
            onClose()
        } else {
            askDelete = true
        }
    }

    fun applySubtitleFile(file: File) {
        // Shown as a text overlay on the playing video. The video is not rebuilt, so the audio track and position stay.
        overlayCues = parseSubtitleCues(file.readText())
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    // The subtitle chosen for this video before comes back on by itself, and stays in the CC list.
    LaunchedEffect(request) {
        currentSubFile?.takeIf { it.exists() }?.let { file ->
            subOriginal = file.readText()
            subExt = file.extension.lowercase()
            subOffsetMs = 0L
            applySubtitleFile(file)
            subStatus = "Applied: ${file.name}"
        }
    }

    fun applyDownloaded(file: File) {
        subOriginal = file.readText()
        subExt = file.extension.lowercase()
        subOffsetMs = 0L
        applySubtitleFile(file)
        // The applied subtitle is listed in the CC list and marked as the selected one.
        currentSubFile = file
        if (subFiles.none { it == file }) subFiles = subFiles + file
        subStatus = "Applied: ${file.name}"
    }

    // Pick a subtitle file (or ZIP) downloaded in a browser, and use it the same way as a download.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            subBusy = true
            subStatus = "Importing…"
            playerScope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    }
                    val files = withContext(Dispatchers.IO) { importSubtitleBytes(bytes, context.cacheDir) }
                    subSession = subSession + files
                    if (files.size == 1) {
                        applyDownloaded(files.first())
                        subSearchOpen = false
                    } else {
                        subFiles = files
                        subSearchOpen = false
                        panel = PlayerPanel.SUBTITLES
                    }
                } catch (e: Exception) {
                    subStatus = e.message ?: "Could not import the file."
                }
                subBusy = false
            }
        }
    }

    fun persistProgress() {
        // A resumed item starts at 0 until the saved position is reached. Don't save that start over the saved position.
        if (currentIndex == request.startIndex && request.startPositionMs > 5_000L && player.currentPosition < 5_000L) return


        // Watched: the file has reached 90% of its length.
        val lengthNow = player.duration
        if (lengthNow > 0L && player.currentPosition >= lengthNow * 9 / 10) {
            entries.getOrNull(currentIndex)?.onWatched?.invoke()
        }

        val record =
            entries.getOrNull(currentIndex)?.record ?: return

        val pos = player.currentPosition

        if (pos <= 0L) return

        WatchStore(context).saveProgress(
            record,
            pos,
            player.duration.coerceAtLeast(0L)
        )
    }

    // Save playback position every 5 seconds.
    LaunchedEffect(player) {

        while (true) {

            delay(5000)

            persistProgress()
        }
    }

    DisposableEffect(player) {
        SharedPlayer.muted = false
        SharedPlayer.applyVolume()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                // Playing again: the reconnect or the failure message clears.
                if (playbackState == Player.STATE_READY && (reconnecting || magnetFailed)) {
                    reconnecting = false
                    magnetFailed = false
                    magnetAttempts = 0
                }
                if (playbackState == Player.STATE_ENDED) {
                    val isLive = entries.getOrNull(currentIndex)?.record?.kind == "live"
                    if (isLive) {
                        // A live channel never ends: go back to the live edge and keep the same channel.
                        player.seekToDefaultPosition()
                        player.prepare()
                        player.playWhenReady = true
                    } else if (settings.autoPlayNext && currentIndex < entries.size - 1) {
                        currentIndex++
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(t: Tracks) {
                tracks = t
            }

            override fun onPlayerError(e: PlaybackException) {
                android.util.Log.e("LeonceLink", "player error ${e.errorCodeName} url=${SharedPlayer.lastUrl}", e)
                ErrorLog.record("PLAYER", "${e.errorCodeName} url=${SharedPlayer.lastUrl}")
                if (MagnetEngine.isStreaming(entries.getOrNull(currentIndex)?.title.orEmpty())) {
                    resumeAt = player.currentPosition.takeIf { it > 0L } ?: request.startPositionMs
                    if (magnetAttempts < 3) {
                        magnetAttempts++
                        reconnecting = true
                        error = ""
                        reconnectTick++
                    } else {
                        reconnecting = false
                        magnetFailed = true
                    }
                } else {
                    error = playbackErrorDetails(e)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            persistProgress()
            SharedPlayer.handoffToFullscreen = false
            // A live channel keeps playing when the player closes, so the preview can carry on with it.
            // Movies and episodes stop, so no sound is left playing.
            val liveNow = entries.getOrNull(currentIndex)?.record?.kind == "live"
            if (!liveNow) {
                player.playWhenReady = false
                player.stop()
            }
            player.removeListener(listener)
        }
    }

    // Load current stream. A new request always reloads, even when the position is the same.
    LaunchedEffect(request, currentIndex) {

        if (entries.isEmpty()) {

            error = "Nothing to play"
            loading = false

            return@LaunchedEffect
        }

        // A live channel already playing (for example, back from the preview): keep it going.
        // Episodes and movies always load the item that was asked for.
        val key = entries[currentIndex].record?.id ?: entries[currentIndex].title
        val isLive = entries[currentIndex].record?.kind == "live"
        if (isLive && SharedPlayer.currentKey == key && SharedPlayer.hasMedia) {
            loading = false
            player.playWhenReady = true
            return@LaunchedEffect
        }

        loading = true
        error = ""

        try {

            val url = withContext(Dispatchers.IO) {
                entries[currentIndex].load()
            }

            entries[currentIndex].record?.let {
                WatchStore(context).addRecent(it)
            }

            SharedPlayer.lastUrl = url
            // Quality chosen in the browser's stream list (or automatic) for this video.
            SharedPlayer.applyQuality(player)
            player.setMediaItem(
                MediaItem.fromUri(url)
            )

            player.prepare()
            SharedPlayer.currentKey = key
            SharedPlayer.hasMedia = true

            if (
                currentIndex == request.startIndex &&
                request.startPositionMs > 0L
            ) {
                player.seekTo(request.startPositionMs)
            }

            player.playWhenReady = true

        } catch (e: Exception) {

            error = e.message ?: "Could not start this item"
        }

        loading = false
    }

    // Live info card: load the guide for the channel on screen while the card is open.
    LaunchedEffect(showInfo, currentIndex) {
        if (!showInfo) return@LaunchedEffect
        guideBusy = true
        guideNow = null
        guideNow = try {
            entries.getOrNull(currentIndex)?.guide?.invoke()
        } catch (e: Exception) {
            null
        }
        guideBusy = false
    }

    // Sleep timer: pause when the time is up. Changing the timer restarts this effect.
    LaunchedEffect(sleepEndsAt) {
        if (sleepEndsAt <= 0L) return@LaunchedEffect
        while (System.currentTimeMillis() < sleepEndsAt) {
            delay(1_000)
        }
        player.playWhenReady = false
        sleepEndsAt = 0L
        sleepMinutes = 0
    }

    // Poll playback position.
    LaunchedEffect(player) {

        while (true) {

            if (!dragging) {

                position = player.currentPosition

                duration = player.duration.coerceAtLeast(0L)
            }

            delay(500)
        }
    }

    // Auto-hide controls.
    LaunchedEffect(interaction, isPlaying, panel) {

        controlsVisible = true

        if (
            isPlaying &&
            panel == null &&
            ConnectionCompareState.open == null &&
            settings.autoHideControls
        ) {

            delay(4000)

            controlsVisible = false
        }
    }

    // Fullscreen management.
    val activity = remember(context) {
        context.findActivity()
    }

    LaunchedEffect(fullscreen) {
        applyFullscreen(activity, fullscreen)
    }

    DisposableEffect(Unit) {

        onDispose {
            applyFullscreen(activity, false)
        }
    }

    if (askDelete) {
        Dialog(
            onDismissRequest = { askDelete = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .width(460.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0B1220), RoundedCornerShape(16.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Delete the downloaded subtitle?", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${subSession.size} subtitle file(s) were saved in the app's cache for this video. Delete them now, or keep them.",
                    color = Color(0xFFC7D2E0),
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton(onClick = {
                        subSession.forEach { runCatching { it.delete() } }
                        subSession = emptyList()
                        subFiles = emptyList()
                        currentSubFile = null
                        SubtitleMemory.clear(videoKey)
                        askDelete = false
                        stopForExit()
                        onClose()
                    }) {
                        Text("Delete", fontSize = 13.sp)
                    }
                    TvOutlinedButton(onClick = {
                        askDelete = false
                        stopForExit()
                        onClose()
                    }) {
                        Text("Keep", fontSize = 13.sp)
                    }
                }
            }
        }
    }

    BackHandler {

        when {

            fullscreen -> fullscreen = false

            panel != null -> panel = null

            else -> requestExit()
        }
    }

    fun bump() {
        interaction++
    }

    fun goPrevious() {

        if (player.currentPosition > 3000L) {

            player.seekTo(0L)

        } else if (currentIndex > 0) {

            currentIndex--
        }
    }

    fun goNext() {

        if (currentIndex < entries.size - 1) {
            currentIndex++
        }
    }

    val displayPosition =
        if (dragging) {
            (dragFraction * duration).toLong()
        } else {
            position
        }

    val sliderValue = when {

        dragging -> dragFraction

        duration > 0L ->
            (position.toFloat() / duration.toFloat())
                .coerceIn(0f, 1f)

        else -> 0f
    }

    val currentTitle =
        entries.getOrNull(currentIndex)?.title ?: ""

    // The top title: a movie shows its title and playlist; a series adds the episode; live TV shows the channel,
    // its category and the playlist.
    val playlistName = remember(request) {
        val accounts = PortalStorage(context).getPortals()
        (accounts.firstOrNull { it.id == PlaylistNav.accountId } ?: accounts.firstOrNull { it.isActive })?.name.orEmpty()
    }
    val nowEntry = entries.getOrNull(currentIndex)
    val nowIsLive = nowEntry?.record?.kind == "live"
    val nowEpisode = nowEntry?.record?.episode
    val topTitle = when {
        nowIsLive -> listOf(currentTitle, nowEntry?.group.orEmpty(), playlistName)
        nowEpisode != null -> listOf(
            currentTitle.substringBeforeLast(" E").ifBlank { currentTitle },
            nowEntry?.record?.season.orEmpty(),
            "Episode $nowEpisode",
            playlistName
        )
        else -> listOf(currentTitle, playlistName)
    }.filter { it.isNotBlank() }.joinToString("  ·  ")

    val playFocus = remember {
        FocusRequester()
    }

    // A comparison stays open until Back closes it: it is cleared only when the player is left.
    DisposableEffect(Unit) {
        onDispose { ConnectionCompareState.open = null }
    }

    LaunchedEffect(controlsVisible) {

        if (controlsVisible) {
            runCatching {
                playFocus.requestFocus()
            }
        }
    }

    val isEpisodes = entries.any {
        it.record?.kind == "series"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->

                // While the stream-unavailable card is showing, leave the remote keys to its buttons.
                if (error.isNotEmpty() || showInfo) return@onPreviewKeyEvent false

                // FIX: Use native Android KeyEvent action.
                if (
                    event.nativeKeyEvent.action !=
                    AndroidKeyEvent.ACTION_DOWN
                ) {
                    return@onPreviewKeyEvent false
                }

                val wasHidden = !controlsVisible

                bump()

                when (event.key) {

                    Key.MediaPlayPause,
                    Key.MediaPlay,
                    Key.MediaPause -> {

                        player.playWhenReady =
                            !player.playWhenReady

                        true
                    }

                    Key.DirectionCenter,
                    Key.Enter -> {

                        if (wasHidden) {

                            player.playWhenReady =
                                !player.playWhenReady

                            true

                        } else {

                            false
                        }
                    }

                    else -> false
                }
            }
    ) {

        AndroidView(

            factory = { ctx ->

                PlayerView(ctx).apply {

                    useController = false

                    this.player = player
                }
            },

            update = { view ->
                view.player = player
                val option = aspectOptions[aspectMode.coerceIn(0, aspectOptions.lastIndex)]
                view.resizeMode = option.resize
                view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                    ?.setAspectRatio(option.ratio)
            },

            modifier = Modifier.fillMaxSize()
        )

        // Video touch area.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable {

                    if (controlsVisible) {

                        controlsVisible = false

                    } else {

                        bump()
                    }
                }
        )

        Box(modifier = Modifier.fillMaxSize()) {
        if (controlsVisible) {

            // TOP BAR.
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .alpha(if (ConnectionCompareState.open != null) 0.12f else 1f)
                    .background(Color(0xAA000000))
                    .padding(10.dp),

                verticalAlignment = Alignment.CenterVertically,

                horizontalArrangement =
                    Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    topTitle,
                    color = PWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )

                PlayerClock()

                PlayerCircle(
                    symbol = "CC",
                    onClick = {

                        bump()

                        panel =
                            if (panel == PlayerPanel.SUBTITLES)
                                null
                            else
                                PlayerPanel.SUBTITLES
                    }
                )

                // A star to add the live channel to the favourite channels, or remove it.
                if (entries.getOrNull(currentIndex)?.record?.kind == "live") {
                    val liveRecord = entries.getOrNull(currentIndex)?.record
                    val liveFav = favTick >= 0 && liveRecord != null && WatchStore(context).isFavourite(liveRecord.id)
                    PlayerCircle(
                        symbol = if (liveFav) "\u2605" else "\u2606",
                        onClick = {
                            bump()
                            liveRecord?.let {
                                WatchStore(context).toggleFavourite(it.copy(accountId = PlaylistNav.accountId ?: activeAccountId(context)))
                            }
                            favTick++
                        }
                    )
                }

            }

            // BOTTOM CONTROLS.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(
                        horizontal = 12.dp,
                        vertical = 8.dp
                    )
            ) {

                // STREAM DETAILS, to the left of the timeline. The end time sits on the right.
                val infoEntry = entries.getOrNull(currentIndex)
                val infoRaw = infoEntry?.title.orEmpty()
                val infoLive = infoEntry?.record?.kind == "live"
                val infoEpisode = Regex(" E(\\d+)$").find(infoRaw)?.groupValues?.get(1)
                val infoShow = if (infoLive) "" else if (infoEpisode != null) infoRaw.substringBeforeLast(" E") else infoRaw
                val infoSource = if (infoLive) infoRaw else infoEntry?.group.orEmpty()
                val infoYear = Regex("\\((\\d{4})\\)").find(infoRaw)?.groupValues?.get(1).orEmpty()
                val infoCountry = Regex("[\\[|]\\s*([A-Z]{2})\\s*[\\]|]").find(infoRaw)?.groupValues?.get(1).orEmpty()
                val infoEpisodeTag = infoEpisode?.let { "E$it" }.orEmpty()
                val infoLine1 = listOf(infoSource, infoShow, infoYear, infoCountry, infoEpisodeTag)
                    .filter { it.isNotBlank() }
                    .joinToString("  \u00B7  ")
                val infoLine2 = infoEpisode?.let { "Episode $it" } ?: ""

                val videoFormat = player.videoFormat
                val audioFormat = player.audioFormat
                val videoHeight = videoFormat?.height?.takeIf { it > 0 } ?: 0
                val infoPills = listOfNotNull(
                    when {
                        videoHeight >= 2160 -> "4K"
                        videoHeight >= 720 -> "HD"
                        videoFormat != null -> "SD"
                        else -> null
                    },
                    videoFormat?.sampleMimeType?.let { mime ->
                        when {
                            mime.contains("avc") -> "H.264"
                            mime.contains("hevc") -> "H.265"
                            else -> null
                        }
                    },
                    videoFormat?.frameRate?.takeIf { it > 0f }?.let { "${it.roundToInt()} FPS" },
                    audioFormat?.channelCount?.takeIf { it > 0 }?.let { channels ->
                        when (channels) {
                            6 -> "5.1"
                            2 -> "2.0"
                            1 -> "1.0"
                            else -> "${channels}CH"
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StreamDetails(line1 = infoLine1, line2 = infoLine2, pills = infoPills) {
                        StreamHealthDetails()
                    }

                    if (duration > 0L) {
                        Text(
                            "Ends at ${formatClock(System.currentTimeMillis() + (duration - displayPosition).coerceAtLeast(0L))}",
                            color = PWhite,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))

                // SEEK ROW.
                Row(
                    modifier = Modifier
                        .focusable()
                        .onKeyEvent { event ->

                            // FIX: Use native Android KeyEvent action.
                            if (
                                event.nativeKeyEvent.action !=
                                AndroidKeyEvent.ACTION_DOWN ||
                                duration <= 0L
                            ) {
                                false

                            } else {

                                when (event.key) {

                                    Key.DirectionLeft -> {

                                        bump()

                                        player.seekTo(
                                            (
                                                    player.currentPosition -
                                                            10_000L
                                                    ).coerceAtLeast(0L)
                                        )

                                        true
                                    }

                                    Key.DirectionRight -> {

                                        bump()

                                        player.seekTo(
                                            (
                                                    player.currentPosition +
                                                            10_000L
                                                    ).coerceAtMost(duration)
                                        )

                                        true
                                    }

                                    else -> false
                                }
                            }
                        },

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        formatTime(displayPosition),
                        color = PWhite,
                        fontSize = 12.sp,
                        modifier = Modifier.alpha(if (showInfo) 0.2f else 1f)
                    )

                    Slider(
                        value = sliderValue,

                        onValueChange = {

                            bump()

                            dragging = true

                            dragFraction = it
                        },

                        onValueChangeFinished = {

                            if (duration > 0L) {

                                player.seekTo(
                                    (dragFraction * duration).toLong()
                                )
                            }

                            dragging = false
                        },

                        enabled = duration > 0L,

                        colors = SliderDefaults.colors(
                            thumbColor = PFloatBlue,
                            activeTrackColor = PFloatBlue,
                            inactiveTrackColor = Color(0x66FFFFFF)
                        ),

                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .alpha(if (showInfo) 0.2f else 1f)
                    )

                    Text(
                        if (duration > 0L)
                            formatTime(duration)
                        else
                            "LIVE",

                        color =
                            if (duration > 0L) PWhite else PErr,
                        modifier = Modifier.alpha(if (showInfo) 0.2f else 1f),

                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(4.dp))

                // TRANSPORT CONTROLS.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (ConnectionCompareState.open != null) 0.12f else 1f),

                    horizontalArrangement =
                        Arrangement.Center,

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    if (currentIndex > 0) {
                        PlayerCircle(
                            symbol = "\u23EE",
                            onClick = {
                                bump()
                                goPrevious()
                            }
                        )

                        Spacer(Modifier.width(14.dp))
                    }

                    PlayerCircle(
                        symbol = "\u25C0\u25C0",
                        onClick = {
                            bump()
                            player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                        }
                    )

                    Spacer(Modifier.width(14.dp))

                    PlayerCircle(
                        symbol = if (isPlaying) "\u275A\u275A" else "\u25B6",
                        modifier = Modifier.focusRequester(playFocus),
                        primary = true,
                        onClick = {
                            bump()
                            player.playWhenReady = !player.playWhenReady
                        }
                    )

                    Spacer(Modifier.width(14.dp))

                    PlayerCircle(
                        symbol = "\u25B6\u25B6",
                        onClick = {
                            bump()
                            val limit = if (duration > 0L) duration else Long.MAX_VALUE
                            player.seekTo((player.currentPosition + 10_000L).coerceAtMost(limit))
                        }
                    )

                    Spacer(Modifier.width(14.dp))

                    PlayerCircle(
                        symbol = "\u266B",
                        onClick = {
                            bump()
                            panel = if (panel == PlayerPanel.AUDIO) null else PlayerPanel.AUDIO
                        }
                    )

                    Spacer(Modifier.width(12.dp))

                    if (currentIndex < entries.size - 1) {
                        PlayerCircle(
                            symbol = "\u23ED",
                            onClick = {
                                bump()
                                goNext()
                            }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // OPTIONS.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerCircle(
                        symbol = "\u2630",
                        onClick = {
                            bump()
                            panel = if (panel == PlayerPanel.PLAYLIST) null else PlayerPanel.PLAYLIST
                        }
                    )

                    PlayerCircle(
                        symbol = "\u263E",
                        onClick = {
                            bump()
                            panel = if (panel == PlayerPanel.SLEEP) null else PlayerPanel.SLEEP
                        }
                    )

                    // The "i" sits to the left of the full screen button, for live channels only.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // The aspect ratio button, left of HD, for every stream.
                        PlayerCircle(
                            symbol = "16:9",
                            onClick = {
                                bump()
                                panel = if (panel == PlayerPanel.ASPECT) null else PlayerPanel.ASPECT
                            }
                        )
                        // The quality button is for every stream: live channels, movies and series.
                        run {
                            PlayerCircle(
                                symbol = "HD",
                                onClick = {
                                    bump()
                                    panel = if (panel == PlayerPanel.QUALITY) null else PlayerPanel.QUALITY
                                }
                            )
                        }
                        if (entries.getOrNull(currentIndex)?.record?.kind == "live") {
                            PlayerCircle(
                                symbol = "i",
                                onClick = {
                                    bump()
                                    showInfo = !showInfo
                                }
                            )
                        }
                        PlayerCircle(
                            symbol = if (fullscreen) "\u2715" else "\u26F6",
                            onClick = {
                                bump()
                                // A live channel leaves full screen back to the preview, which keeps playing it.
                                val liveNowButton = entries.getOrNull(currentIndex)?.record?.kind == "live"
                                if (liveNowButton && fullscreen) requestExit() else fullscreen = !fullscreen
                            }
                        )
                    }
                }
            }
        }
        }
        // The subtitle line for the current moment, drawn over the video. It follows the playback position
        // and the Earlier and Later offset, without reloading the video.
        var overlayLine by remember(request) { mutableStateOf("") }
        var overlayHidden by remember(request) { mutableStateOf(true) }
        LaunchedEffect(overlayCues, subOffsetMs) {
            while (true) {
                val position = player.currentPosition - subOffsetMs
                overlayLine = overlayCues.firstOrNull { position >= it.startMs && position < it.endMs }?.text.orEmpty()
                overlayHidden = !player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                delay(150)
            }
        }
        if (overlayCues.isNotEmpty() && overlayLine.isNotEmpty() && !overlayHidden) {
            Text(
                overlayLine,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible) 130.dp else 48.dp, start = 40.dp, end = 40.dp)
                    .background(Color(0xB3000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }


        // Subtitle search: find, download and apply an SRT file to this video, then sync its timing.
        if (subSearchOpen) {
            BackHandler { subSearchOpen = false }

            Dialog(
                onDismissRequest = { subSearchOpen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
            Box(modifier = Modifier.fillMaxSize()) {
            SubtitleSearchCard(
                query = subQuery,
                onQuery = { subQuery = it },
                results = subResults,
                status = subStatus,
                busy = subBusy,
                offsetMs = subOffsetMs,
                canSync = subOriginal.isNotEmpty(),
                apiKey = subKey,
                onApiKey = { subKey = it },
                onSaveKey = {
                    SubtitleService.saveKey(context, subKey)
                    subStatus = if (subKey.isBlank()) "Type your key first." else "Key saved on this device. Press Search."
                },
                onSearch = {
                    val record = entries.getOrNull(currentIndex)?.record
                    subBusy = true
                    subStatus = "Searching…"
                    subResults = emptyList()
                    playerScope.launch {
                        try {
                            subResults = SubtitleService.search(
                                subQuery.trim(),
                                seasonNumber(record?.season.orEmpty()),
                                record?.episode,
                                subKey
                            )
                            subStatus = if (subResults.isEmpty()) "No subtitles found." else "Choose a subtitle."
                        } catch (e: Exception) {
                            subStatus = e.message ?: "Search failed."
                        }
                        subBusy = false
                    }
                },
                onPick = { result ->
                    subBusy = true
                    subStatus = "Downloading…"
                    playerScope.launch {
                        try {
                            val files = SubtitleService.download(
                                result.fileId,
                                File(context.cacheDir, "sub_${result.fileId}.srt"),
                                subKey
                            )
                            subSession = subSession + files
                            if (files.size == 1) {
                                applyDownloaded(files.first())
                                subSearchOpen = false
                            } else {
                                // A ZIP with several subtitles: list them in the CC list for the user to choose.
                                subFiles = files
                                subSearchOpen = false
                                panel = PlayerPanel.SUBTITLES
                            }
                        } catch (e: Exception) {
                            subStatus = e.message ?: "Download failed."
                        }
                        subBusy = false
                    }
                },
                onSync = { deltaMs ->
                    subOffsetMs += deltaMs
                    subStatus = "Timing: ${"%+.1f".format(subOffsetMs / 1000.0)} s"
                },
                onClose = { subSearchOpen = false },
                onImport = { importLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            )
            }
            }
        }

        // Back closes the connection comparison first, bringing the controls back.
        BackHandler(enabled = ConnectionCompareState.open != null) { ConnectionCompareState.open = null }

        // Live info card: NOW and NEXT over the controls. Back closes the card first.
        if (showInfo) {
            BackHandler { showInfo = false }
            LiveInfoCard(
                now = guideNow?.now,
                next = guideNow?.next,
                later = guideNow?.later ?: emptyList(),
                loading = guideBusy,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            )
        }

        // SIDE PANELS.
        panel?.let { open ->

            Box(
                modifier = Modifier
                    .align(if (open == PlayerPanel.PLAYLIST) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight(0.75f)
                    .width(260.dp)
                    .background(PPanel)
                    .padding(12.dp)
            ) {

                when (open) {

                    PlayerPanel.SUBTITLES -> {

                        val options = trackOptions(
                            tracks,
                            C.TRACK_TYPE_TEXT
                        )

                        val rows = buildList {

                            add(
                                PanelRow(
                                    label = "Off",
                                    selected =
                                        options.none { it.selected }
                                ) {
                                    overlayCues = emptyList()

                                    selectOption(
                                        player,
                                        C.TRACK_TYPE_TEXT,
                                        null
                                    )

                                    panel = null
                                }
                            )

                            subFiles.forEach { file ->
                                add(
                                    PanelRow(
                                        label = "Downloaded: ${file.name}",
                                        selected = currentSubFile == file
                                    ) {
                                        applyDownloaded(file)
                                        panel = null
                                    }
                                )
                            }

                            add(
                                PanelRow(
                                    label = "Search subtitles",
                                    selected = false
                                ) {
                                    subQuery = subtitleQueryFor(entries.getOrNull(currentIndex))
                                    subStatus = ""
                                    subSearchOpen = true
                                    panel = null
                                }
                            )

                            options.forEach { opt ->

                                add(
                                    PanelRow(
                                        opt.label,
                                        opt.selected
                                    ) {

                                        selectOption(
                                            player,
                                            C.TRACK_TYPE_TEXT,
                                            opt
                                        )

                                        panel = null
                                    }
                                )
                            }
                        }

                        PanelList(
                            title = "Subtitles",
                            rows = rows,

                            emptyText =
                                "This stream has no subtitle tracks.",

                            onClose = {
                                panel = null
                            }
                        )
                    }

                    PlayerPanel.AUDIO -> {

                        val options = trackOptions(
                            tracks,
                            C.TRACK_TYPE_AUDIO
                        )

                        val rows = options.map { opt ->

                            PanelRow(
                                opt.label,
                                opt.selected
                            ) {

                                selectOption(
                                    player,
                                    C.TRACK_TYPE_AUDIO,
                                    opt
                                )

                                panel = null
                            }
                        }

                        PanelList(
                            title = "Audio tracks",
                            rows = rows,

                            emptyText =
                                "This stream has only one audio track.",

                            onClose = {
                                panel = null
                            }
                        )
                    }

                    PlayerPanel.ASPECT -> {
                        PanelList(
                            title = "Aspect ratio",
                            rows = aspectOptions.mapIndexed { index, option ->
                                PanelRow(label = option.label, selected = aspectMode == index) {
                                    aspectMode = index
                                    panel = null
                                }
                            },
                            emptyText = "",
                            onClose = { panel = null }
                        )
                    }

                    PlayerPanel.QUALITY -> {
                        // The qualities this stream offers. A single-quality stream shows only Auto.
                        val options = player.currentTracks.groups
                            .filter { it.type == C.TRACK_TYPE_VIDEO }
                            .flatMap { group ->
                                (0 until group.length).map { index ->
                                    Triple(group, index, group.getTrackFormat(index).height)
                                }
                            }
                            .filter { it.third > 0 }
                            .distinctBy { it.third }
                            .sortedByDescending { it.third }
                        PanelList(
                            title = "Quality",
                            rows = listOf(
                                PanelRow(label = "Auto", selected = pickedHeight == 0) {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .clearVideoSizeConstraints()
                                        .setMinVideoSize(0, 0)
                                        .build()
                                    pickedHeight = 0
                                    panel = null
                                }
                            ) + options.map { (group, index, height) ->
                                PanelRow(label = "${height}p", selected = pickedHeight == height) {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
                                        .build()
                                    pickedHeight = height
                                    panel = null
                                }
                            },
                            emptyText = "",
                            onClose = { panel = null }
                        )
                    }

                    PlayerPanel.SLEEP -> {
                        val options = listOf(0, 15, 30, 60)
                        PanelList(
                            title = "Sleep timer",
                            rows = options.map { minutes ->
                                val now = System.currentTimeMillis()
                                val label = if (minutes == 0) {
                                    "Off"
                                } else {
                                    val until = java.text.DateFormat
                                        .getTimeInstance(java.text.DateFormat.SHORT)
                                        .format(java.util.Date(now + minutes * 60_000L))
                                    "$minutes minutes · pauses at $until"
                                }
                                PanelRow(
                                    label = label,
                                    selected = sleepMinutes == minutes,
                                    onClick = {
                                        sleepMinutes = minutes
                                        sleepEndsAt = if (minutes == 0) 0L else now + minutes * 60_000L
                                        panel = null
                                    }
                                )
                            },
                            emptyText = "",
                            onClose = { panel = null }
                        )
                    }

                    PlayerPanel.PLAYLIST -> {
                        PlaylistGroupPanel(
                            entries = entries,
                            currentIndex = currentIndex,
                            onPick = { picked ->
                                currentIndex = picked
                                panel = null
                            },
                            onClose = { panel = null }
                        )
                    }
                }
            }
        }

        // LOADING INDICATOR.
        if (loading || buffering) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = PAccent)
                if (MagnetEngine.status.isNotBlank()) {
                    Text(
                        text = MagnetEngine.status,
                        color = Color.White,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Magnet streams: reconnecting at the same place, or the message to try another magnet.
        LaunchedEffect(reconnectTick) {
            if (reconnecting && reconnectTick > 0) {
                delay(2_000L * magnetAttempts)
                val url = SharedPlayer.lastUrl
                if (url.isNotBlank()) {
                    player.setMediaItem(MediaItem.fromUri(url))
                    player.prepare()
                    if (resumeAt > 0L) player.seekTo(resumeAt)
                    player.playWhenReady = true
                }
            }
        }
        if (reconnecting || magnetFailed) {
            val retry: () -> Unit = {
                magnetFailed = false
                magnetAttempts = 0
                reconnecting = true
                reconnectTick++
            }
            StreamUnavailableCard(
                details = "",
                headline = if (magnetFailed) "CAN'T REACH THIS MAGNET" else "RECONNECTING",
                body = if (magnetFailed) {
                    "No peers are sending data for this magnet. Try a different magnet, then Retry."
                } else {
                    "Attempt $magnetAttempts of 3. Reconnecting at ${formatTime(resumeAt)}."
                },
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                onRetry = if (magnetFailed) retry else null,
                onExit = if (magnetFailed) onClose else null
            )
        }
        // PLAYBACK ERROR.
        if (error.isNotEmpty()) {

            // Live channels get two choices: exit, or switch to the next channel in this group.
            val failedLive = entries.getOrNull(currentIndex)?.record?.kind == "live"
            val switchToNext: () -> Unit = {
                error = ""
                currentIndex = if (currentIndex < lastIndex) currentIndex + 1 else 0
            }
            StreamUnavailableCard(
                details = error,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                onExit = if (failedLive) onClose else null,
                onSwitch = if (failedLive && entries.size > 1) switchToNext else null
            )
        }
    }
}

@Composable
private fun PanelList(
    title: String,
    rows: List<PanelRow>,
    emptyText: String,
    onClose: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {

    Column(
        modifier = Modifier.fillMaxSize()
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),

            verticalAlignment =
                Alignment.CenterVertically,

            horizontalArrangement =
                Arrangement.SpaceBetween
        ) {

            Text(
                title,
                color = PWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )

            TvOutlinedButton(
                onClick = onClose
            ) {
                Text("<", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (rows.isEmpty()) {

            Text(
                emptyText,
                color = PMuted,
                fontSize = 13.sp
            )

        } else {

            LazyColumn(
                state = listState,

                verticalArrangement =
                    Arrangement.spacedBy(4.dp)
            ) {

                items(rows) { row ->

                    // Focus shows as a green outline, so the remote's position is visible.
                    var focused by remember { mutableStateOf(false) }

                    Text(
                        row.label,

                        color =
                            if (row.selected)
                                PAccent
                            else
                                PWhite,

                        fontWeight =
                            if (row.selected)
                                FontWeight.Bold
                            else
                                FontWeight.Normal,

                        fontSize = 14.sp,

                        maxLines = 2,

                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (focused) 3.dp else 0.dp,
                                color = if (focused) Color(0xFF10B981) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .background(
                                if (row.selected)
                                    PSel
                                else
                                    Color.Transparent
                            )
                            .clickable(
                                onClick = row.onClick
                            )
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

/** Clock time for the player's top bar. Refreshes every 15 seconds. */
@Composable
private fun PlayerClock() {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }
    val text = remember(now) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(now))
    }
    Text(
        text,
        color = PWhite,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

/** The playlist list on the left: each group collapses or expands, and tapping an item plays it. */
@Composable
private fun PlaylistGroupPanel(
    entries: List<PlaylistEntry>,
    currentIndex: Int,
    onPick: (Int) -> Unit,
    onClose: () -> Unit
) {
    fun groupOf(entry: PlaylistEntry): String = entry.group.ifBlank { "Playlist" }

    val groups = remember(entries) { entries.map { groupOf(it) }.distinct() }
    val currentFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var expanded by remember(entries) {
        mutableStateOf(entries.getOrNull(currentIndex)?.let { setOf(groupOf(it)) } ?: emptySet())
    }

    // Open on the channel being played: scroll the list to it, then give it the focus ring.
    LaunchedEffect(entries) {
        delay(200)
        var position = 0
        var target = -1
        for (group in groups) {
            position++ // the group heading
            if (group in expanded) {
                entries.withIndex().filter { groupOf(it.value) == group }.forEach { (index, _) ->
                    if (index == currentIndex) target = position
                    position++
                }
            }
        }
        if (target >= 0) listState.scrollToItem(target)
        repeat(20) {
            if (runCatching { currentFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Playlist (${entries.size})",
                color = PWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            TvOutlinedButton(onClick = onClose) {
                Text("<", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (entries.isEmpty()) {
            Text("Nothing in the playlist.", color = PMuted, fontSize = 13.sp)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                groups.forEach { group ->
                    val members = entries.withIndex().filter { groupOf(it.value) == group }
                    val isOpen = group in expanded

                    item(key = "group-$group") {
                        Text(
                            (if (isOpen) "\u25BE  " else "\u25B8  ") + group + "  (" + members.size + ")",
                            color = if (isOpen) PAccent else PWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expanded = if (isOpen) expanded - group else expanded + group
                                }
                                .padding(10.dp)
                        )
                    }

                    if (isOpen) {
                        members.forEach { (index, entry) ->
                            item(key = "entry-$index") {
                                val rowSource = remember { MutableInteractionSource() }
                                val rowFocused by rowSource.collectIsFocusedAsState()
                                val isCurrent = index == currentIndex
                                val rowShape = RoundedCornerShape(10.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (isCurrent) Modifier.focusRequester(currentFocus) else Modifier)
                                        .padding(start = 18.dp)
                                        .clip(rowShape)
                                        .background(
                                            if (isCurrent || rowFocused) Color(0x3310B981) else Color.Transparent,
                                            rowShape
                                        )
                                        .border(
                                            width = if (rowFocused || isCurrent) 3.dp else 0.dp,
                                            color = if (rowFocused || isCurrent) PRing else Color.Transparent,
                                            shape = rowShape
                                        )
                                        .clickable(interactionSource = rowSource, indication = null) { onPick(index) }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // The round emerald marker: filled where the cursor is or the channel is playing.
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isCurrent || rowFocused) PRing else Color(0x55FFFFFF),
                                                CircleShape
                                            )
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        entry.title,
                                        color = PWhite,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val PFloatBlue = Color(0xFF3B82F6)
private val PRing get() = AppTheme.focus

/** A clock time such as 12:55 AM. */
private fun formatClock(ms: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))

/** A round, translucent control with an emerald ring when the remote's cursor is on it. */
@Composable
private fun PlayerCircle(
    symbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val size = if (primary) 64.dp else 52.dp

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (primary) Color(0x88000000) else Color(0x55000000), CircleShape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) PRing else Color(0x55FFFFFF),
                shape = CircleShape
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = PWhite, fontSize = if (primary) 20.sp else 16.sp, fontWeight = FontWeight.Bold)
    }
}

/** The stream details to the left of the timeline: source, title, and the format pills. */
@Composable
private fun StreamDetails(line1: String, line2: String, pills: List<String>, extra: @Composable () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (line1.isNotBlank()) {
            Text(
                line1,
                color = Color(0xFFD0D6E2),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // The Wi-Fi, Server and Stream pills sit where the bold line was, above the buffer details.
        ConnectionRow(modifier = Modifier.padding(vertical = 6.dp))
        extra()
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pills.forEach { pill ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(Color(0x99303640))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        pill.uppercase(),
                        color = Color(0xFFE5E7EB),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** NOW and NEXT for a live channel, with synopses. The card scrolls with the remote's up and down keys. */
@Composable
private fun LiveInfoCard(
    now: PreviewProgramme?,
    next: PreviewProgramme?,
    later: List<PreviewProgramme> = emptyList(),
    loading: Boolean,
    modifier: Modifier = Modifier
) {
    val timeFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
    val ink = Color.White           // titles and times
    val dim = Color.White           // synopses and labels
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { focus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    Column(
        modifier = modifier
            .width(360.dp)
            .heightIn(max = 340.dp)
            .border(1.dp, Color(0x99C79100), RoundedCornerShape(14.dp))
            .padding(14.dp)
            .verticalScroll(scroll)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> {
                        scope.launch { scroll.animateScrollBy(140f) }
                        true
                    }
                    Key.DirectionUp -> {
                        scope.launch { scroll.animateScrollBy(-140f) }
                        true
                    }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when {
            loading -> Text("Loading the guide…", color = ink, fontSize = 24.sp)

            now == null && next == null && later.isEmpty() -> Text(
                "Programme information isn't available for this channel.",
                color = ink,
                fontSize = 24.sp
            )

            else -> {
                if (now != null) {
                    Text("NOW", color = dim, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(now.title, color = ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    if (now.startSec > 0L && now.endSec > now.startSec) {
                        Text(
                            "${timeFormat.format(java.util.Date(now.startSec * 1000))} – " +
                                timeFormat.format(java.util.Date(now.endSec * 1000)),
                            color = dim,
                            fontSize = 22.sp
                        )
                    }
                    if (now.description.isNotBlank()) {
                        Text(now.description, color = dim, fontSize = 22.sp, lineHeight = 30.sp)
                    }
                }
                if (next != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("NEXT", color = dim, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(next.title, color = ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    if (next.startSec > 0L) {
                        Text(
                            "Starts ${timeFormat.format(java.util.Date(next.startSec * 1000))}",
                            color = dim,
                            fontSize = 22.sp
                        )
                    }
                    if (next.description.isNotBlank()) {
                        Text(next.description, color = dim, fontSize = 22.sp, lineHeight = 30.sp)
                    }
                }

                // LATER: only the start time and the title.
                if (later.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("LATER", color = dim, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    later.forEach { programme ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                if (programme.startSec > 0L) {
                                    timeFormat.format(java.util.Date(programme.startSec * 1000))
                                } else {
                                    ""
                                },
                                color = dim,
                                fontSize = 22.sp
                            )
                            Text(programme.title, color = ink, fontSize = 24.sp)
                        }
                    }
                }
            }
        }
    }
}

/** The subtitle search card: a search box, the results, and the timing controls. */
@Composable
private fun SubtitleSearchCard(
    query: String,
    onQuery: (String) -> Unit,
    results: List<SubtitleService.Result>,
    status: String,
    busy: Boolean,
    offsetMs: Long,
    canSync: Boolean,
    apiKey: String,
    onApiKey: (String) -> Unit,
    onSaveKey: () -> Unit,
    onSearch: () -> Unit,
    onPick: (SubtitleService.Result) -> Unit,
    onSync: (Long) -> Unit,
    onClose: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emerald = Color(0xFF10B981)
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { closeFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
    // A search or download disables the buttons it uses. Focus moves to Close at once, so the remote
    // always has something selected while the request runs (it can take a while on a busy connection).
    LaunchedEffect(busy) {
        runCatching { closeFocus.requestFocus() }
    }
    Column(
        modifier = modifier
            .width(420.dp)
            .heightIn(max = 400.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xE60B1220), RoundedCornerShape(16.dp))
            .border(1.dp, emerald.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("SEARCH SUBTITLES", color = emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKey,
            singleLine = true,
            label = { Text("OpenSubtitles API key", fontSize = 12.sp) },
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            modifier = Modifier.fillMaxWidth()
        )
        TvButton(onClick = onSaveKey) {
            Text("Save key", fontSize = 12.sp)
        }
        if (apiKey.isBlank()) {
            Text("Create a free key at opensubtitles.com and type it here, then press Save key.", color = Color.White, fontSize = 10.sp)
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            label = { Text("Title, season and episode", fontSize = 12.sp) },
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvButton(onClick = onSearch, enabled = !busy && query.isNotBlank()) {
                Text(if (busy) "Searching…" else "Search", fontSize = 12.sp)
            }
            TvOutlinedButton(onClick = onClose, modifier = Modifier.focusRequester(closeFocus)) {
                Text("Close", fontSize = 12.sp)
            }
            TvOutlinedButton(onClick = onImport) {
                Text("Import subtitle file", fontSize = 12.sp)
            }
        }

        if (status.isNotEmpty()) {
            Text(status, color = Color.White, fontSize = 12.sp)
        }

        results.forEach { result ->
            // When the remote is on this row, the name slides sideways so the whole name can be read.
            var rowFocused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { rowFocused = it.hasFocus },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${result.title}  ·  ${result.downloads} downloads",
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (rowFocused) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier)
                )
                SubtitleDownloadButton(enabled = !busy, onClick = { onPick(result) })
                // Download: saves the .srt and applies it to the video.
                TvButton(onClick = { onPick(result) }, enabled = !busy) {
                    DownloadTrayIcon(color = Color(0xFF080D18))
                }
            }
        }

        if (canSync) {
            Text(
                "SYNC  (${"%+.1f".format(offsetMs / 1000.0)} s)",
                color = emerald,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvOutlinedButton(onClick = { onSync(-500L) }) {
                    Text("Earlier 0.5 s", fontSize = 11.sp)
                }
                TvOutlinedButton(onClick = { onSync(500L) }) {
                    Text("Later 0.5 s", fontSize = 11.sp)
                }
            }
        }
    }
}

/** A tray with a downward arrow: the download symbol. Drawn here, so no icon library is needed. */
@Composable
private fun DownloadTrayIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val line = w * 0.09f
        drawLine(color, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.62f), strokeWidth = line, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.3f, h * 0.42f), Offset(w * 0.5f, h * 0.62f), strokeWidth = line, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.7f, h * 0.42f), Offset(w * 0.5f, h * 0.62f), strokeWidth = line, cap = StrokeCap.Round)
        val tray = Path().apply {
            moveTo(w * 0.08f, h * 0.5f)
            lineTo(w * 0.08f, h * 0.92f)
            lineTo(w * 0.92f, h * 0.92f)
            lineTo(w * 0.92f, h * 0.5f)
        }
        drawPath(tray, color, style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The download button for a subtitle: a tray with an arrow pointing into it. Green outline when focused. */
@Composable
private fun SubtitleDownloadButton(enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val tint = if (enabled) Color(0xFF10B981) else Color(0xFF293B55)
    Box(
        modifier = Modifier
            .size(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(Color(0xFF111A2B), shape)
            .border(if (focused) 3.dp else 1.dp, if (focused) Color(0xFF10B981) else tint, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val line = w * 0.1f
            drawLine(tint, Offset(w * 0.5f, h * 0.1f), Offset(w * 0.5f, h * 0.62f), strokeWidth = line, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.28f, h * 0.44f), Offset(w * 0.5f, h * 0.66f), strokeWidth = line, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.72f, h * 0.44f), Offset(w * 0.5f, h * 0.66f), strokeWidth = line, cap = StrokeCap.Round)
            val tray = Path().apply {
                moveTo(w * 0.08f, h * 0.52f)
                lineTo(w * 0.08f, h * 0.9f)
                lineTo(w * 0.92f, h * 0.9f)
                lineTo(w * 0.92f, h * 0.52f)
            }
            drawPath(tray, tint, style = Stroke(width = line, cap = StrokeCap.Round))
        }
    }
}

/** One aspect option: how the picture fills the screen, and a fixed ratio when it has one (0 = the video's own ratio). */
private data class AspectOption(val label: String, val resize: Int, val ratio: Float)

private val aspectOptions = listOf(
    AspectOption("Auto", AspectRatioFrameLayout.RESIZE_MODE_FIT, 0f),
    AspectOption("16:9", AspectRatioFrameLayout.RESIZE_MODE_FIT, 16f / 9f),
    AspectOption("4:3", AspectRatioFrameLayout.RESIZE_MODE_FIT, 4f / 3f),
    AspectOption("Fill Screen", AspectRatioFrameLayout.RESIZE_MODE_FILL, 0f),
    AspectOption("Fit Screen", AspectRatioFrameLayout.RESIZE_MODE_FIT, 0f),
    AspectOption("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 0f),
    AspectOption("21:9", AspectRatioFrameLayout.RESIZE_MODE_FIT, 21f / 9f),
    AspectOption("Original", AspectRatioFrameLayout.RESIZE_MODE_FIT, 0f)
)
