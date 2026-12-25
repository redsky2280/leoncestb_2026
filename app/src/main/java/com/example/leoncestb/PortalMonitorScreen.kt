package com.example.leoncestb

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PmCard = Color(0xFF151F30)
private val PmWhite = Color(0xFFF5F8FF)
private val PmMuted = Color(0xFF8C9BB2)
private val PmGreen = Color(0xFF10B981)
private val PmAmber = Color(0xFFFBBF24)
private val PmRed = Color(0xFFFF6B6B)
private val PmBlue = Color(0xFF38BDF8)

private fun statusColor(status: PortalStatus): Color = when (status) {
    PortalStatus.ONLINE -> PmGreen
    PortalStatus.CHECKING -> PmBlue
    PortalStatus.EXPIRY_UNKNOWN -> PmBlue
    PortalStatus.OFFLINE -> PmAmber
    PortalStatus.AUTH_FAILED -> PmRed
    PortalStatus.EXPIRED -> PmRed
    PortalStatus.ERROR -> PmRed
}

private fun expiryColor(state: ExpiryState): Color = when (state) {
    ExpiryState.ACTIVE -> PmGreen
    ExpiryState.EXPIRING_SOON -> PmAmber
    ExpiryState.EXPIRED -> PmRed
    ExpiryState.UNKNOWN -> PmMuted
}

private fun timeLabel(ms: Long): String {
    if (ms <= 0L) return "Never"
    return SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ms))
}

/**
 * Portal management: every saved portal with its connection, authentication and
 * expiry status, a refresh button, and manual expiry editing where the provider
 * does not give a date.
 */
@Composable
fun PortalMonitorScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val storage = remember { PortalStorage(context) }
    val scope = rememberCoroutineScope()

    var portals by remember { mutableStateOf(storage.getPortals()) }
    var editingExpiry by remember { mutableStateOf<PortalAccount?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        PortalHealthMonitor.load(context)
        PortalHealthMonitor.start(context, scope)
        portals = storage.getPortals()
        busy = true
        PortalHealthMonitor.checkAll(context, force = true)
        busy = false
    }

    // Re-read the records whenever a check finishes.
    val records = PortalHealthMonitor.records
    val nowSec = System.currentTimeMillis() / 1000

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TvOutlinedButton(onClick = onBack) {
                Text("<", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text("PORTAL HEALTH", color = PmWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TvButton(
                onClick = {
                    busy = true
                    scope.launch {
                        PortalHealthMonitor.checkAll(context, force = true)
                        portals = storage.getPortals()
                        busy = false
                    }
                },
                enabled = !busy
            ) {
                Text(if (busy) "Checking..." else "Refresh all", fontSize = 12.sp)
            }
        }

        if (portals.isEmpty()) {
            Text("No portals saved yet.", color = PmMuted, fontSize = 13.sp)
        }

        if (portals.isNotEmpty()) {
            ExpiryTable(portals, records, nowSec)
        }

        portals.forEach { portal ->
            val record = records[portal.id] ?: PortalHealthRecord(portalId = portal.id)
            PortalHealthCard(
                portal = portal,
                record = record,
                nowSec = nowSec,
                onCheck = {
                    scope.launch {
                        PortalHealthMonitor.check(context, portal, force = true)
                    }
                },
                onEditExpiry = { editingExpiry = portal },
                onSwitch = {
                    PortalSwitchController.switchTo(context, portal.id)
                    portals = storage.getPortals()
                }
            )
        }
    }

    editingExpiry?.let { portal ->
        ManualExpiryDialog(
            portal = portal,
            current = PortalHealthMonitor.recordFor(portal.id)?.manualExpiry ?: 0L,
            onDismiss = { editingExpiry = null },
            onSave = { epochSec ->
                PortalHealthMonitor.setManualExpiry(context, portal.id, epochSec)
                editingExpiry = null
            }
        )
    }
}

@Composable
private fun PortalHealthCard(
    portal: PortalAccount,
    record: PortalHealthRecord,
    nowSec: Long,
    onCheck: () -> Unit,
    onEditExpiry: () -> Unit,
    onSwitch: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val expiryState = PortalExpiryManager.state(record, nowSec)
    val expiry = PortalExpiryManager.effectiveExpiry(record)
    val expiryText = when {
        expiry == -1L -> "Unlimited"
        expiry > 0L -> PortalExpiryManager.formatDate(expiry)
        else -> "Not available"
    }
    val sourceLabel = PortalExpiryManager.source(record).label

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PmCard, shape)
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = if (focused) AppTheme.focus else Color.Transparent,
                shape = shape
            )
            .clickable(interactionSource = source, indication = null, onClick = onCheck)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                portal.name,
                color = PmWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (portal.isActive) {
                Text("ACTIVE", color = AppTheme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusPill(
                if (record.internetDown) "Offline - no internet" else record.status.label,
                statusColor(record.status)
            )
            StatusPill(expiryState.label, expiryColor(expiryState))
        }

        Row {
            InfoCell("Expiry date", expiryText, Modifier.weight(1f))
            InfoCell("Remaining", PortalExpiryManager.remainingLabel(record, nowSec), Modifier.weight(1f))
        }
        Row {
            InfoCell("Expiry source", sourceLabel, Modifier.weight(1f))
            InfoCell("Response", if (record.responseMs > 0) "${record.responseMs} ms" else "-", Modifier.weight(1f))
        }
        Row {
            InfoCell("Last success", timeLabel(record.lastSuccessAt), Modifier.weight(1f))
            InfoCell("Last failure", timeLabel(record.lastFailureAt), Modifier.weight(1f))
        }
        Row {
            InfoCell("Last checked", timeLabel(record.lastCheckedAt), Modifier.weight(1f))
            InfoCell(
                "Recovery",
                when {
                    record.recovered -> "Recovered"
                    record.consecutiveFailures > 0 -> "Retrying (${record.consecutiveFailures})"
                    else -> "Stable"
                },
                Modifier.weight(1f)
            )
        }

        if (record.message.isNotBlank()) {
            Text(record.message, color = PmMuted, fontSize = 10.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvOutlinedButton(onClick = onCheck) {
                Text("Check now", fontSize = 11.sp)
            }
            TvOutlinedButton(onClick = onEditExpiry) {
                Text("Set expiry date", fontSize = 11.sp)
            }
            if (!portal.isActive) {
                TvButton(onClick = onSwitch) {
                    Text("Switch to this portal", fontSize = 11.sp)
                }
            }
        }
    }
}

