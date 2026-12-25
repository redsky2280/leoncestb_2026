package com.example.leoncestb

import org.json.JSONArray
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** The local network service that receiving devices advertise. */
const val TRANSFER_SERVICE_TYPE = "_leonceSTB._tcp."

private val mainHandler = Handler(Looper.getMainLooper())

/** A playlist as sent between devices. The playlist file (for a file-based M3U) stays on the sending device. */
object AccountJson {
    fun toJson(a: PortalAccount): JSONObject = JSONObject()
        .put("name", a.name)
        .put("portalUrl", a.portalUrl)
        .put("macAddress", a.macAddress)
        .put("type", a.type)
        .put("username", a.username)
        .put("password", a.password)
        .put("playlistUrl", a.playlistUrl)
        .put("expiresAt", a.expiresAt)

    /** A new id on this device, and never active until the user chooses it. */
    fun fromJson(o: JSONObject): PortalAccount = PortalAccount(
        id = UUID.randomUUID().toString(),
        name = o.optString("name"),
        portalUrl = o.optString("portalUrl"),
        macAddress = o.optString("macAddress"),
        isActive = false,
        type = o.optString("type", AccountType.STALKER),
        username = o.optString("username"),
        password = o.optString("password"),
        playlistUrl = o.optString("playlistUrl"),
        playlistFile = "",
        expiresAt = o.optLong("expiresAt", 0L)
    )
}

private fun multicastLock(context: Context): WifiManager.MulticastLock? = try {
    (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
        .createMulticastLock("leonceSTB-transfer")
        .apply { setReferenceCounted(false) }
} catch (e: SecurityException) {
    null
}

/**
 * The receiving side. Advertises this device on the Wi-Fi and waits for one playlist.
 * The sender must send the 4-digit code shown here, so only someone who can see the screen can add a playlist.
 */
class TransferReceiver(private val context: Context, private val onAdded: (PortalAccount) -> Unit) {

    val code: String = "%04d".format(Random.nextInt(10000))

    /** The address the sender can type if discovery does not find this TV: IP:port. Set when receiving starts. */
    var address: String = ""
        private set

    private val appContext = context.applicationContext
    private var server: ServerSocket? = null
    private var nsd: NsdManager? = null
    private var registration: NsdManager.RegistrationListener? = null
    private val lock = multicastLock(appContext)

    fun start() {
        lock?.acquire()
        val sock = ServerSocket(0)
        server = sock
        address = "${localIp()}:${sock.localPort}"

        Thread {
            while (!sock.isClosed) {
                val client = try {
                    sock.accept()
                } catch (e: Exception) {
                    break
                }
                Thread { handle(client) }.start()
            }
        }.apply { isDaemon = true }.start()

        val manager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
        nsd = manager
        val info = NsdServiceInfo().apply {
            serviceName = "LeonceSTB ${Build.MODEL}".take(60)
            serviceType = TRANSFER_SERVICE_TYPE
            port = sock.localPort
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        registration = listener
        manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun localIp(): String = try {
        java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
            .flatMap { java.util.Collections.list(it.inetAddresses) }
            .firstOrNull { !it.isLoopbackAddress && it is java.net.Inet4Address }
            ?.hostAddress ?: "unknown"
    } catch (e: Exception) {
        "unknown"
    }

    fun stop() {
        runCatching { registration?.let { nsd?.unregisterService(it) } }
        runCatching { server?.close() }
        runCatching { lock?.release() }
        registration = null
        server = null
    }

    private fun handle(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 10_000
            val input = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val requestLine = input.readLine() ?: return
            val headers = HashMap<String, String>()
            while (true) {
                val line = input.readLine() ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
            }

            val length = headers["content-length"]?.toIntOrNull() ?: 0
            val buffer = CharArray(length)
            var read = 0
            while (read < length) {
                val n = input.read(buffer, read, length - read)
                if (n < 0) break
                read += n
            }
            val body = String(buffer, 0, read)
            val out = socket.getOutputStream()

            when {
                !requestLine.startsWith("POST /send ") ->
                    reply(out, 404, "{\"ok\":false,\"error\":\"Not found\"}")

                headers["x-code"] != code ->
                    reply(out, 403, "{\"ok\":false,\"error\":\"The code is wrong. Check the code on this device.\"}")

                else -> {
                    val account = try {
                        AccountJson.fromJson(JSONObject(body))
                    } catch (e: Exception) {
                        null
                    }
                    if (account == null || account.name.isBlank() ||
                        (account.portalUrl.isBlank() && account.playlistUrl.isBlank())
                    ) {
                        reply(out, 400, "{\"ok\":false,\"error\":\"That playlist could not be read.\"}")
                    } else {
                        // Save and tell the screen on the main thread.
                        WatchStore(context).addFavourites(favouritesFromJson(JSONObject(body), account.id))
                        mainHandler.post { onAdded(account) }
                        reply(
                            out, 200,
                            JSONObject()
                                .put("ok", true)
                                .put("device", Build.MODEL)
                                .put("name", account.name)
                                .toString()
                        )
                    }
                }
            }
        }
    }

    private fun reply(out: OutputStream, status: Int, json: String) {
        val text = when (status) {
            200 -> "OK"
            403 -> "Forbidden"
            404 -> "Not Found"
            else -> "Bad Request"
        }
        val bytes = json.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status $text\r\nContent-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }
}

/** A receiving device found on the Wi-Fi. */
data class FoundDevice(val name: String, val host: String, val port: Int)

/**
 * Finds receiving devices on the Wi-Fi. Every step is guarded: if the search cannot run,
 * [problem] says why, and the screen shows it instead of closing the app.
 */
class DeviceFinder(context: Context, private val onFound: (FoundDevice) -> Unit) {

    private val appContext = context.applicationContext
    private val nsd: NsdManager? = try {
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    } catch (e: Exception) {
        null
    }
    private val lock = multicastLock(appContext)
    private var listener: NsdManager.DiscoveryListener? = null

    /** Why the search could not run, or an empty string. */
    var problem: String = ""

    /** Returns false if the search could not start; [problem] then says why. */
    fun start(): Boolean {
        stop()
        val manager = nsd
        if (manager == null) {
            problem = "Searching for devices is not available on this device."
            return false
        }
        problem = ""
        return try {
            runCatching { lock?.acquire() }
            val l = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    problem = "Could not search the Wi-Fi (code $errorCode). Check that you are on Wi-Fi."
                    stop()
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onServiceLost(info: NsdServiceInfo) {}
                override fun onServiceFound(info: NsdServiceInfo) {
                    if (info.serviceName.startsWith("LeonceSTB")) resolve(info)
                }
            }
            listener = l
            manager.discoverServices(TRANSFER_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l)
            true
        } catch (e: Exception) {
            problem = e.message ?: "Could not search the Wi-Fi."
            stop()
            false
        }
    }

    private fun resolve(info: NsdServiceInfo) {
        val manager = nsd ?: return
        try {
            manager.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress ?: return
                    val device = FoundDevice(info.serviceName, host, info.port)
                    mainHandler.post { onFound(device) }
                }
            })
        } catch (e: Exception) {
            // Android resolves one device at a time. A device that is missed here appears on the next search.
        }
    }

    fun stop() {
        val manager = nsd
        listener?.let { l -> runCatching { manager?.stopServiceDiscovery(l) } }
        listener = null
        runCatching { lock?.release() }
    }
}

