package com.example.leoncestb

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * A health check for each saved account. It times how quickly the portal (or playlist) answers and how
 * fast it sends data back. It is an estimate of how the streams will run, not a test of one channel.
 */
object PortalHealth {

    private const val PREFS = "leonce_health"
    private const val STALE_MS = 30 * 60 * 1000L

    /** The last score for each account, shown on its Home card. */
    val scores = mutableStateMapOf<String, Int>()
    private var loaded = false

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        prefs(context).all.forEach { (id, value) ->
            (value as? String)?.substringBefore("|")?.toIntOrNull()?.let { scores[id] = it }
        }
        loaded = true
    }

    fun isStale(context: Context, accountId: String): Boolean {
        val checkedAt = prefs(context).getString(accountId, null)?.substringAfter("|")?.toLongOrNull() ?: 0L
        return System.currentTimeMillis() - checkedAt > STALE_MS
    }

    fun save(context: Context, accountId: String, score: Int) {
        prefs(context).edit().putString(accountId, "$score|${System.currentTimeMillis()}").apply()
        scores[accountId] = score
    }

    /** Times a request to the account's address. Returns 0 to 100. */
    suspend fun measure(account: PortalAccount): Int = withContext(Dispatchers.IO) {
        val url = when (account.type) {
            AccountType.M3U -> account.playlistUrl
            AccountType.XTREAM -> "${account.portalUrl.trimEnd('/')}/player_api.php" +
                "?username=${account.username}&password=${account.password}"
            else -> account.portalUrl
        }
        if (url.isBlank()) return@withContext 0

        try {
            val request = Request.Builder().url(url).build()
            val start = System.nanoTime()
            client.newCall(request).execute().use { response ->
                val firstByteMs = (System.nanoTime() - start) / 1_000_000L
                if (!response.isSuccessful) return@withContext 0

                // Read up to 512 KB to measure the download speed.
                val input = response.body?.byteStream() ?: return@withContext 0
                val buffer = ByteArray(16 * 1024)
                val limit = 512 * 1024L
                var total = 0L
                while (total < limit) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                }
                val seconds = ((System.nanoTime() - start) / 1e9).coerceAtLeast(0.001)
                val mbps = total * 8 / 1_000_000.0 / seconds

                val reachable = 20
                val responsePart = when {
                    firstByteMs < 300 -> 40
                    firstByteMs < 800 -> 25
                    firstByteMs < 2000 -> 12
                    else -> 4
                }
                val speedPart = when {
                    mbps >= 8 -> 40
                    mbps >= 4 -> 28
                    mbps >= 2 -> 16
                    mbps > 0 -> 6
                    else -> 0
                }
                (reachable + responsePart + speedPart).coerceIn(0, 100)
            }
        } catch (e: Exception) {
            0
        }
    }
}

/** The health score under a saved account's name on Home. Shows nothing until the account has been checked. */
@Composable
fun PortalHealthLabel(accountId: String) {
    val score = PortalHealth.scores[accountId] ?: return
    val color = when {
        score >= 75 -> Color(0xFF10B981)
        score >= 50 -> Color(0xFFFBBF24)
        else -> Color(0xFFFF6B6B)
    }
    Text(
        "Health $score%",
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
    )
}
