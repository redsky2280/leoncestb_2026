
package com.example.leoncestb

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PortalAuthResult(
    val success: Boolean,
    val token: String? = null,
    val message: String,
    /** True when the request never reached the server (DNS, timeout, no route). */
    val networkError: Boolean = false,
    /** The HTTP status the server answered with, or 0 when there was no answer. */
    val httpCode: Int = 0
)

class PortalAuthenticator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun handshake(account: PortalAccount): PortalAuthResult {
        return try {
            val portal = account.portalUrl.trimEnd('/')
            val uri = portal.toHttpUrl()
            val path = uri.encodedPath.trimEnd('/')

            val apiPath = when {
                path.endsWith("/stalker_portal/c") ->
                    path.removeSuffix("/c") + "/server/load.php"

                path.endsWith("/stalker_portal") ->
                    "$path/server/load.php"

                path.endsWith("/server/load.php") ->
                    path

                else ->
                    "$path/server/load.php"
            }

            val requestUrl = uri.newBuilder()
                .encodedPath(apiPath)
                .addQueryParameter("type", "stb")
                .addQueryParameter("action", "handshake")
                .addQueryParameter("token", "")
                .addQueryParameter("JsHttpRequest", "1-xml")
                .build()

            val mac = account.macAddress.trim()

            val request = Request.Builder()
                .url(requestUrl)
                .header("User-Agent", "Mozilla/5.0 (QtEmbedded; U; Linux; C)")
                .header("X-User-Agent", "Model: MAG250; Link: Ethernet")
                .header("Referer", "$portal/")
                .header("Cookie", "mac=$mac; stb_lang=en; timezone=GMT")
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->

                if (!response.isSuccessful) {
                    return PortalAuthResult(
                        success = false,
                        message = "Server error: HTTP ${response.code}",
                        httpCode = response.code
                    )
                }

                val responseBody = response.body?.string()
                    ?: return PortalAuthResult(
                        success = false,
                        message = "Empty server response"
                    )

                val json = JSONObject(responseBody)
                val js = json.optJSONObject("js")

                val token = js?.optString("token")
                    ?.takeIf { it.isNotBlank() && it != "null" }

                if (token != null) {
                    PortalAuthResult(
                        success = true,
                        token = token,
                        message = "Portal authentication successful"
                    )
                } else {
                    PortalAuthResult(
                        success = false,
                        message = "Handshake failed: token not received",
                        httpCode = response.code
                    )
                }
            }

        } catch (e: Exception) {
            PortalAuthResult(
                success = false,
                message = "Connection failed: ${e.message ?: "Unknown error"}",
                networkError = true
            )
        }
    }
}
