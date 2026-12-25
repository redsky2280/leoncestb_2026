package com.example.leoncestb

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Arrangement
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Live measurements of the stream, and the health score built from them. */
object StreamHealth {
    var bufferSeconds by mutableStateOf(0f)
    var bitrateBps by mutableStateOf(0L)
    var droppedFrames by mutableStateOf(0)
    var stallsLastMinute by mutableStateOf(0)
    private val stallTimes = ArrayDeque<Long>()

    fun reset() {
        droppedFrames = 0
        stallTimes.clear()
        stallsLastMinute = 0
    }

    fun recordStall() {
        stallTimes.addLast(System.currentTimeMillis())
        trim()
    }

    fun recordDropped(count: Int) {
        droppedFrames += count
    }

    fun sample(bufferedMs: Long) {
        bufferSeconds = bufferedMs / 1000f
        trim()
    }

    private fun trim() {
        val cutoff = System.currentTimeMillis() - 60_000L
        while (stallTimes.isNotEmpty() && stallTimes.first() < cutoff) stallTimes.removeFirst()
        stallsLastMinute = stallTimes.size
    }

    /** 0 to 100. Buffer is worth 40, smoothness 40, speed 20. */
    fun score(): Int {
        val bufferPart = (bufferSeconds / 10f).coerceIn(0f, 1f) * 40f
        val smoothPart = (40f - stallsLastMinute * 15f - droppedFrames.coerceAtMost(60) * 0.25f).coerceIn(0f, 40f)
        val mbps = bitrateBps / 1_000_000f
        val speedPart = when {
            mbps >= 8f -> 20f
            mbps >= 4f -> 14f
            mbps >= 2f -> 8f
            mbps > 0f -> 3f
            else -> 0f
        }
        return (bufferPart + smoothPart + speedPart).toInt().coerceIn(0, 100)
    }
}

private fun healthStyle(score: Int): Pair<Color, String> = when {
    score >= 75 -> Pair(Color(0xFF10B981), "smooth")
    score >= 50 -> Pair(Color(0xFFFBBF24), "struggling")
    else -> Pair(Color(0xFFFF6B6B), "poor")
}

/** The health badge: a percentage and a word, updated every second while a stream plays. */
@Composable
fun StreamHealthBadge(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember { SharedPlayer.get(context) }

    LaunchedEffect(Unit) {
        while (true) {
            StreamHealth.sample(player.totalBufferedDuration)
            delay(1000)
        }
    }

    val score = StreamHealth.score()
    val (color, word) = healthStyle(score)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0x99000000), RoundedCornerShape(50.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color, CircleShape))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Stream $score% · $word", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** The three measurements behind the score, in small text. */
@Composable
fun StreamHealthDetails() {
    val mbps = StreamHealth.bitrateBps / 1_000_000f
    Text(
        "Buffer ${"%.0f".format(StreamHealth.bufferSeconds)}s · " +
            "${StreamHealth.stallsLastMinute} stalls in last minute · " +
            "${StreamHealth.droppedFrames} dropped frames · " +
            "${"%.1f".format(mbps)} Mbps",
        color = Color(0xFFD0D6E2),
        fontSize = 10.sp
    )
}

/** Which pill's comparison is open (null when closed). The player fades its controls and Back closes it. */
object ConnectionCompareState {
    var open by mutableStateOf<String?>(null)
}

/** Three readings in a row: Network (Wi-Fi signal), Server (connection to the stream's server), Stream (playback). */
@Composable
fun ConnectionRow(modifier: Modifier = Modifier, onlyServer: Boolean = false) {
    val context = LocalContext.current
    val player = remember { SharedPlayer.get(context) }
    var network by remember { mutableIntStateOf(-1) }
    var server by remember { mutableIntStateOf(-1) }

    LaunchedEffect(Unit) {
        while (true) {
            StreamHealth.sample(player.totalBufferedDuration)
            delay(1000)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            network = withContext(Dispatchers.IO) { wifiPercent(context) }
            val uri = SharedPlayer.lastUrl?.let { runCatching { java.net.URI(it) }.getOrNull() }
            server = withContext(Dispatchers.IO) {
                if (uri?.host.isNullOrBlank()) -1 else serverPercent(uri!!.host, uri.port.takeIf { it > 0 } ?: if (uri.scheme == "https") 443 else 80)
            }
            delay(5000)
        }
    }

    val stream = StreamHealth.score()
    val open = ConnectionCompareState.open
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!onlyServer) ConnectionPill("Wi-Fi", network, selected = open == "Wi-Fi") { ConnectionCompareState.open = if (open == "Wi-Fi") null else "Wi-Fi" }
            ConnectionPill("Server", server, selected = open == "Server") { ConnectionCompareState.open = if (open == "Server") null else "Server" }
            if (!onlyServer) ConnectionPill("Stream", stream, selected = open == "Stream") { ConnectionCompareState.open = if (open == "Stream") null else "Stream" }
        }
        if (open != null) ConnectionCompare(network, server, stream)
    }
}

