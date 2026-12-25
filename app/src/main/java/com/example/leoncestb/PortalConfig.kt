package com.example.leoncestb

import java.util.UUID

/** The kinds of account the app can save. */
object AccountType {
    const val STALKER = "stalker"
    const val XTREAM = "xtream"
    const val M3U = "m3u"

    fun label(type: String): String = when (type) {
        XTREAM -> "Xtream Codes"
        M3U -> "M3U Playlist"
        else -> "Stalker Portal"
    }
}

data class PortalAccount(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val portalUrl: String,
    val macAddress: String,
    val isActive: Boolean = false,
    val type: String = AccountType.STALKER,
    // Xtream Codes
    val username: String = "",
    val password: String = "",
    // M3U Playlist: a link, or a file copied into the app's storage
    val playlistUrl: String = "",
    val playlistFile: String = "",
    val expiresAt: Long = 0L
)

object PortalValidator {

    fun validateUrl(url: String): Boolean {
        return try {
            val cleanUrl = url.trim().trimEnd('/')
            val uri = java.net.URI(cleanUrl)

            (uri.scheme == "http" || uri.scheme == "https") &&
                    !uri.host.isNullOrBlank() &&
                    (
                            uri.path.isNullOrEmpty() ||
                                    uri.path == "/c" ||
                                    uri.path == "/stalker_portal" ||
                                    uri.path == "/stalker_portal/c"
                            )
        } catch (e: Exception) {
            false
        }
    }

    /** Any http or https address with a host, e.g. an Xtream server address. */
    fun validateHttpUrl(url: String): Boolean {
        return try {
            val uri = java.net.URI(url.trim().trimEnd('/'))
            (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrBlank()
        } catch (e: Exception) {
            false
        }
    }

    fun validateMac(mac: String): Boolean {
        val pattern =
            Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

        return pattern.matches(mac.trim())
    }

    fun normalizeUrl(url: String): String {
        return url.trim().trimEnd('/')
    }
}