/** The sending side: sends one playlist to a found device with its code. */
object TransferSender {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Returns the receiving device's name. Throws with the reason if it failed. */
    suspend fun send(device: FoundDevice, code: String, account: PortalAccount, favourites: List<HomeItem> = emptyList()): String =
        withContext(Dispatchers.IO) {
            val body = AccountJson.toJson(account).put("favourites", favouritesToJson(favourites)).toString()
                .toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("http://${device.host}:${device.port}/send")
                .header("X-Code", code)
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                if (!response.isSuccessful) {
                    throw Exception(json?.optString("error").orEmpty().ifBlank { "Could not send the playlist." })
                }
                json?.optString("device").orEmpty().ifBlank { device.name }
            }
        }
}

/** The favourites sent with a playlist. */
fun favouritesToJson(items: List<HomeItem>): JSONArray {
    val arr = JSONArray()
    items.forEach { item ->
        arr.put(
            JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("thumb", item.thumb)
                put("kind", item.kind)
                put("cmd", item.cmd)
                put("season", item.season)
                put("seasonCmd", item.seasonCmd)
                put("desc", item.description)
            }
        )
    }
    return arr
}

/** The favourites received with a playlist, tagged with the playlist's id on this device. */
fun favouritesFromJson(root: JSONObject, accountId: String): List<HomeItem> {
    val arr = root.optJSONArray("favourites") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        HomeItem(
            id = o.optString("id"),
            title = o.optString("title"),
            thumb = o.optString("thumb"),
            kind = o.optString("kind"),
            cmd = o.optString("cmd"),
            season = o.optString("season"),
            seasonCmd = o.optString("seasonCmd"),
            description = o.optString("desc"),
            accountId = accountId
        )
    }
}
