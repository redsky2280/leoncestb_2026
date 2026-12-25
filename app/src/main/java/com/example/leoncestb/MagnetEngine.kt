package com.example.leoncestb

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** One file inside a torrent. */
data class MagnetFile(val index: Int, val path: String, val name: String, val size: Long)

/** What a magnet link turned out to contain. */
data class MagnetInfo(val name: String, val files: List<MagnetFile>)

/** Asked when the player closes before the end: delete the download now, or keep it to resume. */
class MagnetClosePrompt(val title: String, val positionMs: Long)

/** A half-watched video kept on the device so it can be resumed later. */
class KeptVideo(val magnet: String, val fileIndex: Int, val title: String, val positionMs: Long)

/**
 * Streams a magnet link through the existing player.
 *
 * How it works:
 *  1. fetchInfo() reads the torrent's file list from the swarm.
 *  2. startStream() downloads the chosen file in order, waits for a small buffer, then opens a tiny
 *     HTTP server on 127.0.0.1 and returns its address.
 *  3. The normal player plays that address like any other stream (it supports seeking).
 *
 * Everything that touches libtorrent4j is in this file, so a library version change is fixed here only.
 * The player, Live TV, Movies and Series code is not touched.
 */
object MagnetEngine {

    /** Progress text for the Magnet page. */
    var status by mutableStateOf("")

    // 16 MB ahead of the playhead. A 6 MB buffer ran out on files whose bitrate is high
    // (the player ate it faster than the swarm filled it), which showed as endless buffering.
    private const val PREBUFFER_BYTES = 16L * 1024 * 1024

