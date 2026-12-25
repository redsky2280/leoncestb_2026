package com.example.leoncestb

import android.content.Context
import android.provider.Settings
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

sealed class LicenseStatus {
    data class Active(val expiresAtSec: Long) : LicenseStatus()
    object Expired : LicenseStatus()
    object Unlicensed : LicenseStatus()
    object ClockChanged : LicenseStatus()
}

/**
 * 30-day access control with redeem codes.
 *
 * Codes are signed by the admin's PRIVATE key (kept on the admin PC only).
 * The app only holds the PUBLIC key, so it can verify codes offline but
 * can't make new ones. Each code is bound to one device ID.
 *
 * Time: the device clock is corrected from a server's HTTPS Date header whenever
 * the app is online. Offline, the app uses the last corrected clock.
 */
object LicenseManager {

    // Paste the line printed by: python license_admin.py keygen
    private const val PUBLIC_KEY_B64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE4QmjU9HZzhIriXEfzE+cfg+pgXRz7u581+7OH2u/RJS/CBVHTjVap62SxS/J/N363z7+9/ozwOVo+J8ACjM6bQ=="

    // Free time on first launch, in seconds. 12 hours = 43200. 0 = no trial.
    private const val TRIAL_SECONDS = 12 * 3600L

    // Set LICENSE_RELEASE_MILLIS to the release time of THIS update (ms since epoch).
    // Installs made before that time are treated as existing users.
    private const val LICENSE_RELEASE_MILLIS = 1799992800000L

    // Shared paid-until date for existing users, in epoch seconds. 0 = no shared date.
    private const val LEGACY_ACCESS_UNTIL_SEC = 0L

    // Any HTTPS server that sends a Date header works.
    private const val TIME_URL = "https://www.google.com/generate_204"

    private const val PREFS = "leonce_license"
    private const val KEY_EXPIRY = "expiry"
    private const val KEY_LAST_SEEN = "last_seen"
    private const val KEY_CLOCK_OFFSET = "clock_offset"
    private const val KEY_TRIAL_DONE = "trial_done"
    private const val KEY_LEGACY_CHECKED = "legacy_checked"
    private const val KEY_USED_CODES = "used_codes"
    private const val MAX_CODE_SECONDS = 20L * 365 * 86_400
    private const val CLOCK_TOLERANCE_SEC = 300L

    private fun deviceNowSec() = System.currentTimeMillis() / 1000

    fun deviceId(context: Context): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Values are encrypted with the Keystore-backed SecureStore, so they can't be edited by hand.
    private fun readLong(context: Context, key: String): Long? =
        prefs(context).getString(key, null)
            ?.let { runCatching { SecureStore.decrypt(it).toLong() }.getOrNull() }

    private fun writeLong(context: Context, key: String, value: Long) {
        prefs(context).edit().putString(key, SecureStore.encrypt(value.toString())).apply()
    }

    /** Device clock plus the offset measured at the last online sync. */
    fun trustedNowSec(context: Context): Long =
        deviceNowSec() + (readLong(context, KEY_CLOCK_OFFSET) ?: 0L)

