package com.example.leoncestb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

/**
 * Seeds and peers as reported by the trackers. Peers means the leechers that are still downloading.
 * DHT peers are not counted, so these numbers are a lower-bound estimate, not the full swarm.
 */
data class SwarmReport(val seeds: Int, val peers: Int, val trackersAnswered: Int, val trackersTried: Int)

object TorrentHealth {

    private const val CONNECT_ID = 0x41727101980L
    private const val TIMEOUT_MS = 3000
    private const val MAX_TRACKERS = 6

    /** Asks the trackers for seed and peer counts (UDP scrape, BEP 15). Returns null if the link has no hash. */
    suspend fun check(magnet: String): SwarmReport? = withContext(Dispatchers.IO) {
        val hash = infoHash(magnet) ?: return@withContext null
        val trackers = (trackers(magnet) + MagnetEngine.TRACKERS).distinct().take(MAX_TRACKERS)
        if (trackers.isEmpty()) return@withContext SwarmReport(0, 0, 0, 0)

        val results = coroutineScope {
            trackers.map { t -> async { scrape(t, hash) } }.awaitAll()
        }.filterNotNull()

        // Take the highest count from any tracker. Adding them up would count the same peers twice.
        SwarmReport(
            seeds = results.maxOfOrNull { it.first } ?: 0,
            peers = results.maxOfOrNull { it.second } ?: 0,
            trackersAnswered = results.size,
            trackersTried = trackers.size
        )
    }

    fun infoHash(magnet: String): ByteArray? {
        val xt = Regex("""[?&]xt=urn:btih:([^&]+)""", RegexOption.IGNORE_CASE)
            .find(magnet)?.groupValues?.get(1) ?: return null
        return when (xt.length) {
            40 -> hexToBytes(xt)
            32 -> base32ToBytes(xt)
            else -> null
        }
    }

    /** UDP trackers from the magnet's tr= parameters. HTTP trackers are skipped. */
    private fun trackers(magnet: String): List<String> =
        Regex("""[?&]tr=([^&]+)""", RegexOption.IGNORE_CASE)
            .findAll(magnet)
            .map { URLDecoder.decode(it.groupValues[1], "UTF-8") }
            .filter { it.startsWith("udp://", ignoreCase = true) }
            .toList()

    /** Returns (seeds, leechers) from one tracker, or null if it did not answer properly. */
    private fun scrape(tracker: String, hash: ByteArray): Pair<Int, Int>? {
        val uri = try { URI(tracker) } catch (e: Exception) { return null }
        val host = uri.host ?: return null
        if (uri.port <= 0) return null
        val address = InetSocketAddress(host, uri.port)

        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = TIMEOUT_MS

                // Step 1: connect, to get a connection id.
                val txn1 = Random.nextInt()
                val connect = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
                    .putLong(CONNECT_ID).putInt(0).putInt(txn1).array()
                val reply1 = exchange(socket, address, connect, 16) ?: return null
                val r1 = ByteBuffer.wrap(reply1).order(ByteOrder.BIG_ENDIAN)
                val action1 = r1.int
                val echo1 = r1.int
                if (action1 != 0 || echo1 != txn1) return null
                val connectionId = r1.long

                // Step 2: scrape the info-hash.
                val txn2 = Random.nextInt()
                val scrape = ByteBuffer.allocate(16 + 20).order(ByteOrder.BIG_ENDIAN)
                    .putLong(connectionId).putInt(2).putInt(txn2).put(hash).array()
                val reply2 = exchange(socket, address, scrape, 20) ?: return null
                val r2 = ByteBuffer.wrap(reply2).order(ByteOrder.BIG_ENDIAN)
                val action2 = r2.int
                val echo2 = r2.int
                if (action2 != 2 || echo2 != txn2) return null

                val seeders = r2.int
                r2.int // completed (not shown)
                val leechers = r2.int
                seeders to leechers
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun exchange(socket: DatagramSocket, address: InetSocketAddress, out: ByteArray, minSize: Int): ByteArray? {
        socket.send(DatagramPacket(out, out.size, address))
        val buffer = ByteArray(2048)
        val packet = DatagramPacket(buffer, buffer.size)
        return try {
            socket.receive(packet)
            if (packet.length < minSize) null else buffer.copyOf(packet.length)
        } catch (e: IOException) {
            null
        }
    }

    private fun hexToBytes(s: String): ByteArray? = runCatching {
        ByteArray(20) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }.getOrNull()

    private fun base32ToBytes(s: String): ByteArray? {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val out = ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (c in s.uppercase()) {
            val value = alphabet.indexOf(c)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bits += 5
            if (bits >= 8) {
                out.write((buffer shr (bits - 8)) and 0xFF)
                bits -= 8
            }
        }
        return out.toByteArray().takeIf { it.size == 20 }
    }
}
