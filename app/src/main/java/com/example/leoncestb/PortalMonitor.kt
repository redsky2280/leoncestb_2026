package com.example.leoncestb

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.pow

/** The health of one saved portal, as shown in the portal management screen. */
enum class PortalStatus(val label: String) {
    ONLINE("Online"),
    OFFLINE("Offline"),
    CHECKING("Checking"),
    AUTH_FAILED("Authentication Failed"),
    EXPIRED("Expired"),
    EXPIRY_UNKNOWN("Expiry Unknown"),
    ERROR("Error")
}

/** Where a subscription stands against its expiry date. */
enum class ExpiryState(val label: String) {
    ACTIVE("Active"),
    EXPIRING_SOON("Expiring Soon"),
    EXPIRED("Expired"),
    UNKNOWN("Expiry Unknown")
}

/** Whether the expiry date came from the provider or was typed in by the user. */
enum class ExpirySource(val label: String) {
    PROVIDER("Provider"),
    MANUAL("Manual"),
    NONE("Not available")
}

/**
 * Everything known about one portal's health. Kept in its own store, so the saved
 * portal credentials are never touched by monitoring.
 */
data class PortalHealthRecord(
    val portalId: String,
    val status: PortalStatus = PortalStatus.CHECKING,
    val authOk: Boolean = false,
    /** Provider-reported expiry in epoch seconds: -1 unlimited, 0 not provided. */
    val providerExpiry: Long = 0L,
    /** User-entered expiry in epoch seconds, kept separate from the provider value. */
    val manualExpiry: Long = 0L,
    val lastSuccessAt: Long = 0L,
    val lastFailureAt: Long = 0L,
    val responseMs: Long = 0L,
    val consecutiveFailures: Int = 0,
    val lastCheckedAt: Long = 0L,
    val nextCheckAt: Long = 0L,
    val internetDown: Boolean = false,
    val recovered: Boolean = false,
    val message: String = ""
)

/** Expiry classification and formatting. Never invents a date the provider did not give. */
object PortalExpiryManager {

    const val SOON_DAYS = 7

    /** The date to show: provider value first, then a manual entry, else unknown. */
    fun effectiveExpiry(record: PortalHealthRecord): Long = when {
        record.providerExpiry == -1L -> -1L
        record.providerExpiry > 0L -> record.providerExpiry
        record.manualExpiry > 0L -> record.manualExpiry
        else -> 0L
    }

    fun source(record: PortalHealthRecord): ExpirySource = when {
        record.providerExpiry == -1L || record.providerExpiry > 0L -> ExpirySource.PROVIDER
        record.manualExpiry > 0L -> ExpirySource.MANUAL
        else -> ExpirySource.NONE
    }

    fun state(record: PortalHealthRecord, nowSec: Long): ExpiryState {
        val expiry = effectiveExpiry(record)
        if (expiry == -1L) return ExpiryState.ACTIVE
        if (expiry <= 0L) return ExpiryState.UNKNOWN
        if (nowSec >= expiry) return ExpiryState.EXPIRED
        val days = ceil((expiry - nowSec) / 86_400.0).toInt()
        return if (days <= SOON_DAYS) ExpiryState.EXPIRING_SOON else ExpiryState.ACTIVE
    }

    /** Days left, -1 for unlimited, null when the expiry is unknown. */
    fun remainingDays(record: PortalHealthRecord, nowSec: Long): Int? {
        val expiry = effectiveExpiry(record)
        if (expiry == -1L) return -1
        if (expiry <= 0L) return null
        return ceil((expiry - nowSec) / 86_400.0).toInt().coerceAtLeast(0)
    }

    /** A readable date in the device's local timezone, e.g. "15 January 2027". */
    fun formatDate(epochSec: Long): String =
        SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(epochSec * 1000))

    fun remainingLabel(record: PortalHealthRecord, nowSec: Long): String {
        val days = remainingDays(record, nowSec) ?: return "Not available"
        if (days == -1) return "Unlimited"
        if (days == 0) return "Expires today"
        return if (days == 1) "1 day left" else "$days days left"
    }
}

/** On-screen notices only. Nothing here posts a system notification. */
data class PortalNotice(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val actionPortalId: String? = null,
    val kind: String = "info"
)