/** What each reading measures, the current values, and which one is the weakest link. */
@Composable
private fun ConnectionCompare(network: Int, server: Int, stream: Int) {
    val white = Color(0xFFF5F8FF)
    val scores = listOf("Wi-Fi" to network, "Server" to server, "Stream" to stream).filter { it.second >= 0 }
    val weakest = scores.minByOrNull { it.second }
    val verdict = when {
        scores.isEmpty() -> "Still measuring."
        weakest == null || weakest.second >= 75 -> "All three look good."
        else -> "The weakest link is ${weakest.first} (${weakest.second}%)."
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC000000), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "Wi-Fi ${if (network >= 0) "$network%" else "checking"}: signal strength between the TV and your router. Low means move closer to the router or check the Wi-Fi band.",
            color = Color.White, fontSize = 12.sp
        )
        Text(
            "Server ${if (server >= 0) "$server%" else "checking"}: how quickly the TV connects to the stream's server. Low means that server or its connection is slow or busy.",
            color = Color.White, fontSize = 12.sp
        )
        Text(
            "Stream ${if (stream >= 0) "$stream%" else "checking"}: playback itself, from the buffer, stalls, dropped frames and speed. Low with a good Wi-Fi and Server means the stream is limited.",
            color = Color.White, fontSize = 12.sp
        )
        Text(verdict, color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ConnectionPill(label: String, score: Int, selected: Boolean = false, onClick: () -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val known = score >= 0
    val (color, word) = if (known) healthStyle(score) else Pair(Color(0xFF8C9BB2), "checking")
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0x99000000), RoundedCornerShape(50.dp))
            .border(if (selected || focused) 3.dp else 1.dp, Color(0xFF10B981), RoundedCornerShape(50.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color, CircleShape))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            if (known) "$label $score% · $word" else "$label · $word",
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Wi-Fi: the signal strength when Android shows it. Newer Android hides it without location permission,
 * so the reading falls back to how quickly the router answers.
 */
private fun wifiPercent(context: Context): Int {
    try {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
        val rssi = wifi.connectionInfo?.rssi ?: -127
        if (rssi in -126..-1) return ((rssi + 100) * 2).coerceIn(0, 100)
        // The router of the active network: works on Wi-Fi and on Ethernet.
        val host = routerAddress(context) ?: return -1
        return reachPercent(host, 80)
    } catch (e: Exception) {
        return -1
    }
}

/** The IPv4 router address of the active network, or null when none is known. */
private fun routerAddress(context: Context): String? {
    try {
        val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val link = manager.getLinkProperties(manager.activeNetwork ?: return null) ?: return null
        val gateway = link.routes
            .mapNotNull { it.gateway }
            .firstOrNull { it is java.net.Inet4Address && !it.isAnyLocalAddress }
        if (gateway != null) return gateway.hostAddress
    } catch (e: Exception) {
        // Fall back to the Wi-Fi address below.
    }
    try {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
        val gateway = wifi.dhcpInfo?.gateway ?: 0
        if (gateway != 0) {
            return "${gateway and 0xff}.${(gateway shr 8) and 0xff}.${(gateway shr 16) and 0xff}.${(gateway shr 24) and 0xff}"
        }
    } catch (e: Exception) {
        // No address available.
    }
    return null
}

/** How quickly the TV connects to the stream's server: a fast connection scores high. */
private fun serverPercent(host: String, port: Int): Int = reachPercent(host, port)

/** Times a connection. A refused connection still means the host answered, so it is timed too. */
private fun reachPercent(host: String, port: Int): Int {
    val start = System.currentTimeMillis()
    try {
        java.net.Socket().use { socket -> socket.connect(java.net.InetSocketAddress(host, port), 3000) }
    } catch (e: java.net.ConnectException) {
        // The host answered with a refusal: reachable.
    } catch (e: Exception) {
        return 0
    }
    val ms = System.currentTimeMillis() - start
    return when {
        ms < 150 -> 100
        ms < 400 -> 75
        ms < 900 -> 50
        ms < 2000 -> 25
        else -> 10
    }
}
