package com.example.leoncestb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Checks that an account works before it is saved. */
object AccountConnect {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** Returns null when the account works, or a message saying why it doesn't. */
    suspend fun check(account: PortalAccount): String? = withContext(Dispatchers.IO) {
        try {
            when (account.type) {
                AccountType.STALKER -> {
                    val result = PortalAuthenticator().handshake(account)
                    if (result.success) null
                    else result.message.ifBlank { "The portal did not accept this MAC address" }
                }
                AccountType.XTREAM -> checkXtream(account)
                AccountType.M3U -> checkM3u(account)
                else -> "Unknown account type"
            }
        } catch (e: Exception) {
            "Could not connect: ${e.message ?: "network error"}"
        }
    }

    /** Subscription end in Unix seconds: -1 for unlimited, 0 if the portal doesn't say. */
    suspend fun expiry(account: PortalAccount, knownToken: String? = null): Long = withContext(Dispatchers.IO) {
        try {
            when (account.type) {
                AccountType.XTREAM -> {
                    val url = "${account.portalUrl.trimEnd('/')}/player_api.php".toHttpUrl().newBuilder()
                        .addQueryParameter("username", account.username)
                        .addQueryParameter("password", account.password)
                        .build()
                    client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                        val info = JSONObject(resp.body?.string().orEmpty()).optJSONObject("user_info")
                        when (val exp = info?.opt("exp_date")) {
                            null, JSONObject.NULL -> -1L
                            is Number -> exp.toLong()
                            is String -> exp.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                    }
                }
                AccountType.STALKER -> {
                    val token = knownToken ?: PortalAuthenticator().handshake(account).token ?: return@withContext 0L
                    val repo = PortalRepository()
                    val sources = listOf(
                        repo.getProfile(account, token).optJSONObject("js"),
                        runCatching { repo.request(account, token, "account_info", "get_main_info") }
                            .getOrNull()?.optJSONObject("js")
                            ?.let { it.optJSONObject("account_info") ?: it }
                    )
                    val keys = listOf(
                        "expire_billing_date", "end_date", "expire_date", "expiry", "exp_date",
                        "tariff_expired_date", "expired_date", "account_expire", "expires", "end_time"
                    )
                    var found = 0L
                    for (js in sources) {
                        if (js == null) continue
                        for (k in keys) {
                            val v = expiryFrom(js.opt(k))
                            if (v > 0L) {
                                found = v
                                break
                            }
                        }
                        if (found > 0L) break
                    }
                    found
                }
                AccountType.M3U -> {
                    // Many playlist links carry the login in the URL. The same server answers the account info.
                    val source = account.playlistUrl.toHttpUrlOrNull() ?: return@withContext 0L
                    val user = source.queryParameter("username") ?: return@withContext 0L
                    val pass = source.queryParameter("password") ?: return@withContext 0L
                    val url = source.newBuilder()
                        .encodedPath("/player_api.php")
                        .query(null)
                        .addQueryParameter("username", user)
                        .addQueryParameter("password", pass)
                        .build()
                    client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                        val info = JSONObject(resp.body?.string().orEmpty()).optJSONObject("user_info")
                        when (val exp = info?.opt("exp_date")) {
                            null, JSONObject.NULL -> -1L
                            is Number -> exp.toLong()
                            is String -> exp.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                    }
                }
                else -> 0L
            }
        } catch (e: Exception) {
            0L
        }
    }

    /** An expiry as epoch seconds: a number in seconds or milliseconds, or a date in any common format. */
    private fun expiryFrom(raw: Any?): Long = when (raw) {
        is Number -> normaliseEpoch(raw.toLong())
        is String -> raw.trim().toLongOrNull()?.let { normaliseEpoch(it) } ?: parseAnyDate(raw.trim())
        else -> 0L
    }

    private fun normaliseEpoch(value: Long): Long = if (value > 100_000_000_000L) value / 1000 else value

    private fun parseAnyDate(text: String): Long {
        val formats = listOf(
            "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd", "dd.MM.yyyy", "dd.MM.yyyy HH:mm:ss",
            "yyyy/MM/dd", "dd/MM/yyyy", "MMM d, yyyy", "MMMM d, yyyy", "MMMM yyyy", "MMM yyyy"
        )
        for (format in formats) {
            try {
                val date = SimpleDateFormat(format, Locale.US).apply { isLenient = false }.parse(text)
                if (date != null && date.time > 0L) return date.time / 1000
            } catch (e: Exception) {
                // Try the next format.
            }
        }
        return 0L
    }

    private fun parseDate(text: String): Long = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(text.take(10))?.time?.div(1000) ?: 0L
    } catch (e: Exception) {
        0L
    }

    private fun checkXtream(a: PortalAccount): String? {
        val url = "${a.portalUrl.trimEnd('/')}/player_api.php".toHttpUrl().newBuilder()
            .addQueryParameter("username", a.username)
            .addQueryParameter("password", a.password)
            .build()

        return client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use "Server returned HTTP ${resp.code}"
            val body = resp.body?.string().orEmpty()
            val info = JSONObject(body).optJSONObject("user_info")
                ?: return@use "Login failed: check the username and password"
            if (info.optString("auth") == "1") null
            else "Login failed: check the username and password"
        }
    }

    private fun checkM3u(a: PortalAccount): String? {
        if (a.playlistFile.isNotBlank()) {
            val file = File(a.playlistFile)
            if (!file.exists()) return "The attached file could not be found. Attach it again."
            val head = file.inputStream().use { readHead(it) }
            return if (isM3u(head)) null else "The attached file is not an M3U playlist"
        }

        if (a.playlistUrl.isBlank()) return "Enter a playlist link or attach a file"

        val request = Request.Builder().url(a.playlistUrl).build()
        return client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@use "Playlist server returned HTTP ${resp.code}"
            val body = resp.body ?: return@use "The playlist link returned no data"
            val head = body.byteStream().use { readHead(it) }
            if (isM3u(head)) null else "This link does not look like an M3U playlist"
        }
    }

    /** Reads up to the first 64 KB, which is enough to see the playlist header. */
    private fun readHead(stream: java.io.InputStream): String {
        val buf = ByteArray(65536)
        var total = 0
        while (total < buf.size) {
            val n = stream.read(buf, total, buf.size - total)
            if (n <= 0) break
            total += n
        }
        return String(buf, 0, total, Charsets.UTF_8)
    }

    private fun isM3u(text: String): Boolean =
        text.contains("#EXTM3U") || text.contains("#EXTINF")
}
