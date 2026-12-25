package com.example.leoncestb

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** True while the device has paid or redeemed access. Read-only, so safe to call from the UI. */
fun hasPremiumAccess(context: Context): Boolean {
    val expiry = LicenseManager.expiryAt(context) ?: return false
    return expiry > LicenseManager.trustedNowSec(context)
}

/** Small pill at the top right of Settings: shows PREMIUM or FREE and opens the Premium panel. */
@Composable
fun PremiumBadge(onClick: () -> Unit) {
    val context = LocalContext.current
    val active = hasPremiumAccess(context)
    val label = if (active) "PREMIUM" else "FREE"
    val tint = if (active) AppTheme.accent else Color(0xFF8C9BB2)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(AppTheme.panel)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(tint)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = tint,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.width(10.dp))
        Text("Device ID", color = Color(0xFF8C9BB2), fontSize = 11.sp)
    }
}

/** Full-screen Premium view: access status and the device ID, with a copy button. */
@Composable
fun PremiumPanel(onBack: () -> Unit) {
    val context = LocalContext.current
    val deviceId = remember { LicenseManager.deviceId(context) }
    val access = remember { LicenseManager.accessText(context) }
    val active = remember { hasPremiumAccess(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TvOutlinedButton(onClick = onBack) {
            Text(color = Color.White, text = "<", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(4.dp))

        Text("Premium", color = Color(0xFFF5F8FF), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            if (active) "Premium is active on this device."
            else "Premium is not active on this device.",
            color = if (active) AppTheme.accent else Color(0xFF8C9BB2),
            fontSize = 13.sp
        )

        // Access status
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.panel, RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Text("ACCESS", color = Color(0xFF8C9BB2), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(access, color = Color(0xFFF5F8FF), fontSize = 13.sp)
        }

        // Device ID, selectable and copyable
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.panel, RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Text("DEVICE ID", color = Color(0xFF8C9BB2), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    deviceId,
                    color = AppTheme.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(Modifier.height(10.dp))
            TvOutlinedButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Device ID", deviceId))
                Toast.makeText(context, "Device ID copied", Toast.LENGTH_SHORT).show()
            }) {
                Text("Copy ID", color = Color.White, fontSize = 13.sp)
            }
        }

        Text(
            "Payments made in the app activate this device automatically. " +
                "Send this ID to the admin only if you need a manual renewal.",
            color = Color(0xFF8C9BB2),
            fontSize = 12.sp
        )
    }
}