object PortalNotificationManager {

    val notices = mutableStateListOf<PortalNotice>()
    private var nextId = 1L

    fun post(
        text: String,
        actionLabel: String? = null,
        actionPortalId: String? = null,
        kind: String = "info"
    ) {
        if (notices.any { it.text == text }) return
        notices.add(PortalNotice(nextId++, text, actionLabel, actionPortalId, kind))
        while (notices.size > 4) notices.removeAt(0)
    }

    fun dismiss(id: Long) {
        notices.removeAll { it.id == id }
    }

    fun clear() {
        notices.clear()
    }
}

/**
 * Checks every saved portal, including the ones that are not selected, and keeps
 * a record of the result. Uses backoff so an unreachable server is not hammered.
 */
object PortalHealthMonitor {

    private const val PREFS = "leonce_portal_health"
    private const val SUCCESS_INTERVAL_MS = 5 * 60 * 1000L
    private const val MAX_BACKOFF_MS = 30 * 60 * 1000L
    private const val WORK_NAME = "portal_health_monitor"

    val records = mutableStateMapOf<String, PortalHealthRecord>()

    private var loaded = false
    private var loopJob: Job? = null
    private val mutex = Mutex()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private data class Probe(
        val status: PortalStatus,
        val authOk: Boolean = false,
        val providerExpiry: Long = 0L,
        val responseMs: Long = 0L,
        val internetDown: Boolean = false,
        val message: String = ""
    )

    fun load(context: Context) {
        if (loaded) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = runCatching { JSONObject(prefs.getString("records", "{}") ?: "{}") }.getOrNull()
        all?.keys()?.forEach { id ->
            all.optJSONObject(id)?.let { records[id] = fromJson(id, it) }
        }
        loaded = true
    }

    fun recordFor(id: String): PortalHealthRecord? = records[id]

    /** True when the device has a usable internet connection. */
    fun hasInternet(context: Context): Boolean {
        return try {
            val manager = context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            true
        }
    }

    /** Checks one portal. Skips the request when the next check is not due yet, unless forced. */
    suspend fun check(
        context: Context,
        account: PortalAccount,
        force: Boolean = false
    ): PortalHealthRecord {
        return mutex.withLock {
        load(context)
        val now = System.currentTimeMillis()
        val prev = records[account.id] ?: PortalHealthRecord(portalId = account.id)
        if (!force && prev.lastCheckedAt > 0L && now < prev.nextCheckAt) return@withLock prev

        records[account.id] = prev.copy(status = PortalStatus.CHECKING)

        val probe = probe(context, account)
        val nowSec = now / 1000

        val base = prev.copy(
            providerExpiry = if (probe.providerExpiry != 0L) probe.providerExpiry else prev.providerExpiry,
            authOk = probe.authOk,
            responseMs = probe.responseMs,
            lastCheckedAt = now,
            internetDown = probe.internetDown,
            message = probe.message
        )

        val expiryState = PortalExpiryManager.state(base, nowSec)
        val status = when {
            probe.status != PortalStatus.ONLINE -> probe.status
            expiryState == ExpiryState.EXPIRED -> PortalStatus.EXPIRED
            expiryState == ExpiryState.UNKNOWN -> PortalStatus.EXPIRY_UNKNOWN
            else -> PortalStatus.ONLINE
        }

        val reachable = status == PortalStatus.ONLINE ||
            status == PortalStatus.EXPIRY_UNKNOWN ||
            status == PortalStatus.EXPIRED

        val failures = if (reachable) 0 else prev.consecutiveFailures + 1
        val waitMs = if (reachable) SUCCESS_INTERVAL_MS else backoffMs(failures)
        val recovered = reachable && prev.lastCheckedAt > 0L &&
            (prev.status == PortalStatus.OFFLINE ||
                prev.status == PortalStatus.ERROR ||
                prev.status == PortalStatus.AUTH_FAILED)

        val record = base.copy(
            status = status,
            consecutiveFailures = failures,
            lastSuccessAt = if (reachable) now else prev.lastSuccessAt,
            lastFailureAt = if (reachable) prev.lastFailureAt else now,
            nextCheckAt = now + waitMs,
            recovered = recovered
        )

        records[account.id] = record
        persist(context, record)
        PortalRecoveryManager.onChecked(context, account, prev, record)
        record
        }
    }

