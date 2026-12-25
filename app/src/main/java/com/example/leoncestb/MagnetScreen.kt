package com.example.leoncestb

import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.aspectRatio
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.height

private val MWhite = Color(0xFFF5F8FF)
private val MMuted = Color(0xFF8C9BB2)
private val MRed = Color(0xFFFF6B6B)
private val MPanelLight = Color(0xFF19253A)

/** Carries a magnet link that was tapped outside the app (browser, message) to the Magnet page. */
object MagnetRoute {
    var pendingMagnet: String? = null

    fun capture(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme.equals("magnet", ignoreCase = true)) pendingMagnet = data.toString()
    }
}

@Composable
fun MagnetScreen(onPlay: (PlaybackRequest) -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf(MagnetRoute.pendingMagnet ?: MagnetEngine.lastMagnet) }
    var info by remember { mutableStateOf(if (MagnetRoute.pendingMagnet == null) MagnetEngine.lastInfo else null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    // Seed and peer counts from the trackers, checked a moment after the link is typed or pasted.
    var health by remember { mutableStateOf<SwarmReport?>(null) }
    var healthChecking by remember { mutableStateOf(false) }

    LaunchedEffect(input) {
        health = null
        healthChecking = false
        val link = input.trim()
        if (!link.startsWith("magnet:", ignoreCase = true)) return@LaunchedEffect
        delay(900) // wait until typing pauses
        healthChecking = true
        health = TorrentHealth.check(link)
        healthChecking = false
    }

    // True while the files screen is open (shown after Find files completes).
    var showFiles by remember { mutableStateOf(false) }

    // The files screen covers the whole display: the app hides the side menu while this is true.
    val fullscreenNow = showFiles && info != null
    DisposableEffect(fullscreenNow) {
        MagnetFullscreen.active = fullscreenNow
        onDispose { MagnetFullscreen.active = false }
    }

    // Focus goes back to "View files" when the files screen closes.
    val viewFilesFocus = remember { FocusRequester() }
    LaunchedEffect(showFiles) {
        if (!showFiles && info != null) {
            repeat(10) {
                if (runCatching { viewFilesFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                delay(50)
            }
        }
    }

    val magnetScroll = rememberScrollState()


    // The built-in player does the playing. Its loading step starts the torrent and returns the local address.
    fun play(file: MagnetFile) {
        val link = MagnetEngine.lastMagnet
        MagnetProgress.setLastPlayed(appContext, link, file.path)
        val entry = PlaylistEntry(
            title = file.name,
            onWatched = { MagnetProgress.markWatched(appContext, link, file.path) }
        ) {
            MagnetEngine.startStream(appContext, file.index)
        }
        onPlay(PlaybackRequest(entries = listOf(entry), startIndex = 0, player = PlayerChoice.BUILT_IN))
    }

    fun find(link: String) {
        if (busy) return
        // Your own video link (http or https): play it directly in the built-in player. No torrent step.
        val direct = link.trim()
        if (direct.startsWith("http://", ignoreCase = true) || direct.startsWith("https://", ignoreCase = true)) {
            val name = direct.substringAfterLast('/').substringBefore('?').ifBlank { "Video" }
            val entry = PlaylistEntry(title = name) { direct }
            onPlay(PlaybackRequest(entries = listOf(entry), startIndex = 0, player = PlayerChoice.BUILT_IN))
            return
        }
        busy = true
        error = ""
        info = null
        showFiles = false
        scope.launch {
            try {
                val result = MagnetEngine.fetchInfo(appContext, link)
                info = result
                if (result.files.size == 1) {
                    play(result.files.first())
                } else {
                    showFiles = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not read this magnet link."
            } finally {
                busy = false
            }
        }
    }

    // A half-watched video that was kept: resume from where it stopped.
    fun resume(video: KeptVideo) {
        val entry = PlaylistEntry(title = video.title) {
            MagnetEngine.startKept(appContext)
        }
        onPlay(PlaybackRequest(entries = listOf(entry), startIndex = 0, startPositionMs = video.positionMs))
    }

    LaunchedEffect(Unit) {
        MagnetEngine.loadKept(appContext)
        // Back on this page with no player open: the last stream is over, so stop it and free the storage.
        // (Not while the delete-or-keep question is showing.)
        if (!PlaylistNav.playerOpen && MagnetEngine.closePrompt == null) {
            withContext(Dispatchers.IO) { MagnetEngine.endStream() }
        }

        val pending = MagnetRoute.pendingMagnet
        if (pending != null) {
            MagnetRoute.pendingMagnet = null
            input = pending
            find(pending)
        }
    }

    val filesFound = info
    if (showFiles && filesFound != null) {
        BackHandler {
            showFiles = false
            scope.launch { magnetScroll.animateScrollTo(0) }
        }
        MagnetFilesScreen(
            info = filesFound,
            link = MagnetEngine.lastMagnet,
            onBack = {
                showFiles = false
                scope.launch { magnetScroll.animateScrollTo(0) }
            },
            onPlayBuiltIn = { play(it) }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // The page shrinks above the on-screen keyboard, so the link being typed stays in view.
            .imePadding()
            .verticalScroll(magnetScroll)
            .drawWithContent { drawContent(); drawMagnetBar(magnetScroll.value, magnetScroll.maxValue) },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Paste a magnet link, or a direct link to your own video file (http or https). Links to your own files play in the built-in player.",
                color = MMuted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
        }

        var tmdbField by remember { mutableStateOf("") }
        LaunchedEffect(Unit) {
            MagnetList.load(appContext)
            TmdbKey.load(appContext)
        }
        if (TmdbKey.value.isBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = tmdbField,
                    onValueChange = { tmdbField = it },
                    singleLine = true,
                    label = { Text("TMDB API key (for posters)", fontSize = 12.sp) },
                    modifier = Modifier.weight(1f)
                )
                TvOutlinedButton(onClick = { TmdbKey.save(appContext, tmdbField); tmdbField = "" }, enabled = tmdbField.isNotBlank()) {
                    Text("Save key", fontSize = 12.sp)
                }
            }
        }
        LaunchedEffect(MagnetList.links, TmdbKey.value) {
            MagnetList.links.forEach { link ->
                val title = MagnetList.titleOf(link)
                if (TmdbKey.value.isNotBlank() && !MagnetPosters.posters.containsKey(link) && !title.startsWith("Magnet ")) {
                    val poster = withContext(Dispatchers.IO) {
                        runCatching { TmdbLookup.posterFor(TmdbKey.value, TmdbLookup.cleanTitle(title)) }.getOrNull()
                    }
                    if (poster != null) MagnetPosters.posters[link] = poster
                }
            }
        }
        val saved = MagnetEngine.kept
        if (saved != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MPanelLight)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("SAVED TO RESUME", color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    saved.title,
                    color = MWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvButton(onClick = { resume(saved) }, modifier = StayInDisplay) {
                        Text(
                            if (saved.positionMs > 0) "Resume from ${magnetClock(saved.positionMs)}" else "Resume",
                            fontSize = 12.sp
                        )
                    }
                    TvOutlinedButton(onClick = { MagnetEngine.deleteKept(appContext) }) {
                        Text("Delete saved", fontSize = 12.sp)
                    }
                }
            }
        }

        if (MagnetList.links.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MPanelLight)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("ADDED MAGNETS", color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                MagnetList.links.forEach { link ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RemoteThumb(
                            url = MagnetPosters.posters[link].orEmpty(),
                            fallback = MagnetList.titleOf(link),
                            modifier = Modifier.width(46.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(6.dp))
                        )
                        Text(
                            MagnetList.titleOf(link),
                            color = MWhite,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TvButton(onClick = { input = link; find(link) }, enabled = !busy) {
                            Text("Find files", fontSize = 12.sp)
                        }
                        TvOutlinedButton(onClick = { MagnetList.remove(appContext, link) }) {
                            Text("Remove", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        // The kept downloads on the device (the data storage they use), with a button to delete them all.
        val keptBytes = remember(MagnetEngine.kept, busy) { MagnetEngine.keptSize(appContext) }
        if (keptBytes > 0L) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MPanelLight)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "KEPT DOWNLOADS  ·  ${"%.0f".format(keptBytes / 1048576.0)} MB on this device",
                    color = MWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TvOutlinedButton(onClick = { MagnetEngine.deleteAllKept(appContext) }) {
                    Text("Delete all kept", fontSize = 12.sp)
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Magnet link", fontSize = 11.sp) },
            placeholder = { Text("magnet:?xt=urn:btih:…", fontSize = 11.sp) },
            textStyle = TextStyle(fontSize = 12.sp, color = MWhite),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MWhite,
                unfocusedTextColor = MWhite,
                cursorColor = AppTheme.accent,
                focusedLabelColor = AppTheme.accent,
                unfocusedLabelColor = MMuted,
                focusedPlaceholderColor = MMuted,
                unfocusedPlaceholderColor = MMuted
            ),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().then(StayInDisplay)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvOutlinedButton(modifier = StayInDisplay, onClick = {
                val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                if (!text.isNullOrBlank()) input = text.trim()
            }) {
                Text("Paste", color = Color.White, fontSize = 12.sp)
            }
            TvOutlinedButton(onClick = { MagnetList.add(appContext, input) }, enabled = input.trim().startsWith("magnet:", ignoreCase = true)) {
                Text("Add to list", color = Color.White, fontSize = 12.sp)
            }
            TvButton(
                onClick = { find(input) },
                enabled = !busy && input.isNotBlank()
            ) {
                Text(if (busy) "Working…" else "Find files", color = Color.White, fontSize = 12.sp)
            }
        }

        if (healthChecking || health != null) {
            SwarmLine(checking = healthChecking, report = health)
        }

        if (busy) {
            Text(
                MagnetEngine.status.ifEmpty { "Finding the torrent…" },
                color = AppTheme.accent,
                fontSize = 11.sp
            )
        }
        if (error.isNotEmpty()) {
            Text(error, color = MRed, fontSize = 11.sp)
        }

        val shown = info
        if (shown != null) {
            TvOutlinedButton(onClick = { showFiles = true }, modifier = StayInDisplay.then(Modifier.focusRequester(viewFilesFocus))) {
                Text("View files (${shown.files.size})", fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.weight(1f))

        Text(
            "Stream only content you have the right to watch. Other peers can see your IP address while a torrent is active.",
            color = MMuted,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun MagnetFileRow(
    file: MagnetFile,
    status: String,
    onBuiltIn: () -> Unit,
    builtInModifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .onFocusChanged { focused = it.hasFocus }
            .clip(shape)
            .background(MPanelLight)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) AppTheme.focus else Color(0xFF293B55),
                shape = shape
            )
            .clickable(onClick = onBuiltIn)
            .focusable()
            .then(StayInDisplay)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("\u25B6", color = AppTheme.accent, fontSize = 14.sp)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                file.name,
                color = MWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(magnetSizeText(file.size), color = MMuted, fontSize = 10.sp)
            if (status.isNotEmpty()) {
                Text(
                    if (status == "Watched") "\u2713 Watched" else "Last played",
                    color = if (status == "Watched") AppTheme.accent else MMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        TvButton(onClick = onBuiltIn, modifier = StayInDisplay.then(builtInModifier)) {
            Text("Play", fontSize = 11.sp)
        }
    }
}

/**
 * The page opened after Find files completes. Top 35%: thumbnail on the left, title and description on
 * the right. Bottom 65%: the torrent's files, scrollable from the first to the last.
 */
@Composable
private fun MagnetFilesScreen(
    info: MagnetInfo,
    link: String,
    onBack: () -> Unit,
    onPlayBuiltIn: (MagnetFile) -> Unit
) {
    val context = LocalContext.current
    val files = sortEpisodes(info.files)
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(files.firstOrNull()?.index) {
        repeat(10) {
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
    val lastPath = MagnetProgress.lastPlayed(context, link)
    val watched = MagnetProgress.watched(context, link)
    val totalBytes = info.files.sumOf { it.size }
    val count = info.files.size
    val description = "$count ${if (count == 1) "file" else "files"} · ${magnetSizeText(totalBytes)} in total"

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.35f)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            MagnetThumbnail(label = info.files.firstOrNull()?.name?.substringAfterLast('.', "")?.uppercase().orEmpty())
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TvOutlinedButton(onClick = onBack, modifier = StayInDisplay) {
                    Text("<  Back to search", fontSize = 12.sp)
                }
                Text(
                    info.name,
                    color = MWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(description, color = MMuted, fontSize = 11.sp)
                Text(
                    "Pick a file to play it in the built-in player.",
                    color = MMuted,
                    fontSize = 10.sp
                )
            }
        }

        LazyColumn(modifier = Modifier
            .fillMaxWidth()
            .weight(0.65f)) {
            items(files, key = { it.index }) { file ->
                MagnetFileRow(
                    file = file,
                    status = when {
                        file.path in watched -> "Watched"
                        file.path == lastPath -> "Last played"
                        else -> ""
                    },
                    builtInModifier = if (file.index == files.firstOrNull()?.index) Modifier.focusRequester(firstFocus) else Modifier,
                    onBuiltIn = { onPlayBuiltIn(file) }
                )
            }
        }
    }
}

/** Left-side thumbnail. The torrent has no artwork, so it shows a play mark and the file type. */
@Composable
private fun MagnetThumbnail(label: String) {
    Box(
        modifier = Modifier
            .width(120.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(MPanelLight)
            .border(1.dp, AppTheme.accent, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("\u25B6", color = AppTheme.accent, fontSize = 28.sp)
            Text(
                label.ifEmpty { "VIDEO" },
                color = MMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun magnetSizeText(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / 1073741824.0)
    bytes >= 1L shl 20 -> "%.0f MB".format(bytes / 1048576.0)
    else -> "${bytes / 1024} KB"
}

/**
 * Called from the two places that close the player (MainActivity). Reads where playback stopped and
 * hands it to the engine, which ends the stream or asks the user. Does nothing for normal portal streams.
 */
fun magnetPlayerClosed(context: Context, request: PlaybackRequest, usedBuiltInPlayer: Boolean) {
    val title = request.entries.firstOrNull()?.title ?: return
    if (!MagnetEngine.isStreaming(title)) return
    var position = -1L
    var duration = -1L
    if (usedBuiltInPlayer) {
        val player = SharedPlayer.get(context)
        position = player.currentPosition
        duration = player.duration
    }
    MagnetEngine.onPlayerClosed(title, position, duration)
}

/** Asks what to do with a half-watched magnet video. Placed once, over the whole app. */
@Composable
fun MagnetClosePrompt() {
    val appContext = LocalContext.current.applicationContext
    val prompt = MagnetEngine.closePrompt ?: return

    AlertDialog(
        onDismissRequest = { MagnetEngine.keepForLater(appContext) },
        containerColor = AppTheme.panel,
        title = {
            Text("Delete this video now?", color = MWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            val where = if (prompt.positionMs > 0) " at ${magnetClock(prompt.positionMs)}" else ""
            Text(
                "\u201C${prompt.title}\u201D stopped$where. Save where you stopped to resume later. Nothing is kept on the device: resuming downloads it again from peers. Or delete it.",
                color = MMuted,
                fontSize = 12.sp
            )
        },
        confirmButton = {
            TvButton(onClick = { MagnetEngine.keepForLater(appContext) }) {
                Text("Save position", fontSize = 12.sp)
            }
        },
        dismissButton = {
            TvOutlinedButton(onClick = { MagnetEngine.deleteNow(appContext) }) {
                Text("Delete now", fontSize = 12.sp)
            }
        }
    )
}

private fun magnetClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val sec = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Left from these items stays in the main display instead of jumping into the side menu. */
private val StayInDisplay = Modifier.focusProperties { left = FocusRequester.Cancel }

/** The health line above the buttons. It is advice only: Find files still works either way. */
@Composable
internal fun SwarmLine(checking: Boolean, report: SwarmReport?) {
    val amber = Color(0xFFF59E0B)
    val red = Color(0xFFEF4444)
    val green = Color(0xFF10B981)
    val (color, text) = when {
        checking -> MMuted to "Checking seeds and peers…"
        report == null -> return
        report.trackersAnswered == 0 -> amber to
            "No tracker answered, so the peer count is unknown. Find files may still work."
        report.seeds == 0 && report.peers == 0 -> red to
            "Trackers report no seeds or peers, so this likely won't play. You can still try Find files."
        report.seeds >= 5 -> green to
            "${report.seeds} seeds · ${report.peers} peers. Good chance it plays."
        else -> amber to
            "${report.seeds} seeds · ${report.peers} peers. Few seeds, so it may buffer slowly."
    }
    Text(text, color = color, fontSize = 11.sp)
}

/** A slim scroll bar on the right of the Magnet page: a track with a thumb at the current scroll position. */
private fun DrawScope.drawMagnetBar(value: Int, max: Int) {
    if (max <= 0) return
    val barWidth = 6.dp.toPx()
    val inset = 4.dp.toPx()
    val left = size.width - barWidth - inset
    val heightFraction = size.height / (size.height + max)
    val thumbHeight = (size.height * heightFraction).coerceAtLeast(40.dp.toPx())
    val thumbTop = (size.height - thumbHeight) * (value.toFloat() / max).coerceIn(0f, 1f)
    drawRoundRect(
        color = Color(0x33FFFFFF),
        topLeft = Offset(left, 0f),
        size = Size(barWidth, size.height),
        cornerRadius = CornerRadius(barWidth / 2)
    )
    drawRoundRect(
        color = Color(0xFF38BDF8),
        topLeft = Offset(left, thumbTop),
        size = Size(barWidth, thumbHeight),
        cornerRadius = CornerRadius(barWidth / 2)
    )
}

/** True while the Magnet files screen is open full screen. The app hides its side menu and page margins then. */
object MagnetFullscreen {
    var active by mutableStateOf(false)
}