    // Extra public trackers. A magnet that only relies on DHT finds peers slowly on some
    // networks, which looks like buffering that never advances.
    internal val TRACKERS = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.demonii.com:1337/announce",
        "udp://tracker.openbittorrent.com:6969/announce",
        "udp://exodus.desync.com:6969/announce",
        "udp://tracker.torrent.eu.org:451/announce"
    )
    private const val METADATA_TIMEOUT_SECONDS = 60
    private const val BUFFER_TIMEOUT_MS = 180_000L
    /** A piece that gets no progress for this long is asked again; three asks with no progress end the stream. */
    private const val STALL_MS = 60_000L
    private const val STALL_RETRIES = 3

    /** Set when the player closed before the end. The Magnet prompt shows while it is not null. */
    var closePrompt by mutableStateOf<MagnetClosePrompt?>(null)

    /** The video kept for resuming, if any. */
    var kept by mutableStateOf<KeptVideo?>(null)

    private class Held(val magnet: String, val fileIndex: Int, val data: ByteArray, val title: String)

    private val lock = Any()
    private var session: SessionManager? = null
    private var prepared: TorrentInfo? = null
    private var preparedData: ByteArray? = null
    private var activeHandle: TorrentHandle? = null
    private var activeMagnet: String = ""
    private var activeFileIndex: Int = 0
    private var held: Held? = null
    private var stream: Stream? = null
    private var root: File? = null
    private var watchdog: Thread? = null

    @Volatile
    private var lastTouch = System.currentTimeMillis()

    /** The last magnet link read, and its file list, so the page can show them again after playback. */
    var lastMagnet: String = ""
        private set
    var lastInfo: MagnetInfo? = null
        private set

    private val videoExtensions = setOf(
        "mp4", "m4v", "mkv", "webm", "avi", "mov", "ts", "m2ts", "mpg", "mpeg", "flv", "wmv", "3gp"
    )

    private fun cacheRoot(context: Context): File {
        root?.let { return it }
        // Kept in the app's data folder, as in v191, so Clear cache does not remove a download in progress.
        val dir = File(context.applicationContext.filesDir, "magnet").also { it.mkdirs() }
        root = dir
        return dir
    }

    private fun touch() {
        lastTouch = System.currentTimeMillis()
    }

    private fun session(): SessionManager {
        synchronized(lock) {
            session?.let { return it }
            val created = SessionManager()
            created.start()
            if (!created.isDhtRunning()) created.startDht()
            session = created
            startWatchdog()
            return created
        }
    }

    // ---------------------------------------------------------------- step 1: read the file list

    suspend fun fetchInfo(context: Context, magnet: String): MagnetInfo = withContext(Dispatchers.IO) {
        val uri = magnet.trim()
        require(uri.startsWith("magnet:", ignoreCase = true)) {
            "That is not a magnet link. It should start with magnet:"
        }
        touch()
        status = "Finding the torrent…"
        val metaDir = File(cacheRoot(context), "meta").also { it.mkdirs() }
        val data = session().fetchMagnet(uri, METADATA_TIMEOUT_SECONDS, metaDir)
            ?: throw IOException("No peers answered in $METADATA_TIMEOUT_SECONDS seconds. Try again, or check that the torrent still has seeders.")

        val ti = TorrentInfo.bdecode(data)
        val fs = ti.files()
        val all = (0 until fs.numFiles()).map { i ->
            MagnetFile(i, fs.filePath(i), fs.fileName(i), fs.fileSize(i))
        }
        val videos = all.filter { it.name.substringAfterLast('.', "").lowercase() in videoExtensions }
        val info = MagnetInfo(ti.name(), (videos.ifEmpty { all }).sortedBy { it.path })

        synchronized(lock) {
            prepared = ti
            preparedData = data
            lastMagnet = uri
            lastInfo = info
        }
        status = ""
        info
    }

    // ---------------------------------------------------------------- step 2: stream one file

    /** Returns a http://127.0.0.1 address the player can play. Throws a readable message if it cannot. */
    suspend fun startStream(context: Context, fileIndex: Int): String = withContext(Dispatchers.IO) {
        try {
            begin(context, fileIndex)
        } catch (e: Throwable) {
            endStream()
            status = ""
            throw e
        }
    }

    private suspend fun begin(context: Context, fileIndex: Int, fresh: Boolean = true): String {
        if (fresh) endStream()
        touch()

        val ti = prepared ?: throw IOException("Find the files first, then pick one to play.")
        val sm = session()
        val dir = File(cacheRoot(context), "dl").also { if (fresh) it.deleteRecursively(); it.mkdirs() }

        status = "Starting download…"
        sm.download(ti, dir)

        var found: TorrentHandle? = null
        for (attempt in 0 until 40) {
            found = sm.find(ti.infoHash())
            if (found != null) break
            delay(150)
        }
        val handle = found ?: throw IOException("The torrent engine did not start.")
        // Enable sequential piece selection after the handle is available.
        handle.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        for (t in TRACKERS) {
            try {
                handle.addTracker(AnnounceEntry(t))
            } catch (_: Throwable) {
            }
        }
        synchronized(lock) {
            activeHandle = handle
            activeMagnet = lastMagnet
            activeFileIndex = fileIndex
        }

        // Only the chosen file is wanted.
        val fs = ti.files()
        // Priority.DEFAULT is priority 4 in libtorrent4j (there is no NORMAL constant).
        val priorities = Array(fs.numFiles()) { if (it == fileIndex) Priority.DEFAULT else Priority.IGNORE }
        handle.prioritizeFiles(priorities)

        val pieceLen = ti.pieceLength().toLong()
        val fileOffset = fs.fileOffset(fileIndex)
        val fileSize = fs.fileSize(fileIndex)
        val firstPiece = (fileOffset / pieceLen).toInt()
        val lastPiece = ((fileOffset + fileSize - 1) / pieceLen).toInt()

        // Ask for the opening pieces first, and the closing ones (some MP4 files keep their index at the end).
        val bufferPieces = ((PREBUFFER_BYTES + pieceLen - 1) / pieceLen).toInt().coerceAtLeast(1)
        val bufferEnd = minOf(firstPiece + bufferPieces - 1, lastPiece)
        for (p in firstPiece..bufferEnd) handle.setPieceDeadline(p, (p - firstPiece) * 40)
        for (p in maxOf(lastPiece - 1, firstPiece)..lastPiece) handle.setPieceDeadline(p, 2_000)

        val started = System.currentTimeMillis()
        while (true) {
            val total = bufferEnd - firstPiece + 1
            val have = (firstPiece..bufferEnd).count { handle.havePiece(it) }
            val st = handle.status()
            status = "Buffering ${have * 100 / total}% · ${st.numPeers()} peers · ${st.downloadRate() / 1024} KB/s"
            if (have == total) break
            if (System.currentTimeMillis() - started > BUFFER_TIMEOUT_MS) {
                throw IOException("Not enough speed to start. The torrent may have too few seeders.")
            }
            touch()
            delay(300)
        }

        val name = fs.fileName(fileIndex)
        val created = Stream(
            handle = handle,
            pieceLen = pieceLen,
            fileOffset = fileOffset,
            fileSize = fileSize,
            lastPiece = lastPiece,
            file = File(dir, fs.filePath(fileIndex)),
            name = name
        )
        created.start()
        synchronized(lock) { stream = created }
        val initialStatus = handle.status()
        status = "Torrent ready · ${initialStatus.numPeers()} peers · ${initialStatus.downloadRate() / 1024} KB/s"

        val ext = name.substringAfterLast('.', "")
        return "http://127.0.0.1:${created.port}/stream" + if (ext.isEmpty()) "" else ".$ext"
    }

    // ---------------------------------------------------------------- step 3: clean up

    /** Stops serving and stops the torrent, but leaves the downloaded files where they are. */
    private fun detach() {
        val (old, handle, sm) = synchronized(lock) {
            val a = stream
            val b = activeHandle
            stream = null
            activeHandle = null
            Triple(a, b, session)
        }
        old?.close()
        if (handle != null) {
            try {
                sm?.remove(handle)
            } catch (_: Throwable) {
            }
        }
    }

    /** Stops the current stream and deletes what was downloaded. The file list stays for the page. */
    fun endStream() {
        detach()
        root?.let { File(it, "dl").deleteRecursively() }
        status = ""
    }

    // ---------------------------------------------------------------- closing early: delete or keep

    /** True while this file is the one streaming. */
    fun isStreaming(title: String): Boolean = synchronized(lock) { stream?.name == title }

    /**
     * Called when the player closes. At the end of the video the download is deleted. Before the end,
     * the torrent is stopped (files kept for now) and the user is asked whether to delete or keep it.
     * positionMs is -1 when the position is not known.
     */
    fun onPlayerClosed(title: String, positionMs: Long, durationMs: Long) {
        if (!isStreaming(title)) return
        val finished = durationMs > 0 && positionMs >= 0 && positionMs >= durationMs - 10_000
        val data = preparedData
        if (finished || data == null) {
            thread(isDaemon = true) { endStream() }
            return
        }
        held = Held(activeMagnet, activeFileIndex, data, title)
        closePrompt = MagnetClosePrompt(title, maxOf(positionMs, 0L))
        thread(isDaemon = true) { detach() }
    }

    /** "Delete now". */
    fun deleteNow(context: Context) {
        closePrompt = null
        held = null
        val dir = File(cacheRoot(context), "dl")
        thread(isDaemon = true) { dir.deleteRecursively() }
    }

    // Kept in the app's data folder, so Clear data removes kept downloads and Clear cache does not.
    private fun keepDir(context: Context) = File(context.applicationContext.filesDir, "magnet_keep")

    private fun keepPrefs(context: Context) =
        context.applicationContext.getSharedPreferences("magnet_keep", Context.MODE_PRIVATE)

    /** "Keep to resume": moves the downloaded part to permanent storage and remembers where playback stopped. */
    fun keepForLater(context: Context) {
        val prompt = closePrompt
        val h = held
        closePrompt = null
        held = null
        if (prompt == null || h == null) return
        // Keep the link visible in Watch It's Added Magnets list as soon as the user confirms resume.
        MagnetList.add(context.applicationContext, h.magnet)
        val cache = File(cacheRoot(context), "dl")
        val prefs = keepPrefs(context)
        // Position only: nothing is kept on the device. The downloaded files are deleted.
        thread(isDaemon = true) {
            cache.deleteRecursively()
            prefs.edit()
                .putString("magnet", h.magnet)
                .putInt("file", h.fileIndex)
                .putString("title", h.title)
                .putLong("pos", prompt.positionMs)
                .apply()
        }
        kept = KeptVideo(h.magnet, h.fileIndex, h.title, prompt.positionMs)
    }

    /** Reads the kept video (if any) when the Magnet page opens. */
    fun loadKept(context: Context) {
        val prefs = keepPrefs(context)
        val magnet = prefs.getString("magnet", null)
        kept = if (magnet != null) {
            KeptVideo(
                magnet,
                prefs.getInt("file", 0),
                prefs.getString("title", "") ?: "",
                prefs.getLong("pos", 0L)
            )
        } else {
            null
        }
    }

    /** Deletes the kept video. */
    /** The total size of everything kept on the device for later, in bytes. */
    fun keptSize(context: Context): Long =
        keepDir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /** Deletes every kept download, including any left behind, so the data storage shrinks. */
    fun deleteAllKept(context: Context) {
        deleteKept(context)
        keepDir(context).deleteRecursively()
        kept = null
    }

    fun deleteKept(context: Context) {
        kept = null
        val base = keepDir(context)
        val prefs = keepPrefs(context)
        thread(isDaemon = true) {
            base.deleteRecursively()
            prefs.edit().clear().apply()
        }
    }

    /** Resumes the saved position: joins the torrent again, gets its pieces from peers, and returns the local address to play. */
    suspend fun startKept(context: Context): String = withContext(Dispatchers.IO) {
        val k = kept ?: throw IOException("Nothing saved to resume.")
        endStream()
        fetchInfo(context, k.magnet)
        val url = begin(context, k.fileIndex, fresh = true)
        kept = null
        keepPrefs(context).edit().clear().apply()
        url
    }

    /** Stops the stream and the torrent engine itself. */
    fun shutdown() {
        endStream()
        val sm = synchronized(lock) {
            val s = session
            session = null
            s
        }
        try {
            sm?.stop()
        } catch (_: Throwable) {
        }
        root?.let { File(it, "meta").deleteRecursively() }
    }

    /**
     * Housekeeping: when the player closes it drops the connection, so a stream with no connection for
     * a while is ended. An idle engine is stopped after a few minutes.
     */
    private fun startWatchdog() {
        if (watchdog?.isAlive == true) return
        watchdog = thread(isDaemon = true, name = "magnet-watchdog") {
            while (true) {
                try {
                    Thread.sleep(5_000)
                } catch (_: InterruptedException) {
                    return@thread
                }
                val now = System.currentTimeMillis()
                val s = stream
                if (closePrompt != null) {
                    touch()
                } else if (s != null) {
                    val idle = s.active.get() == 0 &&
                        ((s.sawClient && now - s.lastClose > 600_000) || (!s.sawClient && now - s.startedAt > 600_000))
                    if (idle) endStream() else touch()
                } else if (session == null) {
                    return@thread
                } else if (now - lastTouch > 300_000) {
                    shutdown()
                    return@thread
                }
            }
        }
    }

    // ---------------------------------------------------------------- the local HTTP server

    private class Stream(
        val handle: TorrentHandle,
        val pieceLen: Long,
        val fileOffset: Long,
        val fileSize: Long,
        val lastPiece: Int,
        val file: File,
        val name: String
    ) {
        private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val port: Int get() = server.localPort

        @Volatile
        var closed = false
        val active = AtomicInteger(0)

        @Volatile
        var sawClient = false

        @Volatile
        var lastClose = System.currentTimeMillis()
        val startedAt = System.currentTimeMillis()

        fun start() {
            thread(isDaemon = true, name = "magnet-accept") {
                while (!closed) {
                    val client = try {
                        server.accept()
                    } catch (_: IOException) {
                        break
                    }
                    thread(isDaemon = true, name = "magnet-conn") { serve(client) }
                }
            }
        }

        fun close() {
            closed = true
            try {
                server.close()
            } catch (_: IOException) {
            }
        }

        private fun serve(sock: Socket) {
            active.incrementAndGet()
            sawClient = true
            try {
                handleRequest(sock)
            } catch (_: Exception) {
                // The player closed the connection (seek, stop). Nothing to do.
            } finally {
                try {
                    sock.close()
                } catch (_: IOException) {
                }
                lastClose = System.currentTimeMillis()
                active.decrementAndGet()
            }
        }

        private fun handleRequest(sock: Socket) {
            sock.soTimeout = 15_000
            val reader = sock.getInputStream().bufferedReader(Charsets.ISO_8859_1)
            val requestLine = reader.readLine() ?: return
            val method = requestLine.substringBefore(' ').uppercase()
            var rangeHeader: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("range:", ignoreCase = true)) rangeHeader = line.substringAfter(':').trim()
            }
            sock.soTimeout = 0

            var start = 0L
            var end = fileSize - 1
            var partial = false
            val match = rangeHeader?.let { Regex("bytes=(\\d*)-(\\d*)").find(it) }
            if (match != null) {
                val a = match.groupValues[1]
                val b = match.groupValues[2]
                if (a.isNotEmpty()) {
                    start = a.toLong()
                    if (b.isNotEmpty()) end = minOf(b.toLong(), fileSize - 1)
                } else if (b.isNotEmpty()) {
                    start = maxOf(0L, fileSize - b.toLong())
                }
                partial = true
            }

            val out = sock.getOutputStream()
            if (start >= fileSize || start > end) {
                out.write(
                    ("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$fileSize\r\n" +
                        "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray(Charsets.ISO_8859_1)
                )
                out.flush()
                return
            }

            val head = StringBuilder()
            head.append(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
            head.append("Content-Type: ${mime(name)}\r\n")
            head.append("Accept-Ranges: bytes\r\n")
            head.append("Content-Length: ${end - start + 1}\r\n")
            if (partial) head.append("Content-Range: bytes $start-$end/$fileSize\r\n")
            head.append("Connection: close\r\n\r\n")
            out.write(head.toString().toByteArray(Charsets.ISO_8859_1))
            out.flush()
            if (method == "HEAD") return

            var position = start
            // Long.MIN_VALUE is a sentinel; subtracting it from a small position overflows.
            // Test the sentinel explicitly so the first prefetch is always issued.
            var lastAsk = Long.MIN_VALUE
            val buffer = ByteArray(64 * 1024)
            var raf: RandomAccessFile? = null
            try {
                while (position <= end && !closed) {
                    if (lastAsk == Long.MIN_VALUE || position - lastAsk >= 512 * 1024L) {
                        prefetch(position)
                        lastAsk = position
                    }
                    val n = minOf(buffer.size.toLong(), end - position + 1).toInt()
                    if (!waitFor(position, position + n - 1)) {
                        status = "Torrent stream stopped while waiting for downloaded pieces. Check peers and connection."
                        return
                    }
                    val reading = raf ?: RandomAccessFile(file, "r").also { raf = it }
                    reading.seek(position)
                    reading.readFully(buffer, 0, n)
                    out.write(buffer, 0, n)
                    position += n
                }
                out.flush()
            } finally {
                try {
                    raf?.close()
                } catch (_: IOException) {
                }
            }
        }

        /** Asks the torrent for the next few pieces, soonest first. */
        private fun prefetch(from: Long) {
            val first = ((fileOffset + from) / pieceLen).toInt()
            for (i in 0 until 8) {
                val piece = first + i
                if (piece > lastPiece) break
                if (!handle.havePiece(piece)) handle.setPieceDeadline(piece, i * 100)
            }
        }

        /** Waits until the pieces for this byte range (relative to the file) are on disk. */
        private fun waitFor(from: Long, to: Long): Boolean {
            val first = ((fileOffset + from) / pieceLen).toInt()
            val last = ((fileOffset + to) / pieceLen).toInt()
            var waited = 0L
            var lastStatusAt = 0L
            var lastProgressAt = System.currentTimeMillis()
            var stallRetries = 0
            for (piece in first..last) {
                var asked = false
                while (!handle.havePiece(piece)) {
                    if (closed) return false
                    if (!asked) {
                        handle.setPieceDeadline(piece, 0)
                        asked = true
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastStatusAt >= 1_000L) {
                        val st = handle.status()
                        status = "Downloading video · ${st.numPeers()} peers · ${st.downloadRate() / 1024} KB/s · piece ${piece + 1}"
                        lastStatusAt = now
                    }
                    // No progress for a minute: ask the piece again. Three asks with no progress end the stream.
                    if (now - lastProgressAt >= STALL_MS) {
                        if (stallRetries >= STALL_RETRIES) {
                            status = "No peers are sending this part of the video. Try a different magnet."
                            ErrorLog.record("MAGNET", "stalled at piece ${piece + 1}, peers ${handle.status().numPeers()}")
                            return false
                        }
                        stallRetries++
                        lastProgressAt = now
                        handle.setPieceDeadline(piece, 0)
                        status = "Waiting for peers · retry $stallRetries of $STALL_RETRIES"
                        ErrorLog.record("MAGNET", "no progress at piece ${piece + 1}, retry $stallRetries")
                    }
                    Thread.sleep(150)
                    waited += 150
                }
                // Progress: the clock and the retries start again.
                lastProgressAt = System.currentTimeMillis()
                stallRetries = 0
            }
            while (file.length() <= to) {
                if (closed) return false
                Thread.sleep(100)
                waited += 100
                if (waited > 180_000) {
                    status = "Downloaded piece is ready, but the video file is not readable yet."
                    return false
                }
            }
            return true
        }

        private fun mime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "ts", "m2ts" -> "video/mp2t"
            "mpg", "mpeg" -> "video/mpeg"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "3gp" -> "video/3gpp"
            else -> "application/octet-stream"
        }
    }
}
