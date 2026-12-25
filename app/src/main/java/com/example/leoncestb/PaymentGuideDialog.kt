package com.example.leoncestb

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private data class PaymentGuide(val name: String, val steps: List<String>)

private val GOLD = Color(0xFFF5C75A)
private val TEXT = Color(0xFFF5F8FF)
private val MUTED = Color(0xFFC9D4E8)

private val PAYMENT_GUIDES = listOf(
    PaymentGuide(
        "M-PESA",
        listOf(
            "Enter *150*00#",
            "Choose 1 – Send Money",
            "Choose 3 - To Bank",
            "Choose 9 - O to Z",
            "Choose 3 - Selcom MF Bank",
            "Choose 1 -Enter Reference",
            "Enter Account No. : ${PaymentApi.SELCOM_PAY_TO}",
            "Enter amount",
            "Enter PIN",
            "You will receive a confirmation SMS"
        )
    ),
    PaymentGuide(
        "HALOPESA",
        listOf(
            "Enter *150*88#",
            "Choose 1 – Send Money",
            "Choose 2 – Send to Bank",
            "Choose 0 for Next Page of Banks until you find and select Selcom Bank",
            "Enter Account No. or Reference: ${PaymentApi.SELCOM_PAY_TO}",
            "Enter amount",
            "Enter PIN",
            "You will receive a confirmation SMS"
        )
    ),
    PaymentGuide(
        "MIX BY YAS",
        listOf(
            "Dial *150*01#",
            "Choose 5 – Lipa kwa Simu",
            "Choose 2 – Pay with Mastercard QR",
            "Enter merchant number (Pay Number): ${PaymentApi.SELCOM_PAY_TO}",
            "Enter amount:",
            "Enter PIN",
            "You will receive a confirmation SMS"
        )
    ),
    PaymentGuide(
        "AIRTEL MONEY",
        listOf(
            "Dial *150*60#",
            "Choose 5 – Make payment",
            "Choose 1 – Pay Merchant (All Networks)",
            "Choose 4: Pay with Mastercard QR",
            "Enter Merchant Number: ${PaymentApi.SELCOM_PAY_TO}",
            "Enter Amount",
            "Enter PIN to confirm payment",
            "You will receive Payment confirmation SMS"
        )
    ),
    PaymentGuide(
        "CRDB (SimBanking App)",
        listOf(
            "Open the SimBanking App and log in.",
            "Tuma Pesa",
            "Benki Nyingine",
            "Choose from Bank zilizopo, type Selcom, Selcom MicroFinance Bank TZ LTD, select this",
            "Enter the merchant/business number (Akaunti ya Mpokeaji): ${PaymentApi.SELCOM_PAY_TO}",
            "Enter the amount in TZS, tap Continue (Endelea), verify the details, and confirm with your PIN.",
            "You will receive Payment confirmation SMS"
        )
    )
)

/**
 * Full-screen payment guide on a velvet background, shown on top of Settings.
 * Scrolls with the remote's up and down buttons. Back closes it and returns to Settings.
 */
@Composable
fun PaymentGuideDialog(
    reference: String?,
    status: String?,
    onClose: () -> Unit,
    onCardCheckout: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0C0920), Color(0xFF1D1340), Color(0xFF06040E))
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(Color(0x33F5C75A), Color.Transparent)))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionDown -> {
                                scope.launch { scrollState.animateScrollTo((scrollState.value + 240).coerceAtMost(scrollState.maxValue)) }
                                true
                            }
                            Key.DirectionUp -> {
                                scope.launch { scrollState.animateScrollTo((scrollState.value - 240).coerceAtLeast(0)) }
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 48.dp, vertical = 32.dp)
            ) {
                Text("Payment modes", color = GOLD, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "TZS ${"%,d".format(MONTHLY_PRICE_TZS)} · 30 days of access",
                    color = TEXT,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x44F5C75A), RoundedCornerShape(18.dp))
                        .padding(20.dp)
                ) {
                    Text("Pay with Selcom", color = GOLD, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Pay To ${PaymentApi.SELCOM_PAY_TO}",
                        color = TEXT,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(20.dp))

                Text(
                    "How To Pay with MPESA/HALOPESA/MIX BY YAS/AIRTEL MONEY/CRDB",
                    color = TEXT,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text("(Forward Confirmation SMS to Admin", color = GOLD, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("WhatsApp: +255628666453)", color = GOLD, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x33F5C75A), RoundedCornerShape(18.dp))
                        .padding(20.dp)
                ) {
                    Text("YOUR REFERENCE", color = MUTED, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        reference ?: "Creating your reference…",
                        color = GOLD,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Enter this reference at the Reference step, exactly as shown.",
                        color = MUTED,
                        fontSize = 16.sp
                    )
                    status?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = TEXT, fontSize = 16.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))

                PAYMENT_GUIDES.forEach { guide ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x33150E2E), RoundedCornerShape(18.dp))
                            .padding(20.dp)
                    ) {
                        Text(guide.name, color = GOLD, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(8.dp))
                        guide.steps.forEachIndexed { index, step ->
                            Text(
                                "${index + 1}. $step",
                                color = TEXT,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(onClick = onCardCheckout) {
                        Text("Pay by Visa card instead", fontSize = 16.sp)
                    }
                    OutlinedButton(onClick = onClose) {
                        Text("Back to settings", fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
