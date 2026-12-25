package com.example.leoncestb

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Shows [content] only while the license is active; otherwise shows the lock screen. */
@Composable
fun LicenseGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf<LicenseStatus?>(null) }

    LaunchedEffect(Unit) {
        // On launch, correct the clock from the server if online.
        status = LicenseManager.checkStatus(context, forceSync = true)
        // Then check every minute, so a session running past the expiry date also locks.
        while (true) {
            delay(60_000)
            status = LicenseManager.checkStatus(context, forceSync = false)
        }
    }

    when (val current = status) {
        null -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppTheme.background)
        )
        is LicenseStatus.Active -> {
            ActiveAccessEffects()
            content()
        }
        else -> LicenseLockScreen(
            status = current,
            onRedeemed = { status = LicenseManager.status(context) }
        )
    }
}

/** While access is active: schedule renewal reminders and ask for notification permission once. */
@Composable
private fun ActiveAccessEffects() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        LicenseReminder.schedule(context)
        if (LicenseReminder.shouldAskPermission(context)) {
            LicenseReminder.markPermissionAsked(context)
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private val CardBorder = Color(0x3310B981)
private val FieldFill = Color(0xFF0E1628)
private val IdleRing = Color(0x33F5F8FF)
private val MutedText = Color(0xFF8C9BB2)
private val WhiteText = Color(0xFFF5F8FF)

@Composable
fun LicenseLockScreen(status: LicenseStatus, onRedeemed: () -> Unit) {
    val context = LocalContext.current
    val deviceId = remember { LicenseManager.deviceId(context) }
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val title = when (status) {
        is LicenseStatus.Expired -> "Your access has ended"
        is LicenseStatus.ClockChanged -> "Check your date and time"
        else -> "Activate LeonceSTB+"
    }
    val subtitle = when (status) {
        is LicenseStatus.Expired -> "Enter the renewal code you received to continue."
        is LicenseStatus.ClockChanged ->
            "Connect to the internet and reopen the app, or set date and time to automatic."
        else -> "Enter the redeem code you received to start your access."
    }

    // Background glow, same style as the opening screen.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x2210B981), Color.Transparent),
                    radius = 900f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .background(AppTheme.panel, RoundedCornerShape(24.dp))
                .border(1.dp, CardBorder, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "LEONCE",
                    color = WhiteText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.sp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "STB+",
                    color = AppTheme.accent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.sp
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                title,
                color = WhiteText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                color = MutedText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            // Device ID, selectable so it can be copied and sent to the admin.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FieldFill, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    "YOUR DEVICE ID",
                    color = AppTheme.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                SelectionContainer {
                    Text(
                        deviceId,
                        color = WhiteText,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                "REDEEM CODE",
                color = MutedText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            FocusRingField(
                value = code,
                onValueChange = {
                    code = it
                    message = null
                },
                placeholder = "Paste or type your code"
            )

            Spacer(Modifier.height(16.dp))

            FocusRingButton(label = "Unlock") {
                val error = LicenseManager.redeem(context, code)
                if (error == null) {
                    code = ""
                    message = null
                    onRedeemed()
                } else {
                    message = error
                }
            }

            message?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    it,
                    color = Color(0xFFFF8A80),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x33FF5252), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                )
            }

            Spacer(Modifier.height(20.dp))
            PaymentSection(
                onPaid = onRedeemed,
                containerColor = Color(0xFF0E1628)
            )
        }
    }
}

/** Code entry box. Text is bright and monospaced; the border lights up with the focus colour. */
@Composable
private fun FocusRingField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ring by animateColorAsState(
        targetValue = if (focused) AppTheme.focus else IdleRing,
        label = "fieldRing"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(FieldFill)
            .border(if (focused) 2.dp else 1.dp, ring, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = MutedText, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            interactionSource = interaction,
            textStyle = TextStyle(
                color = WhiteText,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace
            ),
            cursorBrush = SolidColor(AppTheme.focus),
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Unlock button with a focus ring, so it also works with a TV remote. */
@Composable
private fun FocusRingButton(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ring by animateColorAsState(
        targetValue = if (focused) WhiteText else Color.Transparent,
        label = "buttonRing"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(AppTheme.accent, AppTheme.focus)))
            .border(2.dp, ring, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = Color(0xFF07111F),
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
