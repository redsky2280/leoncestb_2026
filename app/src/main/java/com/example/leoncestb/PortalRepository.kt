
package com.example.leoncestb

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PortalCategory(
    val id: String,
    val title: String
)

data class PortalChannel(
    val id: String,
    val name: String,
    val number: String = "",
    val logo: String = "",
    val command: String = "",
    val categoryId: String = "",
    val catchupDays: Int = 0,
    val catchupTemplate: String = ""
)

data class PortalResult<T>(
    val success: Boolean,
    val data: List<T> = emptyList(),
    val message: String = ""
)

class PortalRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun getApiUrl(account: PortalAccount): String {
        val uri = account.portalUrl
            .trimEnd('/')
            .toHttpUrl()

        val path = uri.encodedPath.trimEnd('/')

        val apiPath = when {
            path.endsWith("/stalker_portal/c") ->
                path.removeSuffix("/c") + "/server/load.php"

            path.endsWith("/stalker_portal") ->
                "$path/server/load.php"

            path.endsWith("/server/load.php") ->
                path

            path.isEmpty() ->
                "/server/load.php"

            else ->
                "$path/server/load.php"
        }

        return uri.newBuilder()
            .encodedPath(apiPath)
            .build()
            .toString()
    }

    fun request(
        account: PortalAccount,
        token: String,
        type: String,
        action: String,
        extra: Map<String, String> = emptyMap()
    ): JSONObject {

        val url = getApiUrl(account).toHttpUrl()
            .newBuilder()
            .addQueryParameter("type", type)
            .addQueryParameter("action", action)
            .apply { extra.forEach { (k, v) -> addQueryParameter(k, v) } }
            .addQueryParameter("JsHttpRequest", "1-xml")
            .build()

        val mac = account.macAddress.trim()

        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (QtEmbedded; U; Linux; C)"
            )
            .header(
                "X-User-Agent",
                "Model: MAG250; Link: Ethernet"
            )
            .header(
                "Referer",
                "${account.portalUrl.trimEnd('/')}/"
            )
            .header(
                "Authorization",
                "Bearer $token"
            )
            .header(
                "Cookie",
                "mac=$mac; stb_lang=en; timezone=GMT"
            )
            .header(
                "Accept",
                "application/json"
            )
            .get()
            .build()

        client.newCall(request).execute().use { response ->

            if (!response.isSuccessful) {
                throw Exception("HTTP error: ${response.code}")
            }

            val body = response.body?.string()
                ?: throw Exception("Empty server response")

            return JSONObject(body)
        }
    }

    /** Stalker step after handshake. Non-fatal: some portals reject it. */
    fun getProfile(account: PortalAccount, token: String): JSONObject =
        request(account, token, "stb", "get_profile")

    /** Turns a channel's cmd into a playable stream URL. */
    /** The address to play. Stalker channels need a link from the portal; M3U and Xtream channels already have one. */
    fun streamFor(account: PortalAccount, token: String, command: String, channelId: String = ""): String =
        if (account.type == AccountType.STALKER) createLink(account, token, command, channelId) else command

    /** Asks the portal for the playable link of a channel. */
    private fun requestLink(account: PortalAccount, token: String, cmd: String): String {
        val json = request(
            account, token, "itv", "create_link",
            mapOf("cmd" to cmd, "forced_storage" to "0", "disable_ad" to "0")
        )
        val raw = when (val js = json.opt("js")) {
            is JSONObject -> js.optString("cmd")
            is String -> js
            else -> ""
        }
        val start = raw.indexOf("http")
        if (start < 0) throw Exception("Portal did not return a stream URL")
        return raw.substring(start).trim()
    }

    fun createLink(account: PortalAccount, token: String, cmd: String, channelId: String = ""): String {
        var url = requestLink(account, token, cmd)

        // Some portals return the link with the channel number missing (stream=&).
        // Ask again using the channel's own ID, and if that also comes back empty, fill the ID in.
        if (url.contains("stream=&") && channelId.isNotEmpty()) {
            val retry = runCatching {
                requestLink(account, token, "ffrt http://localhost/ch/${channelId}_")
            }.getOrDefault("")
            url = if (retry.isNotEmpty() && !retry.contains("stream=&")) {
                retry
            } else {
                url.replace("stream=&", "stream=$channelId&")
            }
        }
        return url
    }

    private fun getJsData(json: JSONObject): JSONArray {
        val js = json.opt("js")

        return when (js) {
            is JSONArray -> js

            is JSONObject -> {
                when (val data = js.opt("data")) {
                    is JSONArray -> data
                    is JSONObject -> JSONArray().put(data)
                    else -> JSONArray()
                }
            }

            else -> JSONArray()
        }
    }

    fun getLiveCategories(
        account: PortalAccount,
        token: String
    ): PortalResult<PortalCategory> {

        return try {
            val json = request(
                account,
                token,
                "itv",
                "get_genres"
            )

            val array = getJsData(json)
            val categories = mutableListOf<PortalCategory>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                val id = item.optString("id")
                val title = item.optString("title")

                if (id.isNotBlank() && title.isNotBlank()) {
                    categories.add(
                        PortalCategory(
                            id = id,
                            title = title
                        )
                    )
                }
            }

            PortalResult(
                success = true,
                data = categories,
                message = "Categories loaded successfully"
            )

        } catch (e: Exception) {
            PortalResult(
                success = false,
                message = e.message ?: "Failed to load categories"
            )
        }
    }

    fun getLiveChannels(
        account: PortalAccount,
        token: String
    ): PortalResult<PortalChannel> {

        return try {
            val json = request(
                account,
                token,
                "itv",
                "get_all_channels"
            )

            val array = getJsData(json)
            val channels = mutableListOf<PortalChannel>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                val id = item.optString("id")
                val name = item.optString("name")

                if (id.isBlank() || name.isBlank()) {
                    continue
                }

                val archive = item.optInt("enable_tv_archive", 0) == 1 || item.optInt("tv_archive", 0) == 1
                val archiveDays = if (archive) item.optInt("tv_archive_duration", 1).coerceAtLeast(1) else 0

                channels.add(
                    PortalChannel(
                        id = id,
                        name = name,
                        number = item.optString("number"),
                        logo = item.optString("logo"),
                        command = item.optString("cmd"),
                        categoryId = item.optString("tv_genre_id").ifBlank { item.optString("genre_id") },
                        catchupDays = archiveDays,
                        catchupTemplate = ""
                    )
                )
            }

            PortalResult(
                success = true,
                data = channels,
                message = "Live channels loaded successfully"
            )

        } catch (e: Exception) {
            PortalResult(
                success = false,
                message = e.message ?: "Failed to load channels"
            )
        }
    }
}