    /**
     * Text for the settings screen: the end date and days left. Read-only, so it can be
     * called from the UI without changing any stored state.
     */
    fun accessText(context: Context): String {
        val expiry = expiryAt(context)
            ?: return "No access yet. Enter a redeem code on the lock screen to start."
        val date = SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault())
            .format(Date(expiry * 1000))
        val remaining = expiry - trustedNowSec(context)
        if (remaining <= 0) return "Access ended on $date. Enter the new redeem code to continue."
        if (remaining < 86_400) return "Access until $date (less than a day left)"
        val days = ceil(remaining / 86_400.0).toInt()
        return "Access until $date ($days ${if (days == 1) "day" else "days"} left)"
    }

    /** Stored access end time in epoch seconds, or null if no access has been set. */
    fun expiryAt(context: Context): Long? = readLong(context, KEY_EXPIRY)

    /** Reads the server's time from the HTTPS Date header. Returns null if offline. */
    private fun fetchServerTimeSec(): Long? {
        return try {
            val conn = URL(TIME_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "HEAD"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.connect()
            val dateHeader = conn.getHeaderField("Date")
            conn.disconnect()
            dateHeader?.let {
                val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("GMT")
                fmt.parse(it)?.time?.div(1000)
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Corrects the stored clock offset from the server. Returns false if offline. */
    private fun syncClock(context: Context): Boolean {
        val serverSec = fetchServerTimeSec() ?: return false
        writeLong(context, KEY_CLOCK_OFFSET, serverSec - deviceNowSec())
        // The server is the truth, so the recorded "last seen" time is replaced, not kept.
        writeLong(context, KEY_LAST_SEEN, serverSec)
        return true
    }

    /**
     * Everything the lock screen and gate need. Use this from a coroutine.
     * forceSync = true on app launch; false for the periodic check.
     */
    suspend fun checkStatus(context: Context, forceSync: Boolean): LicenseStatus =
        withContext(Dispatchers.IO) {
            if (forceSync) syncClock(context)
            val local = status(context)
            if (local is LicenseStatus.ClockChanged && syncClock(context)) {
                status(context)
            } else {
                local
            }
        }

    /** Local-only check, no network. Safe to call on the main thread. */
    fun status(context: Context): LicenseStatus {
        val now = trustedNowSec(context)

        // Detect the clock being set back to get more days.
        val lastSeen = readLong(context, KEY_LAST_SEEN)
        if (lastSeen != null && now < lastSeen - CLOCK_TOLERANCE_SEC) {
            return LicenseStatus.ClockChanged
        }
        writeLong(context, KEY_LAST_SEEN, maxOf(now, lastSeen ?: now))

        applyLegacyIfNeeded(context)

        // First launch: start the free trial once.
        if (!prefs(context).getBoolean(KEY_TRIAL_DONE, false)) {
            prefs(context).edit().putBoolean(KEY_TRIAL_DONE, true).apply()
            if (TRIAL_SECONDS > 0 && readLong(context, KEY_EXPIRY) == null) {
                writeLong(context, KEY_EXPIRY, now + TRIAL_SECONDS)
            }
        }

        val expiry = readLong(context, KEY_EXPIRY) ?: return LicenseStatus.Unlicensed
        return if (now < expiry) LicenseStatus.Active(expiry) else LicenseStatus.Expired
    }

    /**
     * Existing users (installed before this update) get the shared paid-until date
     * and no trial. Runs once per device. Per-user codes extend from there.
     */
    private fun applyLegacyIfNeeded(context: Context) {
        val p = prefs(context)
        if (p.getBoolean(KEY_LEGACY_CHECKED, false)) return
        p.edit().putBoolean(KEY_LEGACY_CHECKED, true).apply()

        val installed = context.packageManager
            .getPackageInfo(context.packageName, 0).firstInstallTime
        if (installed < LICENSE_RELEASE_MILLIS) {
            p.edit().putBoolean(KEY_TRIAL_DONE, true).apply()
            if (readLong(context, KEY_EXPIRY) == null) {
                writeLong(context, KEY_EXPIRY, LEGACY_ACCESS_UNTIL_SEC)
            }
        }
    }

    /** Returns null on success, or a message for the user. */
    fun redeem(context: Context, code: String): String? {
        return try {
            val parts = code.trim().split(".")
            if (parts.size != 2) return "That code is not valid."

            val payload = Base64.decode(parts[0], Base64.URL_SAFE or Base64.NO_WRAP)
            val signature = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP)

            val publicKey = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY_B64, Base64.DEFAULT)))
            val valid = Signature.getInstance("SHA256withECDSA").run {
                initVerify(publicKey)
                update(payload)
                verify(signature)
            }
            if (!valid) return "That code is not valid."

            val json = JSONObject(String(payload, Charsets.UTF_8))
            if (json.getString("d") != deviceId(context)) {
                return "This code was issued for a different device."
            }
            val seconds = json.getLong("s")
            if (seconds <= 0 || seconds > MAX_CODE_SECONDS) return "That code is not valid."

            // Each signature is unique, so recording it stops the same code being used twice.
            val codeId = MessageDigest.getInstance("SHA-256").digest(signature)
                .joinToString("") { "%02x".format(it) }
            val used = usedCodeIds(context)
            if (codeId in used) return "This code has already been used."

            // The clock starts now, when the user redeems, not when the code was made.
            // Time still left is kept, so a renewal code adds to it.
            val now = trustedNowSec(context)
            val currentExpiry = readLong(context, KEY_EXPIRY) ?: 0L
            writeLong(context, KEY_EXPIRY, maxOf(now, currentExpiry) + seconds)
            saveUsedCodeIds(context, used + codeId)
            null
        } catch (e: Exception) {
            "That code is not valid."
        }
    }

    private fun usedCodeIds(context: Context): Set<String> =
        prefs(context).getString(KEY_USED_CODES, null)
            ?.let { runCatching { SecureStore.decrypt(it) }.getOrNull() }
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

    private fun saveUsedCodeIds(context: Context, ids: Set<String>) {
        prefs(context).edit()
            .putString(KEY_USED_CODES, SecureStore.encrypt(ids.joinToString(",")))
            .apply()
    }
}