/** A compact table: portal, status and expiry date. */
@Composable
private fun ExpiryTable(
    portals: List<PortalAccount>,
    records: Map<String, PortalHealthRecord>,
    nowSec: Long
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PmCard)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row {
            TableCell("Portal", Modifier.weight(1.2f), header = true)
            TableCell("Status", Modifier.weight(1f), header = true)
            TableCell("Expiry Date", Modifier.weight(1.2f), header = true)
        }
        portals.forEach { portal ->
            val record = records[portal.id] ?: PortalHealthRecord(portalId = portal.id)
            val expiry = PortalExpiryManager.effectiveExpiry(record)
            val expiryText = when {
                expiry == -1L -> "Unlimited"
                expiry > 0L -> PortalExpiryManager.formatDate(expiry)
                else -> "Not available"
            }
            val state = PortalExpiryManager.state(record, nowSec)
            Row {
                TableCell(portal.name, Modifier.weight(1.2f))
                TableCell(state.label, Modifier.weight(1f), color = expiryColor(state))
                TableCell(expiryText, Modifier.weight(1.2f))
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    modifier: Modifier = Modifier,
    header: Boolean = false,
    color: Color = PmWhite
) {
    Text(
        text,
        color = if (header) PmMuted else color,
        fontSize = if (header) 9.sp else 11.sp,
        fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        modifier = modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(vertical = 2.dp)) {
        Text(label, color = PmMuted, fontSize = 9.sp)
        Text(value, color = PmWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** Lets the user type an expiry date when the provider does not give one. */
@Composable
private fun ManualExpiryDialog(
    portal: PortalAccount,
    current: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var text by remember {
        mutableStateOf(
            if (current > 0L) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(current * 1000))
            } else ""
        )
    }
    var problem by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(AppTheme.panel)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("SET EXPIRY DATE", color = AppTheme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(portal.name, color = PmWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "The provider does not give a reliable expiry date for this portal. " +
                    "A date you enter here is kept separate from provider information.",
                color = PmMuted,
                fontSize = 11.sp
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Expiry date (YYYY-MM-DD)", fontSize = 11.sp) },
                textStyle = TextStyle(fontSize = 14.sp, color = PmWhite),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = PmWhite,
                    unfocusedTextColor = PmWhite,
                    cursorColor = AppTheme.accent,
                    focusedLabelColor = AppTheme.accent,
                    unfocusedLabelColor = PmMuted
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (problem.isNotEmpty()) {
                Text(problem, color = PmRed, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton(onClick = {
                    val parsed = parseDate(text.trim())
                    if (parsed <= 0L) {
                        problem = "Enter a date as YYYY-MM-DD, for example 2027-01-15."
                    } else {
                        onSave(parsed)
                    }
                }) {
                    Text("Save", fontSize = 12.sp)
                }
                TvOutlinedButton(onClick = onDismiss) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        }
    }
}

private fun parseDate(text: String): Long {
    val formats = listOf("yyyy-MM-dd", "dd.MM.yyyy", "dd/MM/yyyy", "yyyy/MM/dd")
    for (format in formats) {
        try {
            val date = SimpleDateFormat(format, Locale.US).apply { isLenient = false }.parse(text)
            if (date != null && date.time > 0L) return date.time / 1000
        } catch (e: Exception) {
            // Try the next format.
        }
    }
    return 0L
}

/** A small status line under a saved account's name on Home. */
@Composable
fun PortalStatusLabel(portalId: String) {
    val record = PortalHealthMonitor.records[portalId] ?: return
    val color = statusColor(record.status)
    Text(
        record.status.label,
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 2.dp)
    )
}

/** On-screen notices for portal outages, recovery and expiry. No system notifications. */
@Composable
fun PortalNoticeBar() {
    val notices = PortalNotificationManager.notices
    if (notices.isEmpty()) return
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        notices.forEach { notice ->
            val color = when (notice.kind) {
                "success" -> PmGreen
                "warning" -> PmAmber
                "offer" -> PmBlue
                else -> PmMuted
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.14f))
                    .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    notice.text,
                    color = PmWhite,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                if (notice.actionLabel != null && notice.actionPortalId != null) {
                    TvButton(onClick = {
                        PortalSwitchController.switchTo(context, notice.actionPortalId)
                        PortalNotificationManager.dismiss(notice.id)
                    }) {
                        Text(notice.actionLabel, fontSize = 10.sp)
                    }
                }
                TvOutlinedButton(onClick = { PortalNotificationManager.dismiss(notice.id) }) {
                    Text("Dismiss", fontSize = 10.sp)
                }
            }
        }
    }
}