    /** Checks every saved portal now. */
    suspend fun checkAll(context: Context, force: Boolean = true) {
        load(context)
        PortalStorage(context).getPortals().forEach { account ->
            runCatching { check(context, account, force) }
        }
    }

    /** Stores a user-entered expiry date, kept apart from the provider value. */
    fun setManualExpiry(context: Context, portalId: String, epochSec: Long) {
        load(context)
        val prev = records[portalId] ?: PortalHealthRecord(portalId = portalId)
        val updated = prev.copy(manualExpiry = epochSec)
        val nowSec = System.currentTimeMillis() / 1000
        val expiryState = PortalExpiryManager.state(updated, nowSec)
        val status = when (prev.status) {
            PortalStatus.ONLINE, PortalStatus.EXPIRY_UNKNOWN, PortalStatus.EXPIRED -> when (expiryState) {
                ExpiryState.EXPIRED -> PortalStatus.EXPIRED
                ExpiryState.UNKNOWN -> PortalStatus.EXPIRY_UNKNOWN
                else -> PortalStatus.ONLINE
            }
            else -> prev.status
        }
        val record = updated.copy(status = status)
        records[portalId] = record
        persist(context, record)
    }

    /** Starts the in-app monitoring loop. Safe to call more than once. */
    fun start(context: Context, scope: CoroutineScope) {
        if (loopJob?.isActive == true) return
        load(context)
        val appContext = context.applicationContext
        loopJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                val accounts = PortalStorage(appContext).getPortals()
                accounts.forEach { account ->
                    runCatching { check(appContext, account) }
                }
                delay(20_000L)
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    /** A background job that keeps the records fresh while the app is closed. */
    fun scheduleBackground(context: Context) {
        val request = PeriodicWorkRequestBuilder<PortalMonitorWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun backoffMs(failures: Int): Long {
        val step = (failures - 1).coerceIn(0, 5)
        return (60_000L * 2.0.pow(step)).toLong().coerceAtMost(MAX_BACKOFF_MS)
    }

    private suspend fun probe(context: Context, account: PortalAccount): Probe =
        withContext(Dispatchers.IO) {
            if (!hasInternet(context)) {
                return@withContext Probe(
                    PortalStatus.OFFLINE,
                    internetDown = true,
                    message = "No internet connection"
                )
            }
            when (account.type) {
                AccountType.STALKER -> probeStalker(account)
                AccountType.XTREAM -> probeXtream(account)
                AccountType.M3U -> probeM3u(account)
                else -> Probe(PortalStatus.ERROR, message = "Unknown account type")
            }
        }

    private suspend fun probeStalker(account: PortalAccount): Probe {
        val start = System.nanoTime()
        val auth = PortalAuthenticator().handshake(account)
        val ms = (System.nanoTime() - start) / 1_000_000L

        if (!auth.success) {
            val status = when {
                auth.networkError -> PortalStatus.OFFLINE
                auth.httpCode == 401 || auth.httpCode == 403 -> PortalStatus.AUTH_FAILED
                auth.httpCode >= 500 -> PortalStatus.ERROR
                auth.httpCode in 200..299 -> PortalStatus.AUTH_FAILED
                else -> PortalStatus.ERROR
            }
            return Probe(status, responseMs = ms, message = auth.message)
        }

        val expiry = runCatching { AccountConnect.expiry(account, auth.token) }.getOrDefault(0L)
        return Probe(
            PortalStatus.ONLINE,
            authOk = true,
            providerExpiry = expiry,
            responseMs = ms,
            message = "Portal responded"
        )
    }

    private fun probeXtream(account: PortalAccount): Probe {
        val start = System.nanoTime()
        return try {
            val url = "${account.portalUrl.trimEnd('/')}/player_api.php".toHttpUrl().newBuilder()
                .addQueryParameter("username", account.username)
                .addQueryParameter("password", account.password)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                val ms = (System.nanoTime() - start) / 1_000_000L
                if (!resp.isSuccessful) {
                    val status = if (resp.code == 401 || resp.code == 403) {
                        PortalStatus.AUTH_FAILED
                    } else {
                        PortalStatus.ERROR
                    }
                    return Probe(status, responseMs = ms, message = "Server returned HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val info = JSONObject(body).optJSONObject("user_info")
                    ?: return Probe(
                        PortalStatus.AUTH_FAILED,
                        responseMs = ms,
                        message = "Login failed: check the username and password"
                    )
                if (info.optString("auth") != "1") {
                    return Probe(
                        PortalStatus.AUTH_FAILED,
                        responseMs = ms,
                        message = "Login failed: check the username and password"
                    )
                }
                val expiry = when (val exp = info.opt("exp_date")) {
                    null, JSONObject.NULL -> -1L
                    is Number -> exp.toLong()
                    is String -> exp.toLongOrNull() ?: 0L
                    else -> 0L
                }
                Probe(
                    PortalStatus.ONLINE,
                    authOk = true,
                    providerExpiry = expiry,
                    responseMs = ms,
                    message = "Portal responded"
                )
            }
        } catch (e: Exception) {
            Probe(PortalStatus.OFFLINE, message = "Connection failed: ${e.message ?: "network error"}")
        }
    }

    private suspend fun probeM3u(account: PortalAccount): Probe {
        val start = System.nanoTime()
        val problem = AccountConnect.check(account)
        val ms = (System.nanoTime() - start) / 1_000_000L
        if (problem != null) {
            val status = if (problem.contains("HTTP 401") || problem.contains("HTTP 403")) {
                PortalStatus.AUTH_FAILED
            } else {
                PortalStatus.OFFLINE
            }
            return Probe(status, responseMs = ms, message = problem)
        }
        val expiry = runCatching { AccountConnect.expiry(account) }.getOrDefault(0L)
        return Probe(
            PortalStatus.ONLINE,
            authOk = true,
            providerExpiry = expiry,
            responseMs = ms,
            message = "Playlist responded"
        )
    }

    private fun persist(context: Context, record: PortalHealthRecord) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = runCatching { JSONObject(prefs.getString("records", "{}") ?: "{}") }
            .getOrElse { JSONObject() }
        all.put(record.portalId, toJson(record))
        prefs.edit().putString("records", all.toString()).apply()
    }

    private fun toJson(r: PortalHealthRecord): JSONObject = JSONObject().apply {
        put("status", r.status.name)
        put("authOk", r.authOk)
        put("providerExpiry", r.providerExpiry)
        put("manualExpiry", r.manualExpiry)
        put("lastSuccessAt", r.lastSuccessAt)
        put("lastFailureAt", r.lastFailureAt)
        put("responseMs", r.responseMs)
        put("consecutiveFailures", r.consecutiveFailures)
        put("lastCheckedAt", r.lastCheckedAt)
        put("nextCheckAt", r.nextCheckAt)
        put("internetDown", r.internetDown)
        put("message", r.message)
    }

    private fun fromJson(id: String, json: JSONObject): PortalHealthRecord = PortalHealthRecord(
        portalId = id,
        status = runCatching { PortalStatus.valueOf(json.optString("status", "CHECKING")) }
            .getOrDefault(PortalStatus.CHECKING),
        authOk = json.optBoolean("authOk", false),
        providerExpiry = json.optLong("providerExpiry", 0L),
        manualExpiry = json.optLong("manualExpiry", 0L),
        lastSuccessAt = json.optLong("lastSuccessAt", 0L),
        lastFailureAt = json.optLong("lastFailureAt", 0L),
        responseMs = json.optLong("responseMs", 0L),
        consecutiveFailures = json.optInt("consecutiveFailures", 0),
        lastCheckedAt = json.optLong("lastCheckedAt", 0L),
        nextCheckAt = json.optLong("nextCheckAt", 0L),
        internetDown = json.optBoolean("internetDown", false),
        message = json.optString("message", "")
    )
}

/**
 * Watches the selected portal. When it goes down it keeps checking with backoff,
 * tells the user when it recovers, and offers a healthy alternative. It never
 * switches portals on its own.
 */
object PortalRecoveryManager {

    /** The portal the user was on before switching away, so we can offer to switch back. */
    var originalPortalId: String? = null

    fun onChecked(
        context: Context,
        account: PortalAccount,
        prev: PortalHealthRecord,
        record: PortalHealthRecord
    ) {
        val accounts = PortalStorage(context).getPortals()
        val selected = accounts.firstOrNull { it.isActive }
        val wasOnline = prev.status == PortalStatus.ONLINE || prev.status == PortalStatus.EXPIRY_UNKNOWN
        val isOnline = record.status == PortalStatus.ONLINE || record.status == PortalStatus.EXPIRY_UNKNOWN

        if (selected?.id == account.id) {
            if (wasOnline && record.status == PortalStatus.OFFLINE) {
                PortalNotificationManager.post(
                    "Your selected portal is currently offline. Checking connection...",
                    kind = "warning"
                )
            }
            if (record.recovered) {
                PortalNotificationManager.post(
                    "Your portal connection has been restored.",
                    kind = "success"
                )
            }
            if (record.status == PortalStatus.OFFLINE) {
                val alternative = accounts.firstOrNull { it.id != account.id && isHealthy(it.id) }
                if (alternative != null) {
                    PortalNotificationManager.post(
                        "Another saved portal is online. Would you like to switch?",
                        actionLabel = "Switch to ${alternative.name}",
                        actionPortalId = alternative.id,
                        kind = "offer"
                    )
                }
            }
        }

        if (account.id == originalPortalId && isOnline && selected?.id != originalPortalId) {
            PortalNotificationManager.post(
                "Your original portal is back online. Would you like to switch back?",
                actionLabel = "Switch back",
                actionPortalId = account.id,
                kind = "offer"
            )
        }

        // Expiry notices for the portal the user is on.
        if (selected?.id == account.id) {
            val nowSec = System.currentTimeMillis() / 1000
            val expiryState = PortalExpiryManager.state(record, nowSec)
            val prevExpiryState = PortalExpiryManager.state(prev, nowSec)
            if (expiryState == ExpiryState.EXPIRED && prevExpiryState != ExpiryState.EXPIRED) {
                val date = PortalExpiryManager.effectiveExpiry(record)
                    .takeIf { it > 0L }
                    ?.let { PortalExpiryManager.formatDate(it) }
                PortalNotificationManager.post(
                    if (date != null) "This portal subscription expired on $date."
                    else "This portal subscription has expired.",
                    kind = "warning"
                )
            }
            if (expiryState == ExpiryState.EXPIRING_SOON && prevExpiryState != ExpiryState.EXPIRING_SOON) {
                val days = PortalExpiryManager.remainingDays(record, nowSec) ?: 0
                PortalNotificationManager.post(
                    "Your subscription expires in $days days.",
                    kind = "warning"
                )
            }
            if (expiryState == ExpiryState.UNKNOWN && prevExpiryState != ExpiryState.UNKNOWN) {
                PortalNotificationManager.post(
                    "Subscription expiry information is unavailable for this portal.",
                    kind = "info"
                )
            }
        }
    }

    private fun isHealthy(id: String): Boolean {
        val record = PortalHealthMonitor.records[id] ?: return false
        return record.status == PortalStatus.ONLINE || record.status == PortalStatus.EXPIRY_UNKNOWN
    }
}

/** Switches the active portal only when the user asks for it. */
object PortalSwitchController {

    fun switchTo(context: Context, portalId: String) {
        val storage = PortalStorage(context)
        val accounts = storage.getPortals()
        val current = accounts.firstOrNull { it.isActive }
        if (current?.id == portalId) return
        if (current != null) PortalRecoveryManager.originalPortalId = current.id
        accounts.forEach { portal ->
            storage.savePortal(portal.copy(isActive = portal.id == portalId))
        }
        AccountMenu.version++
        val name = accounts.firstOrNull { it.id == portalId }?.name ?: "portal"
        PortalNotificationManager.post("Switched to $name.", kind = "info")
    }
}

/** Keeps the health records fresh while the app is closed. */
class PortalMonitorWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val ctx = applicationContext
        PortalHealthMonitor.load(ctx)
        val accounts = PortalStorage(ctx).getPortals()
        kotlinx.coroutines.runBlocking {
            accounts.forEach { account ->
                runCatching { PortalHealthMonitor.check(ctx, account, force = true) }
            }
        }
        return Result.success()
    }
}
