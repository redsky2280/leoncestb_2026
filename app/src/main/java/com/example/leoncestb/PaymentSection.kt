package com.example.leoncestb

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Payment area on every device: one button that opens the full-screen payment dialog,
 * where the payment modes are shown.
 */
@Composable
fun PaymentSection(onPaid: () -> Unit, containerColor: Color = AppTheme.panel) {
    PayButtonCard(onPaid = onPaid, containerColor = containerColor)
}

/** One button that opens the full-screen payment dialog. */
@Composable
fun PayButtonCard(onPaid: () -> Unit, containerColor: Color = AppTheme.panel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reference by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showGuide by remember { mutableStateOf(false) }

    fun start(selected: PaymentMode) {
        busy = true
        message = "Starting payment…"
        scope.launch {
            val outcome = runPayment(context, selected, { message = it }, { reference = it })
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
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = {
                showGuide = true
                if (!busy) start(PaymentMode.SELCOM_NUMBER)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (busy) "Please wait…" else "Click here to Pay TZS ${"%,d".format(MONTHLY_PRICE_TZS)}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Color(0xFF8C9BB2), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }

    if (showGuide) {
        PaymentGuideDialog(
            reference = reference,
            status = message,
            onClose = { showGuide = false },
            onCardCheckout = { start(PaymentMode.CARD) }
        )
    }
}

/** Waits up to about 5 minutes for the backend to return a redeem code, then redeems it. */
internal suspend fun pollForRedeem(context: Context, txRef: String): PaymentOutcome {
    repeat(100) {
        delay(3_000)
        val status = PaymentApi.paymentStatus(txRef)
        if (status.status == "successful" && status.redeemCode != null) {
            val error = LicenseManager.redeem(context, status.redeemCode)
            return if (error == null) {
                PaymentOutcome("Payment received. Access is active.", true)
            } else {
                PaymentOutcome(error, false)
            }
        }
        if (status.status == "failed") {
            return PaymentOutcome("Payment failed or was cancelled.", false)
        }
    }
    return PaymentOutcome(
        "Payment not confirmed yet. Keep the app open or reopen it in a minute.",
        false
    )
}
