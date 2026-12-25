package com.example.leoncestb

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val MONTHLY_PRICE_TZS = 18_000
const val MONTHLY_PLAN = "monthly"

enum class PaymentMode(val label: String, val hint: String) {
    SELCOM_NUMBER("Selcom", "Pay to the Selcom number and enter your reference."),
    CARD("Visa card", "Pay by card on the secure checkout page.");

    companion object {
        fun fromKey(key: String?): PaymentMode =
            values().firstOrNull { it.name == key } ?: SELCOM_NUMBER
    }
}

/** Remembers the chosen payment mode on this device. */
object PaymentPrefs {
    private const val PREFS = "leonce_payment"
    private const val KEY_MODE = "mode"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mode(context: Context): PaymentMode =
        PaymentMode.fromKey(prefs(context).getString(KEY_MODE, null))

    fun saveMode(context: Context, mode: PaymentMode) {
        prefs(context).edit().putString(KEY_MODE, mode.name).apply()
    }

    /** Android TV is detected automatically. It shows the QR code instead of the payment modes. */
    fun isTelevision(context: Context): Boolean =
        context.packageManager.hasSystemFeature("android.software.leanback")
}

/** Payment modes (Selcom number or Visa card). The pay button opens the payment guide on top of Settings. */
@Composable
fun PaymentModesCard(
    onPaid: () -> Unit,
    containerColor: Color = AppTheme.panel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(PaymentPrefs.mode(context)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var selcomRef by remember { mutableStateOf<String?>(null) }
    var showGuide by remember { mutableStateOf(false) }

    fun start(selected: PaymentMode) {
        busy = true
        message = "Starting payment…"
        scope.launch {
            val outcome = runPayment(context, selected, { message = it }, { selcomRef = it })
            message = outcome.message
            busy = false
            if (outcome.unlocked) {
                showGuide = false
                onPaid()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text(
            "Payment modes",
            color = Color(0xFFF5F8FF),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Monthly access: TZS ${"%,d".format(MONTHLY_PRICE_TZS)} for 30 days.",
            color = Color(0xFF8C9BB2),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))

        PaymentMode.values().forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !busy) {
                        mode = option
                        PaymentPrefs.saveMode(context, option)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = mode == option, onClick = null, enabled = !busy)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        option.label,
                        color = Color(0xFFF5F8FF),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(option.hint, color = Color(0xFF8C9BB2), fontSize = 12.sp)
                }
            }
        }

        if (mode == PaymentMode.SELCOM_NUMBER) {
            Spacer(Modifier.height(8.dp))
            SelcomPayToCard(reference = selcomRef, containerColor = containerColor)
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                showGuide = true
                if (!busy) start(PaymentMode.SELCOM_NUMBER)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Please wait…" else "Click here to Pay TZS ${"%,d".format(MONTHLY_PRICE_TZS)}")
        }

        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Color(0xFF8C9BB2), fontSize = 13.sp)
        }
    }

    if (showGuide) {
        PaymentGuideDialog(
            reference = selcomRef,
            status = message,
            onClose = { showGuide = false },
            onCardCheckout = { start(PaymentMode.CARD) }
        )
    }
}

/** Selcom number payment: the number to pay, and the reference the customer must enter. */
@Composable
fun SelcomPayToCard(reference: String?, containerColor: Color = AppTheme.panel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color(0xFFF5C75A), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("S", color = Color(0xFF07111F), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Pay with Selcom", color = Color(0xFFF5F8FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Pay to this number from your mobile money", color = Color(0xFF8C9BB2), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("PAY TO", color = Color(0xFF8C9BB2), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(
            PaymentApi.SELCOM_PAY_TO,
            color = AppTheme.accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        reference?.let {
            Spacer(Modifier.height(10.dp))
            Text("REFERENCE (enter exactly)", color = Color(0xFF8C9BB2), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(
                it,
                color = Color(0xFFF5C75A),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

internal class PaymentOutcome(val message: String, val unlocked: Boolean)

/**
 * Starts the selected payment and waits for the backend to confirm it.
 * Selcom: shows the number and reference, then waits for the matching payment.
 * Card: opens the checkout page, then waits.
 * On success the backend returns a signed redeem code, which the app redeems with LicenseManager.redeem().
 */
internal suspend fun runPayment(
    context: Context,
    mode: PaymentMode,
    onStatus: (String) -> Unit,
    onReference: (String) -> Unit
): PaymentOutcome {
    val deviceId = LicenseManager.deviceId(context)
    return withContext(Dispatchers.IO) {
        try {
            if (mode == PaymentMode.SELCOM_NUMBER) {
                val txRef = PaymentApi.initSelcomNumber(deviceId, MONTHLY_PLAN)
                withContext(Dispatchers.Main) {
                    onReference(txRef)
                    onStatus(
                        "Pay TZS ${"%,d".format(MONTHLY_PRICE_TZS)} to Selcom number " +
                            "${PaymentApi.SELCOM_PAY_TO}. Enter the reference shown exactly. Keep this screen open."
                    )
                }
                return@withContext pollForRedeem(context, txRef)
            }

            val started = PaymentApi.initCard(deviceId, MONTHLY_PLAN)
            withContext(Dispatchers.Main) {
                onStatus("Complete the card payment on the secure checkout page. Keep this screen open.")
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(started.checkoutUrl)))
            }
            pollForRedeem(context, started.txRef)
        } catch (e: Exception) {
            PaymentOutcome("Could not start payment. Check your connection.", false)
        }
    }
}
