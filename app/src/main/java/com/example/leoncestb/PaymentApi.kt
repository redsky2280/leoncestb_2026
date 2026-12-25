package com.example.leoncestb

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the watchit-backend payment endpoints.
 * Call these from a background thread only (Dispatchers.IO).
 */
object PaymentApi {

    // Your backend's public HTTPS address, without a trailing slash.
    private const val BASE_URL = "https://api.yourdomain.co.tz"
    private const val TIMEOUT_MS = 15_000

    /** Selcom number customers pay to for the monthly plan. */
    const val SELCOM_PAY_TO = "5525104787693"

    data class Started(val txRef: String, val checkoutUrl: String)
    data class Status(val status: String, val redeemCode: String?)

    /** Card payment through the hosted checkout page. */
    fun initCard(deviceId: String, plan: String): Started =
        startCheckout(deviceId, plan, "card")

    /** Hosted checkout link for the QR code on Android TV. */
    fun initWeb(deviceId: String, plan: String): Started =
        startCheckout(deviceId, plan, "web")

    /** Creates a pending Selcom number payment. Returns the reference the customer must enter. */
    fun initSelcomNumber(deviceId: String, plan: String): String {
        val body = JSONObject()
            .put("device_id", deviceId)
            .put("plan", plan)
            .put("method", "selcom_number")
        val json = request("POST", "$BASE_URL/payments/init", body.toString())
        return json.getString("tx_ref")
    }

    fun paymentStatus(txRef: String): Status {
        val json = request("GET", "$BASE_URL/payments/status/$txRef", null)
        return Status(json.getString("status"), json.optString("redeem_code").ifBlank { null })
    }

    private fun startCheckout(deviceId: String, plan: String, method: String): Started {
        val body = JSONObject()
            .put("device_id", deviceId)
            .put("plan", plan)
            .put("method", method)
        val json = request("POST", "$BASE_URL/payments/init", body.toString())
        return Started(json.getString("tx_ref"), json.getString("checkout_url"))
    }

    private fun request(method: String, url: String, body: String?): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }
}
